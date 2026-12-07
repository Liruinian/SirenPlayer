#!/usr/bin/env python3
"""Aggregate opt-in playback and download failure counts without identifying requests."""
from contextlib import closing, contextmanager
import argparse
import datetime
import json
import re
import sqlite3
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from pathlib import Path

MAX_BODY = 1024
FIELDS = {"schema", "versionCode", "reportId", "playbackErrors", "downloadErrors"}
REPORT_ID = re.compile(r"^[a-f0-9]{8}-[a-f0-9]{4}-4[a-f0-9]{3}-[89ab][a-f0-9]{3}-[a-f0-9]{12}$")


def valid(body):
    if not isinstance(body, dict) or set(body) != FIELDS:
        return False
    report_id = body["reportId"]
    if not isinstance(report_id, str) or REPORT_ID.fullmatch(report_id) is None:
        return False
    for name, minimum, maximum in (
        ("schema", 1, 1), ("versionCode", 1, 2147483647),
        ("playbackErrors", 0, 10000), ("downloadErrors", 0, 10000),
    ):
        value = body[name]
        if type(value) is not int or not minimum <= value <= maximum:
            return False
    return body["playbackErrors"] > 0 or body["downloadErrors"] > 0


def purge(db, day):
    cutoff = (day - datetime.timedelta(days=29)).isoformat()
    db.execute("DELETE FROM seen WHERE day < ?", (cutoff,))
    db.execute("DELETE FROM totals WHERE day < ?", (cutoff,))


@contextmanager
def open_db(path):
    with closing(sqlite3.connect(path, timeout=5)) as db, db:
        yield db


def save(path, body):
    day = datetime.datetime.now(datetime.timezone.utc).date().isoformat()
    with open_db(path) as db:
        inserted = db.execute(
            "INSERT OR IGNORE INTO seen(report_id, day) VALUES (?, ?)",
            (body["reportId"], day),
        ).rowcount
        if inserted:
            db.execute(
                """INSERT INTO totals(day, version_code, playback_errors, download_errors)
                   VALUES(?, ?, ?, ?)
                   ON CONFLICT(day, version_code) DO UPDATE SET
                       playback_errors = playback_errors + excluded.playback_errors,
                       download_errors = download_errors + excluded.download_errors""",
                (day, body["versionCode"], body["playbackErrors"], body["downloadErrors"]),
            )


class Server(ThreadingHTTPServer):
    def __init__(self, port, database):
        super().__init__(("127.0.0.1", port), Handler)
        self.database = database
        self.last_purge = None

    def service_actions(self):
        day = datetime.datetime.now(datetime.timezone.utc).date()
        if self.last_purge != day:
            try:
                with open_db(self.database) as db:
                    purge(db, day)
                self.last_purge = day
            except sqlite3.Error:
                pass


class Handler(BaseHTTPRequestHandler):
    def setup(self):
        self.request.settimeout(5)
        super().setup()

    def log_message(self, *_):
        pass

    def do_GET(self):
        self.reply(204 if self.path == "/telemetry/v1" else 404)

    def do_POST(self):
        if self.path != "/telemetry/v1":
            self.reply(404)
            return
        if self.headers.get_content_type() != "application/json":
            self.reply(415)
            return
        try:
            length = int(self.headers["Content-Length"])
            if not 0 < length <= MAX_BODY:
                self.reply(413)
                return
            raw = self.rfile.read(length)
            body = json.loads(raw) if len(raw) == length else None
        except (TypeError, ValueError, OSError):
            self.reply(400)
            return
        if not valid(body):
            self.reply(400)
            return
        try:
            save(self.server.database, body)
        except sqlite3.Error:
            self.reply(503)
            return
        self.reply(204)

    def reply(self, status):
        self.send_response(status)
        self.send_header("Content-Length", "0")
        self.send_header("Cache-Control", "no-store")
        if status == 204:
            self.send_header("X-Siren-Telemetry", "1")
        self.end_headers()


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--database", type=Path, required=True)
    parser.add_argument("--port", type=int, default=8765)
    args = parser.parse_args()
    with open_db(args.database) as db:
        db.execute("PRAGMA journal_mode = WAL")
        db.execute("CREATE TABLE IF NOT EXISTS seen (report_id TEXT PRIMARY KEY, day TEXT NOT NULL)")
        db.execute("""CREATE TABLE IF NOT EXISTS totals (
                    day TEXT, version_code INTEGER, playback_errors INTEGER, download_errors INTEGER,
                    PRIMARY KEY(day, version_code))""")
    with Server(args.port, args.database) as server:
        server.serve_forever()


if __name__ == "__main__":
    main()

