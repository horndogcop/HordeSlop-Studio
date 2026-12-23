#!/usr/bin/env python3
"""Validate an optional build-time AI Horde shared key without leaking secrets.

Reads:
  HORDE_SHARED_API_KEY
  HORDE_SHARED_KEY_MAX_CONCURRENT (default 5, clamped 1..30)
  HORDE_SHARED_KEY_MAX_USES (default 0 = unlimited)

On GitHub Actions, masks any non-empty key, emits ::warning:: on validation failure,
and leaves HORDE_SHARED_API_KEY unset/empty so the build still succeeds normally.
"""

from __future__ import annotations

import datetime as _dt
import json
import os
import sys
import urllib.error
import urllib.parse
import urllib.request

OFFICIAL_SHARED_KEY_BASE_URL = "https://aihorde.net/api/v2/sharedkeys/"
DEFAULT_MAX_CONCURRENT = 5
MIN_MAX_CONCURRENT = 1
MAX_MAX_CONCURRENT = 30
DEFAULT_MAX_USES = 0
REQUEST_TIMEOUT_SECONDS = 15


def clamp_max_concurrent(raw: str | None) -> int:
    if raw is None or not raw.strip():
        return DEFAULT_MAX_CONCURRENT
    try:
        val = int(raw.strip())
    except ValueError:
        return DEFAULT_MAX_CONCURRENT
    return max(MIN_MAX_CONCURRENT, min(MAX_MAX_CONCURRENT, val))


def clamp_max_uses(raw: str | None) -> int:
    if raw is None or not raw.strip():
        return DEFAULT_MAX_USES
    try:
        val = int(raw.strip())
    except ValueError:
        return DEFAULT_MAX_USES
    return max(0, val)


def parse_iso_utc(raw: str | None) -> _dt.datetime | None:
    if not raw or not raw.strip():
        return None
    text = raw.strip()
    if text.endswith("Z"):
        text = text[:-1] + "+00:00"
    for candidate in (text, text.replace(" ", "T")):
        try:
            dt = _dt.datetime.fromisoformat(candidate)
            if dt.tzinfo is None:
                dt = dt.replace(tzinfo=_dt.timezone.utc)
            return dt.astimezone(_dt.timezone.utc)
        except ValueError:
            continue
    for fmt in ("%Y-%m-%d", "%a, %d %b %Y %H:%M:%S %z", "%d %b %Y %H:%M:%S %z"):
        try:
            dt = _dt.datetime.strptime(text, fmt)
            if dt.tzinfo is None:
                dt = dt.replace(tzinfo=_dt.timezone.utc)
            return dt.astimezone(_dt.timezone.utc)
        except ValueError:
            continue
    return None


def _parse_int_field(raw: object, default: int = 0) -> int:
    if raw is None:
        return default
    if isinstance(raw, bool):
        raise ValueError("Boolean is not a valid numeric field")
    if isinstance(raw, (int, float)):
        return int(raw)
    if isinstance(raw, str) and raw.strip():
        return int(raw.strip())
    raise ValueError("Unrecognized numeric field")


def evaluate_shared_key_payload(
    payload: object,
    now_utc: _dt.datetime | None = None,
) -> tuple[bool, str]:
    if not isinstance(payload, dict):
        return False, "Unexpected JSON payload format from AI Horde shared key endpoint."

    expiry_raw = payload.get("expiry")
    if isinstance(expiry_raw, str) and expiry_raw.strip():
        expiry_dt = parse_iso_utc(expiry_raw)
        ref_now = now_utc or _dt.datetime.now(_dt.timezone.utc)
        if expiry_dt is not None and expiry_dt <= ref_now:
            return False, "Configured embedded shared key is expired; skipping embed."

    kudos_raw = payload.get("kudos", 0)
    utilized_raw = payload.get("utilized", 0)
    try:
        kudos = _parse_int_field(kudos_raw, default=0)
        utilized = _parse_int_field(utilized_raw, default=0)
    except (TypeError, ValueError):
        return False, "Invalid kudos fields in shared key metadata; skipping embed."

    if kudos >= 0 and (kudos - utilized) <= 0:
        return False, "Configured embedded shared key has no remaining kudos; skipping embed."

    return True, "Embedded shared key validated successfully."


