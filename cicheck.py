#!/usr/bin/env python3
"""cicheck: Inspect local git state and fetch/cache GitHub Actions CI logs."""

from __future__ import annotations

import argparse
from dataclasses import dataclass
from datetime import datetime, timezone
import hashlib
import io
import json
import os
from pathlib import Path
import re
import subprocess
import sys
import tempfile
from typing import Any
import urllib.error
import urllib.parse
import urllib.request
import zipfile


GITHUB_API_BASE = "https://api.github.com"
GITHUB_API_VERSION = "2022-11-28"
USER_AGENT = "cicheck/1.0"

_REPO_RE = re.compile(r"^[A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+$")
_GITHUB_URL_RE = re.compile(
    r"^(?:https?://|ssh://|git://)?(?:[^@]+@)?github\.com[:/](?P<owner>[^/]+)/(?P<repo>[^/]+?)(?:\.git)?/?$"
)


class CICheckError(Exception):
    """Domain error with a clean user-facing message."""


@dataclass(frozen=True)
class TargetSpec:
    """Resolved GitHub repository, branch, commit, and CI run target."""

    repo: str | None
    branch: str | None
    commit: str | None
    run: str | None


def _run_cmd(
    args: list[str],
    *,
    cwd: Path | None = None,
    check: bool = True,
) -> subprocess.CompletedProcess[str]:
    """Run a subprocess with stdout/stderr captured so nothing leaks to stdout."""
    proc = subprocess.run(
        args,
        cwd=str(cwd) if cwd else None,
        stdout=subprocess.PIPE,
        stderr=subprocess.PIPE,
        text=True,
        check=False,
    )
    if check and proc.returncode != 0:
        err = proc.stderr.strip() or proc.stdout.strip() or f"Command failed: {' '.join(args)}"
        raise CICheckError(err)
    return proc


def _ensure_git_repo(cwd: Path) -> None:
    proc = _run_cmd(["git", "rev-parse", "--is-inside-work-tree"], cwd=cwd, check=False)
    if proc.returncode != 0 or proc.stdout.strip().lower() != "true":
        raise CICheckError("Current directory is not inside a git repository.")


def normalize_repo(repo_value: str) -> str:
    """Normalize a GitHub repo slug or URL into 'owner/repo'."""
    val = repo_value.strip()
    match = _GITHUB_URL_RE.match(val)
    if match:
        return f"{match.group('owner')}/{match.group('repo')}"
    if val.endswith(".git"):
        val = val[:-4]
    if _REPO_RE.match(val):
        return val
    raise CICheckError(f"Invalid GitHub repository specification: {repo_value!r}")


def get_current_branch(cwd: Path) -> str | None:
    """Return current local git branch name, or None if HEAD is detached."""
    proc = _run_cmd(["git", "rev-parse", "--abbrev-ref", "HEAD"], cwd=cwd, check=False)
    if proc.returncode != 0:
        return None
    branch = proc.stdout.strip()
    if not branch or branch == "HEAD":
        return None
    return branch


def get_current_commit(cwd: Path) -> str | None:
    """Return current HEAD commit SHA, or None if unavailable."""
    proc = _run_cmd(["git", "rev-parse", "HEAD"], cwd=cwd, check=False)
    if proc.returncode != 0:
        return None
    sha = proc.stdout.strip()
    return sha or None


def get_upstream_ref(cwd: Path, branch: str | None = None) -> str | None:
    """Return configured upstream ref (e.g., 'origin/main') if present."""
    ref = f"{branch}@{{u}}" if branch else "@{u}"
    proc = _run_cmd(
        ["git", "rev-parse", "--abbrev-ref", "--symbolic-full-name", ref],
        cwd=cwd,
        check=False,
    )
    if proc.returncode != 0:
        return None
    upstream = proc.stdout.strip()
    return upstream or None


def get_repo_from_git(cwd: Path, preferred_remote: str | None = None) -> str | None:
    """Infer 'owner/repo' from git remotes."""
    remotes_to_try: list[str] = []
    if preferred_remote:
        remotes_to_try.append(preferred_remote)
    upstream = get_upstream_ref(cwd)
    if upstream and "/" in upstream:
        remotes_to_try.append(upstream.split("/", 1)[0])
    remotes_to_try.append("origin")

    seen: set[str] = set()
    for remote in remotes_to_try:
        if remote in seen:
            continue
        seen.add(remote)
        proc = _run_cmd(["git", "remote", "get-url", remote], cwd=cwd, check=False)
        if proc.returncode == 0 and proc.stdout.strip():
            try:
                return normalize_repo(proc.stdout.strip())
            except CICheckError:
                continue

    proc = _run_cmd(["git", "remote"], cwd=cwd, check=False)
    if proc.returncode == 0:
        for remote in proc.stdout.splitlines():
            remote = remote.strip()
            if not remote or remote in seen:
                continue
            url_proc = _run_cmd(["git", "remote", "get-url", remote], cwd=cwd, check=False)
            if url_proc.returncode == 0 and url_proc.stdout.strip():
                try:
                    return normalize_repo(url_proc.stdout.strip())
                except CICheckError:
                    continue
    return None


