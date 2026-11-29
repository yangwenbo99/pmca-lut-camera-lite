# Live LUT approximation — 0.1.54-live7

The [mathematical reference](STYLE_PREVIEW_MODEL.md) documents how checker photos
become the response model and how each LUT becomes a Creative Style recipe.

**Settings → LUT & output** now contains **Live view mode** and **Live view toggle
key**. Each opens a submenu at the current choice. Navigate with the wheel/arrows,
then press OK to apply and return; Back cancels. Modes are **Off** (default),
**Creative Style**, and **3x3 matrix + gamma**. Selecting an unavailable mode reports
the reason and retains the current mode. The optional key is None
by default; choices are Custom 1, Custom 2, Custom button, Delete and Soft key B.
It cycles supported modes only on the capture screen, once per press. Menus, LUT browsing and gallery
retain their contextual keys. MENU and Fn retain Settings and the capture quick grid.
Settings selections are stored in `LUTLITE/CONFIG/APP.CFG`. Hot-key mode changes
are session-only: reopening uses the last mode selected in Settings. Changing the
key binding does not save a temporary hot-key mode. Selecting that same mode in
Settings explicitly saves it if desired.

The top status line shows the active approximation and its error before the LUT
name. The full LUT still grades the saved photograph. Preview-only adjustments are
restored before autofocus/capture and suspended for menus, control edits, held
controls, magnification, gallery and calibration. Native control changes become the
next capture baseline. Each modified style's original contrast/saturation/sharpness
is restored, including styles probed for capabilities. Closing restores owned state.

After restoring a coloured preview, shutter/half-press waits for a new native
preview-start notification before exposure/autofocus. A full press during the
half-press restoration is retained; releasing half-press cancels deferred autofocus.
A restoration/readback failure prevents capture. This barrier is also used on older
APIs; absence of the required callback produces an error rather than an exposure.

## What the numbers mean

- **Style ~ MAE / p95 [chart24]**: predicted absolute channel errors over the 24
  calibrated patch colours, equally weighted, in encoded 8-bit sRGB codes. Targets
   are the predicted Standard/zero-offset baseline colours transformed by the production
  LUT engine. This is a chart approximation score, **not a measured live-frame
  error** and not the calibration model's held-out validation error.
- **Matrix ~ MAE / p95 [RGB4096]**: absolute channel errors over 4,096 independent,
  deterministic RGB samples not used to fit the matrix/shared gamma curve. The
  reported model includes the Q10 matrix and 10-bit gamma quantization. It assumes
  matrix-before-gamma processing in encoded RGB.

MAE is mean absolute error; p95 is the 95th percentile. Lower is closer. Neither is
Delta E, a percentage, nor an upper bound on every colour. **The two sampling scopes
are different, so their scores are not a direct mode-to-mode comparison.**

The native fitter searches integer contrast/saturation −3…3 and WB A–B/G–M −7…7
within each camera-advertised style's actual ranges. Missing bounds fix a control
at its current value. Mono/Sepia saturation is inactive, so it is neither searched
nor written, even when the camera omits that parameter. It retains one best candidate per supported calibrated style,
then tries candidates in increasing MAE order. An unavailable style does not force
another style to reuse its recipe. Version 0.1.51 fits against Standard with contrast,
saturation and both WB offsets zero. Different capture settings produce a warning
icon and detailed **Style preview warning** submenu under **LUT & output**; capture
settings are not normalized. Matrix/gamma requires advertised support and verified
API application. Fits are calculated on the processing worker and saved to SD for
reuse across LUT changes and restarts. **Cache all preview fits** precomputes every
LUT. See [cache identities, warnings and test steps](LIVE_PREVIEW_TEST.md).

## Bundled A7 II default

