# تحويل Cairo-TTS لـ ONNX (انسخ الملف كله في خلية واحدة على Google Colab ودوس تشغيل)
# لسه ما اتجرّبش: لو طلع خطأ ابعتلي سكرين شوت.

!pip -q install huggingface_hub pyyaml

import pathlib, shutil, subprocess, sys, time, yaml
from huggingface_hub import login, snapshot_download

login()  # الصق توكن Hugging Face هنا في المربع اللي هيظهر (مش في الشات)

m = pathlib.Path(snapshot_download(
    "mohammedaly22/Cairo-TTS",
    allow_patterns=["*.safetensors", "*.yaml", "*.json", "*.model", "voice.wav", "voices/*"]))

ex = pathlib.Path("/content/ex")
subprocess.run(["git", "clone", "-q", "--recurse-submodules",
                "https://github.com/KevinAHM/pocket-tts-onnx-export", str(ex)], check=True)
req = ex / "requirements.txt"
pkgs = ["-r", str(req)] if req.exists() else ["pocket-tts", "onnx", "onnxruntime"]
subprocess.run([sys.executable, "-m", "pip", "-q", "install", *pkgs], check=True)

cfg = yaml.safe_load((m / "config.yaml").read_text(encoding="utf-8"))
cfg["weights_path"] = str(m / cfg["weights_path"])
table = cfg["flow_lm"]["lookup_table"]
table["tokenizer_path"] = str(m / table["tokenizer_path"])
cfg["capitalize_first_letter"] = False
conf = pathlib.Path("/content/cairo.yaml")
conf.write_text(yaml.safe_dump(cfg, allow_unicode=True), encoding="utf-8")

start = time.time()
subprocess.run([sys.executable, "export.py", "--config", str(conf), "--quantize"], cwd=ex, check=True)

out = pathlib.Path("/content/cairo_onnx")
shutil.copytree(m, out, ignore=shutil.ignore_patterns("*.safetensors", ".*"), dirs_exist_ok=True)
for f in ex.rglob("*"):
    if f.is_file() and f.suffix in (".onnx", ".json", ".npy", ".data", ".model") and f.stat().st_mtime >= start:
        shutil.copy(f, out / f.name)

print(sorted((p.name, p.stat().st_size // 1_000_000) for p in out.iterdir() if p.is_file()))
shutil.make_archive("/content/cairo_onnx", "zip", out)

from google.colab import files
files.download("/content/cairo_onnx.zip")
