"""VietOCR checkpoint storage: downloaded once, verified, then reused offline."""
import hashlib
import os
import shutil
import tempfile
from pathlib import Path
from urllib.request import urlopen

VIETOCR_SOURCE = "https://vocr.vn/data/vietocr/"
VIETOCR_SHA256 = "380512193a8b6cbf6fad80deacdc9b6939d10d473d199892fc6408d13775ea59"


def _sha256(path):
    digest = hashlib.sha256()
    with open(path, "rb") as stream:
        for chunk in iter(lambda: stream.read(1024 * 1024), b""):
            digest.update(chunk)
    return digest.hexdigest()


def ensure_vietocr(model_dir):
    import yaml

    model_dir = Path(model_dir)
    config_path = model_dir / "vietocr.yml"
    weights_path = model_dir / "vgg_transformer.pth"
    model_dir.mkdir(parents=True, exist_ok=True)

    if not config_path.exists():
        config = {}
        for name in ("base.yml", "vgg-transformer.yml"):
            with urlopen(VIETOCR_SOURCE + "config/" + name, timeout=30) as response:
                config.update(yaml.safe_load(response))
        config_path.write_text(yaml.safe_dump(config, allow_unicode=True), encoding="utf-8")

    if not weights_path.exists():
        # Verify before moving into place, so an interrupted download is never used.
        handle, temporary = tempfile.mkstemp(dir=model_dir, suffix=".part")
        try:
            with os.fdopen(handle, "wb") as target, \
                    urlopen(VIETOCR_SOURCE + "vgg_transformer.pth", timeout=90) as response:
                shutil.copyfileobj(response, target)
            if _sha256(temporary) != VIETOCR_SHA256:
                raise RuntimeError("The VietOCR checkpoint does not match the expected SHA-256.")
            os.replace(temporary, weights_path)
        finally:
            if os.path.exists(temporary):
                os.unlink(temporary)
    return config_path, weights_path
