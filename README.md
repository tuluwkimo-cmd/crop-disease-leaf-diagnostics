<p align="center"><img src="brand/app-icon-512.png" width="160" alt="Leaf Diagnostics"></p>

# Crop-Disease Leaf Diagnostics

**Identify. Understand. Protect.** An offline Android app that looks at a photo of a coffee or common bean leaf,
says what it may be and how sure it is, and says so when it is not sure.
Made in Ethiopia by **Tulu Wario Kimo**, Founder & Developer (Telegram [@T_warkim](https://t.me/T_warkim)).

## Download
Get **leaf-diagnostics.apk** from the [latest release](https://github.com/tuluwkimo-cmd/crop-disease-leaf-diagnostics/releases/latest).
Android 7.0 or newer. No account, no permissions, no internet needed.

## Why
Farmers in rural Ethiopia often have little internet and few experts nearby, and leaf diseases are noticed late.
This app works entirely on the phone and treats "I am not sure" as a proper answer.

## What it does
- Take or choose a photo, frame the leaf, get a result with a confidence score.
- Says **not sure** or **cannot judge** for unclear photos and unfamiliar leaves.
- Accepts a photo shared from a gallery or chat app.
- Disease library, identification by visible signs, history, saved results, notes, side-by-side comparison.
- Encrypted backup and restore. Share a result with an expert only when you choose.

## Supported classes
Coffee: healthy, leaf rust, brown eye spot, Phoma, leaf miner. Common bean: healthy, angular leaf spot, rust.
It does **not** cover other crops, coffee berry disease, coffee wilt or nutrient problems.

## Screenshots
<p><img src="screenshots/01_home.png" width="200"> <img src="screenshots/02_scan.png" width="200">
<img src="screenshots/03_result.png" width="200"> <img src="screenshots/04_not_sure.png" width="200">
<img src="screenshots/10_refused.png" width="200"> <img src="screenshots/05_library.png" width="200"></p>

## Results on photos not used in training
<!--results-->
| Photos not used in training | Number | Accuracy if forced to answer | App gives an answer | Correct when it answers | Confidently wrong |
|---|---|---|---|---|---|
| Coffee, studio photos (BRACOL) | 271 | 82.7% | 51.3% | 97.8% | 1.1% |
| Bean, field photos (iBean, Uganda) | 128 | 94.5% | 72.7% | 100.0% | 0.0% |
| Coffee, field photos (RoCoLe, Ecuador, robusta; plants not trained on) | 417 | 85.9% | 58.8% | 93.5% | 3.8% |

On 654 photos of six crops the model never saw, it wrongly gave a diagnosis for 0.0%.
<!--/results-->

Weakest class: coffee brown eye spot, found in only 9 of 28 test photos. None of the data is from Ethiopia, and no real
phone has been tested yet. Full report: [docs/TEST_REPORT.md](docs/TEST_REPORT.md). An earlier coffee model by the author reported about 93.5%
accuracy in its own evaluation; that is a different model and is **not** a figure for this app.

## Documentation
[Install and build](docs/INSTALL.md) · [Technical notes and database](docs/TECHNICAL.md) ·
[Data used](docs/DATASETS.md) · [Test report](docs/TEST_REPORT.md) · [Adding crops](docs/ADDING_CROPS.md)

AI predictions are preliminary guidance, not a replacement for professional agricultural diagnosis.
