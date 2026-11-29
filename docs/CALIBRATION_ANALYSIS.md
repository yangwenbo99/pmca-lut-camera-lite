# Photo calibration software — Classic 24-patch

`tools/calibrate.py` is the offline workstation half of colour calibration. Develop
and validate it with a small photo set **before running the full camera sequence**.
It accepts the Classic 24-patch layout, with the six neutral patches along the bottom,
white at the left and black at the right. A certified colour table is welcome but
is not needed for the relative before/after response measurements implemented here.

## What is implemented

After image measurement, the [reusable fitting workflow](CALIBRATION_FITTING.md)
can apply explicit review decisions/endpoint estimates and compare additive versus
pairwise-interaction candidates using nested, grouped cross-validation.

Current **all-style** manifests (`design=full-1`) use only measurements from their
own run, with no `--base-profile`. See [all 13 styles in one setup](CALIBRATION_FULL.md).
They produce the review schema `lutlite-chart-response-2`, including independent
Mono/Sepia WB tables. The reusable fitter converts reviewed measurements into a
candidate that version 0.1.50 can export/load for [camera tests](LIVE_PREVIEW_TEST.md).

Additional-style manifests are analyzed with `--base-profile`; see the
[supplementary capture/review workflow](CALIBRATION_EXTRA.md). Mono/Sepia use
style-specific WB measurements and inactive saturation handling. Cross-run
Standard references must match before the supplemental response is accepted.

- Offline browser annotation of four **corner-patch centres**, once on a reference.
- Independent per-frame translation estimation and projective registration using
  chart edges, followed by geometry/agreement checks. Large/ambiguous movements
  stop automatic measurement; optional manually marked per-frame centres can recover them.
- Sampling the central **36% of patch spacing** in each dimension, using source
  pixels inside projected polygons. RGB pixels are not warped/resampled for measurement.
  Each patch needs at least 100 source pixels. A 10% trimmed mean per channel reduces
  the influence of isolated noise or small defects.
- Reports for alignment, edge diffuseness, nonuniform patches, clipping, colour
  gamut and repeated-baseline consistency. Source/manifest/analysis hashes preserve
  measurement attribution. Lens identification or lens EXIF is not used.
- Explicit colour management: embedded ICC profiles through Pillow/LittleCMS;
  otherwise sRGB/Adobe RGB from native manifest settings or an explicit CLI choice.
  Untagged image-only trials require that choice. Adobe RGB is converted to sRGB,
  and samples outside sRGB are flagged rather than silently treated as sRGB numbers.
- A per-patch native-setting response model, with single-axis measurements as
  training data and the capture plan's **combination frames held out** for validation.
  Missing coverage, rejected measurements, unstable baselines, ineffective controls,
  or excessive held-out errors prevent a `validated_on_chart` result.

The app loads exported `CAMERA.CAL` response files for [per-LUT native-style preview
fitting](LIVE_PREVIEW.md). This is development software; JPEG/chart validation is
not live-view validation. It does not infer a universal RGB-to-RGB transform from
just 24 patch colours.

The [first full A7 II run](CALIBRATION_RUN0002.md) now supplies all 158 app-path
captures. Individual measurement checks and all held-out combinations pass, but
the unmodified profile is rejected for two startup baseline outliers. The continuous
stable segment (shots 3–158) is now provisionally accepted for development, with
explicit reviewed exclusions and all 36 held-out combinations retained. A possible
light change is unconfirmed; the reviewed profile documents that uncertainty.

## Small real-camera trial: six JPEGs

The host regressions pass, including a synthetic 79-frame end-to-end calibration.
The owner's [seven-frame A7 II trial](CALIBRATION_TRIAL.md) now validates registration
on real photographs and exposed a Sony multi-picture JPEG loader defect, now fixed.
Colour quality still prevents fitting; see that report for the measured findings
and follow-up. All six frames of the [second trial](CALIBRATION_TRIAL_V2.md) now
pass measurement checks after correcting blanket endpoint rejection; repeatability
and contrast/saturation responses are good. No exposure recapture is required.
Full app-path response validation is next. The general small-trial
sequence is **six full-size, ungraded JPEGs**:

