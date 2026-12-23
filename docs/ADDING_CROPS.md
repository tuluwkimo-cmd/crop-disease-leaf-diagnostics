# Adding a crop or disease
1. Collect photos whose licence allows it, ideally field photos from Ethiopia labelled by a plant expert.
   Keep some plants or farms completely apart for testing.
2. In `model/common.py` add the class keys (`<crop>_<name>`) to `CLASSES` before `other`, and load the
   photos in `manifest`.
3. Train and test (`docs/TECHNICAL.md`). Do not ship a class whose test results you have not read.
4. Add an entry with the same key to `assets/diseases.json`, with symptoms from a reliable source and two
   reference photos.
5. For a new crop, add a choice in `ScanActivity` (`CROPS`), a button in `IdentifyActivity` and the strings.
6. Copy the new model files into the app, raise `version` in `model_info.json` and `versionCode`.

For Afaan Oromo or Amharic, add `res/values-om/` or `res/values-am/` with translated `strings.xml` and
`arrays.xml`, remove `resourceConfigurations` from `app/build.gradle`, and have a fluent speaker who knows
farming check every line.
