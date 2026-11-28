# PMCA rear-LCD geometry and icon correction

Candidate **0.1.17-geometry1**, versionCode **18**. Research checked 2026-11-27.
The owner subsequently reports that the appearance now looks fine. The next
candidate, [0.1.23-controls2](SHOOTING_CONTROLS.md), retains app preferences using 8.3 filenames.
Release build, host suites, source/APK identity and signing continuity passed.
Artifact: `dist/PMCALutCameraLite-0.1.17-geometry1.apk`, **3,341,900 bytes**, SHA-256
`a70690530cb088e9e6517dba903d12d7341db54aa713e3b63f44fd2a28f1dacb`.

## Compatible models with the same wide-panel family

Here, compatible means **supports PlayMemories Camera Apps**, not that Lite's
complete RAW/LUT pipeline has been validated on that model. Sony's
[PMCA service notice](https://www.sony.com/electronics/support/articles/00289030)
and the [OpenMemories camera/API list](https://github.com/ma1co/OpenMemories-Framework/blob/master/docs/Cameras.md)
include all eight models below. Do not use the much broader OpenMemories firmware
device list as an Android-app compatibility list.

| Model / firmware model ID | Rear LCD | Evidence | Lite stretching evidence |
| --- | --- | --- | --- |
| NEX-5R | 16:9 | [NEX-5R review, LCD section](https://www.kenrockwell.com/sony/nex-5r.htm) explicitly describes a 16:9 LCD | Owner reports wider-than-square icons; local camera log reports Android 640x480 |
| NEX-5T | 16:9 family | [PCMag review](https://www.pcmag.com/reviews/sony-alpha-nex-5t) identifies it as the 5R with NFC; [Sony specifications](https://www.sony-asia.com/electronics/support/e-mount-body-nex-5-series/nex-5t/specifications) give the same 3-inch wide, 921,600-dot LCD. The ratio is inferred from the unchanged 5R display, not a separate measurement | Not tested |
| NEX-6 | 16:9 | [DPReview review](https://www.dpreview.com/reviews/2650781511/sony-alpha-nex-6) explicitly describes its native 16:9 LCD and unused right-side margin | Not tested |
| A5000 / ILCE-5000 | 16:9 | [Cameralabs A5100 review](https://www.cameralabs.com/sony_alpha_a5100/) explicitly groups A5000/A5100/A6000 as 16:9 screens | Not tested |
| A5100 / ILCE-5100 | 16:9 | Same Cameralabs source; also [DPReview A5100 review](https://www.dpreview.com/reviews/sony-alpha-a5100/5) | Not tested |
| A6000 / ILCE-6000 | 16:9 | Cameralabs A5100 and A6500 reviews | Not tested |
| A6300 / ILCE-6300 | 16:9 | [Cameralabs A6500 review](https://www.cameralabs.com/sony-alpha-a6500-review/) explicitly groups A6000/A6300/A6500 as 16:9 screens | Not tested |
| A6500 / ILCE-6500 | 16:9 | Same Cameralabs source | Not tested |

The references above concern **LCD shape**, not the camera's selectable photo
or video aspect ratios. Many specification pages list 3:2/16:9 under recording
formats; those alone say nothing about physical UI pixels. This is a supported
wide-panel list, not a claim that all eight bodies demonstrably stretch apps.

## Detection and correction

`CameraSession` forwards its existing `PROP_MODEL_NAME` read to the UI. The
profile matcher accepts case/hyphen differences but matches whole IDs; it does
not infer support for neighbouring models such as NEX-5N, NEX-7 or ILCE-6400.

1. An available active-display aspect from the existing modern display listener
   takes priority over model data, including when the output is a finder or HDMI.
   Unrecognized/missing outputs and read failures clear the previous aspect.
2. The legacy API 0/1 display path uses the listed rear-LCD profile without adding
   Sony display/framebuffer/output calls. This **assumes the rear LCD**: NEX-6's
   finder and optional NEX-5R/5T finders are not automatically distinguished on
   that path. Their correction needs device validation and may be inappropriate
   for a finder with a different shape.
3. Unknown legacy models and unavailable modern display geometry get no correction.
   A known wide-panel model alone does not force a correction on modern output.

For the full Android display dimensions `W × H` and physical aspect `A`:

```
pixel aspect = A × H / W
icon X scale = 1 / max(1, pixel aspect)
icon Y scale = min(1, pixel aspect)
```

The second form keeps both corrected dimensions within the existing icon box.
With a 16:9 panel and 640x480 UI, the pixel aspect is 4/3 and icon width becomes
**75%** of its former coordinate width. After screen stretching, circles should
look circular. A 16:9 UI on a 16:9 panel needs no correction. This is geometry-based
compensation, not an empirically calibrated per-model scale.

Correction applies to the side-rail icons and both menu renderers' icons,
including their intrinsic letter markings. It uses a Canvas transform without
offscreen bitmap resampling. It does not alter the native live-view surface,
exposure/header text, saved images or legacy review fitting. Default rail placement
continues to follow the existing API/active-aspect/dimension rules.

**Settings → Display geometry** shows model, geometry source, full UI dimensions
and pixel aspect. The same information is logged as `screen_geometry`, only when
it changes. `rear LCD profile` explicitly distinguishes a fallback from an actual
active-display readback.

## Checks

Host tests cover all eight IDs, false-positive rejection, active-display override,
unknown geometry, 640x480 vs 960x540, 0.75x correction, physical-square invariants,
menu identification and display-change/error reset. Existing tests retain the
zero-Sony-display-call invariant on the legacy path.

On 5R, check Display geometry reports `rear LCD profile`, `640x480`, `pixel 1.333`,
then compare round/square side and menu icons with 0.1.16. On A7 II check the
reported active geometry and icon appearance; on newer models with a finder,
also check output switching. Written observations are sufficient.
