"""Trains the classifier on top of MobileNetV2 features.

    python train.py <data folder> <mobilenetv2-12.onnx> <output folder>

The image network stays as published (pretrained on ImageNet). We train two small layers
on its features, using varied copies of every training photo.
"""
import io
import json
import os
import random
import sys
import time
from concurrent.futures import ThreadPoolExecutor

import numpy as np
from PIL import Image, ImageEnhance, ImageFilter

from common import CLASSES, INDEX, SEED, load, manifest, new_background
from net import Backbone, add_feature_output, head_forward, to_array

DATA, WEIGHTS, OUT = sys.argv[1], sys.argv[2], sys.argv[3]
os.makedirs(OUT, exist_ok=True)
N = len(CLASSES)
t0 = time.time()


def say(*a):
    print(f"[{time.time() - t0:5.0f}s]", *a, flush=True)


def vary(im, rng):
    """A changed copy: framing, direction, light, colour, focus and compression."""
    side = int(im.size[0] * rng.uniform(0.72, 1.0))
    x, y = rng.randint(0, im.size[0] - side), rng.randint(0, im.size[1] - side)
    im = im.crop((x, y, x + side, y + side))
    if rng.random() < 0.5:
        im = im.transpose(Image.FLIP_LEFT_RIGHT)
    im = im.rotate(rng.choice((0, 90, 180, 270)) + rng.uniform(-20, 20), Image.BILINEAR, fillcolor=(128, 128, 128))
    im = ImageEnhance.Brightness(im).enhance(rng.uniform(0.55, 1.45))
    im = ImageEnhance.Contrast(im).enhance(rng.uniform(0.7, 1.35))
    im = ImageEnhance.Color(im).enhance(rng.uniform(0.7, 1.3))
    if rng.random() < 0.25:
        im = im.filter(ImageFilter.GaussianBlur(rng.uniform(0.5, 2.0)))
    if rng.random() < 0.2:
        b = io.BytesIO()
        im.save(b, "JPEG", quality=rng.randint(25, 60))
        im = Image.open(b).convert("RGB")
    return im


items = manifest(DATA)
json.dump(items, open(f"{OUT}/manifest.json", "w"), indent=0)
train = [i for i in items if i["split"] == "train"]
val = [i for i in items if i["split"] == "val"]
backgrounds = [i["path"] for i in train if i["source"] == "plantdoc"]
say("images", {s: sum(i["split"] == s for i in items) for s in ("train", "val", "test", "external")})

feature_name = add_feature_output(WEIGHTS, f"{OUT}/leaf_model.onnx")
backbone = Backbone(f"{OUT}/leaf_model.onnx", feature_name)


def views(pair):
    """The clean photo first, then varied copies."""
    number, item = pair
    rng = random.Random(SEED * 100003 + number)
    clean = load(item, 256)
    out = [clean] + [vary(clean, rng) for _ in range(1 if item["source"] in ("jmuben", "plantdoc") else 3 if item["source"] == "beans" else 2)]
    if item["source"] == "bracol":  # studio photos: also on other backgrounds
        out += [vary(new_background(item, rng.choice(backgrounds), 256, rng), rng) for _ in range(2)]
    return [to_array(v) for v in out]


X, y, clean_x, pending, pending_y = [], [], [], [], []
with ThreadPoolExecutor(8) as pool:
    for start in range(0, len(train), 256):
        chunk = list(enumerate(train))[start:start + 256]
        arrays, labels, firsts = [], [], []
        for (number, item), group in zip(chunk, pool.map(views, chunk)):
            firsts.append(len(arrays))
            arrays += group
            labels += [INDEX[item["label"]]] * len(group)
        f = backbone.arrays(arrays)
        X.append(f)
        y += labels
        clean_x.append(f[firsts])
        if start % 1280 == 0:
            say(f"features {start + len(chunk)}/{len(train)}")
X, y, clean_x = np.concatenate(X), np.array(y), np.concatenate(clean_x)
with ThreadPoolExecutor(8) as pool:
    vx = backbone.arrays(list(pool.map(lambda i: to_array(load(i, 512)), val)))
vy = np.array([INDEX[i["label"]] for i in val])
counts = np.bincount(y, minlength=N)
say("training views per class", dict(zip(CLASSES, counts.tolist())), "features", X.shape)