def find_remote_for_repo(cwd: Path, target_repo: str) -> str:
    """Find local git remote name matching target_repo, or fallback to upstream/origin."""
    proc = _run_cmd(["git", "remote"], cwd=cwd, check=False)
    if proc.returncode == 0:
        for remote in proc.stdout.splitlines():
            remote = remote.strip()
            if not remote:
                continue
            url_proc = _run_cmd(["git", "remote", "get-url", remote], cwd=cwd, check=False)
            if url_proc.returncode == 0 and url_proc.stdout.strip():
                try:
                    if normalize_repo(url_proc.stdout.strip()).lower() == target_repo.lower():
                        return remote
                except CICheckError:
                    continue
    return "origin"


def get_cache_dir(cwd: Path) -> Path:
    """Return a cache directory outside cwd using $XDG_CACHE_HOME, $TMP, $TEMP, or system tmp."""
    cwd_resolved = cwd.resolve()
    candidates = [
        os.environ.get("XDG_CACHE_HOME"),
        os.environ.get("TMP"),
        os.environ.get("TEMP"),
        os.environ.get("TMPDIR"),
        tempfile.gettempdir(),
    ]
    for raw in candidates:
        if not raw:
            continue
        path = Path(raw).expanduser()
        try:
            resolved = path.resolve()
        except OSError:
            continue
        if resolved == cwd_resolved or cwd_resolved in resolved.parents:
            continue
        return resolved / "cicheck"
    return Path(tempfile.gettempdir()) / "cicheck"


def _slug(value: str) -> str:
    return re.sub(r"[^A-Za-z0-9_.-]+", "_", value)


def _atomic_write_json(path: Path, data: Any) -> None:
    path.parent.mkdir(parents=True, exist_ok=True)
    fd, tmp_name = tempfile.mkstemp(prefix=".tmp_", suffix=".json", dir=str(path.parent))
    try:
        with os.fdopen(fd, "w", encoding="utf-8") as handle:
            json.dump(data, handle, indent=2)
            handle.write("\n")
        os.replace(tmp_name, path)
    except Exception:
        try:
            os.unlink(tmp_name)
        except OSError:
            pass
        raise


def _load_json(path: Path) -> Any:
    with path.open("r", encoding="utf-8") as handle:
        return json.load(handle)


def _index_path(cache_dir: Path) -> Path:
    return cache_dir / "index.json"


def _load_index(cache_dir: Path) -> dict[str, Any]:
    path = _index_path(cache_dir)
    if not path.exists():
        return {"by_repo": {}, "latest": None}
    try:
        data = _load_json(path)
        if isinstance(data, dict):
            data.setdefault("by_repo", {})
            data.setdefault("latest", None)
            return data
    except (OSError, json.JSONDecodeError):
        pass
    return {"by_repo": {}, "latest": None}


def save_cache_entry(cache_dir: Path, entry: dict[str, Any]) -> Path:
    """Persist a CI run entry to cache_dir and update lookup indices."""
    entries_dir = cache_dir / "entries"
    entries_dir.mkdir(parents=True, exist_ok=True)

    repo = entry["repo"]
    branch = entry["branch"]
    commit = entry["commit"]
    run_id = str(entry["run_id"])
    run_number = str(entry["run_number"])

    key_hash = hashlib.sha256(f"{repo}:{run_id}".encode("utf-8")).hexdigest()[:12]
    filename = f"{_slug(repo)}__{run_id}_{key_hash}.json"
    entry_path = entries_dir / filename
    _atomic_write_json(entry_path, entry)

    index = _load_index(cache_dir)
    repo_bucket = index["by_repo"].setdefault(
        repo,
        {
            "latest": None,
            "by_branch": {},
            "by_commit": {},
            "by_run_id": {},
            "by_run_number": {},
        },
    )
    repo_bucket["latest"] = filename
    if branch:
        repo_bucket["by_branch"][branch] = filename
    if commit:
        repo_bucket["by_commit"][commit] = filename
    repo_bucket["by_run_id"][run_id] = filename
    repo_bucket["by_run_number"][run_number] = filename
    index["latest"] = filename
    _atomic_write_json(_index_path(cache_dir), index)
    return entry_path


