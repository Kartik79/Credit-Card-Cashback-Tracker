# Phone tools

Run from the project root. The phone must be connected over ADB (wireless or USB).

| Script | What it does |
|---|---|
| `tools/connect.sh pair <ip:port> <code>` | One-time wireless pairing (Developer options > Wireless debugging > Pair with code) |
| `tools/connect.sh <ip:port>` | Connect (use the port on the main Wireless debugging screen) |
| `tools/pull.sh` | Copy the app database from the phone and export it |
| `tools/export.sh [db]` | Re-export from the last pulled copy |
| `tools/deploy.sh` | Run domain tests, build, install over the old app, launch it |
| `python3 tools/dashboard.py` | Local dashboard at http://127.0.0.1:8765 (this Mac only). "Refresh from phone" runs `pull.sh` |

Output goes to `tools/out/` (git-ignored): `unparsed.txt`, `transactions.csv`, `cashback.db`.

Notes
- Pulling works only for the debug build, which `deploy.sh` installs. The release build blocks `run-as`.
- The files contain your SMS text. Delete `tools/out/` when you are done.

## Pairing helpers

| Script | What it does |
|---|---|
| `tools/pair-qr.sh` | Pairing with a QR code (needs `brew install qrencode`). Phone: Wireless debugging > Pair device with QR code |
| `tools/mdns.sh` | Internal helper. Finds the phone with macOS `dns-sd` because adb's own discovery misses it on macOS |

On macOS, allow your terminal under System Settings > Privacy & Security > Local Network, or pairing fails with `protocol fault`.
