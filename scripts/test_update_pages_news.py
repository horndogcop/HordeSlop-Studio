#!/usr/bin/env python3
"""Unit tests for scripts/update_pages_news.py."""

from __future__ import annotations

import json
import pathlib
import tempfile
import unittest

import update_pages_news as news


SAMPLE_INDEX = """<!DOCTYPE html>
<html lang="en">
<body>
  <main class="container">
    <!-- NEWS_SECTION_START -->
    <section id="news-section"></section>
    <!-- NEWS_SECTION_END -->
    <section class="hero"><h1>HordeSlop Studio</h1></section>
  </main>
</body>
</html>
"""


class UpdatePagesNewsTest(unittest.TestCase):
    def test_parse_commit_message_defaults_and_metadata(self) -> None:
        item = news.parse_commit_message(
            "[news] Scheduled maintenance\n\n"
            "Cluster upgrades happen tonight.\n"
            "See [status page](https://aihorde.net).\n\n"
            "importance: crisis\n"
            "tags: outage, workers\n"
            "url: https://aihorde.net\n",
            default_date="2026-12-22",
        )
        self.assertEqual(item["title"], "Scheduled maintenance")
        self.assertEqual(item["importance"], "Crisis")
        self.assertEqual(item["tags"], ["outage", "workers"])
        self.assertEqual(item["more_info_urls"], ["https://aihorde.net"])
        self.assertEqual(item["date_published"], "2026-12-22")
        self.assertIn("[status page](https://aihorde.net)", item["newspiece"])

    def test_parse_commit_message_rejects_missing_prefix(self) -> None:
        with self.assertRaises(ValueError):
            news.parse_commit_message("Regular commit message")

    def test_replace_release_item_removes_prior_releases_only(self) -> None:
        existing = [
            {
                "date_published": "2026-12-22",
                "importance": "Information",
                "title": "Support AI Horde",
                "newspiece": "Donate at [Haidra](https://haidra.net/donate/).",
                "tags": ["ai-horde", "support"],
                "more_info_urls": ["https://haidra.net/donate/"],
            },
            {
                "date_published": "2026-12-10",
                "importance": "Information",
                "title": "HordeSlop Studio v0.9.0 Released",
                "newspiece": "Old release.",
                "tags": ["release"],
                "more_info_urls": ["https://github.com/horndogcop/HordeSlop-Studio/releases/tag/v0.9.0"],
            },
        ]
        new_rel = news.build_release_item(
            tag="v1.0.0",
            release_url="https://github.com/horndogcop/HordeSlop-Studio/releases/tag/v1.0.0",
            codename="First Flight",
            date_published="2026-12-23",
        )
        merged = news.replace_release_item(existing, new_rel)
        self.assertEqual(len(merged), 2)
        self.assertEqual(merged[0]["title"], "HordeSlop Studio v1.0.0 (First Flight) Released")
        self.assertEqual(merged[1]["title"], "Support AI Horde")

    def test_bake_index_html_escapes_unsafe_content_and_preserves_surrounding_markup(self) -> None:
        with tempfile.TemporaryDirectory() as tmp:
            pages = pathlib.Path(tmp)
            index_path = pages / "index.html"
            index_path.write_text(SAMPLE_INDEX, encoding="utf-8")
            items = [
                news.normalize_item(
                    {
                        "date_published": "2026-12-22",
                        "importance": "Crisis",
                        "title": "Watch <script>alert(1)</script>",
                        "newspiece": "Bad [link](javascript:alert(1)) & good [Haidra](https://haidra.net/donate/).",
                        "tags": ["alert"],
                        "more_info_urls": ["javascript:bad()", "https://haidra.net/donate/"],
                    }
                )
            ]
            news.save_news(pages / "news.json", items)
            news.bake_index_html(index_path, news.load_news(pages / "news.json"))

            html_out = index_path.read_text(encoding="utf-8")
            self.assertNotIn("<script>alert(1)</script>", html_out)
            self.assertIn("&lt;script&gt;alert(1)&lt;/script&gt;", html_out)
            self.assertNotIn('href="javascript:', html_out)
            self.assertIn('href="https://haidra.net/donate/"', html_out)
            self.assertIn('class="pill-badge pill-rose"', html_out)
            self.assertIn('<section class="hero"><h1>HordeSlop Studio</h1></section>', html_out)

            saved = json.loads((pages / "news.json").read_text(encoding="utf-8"))
            self.assertEqual(saved[0]["more_info_urls"], ["https://haidra.net/donate/"])

    def test_bake_index_html_requires_markers(self) -> None:
        with tempfile.TemporaryDirectory() as tmp:
            index_path = pathlib.Path(tmp) / "index.html"
            index_path.write_text("<html><body>no markers</body></html>", encoding="utf-8")
            with self.assertRaises(ValueError):
                news.bake_index_html(index_path, [])


if __name__ == "__main__":
    unittest.main()
