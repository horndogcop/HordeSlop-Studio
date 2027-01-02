#!/usr/bin/env python3
"""Update and sign a channel-specific F-Droid repository on github_pages."""

from __future__ import annotations

import argparse
import datetime as dt
import html
import json
import os
import pathlib
import re
import shutil
import subprocess
import sys
from dataclasses import dataclass
from typing import Any

FDROID_START_MARKER = "<!-- FDROID_SECTION_START -->"
FDROID_END_MARKER = "<!-- FDROID_SECTION_END -->"
GETTING_STARTED_ANCHOR = '<section class="card">\n      <h2>Getting Started</h2>'
MAIN_END_ANCHOR = "</main>"
PAGES_BASE_URL = "https://horndogcop.github.io/HordeSlop-Studio"
SOURCE_REPO_URL = "https://github.com/horndogcop/HordeSlop-Studio"
CHANNELS_STATE_FILENAME = "fdroid-channels.json"
SHA256_LINE_RE = re.compile(r"SHA256\s*:\s*([0-9A-Fa-f: ]+)")
VERSION_CODE_BADGING_RE = re.compile(r"versionCode=['\"](\d+)['\"]")
VERSION_NAME_BADGING_RE = re.compile(r"versionName=['\"]([^'\"]+)['\"]")
TRAILING_NUMBER_RE = re.compile(r"(\d+)(?=\.apk$)", re.IGNORECASE)


@dataclass(frozen=True)
class ChannelSpec:
    channel: str
    subdir: str
    package_id: str
    repo_name: str
    repo_url: str
    repo_description: str
    app_name: str
    short_description: str
    full_description: str
    default_max_apks: int


CHANNELS: dict[str, ChannelSpec] = {
    "release": ChannelSpec(
        channel="release",
        subdir="fdroid",
        package_id="net.hordeslop.studio",
        repo_name="HordeSlop Studio (Release)",
        repo_url=f"{PAGES_BASE_URL}/fdroid/repo",
        repo_description=(
            "Signed F-Droid repository for official HordeSlop Studio releases "
            "(net.hordeslop.studio). Official builds may include an optional, "
            "rate-limited embedded shared AI Horde API key configured at build time."
        ),
        app_name="HordeSlop Studio",
        short_description="Native Android AI image generation client for AI Horde",
        full_description=(
            "HordeSlop Studio is a native Android client for generating AI images through "
            "the crowd-sourced AI Horde network without subscriptions or local GPU hardware.\n\n"
            "Features include multi-model and community style selection, LoRA and textual "
            "inversion browsing, live queue notifications, a built-in gallery with metadata "
            "inspection, and share-link import/export.\n\n"
            "Note: Official CI/release builds may include an optional, rate-limited embedded "
            "shared AI Horde API key configured at build time alongside anonymous and personal "
            "API key modes."
        ),
        default_max_apks=4,
    ),
    "debug": ChannelSpec(
        channel="debug",
        subdir="fdroid-debug",
        package_id="net.hordeslop.studio.debug",
        repo_name="HordeSlop Studio (Debug / Main CI)",
        repo_url=f"{PAGES_BASE_URL}/fdroid-debug/repo",
        repo_description=(
            "Signed F-Droid repository for HordeSlop Studio CI debug builds from main "
            "(net.hordeslop.studio.debug). Installs side-by-side with release builds; "
            "official CI builds may include an optional, rate-limited embedded shared AI Horde API key."
        ),
        app_name="HordeSlop Studio (Debug)",
        short_description="CI debug builds of HordeSlop Studio for AI Horde",
        full_description=(
            "Automated main-branch CI debug builds of HordeSlop Studio "
            "(net.hordeslop.studio.debug).\n\n"
            "Uses a separate application ID so you can install and test main-branch builds "
            "side-by-side with stable releases, with persistent CI signing for in-place updates.\n\n"
            "Note: Official CI builds may include an optional, rate-limited embedded shared "
            "AI Horde API key configured at build time."
        ),
        default_max_apks=2,
    ),
}


