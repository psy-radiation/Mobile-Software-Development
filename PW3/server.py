"""Локальний навчальний REST API. Дані зберігаються до перезапуску."""
import json
import secrets
from http.server import BaseHTTPRequestHandler, HTTPServer

rows = {1: {"id": 1, "well": "Гейзер № 1", "temp": 162.5},
        2: {"id": 2, "well": "Джерело № 2", "temp": 148.0}}
sessions = {}


class Api(BaseHTTPRequestHandler):
    def send(self, code, obj):
        data = json.dumps(obj).encode()
        self.send_response(code)
        self.send_header("Content-Type", "application/json")
        self.send_header("Content-Length", str(len(data)))
        self.end_headers()
        self.wfile.write(data)

    def request_data(self):
        size = int(self.headers.get("Content-Length", 0))
        if size > 4096:
            raise ValueError()
        return json.loads(self.rfile.read(size)) if size else {}

    def serve(self):
        try:
            data = self.request_data()
            if self.path == "/login" and self.command == "POST":
                name = data["login"]
                if name not in ("operator", "guest") or data["password"] != "geo123":
                    return self.send(401, {})
                token = name + "." + secrets.token_hex(16)
                sessions["Bearer " + token] = name
                return self.send(200, {"token": token})
            role = sessions.get(self.headers.get("Authorization"))
            if not role:
                return self.send(401, {})
            if self.path != "/readings":
                return self.send(404, {})
            if self.command == "GET":
                return self.send(200, list(rows.values()))
            if role != "operator":
                return self.send(403, {})
            key = data["id"]
            if key and key not in rows:
                return self.send(404, {})
            if self.command == "DELETE":
                del rows[key]
            else:
                if not 1 <= len(data["well"].strip()) <= 40 or not 0 <= data["temp"] <= 300:
                    return self.send(400, {})
                key = key or max(rows, default=0) + 1
                rows[key] = dict(id=key, well=data["well"], temp=data["temp"])
            self.send(200, list(rows.values()))
        except (KeyError, ValueError, TypeError, AttributeError):
            self.send(400, {})

    do_POST = do_GET = do_DELETE = serve


if __name__ == "__main__":
    HTTPServer(("127.0.0.1", 8765), Api).serve_forever()
