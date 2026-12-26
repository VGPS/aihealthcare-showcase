#!/usr/bin/env bash
# youtube_daily.sh — the zero-LLM-cost half of the daily YouTube routine.
#
#   1. scripts/youtube_morning.py   scan AI-healthcare videos, rank by views/day (YouTube Data API, free key)
#   2. scripts/youtube_transcripts.py  download transcripts for the top FRESH and RISING candidates
#
# It NEVER posts anything and makes no LLM calls. Claim-checking and comment drafting are a separate,
# human-started step (the /goYouTube command and the youtube-comment-drafter agent).
#
# Usage (from anywhere):  bash scripts/youtube_daily.sh [extra youtube_morning.py options]
#   e.g. bash scripts/youtube_daily.sh --query "AI scribe" --top 15
# Environment: YOUTUBE_API_KEY comes from .env (read here, never printed).
# Output: C:/workspaces/MiscFiles/linkedin-posts/misc/youTube/ (scan .txt/.json, transcripts/ folder)
set -euo pipefail

REPO="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
OUT_DIR="C:/workspaces/MiscFiles/linkedin-posts/misc/youTube"
VENV_PY="C:/workspaces/MiscFiles/venv-youtube/Scripts/python.exe"
TODAY="$(date +%F)"

cd "$REPO"
[ -f .env ] || { echo "no .env in $REPO" >&2; exit 2; }
[ -x "$VENV_PY" ] || { echo "missing transcript venv: $VENV_PY (see docs/youtubeRules.md)" >&2; exit 2; }

# .env is in Windows (CRLF) format; strip carriage returns so values are clean.
set -a
# shellcheck disable=SC1090
source <(tr -d '\r' < .env)
set +a

echo "=== $(date '+%Y-%m-%d %H:%M') YouTube daily run ==="
python -I scripts/youtube_morning.py "$@"

SCAN_JSON="$OUT_DIR/$TODAY-morning-scan.json"
[ -f "$SCAN_JSON" ] || { echo "scan JSON not found: $SCAN_JSON" >&2; exit 1; }

echo
echo "=== Downloading transcripts for top candidates ==="
# The transcript step does not need the API key, so it is removed from that process's environment.
env -u YOUTUBE_API_KEY "$VENV_PY" -I scripts/youtube_transcripts.py \
  --from-scan "$SCAN_JSON" --fresh 3 --rising 3 --min-views 1000 || \
  echo "(transcript step reported failures; the scan results above are still valid)"

echo
echo "Done. Next step (human-started): run /goYouTube in Claude Code to review candidates and draft comments."