def yaml_single_quote(value: str) -> str:
    cleaned = value.replace("\r", " ").replace("\n", " ")
    return "'" + cleaned.replace("'", "''") + "'"


def normalize_fingerprint(raw: str) -> str:
    cleaned = re.sub(r"[^0-9A-Fa-f]", "", raw).upper()
    if len(cleaned) != 64:
        raise ValueError(f"Expected 64 hex chars for SHA-256 fingerprint, got {len(cleaned)}: {raw!r}")
    return cleaned


def format_fingerprint_colons(hex_64: str) -> str:
    norm = normalize_fingerprint(hex_64)
    return ":".join(norm[i : i + 2] for i in range(0, 64, 2))


def parse_sha256_from_keytool_output(output: str) -> str:
    for line in output.splitlines():
        match = SHA256_LINE_RE.search(line)
        if match:
            return normalize_fingerprint(match.group(1))
    raise ValueError("Could not find SHA256 certificate fingerprint in keytool output.")


def build_fdroidrepos_uri(repo_url: str, fingerprint_hex: str) -> str:
    norm = normalize_fingerprint(fingerprint_hex)
    stripped = re.sub(r"^https?://", "", repo_url.strip(), flags=re.IGNORECASE).rstrip("/")
    return f"fdroidrepos://{stripped}?fingerprint={norm}"


def find_android_build_tools_dir(android_home: str | None = None) -> pathlib.Path | None:
    root = android_home or os.environ.get("ANDROID_HOME") or os.environ.get("ANDROID_SDK_ROOT")
    if not root:
        return None
    build_tools = pathlib.Path(root) / "build-tools"
    if not build_tools.is_dir():
        return None
    versions = sorted((p for p in build_tools.iterdir() if p.is_dir()), key=lambda p: p.name)
    return versions[-1] if versions else None


def build_fdroid_env(base_env: dict[str, str] | None = None) -> dict[str, str]:
    env = dict(base_env if base_env is not None else os.environ)
    bt_dir = find_android_build_tools_dir(env.get("ANDROID_HOME") or env.get("ANDROID_SDK_ROOT"))
    if bt_dir is not None:
        current_path = env.get("PATH", "")
        parts = current_path.split(os.pathsep) if current_path else []
        if str(bt_dir) not in parts:
            env["PATH"] = f"{bt_dir}{os.pathsep}{current_path}" if current_path else str(bt_dir)
    return env


def extract_apk_metadata_via_aapt(
    apk_path: pathlib.Path,
    env: dict[str, str],
) -> tuple[int | None, str | None]:
    for tool in ("aapt2", "aapt"):
        tool_bin = shutil.which(tool, path=env.get("PATH"))
        if not tool_bin:
            continue
        try:
            proc = subprocess.run(
                [tool_bin, "dump", "badging", str(apk_path)],
                check=False,
                capture_output=True,
                text=True,
                env=env,
            )
        except OSError:
            continue
        if proc.returncode == 0:
            vc_match = VERSION_CODE_BADGING_RE.search(proc.stdout)
            vn_match = VERSION_NAME_BADGING_RE.search(proc.stdout)
            vc = int(vc_match.group(1)) if vc_match else None
            vn = vn_match.group(1).strip() if vn_match else None
            return vc, vn
    return None, None


