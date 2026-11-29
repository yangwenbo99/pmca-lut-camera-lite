# A7 II second real-photo trial — 2026-11-28

## Decision

The six-frame follow-up passes alignment, local patch-spread and colour-space
checks. Baseline repeatability is substantially better, and the requested contrast
and saturation changes have clear measured effects. **All six frames are accepted
after correcting the blanket baseline-clipping rule. No exposure recapture is needed.**
Near-endpoint channels are diagnostics for rendered JPEG behaviour, not automatic
evidence of bad exposure. The other quality/validation limits are unchanged.
This small native-camera trial is sufficient to proceed to the automated collection;
it does not itself fit or validate a full native response profile.

## Inputs and attribution

Original JPEGs and unused ARW companions are in `external/calibration-trial/v2/`.
The requested six-frame order is corroborated by Sony/EXIF contrast and saturation
values:

| Frame | JPEG | Contrast | Saturation | Time |
| --- | --- | ---: | ---: | --- |
| 1 | DSC08107.JPG | 0 | 0 | 22:19:03 |
| 2 | DSC08108.JPG | 0 | 0 | 22:19:03 |
| 3 | DSC08109.JPG | 0 | 0 | 22:19:04 |
| 4 | DSC08110.JPG | +2 | 0 | 22:19:14 |
| 5 | DSC08111.JPG | 0 | +2 | 22:19:23 |
| 6 | DSC08112.JPG | 0 | 0 | 22:19:28 |

All are 6000×4000, orientation 1, sRGB (EXIF and R98 InteropIndex), Standard
Creative Style, sharpness 0, DRO Off, Picture Effect Off, ISO 400 and 1/30 s.
WB reports Fluorescent/Manual. The manual aperture and light source cannot be
established from EXIF. As in the first trial, the maker-note PictureProfile label
is not reliable evidence of activation. The owner subsequently confirmed **Picture
Profile Off** and normal indoor lighting; the exact lamp type is unspecified.

## Measured results

One newly annotated reference was used, with automatic registration for the other
five frames. All six overlays were inspected; all sample polygons lie within the
correct patches. Maximum corner displacement is 13.3 full-resolution pixels;
non-reference edge correlations range from 0.99670 to 0.99870. Edge-concentration
ratios are 0.924–1.009. Samples contain 64,301–69,986 source pixels per patch.

No sampled pixels exceed the sRGB numeric gamut. Maximum per-patch 90th–10th
percentile spread is 8–11 code values across the frames, below the 20.4-code limit.

Comparisons below use the now-accepted frames. Errors use all 24 patch means ×
three channels, including near-endpoint channels, in 8-bit encoded sRGB units,
not Delta E. Reassessment leaves every patch mean numerically unchanged; automatic
registration differs by at most 0.00031 source pixels due to floating-point variation.

| Comparison | Mean absolute difference | 95th-percentile difference |
| --- | ---: | ---: |
| Frame 1 versus 2 | 0.23 | 1.09 |
| Frame 1 versus 3 | 0.34 | 0.87 |
| Frame 1 versus 6 | 0.82 | 3.53 |
| Contrast +2 versus median baseline | 7.21 | 13.51 |
| Saturation +2 versus median baseline | 6.05 | 19.88 |

Against the four-baseline median, the worst baseline MAE/p95 is 0.72/3.66,
within the existing 3/6 repeatability limits. This covers a 25-second trial only.
There is some local drift (maximum baseline difference from the median 5.36 codes),
but adjustment effects clearly exceed the aggregate repeat variation. These are
native-camera results, not yet evidence that the app's DefaultDevelopFilter honours
the same controls.

### Near-endpoint diagnostics

For every baseline, more than 1% of samples have a channel at JPEG code 0 or 1:

| Patch | Channel | Baseline samples at 0/1 |
| --- | --- | ---: |
| 7, orange | Blue | 26.1–29.1% |
| 12, orange-yellow | Blue | 5.9–9.4% |
| 13, blue | Red | 21.6–24.1% |

These are source JPEG values, not an Adobe RGB conversion artifact. They do not
establish RAW/sensor clipping or incorrect exposure. Orange/yellow rendering can
legitimately have little or no blue. There are no sampled values at code 254/255.
Frame 1's white patch is approximately (163,160,164), and its black patch (10,9,8).
Those values alone do not justify changing the capture exposure.

The earlier blanket rejection of baseline frames was inappropriate for this
relative rendered-response model. Baseline and adjusted-setting frames now use
the same endpoint policy. Per-channel low/high fractions are exported in JSON,
CSV and the HTML report; profile diagnostics retain affected shots/channels too.
The legacy `clipped_fraction` metric is retained for compatibility, but measures
proximity to an endpoint rather than proving lost sensor information.

All patch means remain in fitting and held-out errors with their existing weights.
No hidden pre-clipping values or derivatives are inferred. The model must still
predict held-out combinations, including combinations that move a channel away
from an endpoint. A collapsed neutral scale, unstable baselines, ineffective
controls, registration/spread/gamut failures and excessive held-out errors retain
their existing rejection checks. **All 16 host tests pass**, including low/high
endpoint JPEG acceptance and rejection of an unmodelled endpoint interaction.

The image-only profile remains `incomplete`: these six native-camera shots provide
neither the full settings manifest nor axis/combination coverage required for a
calibrated response profile. There are now four accepted image-only baselines.

## Next step

The prior three-exposure-bracket request is withdrawn. Retain the v2 setup for the
[automated calibration](COLOUR_CALIBRATION.md), using the latest 0.1.45 capture
build with corrected JPEG confirmation. The app saves ungraded JPEGs and
`SHOTS.TSV`; its own development-path responses, long-run stability and held-out
combinations are the next tests. Native-camera success does not establish those
in advance. The capture admission budget remains 30 minutes.

## Artifacts and reproduction

- Annotation: `results/calibration-trial-v2-annotation/chart.json`.
- Reassessed report: `results/calibration-trial-v2-reassessed/report.html`.
- Measurements, patch CSV, overlays and incomplete profile: the same directory.
- Accepted-data comparisons and owner confirmation: `trial-diagnostics.json` there.
- Earlier rejection report is preserved in `results/calibration-trial-v2-analysis/`
  as historical output; its clipping-based acceptance decision is superseded.

```sh
python3 tools/calibrate.py analyze \
  --chart results/calibration-trial-v2-annotation/chart.json \
  --photos external/calibration-trial/v2 \
  --output results/calibration-trial-v2-analysis-new
```

The default colour-space detection correctly reads these as sRGB. Use the exact
`v2` input directory: its parent now contains multiple trials, and image-only
analysis enumerates JPEGs recursively. Photos/results remain git-ignored.
