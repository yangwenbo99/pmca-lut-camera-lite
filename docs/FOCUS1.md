# Wide AF and flexible-spot position — 0.1.27-focus1

VersionCode **28**. A7 II owner reports that other 0.1.26 features work, including
spot size. This candidate needs a camera retest of the focus corrections below.

Later owner inspection identified a separate projection error: 3:2 live view is
top-left aligned on both bodies, whereas 16:9 is centred on A7 II.
[0.1.31-liveview2](LIVEVIEW_BOUNDS.md) applies this to guidelines, AF frames and the point editor.

## Evidence

The updated `external/a7ii/TEST0.TXT` shows:

- Session `a0604355…` opens in Wide (`multi`) with point `-1000,-1000`.
  The editor previously plotted that inactive-area value at the screen corner.
- Position requests do change native readback: `-100,-400` → `-98,-402`,
  `421,407` → `421,403`; `421,-700` is limited to `421,-657` with large spot.
  Thus the log does not support a general failure to write the point.
- AF frame-table callbacks are not emitted after every position change. The
  shooting overlay preferred these templates over the updated point parameters,
  so an old box could remain visible even when native position changed.
- Wide reports 26 rectangles. Drawing every rectangle separately exposes native
  internal gaps and creates the distracting tiled overlay reported by the owner.

## Changes

- Wide (`multi`/`wide`) uses one thin outer envelope of valid native rectangles.
  Individual green rectangles come only from native successful-focus feedback and
  disappear on its clear/release event. Composition guidelines still follow the
  camera's grid setting; they are separate from these AF-area outlines.
- Flexible-spot navigation markers always use current native point coordinates,
  rather than the static AF rectangle table. The marker remains an approximate
  navigation cue, not a representation of exact AF sensor coverage.
- Entering positioning activates Flexible Spot without writing the inactive area's
  coordinates, then reads its point. If the camera exposes a hidden saved spot,
  use and retain it for cancellation/session restore. If it still reports the
  unusable Wide `-1000,-1000` corner, begin at a native-confirmed centre.
- Arrow movements preview through the camera and display its actual, quantized
  result. Native edge limits constrain the marker; the app does not hardcode A7 II
  bounds or guess them from the Wide grid. At a refused/unchanged request the marker
  stays at the current point, and the requested/actual values are logged.
- Size selection remains staged until OK. OK keeps the point and applies the size.
  Back/MENU, half-press dismissal, or abandoning an editor restores its previous
  area and available point/size. Session exit restores entry-time native settings.
  An unusable inactive point is never replayed as a genuine corner position.

## Checks

Regression cases cover a Wide sentinel with/without a hidden native point,
native edge clipping/quantization, reverse movement from a limit, cancellation,
confirmation and session restoration; session tests cover dismissal and stale
inputs. Overlay tests cover a single Wide envelope across separated rows, invalid
rectangle rejection, green focus/clear feedback, and stale spot templates after
position readback changes. Run the full release suite and signing/source checks.

Camera check: select Wide, confirm only the outer AF boundary and focus-result
boxes appear. Select Flexible Spot, move near each edge, then confirm and half-press:
the shooting marker should remain at the same native point. Repeat with Back to
verify restoration, and verify size selection still works. If focus acquisition
itself disagrees with the displayed point, retain both diagnostic logs; parameter
readback alone cannot prove the optical focus target.
