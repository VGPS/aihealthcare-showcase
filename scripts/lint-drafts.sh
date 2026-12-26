#!/usr/bin/env bash
# lint-drafts.sh — run the REAL SlopLinter.lintWiki() on LinkedIn post, newsletter and
# YouTube comment draft files. Zero LLM cost; no Maven build or running app needed.
#
# Usage:
#   scripts/lint-drafts.sh <draft.txt> [<draft2.txt> ...]
#
# Prints a score and PASS/FAIL per option, plus every WARN/BLOCK finding, and exits 1 if
# any option fails (score < 80, any BLOCK, or a newsletter body over 8,000 chars).
# Copy the printed lines into the draft file's "LINT RESULTS" header (linkedInRules.md
# requires a real run, not a manual pass).
#
# How it works: copies application/.../SlopLinter.java (package line stripped, so the
# repo file is never touched) plus scripts/lint/DraftLintRunner.java into a temp dir,
# compiles them there, runs, and deletes the temp dir. Nothing is written to the repo.
#
# Section markers it recognises are documented in scripts/lint/DraftLintRunner.java.
set -euo pipefail

if [ "$#" -lt 1 ]; then
  echo "usage: scripts/lint-drafts.sh <draft.txt> [<draft2.txt> ...]" >&2
  exit 2
fi

REPO="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
LINTER_SRC="$REPO/application/src/main/java/com/wgblackmon/aihealthcare/infrastructure/summary/SlopLinter.java"
RUNNER_SRC="$REPO/scripts/lint/DraftLintRunner.java"

for f in "$LINTER_SRC" "$RUNNER_SRC"; do
  [ -f "$f" ] || { echo "missing: $f" >&2; exit 2; }
done

TMP="$(mktemp -d)"
trap 'rm -rf "$TMP"' EXIT

sed '/^package /d' "$LINTER_SRC" > "$TMP/SlopLinter.java"
cp "$RUNNER_SRC" "$TMP/DraftLintRunner.java"

# Windows-native java needs Windows-style paths; harmless elsewhere.
if command -v cygpath >/dev/null 2>&1; then
  WTMP="$(cygpath -m "$TMP")"
else
  WTMP="$TMP"
fi

# Resolve each draft path to an absolute path BEFORE running (the JVM runs from the temp dir).
ABS_ARGS=()
for a in "$@"; do
  p="$(cd "$(dirname "$a")" && pwd)/$(basename "$a")"
  if command -v cygpath >/dev/null 2>&1; then p="$(cygpath -m "$p")"; fi
  ABS_ARGS+=("$p")
done

javac -d "$WTMP" "$WTMP/SlopLinter.java" "$WTMP/DraftLintRunner.java"
java -cp "$WTMP" DraftLintRunner "${ABS_ARGS[@]}"