def load_cache_entry(cache_dir: Path, target: TargetSpec) -> dict[str, Any]:
    """Load the best matching cached CI run entry for target."""
    index = _load_index(cache_dir)
    entries_dir = cache_dir / "entries"
    filename: str | None = None

    if target.repo and target.repo in index.get("by_repo", {}):
        bucket = index["by_repo"][target.repo]
        if target.run:
            run_str = str(target.run)
            filename = bucket.get("by_run_id", {}).get(run_str) or bucket.get(
                "by_run_number", {}
            ).get(run_str)
            if not filename:
                raise CICheckError(
                    f"No cached CI run {run_str!r} found for repository {target.repo}."
                )
        elif target.commit:
            by_commit = bucket.get("by_commit", {})
            filename = by_commit.get(target.commit)
            if not filename:
                matches = [v for k, v in by_commit.items() if k.startswith(target.commit)]
                if len(matches) == 1:
                    filename = matches[0]
            if not filename:
                raise CICheckError(
                    f"No cached CI run found for commit {target.commit!r} in {target.repo}."
                )
        elif target.branch:
            filename = bucket.get("by_branch", {}).get(target.branch) or bucket.get("latest")
        else:
            filename = bucket.get("latest")
    elif not target.repo:
        filename = index.get("latest")
    else:
        raise CICheckError(f"No cached CI results found for repository {target.repo}.")

    if not filename:
        raise CICheckError("No cached CI results found.")

    entry_path = entries_dir / filename
    if not entry_path.exists():
        raise CICheckError("Cached CI entry file is missing.")
    return _load_json(entry_path)


def action_git_status(cwd: Path) -> str:
    """Run git status and return its output."""
    _ensure_git_repo(cwd)
    proc = _run_cmd(["git", "status"], cwd=cwd)
    return proc.stdout.rstrip("\n")


def action_untracked_files(cwd: Path) -> list[str]:
    """Return list of untracked files in the working tree."""
    _ensure_git_repo(cwd)
    proc = _run_cmd(["git", "ls-files", "--others", "--exclude-standard"], cwd=cwd)
    return [line for line in proc.stdout.splitlines() if line]


def _git_commit_exists(cwd: Path, commit: str) -> bool:
    proc = _run_cmd(["git", "cat-file", "-e", f"{commit}^{{commit}}"], cwd=cwd, check=False)
    return proc.returncode == 0


def _git_commit_count_between(cwd: Path, base_sha: str, head_sha: str) -> int:
    proc = _run_cmd(["git", "rev-list", "--count", f"{base_sha}..{head_sha}"], cwd=cwd)
    return int(proc.stdout.strip())


def _find_best_remote_merge_base(
    cwd: Path,
    local_sha: str,
    remote_name: str,
    remote_ref: str,
) -> str | None:
    """Find the closest merge-base between local_sha and any local remote-tracking ref."""
    refs: list[str] = []
    if _run_cmd(["git", "rev-parse", "--verify", remote_ref], cwd=cwd, check=False).returncode == 0:
        refs.append(remote_ref)
    for_each = _run_cmd(
        ["git", "for-each-ref", "--format=%(refname)", f"refs/remotes/{remote_name}"],
        cwd=cwd,
        check=False,
    )
    if for_each.returncode == 0:
        for line in for_each.stdout.splitlines():
            ref = line.strip()
            if ref and ref not in refs:
                refs.append(ref)

    best_base: str | None = None
    best_dist: int | None = None
    seen_bases: set[str] = set()
    for ref in refs:
        mb_proc = _run_cmd(["git", "merge-base", local_sha, ref], cwd=cwd, check=False)
        if mb_proc.returncode != 0:
            continue
        mb = mb_proc.stdout.strip()
        if not mb or mb in seen_bases:
            continue
        seen_bases.add(mb)
        dist = _git_commit_count_between(cwd, mb, local_sha)
        if best_dist is None or dist < best_dist:
            best_dist = dist
            best_base = mb
    return best_base


def _github_compare_commits(
    repo: str,
    base_sha: str,
    head_sha: str,
    token: str | None,
) -> tuple[int, int] | None:
    """Return (behind_by, ahead_by) from GitHub compare API, or None on HTTP 404."""
    url = f"{GITHUB_API_BASE}/repos/{repo}/compare/{base_sha}...{head_sha}"
    try:
        data = _github_get_json(url, token)
    except CICheckError as exc:
        if "HTTP 404" in str(exc):
            return None
        raise
    behind_by = int(data.get("behind_by", 0))
    ahead_by = int(data.get("ahead_by", 0))
    return behind_by, ahead_by


