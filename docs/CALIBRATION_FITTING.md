# Reusable calibration fitting

For the full mathematical derivation from checker photographs to native preview
settings, see [Creative Style approximation: technical reference](STYLE_PREVIEW_MODEL.md)
([Typst source](STYLE_PREVIEW_MODEL.typ)).

`tools/fit_calibration.py` builds a **13-style offline candidate** from the patch
measurements produced by `tools/calibrate.py`. It also supports the original
six-style capture design and fewer advertised styles. Camera/run-specific choices
live in a separate review JSON; the fitting code has no A7 II shot numbers or
hard-coded measurements.

## Run on a new dataset

1. Capture and annotate a checker run using [the capture workflow](CALIBRATION_FULL.md).
2. Measure the original images with `tools/calibrate.py analyze`. Keep its original
   `measurements.json`, `profile.json` and overlays for comparison.
3. Review geometry, rejected images, baseline stability and capture completeness.
4. Fit the measured response:

```sh
python3 tools/fit_calibration.py results/my-camera-analysis/measurements.json \
  --output results/my-camera-fit
```

The offline dependencies are the same as the analyzer's. No camera, Android build
or original JPEG decoding is needed at the fitting stage. Each output directory
must be new; existing runs are never overwritten. Missing training tables stop
fitting unless an explicit estimate is supplied. Quality rejections and original
axis-model issues remain in the candidate/report.

## Explicit review recipe

Use `--review path/to/review.json` when decisions or estimates are needed.
`config/A7II-RUN0003.review.json` is the concrete recipe for this owner's run.
Its `measurements_sha256` binds shot-specific choices to the exact measurement
file; reusing that recipe against a different run is rejected. Obtain the hash of
a new measurement file with `sha256sum`.

The recipe supports:

- **`exclude`**: a shot number and a written reason. No automatic outlier removal.
- **`baselines`**: explicitly relabel an accepted, non-validation Standard/zero-offset
  image as a baseline, with a reason. Combination validation images cannot become
  baselines.
- **`estimates`**: replace a rejected training measurement using two named, accepted
  real training shots on the same single-axis sweep, with a reason. Validation
  images cannot supply an estimate or be synthesized. Estimated measurements
  cannot be donors for another estimate.

Linear estimates use the actual source/target setting values. Interpolation is
allowed between sources; estimating an endpoint outside them additionally requires
`"allow_extrapolation": true`. RGB results are clipped to [0,1], with the number
of clipped channels recorded. The output records the source shots, settings,
hashes, weights, estimated RGB values and the original rejected image identity.
It never labels those values as a successful JPEG measurement.

For RUN0003, the recipe excludes startup shots 1–3, uses the measured Standard
centre at shot 4 as the first baseline, and replaces only obstructed shot 74:

```text
Neutral contrast(-3) = clip(2 * contrast(-2) - contrast(-1))
                      = clip(2 * shot 70 - shot 65)
```

This is **extrapolation**, because −3 is outside the surviving measured range.
The recipe preserves the rejection of validation shots 134 and 151. Other source
data, quality thresholds and original measurement artifacts are unchanged.

The fitter also reports indirect estimate checks: the same operation at available
measured endpoints in other styles, and the mirrored endpoint of the same style.
These are diagnostics, not substitutes for measuring the missing endpoint.

## Models

The baseline is the existing piecewise-linear, single-axis **additive** response
in encoded sRGB. Mono/Sepia retain their independently measured WB tables and
inactive saturation. Axis tables are fitted only from non-validation measurements
and explicitly authorized estimates.

The alternative adds a regularized **pairwise interaction** correction per style
and chart patch/channel. Normalize contrast/saturation by 3 and WB offsets by 7;
the six features are:

```text
c*s, c*ab, c*gm, s*ab, s*gm, ab*gm
```

Fit residuals from the clipped additive prediction using ridge regression:

