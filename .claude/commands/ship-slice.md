# Ship Slice

Walk the direct-to-master workflow end to end: commit, test, push. No feature
branches — this is a solo project and branching only adds overhead.

## Steps — execute in order, stop on any failure

### 1. Confirm clean state

Run `git status`. If there are uncommitted changes unrelated to this slice, ask
the user what to do before proceeding. Confirm the current branch is `master`.

### 2. Stage the slice

Show `git status` and list the changed files. Ask the user to confirm which
files belong to this slice before staging. Do NOT stage `.env`, `*.key`,
`*.pem`, dump files, logs, or IDE files.

```bash
git add <only the slice's files>
```

### 3. Commit

Write an imperative commit message under 72 chars describing the one thing this
commit does. Add a body only when the "why" isn't obvious.

```bash
git commit -m "<message>"
```

### 4. Run CI-equivalent tests

```bash
mvn -B -ntp -Pci verify
```

If tests fail, **STOP** and report the failures. Do not push a red build.

### 5. Push to master

```bash
git push AIHealthcare_Origin master
```

Do not push feature work to the `showcase` remote — that remote is a mirror,
synced separately (see the `commit` skill / dual-repo push rule).
