---
name: commit
description: Commit and Push AIHealthcare changes
---

# Commit and Push AIHealthcare changes

Stage changes, commit with a descriptive message, and push to GitHub.

## Steps — execute in order

### 1. Review what changed

```bash
git status -s -- '*.java' '*.html' '*.yml' '*.sql' '*.css' '*.txt' '*.md' | grep -v '^?? node_modules' | grep -v '^?? NotebookLM' | grep -v '^?? BOOT-INF' | grep -v '^?? org/'
```

```bash
git diff --stat
```

### 2. Run selective tests

Only run tests for changed files — NOT the full suite.

Find changed Java files with `git diff --name-only HEAD -- '*.java'`, map each to its test
counterpart (e.g. `FooService.java` → `FooServiceTest.java`), then run:

```bash
mvn test -Dtest="TestClassA,TestClassB" 2>&1 | grep -E '^\[INFO\] (Tests run:|BUILD)|^\[ERROR\]' | tail -10
```

If no test counterparts exist, skip testing.

**STOP if tests fail.** Report the failure and do not commit.

### 3. Stage relevant files

Stage modified and new files that are part of the feature. **Never stage:**
- `.env`, credentials, API keys
- `node_modules/`, `BOOT-INF/`, `.idea/`
- `NotebookLMDirectory/`, dump files, temp files
- `org/` (decompiled Spring classes)

### 4. Commit

Write a commit message that describes the delta since the last commit. Follow this project's style:
- First line: short summary + test count (e.g., "Feature name — 1380 tests")
- Body: bullet points of what changed
- End with: `Co-Authored-By: Claude Opus 4.6 <noreply@anthropic.com>`

Use HEREDOC format for the message.

### 5. Push to private repo

```bash
git push AIHealthcare_Origin master
```

Note: the remote is named `AIHealthcare_Origin`, not `origin`.

### 6. Sync the showcase (public) repo — via the script ONLY

After every push to the private repo, run:

```bash
bash scripts/sync-showcase.sh --dry-run   # verify the stripped tree, push nothing
bash scripts/sync-showcase.sh             # fast-forward push of one new public commit
```

Never run git commands against `C:/workspaces/SpringAIClaude/aihealthcare-showcase` by hand
(no `reset --hard private/master`, no manual commits, no force-push) — that pattern
re-published the entire private history, sale/outreach files included (2026-12-22). If the
commit adds a new sensitive file or directory, add it to `EXCLUDE_PATHS` in
`scripts/sync-showcase.sh` in the same commit. If the script aborts, stop and report.