def _compare_local_and_remote_via_github(
    cwd: Path,
    *,
    repo: str,
    local_branch: str,
    local_sha: str,
    remote_branch_name: str,
    remote_name: str,
    remote_ref: str,
) -> tuple[int, int]:
    """Compute (local_ahead, remote_ahead) against GitHub without running git fetch."""
    token = _get_github_token()
    branch_url = (
        f"{GITHUB_API_BASE}/repos/{repo}/branches/"
        f"{urllib.parse.quote(remote_branch_name, safe='')}"
    )
    branch_data = _github_get_json(branch_url, token)
    remote_sha = branch_data.get("commit", {}).get("sha")
    if not remote_sha:
        raise CICheckError(f"Could not determine head SHA for {repo}:{remote_branch_name}.")

    if local_sha == remote_sha:
        return 0, 0

    if _git_commit_exists(cwd, remote_sha):
        counts_proc = _run_cmd(
            ["git", "rev-list", "--left-right", "--count", f"{local_sha}...{remote_sha}"],
            cwd=cwd,
        )
        parts = counts_proc.stdout.strip().split()
        if len(parts) != 2:
            raise CICheckError(f"Unexpected git rev-list output: {counts_proc.stdout!r}")
        return int(parts[0]), int(parts[1])

    direct = _github_compare_commits(repo, local_sha, remote_sha, token)
    if direct is not None:
        return direct

    # local_sha is not on GitHub (local unpushed commits); find newest ancestor on GitHub.
    mb = _find_best_remote_merge_base(cwd, local_sha, remote_name, remote_ref)
    if mb:
        mb_res = _github_compare_commits(repo, mb, remote_sha, token)
        if mb_res is not None:
            fp_proc = _run_cmd(
                ["git", "rev-list", "--first-parent", f"{mb}..{local_sha}"],
                cwd=cwd,
            )
            commits = [line.strip() for line in fp_proc.stdout.splitlines() if line.strip()]
            commits.append(mb)
            lo = 0
            hi = len(commits) - 1
            best_res = mb_res
            while hi - lo > 1:
                mid = (lo + hi) // 2
                res = _github_compare_commits(repo, commits[mid], remote_sha, token)
                if res is not None:
                    hi = mid
                    best_res = res
                else:
                    lo = mid
            extra = _git_commit_count_between(cwd, commits[hi], local_sha)
            return best_res[0] + extra, best_res[1]

    # Fallback when no local remote-tracking ref provides a known base.
    hist_proc = _run_cmd(
        ["git", "rev-list", "--first-parent", "-n", "100", local_sha],
        cwd=cwd,
    )
    history = [line.strip() for line in hist_proc.stdout.splitlines() if line.strip()]
    if len(history) <= 1:
        raise CICheckError(
            f"Could not compare local branch {local_branch!r} with {repo}:{remote_branch_name} on GitHub."
        )

    lo = 0
    hi: int | None = None
    best_res: tuple[int, int] | None = None
    idx = 1
    while idx < len(history):
        res = _github_compare_commits(repo, history[idx], remote_sha, token)
        if res is not None:
            hi = idx
            best_res = res
            break
        lo = idx
        if idx == len(history) - 1:
            break
        idx = min(idx * 2, len(history) - 1)

    if hi is None or best_res is None:
        raise CICheckError(
            f"Could not find a common commit between local branch {local_branch!r} and {repo}:{remote_branch_name} on GitHub."
        )

    while hi - lo > 1:
        mid = (lo + hi) // 2
        res = _github_compare_commits(repo, history[mid], remote_sha, token)
        if res is not None:
            hi = mid
            best_res = res
        else:
            lo = mid

    extra = _git_commit_count_between(cwd, history[hi], local_sha)
    return best_res[0] + extra, best_res[1]