def read_existing_version_codes(repo_dir: pathlib.Path, package_id: str) -> dict[str, int]:
    """Read known apkName -> versionCode pairs from existing index-v1/v2 JSON files."""
    mapping: dict[str, int] = {}
    v1_path = repo_dir / "index-v1.json"
    if v1_path.is_file():
        try:
            data = json.loads(v1_path.read_text(encoding="utf-8"))
            packages = data.get("packages") or {}
            entries = packages.get(package_id) or []
            if isinstance(entries, list):
                for entry in entries:
                    if isinstance(entry, dict):
                        name = entry.get("apkName")
                        vc = entry.get("versionCode")
                        if isinstance(name, str) and isinstance(vc, int):
                            mapping[name] = vc
        except (OSError, ValueError):
            pass

    v2_path = repo_dir / "index-v2.json"
    if v2_path.is_file():
        try:
            data = json.loads(v2_path.read_text(encoding="utf-8"))
            packages = data.get("packages") or {}
            pkg_obj = packages.get(package_id) or {}
            versions = pkg_obj.get("versions") or {}
            if isinstance(versions, dict):
                for ver_obj in versions.values():
                    if not isinstance(ver_obj, dict):
                        continue
                    file_obj = ver_obj.get("file") or {}
                    manifest = ver_obj.get("manifest") or {}
                    raw_name = file_obj.get("name")
                    vc = manifest.get("versionCode")
                    if isinstance(raw_name, str) and isinstance(vc, int):
                        apk_name = pathlib.Path(raw_name.lstrip("/")).name
                        mapping.setdefault(apk_name, vc)
        except (OSError, ValueError):
            pass
    return mapping


def infer_apk_sort_key(
    apk_path: pathlib.Path,
    known_codes: dict[str, int],
) -> tuple[int, float, str]:
    vc = known_codes.get(apk_path.name)
    if vc is None:
        m = TRAILING_NUMBER_RE.search(apk_path.name)
        vc = int(m.group(1)) if m else 0
    try:
        mtime = apk_path.stat().st_mtime
    except OSError:
        mtime = 0.0
    return (vc, mtime, apk_path.name)


def prune_apk_files(
    repo_dir: pathlib.Path,
    max_keep: int,
    protected_names: set[str] | None = None,
    known_codes: dict[str, int] | None = None,
) -> list[str]:
    """Prune older APK files in repo_dir while keeping max_keep newest and protected_names."""
    if max_keep < 1:
        raise ValueError("max_keep must be >= 1")
    protected = set(protected_names or ())
    codes = dict(known_codes or {})
    apks = [p for p in repo_dir.iterdir() if p.is_file() and p.suffix.lower() == ".apk"]
    if len(apks) <= max_keep:
        return []

    protected_apks = [p for p in apks if p.name in protected]
    other_apks = [p for p in apks if p.name not in protected]
    other_apks.sort(key=lambda p: infer_apk_sort_key(p, codes), reverse=True)

    keep_slots_for_others = max(0, max_keep - len(protected_apks))
    to_remove = other_apks[keep_slots_for_others:]
    removed: list[str] = []
    for apk in to_remove:
        apk.unlink(missing_ok=True)
        removed.append(apk.name)
        for suffix in (".asc", ".idsig"):
            sidecar = apk.with_name(apk.name + suffix)
            if sidecar.exists():
                sidecar.unlink(missing_ok=True)
    return removed


def prepare_icon_asset(source_icon: pathlib.Path, dest_icon: pathlib.Path) -> None:
    dest_icon.parent.mkdir(parents=True, exist_ok=True)
    if not source_icon.is_file():
        return
    try:
        from PIL import Image, ImageDraw  # type: ignore
    except ImportError:
        shutil.copy2(source_icon, dest_icon)
        return

    size = 512
    canvas = Image.new("RGBA", (size, size), (252, 167, 180, 255))
    draw = ImageDraw.Draw(canvas)
    for y in range(size):
        t = y / max(1, size - 1)
        if y < int(size * 0.52):
            # Pink top gradient (#FCA7B4 -> #F6909E)
            local_t = min(1.0, y / max(1.0, size * 0.55))
            r = round(252 + (246 - 252) * local_t)
            g = round(167 + (144 - 167) * local_t)
            b = round(180 + (158 - 180) * local_t)
        else:
            # Blue bottom gradient (#539BFF -> #407CE5)
            local_t = min(1.0, (y - size * 0.52) / max(1.0, size * 0.48))
            r = round(83 + (64 - 83) * local_t)
            g = round(155 + (124 - 155) * local_t)
            b = round(255 + (229 - 255) * local_t)
        draw.line([(0, y), (size, y)], fill=(r, g, b, 255))
        _ = t

    with Image.open(source_icon) as fg_raw:
        fg = fg_raw.convert("RGBA").resize((size, size), Image.Resampling.LANCZOS)
        canvas.alpha_composite(fg)
    canvas.save(dest_icon, format="PNG")


