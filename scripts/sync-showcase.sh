#!/usr/bin/env bash
# sync-showcase.sh — the ONLY sanctioned way to update the public showcase repo.
#
# Mirrors this private repo's master onto the public aihealthcare-showcase
# repo, stripping sale/outreach-strategy files BEFORE the public push, in one
# atomic sequence. A PreToolUse hook in .claude/settings.json blocks any other
# git command that touches "showcase" + push/--force, specifically so this
# script is the only path that can reach the public remote.
#
# Built 2026-11-16 after docs/Acquire_notes.md (asking-price history,
# negotiation strategy) was found live in the public repo -- the third time
# the old "remember to strip before every sync" pattern failed
# (2026-10-18, 2026-10-28, 2026-11-16).
set -euo pipefail

SHOWCASE_DIR="C:/workspaces/SpringAIClaude/aihealthcare-showcase"
SHOWCASE_REMOTE_URL="git@github.com:VGPS/aihealthcare-showcase.git"

# One-time full-history purge mode: scripts/sync-showcase.sh --scrub-history <path>
# Rewrites every branch/ref on the public showcase remote to permanently remove
# a path from its entire history (not just the current tip), via git-filter-repo
# against a fresh mirror clone, then force-mirror-pushes the rewritten history
# back. Added 2026-12-19 to purge application/src/main/resources/application.yml
# (the full RSS/feed source list) after deciding the source list should never
# have been public -- a normal sync only strips the file going forward, it does
# not rewrite already-pushed history on any branch.
if [ "${1:-}" = "--scrub-history" ]; then
  SCRUB_PATH="${2:?usage: sync-showcase.sh --scrub-history <path-to-purge>}"
  WORK_DIR="$(mktemp -d)"
  MIRROR_DIR="$WORK_DIR/aihealthcare-showcase-mirror.git"

  export GIT_SSH_COMMAND="C:/Windows/System32/OpenSSH/ssh.exe"

  echo "[sync-showcase --scrub-history] cloning mirror of public showcase repo..."
  git clone --mirror "$SHOWCASE_REMOTE_URL" "$MIRROR_DIR"

  cd "$MIRROR_DIR"
  echo "[sync-showcase --scrub-history] purging '$SCRUB_PATH' from all history on all refs..."
  git filter-repo --path "$SCRUB_PATH" --invert-paths --force

  echo "[sync-showcase --scrub-history] force-pushing rewritten history (mirror push)..."
  git remote add origin "$SHOWCASE_REMOTE_URL"
  git push --force --mirror origin

  echo "[sync-showcase --scrub-history] done. Cleaning up temp mirror clone."
  cd /
  rm -rf "$WORK_DIR"
  exit 0
fi

# Files that must never be public. See feedback_showcase_mirror memory for
# the incident history behind each entry.
EXCLUDE_PATHS=(
  "docs/outreach/acquisition-outreach-targets.md"
  "docs/outreach/acquisition-outreach-targets-raw-research.md"
  "data_input/seed_acquisition_outreach.sql"
  "data_input/update_acquisition_contacts_tier1.sql"
  "data_input/update_acquisition_contacts_tier2.sql"
  "data_input/update_acquisition_contacts_tier3.sql"
  "data_input/update_brian_eastwood_linkedin.sql"
  "docs/outreach/AIHealthcare-Sale-Listing-Draft.md"
  "docs/outreach/acquire-notes.txt"
  "docs/outreach/FlippaNotes.txt"
  "docs/outreach/AIHealthcare-Marketing-Plan-v2.md"
  "marketing-plan.md"
  "docs/Acquire_notes.md"
  "acquire"
  "linkedin-posts/misc/MessageToAcquireInterests.txt"
  "docs/AIGovernance_Legal_tie_in.txt"
  "pom.xml"
  "application/src/main/resources/data.sql"
  "application/src/main/resources/application.yml"
)

cd "$SHOWCASE_DIR"

echo "[sync-showcase] fetching private..."
git fetch private

echo "[sync-showcase] resetting to private/master..."
git reset --hard private/master

echo "[sync-showcase] stripping excluded files..."
TO_STRIP=()
for f in "${EXCLUDE_PATHS[@]}"; do
  [ -e "$f" ] && TO_STRIP+=("$f")
done

if [ "${#TO_STRIP[@]}" -gt 0 ]; then
  git rm -r --cached --ignore-unmatch -- "${TO_STRIP[@]}" >/dev/null
  rm -rf -- "${TO_STRIP[@]}"
  git commit -m "chore: strip sale-sensitive files before public mirror sync" >/dev/null
  echo "[sync-showcase] stripped: ${TO_STRIP[*]}"
else
  echo "[sync-showcase] nothing to strip -- clean."
fi

echo "[sync-showcase] pushing to public origin..."
git push origin master --force

echo "[sync-showcase] done."