DEFAULT_USER_AGENT = "HordeSlopStudio-CI/1.0 (+https://github.com/horndogcop/HordeSlop-Studio)"
DEFAULT_CLIENT_AGENT = "HordeSlopStudio-CI:1.0:https://github.com/horndogcop/HordeSlop-Studio"


def build_shared_key_request(key: str) -> urllib.request.Request:
    encoded_id = urllib.parse.quote(key, safe="")
    url = f"{OFFICIAL_SHARED_KEY_BASE_URL}{encoded_id}"
    return urllib.request.Request(
        url,
        headers={
            "Accept": "application/json",
            "apikey": key,
            "User-Agent": DEFAULT_USER_AGENT,
            "Client-Agent": DEFAULT_CLIENT_AGENT,
        },
        method="GET",
    )


def fetch_and_validate(key: str, timeout: int = REQUEST_TIMEOUT_SECONDS) -> tuple[bool, str]:
    req = build_shared_key_request(key)
    try:
        with urllib.request.urlopen(req, timeout=timeout) as resp:
            if resp.status != 200:
                return False, f"AI Horde returned HTTP {resp.status} while validating embedded shared key; skipping embed."
            raw_body = resp.read().decode("utf-8")
    except urllib.error.HTTPError as exc:
        return False, f"AI Horde returned HTTP {exc.code} while validating embedded shared key; skipping embed."
    except Exception:
        return False, "Network error or timeout while validating embedded shared key; skipping embed."

    try:
        payload = json.loads(raw_body)
    except ValueError:
        return False, "Invalid JSON received while validating embedded shared key; skipping embed."

    return evaluate_shared_key_payload(payload)


def _write_kv_file(path: str | None, pairs: dict[str, str]) -> None:
    if not path:
        return
    with open(path, "a", encoding="utf-8") as fh:
        for k, v in pairs.items():
            fh.write(f"{k}={v}\n")


def main() -> int:
    raw_key = (os.environ.get("HORDE_SHARED_API_KEY") or "").replace("\r", "").replace("\n", "").strip()
    max_concurrent = clamp_max_concurrent(os.environ.get("HORDE_SHARED_KEY_MAX_CONCURRENT"))
    max_uses = clamp_max_uses(os.environ.get("HORDE_SHARED_KEY_MAX_USES"))
    output_path = os.environ.get("GITHUB_OUTPUT")
    env_path = os.environ.get("GITHUB_ENV")

    if raw_key:
        # Mask before any subsequent log line can ever touch output.
        print(f"::add-mask::{raw_key}", flush=True)

    if not raw_key:
        print("No HORDE_SHARED_API_KEY configured; building without embedded shared key.")
        _write_kv_file(output_path, {
            "valid": "false",
            "max_concurrent": str(max_concurrent),
            "max_uses": str(max_uses),
        })
        _write_kv_file(env_path, {
            "EMBEDDED_SHARED_API_KEY": "",
            "EMBEDDED_SHARED_KEY_MAX_CONCURRENT": str(max_concurrent),
            "EMBEDDED_SHARED_KEY_MAX_USES": str(max_uses),
        })
        return 0

    is_valid, reason = fetch_and_validate(raw_key)
    if not is_valid:
        print(f"::warning::{reason}")
        _write_kv_file(output_path, {
            "valid": "false",
            "max_concurrent": str(max_concurrent),
            "max_uses": str(max_uses),
        })
        _write_kv_file(env_path, {
            "EMBEDDED_SHARED_API_KEY": "",
            "EMBEDDED_SHARED_KEY_MAX_CONCURRENT": str(max_concurrent),
            "EMBEDDED_SHARED_KEY_MAX_USES": str(max_uses),
        })
        return 0

    print(
        f"Embedded shared key validated (max_concurrent={max_concurrent}, max_uses={max_uses})."
    )
    _write_kv_file(output_path, {
        "valid": "true",
        "max_concurrent": str(max_concurrent),
        "max_uses": str(max_uses),
    })
    _write_kv_file(env_path, {
        "EMBEDDED_SHARED_API_KEY": raw_key,
        "EMBEDDED_SHARED_KEY_MAX_CONCURRENT": str(max_concurrent),
        "EMBEDDED_SHARED_KEY_MAX_USES": str(max_uses),
    })
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