def format_changelog_text(
    spec: ChannelSpec,
    release_tag: str = "",
    codename: str = "",
    version_name: str = "",
    release_url: str = "",
    release_notes: str = "",
) -> str:
    lines: list[str] = []
    if spec.channel == "release":
        header = f"Release {release_tag or version_name}".strip()
        if codename.strip():
            header = f"{header} ({codename.strip()})"
        if header:
            lines.append(header)
        if release_notes.strip():
            lines.append(release_notes.strip())
        if release_url.strip():
            lines.append(f"Release notes: {release_url.strip()}")
    else:
        header = f"CI debug build ({version_name})" if version_name else "CI debug build from main"
        lines.append(header)
        lines.append("Automated main-branch build published to the HordeSlop Studio debug F-Droid repository.")
    text = "\n\n".join(part for part in lines if part).strip()
    if len(text) > 500:
        text = text[:497].rstrip() + "..."
    return text


def write_channel_metadata(
    work_dir: pathlib.Path,
    spec: ChannelSpec,
    source_icon: pathlib.Path,
    version_code: int | None = None,
    version_name: str = "",
    release_tag: str = "",
    codename: str = "",
    release_url: str = "",
    release_notes: str = "",
) -> None:
    meta_dir = work_dir / "metadata"
    meta_dir.mkdir(parents=True, exist_ok=True)
    short_desc = spec.short_description[:80].strip()

    yml_lines = [
        "Categories:",
        "  - Graphics",
        "  - Multimedia",
        "License: Apache-2.0 OR Unlicense",
        "AuthorName: horndogcop",
        f"WebSite: {PAGES_BASE_URL}/",
        f"SourceCode: {SOURCE_REPO_URL}",
        f"IssueTracker: {SOURCE_REPO_URL}/issues",
        f"Changelog: {SOURCE_REPO_URL}/releases",
        f"Name: {yaml_single_quote(spec.app_name)}",
        f"Summary: {yaml_single_quote(short_desc)}",
        "Description: |",
    ]
    for desc_line in spec.full_description.splitlines():
        yml_lines.append(f"  {desc_line}" if desc_line else "")
    (meta_dir / f"{spec.package_id}.yml").write_text("\n".join(yml_lines) + "\n", encoding="utf-8")

    en_dir = meta_dir / spec.package_id / "en-US"
    images_dir = en_dir / "images"
    changelogs_dir = en_dir / "changelogs"
    images_dir.mkdir(parents=True, exist_ok=True)
    changelogs_dir.mkdir(parents=True, exist_ok=True)

    (en_dir / "title.txt").write_text(spec.app_name + "\n", encoding="utf-8")
    (en_dir / "short_description.txt").write_text(short_desc + "\n", encoding="utf-8")
    (en_dir / "full_description.txt").write_text(spec.full_description + "\n", encoding="utf-8")

    icon_dest = images_dir / "icon.png"
    prepare_icon_asset(source_icon, icon_dest)
    if icon_dest.is_file():
        repo_icon_dest = work_dir / "repo" / "icons" / "icon.png"
        repo_icon_dest.parent.mkdir(parents=True, exist_ok=True)
        shutil.copy2(icon_dest, repo_icon_dest)
        shutil.copy2(icon_dest, work_dir / "icon.png")

    if version_code is not None and version_code > 0:
        changelog = format_changelog_text(
            spec=spec,
            release_tag=release_tag,
            codename=codename,
            version_name=version_name,
            release_url=release_url,
            release_notes=release_notes,
        )
        if changelog:
            (changelogs_dir / f"{version_code}.txt").write_text(changelog + "\n", encoding="utf-8")


