#!/usr/bin/env python3
"""Local dashboard for the Cashback Tracker data pulled from the phone.

Serves http://127.0.0.1:8765 (this Mac only). Reads tools/out/cashback.db and computes
cashback with the same Kotlin engine as the app (cli module). "Refresh from phone" runs tools/pull.sh.
"""
import json
import os
import sqlite3
import subprocess
import sys
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
OUT = ROOT / "tools" / "out"
DB = OUT / "cashback.db"
WEB = ROOT / "tools" / "web"
CLI = ROOT / "cli" / "build" / "install" / "cashback-cli" / "bin" / "cashback-cli"
JAVA_HOME = os.environ.get("CASHBACK_JAVA_HOME", "/opt/homebrew/opt/openjdk@21")
HOST, PORT = "127.0.0.1", int(os.environ.get("CASHBACK_PORT", "8765"))


def rows(sql):
    # The pulled DB may have a -wal file next to it; sqlite applies it on open.
    con = sqlite3.connect(DB)
    con.row_factory = sqlite3.Row
    try:
        return [dict(r) for r in con.execute(sql)]
    finally:
        con.close()


def build_data():
    if not DB.exists():
        return {"error": "No data yet. Click 'Refresh from phone'."}
    cards = rows("SELECT * FROM cards ORDER BY id")
    txns = rows("SELECT * FROM transactions ORDER BY txnEpochDay DESC, id DESC")
    unparsed = rows("SELECT id, sender, body, receivedAt, reason FROM unparsed_sms WHERE resolved = 0 ORDER BY receivedAt DESC")
    for t in txns:
        t["international"] = bool(t["international"])
        t["excluded"] = bool(t["excluded"])
    for c in cards:
        c["active"] = bool(c["active"])
    engine_in = json.dumps({"cards": cards, "txns": txns, "cycles": 12})
    env = dict(os.environ, JAVA_HOME=JAVA_HOME)
    res = subprocess.run([str(CLI)], input=engine_in, capture_output=True, text=True, env=env)
    if res.returncode != 0:
        return {"error": "Engine failed: " + res.stderr[-2000:]}
    engine = json.loads(res.stdout)
    pulled_at = int(DB.stat().st_mtime * 1000)
    return {"pulledAt": pulled_at, "engine": engine, "txns": txns, "unparsed": unparsed}


class Handler(BaseHTTPRequestHandler):
    def log_message(self, fmt, *args):
        pass  # keep SMS-derived paths out of the terminal

    def send(self, code, body, ctype):
        data = body.encode() if isinstance(body, str) else body
        self.send_response(code)
        self.send_header("Content-Type", ctype)
        self.send_header("Content-Length", str(len(data)))
        self.send_header("Cache-Control", "no-store")
        self.end_headers()
        self.wfile.write(data)

    def do_GET(self):
        if self.path in ("/", "/index.html"):
            self.send(200, (WEB / "index.html").read_bytes(), "text/html; charset=utf-8")
        elif self.path == "/api/data":
            self.send(200, json.dumps(build_data()), "application/json")
        else:
            self.send(404, "not found", "text/plain")

    def do_POST(self):
        # Only same-origin requests from the page may trigger a phone pull.
        origin = self.headers.get("Origin", "")
        if origin not in (f"http://{HOST}:{PORT}", f"http://localhost:{PORT}"):
            return self.send(403, "forbidden", "text/plain")
        if self.path == "/api/refresh":
            res = subprocess.run([str(ROOT / "tools" / "pull.sh")], capture_output=True, text=True, cwd=ROOT)
            ok = res.returncode == 0
            msg = (res.stdout + res.stderr).strip().splitlines()[-1:] if not ok else ["Pulled from phone"]
            self.send(200 if ok else 500, json.dumps({"ok": ok, "message": " ".join(msg)}), "application/json")
        else:
            self.send(404, "not found", "text/plain")


def main():
    if not CLI.exists():
        print("Building the cashback engine CLI...")
        env = dict(os.environ, JAVA_HOME=JAVA_HOME)
        subprocess.run([str(ROOT / "gradlew"), ":cli:installDist", "-q"], cwd=ROOT, env=env, check=True)
    server = ThreadingHTTPServer((HOST, PORT), Handler)
    url = f"http://{HOST}:{PORT}"
    print(f"Cashback dashboard at {url}  (Ctrl+C to stop)")
    if "--no-open" not in sys.argv:
        subprocess.run(["open", url])
    try:
        server.serve_forever()
    except KeyboardInterrupt:
        pass


if __name__ == "__main__":
    main()
