# 13-style on-camera test — 0.1.54-live7

Install `dist/PMCALutCameraLite-0.1.54-live7-embedded.apk` as an update to the existing
app. It bundles the RUN0003 fitted candidate for all thirteen A7 II Creative Styles.

## Test on the camera

1. If the SD card has an older `LUTLITE/CONFIG/CAMERA.CAL`, rename it to
   `CAMERA.OLD` while testing the bundle. A custom file takes precedence, including
   an older valid six-style file. Reopen the app after changing the file.
2. Start from your normal capture settings and select a LUT. For an initial colour
   comparison, use Standard with contrast, saturation and both WB offsets zero:
   this is now the fixed fitting baseline. AWB and auto exposure are allowed.
3. Open **Settings → LUT & output → Live view mode → Creative Style**. Return to
   capture and wait for fitting to finish. The status should identify
   **A7 II default / 13-style test**, the selected style and chart approximation
   errors. One candidate is fitted independently for each available calibrated
   style; the lowest-error applicable candidate is used.
4. Try a grayscale LUT as well as a colour LUT. Mono/Sepia can now participate in
   the fit; their own WB measurements are used and saturation is held inactive.
   The chosen style depends on the LUT, fixed Standard/zero baseline and available
   camera controls, so a particular style is not forced.
5. Compare live view with the saved graded image. With exposure and subject fixed,
   compare captures with preview Off and Creative Style enabled. Preview changes
   should restore before exposure, so the saved result should not be double-graded.
   MENU, focus holds, gallery and exiting should also restore preview-owned settings.

The existing optional toggle key can cycle modes on the capture screen. Fitted
results now persist across LUT changes and app restarts. Matrix/gamma mode continues
to fit the LUT directly, and selecting it does not run the Creative Style search.
The mode selected with the hot key is temporary; the next launch uses the last
accepted mode selected in Settings. Test by saving one mode in Settings, cycling
to another with the key, then reopening. Also change the key binding while using
a temporary mode: the saved startup mode should remain unchanged.

## SD caching and baseline warning

Version 0.1.52 can [export camera information and generate all caches on a PC](PC_CACHE.md),
including compiled CUB binaries. The cache formats and baseline assumptions are shared
with the on-camera workflow below.
Compatible saved camera information also avoids the initial Creative Style capability
scan. If `LUTLITE/CONFIG/CAMERA.INF` is absent, version 0.1.53 scans at startup and
saves the record before Ready, even with live preview Off. Existing records skip
this first-start step; invalid/incompatible records are still refreshed when needed
for style preview. **Export camera info** forces a fresh scan.

The toggle key now prepares only the next mode: Style → Matrix does not search or
probe styles, and Matrix → Off does no fit work. Once preparation finishes, preview
application is queued immediately instead of adding another 350 ms wait. A missing
fit still needs computation. Native restoration, matrix/gamma attachment and readback
still take camera time; capture restoration barriers remain in place. Logs separate
`preview_restored`, `preview_prepared` and `preview_applied` timings for diagnosis.

Open **Settings → LUT & output → Cache all preview fits** to precompute both methods
for all available LUTs (matrix/gamma only when supported). Progress and failures are
shown in the LUT browser. Leaving it cancels the batch between LUTs; the active LUT
is retained. Ordinary preview use also saves missing fits automatically.

Style fits always target **Standard, contrast 0, saturation 0, WB A-B 0, WB G-M 0**.
If your starting capture settings differ or cannot be read, Creative Style preview
shows a **yellow triangle/exclamation icon**. Open **Settings → LUT & output →
Style preview warning** for each current/expected value and the explanation: the
preview may differ from the saved LUT image. When values match, this item is named
**Style preview baseline**. It has a second page of explanation accessible with the
wheel/arrows. Your actual capture settings are retained and restored before exposure;
the app does not normalize them automatically. The warning compares the original
capture baseline, not the temporary fitted preview settings.

AWB, fixed WB and auto exposure are allowed. Changing them does not require fitting
again. Accuracy across lighting/exposure changes remains subject to the calibration
model's limitations. Matrix/gamma has no Standard-baseline requirement.

Files live in `LUTLITE/CACHE/STYLES` and `LUTLITE/CACHE/MATRIX`, with DOS 8.3 names.
Full cache identities and payload checksums are verified. Style identity includes
the LUT hash, actual calibration-binary hash, relevant supported styles/ranges and
fitter version; matrix identity includes the LUT hash and fitter version. Missing,
stale or corrupt files are recomputed. An SD write failure leaves the computed preview
usable and reports that it was not saved. **Clear all caches** removes these disk
caches as well as compiled LUTs; an already-active in-memory preview may remain usable.

To test reuse, run the batch, exit/reopen, and select the same LUT/mode. Logs should
report `preview_cache ... hit`. Change exposure/AWB and confirm no new fitting is
needed. Try a nonzero capture contrast or WB offset: expect the warning and matching
menu details, with those original values restored before capture and on exit.

For feedback, include the LUT, starting camera settings, selected preview style,
on-screen MAE/p95 and a description/photo of the live-view discrepancy, plus the
saved graded image and current app logs if available.

## What is bundled

- Source: `config/A7II-FIT.json`, copied from
  `results/a7ii-run0003-fit-v2/profile.json` without changing the fitted values.
- Recipe: `config/A7II-RUN0003.review.json`. Startup shots 1–3 are excluded; the
  Standard/zero-offset centre at shot 4 starts the reference sequence.
- Neutral contrast −3: `clip(2 * shot70 - shot65)`, explicitly extrapolated after
  the owner authorized estimating the obstructed shot 74.
- Pairwise interaction models: Standard, Mono, Sepia, Deep, Light and Night.
  Other styles retain the additive model selected by grouped cross-validation.
- Nested CV: **86/90 assessed combinations pass**. Vivid shots 97/99, Clear 277 and
  Autumn Leaves 363 still exceed an error limit. Landscape/Sunset each have one
  quality-rejected combination. The model is a **camera-test candidate**, not a
  fully validated 13-style calibration.

The on-screen chart approximation error measures how closely the candidate
settings can approximate the selected LUT on 24 modelled colours. It does not
include the calibration-model errors above or establish real live-view accuracy.

The bundled `A7II.CAL` is 179,730 bytes, format **LTCAL002**. It includes per-style
WB references/tables, an active-saturation flag and optional six signed interaction
tables. The two-stage clipping exactly follows the Python fitter: clip the additive
prediction, add normalized pair interactions, then clip again. The reader also
accepts legacy LTCAL001 custom files. Invalid custom data still reports an error
rather than silently choosing bundled data.

Source SHA-256: `9428093a0285a560c5a466cb150230a8be87d0a60196b621e6d40c45e7d6bed7`.
Binary SHA-256: `bd74a632ce423c0f0e9d598df9a1b38ed0d5d0fafcf4141b04041889cc92e6e1`.

## Export another fitted candidate

Follow [reusable calibration fitting](CALIBRATION_FITTING.md), then:

```sh
python3 tools/export_calibration.py results/my-camera-fit/profile.json CAMERA.CAL
```

Copy the file to SD `LUTLITE/CONFIG/CAMERA.CAL` and reopen the app. Fitted candidates
are labelled as test models. Legacy validated six-style profiles can still be
exported to LTCAL001; the old source is retained in `config/A7II.json`.
