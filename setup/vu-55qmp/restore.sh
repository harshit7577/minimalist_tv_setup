#!/usr/bin/env bash
# Undo everything: re-enable the 32 packages and the stock launcher, give it Home, reset Private DNS.
set -euo pipefail
. "$(dirname "$0")/common.sh"
for n in 4 3 2 1; do tools/restore.sh "setup/vu-55qmp/batch$n.txt"; done
tools/venv/bin/python -I tools/tv.py 'settings put global private_dns_mode opportunistic'
tools/venv/bin/python -I tools/tv.py 'settings delete global private_dns_specifier'
tools/venv/bin/python -I tools/tv.py 'settings put secure screensaver_enabled 1; settings put system screen_off_timeout 900000'
echo "Done. Packages still disabled (should be none):"
tools/venv/bin/python -I tools/tv.py 'pm list packages -d'