def action_sync_status(
    cwd: Path,
    *,
    repo: str | None,
    branch: str | None,
    cached_only: bool,
) -> dict[str, Any]:
    """Compare local branch against its remote branch using GitHub API (or local cache)."""
    _ensure_git_repo(cwd)
    local_branch = get_current_branch(cwd)
    if not local_branch:
        if branch:
            local_verify = _run_cmd(
                ["git", "rev-parse", "--verify", branch], cwd=cwd, check=False
            )
            local_branch = branch if local_verify.returncode == 0 else "HEAD"
        else:
            raise CICheckError("HEAD is detached and no --branch was specified.")
    else:
        local_verify = _run_cmd(
            ["git", "rev-parse", "--verify", local_branch], cwd=cwd, check=False
        )
        if local_verify.returncode != 0:
            raise CICheckError(f"Local branch {local_branch!r} does not exist.")

    local_sha_proc = _run_cmd(["git", "rev-parse", local_branch], cwd=cwd)
    local_sha = local_sha_proc.stdout.strip()

    upstream = get_upstream_ref(cwd, None if local_branch == "HEAD" else local_branch)
    if repo:
        remote_name = find_remote_for_repo(cwd, repo)
        remote_branch_name = branch or (
            upstream.split("/", 1)[1] if upstream and "/" in upstream else local_branch
        )
        remote_ref = f"{remote_name}/{remote_branch_name}"
    elif branch:
        remote_name = upstream.split("/", 1)[0] if upstream and "/" in upstream else "origin"
        remote_branch_name = branch
        remote_ref = f"{remote_name}/{remote_branch_name}"
    elif upstream:
        remote_name, _, remote_branch_part = upstream.partition("/")
        remote_branch_name = remote_branch_part or local_branch
        remote_ref = upstream if remote_branch_part else f"{remote_name}/{local_branch}"
    else:
        remote_name = "origin"
        remote_branch_name = local_branch
        remote_ref = f"origin/{local_branch}"

    if cached_only:
        remote_verify = _run_cmd(
            ["git", "rev-parse", "--verify", remote_ref], cwd=cwd, check=False
        )
        if remote_verify.returncode != 0:
            raise CICheckError(f"Remote tracking branch {remote_ref!r} not found locally.")

        counts_proc = _run_cmd(
            ["git", "rev-list", "--left-right", "--count", f"{local_branch}...{remote_ref}"],
            cwd=cwd,
        )
        parts = counts_proc.stdout.strip().split()
        if len(parts) != 2:
            raise CICheckError(f"Unexpected git rev-list output: {counts_proc.stdout!r}")
        local_ahead, remote_ahead = int(parts[0]), int(parts[1])
        display_remote = remote_ref
    else:
        target_repo = repo or get_repo_from_git(cwd, preferred_remote=remote_name)
        if not target_repo:
            raise CICheckError("Could not determine GitHub repository. Pass --repo owner/repo.")
        local_ahead, remote_ahead = _compare_local_and_remote_via_github(
            cwd,
            repo=target_repo,
            local_branch=local_branch,
            local_sha=local_sha,
            remote_branch_name=remote_branch_name,
            remote_name=remote_name,
            remote_ref=remote_ref,
        )
        has_local_remote = (
            _run_cmd(["git", "remote", "get-url", remote_name], cwd=cwd, check=False).returncode
            == 0
        )
        display_remote = (
            remote_ref
            if (not repo or has_local_remote)
            else f"{target_repo}:{remote_branch_name}"
        )

    synced = local_ahead == 0 and remote_ahead == 0
    if synced:
        status = "synced"
        more_commits = "none"
        message = f"Synced with {display_remote} (0 local ahead, 0 remote ahead)."
    elif local_ahead > 0 and remote_ahead == 0:
        status = "local_ahead"
        more_commits = "local"
        message = (
            f"Not synced with {display_remote}: local has more commits "
            f"(local ahead by {local_ahead}, remote ahead by 0)."
        )
    elif remote_ahead > 0 and local_ahead == 0:
        status = "remote_ahead"
        more_commits = "remote"
        message = (
            f"Not synced with {display_remote}: remote has more commits "
            f"(local ahead by 0, remote ahead by {remote_ahead})."
        )
    else:
        status = "diverged"
        if local_ahead > remote_ahead:
            more_commits = "local"
            detail = "local has more commits"
        elif remote_ahead > local_ahead:
            more_commits = "remote"
            detail = "remote has more commits"
        else:
            more_commits = "equal"
            detail = "local and remote have equal commit counts"
        message = (
            f"Not synced with {display_remote} (diverged, {detail}): "
            f"local ahead by {local_ahead}, remote ahead by {remote_ahead}."
        )

    return {
        "synced": synced,
        "status": status,
        "more_commits": more_commits,
        "local_branch": local_branch,
        "remote_branch": display_remote,
        "local_ahead": local_ahead,
        "remote_ahead": remote_ahead,
        "message": message,
    }


def _get_github_token() -> str | None:
    for var in ("GITHUB_TOKEN", "GH_TOKEN"):
        token = os.environ.get(var)
        if token and token.strip():
            return token.strip()
    try:
        proc = subprocess.run(
            ["gh", "auth", "token"],
            stdout=subprocess.PIPE,
            stderr=subprocess.DEVNULL,
            text=True,
            check=False,
        )
        if proc.returncode == 0 and proc.stdout.strip():
            return proc.stdout.strip()
    except FileNotFoundError:
        pass
    return None


def _github_request(url: str, token: str | None) -> tuple[bytes, dict[str, str]]:
    headers = {
        "Accept": "application/vnd.github+json",
        "X-GitHub-Api-Version": GITHUB_API_VERSION,
        "User-Agent": USER_AGENT,
    }
    if token:
        headers["Authorization"] = f"Bearer {token}"
    req = urllib.request.Request(url, headers=headers)
    try:
        with urllib.request.urlopen(req, timeout=30) as resp:
            body = resp.read()
            resp_headers = {k.lower(): v for k, v in resp.headers.items()}
            return body, resp_headers
    except urllib.error.HTTPError as exc:
        err_body = exc.read().decode("utf-8", errors="replace")
        msg = f"GitHub API HTTP {exc.code} for {url}"
        try:
            payload = json.loads(err_body)
            if isinstance(payload, dict) and payload.get("message"):
                msg = f"{msg}: {payload['message']}"
        except json.JSONDecodeError:
            if err_body.strip():
                msg = f"{msg}: {err_body.strip()}"
        raise CICheckError(msg) from exc
    except urllib.error.URLError as exc:
        raise CICheckError(f"Network error contacting GitHub API: {exc.reason}") from exc


