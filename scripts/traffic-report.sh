#!/usr/bin/env bash
# Runs scripts/traffic_report.py on the EC2 host over ssh (it needs sudo to read the nginx logs).
# Nothing is copied to or left on the server: the script is piped through stdin.
#
#   bash scripts/traffic-report.sh            # last 7 days
#   bash scripts/traffic-report.sh --days 30
#
# Overrides: EC2_KEY, EC2_IP. Read-only, zero API cost.
set -euo pipefail
KEY="${EC2_KEY:-C:/workspaces/SpringAIClaude/N_VaKeyPair.pem}"
IP="${EC2_IP:-100.61.13.237}"
HERE="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
ssh -i "$KEY" -o ConnectTimeout=20 "ec2-user@${IP}" "python3 - $*" < "$HERE/traffic_report.py"
