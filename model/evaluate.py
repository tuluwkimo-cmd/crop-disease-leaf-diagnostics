"""Calibrates the "not sure" thresholds on validation photos, then measures the exported
phone model on photos it was not trained on.

    python evaluate.py <output folder of train.py>

The decision rules below are the same as Decision.java and QualityCheck.java in the app.
"""
import io
import json
import sys
import time
from concurrent.futures import ThreadPoolExecutor

import numpy as np
from PIL import Image, ImageEnhance, ImageFilter

from common import CLASSES, INDEX, SIZE, load
from net import Backbone, head_forward, to_array

OUT = sys.argv[1]
items = json.load(open(f"{OUT}/manifest.json"))
about = json.load(open(f"{OUT}/head.json"))
head = dict(np.load(f"{OUT}/head.npz"))
backbone = Backbone(f"{OUT}/leaf_model.onnx", about["feature_name"])
N = len(CLASSES)
OTHER = INDEX["other"]
SUPPORTED = CLASSES[:-1]
seconds = []


def quality_numbers(im):
    a = np.asarray(im.convert("RGB").resize((256, 256), Image.BILINEAR), np.float64)
    g = 0.299 * a[..., 0] + 0.587 * a[..., 1] + 0.114 * a[..., 2]
    lap = g[1:-1, :-2] + g[1:-1, 2:] + g[:-2, 1:-1] + g[2:, 1:-1] - 4 * g[1:-1, 1:-1]
    return float(g.mean()), float(lap.var())


def softmax(z):
    z = z - z.max(-1, keepdims=True)
    e = np.exp(z)
    return e / e.sum(-1, keepdims=True)


def measure(rows, change=None):
    def one(it):
        im = load(it, 512)  # the cropped, padded leaf, larger than the model input
        if change:
            im = change(im)
        return to_array(im), quality_numbers(im)

    with ThreadPoolExecutor(8) as pool:
        arrays, q = zip(*pool.map(one, rows))
    return head_forward(head, backbone.arrays(list(arrays))), list(q)


def pick(split, source=None):
    return [i for i in items if i["split"] == split and (source is None or i["source"] == source)]


# ---- calibration on validation photos ------------------------------------------------------
val = pick("val")
val_out, val_q = measure(val)
val_y = np.array([INDEX[i["label"]] for i in val])
temps = np.arange(0.5, 4.01, 0.05)
nll = [-np.mean(np.log(softmax(val_out[:, :N] / t)[np.arange(len(val_y)), val_y] + 1e-12)) for t in temps]
T = float(temps[int(np.argmin(nll))])
p = softmax(val_out[:, :N] / T)
top, conf = p.argmax(1), p.max(1)
good = (top == val_y) & (val_y != OTHER)
min_confidence = 0.95
for tau in np.arange(0.6, 0.951, 0.01):
    accepted = (conf >= tau) & (top != OTHER)
    if accepted.any() and (top[accepted] == val_y[accepted]).mean() >= 0.97:
        min_confidence = float(tau)
        break
min_similarity = float(np.percentile(val_out[good, N], 2)) if good.any() else 0.0
sharp = [s for (_, s), i in zip(val_q, val) if i["source"] != "plantdoc"]
quality = {"min_brightness": 45.0, "max_brightness": 235.0,
           "min_sharpness": round(float(np.percentile(sharp, 1)) * 0.8, 1)}
thresholds = {"min_confidence": round(min_confidence, 2), "min_similarity": round(min_similarity, 4),
              "min_crop_share": 0.5}


def decide(output, q, crop):
    pr = softmax(output[:N] / T)
    inside = [i for i, c in enumerate(SUPPORTED) if crop == "any" or c.startswith(crop + "_")]
    share = pr[inside].sum()
    best = max(inside, key=lambda i: pr[i])
    c = pr[best] / max(1e-9, share + pr[OTHER])
    if pr.argmax() == OTHER or (crop != "any" and share < thresholds["min_crop_share"]):
        return "unsupported", best
    mean, s = q
    doubt = (output[N] < thresholds["min_similarity"] or c < thresholds["min_confidence"]
             or mean < quality["min_brightness"] or mean > quality["max_brightness"]
             or s < quality["min_sharpness"])
    return ("uncertain" if doubt else "ok"), best


