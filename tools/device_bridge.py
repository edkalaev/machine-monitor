"""Temporary local bridge: exposes only two authenticated firmware endpoints."""
import hmac
import json
import os
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from urllib.request import Request, urlopen
from urllib.error import HTTPError, URLError

TOKEN = os.environ.get("DEVICE_TOKEN", "")
if len(TOKEN) < 32 or not TOKEN.isascii():
    raise SystemExit("Set a temporary ASCII DEVICE_TOKEN (at least 32 characters).")

class Bridge(BaseHTTPRequestHandler):
    def setup(self):
        super().setup()
        self.connection.settimeout(5)

    def answer(self, status, data):
        self.send_response(status)
        self.send_header("Content-Type", "application/json")
        self.send_header("Cache-Control", "no-store")
        self.send_header("Content-Length", str(len(data)))
        self.end_headers()
        self.wfile.write(data)

    def error(self, status):
        self.answer(status, json.dumps({"status": status}).encode())

    def forward(self):
        if (self.command, self.path) not in (("GET", "/api/device/control"), ("POST", "/api/state")):
            return self.error(404)
        supplied = self.headers.get("X-Device-Token", "")
        if not hmac.compare_digest(supplied.encode(), TOKEN.encode()):
            return self.error(401)
        body = None
        if self.command == "POST":
            try:
                length = int(self.headers.get("Content-Length", "0"))
            except ValueError:
                return self.error(400)
            if not 0 < length <= 8192 or self.headers.get("Transfer-Encoding"):
                return self.error(400)
            body = self.rfile.read(length)
        request = Request("http://127.0.0.1:8080" + self.path, data=body,
                          method=self.command, headers={"Content-Type": "application/json"})
        try:
            with urlopen(request, timeout=5) as response:
                self.answer(response.status, response.read())
        except HTTPError as e:
            self.error(e.code)
        except (URLError, TimeoutError):
            self.error(502)

    do_GET = do_POST = forward

if __name__ == "__main__":
    print("ESP32 bridge: http://127.0.0.1:8081", flush=True)
    ThreadingHTTPServer(("127.0.0.1", 8081), Bridge).serve_forever()
