"""Chạy các ô đã duyệt trong notebook Bếp AI trên máy Linux riêng hoặc kiểm tra RAG bằng CPU."""
import argparse
import json
import os
from pathlib import Path
import signal
import time


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--profile", choices=["4B", "IQ3_XXS", "IQ3_S", "RAG_ONLY"], required=True)
    parser.add_argument("--kb", choices=["embedded", "seed"], default="embedded")
    parser.add_argument("--tunnel", action="store_true", help="Chạy Cloudflare Tunnel sau khi gateway sẵn sàng.")
    parser.add_argument("--public-url", default="", help="URL HTTPS của tunnel để kiểm tra, không thêm /v1.")
    args = parser.parse_args()
    token = os.environ.pop("CF_TUNNEL_TOKEN", None)
    if args.public_url and not args.tunnel:
        parser.error("--public-url cần dùng cùng --tunnel.")
    if args.tunnel and (args.profile == "RAG_ONLY" or not token):
        parser.error("--tunnel cần profile GPU và biến CF_TUNNEL_TOKEN trên máy AI.")
    if args.profile != "RAG_ONLY" and not os.environ.get("LLM_API_KEY"):
        parser.error("Đặt LLM_API_KEY trong môi trường riêng của gateway trước khi chạy.")

    # Như khi chọn Run trên Colab, chỉ chạy notebook trong dự án đã kiểm tra.
    path = Path(__file__).with_name("Qwen3.8-Flash-Next-Colab.ipynb")
    nb = json.loads(path.read_text(encoding="utf-8"))
    sources = {c["id"]: "".join(c["source"]) for c in nb["cells"] if c["cell_type"] == "code"}
    selected = ["config", "snapshot", "search", "prompt", "checks"]
    if args.profile != "RAG_ONLY":
        selected += ["build", "launch", "gateway"]
    if args.tunnel:
        selected.append("tunnel")
    programs = [compile(sources[key], f"{path.name}/{key}", "exec") for key in selected]
    state = dict(__name__="bep_host", host_profile=args.profile, host_kb=args.kb,
                 host_tunnel=args.tunnel, host_url=args.public_url, host_token=token)
    signal.signal(signal.SIGTERM, signal.default_int_handler)
    try:
        for program in programs:
            exec(program, state)
        if args.profile != "RAG_ONLY":
            print("API AI nội bộ tại http://127.0.0.1:8000. Ctrl+C để dừng.", flush=True)
            while state["server"].poll() is None:
                if args.tunnel and state["tunnel"].poll() is not None:
                    raise SystemExit("Cloudflare Tunnel đã dừng. Kiểm tra connector trên Dashboard.")
                time.sleep(2)
            raise SystemExit("llama-server đã dừng. Kiểm tra bep-llama.log.")
    except KeyboardInterrupt:
        pass
    finally:
        if "stop_all" in state:
            state["stop_all"]()


if __name__ == "__main__":
    main()
