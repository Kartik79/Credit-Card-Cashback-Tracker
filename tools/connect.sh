#!/usr/bin/env bash
# Usage:
#   tools/connect.sh pair <ip:pairing-port> <6-digit-code>   (one time)
#   tools/connect.sh <ip:connect-port>                        (after the phone's IP/port changes)
#   tools/connect.sh                                          (just show connected devices)
source "$(dirname "$0")/lib.sh"
case "${1:-}" in
  pair) [ $# -eq 3 ] || { echo "usage: connect.sh pair <ip:port> <code>" >&2; exit 1; }
        "$ADB" pair "$2" "$3" ;;
  "")   auto_connect ;;
  *)    "$ADB" connect "$1"; mkdir -p "$(dirname "$LAST_FILE")"; echo "$1" > "$LAST_FILE" ;;
esac
"$ADB" devices
