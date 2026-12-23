"""Data lists and preprocessing shared by training and evaluation.

The preprocessing here is what the Android app does (ImagePrep.java):
crop to the box the user drew around the leaf -> pad to a square with grey -> resize to 224.
"""
import csv
import glob
import json
import os
import random
import re

import numpy as np
from PIL import Image, ImageFilter

SIZE = 224
PAD = (128, 128, 128)
CLASSES = [
    "coffee_healthy", "coffee_rust", "coffee_cercospora", "coffee_phoma", "coffee_miner",
    "bean_healthy", "bean_als", "bean_rust", "other",
]
INDEX = {c: i for i, c in enumerate(CLASSES)}
SEED = 2026

BRACOL_LABELS = {"0": "coffee_healthy", "1": "coffee_miner", "2": "coffee_rust",
                 "3": "coffee_phoma", "4": "coffee_cercospora"}
JMUBEN_LABELS = {"Healthy": "coffee_healthy", "Leaf rust": "coffee_rust", "Cerscospora": "coffee_cercospora",
                 "Phoma": "coffee_phoma", "Miner": "coffee_miner"}
BEAN_LABELS = {"healthy": "bean_healthy", "angular_leaf_spot": "bean_als", "bean_rust": "bean_rust"}

# Crops the app does not support. The first group may be seen in training as "other";
# the second group is never shown to the model and measures how well it refuses.
OTHER_TRAIN = ("Apple", "Bell_pepper", "Blueberry", "Cherry", "Corn", "Potato", "Tomato")
OTHER_UNSEEN = ("Peach", "Raspberry", "Soyabean", "Squash", "Strawberry", "grape")


