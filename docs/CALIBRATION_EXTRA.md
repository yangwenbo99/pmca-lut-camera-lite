# Additional A7 II styles — 0.1.48-calibration3

**Historical 0.1.48 workflow.** Version 0.1.49 replaces this capture option with
[all 13 styles in one setup](CALIBRATION_FULL.md), removing the need to match two
runs. The analyzer still accepts existing `supplement-1` manifests.

The first capture plan measured six styles out of the A7 II's advertised thirteen.
**Settings → Tools → Calibrate additional styles** now collects the remaining
**Monochrome (`mono`), Sepia, Clear, Deep, Light, Night and Autumn Leaves
(`red-leaves`)**. The original six-style tool remains available separately.

## Capture this run

1. Reproduce the original checker, lens/aperture-ring position, lighting and WB
   setup as closely as possible. Keep all lights unchanged and let the setup settle
   before starting. Use the same Classic 24-patch checker and a tripod.
2. The accepted RUN0002 used **M, ISO 400, 1/30 s, MF, warm-fluorescent WB, sRGB,
   6000×4000 and JPEG Fine**. The recorded colour-temperature field was 5500 K,
   although the selected WB mode was warm-fluorescent. The manual lens reported
   aperture zero, so the physical aperture ring must be matched by the owner.
   Use Standard before entering the tool. Picture Profile must be OFF.
3. Install the new APK and choose **Calibrate additional styles**, then Start.
   Allow space/battery for **211 full-size JPEGs**. The run is JPEG-only; saved RAW
   and original-JPEG preferences are temporarily suppressed as in the original tool.
4. Leave the setup untouched. Estimated duration is **about 25 minutes** using the
   earlier A7 II timings; the **30-minute admission budget** remains enforced.
   MENU requests stop after the current image is saved, then settings are restored.
5. Return the new `LUTLITE/CALIB/RUNnnnn/SHOTS.TSV` and all JPEGs named in its saved
   rows. Keep the earlier run available too. The app creates a new run directory.

If the old lighting/setup cannot be reproduced, note what changed. Matching native
settings alone is insufficient to combine response tables: the analyzer also checks
measured Standard-reference agreement. It does not silently normalize different
lighting or discard startup samples.

## Design

| Measurement | JPEGs on A7 II |
| --- | ---: |
| Seven style centres | 7 |
| Contrast −3…+3, excluding zero, for all seven | 42 |
| Saturation −3…+3, excluding zero, for the five colour styles | 30 |
| Style-specific WB A–B and G–M −7…+7, excluding zero, for Mono and Sepia | 56 |
| Held-out combinations: eight per style | 56 |
| Repeated Standard/zero-offset references | 20 |
| **Total** | **211** |

There are three Standard references at the start, one after every twelve test
measurements and two at the end. All seven centres are captured early, followed by
the Mono/Sepia sweeps, then the remaining colour-style sweeps. Fewer advertised
styles reduce the count.

Mono and Sepia are captured without writing or requiring a saturation parameter.
Their **own measured WB tables** will support their luminance/tint response; the
existing Standard WB colour deltas are not applied to them. A flat tonal WB
response is recorded as a no-op, rather than rejected solely for lacking colour
change. Contrast must still respond above the measured noise floor.

Each colour style has four held-out contrast/saturation combinations plus four
mixed contrast/saturation/WB combinations. Each tonal style has four held-out
WB-axis combinations plus four contrast/WB combinations. This tests the proposed
additive model without using those frames for training.

## Offline review

Annotate the new run's first Standard reference using the existing
[annotation workflow](CALIBRATION_ANALYSIS.md). Then:

```sh
python3 tools/calibrate.py analyze \
  --chart results/extra-chart/chart.json \
  --photos external/a7ii-extra/DCIM \
  --manifest external/a7ii-extra/LUTLITE/CALIB/RUN0003/SHOTS.TSV \
  --base-profile config/A7II.json \
  --output results/a7ii-extra-analysis
```

Use the actual run number and paths. The manifest records `design=supplement-1`.
`config/A7II.json` is the previously reviewed source, not a newly fitted replacement.
Other cameras must use their own validated original profile as `--base-profile`.

The report checks individual image quality, complete axis/validation coverage,
within-run stability, matching model/firmware and fixed camera settings, and each
new Standard reference against the prior profile. Cross-run MAE/p95 limits are
3/6 RGB8 codes; held-out combination limits remain 4/10. Passing these chart checks
does not establish universal scene or live-view equivalence.

Outputs use the separate schema **`lutlite-style-supplement-1`**, with status
`validated_supplement_on_chart`, `incomplete` or `rejected`. They include measured
tables, validation/bridge errors, the base-profile hash and the new run's provenance.
This is a **review artifact**, not yet an app-ready CAMERA.CAL. The existing exporter
rejects it rather than flattening the tonal tables into the old shared-WB format.
After the actual measurements are reviewed, the expanded app profile/format can be
integrated. The current APK continues to bundle the accepted six-style calibration.

No old measurements or thresholds are overwritten. If the model or cross-run
comparison fails, inspect the results before deciding whether targeted measurements
or a fresh common-setup calibration are necessary.