def write_fdroid_config(
    work_dir: pathlib.Path,
    spec: ChannelSpec,
    keystore_path: pathlib.Path,
    keystore_pass: str,
    key_alias: str,
    key_pass: str,
    sdk_path: pathlib.Path | None = None,
) -> pathlib.Path:
    lines = [
        f"repo_url: {yaml_single_quote(spec.repo_url)}",
        f"repo_name: {yaml_single_quote(spec.repo_name)}",
        f"repo_description: {yaml_single_quote(spec.repo_description)}",
        "repo_icon: icon.png",
        "archive_older: 0",
        f"keystore: {yaml_single_quote(str(keystore_path.resolve()))}",
        f"repo_keyalias: {yaml_single_quote(key_alias)}",
        f"keystorepass: {yaml_single_quote(keystore_pass)}",
        f"keypass: {yaml_single_quote(key_pass)}",
    ]
    if sdk_path is not None:
        lines.append(f"sdk_path: {yaml_single_quote(str(sdk_path))}")
    config_path = work_dir / "config.yml"
    config_path.write_text("\n".join(lines) + "\n", encoding="utf-8")
    os.chmod(config_path, 0o600)
    return config_path


def extract_keystore_sha256(
    keystore_path: pathlib.Path,
    key_alias: str,
    keystore_pass_env: str,
    env: dict[str, str],
) -> str:
    keytool_bin = shutil.which("keytool", path=env.get("PATH"))
    if not keytool_bin:
        raise RuntimeError("keytool not found on PATH; JDK 17 must be configured before publishing.")
    proc = subprocess.run(
        [
            keytool_bin,
            "-list",
            "-v",
            "-keystore",
            str(keystore_path),
            "-alias",
            key_alias,
            f"-storepass:env",
            keystore_pass_env,
        ],
        check=False,
        capture_output=True,
        text=True,
        env=env,
    )
    if proc.returncode != 0:
        raise RuntimeError(
            f"keytool -list failed for alias {key_alias!r} (exit {proc.returncode}): {proc.stderr.strip()}"
        )
    return parse_sha256_from_keytool_output(proc.stdout)


def stage_and_prune_repo(
    existing_repo_dir: pathlib.Path,
    work_repo_dir: pathlib.Path,
    apk_path: pathlib.Path,
    spec: ChannelSpec,
    max_apks: int,
    version_code: int | None = None,
) -> tuple[pathlib.Path, list[str]]:
    if existing_repo_dir.is_dir():
        shutil.copytree(existing_repo_dir, work_repo_dir, dirs_exist_ok=True)
    else:
        work_repo_dir.mkdir(parents=True, exist_ok=True)

    if spec.channel == "debug" and version_code and apk_path.name == "hordeslop-studio-debug.apk":
        target_name = f"hordeslop-studio-debug-{version_code}.apk"
        legacy_unversioned = work_repo_dir / "hordeslop-studio-debug.apk"
        if legacy_unversioned.exists():
            legacy_unversioned.unlink()
    else:
        target_name = apk_path.name

    dest_apk = work_repo_dir / target_name
    shutil.copy2(apk_path, dest_apk)

    known_codes = read_existing_version_codes(work_repo_dir, spec.package_id)
    if version_code and version_code > 0:
        known_codes[target_name] = version_code
    removed = prune_apk_files(
        repo_dir=work_repo_dir,
        max_keep=max_apks,
        protected_names={target_name},
        known_codes=known_codes,
    )
    return dest_apk, removed


def sync_repo_dir(work_repo_dir: pathlib.Path, dest_repo_dir: pathlib.Path) -> None:
    if not work_repo_dir.is_dir():
        raise FileNotFoundError(f"Generated F-Droid repo directory not found: {work_repo_dir}")
    dest_repo_dir.parent.mkdir(parents=True, exist_ok=True)
    staging_dir = dest_repo_dir.parent / f".{dest_repo_dir.name}.staging"
    if staging_dir.exists():
        shutil.rmtree(staging_dir)
    shutil.copytree(work_repo_dir, staging_dir)
    if dest_repo_dir.exists():
        shutil.rmtree(dest_repo_dir)
    staging_dir.rename(dest_repo_dir)