def pad_square(im):
    w, h = im.size
    if w == h:
        return im
    side = max(w, h)
    out = Image.new("RGB", (side, side), PAD)
    out.paste(im, ((side - w) // 2, (side - h) // 2))
    return out


def leaf_mask(im):
    """Leaf pixels on a plain light background: saturated colour or clearly dark."""
    little = im.resize((max(1, im.size[0] // 4), max(1, im.size[1] // 4)), Image.BILINEAR)
    hsv = np.asarray(little.convert("HSV"), dtype=np.int16)
    mask = (hsv[..., 1] > 70) | (hsv[..., 2] < 90)
    m = Image.fromarray((mask * 255).astype(np.uint8))
    return m.filter(ImageFilter.MaxFilter(3)).filter(ImageFilter.MinFilter(3)).resize(im.size, Image.NEAREST)


def bbox_with_margin(box, size, margin=0.06):
    x0, y0, x1, y1 = box
    mx, my = (x1 - x0) * margin, (y1 - y0) * margin
    return (int(max(0, x0 - mx)), int(max(0, y0 - my)), int(min(size[0], x1 + mx)), int(min(size[1], y1 + my)))


def small(path, longest=640):
    im = Image.open(path)
    im.draft("RGB", (longest, longest))
    im = im.convert("RGB")
    im.thumbnail((longest, longest), Image.BILINEAR)
    return im


def load(item, size=SIZE):
    im = small(item["path"])
    if item.get("crop") == "leaf":
        box = leaf_mask(im).getbbox()
        if box:
            im = im.crop(bbox_with_margin(box, im.size))
    elif item.get("crop"):
        sx = im.size[0] / item["full_size"][0]
        x0, y0, x1, y1 = [v * sx for v in item["crop"]]
        im = im.crop(bbox_with_margin((x0, y0, x1, y1), im.size))
    return pad_square(im).resize((size, size), Image.BILINEAR)


def new_background(item, background_path, size, rng):
    """BRACOL leaves were photographed on white paper; paste them onto other scenes for training."""
    im = small(item["path"], 400)
    mask = leaf_mask(im)
    box = mask.getbbox()
    if not box:
        return load(item, size)
    box = bbox_with_margin(box, im.size)
    leaf, mask = im.crop(box), mask.crop(box)
    side = int(max(leaf.size) * rng.uniform(1.0, 1.35))
    bg = small(background_path, 400)
    s = min(bg.size)
    bg = bg.crop((0, 0, s, s)).resize((side, side), Image.BILINEAR).filter(ImageFilter.GaussianBlur(rng.uniform(0, 3)))
    bg.paste(leaf, (rng.randint(0, side - leaf.size[0]), rng.randint(0, side - leaf.size[1])),
             mask.filter(ImageFilter.GaussianBlur(1)))
    return bg.resize((size, size), Image.BILINEAR)


def manifest(data):
    """Returns every usable image with its class and split. Deterministic."""
    rng = random.Random(SEED)
    items = []

    def add(path, label, split, source, **extra):
        try:  # the published folders hold a few stray files that are not photos
            with Image.open(path):
                pass
        except OSError:
            return
        items.append(dict(path=path.replace("\\", "/"), label=label, split=split, source=source, **extra))

    # BRACOL: one photo per leaf, so a split by photo does not leak. 70 / 10 / 20 per class.
    root = f"{data}/bracol/y/coffee-datasets/coffee-datasets/leaf"
    rows = list(csv.DictReader(open(f"{root}/dataset.csv")))
    by_class = {}
    for r in sorted(rows, key=lambda r: int(r["id"])):
        path = f"{root}/images/{r['id']}.jpg"
        label = BRACOL_LABELS.get(r["predominant_stress"])
        if label and os.path.exists(path):
            try:
                with Image.open(path) as im:
                    im.draft("RGB", (256, 128))
                    im.load()
            except OSError:
                continue  # damaged in the published archive
            by_class.setdefault(label, []).append(path)
    for label, paths in sorted(by_class.items()):
        rng.shuffle(paths)
        n = len(paths)
        for i, p in enumerate(paths):
            split = "test" if i < n * 0.2 else "val" if i < n * 0.3 else "train"
            add(p, label, split, "bracol", crop="leaf")

    # JMuBEN: thousands of near-copies of few photos, so it is used for training ONLY.
    for folder in sorted(glob.glob(f"{data}/jmuben/x/*/*")):
        label = JMUBEN_LABELS[os.path.basename(folder)]
        names = sorted(os.listdir(folder))
        for n in rng.sample(names, min(400, len(names))):
            add(f"{folder}/{n}", label, "train", "jmuben")

    # Beans: the publisher's own train / validation / test folders.
    for folder, split in (("train", "train"), ("validation", "val"), ("test", "test")):
        for name, label in BEAN_LABELS.items():
            for p in sorted(glob.glob(f"{data}/beans/x/{folder}/{name}/*")):
                add(p, label, split, "beans")

    pd = f"{data}/plantdoc/x/PlantDoc-Dataset-master"
    seen_train, seen_val, unseen = [], [], []
    for folder in ("train", "test"):
        for d in sorted(glob.glob(f"{pd}/{folder}/*")):
            files = [p for p in sorted(glob.glob(f"{d}/*")) if p.lower().endswith((".jpg", ".jpeg", ".png"))]
            name = os.path.basename(d)
            if name.startswith(OTHER_UNSEEN):
                unseen += files
            elif name.startswith(OTHER_TRAIN):
                (seen_train if folder == "train" else seen_val).extend(files)

    def readable(p):
        try:
            with Image.open(p) as im:
                im.load()
            return True
        except Exception:
            return False

    rng.shuffle(seen_train)
    for p in [p for p in seen_train if readable(p)][:1100]:
        add(p, "other", "train", "plantdoc")
    for p in filter(readable, seen_val):
        add(p, "other", "val", "plantdoc")
    for p in filter(readable, unseen):
        add(p, "other", "test", "plantdoc-unseen")

    items += rocole(data)
    return items


def rocole(data):
    """Field photos of robusta leaves, split by plant: 60% train, 10% validation, 30% test."""
    ann = glob.glob(f"{data}/rocole/x/**/*.json", recursive=True)
    photos = {os.path.basename(p): p for p in glob.glob(f"{data}/rocole/x/**/*.jpg", recursive=True)}
    out = []
    for f in ann:
        try:
            doc = json.load(open(f, encoding="utf-8"))
        except Exception:
            continue
        for row in doc if isinstance(doc, list) else []:
            name = row.get("External ID")
            label = row.get("Label")
            if name not in photos or not isinstance(label, dict):
                continue
            state = json.dumps(label.get("classification", label.get("state", "")))
            key = "coffee_healthy" if "healthy" in state else "coffee_rust" if "rust" in state else None
            if not key:
                continue
            points = []
            for shape in label.get("Leaf", []):
                points += [(p["x"], p["y"]) for p in shape.get("geometry", [])]
            extra = {}
            if points:
                with Image.open(photos[name]) as im:
                    extra["full_size"] = im.size
                xs, ys = zip(*points)
                extra["crop"] = (min(xs), min(ys), max(xs), max(ys))
            plant = re.match(r"C\d+P\d+", name)
            out.append(dict(path=photos[name].replace("\\", "/"), label=key, split="train", source="rocole",
                            plant=plant.group(0) if plant else name, **extra))
        if out:
            break
    plants = sorted({i["plant"] for i in out})
    random.Random(SEED).shuffle(plants)
    n = len(plants)
    where = {p: "train" if k < 0.6 * n else "val" if k < 0.7 * n else "test" for k, p in enumerate(plants)}
    for i in out:
        i["split"] = where[i["plant"]]
    return out
