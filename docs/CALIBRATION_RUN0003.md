# A7 II all-style calibration RUN0003

## Result

**Capture completed: 365/365 JPEGs in 3,889 seconds (64 min 49 s), with settings
restored. The unmodified calibration is incomplete, not ready for app export.**
The run contains useful measurements, including all eight passing Monochrome
held-out combinations in the explicitly documented post-startup diagnostic fit.
A complete repeat run is not recommended on these findings alone.

## Capture integrity

- Manifest: `external/a7ii/CALIB/RUN0003/SHOTS.TSV`, `design=full-1`, no time cap.
- Images: `external/a7ii/DCIM003/DSC08275.JPG` through `DSC08639.JPG`, 4.141 GiB.
- All 365 recorded files exist and match recorded byte lengths. There are 365
  prepared, exposed and saved rows, 13 style-restoration records, one successful
  completion record and no restoration error.
- Coverage: 13 centres, 78 contrast, 66 saturation, 84 WB, 92 validation and 32
  Standard reference images.
- All fixed manifest settings stay constant. Independent EXIF checks confirm
  ISO 400, 1/30 s, manual exposure, Fluorescent WB, sRGB, 6000×4000, **Extra Fine**,
  DRO Off and Picture Effect Off. Sony-specific style/contrast metadata and active
  saturation values match the manifest throughout. Tonal saturation is inactive
  and was not required to match zero.
- The supplied DIAG logs describe older sessions, so they do not independently
  verify RUN0003's auto-exit or explain its longer capture timing.

## Image/geometry checks

**362 of 365 images pass individual measurement checks.** All seven overlay contact
sheets were reviewed, with rejected images also examined at larger size. Sampling
polygons stay inside the intended patches on the unobstructed frames.

| Shot | JPEG | Finding |
| --- | --- | --- |
| 74 | DSC08348.JPG | An animal obscures the chart. Neutral, contrast −3, saturation/WB offsets zero. This is a genuinely missing measurement, not a registration error to override. |
| 134 | DSC08408.JPG | Landscape, contrast +2 / saturation +2. Blue patch 13 has a 90th–10th percentile blue-channel spread of 22 codes, above the 20.4-code limit. |
| 151 | DSC08425.JPG | Sunset, contrast +2 / saturation +2. The same patch/channel has a 21-code spread. |

The last two are held-out images, not training samples. Their geometry is good;
the images remain flagged rather than relaxing the quality limit. Their measured
means give small prediction errors in a diagnostic comparison (MAE/p95 1.25/4.30
and 1.77/5.66 respectively), but that does not override the quality rejection.

Among individually accepted images, minimum edge correlation is **0.97427**
(limit 0.75), maximum corner displacement is **11.6 source pixels**, and maximum
patch spread is **20.0 RGB8 codes**. No missing files, size mismatches, fixed-setting
changes or gamut failures were found.

## Startup references and subsequent stability

Shots **1–3** are visibly different in brightness/colour from subsequent Standard
references, despite identical native parameter dictionaries. Relative to the
unmodified run's median baseline, MAE/p95 errors are:

| Shot | MAE | p95 |
| --- | ---: | ---: |
| 1 | 8.10 | 20.31 |
| 2 | 8.41 | 21.78 |
| 3 | 7.36 | 17.20 |

Baseline limits are **3/6 RGB8 codes**. This resembles the earlier run's startup
discrepancy, but the cause remains unknown; the data do not establish a lighting
change or a particular camera-processing fault.

For diagnosis only, shots 1–3 are explicitly excluded and shot 4 is used as the
first baseline: it is a measured Standard/zero-offset style-centre shot with the
same fixed settings, preceding every non-Standard measurement. Together with the
remaining 29 baseline shots, these 30 references have worst MAE/p95 **2.00/4.62**,
within the unchanged limits. This supports using the post-startup segment for
further modelling; it does not erase the original failed stability check.

## Per-style diagnostic validation

