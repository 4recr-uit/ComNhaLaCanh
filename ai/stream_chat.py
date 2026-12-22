"""Đọc SSE trực tiếp từ Bếp AI, chỉ dùng thư viện chuẩn Python."""
import argparse
import getpass
import http.client
import json
import os
import sys
import time
from urllib.parse import urlsplit


def connect(base_url):
    url = urlsplit(base_url)
    if (not url.hostname or url.username is not None or url.password is not None
            or url.path not in ("", "/") or url.query or url.fragment):
        raise ValueError("Nhập URL gốc của máy AI, không kèm /v1 hoặc khóa.")
    if url.scheme == "https":
        return http.client.HTTPSConnection(url.hostname, url.port, timeout=135)
    if url.scheme == "http" and url.hostname in ("127.0.0.1", "::1", "localhost"):
        return http.client.HTTPConnection(url.hostname, url.port, timeout=135)
    raise ValueError("Dùng HTTPS khi kết nối tới máy khác.")


def chat(base_url, question, key, model=None):
    conn = connect(base_url)
    headers = {"Authorization": "Bearer " + key, "Accept-Encoding": "identity"}
    try:
        if not model:
            conn.request("GET", "/v1/models", headers=headers)
            with conn.getresponse() as models:
                if models.status != 200:
                    raise RuntimeError(f"Không đọc được danh sách model (HTTP {models.status}).")
                model = json.loads(models.read())["data"][0]["id"]
        payload = {"model": model, "stream": True, "messages": [{"role": "user", "content": question}]}
        start = time.monotonic()
        first = finish = None
        conn.request("POST", "/v1/chat/completions", json.dumps(payload).encode(),
                     {**headers, "Content-Type": "application/json", "Accept": "text/event-stream"})
        with conn.getresponse() as res:
            if res.status != 200:
                raise RuntimeError(f"Gateway HTTP {res.status}. Kiểm tra khóa, tên model và trạng thái GPU.")
            if res.headers.get_content_type() != "text/event-stream":
                raise RuntimeError("Endpoint không trả SSE. Kiểm tra URL, Cloudflare và phiên bản gateway.")
            for line in res:
                if not line.startswith(b"data:"):
                    continue
                data = line[5:].strip()
                if data == b"[DONE]":
                    break
                chunk = json.loads(data)
                if "error" in chunk:
                    raise RuntimeError("Gateway báo lỗi giữa luồng. Không sử dụng câu trả lời dở.")
                choice = chunk["choices"][0]
                content = choice["delta"].get("content")
                if content:
                    if first is None:
                        first = time.monotonic() - start
                    print(content, end="", flush=True)
                if choice.get("finish_reason"):
                    finish = choice["finish_reason"]
            else:
                raise RuntimeError("Mất kết nối trước [DONE].")
            print(flush=True)
            if finish != "stop" or first is None:
                raise RuntimeError("Chưa có câu trả lời đầy đủ. Kiểm tra max_tokens hoặc thử lại.")
            print(f"Chữ đầu {first:.2f}s · Tổng {time.monotonic()-start:.2f}s", file=sys.stderr)
    finally:
        conn.close()


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("question", nargs="?", default="Cách làm rau muống xào tỏi?")
    parser.add_argument("--url", default=os.getenv("QWEN_BASE_URL"), help="URL gốc HTTPS, không thêm /v1")
    parser.add_argument("--model", default=os.getenv("QWEN_MODEL"), help="Bỏ trống để đọc /v1/models")
    args = parser.parse_args()
    if not args.url:
        parser.error("Cần --url hoặc QWEN_BASE_URL.")
    key = os.getenv("QWEN_API_KEY") or os.getenv("LLM_API_KEY") or getpass.getpass("Khóa API AI (ẩn khi nhập) > ")
    if not key or not key.isascii() or not key.isprintable() or any(c.isspace() for c in key):
        parser.error("Khóa cần là chuỗi ASCII, không chứa khoảng trắng.")
    try:
        chat(args.url, args.question, key, args.model)
    except (ValueError, IndexError, KeyError, TypeError, OSError, RuntimeError, http.client.HTTPException) as exc:
        sys.exit(f"\nKhông thể hoàn thành yêu cầu. {exc}")


if __name__ == "__main__":
    main()
