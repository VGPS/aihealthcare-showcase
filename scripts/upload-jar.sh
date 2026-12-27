#!/usr/bin/env bash
# Safely upload the application JAR to EC2. Does NOT restart the service.
#
#   bash scripts/upload-jar.sh [path/to/app.jar]      # default: newest target/*.jar (not *.original)
#
# Why this exists (2026-12-27): the old deploy ran `scp app.jar ec2-user@host:/opt/aihealthcare/app.jar`,
# which overwrites the file IN PLACE while the old JVM is still running from it. The JVM loads classes
# and resources from the jar lazily, so for the minutes between upload and restart it threw
# NoClassDefFoundError / "template might not exist" and served HTTP 500s (e.g. 151 errors on Dec 22).
#
# Fix: upload to app.jar.new, verify the SHA-256 matches, then rename over app.jar. A rename replaces the
# directory entry but leaves the old file's data intact for the running process (it keeps its open file),
# so the old JVM keeps working until the caller restarts the service. Same directory = same filesystem,
# so the rename is atomic.
#
# Overrides: EC2_KEY, EC2_IP, REMOTE_DIR.
set -euo pipefail

KEY="${EC2_KEY:-C:/workspaces/SpringAIClaude/N_VaKeyPair.pem}"
IP="${EC2_IP:-100.61.13.237}"
REMOTE_DIR="${REMOTE_DIR:-/opt/aihealthcare}"
JAR="${1:-$(ls -t target/*.jar 2>/dev/null | grep -v '\.original$' | head -1)}"

if [ -z "$JAR" ] || [ ! -f "$JAR" ]; then
  echo "upload-jar: no jar found (build first: mvn package -DskipTests)" >&2
  exit 1
fi

SSH=(ssh -i "$KEY" -o ConnectTimeout=20 "ec2-user@${IP}")
LOCAL_SHA="$(sha256sum "$JAR" | cut -d' ' -f1)"
echo "upload-jar: $JAR ($(du -h "$JAR" | cut -f1), sha256 ${LOCAL_SHA:0:12}…)"

scp -i "$KEY" "$JAR" "ec2-user@${IP}:${REMOTE_DIR}/app.jar.new"

REMOTE_SHA="$("${SSH[@]}" "sha256sum ${REMOTE_DIR}/app.jar.new | cut -d' ' -f1")"
if [ "$LOCAL_SHA" != "$REMOTE_SHA" ]; then
  "${SSH[@]}" "rm -f ${REMOTE_DIR}/app.jar.new"
  echo "upload-jar: checksum mismatch (local ${LOCAL_SHA:0:12}… vs remote ${REMOTE_SHA:0:12}…); app.jar untouched" >&2
  exit 1
fi

"${SSH[@]}" "mv -f ${REMOTE_DIR}/app.jar.new ${REMOTE_DIR}/app.jar"
echo "upload-jar: app.jar replaced atomically; running service is untouched until you restart it"
