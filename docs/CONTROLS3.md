# Control responsiveness, viewfinder and resume fixes — 0.1.24-controls3

VersionCode **25**. One candidate addressing the owner's A7 II / NEX-5R reports
against 0.1.23. Hardware acceptance remains pending.

## Changes

- An ISO-assigned rotary steps ISO directly, including repeat and MULTIPLE input.
  An ISO-assigned button retains its picker. Repeated queued button presses no
  longer cancel/reopen their own editor with the same UI generation.
- Adjacent same-direction rotary/editor inputs accumulate into one pending batch.
  ISO and EV apply the final target rather than every intermediate value. Aperture
  and shutter retain native incremental calls, with one assignment resolution and
  readback per batch. Direction changes are preserved (including saturation then
  reversal). Confirm, cancel, shutter, mode changes and held-button releases fence
  batching, so adjustments cannot cross those commands. Rotary releases do not
  create unnecessary worker tasks because rotary pulses own no held function.
- Numeric-editor movement no longer waits up to 600 ms for each readback to settle.
  Deferred 120/600-ms observations refresh lagging camera values without sleeping
  on the camera worker; superseded observations are discarded. Confirm/cancel and
  restoration still verify settled values. Widgets reuse their existing rows.
  Displayed exposure values remain camera readbacks, not fabricated predicted values.
- Mode-key notifications are ignored as commands unless native capabilities
  positively identify a physical mode dial. Dial-less software selection remains
  explicit; stale initial P notifications cannot undo it. Genuine camera parameter
  changes are still read back. The reproduced notification flaw is fixed; without
  device logs, it cannot yet be established as the cause of the reported occurrence.
- AF-area tables and AF start/done callbacks now drive original app-drawn guides,
  green confirmed blocks and a focus-status indicator. Callback arrays/rectangles
  are copied before crossing threads. Container/unknown-coordinate rectangles are
  not used as confirmed focus points. Flexible-spot/centre modes have a navigation
  marker fallback using native point parameters when usable native rectangles are
  absent. Fine phase-detect boxes are only available if firmware exposes them.
- Native `Settings.getGridLine()` selects off, thirds, square, or diagonal+square.
  Missing/unknown values remain unavailable. The native setting is never changed
  or copied into SD configuration. Settings → Display shows the obtained choice.
  Bounds follow the native picture aspect (preview aspect fallback), fitted to
  the output with its pixel-aspect correction. AF/grid alignment needs device
  checks on LCD/finder. Review, panels, magnification and DISP suppress overlays.
- Resuming an Activity whose session was closed by pause now starts a fresh
  Activity after camera/RAW ownership is fully released, rather than just finishing
  back to the launcher. The gate permits one replacement per old instance, only
  in foreground; explicit Exit and destroyed instances cannot trigger it. There
  is no automatic retry of uncertain captures/stores. A separate firmware camera-
  service readiness failure after power-on remains unconfirmed without logs.

## Verification

Host regressions exercise 1,000 rapid ISO pulses as one target write, saturation
then reversal, repeated ISO-button presses, batched numeric-editor cancellation,
stale P/exposure-mode notifications on dial-less bodies, real physical-mode follow,
initial AF tables, copied callbacks, indexed lock/failure/clear states, native grid
values, and foreground/release/once-only resume gates. The existing 20-shot,
capture-ownership, restoration, SD config/cache and native processing suites remain
part of the release build.

Camera checks for this candidate:

1. A7 II: ISO-bound rotary in both directions, fast large adjustments and reversals;
   compare aperture/shutter and editor responsiveness, including immediate cancel.
2. Both bodies: wide/centre/flexible AF guides, half-press lock/miss/release, AF-C,
   MF/DMF and magnifier transitions; all native grid choices and DISP.
3. 5R: launch from P and change software mode on the first attempt; power off while
   running, power on and launch once. Retain `LUTLITE/DIAG` logs if it fails.
4. Recheck graded capture, 20-shot repeat shooting, exit/restoration and native
   shooting after exit. Overlay/control host tests do not replace hardware acceptance.

## API and source provenance

The original GPL `FocusFeedback` model was adapted from the pinned Sony LUT Camera
revision. Listener protocol follows its GPL `FocusNotifications`; drawing and
snapshot integration are original Lite code. No Sony application implementation
or artwork is included. API signatures/constants were checked against public
[OpenMemories framework metadata](https://github.com/ma1co/OpenMemories-Framework/tree/master/stubs/src/main/jasmin/com/sony/scalar):
`Settings.getGridLine`, `Settings$GridLine` (0/1/2/3), and
`CameraEx.getFocusAreaInfos` (3:2=0, 16:9=1).
