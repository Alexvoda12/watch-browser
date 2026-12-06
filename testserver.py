#!/usr/bin/env python3
"""Small local test site for Watch Browser (GeckoView) verification."""
import http.server
import socketserver
import urllib.parse

PORT = 8001


class Handler(http.server.BaseHTTPRequestHandler):
    server_version = "WatchTest/1.0"

    def _send(self, body: str, status=200, headers=None):
        data = body.encode("utf-8")
        self.send_response(status)
        self.send_header("Content-Type", "text/html; charset=utf-8")
        self.send_header("Content-Length", str(len(data)))
        self.send_header("Cache-Control", "no-store")
        for name, value in (headers or {}).items():
            self.send_header(name, value)
        self.end_headers()
        self.wfile.write(data)

    def do_GET(self):
        parsed = urllib.parse.urlparse(self.path)
        path = parsed.path
        query = urllib.parse.parse_qs(parsed.query or "")

        if path == "/file.txt":
            data = b"Watch Browser download test\n" * 20
            self.send_response(200)
            self.send_header("Content-Type", "text/plain")
            self.send_header("Content-Disposition", 'attachment; filename="watch-test.txt"')
            self.send_header("Content-Length", str(len(data)))
            self.end_headers()
            self.wfile.write(data)
            return

        if path == "/redirect":
            self.send_response(302)
            self.send_header("Location", "/test.html")
            self.send_header("Content-Length", "0")
            self.end_headers()
            return

        if path == "/cookies.html":
            self._send(
                "<!doctype html><meta name=viewport content='width=device-width'>"
                "<title>Cookies</title><body style='font:20px sans-serif;background:#fff'>"
                "<h1>Cookies</h1><p id=c>waiting</p>"
                "<script>document.getElementById('c').textContent="
                "document.cookie || 'no cookie'</script></body>"
            )
            return

        if path == "/page2.html":
            self._send(
                "<!doctype html><meta name=viewport content='width=device-width'>"
                "<title>Second page</title><body style='font:20px sans-serif;background:#efe'>"
                "<h1>Second page</h1><p>History back should work.</p>"
                "<a href='/test.html'>back to test page</a></body>",
                headers={"Set-Cookie": "second=42; Path=/"},
            )
            return

        q = query.get("q", [""])[0]
        escaped_q = (q or "").replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
        body = f"""<!doctype html>
<html><head><meta name="viewport" content="width=device-width, initial-scale=1">
<title>Watch Browser Test</title>
<style>
body {{ font: 18px/1.35 sans-serif; margin: 12px; background: #fff; color: #111; }}
h1 {{ font-size: 28px; margin: 8px 0 12px; }}
#js {{ color: #060; font-weight: bold; }}
.box {{ width: 70%; height: 120px; background: #f80; border: 3px solid #000; margin: 12px 0; }}
input {{ font-size: 18px; width: 60%; }}
.tall {{ height: 1400px; background: linear-gradient(#eef, #fdd); padding-top: 10px; }}
</style></head><body>
<h1>Watch Browser Test</h1>
<p id="js">JavaScript: waiting…</p>
<p>Cookie: <b id="cookie">waiting…</b></p>
<p>Form query: <b id="query">{escaped_q or "(none)"}</b></p>
<div class="box" id="box">fixed 70% box</div>
<form action="/test.html" method="get">
  <input name="q" value="{escaped_q}" placeholder="type text">
  <button type="submit">Submit</button>
</form>
<p>
<a id="next" href="/page2.html">Open second page</a><br>
<a id="newtab" href="/page2.html" target="_blank">Open in new tab</a><br>
<a id="download" href="/file.txt">Download file</a><br>
<a id="redirect" href="/redirect">Redirect test</a>
</p>
<p><button id="jsbutton" onclick="document.getElementById('js').textContent='JavaScript: button OK'">Run JavaScript</button></p>
<p><button id="setcookie" onclick="document.cookie='watch_test=1; Path=/; Max-Age=3600';document.getElementById('cookie').textContent=document.cookie">Set JS cookie</button></p>
<p><button id="geo" onclick="navigator.geolocation.getCurrentPosition(function(p){{document.getElementById('js').textContent='geo OK'}},function(e){{document.getElementById('js').textContent='geo error '+e.code}})">Ask geolocation</button></p>
<p><button id="alert" onclick="alert('alert from page');document.getElementById('js').textContent='alert dismissed'">Alert</button></p>
<p><button id="popup" onclick="window.open('/page2.html')">Popup</button></p>
<div class="tall">Scrollable lower area<br>
<p>Line 1</p><p>Line 2</p><p>Line 3</p><p>Line 4</p>
<p>Line 5</p><p>Line 6</p><p>Line 7</p><p>Line 8</p>
<p>Line 9</p><p>Line 10</p><p>Line 11</p><p>Line 12</p>
</div>
<script>
try {{
  document.getElementById('js').textContent = 'JavaScript: OK ' + (2 + 2);
  document.getElementById('cookie').textContent = document.cookie || 'no cookie';
}} catch (e) {{
  document.getElementById('js').textContent = 'JavaScript error: ' + e;
}}
</script>
</body></html>"""
        self._send(body, headers={"Set-Cookie": "server_test=1; Path=/"})

    def log_message(self, fmt, *args):
        print("%s - %s" % (self.address_string(), fmt % args))


if __name__ == "__main__":
    socketserver.TCPServer.allow_reuse_address = True
    with socketserver.TCPServer(("127.0.0.1", PORT), Handler) as httpd:
        print("test server on", PORT)
        httpd.serve_forever()
