#!/usr/bin/env bash
# Builds the debug app, installs it over the existing one (data is kept), and opens it.
source "$(dirname "$0")/lib.sh"
require_device
cd "$ROOT"
./gradlew :domain:test :app:installDebug
"$ADB" shell monkey -p "$PKG" -c android.intent.category.LAUNCHER 1 >/dev/null 2>&1 || true
echo "Installed and launched. Open Settings > Re-scan if parsers changed."
