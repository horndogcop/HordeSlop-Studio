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
            self.assertIn('class="news-item-title-link"', html_out)
            self.assertNotIn('class="news-item-links"', html_out)
            self.assertIn('class="pill-badge pill-rose"', html_out)
            self.assertIn('<section class="hero"><h1>HordeSlop Studio</h1></section>', html_out)

            news.bake_index_html(index_path, news.load_news(pages / "news.json"))
            self.assertEqual(index_path.read_text(encoding="utf-8"), html_out)

            saved = json.loads((pages / "news.json").read_text(encoding="utf-8"))
            self.assertEqual(saved[0]["more_info_urls"], ["https://haidra.net/donate/"])

    def test_native_collapsible_news_with_single_safe_title_link(self) -> None:
        item = {
            "date_published": "2027-01-02",
            "importance": "Information",
            "title": "Read <this> & learn",
            "newspiece": "The full announcement body.",
            "tags": ["release"],
            "more_info_urls": [
                "javascript:alert(1)",
                "https://example.com/read?a=1&b=2",
            ],
        }

        rendered = news.render_news_section_html([item])

        self.assertIn(
            '<details id="news-section" class="card news-card collapsible-section" open>',
            rendered,
        )
        self.assertIn('<summary class="news-header">', rendered)
        self.assertIn('<h2 id="news-heading">News &amp; Announcements</h2>', rendered)
        self.assertIn('>JSON feed</a>', rendered)
        self.assertNotIn('<details class="news-item" open>', rendered)
        self.assertNotIn('<article class="news-item">', rendered)
        expected_summary = (
            '        <details class="news-item">\n'
            '          <summary class="news-item-summary">\n'
            '            <h3 class="news-item-title">'
            '<a class="news-item-title-link" href="https://example.com/read?a=1&amp;b=2" '
            'target="_blank" rel="noopener noreferrer">Read &lt;this&gt; &amp; learn</a></h3>\n'
            '          </summary>'
        )
        self.assertIn(expected_summary, rendered)
        item_content = rendered.split('<div class="news-item-content">', 1)[1].split("</details>", 1)[0]
        self.assertIn('<div class="news-item-meta">', item_content)
        self.assertIn('<time class="news-date" datetime="2027-01-02">2027-01-02</time>', item_content)
        self.assertIn('<p class="news-item-body">The full announcement body.</p>', item_content)
        self.assertIn('<span class="news-tag">#release</span>', item_content)
        self.assertNotIn('class="news-item-links"', rendered)
        self.assertNotIn('>More info</a>', rendered)
        self.assertNotIn('href="javascript:', rendered)

    def test_multiple_urls_stay_in_content_and_zero_urls_leave_plain_title(self) -> None:
        common = {
            "date_published": "2027-01-02",
            "importance": "Information",
            "newspiece": "Body.",
            "tags": [],
        }
        multiple = {
            **common,
            "title": "Multiple sources",
            "more_info_urls": [
                "https://example.com/first",
                "https://example.com/second",
            ],
        }
        none = {
            **common,
            "title": "No sources",
            "more_info_urls": ["ftp://example.com/ignored"],
        }

        rendered = news.render_news_section_html([multiple, none])

        self.assertIn('<h3 class="news-item-title">Multiple sources</h3>', rendered)
        self.assertIn('<h3 class="news-item-title">No sources</h3>', rendered)
        multiple_content = (
            rendered.split('<h3 class="news-item-title">Multiple sources</h3>', 1)[1]
            .split('<div class="news-item-content">', 1)[1]
            .split("</details>", 1)[0]
        )
        self.assertIn('class="news-item-links"', multiple_content)
        self.assertEqual(multiple_content.count(">More info</a>"), 2)
        self.assertIn('href="https://example.com/first"', multiple_content)
        self.assertIn('href="https://example.com/second"', multiple_content)
        self.assertNotIn('class="news-item-title-link"', rendered)
        self.assertEqual(rendered.count('class="news-item-links"'), 1)
        self.assertEqual(rendered.count(">More info</a>"), 2)
        self.assertIn('href="https://example.com/first"', rendered)
        self.assertIn('href="https://example.com/second"', rendered)
        self.assertNotIn('href="ftp:', rendered)
        self.assertEqual(rendered.count('<details class="news-item">'), 2)

    def test_bake_index_html_requires_markers(self) -> None:
        with tempfile.TemporaryDirectory() as tmp:
            index_path = pathlib.Path(tmp) / "index.html"
            index_path.write_text("<html><body>no markers</body></html>", encoding="utf-8")
            with self.assertRaises(ValueError):
                news.bake_index_html(index_path, [])


if __name__ == "__main__":
    unittest.main()
