#!/usr/bin/env python3
"""
Morning YouTube scan: find AI-healthcare videos worth a comment, ranked by views per day.

Uses the free YouTube Data API v3 with the key in the YOUTUBE_API_KEY environment variable
(never printed, never written to the output file). Standard library only; no LLM calls, so
the project's NO API CHARGES rule is not affected.

For each query it runs two searches (1) newest videos from the last --fresh-hours and
(2) most-viewed videos from the last --days, then fetches views, likes and comment counts,
drops Shorts, removes duplicates, and writes two ranked lists:
  FRESH   published in the last --fresh-hours   (best targets: early comments get seen)
  RISING  older than that, within --days         (gaining attention now)

Quota: 2 searches per query. Google's 2026 quota notes give search its own default bucket of
about 100 calls/day, so 3 queries use 6. Video-detail lookups cost about 1 unit per 50 videos.

Usage (from the repo root):
  set -a; source <(tr -d '\r' < .env); set +a; python -I scripts/youtube_morning.py
  (the tr strips Windows carriage returns that would otherwise stick to the key)
  python -I scripts/youtube_morning.py --query "AI scribe" --query "clinical AI" --top 15
See docs/youtubeRules.md for how the results feed the comment workflow.

@author  Bill Blackmon
@version 1.0
@since   2026-12-25
@updated 2026-12-25
"""
import argparse
import json
import os
import re
import sys
import urllib.error
import urllib.parse
import urllib.request
from datetime import datetime, timedelta, timezone

API = "https://www.googleapis.com/youtube/v3"
DEFAULT_QUERIES = ["AI healthcare", "ambient AI scribe", "medical AI"]
DEFAULT_OUT_DIR = "C:/workspaces/MiscFiles/linkedin-posts/misc/youTube"


def call(endpoint, params, key):
    """GET one API endpoint. Errors are reported without the request URL so the key never leaks."""
    query = urllib.parse.urlencode(dict(params, key=key))
    url = f"{API}/{endpoint}?{query}"
    try:
        with urllib.request.urlopen(url, timeout=30) as resp:
            return json.load(resp)
    except urllib.error.HTTPError as err:
        body = err.read().decode("utf-8", "replace")
        try:
            msg = json.loads(body)["error"]["message"]
        except Exception:
            msg = body[:200]
        raise RuntimeError(f"{endpoint} failed: HTTP {err.code}: {msg}") from None
    except urllib.error.URLError as err:
        raise RuntimeError(f"{endpoint} failed: {err.reason}") from None


def search_ids(query, order, published_after, key, max_results):
    data = call("search", {
        "part": "id", "q": query, "type": "video", "order": order,
        "publishedAfter": published_after, "maxResults": max_results,
        "relevanceLanguage": "en",
    }, key)
    return [i["id"]["videoId"] for i in data.get("items", [])
            if i.get("id", {}).get("videoId")]


def fetch_details(ids, key):
    found = {}
    for start in range(0, len(ids), 50):
        data = call("videos", {
            "part": "snippet,statistics,contentDetails",
            "id": ",".join(ids[start:start + 50]),
        }, key)
        for item in data.get("items", []):
            found[item["id"]] = item
    return found


def parse_duration(iso):
    m = re.fullmatch(r"P(?:(\d+)D)?T?(?:(\d+)H)?(?:(\d+)M)?(?:(\d+)S)?", iso or "")
    if not m:
        return 0
    d, h, mi, s = (int(x) if x else 0 for x in m.groups())
    return d * 86400 + h * 3600 + mi * 60 + s


def fmt_duration(seconds):
    h, rem = divmod(seconds, 3600)
    m, s = divmod(rem, 60)
    return f"{h}:{m:02d}:{s:02d}" if h else f"{m}:{s:02d}"


def is_english(snip):
    """True if the video declares an English language, or (when undeclared) the title is mostly ASCII."""
    lang = (snip.get("defaultAudioLanguage") or snip.get("defaultLanguage") or "").lower()
    if lang:
        return lang.startswith("en")
    title = snip.get("title", "")
    return bool(title) and sum(c.isascii() for c in title) / len(title) >= 0.9


def build_rows(details, now, min_seconds, english_only=True):
    rows = []
    for vid, item in details.items():
        snip, stats = item["snippet"], item.get("statistics", {})
        seconds = parse_duration(item.get("contentDetails", {}).get("duration"))
        if seconds < min_seconds:
            continue  # skip Shorts and very short clips
        if english_only and not is_english(snip):
            continue
        published = datetime.fromisoformat(snip["publishedAt"].replace("Z", "+00:00"))
        age_hours = max((now - published).total_seconds() / 3600, 0.0)
        views = int(stats.get("viewCount", 0))
        rows.append({
            "id": vid, "title": snip["title"], "channel": snip["channelTitle"],
            "views": views,
            "likes": int(stats["likeCount"]) if "likeCount" in stats else None,
            "comments": int(stats["commentCount"]) if "commentCount" in stats else None,
            "age_hours": age_hours,
            "views_per_day": views / max(age_hours / 24, 0.25),
            "seconds": seconds,
        })
    return rows


