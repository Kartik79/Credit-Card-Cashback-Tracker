#!/usr/bin/env bash
# Copies the app database off the phone (debug build only, via run-as) and exports it.
source "$(dirname "$0")/lib.sh"
require_device
mkdir -p "$OUT"
rm -f "$OUT"/cashback.db "$OUT"/cashback.db-wal "$OUT"/cashback.db-shm

if ! "$ADB" shell "run-as $PKG ls databases" >/dev/null 2>&1; then
  echo "Cannot read $PKG. Is the app installed, and is it a debug build (tools/deploy.sh installs one)?" >&2
  exit 1
fi
# The -wal file holds recent writes that are not in the main file yet, so copy all three.
for f in cashback.db cashback.db-wal cashback.db-shm; do
  if "$ADB" shell "run-as $PKG ls databases/$f" >/dev/null 2>&1; then
    "$ADB" exec-out "run-as $PKG cat databases/$f" > "$OUT/$f"
  fi
done
echo "Pulled database to $OUT"
"$(dirname "$0")/export.sh" "$OUT/cashback.db"
