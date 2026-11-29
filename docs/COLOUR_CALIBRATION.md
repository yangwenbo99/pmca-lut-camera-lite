# Automated colour-checker capture (0.1.45)

**0.1.49 adds [all 13 styles in one setup](CALIBRATION_FULL.md)** under Tools →
Calibrate all styles (365 JPEGs, approximately 43 minutes on A7 II). Both capture
designs now run without an overall time cap. The original six-style sequence
described below is retained.

Open **MENU → Tools → Calibrate original six styles**. This developer tool collects measurements
for the native Creative Style / contrast / saturation / WB preview approximation.
The offline analyzer/exporter produces response files for [live LUT approximation](LIVE_PREVIEW.md).

The first [complete A7 II run](CALIBRATION_RUN0002.md) saved all 158 JPEGs in
18 min 27 s and recorded successful settings restoration. All held-out combinations
pass the model's error limits. Shots 3–158 are provisionally accepted for development
after explicit review of two startup baseline outliers; their cause remains uncertain.

## A7 II confirmation follow-up

The supplied 0.1.44 records in `external/a7ii/` show a successful shutter and RAW
development, followed by the filename receipt for `DCIM/100MSDCF/_DSC8090`.
The two-second JPEG boundary check then failed, and the run restored its settings.
The owner later supplied `_DSC8090.JPG` with RUN0002. It has 29,317 trailing zero
bytes, which the old physical-end-of-file check would reject. The logs do not
reconstruct whether file visibility/timing also contributed to the earlier failure.

0.1.45 checks the primary JPEG marker stream through its end-of-image marker,
skipping metadata by segment length and handling entropy stuffing, restart markers
and multiple scans. Padding or appended previews no longer require EOI at physical
end-of-file, and an EXIF thumbnail's EOI cannot validate a truncated primary image.
Calibration confirmation allows up to ten seconds, returning immediately on success.
Failures include the resolved path, existence, size and first/last bytes in the log
and calibration stopping reason. Version 0.1.49 removes the former overall time cap.

Calibration remains **JPEG only**, explicitly labelled on its start screen; Save
RAW is temporarily suppressed. This measures baseline versus adjusted JPEG patches,
not same-exposure RAW/JPEG pairs. Lens EXIF is not required: the owner's manual lens
reports aperture zero, which is accepted. Keep its focus/aperture rings fixed.

## Set up once

1. Mount the checker flat and put the camera on a tripod, square to the chart.
   Include every patch and a small border, with the chart filling most of the frame.
   Use even, constant illumination without glare. Avoid changing daylight, mixed
   lighting, and flickering lamps. Keep the lighting unchanged throughout the run.
2. Set **M**, a fixed low ISO (100–200 is a useful starting point), and an aperture
   giving sharp patches throughout the chart. Select a shutter speed of one second
   or faster; around 1/50–1/125 s is convenient if the lighting permits. Check for
   bands with artificial lighting. Avoid clipping the lightest patches; leave some
   highlight headroom for the contrast sweeps.
3. Focus carefully, then select **MF**. Set fixed white balance appropriate to the
   lighting (a measured custom WB is useful). Turn **Picture Profile OFF** in the
   native camera before entering the app. Use JPEG Fine or Extra Fine and sRGB;
   avoid changing quality, size, exposure or WB during the sequence. Turn off
   tripod-inappropriate stabilisation if required by your lens/camera.
4. Allow space for up to **158 full-size JPEGs** (potentially a few GB) and charge the
   battery. Start the app, open the calibration tool and press **OK** or tap Start.
   No further interaction is needed. The panel reports images saved and elapsed time.

The tool checks M, fixed ISO/WB, MF, shutter duration and the required colour keys
before changing settings. It temporarily disables exposed DRO, picture-effect,
HDR, flash and RGB-matrix-mode controls. Picture Profile OFF is a manual setup
requirement: there is no verified portable profile-status API here.

## Duration and stopping

- The automation has **no overall time cap**. It completes when the finite sequence
  is finished, even when the camera is slower than the original timing estimate.
- Each settings combination settles for **1.5 seconds**. A shot exceeding **90
  seconds** stops further captures and requests cancellation where the camera permits.
- **MENU** (or OK with Stop selected) stops the run. The current exposure/save is allowed to finish
  before settings are restored. Exit app also drains a pending save and restores
  settings. A failed restoration is reported and can be retried with MENU.
- The wheel or arrow keys select **Stop / Back** or **Exit app**; OK executes the
  selected action. Exit is also accessible without a touchscreen.
- After complete capture and successful restoration, the app exits after **60
  seconds without input**. Any key/rotary/touch input or leaving the calibration
  screen cancels auto-exit. Partial/failed runs do not start this countdown.

