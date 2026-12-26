#!/usr/bin/env bash
# Shared helpers for the phone tools.
set -euo pipefail

PKG="com.kartik.cashback"
ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
OUT="$ROOT/tools/out"

ANDROID_HOME="${ANDROID_HOME:-$HOME/Library/Android/sdk}"
ADB="${ADB:-$ANDROID_HOME/platform-tools/adb}"
[ -x "$ADB" ] || ADB="$(command -v adb || true)"
[ -n "$ADB" ] || { echo "adb not found. Install the Android SDK platform-tools or set ADB=/path/to/adb." >&2; exit 1; }

# Kotlin 2.0 cannot run on newer JDKs (e.g. 27), so always use 21 unless CASHBACK_JAVA_HOME is set.
JAVA_HOME="${CASHBACK_JAVA_HOME:-/opt/homebrew/opt/openjdk@21}"
export JAVA_HOME ANDROID_HOME

LAST_FILE="$ROOT/tools/.last_device"

device_count() { "$ADB" devices | awk 'NR>1 && $2=="device"' | wc -l | tr -d ' '; }

# Tries to reconnect without user input: last used address first, then phones advertising
# wireless debugging on the local network (mDNS).
auto_connect() {
  [ -f "$LAST_FILE" ] && "$ADB" connect "$(cat "$LAST_FILE")" >/dev/null 2>&1 || true
  [ "$(device_count)" != "0" ] && return 0
  source "$ROOT/tools/mdns.sh"
  local name addr
  for name in $(mdns_browse _adb-tls-connect._tcp); do
    addr="$(mdns_resolve "$name" _adb-tls-connect._tcp || true)"
    if [ -n "$addr" ] && "$ADB" connect "$addr" 2>/dev/null | grep -q "connected to"; then
      echo "$addr" > "$LAST_FILE"; return 0
    fi
  done
}

require_device() {
  "$ADB" start-server >/dev/null 2>&1 || true
  [ "$(device_count)" = "0" ] && { echo "No phone connected, trying to reconnect..." >&2; auto_connect; }
  local n
  n="$(device_count)"
  if [ "$n" = "0" ]; then
    echo "Still no phone. Turn on Wireless debugging (same Wi-Fi), or run tools/connect.sh <ip:port>, or plug in USB." >&2
    exit 1
  fi
  if [ "$n" -gt 1 ] && [ -z "${ANDROID_SERIAL:-}" ]; then
    echo "More than one device connected. Set ANDROID_SERIAL=<serial from 'adb devices'>." >&2
    exit 1
  fi
}
