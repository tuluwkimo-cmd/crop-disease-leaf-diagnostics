"""Downloads and unpacks the open datasets and the starting network:  python fetch_data.py <data folder>

About 6 GB. Needs curl, and bsdtar (the `tar` that comes with Windows 10/11 and macOS;
on Linux install libarchive-tools).
"""
import glob
import os
import shutil
import subprocess
import sys
import zipfile

DATA = sys.argv[1]
MENDELEY = {"bracol": [("yy2k5y8mxg", 1)], "jmuben": [("t2r6rszp5c", 1), ("tgv3zb82nd", 1)], "rocole": [("c5yvn32dzg", 2)]}


def curl(url, dest):
    os.makedirs(os.path.dirname(dest), exist_ok=True)
    subprocess.run(["curl", "-sSL", "--fail", "--retry", "5", "-A", "Mozilla/5.0", "-o", dest, url], check=True)
    print("got", dest, os.path.getsize(dest) // 1_000_000, "MB", flush=True)


def unpack(folder):
    out = f"{DATA}/{folder}/x"
    for z in glob.glob(f"{DATA}/{folder}/*.zip"):
        with zipfile.ZipFile(z) as f:
            f.extractall(out)
    for z in glob.glob(f"{out}/**/*.zip", recursive=True):
        if zipfile.is_zipfile(z):
            with zipfile.ZipFile(z) as f:
                f.extractall(z[:-4])


for folder, sets in MENDELEY.items():
    for dataset, version in sets:
        curl(f"https://data.mendeley.com/public-api/zip/{dataset}/download/{version}", f"{DATA}/{folder}/{dataset}.zip")
    unpack(folder)
for split in ("train", "validation", "test"):
    curl(f"https://huggingface.co/datasets/AI-Lab-Makerere/beans/resolve/main/data/{split}.zip", f"{DATA}/beans/{split}.zip")
unpack("beans")
curl("https://github.com/pratikkayal/PlantDoc-Dataset/archive/refs/heads/master.zip", f"{DATA}/plantdoc/plantdoc.zip")
unpack("plantdoc")
curl("https://huggingface.co/onnxmodelzoo/mobilenetv2-12/resolve/main/mobilenetv2-12.onnx", f"{DATA}/mobilenetv2-12.onnx")

# The published BRACOL archive is damaged part-way; bsdtar recovers the readable entries.
os.makedirs(f"{DATA}/bracol/y", exist_ok=True)
tar = r"C:\Windows\System32\tar.exe" if os.name == "nt" else shutil.which("bsdtar") or "tar"
subprocess.run([tar, "-xf", glob.glob(f"{DATA}/bracol/x/*.zip")[0], "-C", f"{DATA}/bracol/y"], check=False)
print("BRACOL leaf photos:", len(glob.glob(f"{DATA}/bracol/y/coffee-datasets/coffee-datasets/leaf/images/*.jpg")))
