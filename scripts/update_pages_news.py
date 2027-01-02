#!/usr/bin/env python3
"""Update github_pages/news.json and bake the top News section in index.html."""

from __future__ import annotations

import argparse
import datetime as dt
import html
import json
import pathlib
import re
import sys
from typing import Any
from urllib.parse import urlparse

NEWS_START_MARKER = "<!-- NEWS_SECTION_START -->"
NEWS_END_MARKER = "<!-- NEWS_SECTION_END -->"
NEWS_PREFIX_RE = re.compile(r"^\[news\]\s*", re.IGNORECASE)
MARKDOWN_LINK_RE = re.compile(r"\[([^\[\]]+)\]\(([^()\s]+)\)")
META_LINE_RE = re.compile(r"^(importance|tags|url|urls|date|date_published)\s*:\s*(.+)$", re.IGNORECASE)

KNOWN_IMPORTANCE = {
    "crisis": "Crisis",
    "information": "Information",
    "integration": "Integration",
    "upcoming": "Upcoming",
    "workers": "Workers",
}

MAX_BAKED_ITEMS = 5


def is_safe_http_url(url: str) -> bool:
    try:
        parsed = urlparse(url.strip())
    except ValueError:
        return False
    return parsed.scheme.lower() in {"http", "https"} and bool(parsed.netloc)


def normalize_importance(raw: str | None) -> str:
    if not raw:
        return "Information"
    cleaned = raw.strip()
    if not cleaned:
        return "Information"
    return KNOWN_IMPORTANCE.get(cleaned.lower(), cleaned)


def importance_badge_class(importance: str) -> str:
    key = importance.strip().lower()
    if key == "crisis":
        return "pill-badge pill-rose"
    if key in {"workers", "upcoming"}:
        return "pill-badge pill-amber"
    return "pill-badge pill-teal"


def parse_sort_key(item: dict[str, Any], original_index: int) -> tuple[int, str, int, int]:
    raw_date = str(item.get("date_published") or "").strip()
    date_part = raw_date[:10]
    try:
        parsed_date = dt.date.fromisoformat(date_part)
        has_valid_date = 1
        date_ordinal = parsed_date.toordinal()
    except ValueError:
        has_valid_date = 0
        date_ordinal = 0
    is_crisis = 1 if str(item.get("importance") or "").strip().lower() == "crisis" else 0
    # Negative values so ascending sort puts newest date, valid date, Crisis, and earlier index first.
    return (-has_valid_date, f"{9999999 - date_ordinal:07d}", -is_crisis, original_index)


def normalize_item(raw: dict[str, Any]) -> dict[str, Any]:
    date_val = str(raw.get("date_published") or "").strip()
    if not date_val:
        raise ValueError("News item missing required 'date_published'")
    title = str(raw.get("title") or "").strip()
    if not title:
        raise ValueError("News item missing required 'title'")
    newspiece = str(raw.get("newspiece") or "").strip()
    if not newspiece:
        raise ValueError("News item missing required 'newspiece'")
    importance = normalize_importance(raw.get("importance"))

    raw_tags = raw.get("tags")
    tags: list[str] = []
    if isinstance(raw_tags, list):
        seen_tags: set[str] = set()
        for entry in raw_tags:
            t = str(entry).strip()
            if t and t.lower() not in seen_tags:
                seen_tags.add(t.lower())
                tags.append(t)

    raw_urls = raw.get("more_info_urls")
    urls: list[str] = []
    if isinstance(raw_urls, list):
        seen_urls: set[str] = set()
        for entry in raw_urls:
            u = str(entry).strip()
            if u and is_safe_http_url(u) and u not in seen_urls:
                seen_urls.add(u)
                urls.append(u)

    return {
        "date_published": date_val,
        "importance": importance,
        "title": title,
        "newspiece": newspiece,
        "tags": tags,
        "more_info_urls": urls,
    }


def sort_items(items: list[dict[str, Any]]) -> list[dict[str, Any]]:
    indexed = [(parse_sort_key(item, idx), item) for idx, item in enumerate(items)]
    indexed.sort(key=lambda pair: pair[0])
    return [pair[1] for pair in indexed]


def load_news(news_path: pathlib.Path) -> list[dict[str, Any]]:
    if not news_path.exists():
        return []
    raw = json.loads(news_path.read_text(encoding="utf-8"))
    if not isinstance(raw, list):
        raise ValueError(f"{news_path} must contain a JSON array")
    return [normalize_item(entry) for entry in raw if isinstance(entry, dict)]


def save_news(news_path: pathlib.Path, items: list[dict[str, Any]]) -> None:
    normalized = sort_items([normalize_item(item) for item in items])
    news_path.write_text(
        json.dumps(normalized, indent=2, ensure_ascii=False) + "\n",
        encoding="utf-8",
    )


