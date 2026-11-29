# A7 II automated calibration RUN0002

## Result

The camera completed **158/158 JPEGs in 1,107 seconds (18 min 27 s)**. The manifest
ends with `Complete ... settings restored`. Every recorded file is present and
matches its recorded byte length; the 158 files total 807.9 MiB. This run exercises
the app's ungraded DefaultDevelopFilter path, not the native-camera trial path.

All 158 frames pass individual measurement checks. **The unmodified full-run
profile is rejected because the first two baselines differ from the other 14.**
All 36 held-out setting combinations pass their MAE/p95 error limits. A separately
labelled diagnostic fit excluding only the two startup baselines passes every
model check. The owner is unsure but reports that someone might have switched off
a distant light. That explanation remains **unconfirmed**. Following review, the
continuous stable segment (shots 3–158) is accepted **provisionally for development**
with explicit startup exclusions. No repeat capture is requested.

## Provenance and capture checks

- Manifest: `external/a7ii/CALIB/RUN0002/SHOTS.TSV`.
- Images: `external/a7ii/DCIM/DSC08113.JPG` through `DSC08270.JPG`.
- Camera identity: ILCE-7M2, platform 2.10, firmware 4.01.
- Coverage: six style centres, 28 WB samples, 36 contrast and 36 saturation
  samples, 36 held-out combinations, and 16 repeated baselines.
- Manifest fixed-setting checks pass. All JPEGs independently report 1/30 s,
  ISO 400, sRGB, Fluorescent WB and DRO Off. Every JPEG's Creative Style, contrast
  and saturation metadata matches its manifest exposure settings.
- No restoration error is recorded. `restore`/`restore_style` rows describe the
  saved originals; the final `settings restored` message follows restoration and
  parameter-readback verification in the app. There is no independent post-exit
  camera-settings photograph.
- Supplied `DIAG/TEST0.TXT` and `TEST1.TXT` describe earlier sessions, including
  the failed RUN0001. They do not provide RUN0002's internal stage timing or
  establish its exact application version.

The previously missing `_DSC8090.JPG` is now supplied too. It has 29,317 trailing
zero bytes: its physical last two bytes are not JPEG EOI. The old boundary check
would reject this file. This supports the padding diagnosis for RUN0001; it does
not reconstruct file visibility/timing at that earlier failure.

## Geometry and patch quality

A new reference annotation was made for DSC08113.JPG. All 158 overlays were
reviewed in contact sheets, with the first three and later baseline examples also
reviewed at larger size. Sampling polygons remain within their intended patches.

- Minimum chart-edge correlation: **0.99268** (limit 0.75).
- Maximum corner displacement from the reference: **16.8 source pixels**.
- Largest patch 90th–10th percentile channel spread: **14.0 codes** (limit 20.4).
- Native near-endpoint values remain in the measurements and errors.
- No missing/ambiguous files, size mismatches, fixed-setting changes or gamut
  failures were found by the analyzer.

## Startup-baseline discrepancy

Errors below compare each baseline to the median of all 16 baselines, across the
24 patch means × three channels, in 8-bit encoded sRGB units (not Delta E).

| Shot | File | EXIF capture time | MAE | p95 |
| --- | --- | --- | ---: | ---: |
| 1 | DSC08113.JPG | 22:39:09 | 6.94 | 15.47 |
| 2 | DSC08114.JPG | 22:39:17 | 9.77 | 23.61 |
| 3 | DSC08115.JPG | 22:39:24 | 0.43 | 1.06 |
| Remaining baselines | Through DSC08270.JPG | Through 22:57:26 | At most 0.45 | At most 1.02 |

The first three exposure parameter dictionaries are identical. The first two
images have visibly different brightness/colour, so this is not solely a summary
statistic or an alignment failure. The scene-brightness metadata also differs.
Possible illumination/shadow changes or startup processing behaviour cannot be
distinguished from the supplied files alone. The owner's uncertain recollection
of a distant light being switched off is consistent with a scene change, but is
not evidence establishing its cause. Exclusion is justified by the measured stable
segment and preserved coverage, rather than treating that recollection as certainty.

The full-run noise estimate is twice the worst baseline MAE, **19.53 codes**.
Consequently the full report also lists every axis as below the reliability floor.
That is a consequence of the startup outliers, not evidence that the controls had
no effect. Measured endpoint axis changes are approximately 8–17 codes.

## Reviewed stable-segment fit

A second calculation omits shots 1 and 2 explicitly, with filenames, hashes and
reason recorded. It retains **156 frames**, including 14 baselines bracketing the
entire settings sweep, every single-axis sample and all 36 held-out combinations.
No held-out samples were used for fitting and no thresholds were changed. This is
an explicit post-capture selection, not an automatic outlier-removal policy.

| Check | Reviewed result | Limit |
| --- | ---: | ---: |
| Worst baseline MAE | 0.47 | 3 |
| Worst baseline p95 | 1.16 | 6 |
| Worst held-out MAE | 2.95 | 4 |
| Worst held-out p95 | 8.56 | 10 |
| Axis endpoint response range | 8.07–16.60 | Greater than noise floor 1 |

This is strong evidence that the app's native controls affect developed JPEGs and
that the additive model is useful on this chart. Some individual held-out channel
errors still reach roughly 17 codes; passing aggregate limits does not mean exact
per-colour agreement. The underlying reason for excluding startup samples remains
unconfirmed. The original `profile.json` stays rejected and the diagnostic output
is preserved. A separate reviewed profile has `status=validated_on_chart` and
`review.status=provisional_development_use`, restricted to the stable segment and
this chart/camera/firmware/setup. It is not yet a universal colour transform or a
live-view-validated profile.

The reviewed artifact includes the owner's uncertainty, the two exclusions with
filenames/hashes, inclusion flags for all 158 sources, and hashes of the manifest,
measurement report, analyzer and original rejected profile. Its 14 retained
baselines and all 36 held-out combinations were checked again when exporting.

## Local artifacts

- `results/a7ii-run0002-annotation/chart.json`: reference annotation and hash.
- `results/a7ii-run0002-analysis/report.html`: unmodified full-run result/overlays.
- `measurements.json`, `patches.csv`, `profile.json`: same output directory.
- `contact-1.jpg` through `contact-4.jpg`: all 158 sampling overlays.
- `jpeg-metadata.json`: independent EXIF extraction (also contains older supplied JPEGs).
- `profile-startup-exclusions-diagnostic.json`: explicitly labelled sensitivity
  check; original results and sources remain intact.
- `results/a7ii-run0002-reviewed/profile.json`: provisionally accepted stable-segment
  profile, with complete provenance and review restrictions.
- `results/a7ii-run0002-reviewed/review.json`: concise review/exclusion record.
- Reviewed profile SHA-256:
  `515eeacea76da555efd1b1a24616da6f9d45eb38e608d464fa3b4ba716f5a759`.

```sh
python3 tools/calibrate.py analyze \
  --chart results/a7ii-run0002-annotation/chart.json \
  --photos external/a7ii/DCIM \
  --manifest external/a7ii/CALIB/RUN0002/SHOTS.TSV \
  --output results/a7ii-run0002-analysis-new
```

This analysis required no changes to analyzer or camera code. Live-view equivalence,
independent-scene generalisation and preview integration remain subsequent work.