def load_channels_state(state_path: pathlib.Path) -> dict[str, Any]:
    if not state_path.is_file():
        return {}
    try:
        data = json.loads(state_path.read_text(encoding="utf-8"))
        return data if isinstance(data, dict) else {}
    except (OSError, ValueError):
        return {}


def save_channels_state(state_path: pathlib.Path, state: dict[str, Any]) -> None:
    state_path.write_text(json.dumps(state, indent=2, sort_keys=True) + "\n", encoding="utf-8")


def render_fdroid_section_html(channels_state: dict[str, Any]) -> str:
    lines: list[str] = [
        FDROID_START_MARKER,
        '    <details id="fdroid-section" class="card collapsible-section">',
        '      <summary class="news-header">',
        '        <h2 id="fdroid-heading">F-Droid &amp; Obtainium Repositories</h2>',
        '        <span class="pill-badge pill-teal">Signed APK Channels</span>',
        "      </summary>",
        '      <p class="news-empty" style="margin-bottom: 0.85rem;">',
        "        Subscribe in <strong>F-Droid</strong>, <strong>Droid-ify</strong>, <strong>Neo Store</strong>, or <strong>Obtainium</strong> for automatic, signature-verified updates.",
        "      </p>",
        '      <div class="converter-grid">',
    ]

    for key in ("release", "debug"):
        spec = CHANNELS[key]
        entry = channels_state.get(key) if isinstance(channels_state.get(key), dict) else None
        fp_hex = ""
        fp_colon = ""
        latest_version = ""
        updated_at = ""
        if entry and entry.get("fingerprint_sha256"):
            try:
                fp_hex = normalize_fingerprint(str(entry["fingerprint_sha256"]))
                fp_colon = format_fingerprint_colons(fp_hex)
            except ValueError:
                fp_hex = ""
                fp_colon = ""
            latest_version = str(entry.get("latest_version") or "").strip()
            updated_at = str(entry.get("updated_at") or "").strip()

        badge_class = "pill-badge pill-teal" if key == "release" else "pill-badge pill-amber"
        badge_label = "Stable Releases" if key == "release" else "Main CI Debug"
        safe_title = html.escape(spec.repo_name, quote=True)
        safe_pkg = html.escape(spec.package_id, quote=True)
        safe_url = html.escape(spec.repo_url, quote=True)

        lines.append('        <div class="converter-card">')
        lines.append('          <div class="converter-card-top">')
        lines.append(f'            <span class="converter-title">{safe_title}</span>')
        lines.append('            <div class="converter-badges">')
        lines.append(f'              <span class="{badge_class}">{badge_label}</span>')
        if latest_version:
            lines.append(
                f'              <span class="pill-badge pill-studio">{html.escape(latest_version, quote=True)}</span>'
            )
        lines.append("            </div>")
        lines.append("          </div>")
        lines.append(
            f'          <div class="field-label">Package: <code>{safe_pkg}</code></div>'
        )
        lines.append(
            f'          <div class="field-label" style="margin-bottom: 0.2rem;">Repo URL</div>'
        )
        lines.append(f'          <code class="converter-url-box">{safe_url}</code>')
        if fp_hex:
            fdroid_uri = build_fdroidrepos_uri(spec.repo_url, fp_hex)
            safe_uri = html.escape(fdroid_uri, quote=True)
            safe_fp_colon = html.escape(fp_colon, quote=True)
            lines.append(
                '          <div class="field-label" style="margin-bottom: 0.2rem;">SHA-256 Fingerprint</div>'
            )
            lines.append(
                f'          <code class="converter-url-box converter-fingerprint" title="{safe_fp_colon}">{safe_fp_colon}</code>'
            )
            if updated_at:
                lines.append(
                    f'          <div class="news-date">Updated: {html.escape(updated_at, quote=True)}</div>'
                )
            lines.append('          <div class="converter-actions">')
            lines.append(
                f'            <a class="btn btn-primary btn-sm" href="{safe_uri}">Add to F-Droid / Droid-ify</a>'
            )
            lines.append(
                f'            <a class="btn btn-sm" href="{safe_url}/index-v2.json" target="_blank" rel="noopener noreferrer">index-v2.json</a>'
            )
            lines.append(
                f'            <button class="btn btn-sm" type="button" data-copy-fingerprint data-copy-value="{safe_fp_colon}" aria-label="Copy SHA-256 fingerprint">Copy SHA-256</button>'
            )
            lines.append("          </div>")
        else:
            lines.append(
                '          <p class="news-empty">Pending first automated publish to initialize the signed repository index.</p>'
            )
        lines.append("        </div>")

    lines.extend(
        [
            "      </div>",
            "    </details>",
            f"    {FDROID_END_MARKER}",
        ]
    )
    return "\n".join(lines)


