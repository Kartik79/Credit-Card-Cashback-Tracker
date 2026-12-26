#!/usr/bin/env bash
# macOS mDNS helpers (adb's own mDNS discovery does not see the phone on this Mac).

# Prints instance names for a service type, e.g. _adb-tls-connect._tcp
mdns_browse() {
  local type="$1" tmp; tmp="$(mktemp)"
  dns-sd -B "$type" local >"$tmp" 2>/dev/null & local p=$!
  sleep "${2:-3}"; kill "$p" 2>/dev/null; wait "$p" 2>/dev/null || true
  awk -v t="$type." '$2=="Add" && $6==t {print $7}' "$tmp" | sort -u
  rm -f "$tmp"
}

# Prints ip:port for an instance of a service type.
mdns_resolve() {
  local name="$1" type="$2" tmp host port ip; tmp="$(mktemp)"
  dns-sd -L "$name" "$type" local >"$tmp" 2>/dev/null & local p=$!
  sleep 2; kill "$p" 2>/dev/null; wait "$p" 2>/dev/null || true
  read -r host port < <(sed -n 's/.*can be reached at \([^ ]*\)\.:\([0-9]*\).*/\1 \2/p' "$tmp" | head -1)
  rm -f "$tmp"
  [ -n "${host:-}" ] || return 1
  tmp="$(mktemp)"
  dns-sd -G v4 "$host" >"$tmp" 2>/dev/null & p=$!
  sleep 2; kill "$p" 2>/dev/null; wait "$p" 2>/dev/null || true
  ip="$(awk '$2=="Add" {print $6}' "$tmp" | grep -E '^[0-9.]+$' | head -1)"
  rm -f "$tmp"
  [ -n "$ip" ] && echo "$ip:$port"
}
