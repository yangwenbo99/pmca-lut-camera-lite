# Shooting controls and repeat recovery: 0.1.23-controls2

Historical implementation stage. Current [0.1.24 corrections](CONTROLS3.md) add
direct rotary ISO, coalesced adjustments, mode-notification gating, AF/native-grid
overlays and paused-session relaunch. They supersede the missing/deferred items below.

VersionCode **24**. Implements the next control stage requested by the owner.
Camera acceptance remains pending; this document distinguishes implementation
from the M2 hardware completion gate. [Native sleep/wake is deferred](POWER_SAVING.md).

## Repeat capture

- The existing camera, mapped RAW sequence, parsed LUT and compiled caches are
  retained. Every attempt owns at most one RAW and has tagged shutter/RAW/preview
  callbacks. Busy shutter presses are discarded, never replayed after processing.
- Successful stores recover preview and unlock the next shot. Modern bodies stop
  and restart preview and require its new acknowledgement; legacy automatic-preview
  bodies keep their existing no-repeated-callback path.
- **Capture & focus → Cancel pending capture** requests cancellation before
  exposure. A terminal shutter cancellation/error with successful stop acknowledgement
  can rearm without restarting the app. Cancellation is not assumed complete merely
  because its RPC returned.
- A development/grading failure can also rearm if its existing fallback store
  returned successfully and all owned buffers were released. The status explicitly
  reports a processing failure/fallback; this is not a successful graded photo.
- A throwing store RPC, uncertain take/stop ownership, failed preview restart or
  failed unlock does not retry the store or permit another shot. Exit/reopen remains
  the recovery boundary for these cases. Exit waits for in-flight ownership cleanup.
- When supported, Sony's named store receipt is followed by a bounded (2-second)
  processing-worker check for a nonempty JPEG under DCIM with SOI/EOI boundaries.
  This is file-presence/boundary evidence, not a full decode or proof of correct grading.
  Missing API, timeout, and unreadable files remain explicitly unconfirmed.
  After receipt uncertainty, later receipts are not attributed to new shots in that
  session. Duplicate names are ignored. Native playback remains the acceptance check.

## Exposure and native controls

The original GPL `ManualExposure`, `FocusControls`, `SonyControlAssignments`,
`SonyCameraFunctions` and native API wrappers are reused with English labels,
camera-worker integration and the legacy partial-parameter write path. No Sony
application code or artwork is included. See [provenance](PROVENANCE.md).

- **P/A/S/M:** physical mode positions are followed, including platforms where the
  app must apply the position. Software selection is available when the native
  capability explicitly reports no mode dial. Like the original, unsupported
  AUTO/scene/movie positions use P for the still-capture session; this is logged.
- **Aperture/shutter:** native increment/decrement calls, including delayed readback,
  fixed-ring handling and session-only restoration. Button-only step editors live
  under **Capture & focus → Shutter / aperture / EV**.
- **ISO/WB/EV:** advertised ISO and direct WB presets, mode-dependent EV availability,
  signed marked-EV-dial position and its priority away from zero. WB custom/colour
  temperature values inherited from the camera are not replaced on launch; creating
  a custom measurement or Kelvin editor is not added here.
- **Bindings:** each press resolves the camera's logical/custom assignment in the
  current mode. M-mode Tv/Av swap, assigned EV dials, program shift, shared Tv/Av,
  AF/MF-AEL lever selection, ISO/WB/focus/metering/flash editors and DISP are supported.
  Fn opened Settings in this milestone; [0.1.26](FN_MENU.md) adds the quick grid.
  Unsupported functions report their code; unassigned keys do
  nothing. A missing rotary assignment API uses the original capability-based
  exposure layout, but a known unassigned dial never falls through to that layout.
- **Holds/toggles:** AEL, AF/MF and focus hold retain their press-time binding.
  Releases are delivered before menu routing even during capture; intent is recorded
  immediately on the camera worker and applied once writes are safe again.
  Holding a toggle key does not repeatedly toggle it.

All camera reads/writes, restoration, stepping and editor transactions run on the
camera worker. The UI only renders immutable snapshots and submits commands.
Exposure/focus/native assignments are never serialized to `APP.CFG`. Reused memory
objects are initialized empty; persistent native-setting recovery is not wired in.

## Editors and focus

Category menus retain their Widget/Canvas comparison. Editors use simple Android
widgets, as chosen for maintainability; both menu renderers open the same editors.

- List editors: wheel/up/down selects; left/right pages; OK/tap applies and verifies
  readback. MENU/Back cancels without writing the highlighted choice.
- Step editors: wheel/up/right increases, down/left decreases, showing camera
  readback. OK keeps the previewed value; MENU/Back restores the entry value.
  A physical mode change cancels the editor before following the new position.
- Half-press closes all panels and cancels a pending edit; release fully before a
  fresh focus/capture press. Stale editor callbacks cannot reopen a dismissed panel.
- Focus mode includes advertised AF-S/AF-C/AF-A, MF and DMF options where supported.
  Focus-area choices are filtered native capabilities. AF-point movement is staged
  in Sony's -1000..1000 coordinates and written on confirm, with quantized readback
  verification. The marker is a navigation guide; device framing/alignment is unverified.
- Face priority uses native face-detection mode without requesting Sony's face-box
  overlay. Metering, flash mode and flash compensation use native advertised values.
- Focus magnifier uses advertised levels and native position callbacks. Directions
  and dials move the magnified view; centre cycles levels. Half-press exits.
  MF/DMF ring assistance follows native enable/duration settings and is suppressed
  while a menu/editor or capture owns input. Unsupported APIs report unavailable.
- DISP toggles app readouts/icons for the session. Grid choices, battery/quality
  overlays and persisted display preferences remain outstanding.

## Verification and remaining M2 work

Release build and all host suites passed, including API10/DEX035/ARMv5/v7/JNI
checks, source/APK identity, embedded provenance and signing continuity. Native
libraries, capture maps and LUT bytes match 0.1.22. Artifact:
`dist/PMCALutCameraLite-0.1.23-controls2.apk`, **3,393,130 bytes**, SHA-256
`a3219e38d31baa8e9571e717fa20c44d41cdfe514fc4db35d3490b826088d86e`.

Host coverage includes the original exposure/focus model (lagged readbacks,
mode transitions, fixed rings and restoration), actual async session/adapter tests,
20-shot loops on both startup profiles, acknowledged cancellation/fallback recovery,
native assignment execution, preview/cancel/confirm, press-time release during RAW,
focus/face/magnifier handling, receipt checks and SD-config exclusion of native keys.

M2 is **not signed off** until camera tests pass:

1. Twenty graded photos in one launch on each body, checking every file in native
   playback; cancellation, processing-busy keys, and ten enter/exit cycles.
2. Verify native assignments and rapid dial reversals; physical/software modes,
   Tv/Av swap, marked EV priority, custom-key reassignment and program shift.
3. Verify each editor's requested/read-back value, cancel restoration, focus point,
   face priority, MF/DMF magnifier/ring behaviour and release during capture.
4. Confirm native shooting and original session-restored values after exit.

Remaining implementation: dedicated AF-result feedback, all grid choices,
battery/quality readouts, persistence of app display preferences, and original
highest-supported JPEG quality/size policy with verified fallback. Legacy named
receipt absence and unusual/unsupported native functions need body-specific
evidence rather than guessed success. Sleep/wake is explicitly outside this round.
