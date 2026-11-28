# Repeat capture and read-only controls: 0.1.14-controls1

This is the historical read-only stage. Current execution/editors and recovery:
[0.1.23 shooting controls](SHOOTING_CONTROLS.md).

The current [0.1.16-layout2 layout](CAPTURE_LAYOUT.md) replaces this candidate's
button row/two-row readout with side state icons and bottom exposure values.
Exit app is first in Settings; centre/directional keys inspect assignments
without activating capture buttons. Readback and repeat-shot checks below still
apply, using MENU for settings and the physical shutter for capture/AF.

VersionCode **15**, package `org.paulyang.pmcalutlite`, existing signing identity.
This is the owner's requested **first stage**: repeat capture, obtained camera
settings and native assignments on screen, and independently drawn icons.
In-app exposure/focus/WB editors and execution of assigned shooting functions
follow after the readbacks/bindings are verified on the cameras. They are not
enabled by this candidate. Real-device acceptance is pending.

Build verification passed: host suites and API10/DEX035/ARMv5/v7/JNI/release APK
checks. Signing identity matches 0.1.13; native libraries, capture maps and LUT
payloads are byte-identical to that candidate. Artifact:
`dist/PMCALutCameraLite-0.1.14-controls1.apk`, **3,339,074 bytes**, SHA-256
`4b3832cc5c0be1b03d02b1b69364b91c9ac8cdc2a949e545125d4b1a7e965742`.

## Repeat shooting

- Successful RAW development/LUT/store return and buffer cleanup lead to
  **Resuming preview**, then **Ready / shot N**. A fresh press takes the next shot
  without reopening the app. Exposure and record counts remain one per request.
- The camera, sequence, prepared LUT and bounded native YUV cache are retained.
  This is lifecycle reuse, not a new cache-size/algorithm tuning experiment.
- Modern bodies request preview and wait for a new preview-start callback before
  re-registering the mapped RAW callback and unlocking the next shot. Missing
  acknowledgement after ten seconds leaves an error and requires Exit/reopen.
- API 0/1 requests preview but does not require a repeated notification, following
  its existing automatic-preview policy. This repeat-shot path still needs 5R
  verification; host tests cannot establish firmware preview readiness.
- RAW, shutter and preview callback instances are tagged by shot generation.
  Late tagged callbacks cannot rearm or consume the next attempt; unexpected RAW
  ownership is released. Retired callback references are not retained per shot.
  Tags identify the callback registration, not a firmware-provided exposure ID.
- Busy-period shutter requests are dropped at receipt, not queued for later.
  Delayed request tasks/timeouts also check the generation. No overlapping shots.
- An uncertain store outcome, processing failure, failed end-capture cancellation
  or failed rearm does **not** automatically retry or rearm. Use Exit/reopen to
  recover. Cancellation before exposure also remains an Exit/reopen path in this
  first repeat-capture candidate.
- Exit during processing still waits for owned RAW/store cleanup. Normal review
  stays until a fresh half-press or accepted new capture; old images are recycled.
  The accepted missing-review compromise on 5R remains. Store return still is not
  independent confirmation of the resulting JPEG file.

## Obtained settings and native bindings

A compact two-row readout shows mode, shutter, aperture, ISO, white balance, EV
and focus mode. These are **Camera.Parameters readbacks**, not a new metered-
exposure/Auto-ISO telemetry feed. Missing/invalid fields show `--`; they do not
become guessed Auto/P/zero values. The busy-state label is **Last readback**.

The camera worker reads parameters at most once per periodic one-second tick
while ready, plus coalesced input/menu refresh requests. Polling skips startup,
exposure, processing, preview recovery and close. No camera/native-setting RPC
runs in drawing or UI input handlers. Binding queries are cached until a mode
change or explicit refresh; individual pressed-key resolution is read afresh.
Changed snapshots and their read duration are logged as `settings_readback`.

Settings contains actual read-only values for exposure/ISO/WB/focus/metering/flash.
**Native button assignments** jumps to named binding rows. **Refresh camera
readback** refreshes parameters and assignments when the camera is ready.

