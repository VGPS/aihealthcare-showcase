#!/usr/bin/env bash
# sync-showcase.sh — the ONLY sanctioned way to update the public showcase repo.
#
# Publishes this private repo's pushed master onto the public aihealthcare-showcase
# repo as ONE new, append-only commit whose tree is private/master minus every
# path in EXCLUDE_PATHS. The new commit's parent is the PREVIOUS PUBLIC commit,
# never a private commit, so public history can never inherit private ancestry
# and the push is a plain fast-forward (no --force, ever).
#
# Usage:
#   scripts/sync-showcase.sh --dry-run     build + verify the stripped tree, push nothing
#   scripts/sync-showcase.sh               build, verify, fast-forward push
#   scripts/sync-showcase.sh --scrub-history <path> [<path> ...]
#                                          one-time purge of paths from ALL public history
#
# A PreToolUse hook in .claude/settings.json blocks any other Bash command that
# touches "showcase" + push/--force, so this script is the only path to the
# public remote.
#
# History of this script:
#   2026-11-16  Built after docs/Acquire_notes.md was found live in the public repo
#               (third failure of the "remember to strip before every sync" pattern).
#   2026-12-23  Redesigned. The old design ran `git reset --hard private/master`,
#               stripped on top, then force-pushed. That made public history IDENTICAL
#               to the entire private history, so every sync re-published every
#               sensitive file ever committed -- including paths already moved out
#               of the private tree (acquire/, linkedin-posts/), which the old
#               `[ -e "$f" ]` strip check could not even see. It undid a multi-hour
#               filter-repo scrub in a single run.
set -euo pipefail

SHOWCASE_DIR="C:/workspaces/SpringAIClaude/aihealthcare-showcase"
SHOWCASE_REMOTE_URL="git@github.com:VGPS/aihealthcare-showcase.git"

# Native Windows ssh (Git Bash's ssh cannot reach the agent).
export GIT_SSH_COMMAND="C:/Windows/System32/OpenSSH/ssh.exe"

# Paths that must never be public. Matched as an exact file or a directory prefix.
# See feedback_showcase_mirror memory for the incident history behind each entry.
EXCLUDE_PATHS=(
  "William_Blackmon_Resume.docx"
  "docs/outreach"
  "docs/plan-alerts-slack-webhooks.md"
  "AIHealthcare-Marketing-Plan-v2.md"
  "data_input/seed_acquisition_outreach.sql"
  "data_input/update_acquisition_contacts_tier1.sql"
  "data_input/update_acquisition_contacts_tier2.sql"
  "data_input/update_acquisition_contacts_tier3.sql"
  "data_input/update_brian_eastwood_linkedin.sql"
  "data_input/load_cto_prospects.sql"
  "data_input/prospect_schema.sql"
  "data_input/seed_outreach_from_prospects.sql"
  "marketing-plan.md"
  "docs/Acquire_notes.md"
  "acquire"
  "linkedin-posts"
  "docs/AIGovernance_Legal_tie_in.txt"
  "data_input/cto_outreach_messages.txt"
  "data_input/outreach_cli.js"
  "pom.xml"
  "application/src/main/resources/data.sql"
  "application/src/main/resources/application.yml"
  "CLAUDE.md"
  "CLAUDE_karpathy.md"
  ".claude"
  "docs/CONVENTIONS.md"
  "docs/flow-lint-rules.md"
  "docs/linkedInRules.md"
  "docs/youtubeRules.md"
  "docs/verified-facts.md"
  "docs"
)

# ---------------------------------------------------------------------------
# --scrub-history: rewrite every ref on the public remote to remove paths from
# ALL history (a normal sync only keeps NEW commits clean). One filter-repo pass
# for all paths -- far faster than one pass per path.
# ---------------------------------------------------------------------------
if [ "${1:-}" = "--scrub-history" ]; then
  shift
  if [ "$#" -lt 1 ]; then
    echo "usage: sync-showcase.sh --scrub-history <path> [<path> ...]" >&2
    exit 2
  fi
  FILTER_ARGS=()
  for p in "$@"; do FILTER_ARGS+=(--path "$p"); done

  WORK_DIR="$(mktemp -d)"
  MIRROR_DIR="$WORK_DIR/aihealthcare-showcase-mirror.git"

  echo "[sync-showcase --scrub-history] cloning mirror of public showcase repo..."
  git clone --mirror "$SHOWCASE_REMOTE_URL" "$MIRROR_DIR"

  cd "$MIRROR_DIR"
  echo "[sync-showcase --scrub-history] purging $* from all history on all refs..."
  git filter-repo "${FILTER_ARGS[@]}" --invert-paths --force

  echo "[sync-showcase --scrub-history] force-pushing rewritten history (mirror push)..."
  git remote add origin "$SHOWCASE_REMOTE_URL"
  # GitHub refuses to rewrite refs/pull/*; that rejection is expected and harmless.
  git push --force --mirror origin || echo "[sync-showcase --scrub-history] push reported rejections (expected for refs/pull/*) -- verify branches below"
  git ls-remote origin 'refs/heads/*'

  echo "[sync-showcase --scrub-history] done. Cleaning up temp mirror clone."
  cd /
  rm -rf "$WORK_DIR"
  exit 0