def _github_get_json(url: str, token: str | None) -> dict[str, Any]:
    body, _ = _github_request(url, token)
    try:
        data = json.loads(body.decode("utf-8"))
    except (UnicodeDecodeError, json.JSONDecodeError) as exc:
        raise CICheckError(f"Invalid JSON from GitHub API ({url}): {exc}") from exc
    if not isinstance(data, dict):
        raise CICheckError(f"Unexpected non-object JSON response from {url}")
    return data


def normalize_ci_status(api_status: str | None, api_conclusion: str | None) -> str:
    """Map GitHub Actions run status/conclusion to 'fail', 'success', or 'ongoing'."""
    if api_status != "completed":
        return "ongoing"
    if api_conclusion == "success":
        return "success"
    return "fail"


def _extract_logs_from_bytes(raw_bytes: bytes) -> dict[str, str]:
    """Extract text logs from a GitHub Actions zip archive or plain text payload."""
    buf = io.BytesIO(raw_bytes)
    if zipfile.is_zipfile(buf):
        buf.seek(0)
        files: dict[str, str] = {}
        with zipfile.ZipFile(buf, "r") as zf:
            for info in sorted(zf.infolist(), key=lambda i: i.filename):
                if info.is_dir():
                    continue
                with zf.open(info, "r") as entry_file:
                    files[info.filename] = entry_file.read().decode("utf-8", errors="replace")
        return files
    return {"run.log": raw_bytes.decode("utf-8", errors="replace")}


def _format_log_files(log_files: dict[str, str]) -> str:
    if not log_files:
        return ""
    if len(log_files) == 1:
        name, text = next(iter(log_files.items()))
        if name == "run.log":
            return text
    sections = []
    for name, text in log_files.items():
        sections.append(f"=== {name} ===\n{text.rstrip()}")
    return "\n\n".join(sections)


def _select_workflow_run(
    target: TargetSpec,
    token: str | None,
) -> dict[str, Any]:
    if not target.repo:
        raise CICheckError("Could not determine GitHub repository. Pass --repo owner/repo.")

    if target.run:
        run_arg = str(target.run).strip()
        direct_url = f"{GITHUB_API_BASE}/repos/{target.repo}/actions/runs/{urllib.parse.quote(run_arg)}"
        try:
            return _github_get_json(direct_url, token)
        except CICheckError as direct_err:
            if "HTTP 404" not in str(direct_err):
                raise

        params: dict[str, str] = {"per_page": "100"}
        if target.branch:
            params["branch"] = target.branch
        if target.commit:
            params["head_sha"] = target.commit
        list_url = f"{GITHUB_API_BASE}/repos/{target.repo}/actions/runs?{urllib.parse.urlencode(params)}"
        listing = _github_get_json(list_url, token)
        for run in listing.get("workflow_runs", []):
            if str(run.get("run_number")) == run_arg or str(run.get("id")) == run_arg:
                return run
        raise CICheckError(f"CI run {run_arg!r} not found in {target.repo}.")

    params = {"per_page": "10"}
    if target.commit:
        params["head_sha"] = target.commit
    if target.branch:
        params["branch"] = target.branch

    list_url = f"{GITHUB_API_BASE}/repos/{target.repo}/actions/runs?{urllib.parse.urlencode(params)}"
    listing = _github_get_json(list_url, token)
    runs = listing.get("workflow_runs", [])
    if not runs:
        scope = []
        if target.branch:
            scope.append(f"branch={target.branch}")
        if target.commit:
            scope.append(f"commit={target.commit}")
        scope_str = ", ".join(scope) if scope else "default scope"
        raise CICheckError(f"No CI runs found in {target.repo} ({scope_str}).")
    return runs[0]