| Frame | Setting/action |
| --- | --- |
| 01 | Standard style, contrast 0, saturation 0, WB fine-tune 0/0 |
| 02, 03 | Repeat 01 without moving the camera or changing settings |
| 04 | Same, but contrast +2 |
| 05 | Restore contrast 0; set saturation +2 |
| 06 | Restore saturation 0; capture a final baseline |

Use the native camera for these short trial shots; this first trial checks geometry,
patch extraction and repeatability, not equivalence of native capture and the app's
DefaultDevelopFilter. The full run will measure the app's own path and must pass its
response/validation checks separately. Label which file corresponds to each row;
keep the original JPEGs rather than resized exports or screenshots.

Keep exposure, ISO, base WB, lighting, focus and the manual aperture ring fixed.
Disable DRO, HDR, Picture Effect and Picture Profile. Use sRGB and Fine/Extra Fine.
The supplied A7 II log reports `color-space=expanded` (Adobe RGB); choose sRGB for
this trial if possible, or tell the analyzer explicitly that the JPEGs are Adobe RGB.
Include all patches and some border, with reasonably square framing and no glare.
No RAW or lens metadata is required for this alignment trial.

The supplied trial already contains small shutter-press movements and registers
successfully; no intentional movement is needed in the follow-up. The main sequence
should remain on the untouched tripod. Do not run the full sequence until the
real-photo colour-quality checks and repeatability have been reviewed.

## Install and run

Python 3.10+ on the workstation; OpenCV's headless package does not need a desktop
GUI. The annotation page runs locally in a browser and uploads nothing.

```sh
python3 -m venv .venv-calibration
.venv-calibration/bin/pip install -r tools/calibration-requirements.txt

.venv-calibration/bin/python tools/calibrate.py prepare external/calibration-trial/01.JPG \
  --output results/chart-annotation
```

Open `results/chart-annotation/chart.html`. Click the centres of patches **1, 6, 24,
19**, in that order: top-left brown, top-right, bottom-right black, bottom-left white.
These are **not** the outer corners of the card or printed chart. Download
`chart.json` and put it in `results/chart-annotation/`.

For the six-frame trial, edit its `baselines` list to include the actual filenames
for frames 01, 02, 03 and 06. Do not label contrast/saturation variants as baselines.
Then run:

```sh
.venv-calibration/bin/python tools/calibrate.py analyze \
  --chart results/chart-annotation/chart.json \
  --photos external/calibration-trial --input-space srgb \
  --output results/calibration-trial-analysis
```

For an eventual full run, copy its JPEGs and `SHOTS.TSV` from the SD card and annotate
the first baseline JPEG from that run. Then add `--manifest`:

```sh
.venv-calibration/bin/python tools/calibrate.py analyze \
  --chart results/full-run-annotation/chart.json \
  --photos external/full-run \
  --manifest external/full-run/LUTLITE/CALIB/RUN0002/SHOTS.TSV \
  --output results/full-run-analysis
```

The manifest's native colour-space setting makes `--input-space auto` (the default)
possible. An embedded ICC profile takes priority over a CLI declaration. File
association uses the DCIM-relative path, with unique-basename lookup for copied
files. Ambiguous names, repeated filename attribution, length mismatches or saved
rows without exposure settings are rejected. An `expose` row alone never becomes
a measurement—even if the owner later supplies the file for image-only testing.

Output directories must be new; reruns do not overwrite previous reports. Keep
output directories outside the input-photo directory, especially for image-only
trials, which enumerate every JPEG below `--photos`.

## Reviewing the results

- **`report.html`**: every frame's sampling overlay, acceptance/rejection reason,
  baseline repeatability and overall profile status. Verify that each green polygon
  stays inside its intended patch. Failed registrations retain an unannotated preview.
- **`patches.csv`**: patch RGB means, setting values, clipping/gamut metrics,
  working-sRGB and source-pixel spread, and
  frame acceptance. Rejected frame data is labelled, not silently used for fitting.
