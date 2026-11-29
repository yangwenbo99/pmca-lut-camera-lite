# All 13 styles in one setup — 0.1.49-calibration4

Open **Settings → Tools → Calibrate all styles**. One Start captures a fresh,
self-contained dataset for **Standard, Neutral, Vivid, Portrait, Landscape,
Sunset, Monochrome, Sepia, Clear, Deep, Light, Night and Autumn Leaves**.
There is no need to reproduce the lighting, exposure or WB of the earlier run.
Keep the new setup steady for this entire sequence.

This replaces the separate seven-style capture offered in 0.1.48. The original
six-style design is also available as **Calibrate original six styles**.

## Capture

1. Use the same Classic 24-patch checker, mounted flat, with the camera on a tripod.
   Fill most of the frame with the whole chart and a small border. Use even, steady
   illumination without glare. Let lamps warm up; avoid changing daylight.
2. Set **M, fixed ISO, fixed WB, MF, sRGB and JPEG Fine** (or Extra Fine).
   Focus carefully and keep the physical aperture ring fixed. Lens EXIF is not
   required. Use a shutter speed of one second or faster. Set **Picture Profile OFF**.
   Choose an exposure with highlight headroom for contrast sweeps. These settings
   should suit the current lighting; they need not match RUN0002.
3. Allow battery and SD space for **365 full-size JPEGs**, potentially several GB.
   Open **Calibrate all styles** and press OK or tap Start.
4. Leave the setup untouched. Expected duration is **about 43 minutes** based on
   the earlier A7 II timing, but there is **no overall time cap**. The app completes
   the finite sequence even if capture is slower. Each setting settles for 1.5 s.
5. When all images are saved and settings restored, a visible **60-second auto-exit
   countdown** begins. With no input, the app quits to the native camera. Any key,
   rotary or touch input cancels auto-exit. MENU / Back to capture leaves the
   calibration screen and cancels the countdown. Exit app quits immediately after
   the ordinary save/restoration drain. Auto-exit never starts on a partial run,
   capture failure or restoration failure, and is cancelled when the app closes,
   pauses or the calibration view is removed.
6. Return the new **`LUTLITE/CALIB/RUNnnnn/SHOTS.TSV`** and **all JPEGs named in its
   saved rows**. Images are stored in DCIM. Each run gets a new directory.

Calibration saves ungraded JPEGs only. RAW and original-JPEG extras are temporarily
suppressed; app preferences are preserved. Visited style sliders and the original
colour/WB settings are restored at the end.

MENU during capture requests stop after the current save. The existing 90-second
per-shot watchdog stops further exposures and requests cancellation; it waits for
the camera to release the image before restoration. Refused settings, capture or
file-confirmation failures, fixed-setting changes and low SD space also stop the
run. No uncertain capture is automatically retried.

## Measurements

| Measurement | A7 II JPEGs |
| --- | ---: |
| Thirteen style centres | 13 |
| Contrast −3…+3 excluding zero, all styles | 78 |
| Saturation −3…+3 excluding zero, eleven colour styles | 66 |
| Standard, Mono and Sepia WB A–B / G–M −7…+7 excluding zero | 84 |
| Held-out combinations | 92 |
| Repeated Standard/zero-offset references | 32 |
| **Total** | **365** |

All style centres are captured early. Standard references bracket the sequence:
three at the beginning, one after every twelve measurements, and two at the end.
Fewer advertised styles reduce the count. Mono/Sepia do not write or require an
active saturation control; they have independent WB tables, including a measured
no-op response if appropriate.

## Offline analysis

Annotate the new run's first Standard reference using the existing
[annotation workflow](CALIBRATION_ANALYSIS.md). Analyze without an old base profile:

```sh
python3 tools/calibrate.py analyze \
  --chart results/full-chart/chart.json \
  --photos external/a7ii-full/DCIM \
  --manifest external/a7ii-full/LUTLITE/CALIB/RUN0003/SHOTS.TSV \
  --output results/a7ii-full-analysis
```

Use the actual paths and run number. `design=full-1` selects the complete model.
All style, Standard WB and baseline measurements come from this run. The analyzer
checks image quality, fixed settings, complete axis/held-out coverage, within-run
stability and prediction errors. It does not compare against or borrow tables
from the old six-style dataset. Inspect every overlay and all reported failures.

The review output uses **`lutlite-chart-response-2`**, preserving independent tonal
WB and inactive saturation. Status is `validated_on_chart`, `incomplete` or
`rejected`. This raw schema is not directly exportable. Use the
[reusable fitter](CALIBRATION_FITTING.md) after review to produce a fitted candidate;
version 0.1.50 can export/load that candidate for [on-camera testing](LIVE_PREVIEW_TEST.md).
Its bundled preview model is the reviewed RUN0003 candidate with an explicit
Neutral endpoint estimate and remaining validation limitations.
