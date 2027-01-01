#!/usr/bin/env python3
"""
NOVA AI - mock OpenAI-compatible server for end-to-end testing.

Runs a /v1/chat/completions endpoint that:
  * supports SSE streaming (with tool-call deltas) and JSON responses
  * requires an Authorization: Bearer header (any key except "bad-key")
  * simulates 429 when the key is "ratelimited" and 401 for "bad-key"
  * simulates a coding agent that uses the file tools

Usage:
    python3 tools/mock-openai-server.py [port]

Then in NOVA AI add a provider:
    Base URL : http://<this-machine-ip>:8787/v1
    API key : any (e.g. sk-mock)
    Model    : mock
"""
import json
import sys
import time
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer

PORT = int(sys.argv[1]) if len(sys.argv) > 1 else 8787


def sse(*chunks):
    out = []
    for c in chunks:
        out.append(f"data: {json.dumps(c)}\n\n")
    out.append("data: [DONE]\n\n")
    return "".join(out).encode()


class Handler(BaseHTTPRequestHandler):
    protocol_version = "HTTP/1.1"

    def log_message(self, *args):
        pass

    def _read_body(self):
        length = int(self.headers.get("Content-Length", 0))
        return json.loads(self.rfile.read(length) or b"{}")

    def _auth_error(self):
        body = {"error": {"message": "Incorrect API key provided", "type": "invalid_request_error", "code": "invalid_api_key"}}
        self.send_response(401)
        self.send_header("Content-Type", "application/json")
        self.end_headers()
        self.wfile.write(json.dumps(body).encode())

    def do_POST(self):
        if not self.path.endswith("/chat/completions"):
            self.send_response(404)
            self.send_header("Content-Type", "application/json")
            self.end_headers()
            self.wfile.write(b'{"error":{"message":"not found"}}')
            return

        auth = self.headers.get("Authorization", "")
        key = auth.removeprefix("Bearer ").strip()
        if not key:
            self._auth_error()
            return
        if key == "bad-key":
            self._auth_error()
            return
        if key == "ratelimited":
            self.send_response(429)
            self.send_header("Content-Type", "application/json")
            self.end_headers()
            self.wfile.write(json.dumps({"error": {"message": "Rate limit exceeded"}}).encode())
            return

        body = self._read_body()
        stream = body.get("stream", False)
        messages = body.get("messages", [])
        user_text = next((m["content"] for m in reversed(messages) if m.get("role") == "user"), "")
        tools = body.get("tools") or []
        tool_names = [t["function"]["name"] for t in tools]

        # the mock agent: on "list files"-ish requests, emit a tool call
        use_tool = tools and ("file" in user_text.lower() or "list" in user_text.lower() or "create" in user_text.lower())

        if stream:
            self.send_response(200)
            self.send_header("Content-Type", "text/event-stream")
            self.send_header("Cache-Control", "no-cache")
            self.end_headers()

            self.wfile.write(sse({"choices": [{"delta": {"role": "assistant", "content": "I'll inspect the project.\n\n"}}]}))
            self.wfile.flush()
            time.sleep(0.1)

            if use_tool:
                self.wfile.write(sse(
                    {"choices": [{"delta": {"tool_calls": [{"index": 0, "id": "call_1", "function": {"name": "list_files", "arguments": "{\"path\":\"\""}}]}}]},
                    {"choices": [{"delta": {"tool_calls": [{"index": 0, "function": {"arguments": "\"}"}}]}}]},
                ))
                self.wfile.flush()
                time.sleep(0.1)
                self.wfile.write(sse({"choices": [{"delta": {"role": "assistant", "content": "\n\nDone. The project is ready."}}]}))
            else:
                self.wfile.write(sse(
                    {"choices": [{"delta": {"content": f"Mock reply to: {user_text[:60]}"}}]},
                    {"choices": [{"delta": {"content": "\n\n*streamed from the mock server*"}}]},
                ))
            self.wfile.flush()
            return

        # non-streaming
        if use_tool:
            response = {
                "id": "chatcmpl-mock-1",
                "choices": [{
                    "index": 0,
                    "message": {
                        "role": "assistant",
                        "content": "I'll inspect the project.",
                        "tool_calls": [{
                            "id": "call_1",
                            "type": "function",
                            "function": {"name": "list_files", "arguments": "{\"path\":\"\"}"},
                        }],
                    },
                    "finish_reason": "tool_calls",
                }],
            }
        else:
            response = {
                "id": "chatcmpl-mock-1",
                "choices": [{
                    "index": 0,
                    "message": {"role": "assistant", "content": f"Mock reply to: {user_text[:60]}"},
                    "finish_reason": "stop",
                }],
            }
        self.send_response(200)
        self.send_header("Content-Type", "application/json")
        self.end_headers()
        self.wfile.write(json.dumps(response).encode())


if __name__ == "__main__":
    server = ThreadingHTTPServer(("0.0.0.0", PORT), Handler)
    print(f"Mock OpenAI server on http://0.0.0.0:{PORT}/v1 (streaming + tools). Ctrl+C to stop.")
    try:
        server.serve_forever()
    except KeyboardInterrupt:
        pass
