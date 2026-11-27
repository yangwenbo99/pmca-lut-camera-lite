# DIAG1: red NEX-5R review investigation

Version **0.1.10-diag1** (code 11), following committed baseline `346fff1`.
This build adds observations and synthetic display controls, not a colour fix.

The later [0.1.11-review1 trial](SIMPLE_REVIEW.md) uses these results to test a
different thumbnail handoff and renderer. This document describes DIAG1 itself.
It is a historical evidence record. The diagnostic probes and colour bars were
removed from the source for 0.1.12-m1; their local snapshots and APKs are preserved.

## What it measures

After the existing processing/store call returns a thumbnail, the Activity logs:

- `review_pixels`: Java `Bitmap.getPixel` readback on a bounded 17×13 grid,
  including edges and centre, plus three exact ARGB values. It records bitmap
  dimensions/config/row stride/density/alpha flag, channel min/max/integer mean,
  maximum RGB channel spread, and count with spread greater than 2.
- `review_android_display`: Android's reported display/window pixel formats and
  geometry. These are not a measurement of Sony's actual framebuffer format.
- `review_control_pixels`: the same readback of a Java-generated ARGB_8888 strip.
- `review_swatches_draw`: Canvas drawing commands were issued. This event does
  not prove what the physical screen showed.

The review occupies slightly less vertical space to leave room for two labelled
rows below it. Both rows contain, left to right:

| Label | Intended colour |
| --- | --- |
| K | Black |
| 32 | Dark grey (32,32,32) |
| 128 | Mid-grey (128,128,128) |
| 224 | Light grey (224,224,224) |
| W | White |
| R | Red |
| G | Green |
| B | Blue |

The **Canvas** row uses solid Paint rectangles. The **Bitmap** row draws a
Java-created 8×1 ARGB_8888 bitmap enlarged without filtering. These are controls
for two drawing paths, not alternate renderers for the captured photo.

The native thumbnail, LUT, saved JPEG, camera startup/capture sequence, and
legacy Sony graphics bypass are unchanged. No pixel-format setter is added.
The diagnostic work starts only when a completed thumbnail reaches the UI.
Native symbols remain unstripped, as in the baseline.

## Camera procedure

1. Install `dist/PMCALutCameraLite-0.1.10-diag1.apk` as an update using the same
   development signature. Exit the camera app before installing.
2. Keep the settings used for the working 0.1.9 test. Wait for Ready, then take
   one photo normally. Note whether the shutter fires and the review appears.
3. Describe the thumbnail and both labelled rows as seen on the physical screen.
   The owner's visual report is sufficient evidence of the symptom. A photograph
   is optional; a software screenshot may bypass the display stage under investigation.
4. Exit and check the saved image in native playback. Copy `LUTLITE/DIAG/TEST0.TXT`
   (and `TEST1.TXT` if present) from the card. The log identifies this version and
   session; report how the thumbnail, Canvas row and Bitmap row looked separately.
5. Repeat on A7 II as the known-good comparison if available.

## Interpretation

- Neutral sampled thumbnail RGB with opaque alpha, but a red physical review:
  investigate rendering after Java readback. Sampling is not a full-image proof.
- Already-red Java thumbnail RGB: investigate native sampling/Bitmap transfer;
  downstream display correctness is still tested independently by the controls.
- Correct Canvas row but wrong Bitmap row: the Bitmap drawing path differs.
- Both rows wrong with correct control readback: investigate common rendering
  or physical output. Neither pattern identifies an exact firmware API by itself.
- Unexpected alpha: investigate alpha interpretation separately from RGB order.

Record observations before choosing any correction. Reduced precision alone
and pure RGB swapping cannot explain neutral grey becoming strongly red.

## Verification scope

Generated-fixture host tests exercise the actual readback summarizer with neutral,
red and non-opaque pixels, including a 1×1 image, and check that it does not modify
pixels. Existing capture/display/cache/native tests and APK checks still run.
Host stubs cannot establish the camera's Bitmap or compositor behaviour.

2026-11-27 host result: diagnostic sampling and all existing build-integrated
tests passed. Java 7 compilation, API10 manifest, DEX035, ARMv5/v7, JNI exports,
asset verification, v1 signing and zip alignment passed. This APK has not been
installed on a camera or used for a real capture by this session.

## NEX-5R DIAG1 field result

The owner's corrected description is that portions of both the top and bottom
of the photo are missing, definitely not half of the image. A strip of live view
is visible between the bottom of the photo review and the colour bars. This
supersedes the initial estimate that approximately the lower half was missing.
The photo does not overpaint the text area. The Canvas and Bitmap rows look
identical and their grey/red/green/blue blocks look correct. Accept this visual
report without requiring a screen photograph. These follow-ups do not explicitly
state whether the visible photo remains red.

The owner also confirms that A7 II displays the UI exactly as intended. This is
a device comparison for the same diagnostic UI, not just the earlier general
report that A7 II capture works.

The newly available journal in the original workspace,
`external/5r/LUTLITE/DIAG/TEST0.TXT`, contains DIAG1 session
`34eaf384-7c77-4bfe-a315-1f09b21df2b9` (NEX-5R, firmware 1.03, platform 1.1).
Lines 262–266 record:

| Measurement | Photo thumbnail | Java-created control |
| --- | --- | --- |
| Size / format | 300×199 / ARGB_8888 | 8×1 / ARGB_8888 |
| Java row bytes | 1200 | 32 |
| Density | 266 | 266 |
| Sampled alpha min/max | **10 / 240** | **255 / 255** |
| RGB | G and B are 255 in every sample; R ranges 0–252 | Expected grey/primary values |
| Top-left / centre / bottom-right ARGB | `2e86ffff`, `14b3ffff`, `5facffff` | `ff000000`, `ffffffff`, `ff0000ff` |

All 221 photo samples have RGB spread greater than 2. Native `previewRow` writes
255 to the fourth byte of every sampled pixel, yet Java reads variable alpha.
Thus the photo bitmap is already inconsistent at Java readback, before ImageView
rendering. A general downstream display-format hypothesis alone cannot explain
this result. Correct-looking and correctly read-back Java controls focus the
investigation on the native-to-Bitmap handoff: actual locked pixel layout, stride,
channel/alpha interpretation, or incorrect writes. The exact mechanism is unproven.
The logged RGB values are not simply red; do not claim a particular channel swap
explains the owner's earlier red appearance.

The partial image still needs localization. The layout reserves 76 pixels for
the header and 132 below the review (80 diagnostics + 52 buttons). At 640×480,
the review has 272 pixels of height. Its fit calculation is intended to shrink
the entire photo into that space, not crop the top or bottom. The header remaining
visible is expected. These margins alone do not explain missing image content;
the journal does not record the actual ImageView bounds or draw matrix.

The visible live-view strip adds a coverage/compositing observation: the review
does not fully obscure live view in that region. It does not by itself distinguish
an uncovered layout region from transparency or Sony surface composition. The
ImageView has a black background, so simple transparent thumbnail pixels over an
otherwise correctly composited opaque background are not a complete explanation.
Incorrect sampled alpha remains independently established. Correct A7 II layout
focuses the geometry investigation on device-dependent bounds, density/matrix
behaviour or surface composition rather than intentional UI cropping.

Next discriminators are native bitmap metadata/raw-byte readback against the
known Java control, plus actual review/drawable bounds and transformation. Keep
those as measurements rather than an assumed packing, alpha or scaling fix.
No runtime changes or replacement APK were made for this field-result analysis.