The full analyzer stops before model validation because Neutral contrast −3 is
missing. A separate diagnostic fit removes Neutral entirely, uses the post-startup
reference selection above, and retains the two image-quality rejections. No old
run tables, missing-value interpolation, error-threshold changes or validation
training are introduced. Neutral's four held-outs are assessed separately using
only its available measured contrast ±2 / saturation ±2 tables; this cannot validate
the missing −3 endpoint.

Errors are encoded RGB8 across 24 patch means, not Delta E. Limits remain
**MAE ≤4 and p95 ≤10**. The columns show independent maxima across assessed frames.

| Style | Assessed / expected | Worst MAE | Worst p95 | Diagnostic finding |
| --- | ---: | ---: | ---: | --- |
| Standard | 16/16 | 4.83 | 13.63 | Six combinations exceed a limit |
| Neutral | 4/4 | 1.77 | 4.57 | Held-outs pass; contrast −3 unavailable |
| Vivid | 4/4 | 4.21 | 12.75 | Two combinations exceed a limit |
| Portrait | 4/4 | 2.67 | 7.06 | Pass |
| Landscape | 3/4 | 2.49 | 6.92 | Assessed combinations pass; one quality-rejected |
| Sunset | 3/4 | 2.56 | 6.94 | Assessed combinations pass; one quality-rejected |
| Monochrome | 8/8 | 3.73 | 8.66 | Pass |
| Sepia | 8/8 | 4.09 | 7.42 | One MAE slightly exceeds limit |
| Clear | 8/8 | 3.26 | 10.64 | One p95 slightly exceeds limit |
| Deep | 8/8 | 2.38 | 7.04 | Pass |
| Light | 8/8 | 3.81 | 9.67 | Pass |
| Night | 8/8 | 2.36 | 5.82 | Pass |
| Autumn Leaves | 8/8 | 4.07 | 16.70 | One combination exceeds limits |

Monochrome and Sepia WB sweeps show measurable response; retaining their own WB
tables is important. The complete 13-style profile is still **not validated**.
Several failures concern the additive prediction model rather than a visibly
bad photo. Repeating the same capture design is not established as a remedy.

## Next step

**Follow-up:** the owner authorized estimating shot 74. The new
[reusable fitting workflow](CALIBRATION_FITTING.md) records the linear endpoint
extrapolation in `config/A7II-RUN0003.review.json` and builds an all-13-style
candidate. Nested cross-validation passes 86/90 assessed combinations; Vivid,
Clear and Autumn Leaves retain failures. The two image-quality rejections remain.
See `results/a7ii-run0003-fit-v2/` for the fitted candidate and report. The original
findings above and artifacts below are preserved as the pre-estimation review.

Use the existing data to assess per-style setting-range restrictions and model
limitations. Neutral can potentially be restricted to measured contrast −2…+3;
its missing −3 endpoint was initially left unavailable; the authorized follow-up
now labels an explicit estimate rather than borrowing a measurement from RUN0002.
Review the two borderline patch-spread cases explicitly. Any revised model needs
independent validation rather than fitting to the existing held-outs and then
claiming them as independent tests. Decide on targeted additional measurements
only after that review; another complete hour-long run is not justified yet.

## Artifacts and reproduction

Original annotation: `results/a7ii-run0003-annotation/chart.json`.

```sh
python3 tools/calibrate.py analyze \
  --chart results/a7ii-run0003-annotation/chart.json \
  --photos external/a7ii/DCIM003 \
  --manifest external/a7ii/CALIB/RUN0003/SHOTS.TSV \
  --output results/a7ii-run0003-analysis-new
```

- `results/a7ii-run0003-analysis/`: unmodified report, full measurements, overlays,
  CSV and incomplete profile.
- `results/a7ii-run0003-review/summary.json`: per-style findings, exclusions with
  source hashes, baseline role change and analysis/measurement hashes.
- `diagnostic-without-neutral.json` in that review directory: incomplete diagnostic
  response, explicit exclusions and unchanged quality/validation failures.
- `neutral-limited-range-validation.json`: four held-out errors without the missing
  training endpoint; diagnostic only.
- `capture-checks.json`, `exif.json`, `sony-exif.json`: independent attribution and
  metadata checks; `contact-sheets/`: all 365 image previews/overlays.

The existing bundled calibration and APK are unchanged by this analysis.
