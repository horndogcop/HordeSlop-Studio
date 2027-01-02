#!/usr/bin/env python3
"""Unit tests for scripts/publish_fdroid_repo.py."""

from __future__ import annotations

import base64
import os
import pathlib
import sys
import tempfile
import unittest

sys.path.insert(0, str(pathlib.Path(__file__).resolve().parent))
import publish_fdroid_repo as pfr  # noqa: E402


SAMPLE_INDEX_HTML = """<!DOCTYPE html>
<html lang="en">
<body>
  <main class="container">
    <!-- NEWS_SECTION_START -->
    <section id="news-section" class="card news-card">
      <p>Sample News</p>
    </section>
    <!-- NEWS_SECTION_END -->
    <section class="hero">
      <h1>HordeSlop Studio</h1>
    </section>
    <section class="card">
      <h2>Getting Started</h2>
      <p>Existing getting started content.</p>
    </section>
    <footer class="footer">
      <a href="./.well-known/assetlinks.json">assetlinks</a>
    </footer>
  </main>
</body>
</html>
"""


class PublishFdroidRepoTests(unittest.TestCase):
    def test_fingerprint_parsing_and_uri_generation(self) -> None:
        keytool_out = """
        Alias name: fdroid-release
        Certificate fingerprints:
                 SHA1: 11:22:33:44:55:66:77:88:99:00:AA:BB:CC:DD:EE:FF:11:22:33:44
                 SHA256: ab:cd:ef:01:23:45:67:89:ab:cd:ef:01:23:45:67:89:ab:cd:ef:01:23:45:67:89:ab:cd:ef:01:23:45:67:89
        """
        fp = pfr.parse_sha256_from_keytool_output(keytool_out)
        self.assertEqual(
            fp,
            "ABCDEF0123456789ABCDEF0123456789ABCDEF0123456789ABCDEF0123456789",
        )
        self.assertEqual(
            pfr.format_fingerprint_colons(fp),
            "AB:CD:EF:01:23:45:67:89:AB:CD:EF:01:23:45:67:89:AB:CD:EF:01:23:45:67:89:AB:CD:EF:01:23:45:67:89",
        )
        self.assertEqual(
            pfr.build_fdroidrepos_uri("https://horndogcop.github.io/HordeSlop-Studio/fdroid/repo", fp),
            "fdroidrepos://horndogcop.github.io/HordeSlop-Studio/fdroid/repo?fingerprint="
            "ABCDEF0123456789ABCDEF0123456789ABCDEF0123456789ABCDEF0123456789",
        )

    def test_prune_apk_files_keeps_newest_and_protected(self) -> None:
        with tempfile.TemporaryDirectory() as tmp:
            repo_dir = pathlib.Path(tmp)
            names = [
                "hordeslop-studio-debug-100.apk",
                "hordeslop-studio-debug-200.apk",
                "hordeslop-studio-debug-300.apk",
                "hordeslop-studio-debug-400.apk",
            ]
            for name in names:
                (repo_dir / name).write_bytes(b"apk")
                (repo_dir / (name + ".idsig")).write_bytes(b"sig")
            (repo_dir / "index-v2.json").write_text("{}", encoding="utf-8")

            removed = pfr.prune_apk_files(
                repo_dir=repo_dir,
                max_keep=2,
                protected_names={"hordeslop-studio-debug-400.apk"},
            )
            self.assertEqual(
                set(removed),
                {"hordeslop-studio-debug-100.apk", "hordeslop-studio-debug-200.apk"},
            )
            self.assertTrue((repo_dir / "hordeslop-studio-debug-300.apk").exists())
            self.assertTrue((repo_dir / "hordeslop-studio-debug-400.apk").exists())
            self.assertFalse((repo_dir / "hordeslop-studio-debug-100.apk.idsig").exists())
            self.assertTrue((repo_dir / "index-v2.json").exists())

    def test_stage_and_prune_debug_uses_version_code_filename(self) -> None:
        with tempfile.TemporaryDirectory() as tmp:
            root = pathlib.Path(tmp)
            existing = root / "pages" / "fdroid-debug" / "repo"
            existing.mkdir(parents=True)
            (existing / "hordeslop-studio-debug-1001.apk").write_bytes(b"old1")
            (existing / "hordeslop-studio-debug-1002.apk").write_bytes(b"old2")
            (existing / "hordeslop-studio-debug.apk").write_bytes(b"legacy")

            apk_in = root / "hordeslop-studio-debug.apk"
            apk_in.write_bytes(b"new-signed-apk-bytes")

            work_repo = root / "work" / "repo"
            staged, removed = pfr.stage_and_prune_repo(
                existing_repo_dir=existing,
                work_repo_dir=work_repo,
                apk_path=apk_in,
                spec=pfr.CHANNELS["debug"],
                max_apks=2,
                version_code=1003,
            )
            self.assertEqual(staged.name, "hordeslop-studio-debug-1003.apk")
            self.assertEqual(staged.read_bytes(), b"new-signed-apk-bytes")
            self.assertFalse((work_repo / "hordeslop-studio-debug.apk").exists())
            self.assertEqual(removed, ["hordeslop-studio-debug-1001.apk"])
            self.assertTrue((work_repo / "hordeslop-studio-debug-1002.apk").exists())
            self.assertTrue((work_repo / "hordeslop-studio-debug-1003.apk").exists())

    def test_write_channel_metadata_and_config_permissions(self) -> None:
        with tempfile.TemporaryDirectory() as tmp:
            root = pathlib.Path(tmp)
            work_dir = root / "work"
            work_dir.mkdir()
            icon = root / "ic_launcher_slime_pencil.png"
            icon.write_bytes(
                base64.b64decode(
                    "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mNk+A8AAQUBAScY42YAAAAASUVORK5CYII="
                )
            )
            keystore = root / "fdroid.keystore"
            keystore.write_bytes(b"ks")

            spec = pfr.CHANNELS["release"]
            pfr.write_channel_metadata(
                work_dir=work_dir,
                spec=spec,
                source_icon=icon,
                version_code=1200,
                version_name="1.2.0",
                release_tag="v1.2.0",
                codename="Fluffy Llama",
                release_url="https://github.com/horndogcop/HordeSlop-Studio/releases/tag/v1.2.0",
                release_notes="Added F-Droid repository support.",
            )
            cfg = pfr.write_fdroid_config(
                work_dir=work_dir,
                spec=spec,
                keystore_path=keystore,
                keystore_pass="p'ass",
                key_alias="release-alias",
                key_pass="k'pass",
                sdk_path=pathlib.Path("/opt/android-sdk"),
            )
            short_desc = (
                work_dir / "metadata" / "net.hordeslop.studio" / "en-US" / "short_description.txt"
            ).read_text(encoding="utf-8").strip()
            self.assertLessEqual(len(short_desc), 80)
            changelog = (
                work_dir / "metadata" / "net.hordeslop.studio" / "en-US" / "changelogs" / "1200.txt"
            ).read_text(encoding="utf-8").strip()
            self.assertIn("v1.2.0 (Fluffy Llama)", changelog)
            self.assertLessEqual(len(changelog), 500)
            self.assertTrue((work_dir / "repo" / "icons" / "icon.png").is_file())
            self.assertIn("embedded shared AI Horde API key", (work_dir / "metadata" / "net.hordeslop.studio.yml").read_text(encoding="utf-8"))
            cfg_text = cfg.read_text(encoding="utf-8")
            self.assertIn("keystorepass: 'p''ass'", cfg_text)
            self.assertEqual(os.stat(cfg).st_mode & 0o777, 0o600)

    def test_bake_fdroid_index_html_inserts_and_updates_idempotently(self) -> None:
        with tempfile.TemporaryDirectory() as tmp:
            index_path = pathlib.Path(tmp) / "index.html"
            index_path.write_text(SAMPLE_INDEX_HTML, encoding="utf-8")

            state = {
                "release": {
                    "fingerprint_sha256": "A" * 64,
                    "latest_version": "v1.2.0",
                    "updated_at": "2027-01-02",
                }
            }
            pfr.bake_fdroid_index_html(index_path, state)
            first_pass = index_path.read_text(encoding="utf-8")
            self.assertIn(pfr.FDROID_START_MARKER, first_pass)
            self.assertIn(pfr.FDROID_END_MARKER, first_pass)
            self.assertIn("<!-- NEWS_SECTION_START -->", first_pass)
            self.assertIn("Sample News", first_pass)
            self.assertIn("https://horndogcop.github.io/HordeSlop-Studio/fdroid/repo", first_pass)
            self.assertIn("fdroidrepos://horndogcop.github.io/HordeSlop-Studio/fdroid/repo?fingerprint=" + ("A" * 64), first_pass)
            self.assertIn(
                '<details id="fdroid-section" class="card collapsible-section">',
                first_pass,
            )
            self.assertNotIn('<details id="fdroid-section" class="card collapsible-section" open>', first_pass)
            summary = first_pass.split('<summary class="news-header">', 1)[1].split("</summary>", 1)[0]
            self.assertIn('<h2 id="fdroid-heading">F-Droid &amp; Obtainium Repositories</h2>', summary)
            self.assertIn('<span class="pill-badge pill-teal">Signed APK Channels</span>', summary)
            full_fingerprint = pfr.format_fingerprint_colons("A" * 64)
            self.assertIn(
                f'<code class="converter-url-box converter-fingerprint" title="{full_fingerprint}">{full_fingerprint}</code>',
                first_pass,
            )
            self.assertIn(
                f'<button class="btn btn-sm" type="button" data-copy-fingerprint data-copy-value="{full_fingerprint}" aria-label="Copy SHA-256 fingerprint">Copy SHA-256</button>',
                first_pass,
            )
            self.assertEqual(first_pass.count("data-copy-fingerprint"), 1)
            actions = first_pass.split('<div class="converter-actions">', 1)[1].split("</div>", 1)[0]
            self.assertIn(
                "fdroidrepos://horndogcop.github.io/HordeSlop-Studio/fdroid/repo?fingerprint=" + ("A" * 64),
                actions,
            )
            self.assertIn(
                'href="https://horndogcop.github.io/HordeSlop-Studio/fdroid/repo/index-v2.json"',
                actions,
            )
            self.assertIn(f'data-copy-value="{full_fingerprint}"', actions)
            self.assertIn("Pending first automated publish", first_pass)

            state["debug"] = {
                "fingerprint_sha256": "B" * 64,
                "latest_version": "1.2.0-debug",
                "updated_at": "2027-01-02",
            }
            pfr.bake_fdroid_index_html(index_path, state)
            second_pass = index_path.read_text(encoding="utf-8")
            self.assertEqual(second_pass.count(pfr.FDROID_START_MARKER), 1)
            self.assertIn("fdroidrepos://horndogcop.github.io/HordeSlop-Studio/fdroid-debug/repo?fingerprint=" + ("B" * 64), second_pass)
            self.assertNotIn("Pending first automated publish", second_pass)
            self.assertEqual(second_pass.count("data-copy-fingerprint"), 2)
            self.assertIn(f'data-copy-value="{pfr.format_fingerprint_colons("B" * 64)}"', second_pass)
            self.assertIn('<a href="./.well-known/assetlinks.json">assetlinks</a>', second_pass)

            # Re-baking identical state is strictly idempotent.
            pfr.bake_fdroid_index_html(index_path, state)
            self.assertEqual(index_path.read_text(encoding="utf-8"), second_pass)

    def test_fdroid_section_escapes_state_fields(self) -> None:
        rendered = pfr.render_fdroid_section_html(
            {
                "release": {
                    "fingerprint_sha256": "A" * 64,
                    "latest_version": 'v1.2.0 <img src=x onerror="alert(1)">',
                    "updated_at": '2027-01-02 & <script>alert("date")</script>',
                }
            }
        )

        self.assertNotIn('<img src=x onerror="alert(1)">', rendered)
        self.assertNotIn('<script>alert("date")</script>', rendered)
        self.assertIn(
            "v1.2.0 &lt;img src=x onerror=&quot;alert(1)&quot;&gt;",
            rendered,
        )
        self.assertIn(
            "2027-01-02 &amp; &lt;script&gt;alert(&quot;date&quot;)&lt;/script&gt;",
            rendered,
        )

    def test_sync_repo_dir_does_not_leak_config_or_other_files(self) -> None:
        with tempfile.TemporaryDirectory() as tmp:
            root = pathlib.Path(tmp)
            work_dir = root / "work"
            (work_dir / "repo").mkdir(parents=True)
            (work_dir / "repo" / "index-v2.json").write_text("{}", encoding="utf-8")
            (work_dir / "config.yml").write_text("keystorepass: secret\n", encoding="utf-8")

            pages_dir = root / "pages"
            pages_dir.mkdir()
            (pages_dir / ".nojekyll").write_text("", encoding="utf-8")
            dest_repo = pages_dir / "fdroid" / "repo"
            pfr.sync_repo_dir(work_dir / "repo", dest_repo)

            self.assertTrue((dest_repo / "index-v2.json").is_file())
            self.assertFalse((pages_dir / "fdroid" / "config.yml").exists())
            self.assertTrue((pages_dir / ".nojekyll").is_file())


if __name__ == "__main__":
    unittest.main()
