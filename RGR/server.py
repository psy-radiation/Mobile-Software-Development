"""Навчальний сервер GT-07. Публікує два фіксовані годинні інтервали."""
import json
from http.server import BaseHTTPRequestHandler, HTTPServer

HOURS = [
    dict(id="S07", hot=158, cold=72, flow=43, pump=98, origin="REST"),
    dict(id="S08", hot=162, cold=70, flow=44, pump=100, origin="REST"),
]


class Api(BaseHTTPRequestHandler):
    def do_GET(self):
        if self.path != "/hours":
            return self.send_error(404)
        body = json.dumps(HOURS).encode()
        self.send_response(200)
        self.send_header("Content-Type", "application/json")
        self.send_header("Content-Length", str(len(body)))
        self.end_headers()
        self.wfile.write(body)


if __name__ == "__main__":
    HTTPServer(("127.0.0.1", 8777), Api).serve_forever()