`android-assets/A7II.CAL` is loaded unless the SD card contains
**`LUTLITE/CONFIG/CAMERA.CAL`**. Version 0.1.50 bundles the RUN0003 **13-style test
candidate** in `config/A7II-FIT.json`, with independent tonal WB and selected
pairwise interaction models. It retains the explicitly estimated Neutral contrast
−3 endpoint and reports the test-model source on screen. See the
[camera-test instructions and remaining validation limits](LIVE_PREVIEW_TEST.md).
The older reviewed six-style RUN0002 source remains in `config/A7II.json`; legacy
LTCAL001 custom files still load alongside the new LTCAL002 format.

The A7 II response is deliberately the default on other bodies too; this is an
approximation, not a claim of matching rendering across cameras/firmware. A custom
calibration replaces this native-style response model. Matrix/gamma fitting uses
the LUT directly and does not derive a universal transform from the checker data.
A malformed custom file disables native-style fitting and reports the reason;
remove it and reopen to return to the bundled data.

The measured chart used fixed exposure/WB, sRGB and DRO/HDR/effects off. Changing
illumination, base WB, scene-dependent processing or colour space can change the
native response. The on-screen number does not account for those changes. JPEG
response versus live-view equivalence, ISP ordering and absence of capture
double-grading still require hardware checks. This release has host/build validation;
its live-view behaviour is not yet camera-validated.

## Calibrate another camera and install its response file

1. Follow [Colour calibration](COLOUR_CALIBRATION.md) for the Classic 24-patch setup.
   Run **Settings → Tools → Calibrate original six styles** once per camera/setup
   for the existing export format. It saves ungraded JPEG only, temporarily suppresses
   RAW, and has no overall time cap (A7 II RUN0002 took 18 min 27 s). Manual lenses
   need no lens EXIF. For [all-style capture](CALIBRATION_FULL.md), run the
   [reusable fitter](CALIBRATION_FITTING.md) after measurement and export its
   candidate using the same exporter for testing in version 0.1.50 or newer.
2. Copy the named JPEGs from DCIM and `LUTLITE/CALIB/RUNnnnn/SHOTS.TSV` to a computer.
   Install the [offline dependencies](CALIBRATION_ANALYSIS.md#install-and-run).
3. Mark the four corner-patch centres on the first baseline image and analyze:

   ```sh
   python3 tools/calibrate.py prepare external/my-camera/DCIM/FIRST.JPG \
     --output results/my-camera-chart
   # Open chart.html, mark patches 1, 6, 24, 19; save chart.json in that directory.
   python3 tools/calibrate.py analyze \
     --chart results/my-camera-chart/chart.json \
     --photos external/my-camera/DCIM \
     --manifest external/my-camera/LUTLITE/CALIB/RUN0001/SHOTS.TSV \
     --output results/my-camera-analysis
   ```

4. Review `report.html` and all sampling overlays. Export only a profile with
   `status=validated_on_chart` and no issues. Failed profiles need review; the
   exporter does not automatically exclude outliers or weaken validation limits.

   ```sh
   python3 tools/export_calibration.py results/my-camera-analysis/profile.json \
     results/CAMERA.CAL
   ```

5. Copy the resulting file to **SD `LUTLITE/CONFIG/CAMERA.CAL`** and reopen the app.
   The same calibration supports every LUT: selecting a LUT fits its own per-style
   candidates. No per-LUT photo capture is needed. All app SD paths use DOS 8.3 names.

The exporter requires a new output filename, finite 24×RGB tables, sRGB, Standard,
and complete measured axis levels. It stores source SHA-256, camera identity and
review status alongside big-endian float32 tables (`LTCAL001`). Keep the source
JSON/reports for full provenance. To reproduce the bundled file without overwriting:

```sh
python3 tools/export_calibration.py config/A7II.json results/A7II.CAL
cmp results/A7II.CAL android-assets/A7II.CAL
```

## Verification

`python3 -m unittest discover -s tests -p 'test_*.py' -v` checks analysis and binary
export fidelity/rejection. `GALLERY_MODE=embedded bash build.sh --release` checks
Java/native interoperability, bounded numerical fitting, per-style constraints,
style/gamma ownership, partial failures, capture barriers and the existing capture,
control, calibration and gallery regressions, then verifies APK packaging/signing.
