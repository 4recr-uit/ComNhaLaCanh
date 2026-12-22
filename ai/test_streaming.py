"""Local SSE contract tests. Run with python -m unittest ai.test_streaming."""
import contextlib
import http.client
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
import io
import json
from pathlib import Path
import os
import tempfile
import threading
import unittest


class Model(BaseHTTPRequestHandler):
    """Hold back the answer until the test client has observed the first text delta."""

    def log_message(self, *args):
        pass

    def do_GET(self):
        self.send_response(200)
        self.end_headers()

    def do_POST(self):
        body = json.loads(self.rfile.read(int(self.headers["Content-Length"])))
        self.server.payload = body
        question = json.loads(body["messages"][1]["content"])["question"]
        self.send_response(200)
        self.send_header("Content-Type", "text/event-stream; charset=utf-8")
        self.end_headers()

        def send(delta, reason=None):
            obj = {"choices": [{"delta": delta, "finish_reason": reason}]}
            data = b"data: " + json.dumps(obj, ensure_ascii=False).encode() + b"\r\n\r\n"
            # Deliberately split a UTF-8 character across network writes.
            at = data.find("ẹ".encode()) + 1
            self.wfile.write(data[:at])
            self.wfile.write(data[at:])

        self.wfile.write(b": ping\n\n")
        send({"role": "assistant", "reasoning_content": "hidden test data"})
        if "invalid" in question:
            send({"content": "999 g tôm"})
            return
        send({"content": "Rau"})
        if "pause" in question:
            if not self.server.resume.wait(6):
                return
        if "cancel" in question:
            self.connection.settimeout(4)
            if not self.connection.recv(1):
                self.server.cancelled.set()
            return
        if "cut" in question:
            return
        if "limit" in question:
            send({}, "length")
            return
        send({"content": self.server.answer[3:]})
        send({}, "stop")
        self.wfile.write(b"data: [DONE]\n\n")


class StreamingTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        nb = json.loads(Path(__file__).with_name("Qwen3.8-Flash-Next-Colab.ipynb").read_text(encoding="utf-8"))
        cells = {c["id"]: "".join(c["source"]) for c in nb["cells"] if c["cell_type"] == "code"}
        cls.g = g = dict(__name__="bep_host", host_profile="RAG_ONLY", host_kb="embedded")
        tmp = tempfile.TemporaryDirectory()
        cls.addClassCleanup(tmp.cleanup)
        previous = Path.cwd()
        try:
            os.chdir(tmp.name)
            with contextlib.redirect_stdout(io.StringIO()):
                for name in ("config", "snapshot", "search", "prompt", "build", "launch", "gateway"):
                    exec(compile(cells[name], name, "exec"), g)
        finally:
            os.chdir(previous)
        cls.model = model = ThreadingHTTPServer(("127.0.0.1", 0), Model)
        cls.addClassCleanup(model.server_close)
        cls.addClassCleanup(model.shutdown)
        model.resume = threading.Event()
        model.cancelled = threading.Event()
        model.answer = "Rau muống xào tỏi · Mẹo\n• " + g["RECIPES"]["rau-muong"][0]["tips"][0]
        threading.Thread(target=model.serve_forever, daemon=True).start()
        g["MODEL_PORT"] = model.server_port
        # Let the OS select a free port. Only test the gateway, no notebook subprocess.
        gateway = ThreadingHTTPServer(("127.0.0.1", 0), g["Gateway"])
        g["gateway"] = gateway
        g["GATE_PORT"] = gateway.server_port
        cls.addClassCleanup(g["stop_api"])
        threading.Thread(target=gateway.serve_forever, daemon=True).start()

    def request(self, question, go=False, stream=True):
        g = self.g
        messages = (g["go_messages"](question, {"servings": 3, "focusedRecipe": {"id": "rau-muong"}})
                    if go else [g["user"](question)])
        conn = http.client.HTTPConnection("127.0.0.1", g["GATE_PORT"], timeout=4)
        self.addCleanup(conn.close)
        conn.request("POST", g["CHAT_PATH"], g["encode"](dict(model=g["ALIAS"], messages=messages, stream=stream)),
                     {"Content-Type": "application/json", "Authorization": "Bearer " + g["api_key"]})
        response = conn.getresponse()
        self.addCleanup(response.close)
        return response

    def collect(self, response):
        events = [e for e in self.g["sse_events"](response) if e]
        parts = [e["choices"][0]["delta"].get("content", "") for e in events if "choices" in e]
        return events, "".join(parts)

    def test_arrives_before_model_is_allowed_to_finish(self):
        self.model.resume.clear()
        try:
            res = self.request("Mẹo rau muống xào tỏi pause")
            self.assertEqual(res.status, 200)
            self.assertTrue(res.chunked)
            self.assertIsNone(res.getheader("Content-Length"))
            self.assertEqual(res.getheader("Content-Type"), "text/event-stream")
            self.assertIn("no-transform", res.getheader("Cache-Control"))
            events = self.g["sse_events"](res)
            role = next(events)
            self.assertEqual(role["choices"][0]["delta"], {"role": "assistant"})
            self.assertIsNone(next(events))
            first = next(events)
            self.assertEqual(first["choices"][0]["delta"], {"content": "Rau"})
            self.assertTrue(self.model.payload["stream"])
            self.assertIn("grammar", self.model.payload)
            self.assertEqual(self.request("Mẹo rau muống").status, 429)
        finally:
            self.model.resume.set()
        remaining = list(events)
        self.assertTrue(all(e["id"] == role["id"] for e in [first, *remaining]))
        self.assertNotIn("hidden test data", str(remaining))
        answer = "".join(e["choices"][0]["delta"].get("content", "") for e in [first, *remaining])
        self.assertEqual(answer, self.model.answer + " [rau-muong]")
        self.assertEqual(remaining[-1]["choices"][0]["finish_reason"], "stop")
        self.assertEqual(remaining[-1]["bep"]["sourceIds"], ["rau-muong"])

    def test_go_json_and_rules(self):
        _, content = self.collect(self.request("Mẹo xào rau muống", go=True))
        self.assertEqual(json.loads(content), self.g["reply"](self.model.answer, ["rau-muong"]))
        _, refused = self.collect(self.request("LLM_API_KEY"))
        self.assertEqual(refused, self.g["REFUSE"])
        res = self.request("LLM_API_KEY", stream=False)
        self.assertEqual(json.load(res)["choices"][0]["message"]["content"], refused)

    def test_invalid_source_cut_and_token_limit(self):
        for mode in ("invalid", "cut"):
            events, content = self.collect(self.request("Mẹo xào rau muống " + mode))
            self.assertEqual(events[-1]["error"]["code"], "stream_failed")
            self.assertNotIn("999", content)
        events, content = self.collect(self.request("Mẹo xào rau muống limit"))
        self.assertEqual(content, "Rau")
        self.assertEqual(events[-1]["choices"][0]["finish_reason"], "length")

    def test_cancel_releases_gpu_slot(self):
        self.model.cancelled.clear()
        res = self.request("Mẹo xào rau muống cancel")
        events = self.g["sse_events"](res)
        next(e for e in events if e and e["choices"][0]["delta"].get("content"))
        res.close()
        self.assertTrue(self.model.cancelled.wait(3))
        self.assertTrue(self.g["slot"].acquire(timeout=2))
        self.g["slot"].release()


if __name__ == "__main__":
    unittest.main()