Assignment interpretation adapts the original GPL protocol:

- `ScalarInput.getKeyLogicCode(key, 1, mode)` for P/A/S/M categories;
- `Settings.getKeyFunction(int[])` for custom bindings/fallback where available;
- `getDialSetting`, `getDialExposureCompensation` and EV-dial status for dial
  interpretation; AF/MF-AEL lever status chooses the active button assignment;
- raw `L` logical and `C` custom codes accompany names. Unknown functions remain
  explicitly unknown; unassigned and unavailable are separate states. Unknown
  exposure modes do not silently query the P category.

In the capture screen, rotating dials or pressing supported custom controls shows
the resolved function in the readout hint **without executing that function**.
Physical mode notifications are consumed to avoid accidental launcher handoff;
the app reads the mode that firmware actually applies. It does not write a scene
mode to simulate the physical dial. Menu navigation and focused capture-button
activation retain their existing contextual priority. Shutter, AF, Cancel,
Clear caches and Exit keep their implemented behaviour.

Generic binding rows are queries, not claims that every listed button physically
exists on every body. Unavailable old-platform APIs are expected possible results.

## Icons and UI choice

The widget menu remains the default, reflecting the owner's report that both
simple renderers are smooth and maintainability should drive selection. The
Canvas comparison remains available in this development build.

`CameraIcon` draws original monochrome mode-dial, aperture, shutter/clock, ISO,
WB/sun, EV, AF-frame, settings, LUT, image and flash symbols. No Sony application
artwork is copied. Widget rows reuse their current icon; the Canvas candidate
uses cached Drawables. The same symbols appear in the compact readout. The
review area is fitted above the new 72-pixel readout strip.

## Camera checks for this stage

1. In the native UI, note mode, shutter, aperture, ISO, WB, EV and focus settings,
   plus dial swap/EV assignment and a few custom-button assignments. Start with
   fixed/manual values where possible so comparisons are unambiguous.
2. Launch Lite and wait for Ready. Compare the readout and Settings values with
   those native settings. Report `--`, wrong units, clipped text or incorrect
   icons. In Auto modes distinguish configured values from measured exposure.
3. Inspect **Native button assignments**. Rotate each available dial; press AEL,
   AF/MF and custom keys. Check the displayed function against the native setup.
   No exposure/focus/WB setting change is expected from those controls yet.
4. On a body with a physical PASM dial, change between still-photo P/A/S/M positions
   while idle. Check the reported mode and dial functions update. On 5R, verify
   the inherited mode; do not assume it has a physical mode dial.
5. Take **three shots in one launch**, waiting for Ready between shots. Record
   whether preview resumes, the next shutter fires, AF works and each photo is
   present/correctly graded in native playback. A half-press returns from review;
   a menu-closing half-press still needs release before a fresh capture gesture.
6. Check that presses during processing do not fire a surprise later shot. On a
   separate run request Exit during the second shot's processing; verify saved
   output and native shooting after cleanup. Check native settings after exit.
7. Repeat on A7 II. Send the written results and `LUTLITE/DIAG/TEST0.TXT`/`TEST1.TXT`
   where available. Performance tuning remains deferred; retaining a warm LUT
   cache may affect subsequent-shot timings but is not a promised speedup.

Host checks cover three sequential shots on both startup profiles, duplicate and
stale callbacks, modern preview acknowledgement, busy read/shutter suppression,
failed-store/rearm refusal, exact RAW callback generations and unlock options,
snapshot immutability/units/missing values, binding resolution and existing capture
ownership/restoration/cache/native-output invariants. Screens and firmware
behaviour still require the above camera checks.

## Next stage: changing settings

After validating this candidate's readbacks, wire the verified native assignments
to camera-worker-owned exposure/focus/WB editors. Preserve native unassigned
bindings, press-time hold/release ownership, physical dial priority, confirmed
readback, apply/cancel ordering and restoration on exit. Do not turn unknown
assignment codes into guessed default actions.
