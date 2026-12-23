# Technical documentation

## Parts (`android/app/src/main/java/com/tuluwario/cropleaf`)
| Part | Files |
|---|---|
| Screens | `ui/` |
| Photo decoding and preprocessing | `ml/ImagePrep.java`, `ml/QualityCheck.java`, `ui/CropView.java` |
| Inference | `ml/Classifier.java` (ONNX Runtime) |
| Result rules (sure / not sure / cannot judge) | `ml/Decision.java` |
| Model description | `ml/ModelInfo.java` + `assets/model_info.json` |
| Disease information | `data/Library.java` + `assets/diseases.json` |
| Local database | `data/Db.java`, `data/Diagnosis.java` |
| Backup and restore | `data/Backup.java` |

There is no online update service; the app has no internet permission.

## Database schema (SQLite, `history.db`, version 1)
```sql
CREATE TABLE diagnoses (
  _id INTEGER PRIMARY KEY AUTOINCREMENT,
  created_at INTEGER NOT NULL,        -- milliseconds since 1970
  image TEXT NOT NULL,                -- file in app-private files/photos
  crop_choice TEXT NOT NULL,          -- coffee | bean | any
  status TEXT NOT NULL,               -- ok | uncertain | unsupported
  class_key TEXT NOT NULL,
  confidence REAL NOT NULL,
  second_key TEXT,
  second_confidence REAL,
  reasons TEXT NOT NULL DEFAULT '',
  notes TEXT NOT NULL DEFAULT '',
  saved INTEGER NOT NULL DEFAULT 0,
  verification TEXT NOT NULL DEFAULT 'unverified',  -- unverified | confirmed | disputed
  model_version TEXT);
```

## Privacy and security
- No permissions. The camera app and Android photo picker hand over only the chosen photo.
- Photos are re-saved inside the app, which removes location data. Android cloud backup is off.
- A record leaves the phone only through "Ask an agricultural expert" (after a confirmation) or a backup.
- Backup file: PBKDF2-HMAC-SHA1 (120,000 rounds), AES-256-CBC, then HMAC-SHA256 over the whole file.
- Stored data relies on Android's app sandbox and device encryption; it is not separately encrypted.

## Model
1. The crop box chosen by the user is padded to a square with grey and resized to 224x224.
2. RGB scaled to 0..1, then normalised with mean (0.485, 0.456, 0.406) and std (0.229, 0.224, 0.225).
3. `leaf_model.onnx` (MobileNetV2, ImageNet weights, unchanged) gives 1280 features.
4. `head.bin` (two layers trained for this app, 256 hidden units) gives one score for each of 9 classes:
   5 coffee, 3 common bean and "other".
5. The similarity of the features to the closest class prototype flags unfamiliar photos.

A result is **cannot judge** when "other" scores highest or the photo does not look like the chosen crop;
**not sure** when confidence or similarity is below its threshold, or the photo is dark, washed out or
blurred. Thresholds are set on validation photos by `model/evaluate.py`.

## Retraining
```
pip install numpy pillow onnxruntime
cd model
python fetch_data.py <data>
python train.py <data> <data>/mobilenetv2-12.onnx <out>
python evaluate.py <out>
```
The splits used for version 1.0 are listed in `model/release/splits.csv`. `fetch_data.py` puts into one
file the steps that were run by hand for this release; it has not been run as a single script.

Then copy `leaf_model.onnx`, `head.bin` and `model_info.json` from `<out>` into
`android/app/src/main/assets/`.
