#!/usr/bin/env bash
# QR pairing, like Android Studio's "Pair devices using Wi-Fi".
# Phone: Developer options > Wireless debugging > Pair device with QR code, then scan the code shown here.
# Needs mDNS (multicast) to work on your Wi-Fi so the Mac can find the phone.
source "$(dirname "$0")/lib.sh"
QRENCODE="$(command -v qrencode || echo /opt/homebrew/bin/qrencode)"
[ -x "$QRENCODE" ] || { echo "Install qrencode: brew install qrencode" >&2; exit 1; }

NAME="cashback-$RANDOM"
PASS="$(openssl rand -hex 5)"
"$ADB" start-server >/dev/null 2>&1
PAYLOAD="WIFI:T:ADB;S:$NAME;P:$PASS;;"
mkdir -p "$OUT"
"$QRENCODE" -s 10 -o "$OUT/pair-qr.png" "$PAYLOAD"
open "$OUT/pair-qr.png" 2>/dev/null || true   # opens in Preview, easier to scan than the terminal
"$QRENCODE" -t ANSIUTF8 "$PAYLOAD"
echo "Scan this on the phone (Wireless debugging > Pair device with QR code). Waiting about 60s..."

source "$ROOT/tools/mdns.sh"
for _ in $(seq 1 20); do
  if mdns_browse _adb-tls-pairing._tcp 2 | grep -qx "$NAME"; then
    ADDR="$(mdns_resolve "$NAME" _adb-tls-pairing._tcp || true)"
    [ -n "$ADDR" ] || continue
    echo "Phone found at $ADDR, pairing..."
    "$ADB" pair "$ADDR" "$PASS"
    sleep 2
    auto_connect || true
    "$ADB" devices
    exit 0
  fi
done
echo "Phone not found. Make sure the QR scan completed on the phone, then run this again." >&2
exit 1