def fetch_and_cache_ci_run(
    cache_dir: Path,
    target: TargetSpec,
) -> dict[str, Any]:
    """Fetch CI run metadata, jobs, and logs from GitHub API and store in cache."""
    token = _get_github_token()
    run_data = _select_workflow_run(target, token)
    run_id = run_data["id"]
    run_number = run_data.get("run_number")
    repo_name = (
        run_data.get("repository", {}).get("full_name")
        or target.repo
    )
    branch_name = run_data.get("head_branch") or target.branch or ""
    commit_sha = run_data.get("head_sha") or target.commit or ""

    jobs_url = f"{GITHUB_API_BASE}/repos/{repo_name}/actions/runs/{run_id}/jobs?per_page=100"
    jobs_data = _github_get_json(jobs_url, token)

    logs_url = f"{GITHUB_API_BASE}/repos/{repo_name}/actions/runs/{run_id}/logs"
    log_files: dict[str, str] = {}
    logs_api_error: str | None = None
    try:
        raw_log_bytes, _ = _github_request(logs_url, token)
        log_files = _extract_logs_from_bytes(raw_log_bytes)
    except CICheckError as exc:
        logs_api_error = str(exc)
        for job in jobs_data.get("jobs", []):
            job_id = job.get("id")
            job_name = job.get("name") or f"job-{job_id}"
            if not job_id:
                continue
            job_log_url = f"{GITHUB_API_BASE}/repos/{repo_name}/actions/jobs/{job_id}/logs"
            try:
                job_bytes, _ = _github_request(job_log_url, token)
                log_files[f"{_slug(job_name)}_{job_id}.txt"] = job_bytes.decode(
                    "utf-8", errors="replace"
                )
            except CICheckError:
                continue

    log_text = _format_log_files(log_files)
    if not log_text and normalize_ci_status(run_data.get("status"), run_data.get("conclusion")) == "ongoing":
        job_lines = []
        for job in jobs_data.get("jobs", []):
            job_lines.append(
                f"Job {job.get('name')} (#{job.get('id')}): {job.get('status')} ({job.get('conclusion') or 'pending'})"
            )
        log_text = "\n".join(job_lines) if job_lines else "(Run is ongoing; logs are not yet available.)"

    entry = {
        "status": normalize_ci_status(run_data.get("status"), run_data.get("conclusion")),
        "api_status": run_data.get("status"),
        "api_conclusion": run_data.get("conclusion"),
        "repo": repo_name,
        "branch": branch_name,
        "commit": commit_sha,
        "run_number": run_number,
        "run_id": run_id,
        "html_url": run_data.get("html_url"),
        "workflow_name": run_data.get("name"),
        "fetched_at": datetime.now(timezone.utc).isoformat(),
        "log": log_text,
        "api_response": {
            "run": run_data,
            "jobs": jobs_data,
            "logs": {
                "files": log_files,
                "error": logs_api_error,
            },
        },
    }
    save_cache_entry(cache_dir, entry)
    return entry


def resolve_target(cwd: Path, args: argparse.Namespace) -> TargetSpec:
    """Resolve repo, branch, commit, and run from explicit flags and local git context."""
    explicit_repo = normalize_repo(args.repo) if args.repo else None
    repo = explicit_repo
    branch = args.branch
    commit = args.commit
    run = args.run

    in_git = _run_cmd(["git", "rev-parse", "--is-inside-work-tree"], cwd=cwd, check=False)
    is_git_repo = in_git.returncode == 0 and in_git.stdout.strip().lower() == "true"

    if is_git_repo:
        git_repo = get_repo_from_git(cwd)
        if repo is None:
            repo = git_repo
        same_repo = explicit_repo is None or (
            git_repo is not None and explicit_repo.lower() == git_repo.lower()
        )
        if branch is None and commit is None and same_repo:
            branch = get_current_branch(cwd)
    return TargetSpec(repo=repo, branch=branch, commit=commit, run=run)


def format_log_block(entry: dict[str, Any]) -> str:
    """Format a CI log entry with all required metadata fields."""
    header = (
        f"Status: {entry.get('status')}\n"
        f"Repository: {entry.get('repo')}\n"
        f"Branch: {entry.get('branch')}\n"
        f"Commit: {entry.get('commit')}\n"
        f"CI Run Number: {entry.get('run_number')}"
    )
    log_body = entry.get("log", "")
    if log_body:
        return f"{header}\n\n{log_body}"
    return header


def format_ci_summary(entry: dict[str, Any]) -> str:
    """Format CI metadata summary without full log body."""
    return (
        f"Status: {entry.get('status')}\n"
        f"Repository: {entry.get('repo')}\n"
        f"Branch: {entry.get('branch')}\n"
        f"Commit: {entry.get('commit')}\n"
        f"CI Run Number: {entry.get('run_number')}"
    )


def build_log_dict(entry: dict[str, Any], *, include_log: bool) -> dict[str, Any]:
    """Build structured metadata (and optional log) dictionary for JSON output."""
    result: dict[str, Any] = {
        "status": entry.get("status"),
        "repo": entry.get("repo"),
        "branch": entry.get("branch"),
        "commit": entry.get("commit"),
        "run_number": entry.get("run_number"),
        "run_id": entry.get("run_id"),
    }
    if include_log:
        result["log"] = entry.get("log", "")
    return result


