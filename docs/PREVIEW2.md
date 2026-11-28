# Preview browsing and post-shot image quality — 0.1.33-preview2

VersionCode **34**. The owner reports that 0.1.32 works well overall, and that
post-shot review now appears to some degree on 5R. Both bodies show obvious poor
post-shot resolution and colour-depth quantization, while saved images are fine.
The LUT sample preview's resolution is reported fine; colour was not established
as the same problem. Earlier no-review observations remain historical.

## LUT sample navigation

- Left/up or wheel backward: previous LUT. Right/down or wheel forward: next LUT.
  Navigation stays within LUT entries, stopping at the ends.
- OK, C1 (soft key B on 5R), or **Select** activates and persists the displayed look.
- C2 (playback on 5R), or **Compare**, toggles original/graded.
- Touch **Previous/Next** works too. While loading, the previous image keeps its
  own title; selection cannot accidentally apply the pending look. On failure,
  the error is shown and the previous image/selection target is retained.
- MENU returns to the list and invalidates the pending preview delivery. Existing
  half-press dismissal, background processing and capture exclusion remain in use.

## Post-shot resolution

The old thumbnail was capped at **300×200** and enlarged by the display view.
It is now fitted within **640×480**, preserving aspect and never upscaling the
source during sampling. A 3:2 photograph yields approximately 640×427 pixels.
Sampling remains fused into the existing grading pass; the saved image is unchanged.
Java bitmap creation still happens after store returns. Optional-review allocation
failure still cannot repeat a save. Each review buffer is bounded to 1,228,800 bytes.

## Display precision candidate

The native thumbnail and Java bitmap already carry eight bits per RGB channel.
That alone does not establish the camera's Android window/compositor precision.
The following changes address that downstream path without claiming a confirmed
firmware root cause:

- Explicitly request an Android **RGBA_8888** window and enable bitmap-paint dithering.
- Request Sony **ABGR8888** graphics precision when displaying either photograph
  view, and reassert it after preview restart or output changes. A previously owned
  precision setting no longer prevents refreshing a firmware-reset plane.
- 5R startup/live view retain their plain path. Its image-only precision request
  uses `Gpelibrary` without opening or rerouting `DisplayManager`; returning to live
  view or closing restores **RGBA4444**, following the existing graphics-owner contract.
  Modern bodies retain their existing session-long precision ownership.
- Unsupported/failed image precision requests are logged and leave the image UI
  usable. Teardown attempts restoration even if a setter applied before throwing.

The log records `review_bitmap` dimensions/config and `image_precision` requests
or failures. These are API requests/readbacks, not measurements of physical output.

## Verification and device check

Host tests cover LUT-only navigation, displayed-vs-pending selection identity,
display-sized bitmap creation after store, allocation-failure ownership, legacy
image-only precision, firmware precision resets, output changes and restoration.
A native 640×480 fused-review ramp checks all 256 grey levels, opaque numeric ARGB,
whole-frame sampling, guards and unchanged full-size output. Existing colour,
capture/session/cache and release tests remain required.

On A7 II and 5R, compare post-shot detail and smooth coloured gradients with 0.1.32.
Check the sample before and after shooting, and ensure returning to live view,
another capture, and exit still work. Test preview browsing, selecting a displayed
LUT and MENU during loading. Resolution and colour-depth improvement require this
camera comparison; no connected-camera verification was performed.
