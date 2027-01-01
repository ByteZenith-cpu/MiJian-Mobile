"""Build the local, verifiable offline voice model ZIP. No downloader, no network access.

Usage: python tools/make_voice_model_zip.py <model-dir> <output.zip>
"""
import hashlib
import sys
import zipfile
from pathlib import Path

MODEL_ID = "sherpa-onnx-streaming-zipformer-small-ctc-zh-int8-2025-04-01"
FILES = ("model.int8.onnx", "tokens.txt")


def main():
    if len(sys.argv) != 3:
        raise SystemExit(__doc__)
    source, target = Path(sys.argv[1]), Path(sys.argv[2])
    target.parent.mkdir(parents=True, exist_ok=True)
    with zipfile.ZipFile(target, "w", zipfile.ZIP_DEFLATED, compresslevel=6) as out:
        for name in FILES:
            data = (source / name).read_bytes()
            print(name, len(data), hashlib.sha256(data).hexdigest())
            out.writestr(name, data)
        out.writestr("model.id", MODEL_ID.encode("utf-8"))
    data = target.read_bytes()
    print("zip", len(data), hashlib.sha256(data).hexdigest())


if __name__ == "__main__":
    main()