def score(rows, outputs, qs, known_crop=True):
    """What a user would see for photos whose true class the app supports."""
    n = len(rows)
    truth = np.array([INDEX[i["label"]] for i in rows])
    forced = outputs[:, :N].argmax(1)
    status, answer = zip(*[decide(o, q, i["label"].split("_")[0] if known_crop else "any")
                           for o, q, i in zip(outputs, qs, rows)])
    status, answer = np.array(status), np.array(answer)
    ok = status == "ok"
    return {"photos": n,
            "forced_accuracy": round(float((forced == truth).mean()), 4),
            "answered_share": round(float(ok.mean()), 4),
            "accuracy_when_answered": round(float((answer[ok] == truth[ok]).mean()), 4) if ok.any() else None,
            "confidently_wrong_share": round(float((ok & (answer != truth)).mean()), 4),
            "not_sure_share": round(float((status == "uncertain").mean()), 4),
            "refused_share": round(float((status == "unsupported").mean()), 4)}


def per_class(rows, outputs):
    truth = np.array([INDEX[i["label"]] for i in rows])
    guess = outputs[:, :N].argmax(1)
    matrix = np.zeros((N, N), int)
    for t, g in zip(truth, guess):
        matrix[t, g] += 1
    table = {}
    for c in sorted(set(truth.tolist())):
        tp = matrix[c, c]
        precision = tp / max(1, matrix[:, c].sum())
        recall = tp / max(1, matrix[c, :].sum())
        table[CLASSES[c]] = {"photos": int(matrix[c].sum()), "precision": round(float(precision), 3),
                             "recall": round(float(recall), 3),
                             "f1": round(float(2 * precision * recall / max(1e-9, precision + recall)), 3)}
    return table, matrix.tolist()


report = {"classes": CLASSES, "temperature": round(T, 2), "thresholds": thresholds, "quality": quality,
          "training_pictures": {c: sum(i["label"] == c and i["split"] == "train" for i in items) for c in CLASSES},
          "tests": {}, "robustness": {}, "unsupported_plants": {}}

sets = {"coffee_bracol": pick("test", "bracol"), "bean_ibean": pick("test", "beans"),
        "coffee_field_rocole": pick("test", "rocole")}
cache = {}
for name, rows in sets.items():
    if not rows:
        print("no photos for", name)
        continue
    o, q = measure(rows)
    cache[name] = (rows, o, q)
    table, matrix = per_class(rows, o)
    report["tests"][name] = {"crop_chosen": score(rows, o, q, True), "crop_not_chosen": score(rows, o, q, False),
                             "per_class": table, "confusion_matrix": matrix}
    print(name, report["tests"][name]["crop_chosen"], flush=True)

other = pick("test", "plantdoc-unseen")
o, q = measure(other)
for crop in ("coffee", "bean", "any"):
    status = [decide(a, b, crop)[0] for a, b in zip(o, q)]
    report["unsupported_plants"][crop] = {
        "photos": len(status),
        "wrongly_diagnosed_share": round(status.count("ok") / len(status), 4),
        "not_sure_share": round(status.count("uncertain") / len(status), 4),
        "refused_share": round(status.count("unsupported") / len(status), 4)}
print("unsupported", report["unsupported_plants"]["any"], flush=True)


def jpeg(im):
    b = io.BytesIO()
    im.resize((320, 320)).save(b, "JPEG", quality=20)
    return Image.open(b).convert("RGB")


changes = {"as_taken": None,
           "dark": lambda im: ImageEnhance.Brightness(im).enhance(0.4),
           "bright": lambda im: ImageEnhance.Brightness(im).enhance(1.5),
           "blurred": lambda im: im.filter(ImageFilter.GaussianBlur(5)),
           "turned_90": lambda im: im.rotate(90),
           "tilted_30": lambda im: im.rotate(30, fillcolor=(128, 128, 128)),
           "low_quality_jpeg": jpeg}
rows = sets["coffee_bracol"] + sets["bean_ibean"]
for name, change in changes.items():
    o, q = measure(rows, change)
    report["robustness"][name] = score(rows, o, q, True)
    print(name, report["robustness"][name], flush=True)