# ---- two small layers, trained with Adam -----------------------------------------------------
rng = np.random.default_rng(SEED)
mean, std = X.mean(0), X.std(0) + 1e-3
Z, VZ = ((X - mean) / std).astype(np.float32), ((vx - mean) / std).astype(np.float32)
D, H = X.shape[1], 256
p = {"w1": rng.normal(0, np.sqrt(2 / D), (D, H)).astype(np.float32), "b1": np.zeros(H, np.float32),
     "w2": rng.normal(0, 0.02, (H, N)).astype(np.float32), "b2": np.zeros(N, np.float32)}
m = {k: np.zeros_like(v) for k, v in p.items()}
v = {k: np.zeros_like(a) for k, a in p.items()}
class_weight = np.sqrt(counts.mean() / counts).astype(np.float32)
EPOCHS, BATCH, step = 30, 256, 0
best, best_p = -1e9, None


def softmax(z):
    e = np.exp(z - z.max(1, keepdims=True))
    return e / e.sum(1, keepdims=True)


for epoch in range(EPOCHS):
    order = rng.permutation(len(y))
    lr = 7e-4 * (0.1 + 0.9 * (1 + np.cos(np.pi * epoch / EPOCHS)) / 2)
    for start in range(0, len(order) - BATCH + 1, BATCH):
        idx = order[start:start + BATCH]
        x = Z[idx] * (rng.random((BATCH, D)) > 0.2) / 0.8
        h = np.maximum(0, x @ p["w1"] + p["b1"])
        keep = (rng.random(h.shape) > 0.4) / 0.6
        hd = (h * keep).astype(np.float32)
        probs = softmax(hd @ p["w2"] + p["b2"])
        target = np.full((BATCH, N), 0.03 / (N - 1), np.float32)  # label smoothing
        target[np.arange(BATCH), y[idx]] = 0.97
        g = (probs - target) * class_weight[y[idx], None] / BATCH
        grads = {"w2": hd.T @ g + 1e-3 * p["w2"], "b2": g.sum(0)}
        gh = (g @ p["w2"].T) * keep * (h > 0)
        grads["w1"] = (x.T @ gh + 1e-3 * p["w1"]).astype(np.float32)
        grads["b1"] = gh.sum(0)
        step += 1
        for k in p:
            m[k] = 0.9 * m[k] + 0.1 * grads[k]
            v[k] = 0.999 * v[k] + 0.001 * grads[k] ** 2
            p[k] -= (lr * (m[k] / (1 - 0.9 ** step)) / (np.sqrt(v[k] / (1 - 0.999 ** step)) + 1e-8)).astype(np.float32)
    pv = softmax(np.maximum(0, VZ @ p["w1"] + p["b1"]) @ p["w2"] + p["b2"])
    acc = float((pv.argmax(1) == vy).mean())
    loss = float(-np.log(pv[np.arange(len(vy)), vy] + 1e-9).mean())
    if acc - 0.05 * loss > best:
        best, best_p = acc - 0.05 * loss, {k: a.copy() for k, a in p.items()}
    if epoch % 5 == 4:
        say(f"epoch {epoch + 1}: validation accuracy {acc:.4f} loss {loss:.3f}")

# Class prototypes: the average direction of each supported class (per data source).
e = clean_x / (np.linalg.norm(clean_x, axis=1, keepdims=True) + 1e-9)
cy = np.array([INDEX[i["label"]] for i in train])
src = np.array([i["source"] for i in train])
protos = []
for c in range(N - 1):
    for s in sorted(set(src[cy == c])):
        mean_vector = e[(cy == c) & (src == s)].mean(0)
        protos.append(mean_vector / np.linalg.norm(mean_vector))
head = dict(best_p, mean=mean.astype(np.float32), std=std.astype(np.float32),
            prototypes=np.stack(protos).astype(np.float32))
np.savez(f"{OUT}/head.npz", **head)
# Flat little-endian file the app reads: mean, std, w1 (by input), b1, w2 (by hidden), b2, prototypes.
with open(f"{OUT}/head.bin", "wb") as f:
    for k in ("mean", "std", "w1", "b1", "w2", "b2", "prototypes"):
        f.write(np.ascontiguousarray(head[k], "<f4").tobytes())
json.dump({"feature_name": feature_name, "features": D, "hidden": H, "prototypes": len(protos)},
          open(f"{OUT}/head.json", "w"))
say("saved; prototypes", len(protos))
