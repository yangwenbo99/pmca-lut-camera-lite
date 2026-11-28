# 5R follow-up and exposure feedback — 0.1.25-controls4

VersionCode **26**. Owner reports A7 II behaviour is generally good and control
latency is improved/acceptable. This follow-up adds adjustment highlighting and
effective Auto ISO display, and addresses the mode/ISO interaction identified in
`external/5r/TEST0.TXT`. Camera acceptance of this candidate is pending.

## 5R M → P: evidence and correction

This is different from the previously reproduced stale mode notification bug:

- Lines 7–35 show M working with fixed ISO 100.
- Lines 38–40 show selecting ISO 0 (Auto), followed immediately by P readback.
- Lines 71–74, 88–91 and 134–137 show mode M internally, but scene P by the end
  of selection. The controller then logs `requested=manual-exposure
  actual=program-auto` and incorrectly reports success.
- Lines 86–87 show a 7.8-second unsuccessful shutter restoration walk while
  the camera is already in P. This is a separate source of the mode-editor delay.

The [Sony NEX-5R handbook](https://www.sony.com/electronics/support/res/manuals/4437/44370081M.pdf)
states that entering M changes Auto ISO to ISO 100. The controller previously
reapplied the session's Auto ISO after writing M, undoing this native conversion.

The controller now respects an observed native Auto→fixed ISO conversion when
entering M, excludes Auto from M choices after observing the limitation, and
verifies that the final scene still matches the requested mode. On a session
which starts in M and has not yet observed this restriction, an Auto ISO request
which changes the mode is rejected and the previous fixed ISO/M restored once.
Modern bodies which retain Auto ISO in M keep it. No ISO value or model capability
is guessed or persisted; the conversion uses the camera's own readback.

## Readout feedback

- An adjusted shutter/aperture/ISO/EV entry is highlighted yellow for 1.2 seconds
  after the latest movement. Program shift highlights shutter and aperture.
  The target comes from the resolved native assignment or capability-based legacy
  dial fallback, including swapped dials. Highlighting precedes the adjustment RPC;
  capture/busy state clears it.
- `CameraEx.AutoISOSensitivityListener.onChanged(int, CameraEx)` supplies the
  effective ISO. Auto mode displays **ISO A 640**, for example, while the setting
  remains Auto. Fixed ISO remains **ISO 200**. Missing/invalid measurements show
  **ISO Auto**, never an invented effective value. Callbacks update the UI snapshot
  without another camera read; changing the ISO setting clears the old measurement.

## Flexible spot and C1

Current guaranteed entry point: **MENU → Capture & focus → AF point**. Directional
keys move the staged point, OK applies it, MENU cancels. **Focus area** selects
the camera-advertised area mode; **Focus magnifier** is the menu path to MF assist.

The supplied log starts mid-session and contains no identifiable C1 press. Its assignment
snapshot reports modern Custom 1 as unavailable. It does show native MF/DMF
magnification running later (lines 162–178), so the magnifier itself is functional.
The physical key code and contextual assignment remain unconfirmed.

This candidate adds the native custom **Focus Settings** assignment (value 61):
MF/DMF opens magnification; AF opens point adjustment. It only applies when the
camera actually reports that assignment. Up to 32 otherwise-unhandled first
key-downs are now logged with Android key/scan codes, to identify a legacy softkey
without hardcoding an unobserved C1 mapping.

For a remaining C1 failure, launch freshly, press it in MF and AF, then retain
both `LUTLITE/DIAG/TEST0.TXT` and `TEST1.TXT`.

## A7 II JPEG receipt message

`Invalid JPEG receipt path` comes from the optional post-store file check, after
the native save call returned. It does not trigger a repeated save or stop rearm.
The parser currently expects a directory and a basename ending in `.JPG`; null,
embedded separators, or a different filename format trigger that message.

The later `external/a7ii/TEST0.TXT` establishes the format: directory
`DCIM/100MSDCF/`, filename `_DSC8045` (then `_DSC8046` through `_DSC8049`), without
an extension. A source correction now appends `.JPG` to valid eight-character DCF
basenames in this JPEG-only pipeline, retaining DCIM containment and file checks.
Regression tests cover the exact reported format. This correction is included in
[0.1.26-fn](FN_MENU.md), following the previously delivered 0.1.25 APK.

The same A7 II log resolves C1 as Focus hold (custom function 60). Its native
press/release implementation already exists; a C1-specific regression now also
checks repeats and release after opening a menu. There is no identifiable C1 press
in that log, but the owner's subsequent camera retest confirms it works. The
approved Fn/point-size workflow and applied-hold visual hint are described in
[0.1.26-fn](FN_MENU.md).

## Host coverage

Regression fixtures model 5R M/Auto coercion, Auto-induced M→P rollback/recovery,
original P/Auto restoration and modern M/Auto support. Controller/session tests
exercise highlight routing, effective Auto ISO callbacks, fixed-ISO isolation,
and native Focus Settings dispatch in MF/AF. Existing capture/cache/processing
and release packaging checks remain required.