Unsupported/refused values, a changed exposure/WB/focus setting, an unidentifiable
JPEG, capture failure, or less than 128 MiB free stops the sequence. Partial runs
remain usable and are not silently restarted. There are no capture retries.

## Measurements

The full six-style design is **158 exposures**:

- 6 style centres: Standard, Neutral, Vivid, Portrait, Landscape and Sunset, only
  where advertised by the camera.
- 28 WB measurements: each integer offset −7…+7 excluding zero, one axis at a time,
  under Standard. Values in the manifest use camera convention: **G–M is magenta-positive**.
- 72 single-axis contrast/saturation measurements: −3…+3 excluding zero for each
  style, the other axis at zero.
- 36 held-out combination measurements: contrast/saturation combinations in each
  style, WB-axis combinations, and mixed contrast/saturation/WB combinations.
- 16 repeated Standard/zero-offset baselines, including three at the start,
  approximately every twelve measurements, and two at the end, to measure noise
  and illumination drift.

Fewer advertised styles reduce the count. Readback must match each requested
combination both immediately after application and after settling. Style is
written before sliders because switching styles can reset their values.

These are **ungraded JPEGs from CameraSequence.DefaultDevelopFilter**, using the
same native development path as normal app capture. Calibration bypasses the LUT
and thumbnail computation and temporarily suppresses the original/RAW companion
toggles; the saved preferences and selected LUT are retained. RAW is not needed
for these relative baseline-versus-adjusted measurements. This first dataset must
establish that these native parameter changes actually affect development as
expected; readback alone does not prove the colour response or live-view equivalence.

Exposure, ISO, base WB, focus, picture size and JPEG quality remain fixed. The run
records the starting settings and capabilities, snapshots the sliders when each
style is first visited, and restores visited styles and the starting colour/WB
settings on completion, stop, error or normal session close. Removing power cannot
run this restoration; the original settings are also recorded on the SD card.

## Files to return

- JPEGs are saved through the camera's normal indexed store in **DCIM**.
- Each run gets a new **`LUTLITE/CALIB/RUN0001/SHOTS.TSV`**, `RUN0002`, etc. All
  app-created names are DOS 8.3-compatible. Runs are never overwritten.
- Copy the run directory **and the JPEGs named by its `saved` rows**. Include the
  checker model / patch layout, its reference data if available, and a brief note
  about the light source. Do one run per camera body; profiles are not assumed
  portable between models or firmware.
- Keep the first result available for review before spending time on more runs.

The UTF-8 TSV has event type and elapsed milliseconds as its first two fields.
`expose` rows then contain measurement number, role and the complete parameter
readback; `saved` rows contain the same number, absolute JPEG path and byte length.
An `expose` row records exposure intent; if the deadline passes during that durable
write, no shutter is fired. Only a matching `saved` row identifies a measurement.
`prepared` describes intended settings, `initial`/`restore`/`restore_style` record
the baseline and rollback, and `finished` includes the stopping reason and confirmed
save count. The manifest is flushed and synced before exposure and after each
identified JPEG. A successful save requires a named camera receipt and a complete
primary JPEG marker stream; this structural check is not a full pixel decode.
Unconfirmed stores never become measurements.

Use `validation` samples as held-out checks rather than training data. Compare
the centres of chart patches and repeated baselines, record near-endpoint channels,
reject unstable/unusable samples, and evaluate the fitted result on another scene
and live view. Legitimate native JPEG endpoints are retained in response fitting
and validation; they do not establish sensor clipping. A single
checker/illuminant cannot establish accuracy for all scene colours and lighting.

The [offline photo-analysis software](CALIBRATION_ANALYSIS.md) compares patch
statistics rather than corresponding image pixels. It locates the chart separately
in each image, samples central source-pixel regions, reports quality problems and
fits/validates a provisional native-response model. Its synthetic host tests pass;
the owner has requested validating a small real 24-patch checker set before the main
capture. Follow that trial procedure first. The camera app itself performs collection,
not chart registration or model fitting.
The owner's [v2 trial now passes](CALIBRATION_TRIAL_V2.md) after correcting the
analyzer's blanket baseline-clipping rule. Its existing setup can proceed to this
automated collection; no additional native-camera exposure bracket is needed.

## Verification

Host tests cover the measurement design, deadline admission including a late
settling return, cancellation, setup rejection, exposure drift, missing receipts,
partial-write restoration/retry, ungraded pipeline output and unchanged output
preferences. Session tests exercise stop/close while processing owns the image
on both automatic and explicit preview-start paths. Camera acceptance of this
new automation and measured colour response remain to be checked on hardware.