def bake_fdroid_index_html(index_path: pathlib.Path, channels_state: dict[str, Any]) -> None:
    content = index_path.read_text(encoding="utf-8")
    rendered = "    " + render_fdroid_section_html(channels_state)
    start_idx = content.find(FDROID_START_MARKER)
    end_idx = content.find(FDROID_END_MARKER)
    if start_idx != -1 and end_idx != -1 and end_idx >= start_idx:
        end_pos = end_idx + len(FDROID_END_MARKER)
        line_start = content.rfind("\n", 0, start_idx)
        replace_start = line_start + 1 if line_start != -1 else 0
        updated = content[:replace_start] + rendered + content[end_pos:]
    elif GETTING_STARTED_ANCHOR in content:
        updated = content.replace(
            GETTING_STARTED_ANCHOR,
            rendered.lstrip() + "\n    " + GETTING_STARTED_ANCHOR,
            1,
        )
    elif MAIN_END_ANCHOR in content:
        updated = content.replace(MAIN_END_ANCHOR, rendered + "\n  " + MAIN_END_ANCHOR, 1)
    else:
        raise ValueError(f"Could not find insertion anchor in {index_path}")
    index_path.write_text(updated, encoding="utf-8")


def main(argv: list[str] | None = None) -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--pages-dir", required=True, type=pathlib.Path)
    parser.add_argument("--source-dir", required=True, type=pathlib.Path)
    parser.add_argument("--work-dir", required=True, type=pathlib.Path)
    parser.add_argument("--channel", required=True, choices=sorted(CHANNELS))
    parser.add_argument("--apk-path", required=True, type=pathlib.Path)
    parser.add_argument("--keystore-path", required=True, type=pathlib.Path)
    parser.add_argument("--keystore-pass-env", default="FDROID_KEYSTORE_PASSWORD")
    parser.add_argument("--key-alias-env", default="FDROID_KEY_ALIAS")
    parser.add_argument("--key-pass-env", default="FDROID_KEY_PASSWORD")
    parser.add_argument("--max-apks", type=int, default=0)
    parser.add_argument("--release-tag", default="")
    parser.add_argument("--codename", default="")
    parser.add_argument("--release-url", default="")
    parser.add_argument("--version-code", default="")
    parser.add_argument("--version-name", default="")
    parser.add_argument("--release-notes-file", type=pathlib.Path, default=None)
    args = parser.parse_args(argv)

    spec = CHANNELS[args.channel]
    max_apks = args.max_apks if args.max_apks > 0 else spec.default_max_apks
    if not args.apk_path.is_file():
        raise FileNotFoundError(f"Signed APK not found: {args.apk_path}")
    if not args.keystore_path.is_file():
        raise FileNotFoundError(f"Keystore file not found: {args.keystore_path}")

    keystore_pass = os.environ.get(args.keystore_pass_env, "")
    key_alias = os.environ.get(args.key_alias_env, "").strip()
    key_pass = os.environ.get(args.key_pass_env, "")
    for env_name, val in (
        (args.keystore_pass_env, keystore_pass),
        (args.key_alias_env, key_alias),
        (args.key_pass_env, key_pass),
    ):
        if not val:
            raise RuntimeError(f"Missing required environment variable: {env_name}")

    os.chmod(args.keystore_path, 0o600)
    env = build_fdroid_env()

    aapt_vc, aapt_vn = extract_apk_metadata_via_aapt(args.apk_path, env)
    parsed_vc = int(args.version_code.strip()) if args.version_code.strip().isdigit() else None
    version_code = parsed_vc or aapt_vc
    version_name = args.version_name.strip() or (aapt_vn or "") or args.release_tag.strip()

    release_notes = ""
    if args.release_notes_file and args.release_notes_file.is_file():
        release_notes = args.release_notes_file.read_text(encoding="utf-8")

    work_dir = args.work_dir
    if work_dir.exists():
        shutil.rmtree(work_dir)
    work_dir.mkdir(parents=True, exist_ok=True)
    work_repo_dir = work_dir / "repo"

    existing_repo_dir = args.pages_dir / spec.subdir / "repo"
    staged_apk, removed_apks = stage_and_prune_repo(
        existing_repo_dir=existing_repo_dir,
        work_repo_dir=work_repo_dir,
        apk_path=args.apk_path,
        spec=spec,
        max_apks=max_apks,
        version_code=version_code,
    )
    print(f"Staged APK for {spec.channel}: {staged_apk.name} (pruned {len(removed_apks)} old APKs)")

    source_icon = args.source_dir / "app" / "src" / "main" / "res" / "drawable" / "ic_launcher_slime_pencil.png"
    write_channel_metadata(
        work_dir=work_dir,
        spec=spec,
        source_icon=source_icon,
        version_code=version_code,
        version_name=version_name,
        release_tag=args.release_tag.strip(),
        codename=args.codename.strip(),
        release_url=args.release_url.strip(),
        release_notes=release_notes,
    )

    sdk_root = env.get("ANDROID_HOME") or env.get("ANDROID_SDK_ROOT")
    sdk_path = pathlib.Path(sdk_root) if sdk_root else None
    write_fdroid_config(
        work_dir=work_dir,
        spec=spec,
        keystore_path=args.keystore_path,
        keystore_pass=keystore_pass,
        key_alias=key_alias,
        key_pass=key_pass,
        sdk_path=sdk_path,
    )

    fingerprint_hex = extract_keystore_sha256(
        keystore_path=args.keystore_path,
        key_alias=key_alias,
        keystore_pass_env=args.keystore_pass_env,
        env=env,
    )

    fdroid_bin = shutil.which("fdroid", path=env.get("PATH"))
    if not fdroid_bin:
        raise RuntimeError("fdroid CLI not found on PATH; install fdroidserver before running.")
    proc = subprocess.run(
        [fdroid_bin, "update", "--verbose"],
        cwd=str(work_dir),
        env=env,
        check=False,
    )
    if proc.returncode != 0:
        raise RuntimeError(f"fdroid update failed with exit code {proc.returncode}")

    dest_repo_dir = args.pages_dir / spec.subdir / "repo"
    sync_repo_dir(work_repo_dir=work_repo_dir, dest_repo_dir=dest_repo_dir)

    state_path = args.pages_dir / CHANNELS_STATE_FILENAME
    state = load_channels_state(state_path)
    latest_label = args.release_tag.strip() or version_name or (f"build {version_code}" if version_code else "")
    state[spec.channel] = {
        "package_id": spec.package_id,
        "repo_url": spec.repo_url,
        "fdroidrepos_url": build_fdroidrepos_uri(spec.repo_url, fingerprint_hex),
        "fingerprint_sha256": fingerprint_hex,
        "fingerprint_colon": format_fingerprint_colons(fingerprint_hex),
        "latest_version": latest_label,
        "version_code": version_code,
        "updated_at": dt.datetime.now(dt.timezone.utc).date().isoformat(),
    }
    save_channels_state(state_path, state)
    bake_fdroid_index_html(args.pages_dir / "index.html", state)
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