def build_parser() -> argparse.ArgumentParser:
    parser = argparse.ArgumentParser(
        prog="cicheck",
        description="Inspect local git repository status and fetch/cache GitHub CI logs.",
    )
    parser.add_argument(
        "--status",
        "-s",
        action="store_true",
        help="Run git status.",
    )
    parser.add_argument(
        "--sync",
        action="store_true",
        help="Check whether the remote branch is synced with local and which has more commits.",
    )
    parser.add_argument(
        "--has-untracked",
        action="store_true",
        help="Check whether the local branch has untracked files.",
    )
    parser.add_argument(
        "--untracked",
        action="store_true",
        help="Only list untracked files.",
    )
    parser.add_argument(
        "--fetch-log",
        action="store_true",
        help="Fetch and cache the log for the most recent CI run (or --run), outputting the run summary (pair with --include-log to print the log).",
    )
    parser.add_argument(
        "--run",
        help="Optional CI run ID or run number to inspect.",
    )
    parser.add_argument(
        "--repo",
        help="Optional GitHub repository (owner/repo or URL).",
    )
    parser.add_argument(
        "--branch",
        help="Optional remote branch name.",
    )
    parser.add_argument(
        "--commit",
        help="Optional remote commit SHA.",
    )
    parser.add_argument(
        "--cached-log",
        action="store_true",
        help="Return the cached CI log (with status, repo, branch, commit, run number).",
    )
    parser.add_argument(
        "--include-log",
        action="store_true",
        help="Include the cached CI log in stdout.",
    )
    parser.add_argument(
        "--cached-only",
        action="store_true",
        help="Only look at the cached results of the previous run (no network calls).",
    )
    parser.add_argument(
        "--raw-api",
        action="store_true",
        help="Return the entire API response for the log in stdout.",
    )
    parser.add_argument(
        "--json",
        action="store_true",
        help="Format output as JSON even when a single action is requested.",
    )
    return parser


def main(argv: list[str] | None = None) -> int:
    parser = build_parser()
    args = parser.parse_args(argv)

    actions = [
        name
        for name, enabled in (
            ("status", args.status),
            ("sync", args.sync),
            ("has_untracked", args.has_untracked),
            ("untracked", args.untracked),
            ("fetch_log", args.fetch_log),
            ("cached_log", args.cached_log),
            ("include_log", args.include_log),
            ("cached_only", args.cached_only),
            ("raw_api", args.raw_api),
        )
        if enabled
    ]

    if not actions:
        parser.print_help(sys.stderr)
        return 2

    cwd = Path.cwd()
    cache_dir = get_cache_dir(cwd)

    try:
        results: dict[str, Any] = {}
        ci_entry: dict[str, Any] | None = None
        needs_ci = any(
            (args.fetch_log, args.cached_log, args.include_log, args.cached_only, args.raw_api)
        )

        if args.status:
            results["git_status"] = action_git_status(cwd)

        if args.sync:
            sync_repo = normalize_repo(args.repo) if args.repo else None
            results["sync"] = action_sync_status(
                cwd,
                repo=sync_repo,
                branch=args.branch,
                cached_only=args.cached_only,
            )

        if args.has_untracked or args.untracked:
            untracked = action_untracked_files(cwd)
            if args.has_untracked:
                results["has_untracked"] = len(untracked) > 0
            if args.untracked:
                results["untracked_files"] = untracked

        if needs_ci:
            target = resolve_target(cwd, args)
            explicit_ci_output = any(
                (args.fetch_log, args.cached_log, args.include_log, args.raw_api)
            )
            if args.fetch_log and not args.cached_only:
                ci_entry = fetch_and_cache_ci_run(cache_dir, target)
            elif (args.raw_api and not args.cached_only) and not (
                args.cached_log or args.include_log
            ):
                ci_entry = fetch_and_cache_ci_run(cache_dir, target)
            else:
                try:
                    ci_entry = load_cache_entry(cache_dir, target)
                except CICheckError:
                    if args.sync and not explicit_ci_output:
                        ci_entry = None
                    else:
                        raise

            if ci_entry is not None:
                if args.cached_log and len(actions) == 1 and not args.json:
                    print(format_log_block(ci_entry))
                    return 0

                if args.raw_api:
                    results["api_response"] = ci_entry.get("api_response", {})

                if args.cached_log or args.include_log:
                    results["ci_log"] = build_log_dict(ci_entry, include_log=True)
                elif (args.fetch_log or args.cached_only) and not args.raw_api:
                    results["ci_run"] = build_log_dict(ci_entry, include_log=False)

        # Single-parameter human-friendly output unless --json or multiple outputs requested
        output_keys = list(results.keys())
        if args.json or len(output_keys) > 1:
            print(json.dumps(results, indent=2))
            return 0

        only_key = output_keys[0]
        if only_key == "git_status":
            print(results["git_status"])
        elif only_key == "sync":
            print(results["sync"]["message"])
        elif only_key == "has_untracked":
            print("true" if results["has_untracked"] else "false")
        elif only_key == "untracked_files":
            for path in results["untracked_files"]:
                print(path)
        elif only_key == "api_response":
            print(json.dumps(results["api_response"], indent=2))
        elif only_key == "ci_log":
            assert ci_entry is not None
            print(format_log_block(ci_entry))
        elif only_key == "ci_run":
            assert ci_entry is not None
            print(format_ci_summary(ci_entry))

        return 0
    except CICheckError as exc:
        print(f"Error: {exc}", file=sys.stderr)
        return 1


if __name__ == "__main__":
    sys.exit(main())