def parse_commit_message(message: str, default_date: str | None = None) -> dict[str, Any]:
    lines = message.replace("\r\n", "\n").replace("\r", "\n").split("\n")
    if not lines:
        raise ValueError("Commit message is empty")
    subject = lines[0].strip()
    if not NEWS_PREFIX_RE.match(subject):
        raise ValueError("Commit subject must start with '[news]'")
    title = NEWS_PREFIX_RE.sub("", subject, count=1).strip()
    if not title:
        raise ValueError("News commit subject must include a title after '[news]'")

    body_lines = lines[1:]
    # Trim leading/trailing blank lines.
    while body_lines and not body_lines[0].strip():
        body_lines.pop(0)
    while body_lines and not body_lines[-1].strip():
        body_lines.pop()

    importance = "Information"
    tags: list[str] = []
    urls: list[str] = []
    date_published = default_date or dt.datetime.now(dt.timezone.utc).date().isoformat()

    # Peel trailing metadata key: value lines.
    while body_lines:
        match = META_LINE_RE.match(body_lines[-1].strip())
        if not match:
            break
        key = match.group(1).lower()
        val = match.group(2).strip()
        body_lines.pop()
        if key == "importance":
            importance = normalize_importance(val)
        elif key == "tags":
            tags.extend([t.strip() for t in re.split(r"[,\s]+", val) if t.strip()])
        elif key in {"url", "urls"}:
            urls.extend([u.strip() for u in re.split(r"[,\s]+", val) if is_safe_http_url(u.strip())])
        elif key in {"date", "date_published"}:
            dt.date.fromisoformat(val[:10])
            date_published = val

    while body_lines and not body_lines[-1].strip():
        body_lines.pop()

    newspiece = "\n".join(body_lines).strip()
    if not newspiece:
        newspiece = title
    if not tags:
        tags = ["announcement"]

    return normalize_item(
        {
            "date_published": date_published,
            "importance": importance,
            "title": title,
            "newspiece": newspiece,
            "tags": tags,
            "more_info_urls": urls,
        }
    )


def build_release_item(
    tag: str,
    release_url: str,
    codename: str = "",
    date_published: str | None = None,
) -> dict[str, Any]:
    clean_tag = tag.strip()
    clean_url = release_url.strip()
    clean_codename = codename.strip()
    if not clean_tag:
        raise ValueError("Release tag must be non-empty")
    if not is_safe_http_url(clean_url):
        raise ValueError(f"Release URL must be http/https: {clean_url!r}")
    title = (
        f"HordeSlop Studio {clean_tag} ({clean_codename}) Released"
        if clean_codename
        else f"HordeSlop Studio {clean_tag} Released"
    )
    newspiece = (
        f"A new full release ({clean_tag}) is now available! "
        f"Download the signed APK and view release notes on the "
        f"[GitHub Releases page]({clean_url})."
    )
    return normalize_item(
        {
            "date_published": date_published or dt.datetime.now(dt.timezone.utc).date().isoformat(),
            "importance": "Information",
            "title": title,
            "newspiece": newspiece,
            "tags": ["release"],
            "more_info_urls": [clean_url],
        }
    )


def replace_release_item(items: list[dict[str, Any]], new_item: dict[str, Any]) -> list[dict[str, Any]]:
    filtered = [
        item
        for item in items
        if not any(str(tag).strip().lower() == "release" for tag in (item.get("tags") or []))
    ]
    return sort_items([new_item, *filtered])


def render_inline_markdown_html(text: str) -> str:
    parts: list[str] = []
    pos = 0
    for match in MARKDOWN_LINK_RE.finditer(text):
        start, end = match.span()
        if start > pos:
            parts.append(html.escape(text[pos:start], quote=True))
        label = match.group(1)
        url = match.group(2)
        if is_safe_http_url(url):
            safe_href = html.escape(url, quote=True)
            safe_label = html.escape(label, quote=True)
            parts.append(
                f'<a href="{safe_href}" target="_blank" rel="noopener noreferrer">{safe_label}</a>'
            )
        else:
            parts.append(html.escape(match.group(0), quote=True))
        pos = end
    if pos < len(text):
        parts.append(html.escape(text[pos:], quote=True))
    return "".join(parts).replace("\n", "<br>")