- **`measurements.json`**: complete per-frame corners, diagnostics, hashes, patch
  measurements and capture metadata. The measurement coordinate system is the
  full-size image after applying EXIF orientation.
- **`profile.json`**: measured single-axis tables, baseline samples, response-noise
  checks, held-out errors and a status of `incomplete`, `rejected`, or
  `validated_on_chart`. A small image-only trial is correctly `incomplete`; it is
  not expected to produce a fitted native profile.

For a registration that is rejected but visually recoverable, add a `frames` entry
to the annotation JSON, using four full-resolution corner-patch centres:

```json
"frames": {
  "_DSC8123.JPG": [[1200, 900], [4900, 930], [4870, 3100], [1210, 3080]]
}
```

Those numbers are illustrative, not coordinates for your checker. Manual geometry
still undergoes chart-edge, patch and exposure checks. Ordinary homographies do not
model arbitrary lens distortion; generous patch margins and overlay review matter,
particularly with a wide manual lens.

## Response model and validation scope

For each of the 24 measured patches, the candidate response is:

```text
style centre
  + (style contrast response - style centre)
  + (style saturation response - style centre)
  + (Standard A–B response - Standard baseline)
  + (Standard G–M response - Standard baseline)
```

The measured axis tables are piecewise-linearly interpolated within measured ranges;
there is no extrapolation. The combined output is clipped to the sRGB range. The
G–M axis follows the camera's **magenta-positive** convention. This additive model
is a testable first approximation, not an assertion about Sony's ISP processing.

All combination frames remain held out. A synthetic test with a hidden contrast ×
saturation interaction demonstrates that the software rejects a model which fits
the individual axes but fails on combinations. It also detects the important case
where parameters read back correctly but JPEG colours do not respond above noise.
The full run needs accepted baselines at both ends, at least three baselines overall,
every required axis level and every planned held-out combination.

Initial quality limits are recorded in each report: edge correlation 0.75; automatic
motion less than 0.35 patch spacing; baseline MAE/p95 at most 3/6 RGB code values;
held-out MAE/p95 at most 4/10 RGB code values. These are **provisional engineering
limits to check against the trial photographs**, not certified colour tolerances.
Errors are in encoded sRGB, not Delta E. For both baseline and adjusted frames,
decoded channel values at 0/1 or 254/255 are **near-endpoint diagnostics**, not an
automatic rejection. Low blue in an orange patch can be legitimate native JPEG
rendering. `low_clipped_fraction` and `high_clipped_fraction` give per-channel
fractions; HTML/profile summaries list channels with more than 1% near-endpoint
samples. The legacy any-channel `clipped_fraction` is retained. For ICC-tagged
input these statistics describe the decoded, ICC-converted image; they do not
establish sensor clipping or recover hidden pre-clipping colours.

All measured patch means, including endpoint channels, retain their normal weight
in training and held-out validation. The neutral row must still be distinguishable
and correctly ordered; a collapsed neutral scale fails. Geometry, spread, gamut,
repeatability, measured control-effect and held-out checks still reject unusable
measurements/models. Combinations that leave a clipped endpoint can defeat the
additive model; a regression verifies those errors are not masked away.

Even `validated_on_chart` applies only to this camera/firmware, baseline WB/exposure,
illumination and these patch colours. Independent scenes and live-view comparison
are still needed. A profile that fails may require a better interaction model or
additional targeted measurements rather than repeating the same full capture.

## Tests

```sh
.venv-calibration/bin/python -m unittest discover -s tests -p 'test_calibration.py' -v
```

Tests cover known projective shifts with independent colour changes, source-pixel
measurement accuracy, JPEG compression, blur/glare/orientation/large-shift rejection,
manual registration, Adobe RGB handling, missing lens EXIF, file attribution,
baseline instability, ineffective controls, withheld nonlinear interactions, and an
end-to-end synthetic manifest-to-JPEG-to-profile run. They establish software
behaviour. All 16 tests pass, including endpoint acceptance/diagnostics and collapsed
neutral-scale rejection. The [second real trial](CALIBRATION_TRIAL_V2.md) now passes
the small-trial gate; full calibration and app-path verification remain pending.
