#!/usr/bin/env python3
"""Serves a built Flutter web app (spec 014): static files, and index.html for any other path, so that the app
routes (e.g. /account/verify?token=..., the link of the verification e-mail) also work on a reload.

Usage: serve-web.py <build/web directory> <port>
"""
import http.server
import os
import sys


def handler_for(root):
    class SpaHandler(http.server.SimpleHTTPRequestHandler):
        def __init__(self, *args, **kwargs):
            super().__init__(*args, directory=root, **kwargs)

        def send_head(self):
            path = self.translate_path(self.path)
            if not os.path.exists(path):
                self.path = "/index.html"
            return super().send_head()

        def end_headers(self):
            # index.html and the service worker always fresh, so a new build is picked up on reload
            if self.path in ("/", "/index.html", "/flutter_service_worker.js"):
                self.send_header("Cache-Control", "no-cache")
            super().end_headers()

    return SpaHandler


def main():
    if len(sys.argv) != 3:
        sys.exit(__doc__)
    root, port = os.path.abspath(sys.argv[1]), int(sys.argv[2])
    if not os.path.isfile(os.path.join(root, "index.html")):
        sys.exit(f"index.html not found in {root}; build the app first")
    server = http.server.ThreadingHTTPServer(("127.0.0.1", port), handler_for(root))
    print(f"serving {root} at http://localhost:{port}", flush=True)
    server.serve_forever()


if __name__ == "__main__":
    main()