def fmt_age(hours):
    return f"{hours:.0f}h" if hours < 48 else f"{hours / 24:.1f}d"


def render(title, rows, top):
    lines = [f"== {title} ({min(len(rows), top)} of {len(rows)}) =="]
    if not rows:
        lines.append("  (none found)")
    for n, r in enumerate(sorted(rows, key=lambda x: x["views_per_day"], reverse=True)[:top], 1):
        likes = f"{r['likes']:,}" if r["likes"] is not None else "hidden"
        comments = f"{r['comments']:,}" if r["comments"] is not None else "off"
        lines.append(f"{n:>2}. {r['title']}  |  {r['channel']}")
        lines.append(f"    {r['views']:,} views | {likes} likes | {comments} comments | "
                     f"{r['views_per_day']:,.0f} views/day | {fmt_age(r['age_hours'])} old | "
                     f"{fmt_duration(r['seconds'])}")
        lines.append(f"    https://www.youtube.com/watch?v={r['id']}")
    return "\n".join(lines)


def main():
    ap = argparse.ArgumentParser(description="Rank recent AI-healthcare YouTube videos by views/day.")
    ap.add_argument("--query", action="append", help="search query (repeatable); defaults are used if omitted")
    ap.add_argument("--top", type=int, default=10, help="rows per list (default 10)")
    ap.add_argument("--fresh-hours", type=int, default=48, help="FRESH window in hours (default 48)")
    ap.add_argument("--days", type=int, default=7, help="RISING window in days (default 7)")
    ap.add_argument("--min-minutes", type=float, default=3.0, help="skip videos shorter than this (default 3)")
    ap.add_argument("--any-language", action="store_true", help="include non-English videos (default: English only)")
    ap.add_argument("--out-dir", default=DEFAULT_OUT_DIR, help="folder for the dated result file")
    ap.add_argument("--no-file", action="store_true", help="print only, do not write a file")
    args = ap.parse_args()

    # Video titles contain emoji and non-Latin text; the Windows console default (cp1252) cannot print them.
    sys.stdout.reconfigure(encoding="utf-8", errors="replace")

    # strip() guards against a trailing carriage return when a Windows-format .env is sourced
    key = os.environ.get("YOUTUBE_API_KEY", "").strip()
    if not key:
        sys.exit("YOUTUBE_API_KEY is not set. Run: set -a; source .env; set +a")

    queries = args.query or DEFAULT_QUERIES
    now = datetime.now(timezone.utc)
    fresh_after = (now - timedelta(hours=args.fresh_hours)).strftime("%Y-%m-%dT%H:%M:%SZ")
    week_after = (now - timedelta(days=args.days)).strftime("%Y-%m-%dT%H:%M:%SZ")

    ids, searches = [], 0
    try:
        for q in queries:
            for order, after in (("date", fresh_after), ("viewCount", week_after)):
                ids += search_ids(q, order, after, key, 25)
                searches += 1
        ids = list(dict.fromkeys(ids))  # de-duplicate, keep order
        rows = build_rows(fetch_details(ids, key), now, int(args.min_minutes * 60),
                          english_only=not args.any_language) if ids else []
    except RuntimeError as err:
        sys.exit(f"ERROR: {err}")

    fresh = [r for r in rows if r["age_hours"] <= args.fresh_hours]
    rising = [r for r in rows if r["age_hours"] > args.fresh_hours]

    header = [
        f"YOUTUBE MORNING SCAN {now.astimezone().strftime('%Y-%m-%d %H:%M')}",
        f"Queries: {' | '.join(queries)}",
        f"Searches used: {searches} (default daily search allowance is about 100). "
        f"Videos found: {len(rows)} (Shorts under {args.min_minutes:g} min excluded; "
        f"{'all languages' if args.any_language else 'English only'}).",
        "Ranked by views per day. FRESH = best comment targets; likes may be hidden by the creator.",
        "Before commenting: read docs/youtubeRules.md and get the transcript.",
        "",
    ]
    text = "\n".join(header) + render(f"FRESH: last {args.fresh_hours}h", fresh, args.top) + "\n\n" \
        + render(f"RISING: last {args.days} days", rising, args.top) + "\n"
    print(text)

    if not args.no_file:
        os.makedirs(args.out_dir, exist_ok=True)
        path = os.path.join(args.out_dir, f"{now.astimezone().strftime('%Y-%m-%d')}-morning-scan.txt")
        with open(path, "w", encoding="utf-8") as fh:
            fh.write(text)
        json_path = path[:-4] + ".json"  # machine-readable copy for youtube_transcripts.py --from-scan
        with open(json_path, "w", encoding="utf-8") as fh:
            json.dump({"generated": now.isoformat(), "queries": queries,
                       "fresh": fresh, "rising": rising}, fh, ensure_ascii=False, indent=1)
        print(f"Saved: {path}\nSaved: {json_path}")


if __name__ == "__main__":
    main()