fi

DRY_RUN=0
case "${1:-}" in
  "")        ;;
  --dry-run) DRY_RUN=1 ;;
  *)         echo "usage: sync-showcase.sh [--dry-run | --scrub-history <path>...]" >&2; exit 2 ;;
esac

cd "$SHOWCASE_DIR"

echo "[sync-showcase] fetching private/master and public origin/master..."
git fetch private master
git fetch origin master

PRIVATE_TIP="$(git rev-parse private/master)"
PUBLIC_TIP="$(git rev-parse origin/master)"
PUBLIC_TREE="$(git rev-parse 'origin/master^{tree}')"

# Guard: the raw private tip must never already be reachable from public history.
if git merge-base --is-ancestor "$PRIVATE_TIP" "$PUBLIC_TIP"; then
  echo "[sync-showcase] ABORT: private tip ${PRIVATE_TIP:0:8} is already an ancestor of public origin/master." >&2
  echo "                Public history contains raw private commits. Run --scrub-history before syncing." >&2
  exit 1
fi

# Build the stripped tree in a throwaway index -- the showcase working copy and
# its real index are never touched, so nothing sensitive is ever checked out here.
TMP_INDEX="$(mktemp -u)"
trap 'rm -f "$TMP_INDEX"' EXIT
export GIT_INDEX_FILE="$TMP_INDEX"
git read-tree "$PRIVATE_TIP"
git rm -r -q --cached --ignore-unmatch -- "${EXCLUDE_PATHS[@]}"
NEW_TREE="$(git write-tree)"
unset GIT_INDEX_FILE

# Verify: re-read the finished tree and fail hard if any excluded path survived.
LEAKS=()
while IFS= read -r f; do
  for p in "${EXCLUDE_PATHS[@]}"; do
    case "$f" in
      "$p"|"$p"/*) LEAKS+=("$f") ;;
    esac
  done
done < <(git ls-tree -r --name-only "$NEW_TREE")
if [ "${#LEAKS[@]}" -gt 0 ]; then
  echo "[sync-showcase] ABORT: excluded paths survived stripping:" >&2
  printf '  %s\n' "${LEAKS[@]}" >&2
  exit 1
fi

if [ "$NEW_TREE" = "$PUBLIC_TREE" ]; then
  echo "[sync-showcase] public repo already matches private ${PRIVATE_TIP:0:8} (stripped) -- nothing to publish."
  exit 0
fi

echo "[sync-showcase] stripped tree verified clean (${#EXCLUDE_PATHS[@]} exclusion rules)."
echo "[sync-showcase] change vs current public tip:"
git diff --stat "$PUBLIC_TREE" "$NEW_TREE" | tail -5

if [ "$DRY_RUN" -eq 1 ]; then
  echo "[sync-showcase] --dry-run: nothing pushed."
  exit 0
fi

NEW_COMMIT="$(git commit-tree "$NEW_TREE" -p "$PUBLIC_TIP" \
  -m "sync: mirror of private@${PRIVATE_TIP:0:8} ($(date -u +%Y-%m-%d))")"

echo "[sync-showcase] fast-forward pushing ${NEW_COMMIT:0:8} to public origin (no force)..."
git push origin "$NEW_COMMIT:refs/heads/master"

# Keep the local scratch checkout aligned with public history.
git checkout -q -f master 2>/dev/null || git checkout -q -f -B master origin/master
git reset -q --hard "$NEW_COMMIT"

echo "[sync-showcase] done. public origin/master -> ${NEW_COMMIT:0:8}"
