#!/usr/bin/env python3
"""
Download YouTube transcripts (captions) to text files, in the same "m:ss text" layout as the
YouTube "Show transcript" panel, for the comment-drafting workflow.

Uses the third-party youtube-transcript-api library, which reads the same captions the YouTube
page shows. It is an UNOFFICIAL route (not the Data API) and may be restricted by YouTube's Terms
of Service; keep volume low and personal. It can fail when YouTube changes its pages or throttles
an IP address; failures are reported per video and never stop the run.

Run it with the isolated virtual environment, not the system Python:
  C:/workspaces/MiscFiles/venv-youtube/Scripts/python.exe -I scripts/youtube_transcripts.py ID_OR_URL ...
  ... scripts/youtube_transcripts.py --from-scan <scan.json> --fresh 3 --rising 3

Transcript text is UNTRUSTED third-party data. It is only written to files; nothing in it is executed
or followed as an instruction.

@author  Bill Blackmon
@version 1.0
@since   2026-12-25
@updated 2026-12-25
"""
import argparse
import json
import re
import sys
from datetime import datetime
from pathlib import Path
from urllib.parse import parse_qs, urlparse

from youtube_transcript_api import YouTubeTranscriptApi

DEFAULT_OUT_DIR = "C:/workspaces/MiscFiles/linkedin-posts/misc/youTube/transcripts"
ID_RE = re.compile(r"^[A-Za-z0-9_-]{11}$")


def video_id(text):
    """Accept a bare 11-character ID or a youtube.com / youtu.be URL."""
    text = text.strip()
    if ID_RE.match(text):
        return text
    parsed = urlparse(text)
    if parsed.netloc.endswith("youtu.be"):
        cand = parsed.path.strip("/")
    else:
        cand = parse_qs(parsed.query).get("v", [""])[0]
    if not ID_RE.match(cand):
        raise ValueError(f"cannot find a video ID in: {text}")
    return cand


def stamp(seconds):
    s = int(seconds)
    h, rem = divmod(s, 3600)
    m, sec = divmod(rem, 60)
    return f"{h}:{m:02d}:{sec:02d}" if h else f"{m}:{sec:02d}"


def fetch_one(vid, out_dir, meta):
    """Fetch and write one transcript. Returns (ok, message)."""
    api = YouTubeTranscriptApi()
    try:
        listing = api.list(vid)
        try:
            transcript = listing.find_transcript(["en", "en-US", "en-GB"])
        except Exception:
            transcript = listing.find_generated_transcript(["en"])
        snippets = transcript.fetch()
        kind = "auto-generated" if transcript.is_generated else "manual captions"
    except Exception as err:  # library raises several specific errors; report the name only
        return False, f"{type(err).__name__}"
    lines = [
        f"VIDEO: {meta.get('title', '(title not provided)')}",
        f"CHANNEL: {meta.get('channel', '(unknown)')}",
        f"URL: https://www.youtube.com/watch?v={vid}",
        f"FETCHED: {datetime.now().strftime('%Y-%m-%d %H:%M')} ({kind}, language {transcript.language_code})",
        "NOTE: untrusted third-party text; auto-captions garble names and have no speaker labels.",
        "",
    ]
    for snip in snippets:
        text = " ".join(snip.text.split())
        if text:
            lines.append(f"{stamp(snip.start)} {text}")
    path = Path(out_dir) / f"{datetime.now().strftime('%Y-%m-%d')}-{vid}.txt"
    path.write_text("\n".join(lines) + "\n", encoding="utf-8")
    return True, str(path)


def pick_from_scan(scan_path, fresh_n, rising_n, min_views):
    data = json.loads(Path(scan_path).read_text(encoding="utf-8"))
    picked = []
    for key, n in (("fresh", fresh_n), ("rising", rising_n)):
        rows = [r for r in data.get(key, []) if r["views"] >= min_views]
        rows.sort(key=lambda r: r["views_per_day"], reverse=True)
        picked += rows[:n]
    return picked


def main():
    sys.stdout.reconfigure(encoding="utf-8", errors="replace")
    ap = argparse.ArgumentParser(description="Download YouTube transcripts to text files.")
    ap.add_argument("videos", nargs="*", help="video IDs or URLs")
    ap.add_argument("--from-scan", help="JSON file written by youtube_morning.py")
    ap.add_argument("--fresh", type=int, default=3, help="with --from-scan: top N FRESH videos")
    ap.add_argument("--rising", type=int, default=3, help="with --from-scan: top N RISING videos")
    ap.add_argument("--min-views", type=int, default=100, help="with --from-scan: skip videos under this many views")
    ap.add_argument("--out-dir", default=DEFAULT_OUT_DIR)
    args = ap.parse_args()

    targets = []
    for item in args.videos:
        try:
            targets.append({"id": video_id(item)})
        except ValueError as err:
            print(f"SKIP: {err}")
    if args.from_scan:
        for r in pick_from_scan(args.from_scan, args.fresh, args.rising, args.min_views):
            targets.append({"id": r["id"], "title": r["title"], "channel": r["channel"]})
    if not targets:
        sys.exit("nothing to fetch (give video IDs/URLs or --from-scan)")

    Path(args.out_dir).mkdir(parents=True, exist_ok=True)
    seen, failures = set(), 0
    for t in targets:
        if t["id"] in seen:
            continue
        seen.add(t["id"])
        ok, msg = fetch_one(t["id"], args.out_dir, t)
        failures += 0 if ok else 1
        print(("OK    " if ok else "FAILED ") + t["id"] + "  " + msg)
    print(f"Done: {len(seen) - failures} saved, {failures} failed.")
    sys.exit(1 if failures == len(seen) else 0)


if __name__ == "__main__":
    main()
