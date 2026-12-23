(() => {
  "use strict";

  const MAX_ITEMS = 5;
  const LINK_RE = /\[([^\[\]]+)\]\(([^()\s]+)\)/g;

  function isSafeHttpUrl(raw) {
    if (typeof raw !== "string") return false;
    try {
      const parsed = new URL(raw.trim(), window.location.href);
      return (parsed.protocol === "https:" || parsed.protocol === "http:") && Boolean(parsed.host);
    } catch (_) {
      return false;
    }
  }

  function importanceBadgeClass(importance) {
    const key = String(importance || "").trim().toLowerCase();
    if (key === "crisis") return "pill-badge pill-rose";
    if (key === "workers" || key === "upcoming") return "pill-badge pill-amber";
    return "pill-badge pill-teal";
  }

  function parseSortKey(item) {
    const raw = String((item && item.date_published) || "").trim();
    const match = /^(\d{4})-(\d{2})-(\d{2})/.exec(raw);
    const ordinal = match ? Date.UTC(Number(match[1]), Number(match[2]) - 1, Number(match[3])) : 0;
    const isCrisis = String((item && item.importance) || "").trim().toLowerCase() === "crisis" ? 1 : 0;
    return { valid: match ? 1 : 0, ordinal, isCrisis };
  }

  function sortItems(items) {
    return items
      .map((item, idx) => ({ item, idx, key: parseSortKey(item) }))
      .sort((a, b) => {
        if (a.key.valid !== b.key.valid) return b.key.valid - a.key.valid;
        if (a.key.ordinal !== b.key.ordinal) return b.key.ordinal - a.key.ordinal;
        if (a.key.isCrisis !== b.key.isCrisis) return b.key.isCrisis - a.key.isCrisis;
        return a.idx - b.idx;
      })
      .map((entry) => entry.item);
  }

  function appendMarkdownText(container, text) {
    const value = String(text || "");
    const lines = value.split(/\r?\n/);
    lines.forEach((line, lineIdx) => {
      if (lineIdx > 0) {
        container.appendChild(document.createElement("br"));
      }
      let pos = 0;
      LINK_RE.lastIndex = 0;
      let match;
      while ((match = LINK_RE.exec(line)) !== null) {
        if (match.index > pos) {
          container.appendChild(document.createTextNode(line.slice(pos, match.index)));
        }
        const label = match[1];
        const url = match[2];
        if (isSafeHttpUrl(url)) {
          const anchor = document.createElement("a");
          anchor.href = url.trim();
          anchor.target = "_blank";
          anchor.rel = "noopener noreferrer";
          anchor.textContent = label;
          container.appendChild(anchor);
        } else {
          container.appendChild(document.createTextNode(match[0]));
        }
        pos = match.index + match[0].length;
      }
      if (pos < line.length) {
        container.appendChild(document.createTextNode(line.slice(pos)));
      }
    });
  }

  function buildItemElement(item) {
    const article = document.createElement("article");
    article.className = "news-item";

    const meta = document.createElement("div");
    meta.className = "news-item-meta";

    const sourceBadge = document.createElement("span");
    sourceBadge.className = "pill-badge pill-studio";
    sourceBadge.textContent = "HordeSlop Studio";
    meta.appendChild(sourceBadge);

    const importanceText = String(item.importance || "Information").trim() || "Information";
    const importanceBadge = document.createElement("span");
    importanceBadge.className = importanceBadgeClass(importanceText);
    importanceBadge.textContent = importanceText;
    meta.appendChild(importanceBadge);

    const dateStr = String(item.date_published || "").trim();
    if (dateStr) {
      const time = document.createElement("time");
      time.className = "news-date";
      time.dateTime = dateStr;
      time.textContent = dateStr;
      meta.appendChild(time);
    }

    article.appendChild(meta);

    const title = document.createElement("h3");
    title.className = "news-item-title";
    title.textContent = String(item.title || "").trim();
    article.appendChild(title);

    const body = document.createElement("p");
    body.className = "news-item-body";
    appendMarkdownText(body, item.newspiece);
    article.appendChild(body);

    const urls = Array.isArray(item.more_info_urls)
      ? item.more_info_urls.filter((u) => typeof u === "string" && isSafeHttpUrl(u))
      : [];
    if (urls.length > 0) {
      const linksRow = document.createElement("div");
      linksRow.className = "news-item-links";
      urls.forEach((url) => {
        const btn = document.createElement("a");
        btn.className = "btn btn-sm";
        btn.href = url.trim();
        btn.target = "_blank";
        btn.rel = "noopener noreferrer";
        btn.textContent = "More info";
        linksRow.appendChild(btn);
      });
      article.appendChild(linksRow);
    }

    const tags = Array.isArray(item.tags)
      ? item.tags.map((t) => String(t || "").trim()).filter(Boolean)
      : [];
    if (tags.length > 0) {
      const tagsRow = document.createElement("div");
      tagsRow.className = "news-item-tags";
      tags.forEach((tag) => {
        const span = document.createElement("span");
        span.className = "news-tag";
        span.textContent = "#" + tag;
        tagsRow.appendChild(span);
      });
      article.appendChild(tagsRow);
    }

    return article;
  }

  function renderNews(items) {
    const container = document.getElementById("news-items");
    if (!container) return;
    const valid = items.filter(
      (entry) =>
        entry &&
        typeof entry === "object" &&
        String(entry.date_published || "").trim() &&
        String(entry.title || "").trim() &&
        String(entry.newspiece || "").trim(),
    );
    const ordered = sortItems(valid).slice(0, MAX_ITEMS);
    const fragment = document.createDocumentFragment();
    if (ordered.length === 0) {
      const empty = document.createElement("p");
      empty.className = "news-empty";
      empty.textContent = "No announcements yet.";
      fragment.appendChild(empty);
    } else {
      ordered.forEach((item) => fragment.appendChild(buildItemElement(item)));
    }
    container.replaceChildren(fragment);
  }

  if (typeof fetch !== "function") return;
  fetch("./news.json", { cache: "no-cache" })
    .then((response) => {
      if (!response.ok) throw new Error("HTTP " + response.status);
      return response.json();
    })
    .then((data) => {
      if (Array.isArray(data)) renderNews(data);
    })
    .catch(() => {
      // Keep the statically baked HTML snapshot visible when fetch fails.
    });
})();