def render_news_section_html(items: list[dict[str, Any]]) -> str:
    sorted_items = sort_items(items)[:MAX_BAKED_ITEMS]
    lines: list[str] = [
        NEWS_START_MARKER,
        '    <details id="news-section" class="card news-card collapsible-section" open>',
        '      <summary class="news-header">',
        '        <h2 id="news-heading">News &amp; Announcements</h2>',
        '        <a class="news-feed-link" href="./news.json" target="_blank" rel="noopener noreferrer">JSON feed</a>',
        "      </summary>",
        '      <div id="news-items" class="news-list" aria-live="polite">',
    ]
    if not sorted_items:
        lines.append('        <p class="news-empty">No announcements yet.</p>')
    else:
        for item in sorted_items:
            # Filter before choosing title behavior so unsafe entries cannot suppress a sole safe link.
            urls = list(
                dict.fromkeys(
                    str(url).strip()
                    for url in (item.get("more_info_urls") or [])
                    if is_safe_http_url(str(url))
                )
            )
            safe_title = html.escape(item["title"], quote=True)
            safe_date = html.escape(item["date_published"], quote=True)
            safe_importance = html.escape(item["importance"], quote=True)
            badge_cls = importance_badge_class(item["importance"])
            body_html = render_inline_markdown_html(item["newspiece"])
            title_html = safe_title
            if len(urls) == 1:
                safe_url = html.escape(urls[0], quote=True)
                title_html = (
                    f'<a class="news-item-title-link" href="{safe_url}" '
                    f'target="_blank" rel="noopener noreferrer">{safe_title}</a>'
                )
            lines.append('        <details class="news-item">')
            lines.append('          <summary class="news-item-summary">')
            lines.append(f'            <h3 class="news-item-title">{title_html}</h3>')
            lines.append("          </summary>")
            lines.append('          <div class="news-item-content">')
            lines.append('            <div class="news-item-meta">')
            lines.append('              <span class="pill-badge pill-studio">HordeSlop Studio</span>')
            lines.append(f'              <span class="{badge_cls}">{safe_importance}</span>')
            lines.append(f'              <time class="news-date" datetime="{safe_date}">{safe_date}</time>')
            lines.append("            </div>")
            lines.append(f'            <p class="news-item-body">{body_html}</p>')
            if len(urls) > 1:
                lines.append('            <div class="news-item-links">')
                for url in urls:
                    safe_url = html.escape(url, quote=True)
                    lines.append(
                        f'              <a class="btn btn-sm" href="{safe_url}" target="_blank" rel="noopener noreferrer">More info</a>'
                    )
                lines.append("            </div>")
            tags = item.get("tags") or []
            if tags:
                lines.append('            <div class="news-item-tags">')
                for tag in tags:
                    safe_tag = html.escape(tag, quote=True)
                    lines.append(f'              <span class="news-tag">#{safe_tag}</span>')
                lines.append("            </div>")
            lines.append("          </div>")
            lines.append("        </details>")
    lines.extend(
        [
            "      </div>",
            "    </details>",
            f"    {NEWS_END_MARKER}",
        ]
    )
    return "\n".join(lines)


def bake_index_html(index_path: pathlib.Path, items: list[dict[str, Any]]) -> None:
    content = index_path.read_text(encoding="utf-8")
    start_idx = content.find(NEWS_START_MARKER)
    end_idx = content.find(NEWS_END_MARKER)
    if start_idx == -1 or end_idx == -1 or end_idx < start_idx:
        raise ValueError(
            f"Missing or malformed {NEWS_START_MARKER} / {NEWS_END_MARKER} markers in {index_path}"
        )
    # Include the end marker line itself without altering surrounding indentation/newlines.
    end_pos = end_idx + len(NEWS_END_MARKER)
    line_start = content.rfind("\n", 0, start_idx)
    replace_start = line_start + 1 if line_start != -1 else 0
    replacement = "    " + render_news_section_html(items)
    updated = content[:replace_start] + replacement + content[end_pos:]
    index_path.write_text(updated, encoding="utf-8")


def main(argv: list[str] | None = None) -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--pages-dir", required=True, type=pathlib.Path)
    parser.add_argument("--mode", required=True, choices=["commit", "release", "bake"])
    parser.add_argument("--commit-message", default="")
    parser.add_argument("--release-tag", default="")
    parser.add_argument("--release-url", default="")
    parser.add_argument("--codename", default="")
    parser.add_argument("--date", default="")
    args = parser.parse_args(argv)

    news_path = args.pages_dir / "news.json"
    index_path = args.pages_dir / "index.html"
    items = load_news(news_path)
    date_override = args.date.strip() or None

    if args.mode == "commit":
        msg = args.commit_message
        if not msg:
            msg = sys.stdin.read()
        new_item = parse_commit_message(msg, default_date=date_override)
        items = [new_item, *items]
        save_news(news_path, items)
        items = load_news(news_path)
    elif args.mode == "release":
        new_item = build_release_item(
            tag=args.release_tag,
            release_url=args.release_url,
            codename=args.codename,
            date_published=date_override,
        )
        items = replace_release_item(items, new_item)
        save_news(news_path, items)
        items = load_news(news_path)
    elif args.mode == "bake":
        if news_path.exists():
            save_news(news_path, items)
            items = load_news(news_path)

    bake_index_html(index_path, items)
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
