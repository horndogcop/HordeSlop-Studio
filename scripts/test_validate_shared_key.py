#!/usr/bin/env python3
"""Unit tests for scripts/validate_shared_key.py."""

from __future__ import annotations

import datetime as _dt
import io
import json
import os
import sys
import tempfile
import unittest
from pathlib import Path
from unittest import mock

sys.path.insert(0, str(Path(__file__).resolve().parent))
import validate_shared_key as vsk  # noqa: E402


class ValidateSharedKeyTests(unittest.TestCase):
    def test_clamp_helpers(self) -> None:
        self.assertEqual(vsk.clamp_max_concurrent(None), 5)
        self.assertEqual(vsk.clamp_max_concurrent(""), 5)
        self.assertEqual(vsk.clamp_max_concurrent("abc"), 5)
        self.assertEqual(vsk.clamp_max_concurrent("0"), 1)
        self.assertEqual(vsk.clamp_max_concurrent("99"), 30)
        self.assertEqual(vsk.clamp_max_concurrent("12"), 12)

        self.assertEqual(vsk.clamp_max_uses(None), 0)
        self.assertEqual(vsk.clamp_max_uses("-5"), 0)
        self.assertEqual(vsk.clamp_max_uses("25"), 25)

    def test_request_sets_custom_user_agent_and_client_agent(self) -> None:
        req = vsk.build_shared_key_request("sample-key-id")
        headers = {k.lower(): v for k, v in req.header_items()}
        user_agent = headers.get("user-agent", "")
        self.assertTrue(user_agent)
        self.assertNotIn("python-urllib", user_agent.lower())
        self.assertIn("client-agent", headers)
        self.assertEqual(headers.get("apikey"), "sample-key-id")

    def test_evaluate_payload_handles_null_utilized_unlimited_and_expiry(self) -> None:
        now = _dt.datetime(2026, 12, 23, 12, 0, tzinfo=_dt.timezone.utc)

        ok_null, _ = vsk.evaluate_shared_key_payload({"kudos": 5000, "utilized": None}, now_utc=now)
        self.assertTrue(ok_null)

        ok_unlimited, _ = vsk.evaluate_shared_key_payload({"kudos": -1, "utilized": 999}, now_utc=now)
        self.assertTrue(ok_unlimited)

        depleted, _ = vsk.evaluate_shared_key_payload({"kudos": 100, "utilized": 100}, now_utc=now)
        self.assertFalse(depleted)

        expired, _ = vsk.evaluate_shared_key_payload(
            {"kudos": 500, "utilized": 0, "expiry": "2026-12-22T00:00:00Z"},
            now_utc=now,
        )
        self.assertFalse(expired)

        future_ok, _ = vsk.evaluate_shared_key_payload(
            {"kudos": 500, "utilized": 0, "expiry": "2026-12-24T00:00:00Z"},
            now_utc=now,
        )
        self.assertTrue(future_ok)

        bool_invalid, _ = vsk.evaluate_shared_key_payload({"kudos": True, "utilized": 0}, now_utc=now)
        self.assertFalse(bool_invalid)

    def test_main_writes_env_and_output_on_success_and_masks_key(self) -> None:
        fake_response = mock.MagicMock()
        fake_response.status = 200
        fake_response.read.return_value = json.dumps({"kudos": 5000, "utilized": 0}).encode("utf-8")
        fake_cm = mock.MagicMock()
        fake_cm.__enter__.return_value = fake_response
        fake_cm.__exit__.return_value = False

        with tempfile.TemporaryDirectory() as tmpdir:
            env_file = Path(tmpdir) / "github_env"
            out_file = Path(tmpdir) / "github_output"
            stdout = io.StringIO()
            with (
                mock.patch.dict(
                    os.environ,
                    {
                        "HORDE_SHARED_API_KEY": "  test-shared-key-uuid \n",
                        "HORDE_SHARED_KEY_MAX_CONCURRENT": "8",
                        "HORDE_SHARED_KEY_MAX_USES": "15",
                        "GITHUB_ENV": str(env_file),
                        "GITHUB_OUTPUT": str(out_file),
                    },
                    clear=False,
                ),
                mock.patch("urllib.request.urlopen", return_value=fake_cm),
                mock.patch("sys.stdout", stdout),
            ):
                rc = vsk.main()

            self.assertEqual(rc, 0)
            out_text = out_file.read_text(encoding="utf-8")
            env_text = env_file.read_text(encoding="utf-8")
            self.assertIn("valid=true\n", out_text)
            self.assertIn("EMBEDDED_SHARED_API_KEY=test-shared-key-uuid\n", env_text)
            self.assertIn("EMBEDDED_SHARED_KEY_MAX_CONCURRENT=8\n", env_text)
            self.assertIn("EMBEDDED_SHARED_KEY_MAX_USES=15\n", env_text)
            logs = stdout.getvalue()
            self.assertIn("::add-mask::test-shared-key-uuid", logs)


if __name__ == "__main__":
    unittest.main()