# Overfitting check: the same measure on training photos.
train = [i for i in pick("train") if i["source"] in ("bracol", "beans")][::4]
o, _ = measure(train)
truth = np.array([INDEX[i["label"]] for i in train])
report["train_forced_accuracy"] = round(float((o[:, :N].argmax(1) == truth).mean()), 4)
one = to_array(load(rows[0], 512))
for _ in range(30):
    t = time.perf_counter()
    head_forward(head, backbone.arrays([one]))
    seconds.append(time.perf_counter() - t)
report["desktop_ms_per_photo"] = round(1000 * float(np.median(seconds)), 1)
json.dump(report, open(f"{OUT}/report.json", "w"), indent=1)

t = report["tests"]
line = []
for key, label in (("coffee_bracol", "coffee (studio photos)"), ("bean_ibean", "bean (field photos)"),
                   ("coffee_field_rocole", "coffee field photos (robusta, Ecuador; plants not seen in training)")):
    if key in t:
        s = t[key]["crop_chosen"]
        right = "none" if s["accuracy_when_answered"] is None else f"{100 * s['accuracy_when_answered']:.0f}%"
        if s["answered_share"] < 0.05:
            line.append(f"{label}: gives an answer for almost none of {s['photos']} photos")
        else:
            line.append(f"{label}: answered {100 * s['answered_share']:.0f}% of {s['photos']}, {right} of answers correct")
info = {"version": "1.0", "model_file": "leaf_model.onnx", "input_size": SIZE,
        "head_file": "head.bin", "feature_name": about["feature_name"], "features": about["features"],
        "hidden": about["hidden"], "prototypes": about["prototypes"], "classes": CLASSES,
        "temperature": round(T, 2), "thresholds": thresholds, "quality": quality,
        "summary": "Tested on photos not used in training. " + "; ".join(line) + "."}
json.dump(info, open(f"{OUT}/model_info.json", "w"), indent=1)


def pct(v):
    return "-" if v is None else f"{100 * v:.1f}%"


md = ["# Model test results", "", "All numbers come from the exported phone model (`leaf_model.onnx` + `head.bin`).",
      f"Temperature {T:.2f}; thresholds {thresholds}; photo quality limits {quality}.", "",
      "| Test set | Photos | Accuracy (forced) | Answered | Correct when answered | Confidently wrong |",
      "|---|---|---|---|---|---|"]
for name, v in t.items():
    s = v["crop_chosen"]
    md.append(f"| {name} | {s['photos']} | {pct(s['forced_accuracy'])} | {pct(s['answered_share'])} | "
              f"{pct(s['accuracy_when_answered'])} | {pct(s['confidently_wrong_share'])} |")
for name, v in t.items():
    md += ["", f"## {name}: per class", "", "| Class | Photos | Precision | Recall | F1 |", "|---|---|---|---|---|"]
    md += [f"| {c} | {r['photos']} | {r['precision']} | {r['recall']} | {r['f1']} |" for c, r in v["per_class"].items()]
    md += ["", "Confusion matrix (rows: truth, columns: model), order " + ", ".join(CLASSES), "", "```"]
    md += [" ".join(f"{x:4d}" for x in row) for row in v["confusion_matrix"]] + ["```"]
md += ["", "## Plants the app does not support (never seen in training)", "",
       "| Crop selected | Photos | Wrongly diagnosed | Not sure | Refused |", "|---|---|---|---|---|"]
md += [f"| {c} | {s['photos']} | {pct(s['wrongly_diagnosed_share'])} | {pct(s['not_sure_share'])} | "
       f"{pct(s['refused_share'])} |" for c, s in report["unsupported_plants"].items()]
md += ["", "## Changed photos (coffee BRACOL and bean iBean tests together)", "",
       "| Change | Accuracy (forced) | Answered | Correct when answered |", "|---|---|---|---|"]
md += [f"| {c} | {pct(s['forced_accuracy'])} | {pct(s['answered_share'])} | {pct(s['accuracy_when_answered'])} |"
       for c, s in report["robustness"].items()]
md += ["", f"Accuracy on a quarter of the training photos: {pct(report['train_forced_accuracy'])} "
       "(compare with the test sets to judge overfitting).", "",
       "Training pictures per class: " + ", ".join(f"{k} {v}" for k, v in report["training_pictures"].items()), ""]
open(f"{OUT}/TEST_RESULTS.md", "w").write("\n".join(md))
print("done")
