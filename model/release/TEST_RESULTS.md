# Model test results

All numbers come from the exported phone model (`leaf_model.onnx` + `head.bin`).
Temperature 0.75; thresholds {'min_confidence': 0.92, 'min_similarity': 0.8063, 'min_crop_share': 0.5}; photo quality limits {'min_brightness': 45.0, 'max_brightness': 235.0, 'min_sharpness': 41.0}.

| Test set | Photos | Accuracy (forced) | Answered | Correct when answered | Confidently wrong |
|---|---|---|---|---|---|
| coffee_bracol | 271 | 82.7% | 51.3% | 97.8% | 1.1% |
| bean_ibean | 128 | 94.5% | 72.7% | 100.0% | 0.0% |
| coffee_field_rocole | 417 | 85.9% | 58.8% | 93.5% | 3.8% |

## coffee_bracol: per class

| Class | Photos | Precision | Recall | F1 |
|---|---|---|---|---|
| coffee_healthy | 29 | 0.743 | 0.897 | 0.812 |
| coffee_rust | 93 | 0.907 | 0.839 | 0.872 |
| coffee_cercospora | 28 | 0.643 | 0.321 | 0.429 |
| coffee_phoma | 70 | 0.877 | 0.914 | 0.895 |
| coffee_miner | 51 | 0.746 | 0.922 | 0.825 |

Confusion matrix (rows: truth, columns: model), order coffee_healthy, coffee_rust, coffee_cercospora, coffee_phoma, coffee_miner, bean_healthy, bean_als, bean_rust, other

```
  26    1    0    1    1    0    0    0    0
   6   78    4    0    5    0    0    0    0
   1    5    9    6    7    0    0    0    0
   2    1    0   64    3    0    0    0    0
   0    1    1    2   47    0    0    0    0
   0    0    0    0    0    0    0    0    0
   0    0    0    0    0    0    0    0    0
   0    0    0    0    0    0    0    0    0
   0    0    0    0    0    0    0    0    0
```

## bean_ibean: per class

| Class | Photos | Precision | Recall | F1 |
|---|---|---|---|---|
| bean_healthy | 42 | 1.0 | 0.976 | 0.988 |
| bean_als | 43 | 0.911 | 0.953 | 0.932 |
| bean_rust | 43 | 0.929 | 0.907 | 0.918 |

Confusion matrix (rows: truth, columns: model), order coffee_healthy, coffee_rust, coffee_cercospora, coffee_phoma, coffee_miner, bean_healthy, bean_als, bean_rust, other

```
   0    0    0    0    0    0    0    0    0
   0    0    0    0    0    0    0    0    0
   0    0    0    0    0    0    0    0    0
   0    0    0    0    0    0    0    0    0
   0    0    0    0    0    0    0    0    0
   0    0    0    0    0   41    0    1    0
   0    0    0    0    0    0   41    2    0
   0    0    0    0    0    0    4   39    0
   0    0    0    0    0    0    0    0    0
```

## coffee_field_rocole: per class

| Class | Photos | Precision | Recall | F1 |
|---|---|---|---|---|
| coffee_healthy | 236 | 0.839 | 0.949 | 0.891 |
| coffee_rust | 181 | 0.924 | 0.74 | 0.822 |

Confusion matrix (rows: truth, columns: model), order coffee_healthy, coffee_rust, coffee_cercospora, coffee_phoma, coffee_miner, bean_healthy, bean_als, bean_rust, other

```
 224   11    0    0    0    0    0    0    1
  43  134    0    0    0    0    0    0    4
   0    0    0    0    0    0    0    0    0
   0    0    0    0    0    0    0    0    0
   0    0    0    0    0    0    0    0    0
   0    0    0    0    0    0    0    0    0
   0    0    0    0    0    0    0    0    0
   0    0    0    0    0    0    0    0    0
   0    0    0    0    0    0    0    0    0
```

## Plants the app does not support (never seen in training)

| Crop selected | Photos | Wrongly diagnosed | Not sure | Refused |
|---|---|---|---|---|
| coffee | 654 | 0.0% | 3.1% | 96.9% |
| bean | 654 | 0.0% | 0.0% | 100.0% |
| any | 654 | 0.0% | 3.1% | 96.9% |

## Changed photos (coffee BRACOL and bean iBean tests together)

| Change | Accuracy (forced) | Answered | Correct when answered |
|---|---|---|---|
| as_taken | 86.5% | 58.1% | 98.7% |
| dark | 76.9% | 11.0% | 100.0% |
| bright | 84.2% | 53.6% | 97.2% |
| blurred | 74.2% | 0.0% | - |
| turned_90 | 84.0% | 51.4% | 97.6% |
| tilted_30 | 79.2% | 49.4% | 95.4% |
| low_quality_jpeg | 80.7% | 50.9% | 96.5% |

Accuracy on a quarter of the training photos: 97.8% (compare with the test sets to judge overfitting).

Training pictures per class: coffee_healthy 974, coffee_rust 1085, coffee_cercospora 495, coffee_phoma 642, coffee_miner 577, bean_healthy 341, bean_als 345, bean_rust 348, other 1100