```text
weights = solve(X.T @ X + 0.1 * I, X.T @ residuals)
prediction = clip(additive_prediction + features @ weights)
```

All pair features vanish for a single-axis setting, preserving measured axis
curves. Inactive saturation makes its interactions zero for tonal styles.
The default ridge strength is fixed at 0.1. An explicit `--ridge` can change it,
but selecting it after looking at outer validation errors makes those errors
optimistic and requires separate validation.

Some capture designs cannot distinguish every interaction: the extra colour
styles' eight combinations have rank 3 across six features. The report records
that rank. Ridge yields a minimum-norm extension, not six independently established
physical effects. Predictions elsewhere in the control range remain approximations.

## Validation without training/test leakage

The original combination hold-outs now supply the optional interaction fit. They
must **not** be reported as independent held-outs of that final fitted model.
Instead the script uses nested, leave-one-**setting**-out cross-validation:

1. Group repeated images with identical style/control settings; use their median
   patch values. Every repeat of an outer test combination is removed together.
2. Within the remaining groups, inner leave-one-setting-out MAE selects additive
   versus pairwise regression. A tie, or fewer than three inner groups, selects
   the simpler additive model.
3. Fit that selected model on the outer training groups and predict the omitted
   combination. Neither its values nor its repeats influence model selection or
   interaction fitting in that fold.
4. Repeat for every accepted combination. Finally select and fit the delivered
   per-style model using all available combinations.

The report separates axis-only additive errors, nested-CV errors and final-model
training errors. Outer folds may select a different method than the final model.
An assessed combination passes the existing **MAE ≤4 / p95 ≤10 RGB8** limits.
Missing/quality-rejected combinations are listed, not counted as passes. Results
remain chart-based cross-validation, not independent new-camera/live-view tests.

## Outputs and prediction API

- **`profile.json`**: schema `lutlite-fitted-response-1`, status `candidate`;
  axis tables, per-style model choices/coefficients, estimate/review provenance,
  individual outer-fold predictions/errors, coverage and separate training errors.
- **`report.md`**: per-style summary, review decisions, rejected images and limits.
- Provenance includes input/review/script hashes, capture metadata and NumPy version.

To evaluate the saved candidate from Python:

```python
import json
from tools.fit_calibration import predict

profile = json.load(open("results/my-camera-fit/profile.json"))
patch_rgb = predict(profile, "mono", contrast=1, saturation=0, ab=-2, gm=1)
# shape (24, 3), encoded sRGB in [0,1]
```

Version **0.1.50** can export and load fitted candidates, including interaction
terms and tonal WB, for [on-camera testing](LIVE_PREVIEW_TEST.md):

```sh
python3 tools/export_calibration.py results/my-camera-fit/profile.json CAMERA.CAL
```

Copy to SD `LUTLITE/CONFIG/CAMERA.CAL` and reopen the app. Export preserves the
candidate label; it does not change the validation result. The JSON remains the
complete review/provenance artifact; the binary carries the prediction model and
source hash needed on-camera.

## Reproduce the RUN0003 candidate

```sh
python3 tools/fit_calibration.py results/a7ii-run0003-analysis/measurements.json \
  --review config/A7II-RUN0003.review.json \
  --output results/a7ii-run0003-fit-new
```

The reviewed candidate is saved in `results/a7ii-run0003-fit-v2/`.
All 13 style tables are available, with Neutral's −3 endpoint explicitly estimated.
Nested CV passes **86/90 assessed combinations**, compared with **79/90** for the
axis-only additive model. Two quality-rejected combinations remain unassessed.
Four CV failures remain: Vivid shots 97/99, Clear 277 and Autumn Leaves 363.
The model is deliberately still marked a candidate.

The endpoint diagnostic gives MAE **0.58–2.22 RGB8** across the other twelve styles'
measured contrast −3 endpoints; Neutral's mirrored +3 check gives **0.89**. These
support an interim estimate but do not verify the missing Neutral −3 measurement.
