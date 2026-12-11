#!/usr/bin/env python3
import http.server
import os
import socketserver
from urllib.parse import urlparse

PORT = int(os.environ.get("PORT", 3000))
DIRECTORY = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))


class APKHTTPRequestHandler(http.server.SimpleHTTPRequestHandler):
    def __init__(self, *args, **kwargs):
        super().__init__(*args, directory=DIRECTORY, **kwargs)

    def guess_type(self, path):
        clean_path = urlparse(path).path.lower()
        if clean_path.endswith(".apk"):
            return "application/vnd.android.package-archive"
        if clean_path.endswith(".zip"):
            return "application/zip"
        if clean_path.endswith("sha256sums.txt") or clean_path.endswith(".txt"):
            return "text/plain; charset=utf-8"
        return super().guess_type(path)

    def end_headers(self):
        clean_path = urlparse(self.path).path
        lower_path = clean_path.lower()
        if lower_path.endswith(".apk") or lower_path.endswith(".zip"):
            filename = os.path.basename(clean_path)
            self.send_header("Content-Disposition", f'attachment; filename="{filename}"')
            self.send_header("Cache-Control", "no-cache, no-store, must-revalidate")
        self.send_header("X-Content-Type-Options", "nosniff")
        super().end_headers()

    def do_GET(self):
        parsed = urlparse(self.path)
        if parsed.path in ("/", ""):
            self.path = "/download.html"
        return super().do_GET()


def run_server():
    socketserver.TCPServer.allow_reuse_address = True
    with socketserver.TCPServer(("", PORT), APKHTTPRequestHandler) as httpd:
        print(f"Serving AKASH SOCIAL release artifacts on port {PORT} from {DIRECTORY}")
        httpd.serve_forever()


if __name__ == "__main__":
    run_server()
