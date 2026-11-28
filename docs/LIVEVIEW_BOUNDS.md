# Aspect-dependent live-view overlays — 0.1.31-liveview2

**Update in 0.1.34:** the owner clarified that A7 II **EVF 3:2 is vertically
centred**, whereas rear LCD 3:2 is top-aligned. Active-output identity now drives
that distinction for all overlays. See [readability and EVF changes](READABLE.md).
The description below records the earlier aspect-only implementation.

VersionCode **32**. The owner's refined observations are: **3:2 is top-left aligned
on A7 II and 5R; 16:9 is centred on A7 II**. The original overlay centred every
aspect; 0.1.30 overcorrected by anchoring every aspect at the top-left.

`LiveViewFit` now supplies one aspect-preserving rectangle, centred for nominal
16:9 and top-left for 3:2, to
both `ViewfinderOverlay` and `ControlEditorView`. Grid lines, outer AF boundaries,
green focus frames, the focus-status dot and the spot-position marker therefore
use the image's origin and dimensions. Physical pixel-aspect correction is included.
The viewport is recomputed from the current view dimensions and image aspect at draw
time. Missing aspect information retains the full-view fallback.
Nominal 16:9 detection tolerates small rounding differences in picture dimensions.
Other known aspects retain the previous top-left placement. On a matching-aspect
output, centred and top-left bounds coincide.

Examples:

- 3:2 photo on square-pixel 640×480 output: image bounds `(0,0)` to `(640,426.67)`;
  the unused 53.33 pixels are entirely below the image. AF coordinate `(0,0)` maps
  to `(320,213.33)`, not screen centre `(320,240)`.
- 3:2 photo on a 640×480 framebuffer with 4:3 pixel aspect: image width 540 and height
  480; the unused 100 framebuffer pixels are entirely on the right. Image centre
  is `(270,240)`.
- 16:9 on square-pixel 640×480 output: bounds `(0,60)` to `(640,420)`, with 60 pixels
  above and below. AF coordinate zero maps to `(320,240)`; the first horizontal
  third is at `y=180`.

Host regression cases verify these bounds, rounded 16:9 dimensions, switching back
to 3:2 without retaining offsets, matching-aspect output, square images,
resized output, unknown/zero geometry, AF-coordinate zero and grid thirds. The
release suite also verifies the existing centred photo-review geometry separately.
Camera acceptance remains pending: compare image edges, thirds and AF markers at
both 3:2 and 16:9, including a display with a right-side margin when available.
