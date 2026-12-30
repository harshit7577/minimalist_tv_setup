#!/usr/bin/env bash
# Rebuild the launcher, install it, and push the settings in theme/config.json.
# THEME_ONLY=1 skips the build and only pushes the settings.
set -euo pipefail
. "$(dirname "$0")/common.sh"
[ "${THEME_ONLY:-0}" = 1 ] || launcher/build-and-install.sh
tools/theme.sh setup/vu-55qmp/theme
