"""Copies a few example photos per class into the app's library:  python make_reference.py <data> <assets>"""
import os
import random
import sys

from common import load, manifest

items = manifest(sys.argv[1])
out = f"{sys.argv[2]}/reference"
os.makedirs(out, exist_ok=True)
for key in sorted({i["label"] for i in items} - {"other"}):
    # prefer independent photos, never the augmented close-up patches
    pool = [i for i in items if i["label"] == key and i["source"] in ("bracol", "beans") and i["split"] == "train"]
    for n, item in enumerate(random.Random(7).sample(pool, 2), 1):
        load(item, 600).save(f"{out}/{key}_{n}.jpg", quality=85)
print(len(os.listdir(out)), "reference photos")
