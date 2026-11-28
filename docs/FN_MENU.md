# Native-configured Fn and focus feedback — 0.1.26-fn

VersionCode **27**. Includes the tested A7 II extensionless JPEG receipt fix from
[the follow-up investigation](CONTROLS4.md). Device verification of this candidate
is pending; the owner has confirmed the existing A7 II focus-hold operation.

Follow-up: the owner reports the other A7 II features working, but distracting Wide
AF frames and confusing spot position. [0.1.27-focus1](FOCUS1.md) changes position
editing to native preview/readback with cancel restoration and fixes its overlay.
[0.1.28-fn2](FN_FALLBACK.md) also rejects wholly unrecognized/empty native slot arrays
and shows valid six-slot native layouts as one row.

## Fn grid

- Fn opens a two-row, six-column grid over live view. The camera worker reads
  `Settings.getCustomLauncherAssign()` on entry. Valid nonempty arrays retain all
  positions, including duplicates, unknowns and empty slots. Longer arrays are
  paged in groups of twelve; arrows and rotary move selection across pages.
- Slot order follows the returned array, row-major. Actual firmware slot order
  must be compared with the A7 II's configured menu. Logs record `fn_slots native`
  and the complete function-code array for that comparison.
- An absent/failed/empty API uses an app layout, logged as `fn_slots fallback`:
  Drive, Flash, Focus mode, Focus area, ISO, Metering / WB, EV, Flash compensation,
  DRO/HDR, Creative style, Picture effect.
- Implemented and advertised controls show current values and open the existing
  editors. Known unimplemented entries retain their labels and are greyed out.
  Unknown/unassigned entries remain empty. A body-owned mode dial or marked EV
  dial disables the corresponding software editor.
- Arrows select geometrically; rotary selects adjacent slots; OK edits. Applying
  or cancelling a child returns to the same Fn slot with refreshed values.
  Back closes the grid. MENU from the grid opens full Settings; MENU/Back within
  an editor cancels it. Half-press dismisses the entire panel and consumes that
  shutter gesture until release. Held native-function releases still reach their
  original owner. Dismissed generations cannot reopen a grid.
- The layout and native settings are read from the camera each session. No native
  assignments, sizes or focus positions are saved to SD app preferences.

## Flexible spot

**Fn → Focus area → Flexible spot** enters positioning directly. The same applies
to the full Settings Focus area editor. Focus mode remains a separate control.

- Direction keys move the staged point; rotary cycles only camera-advertised sizes.
- S/M/L are UI labels; native `small`, `midium` (firmware spelling), and `large`
  values are preserved. Without the size API, point movement works with fixed size.
  Area variants with an embedded size keep that variant rather than becoming the
  generic flexible-spot mode.
- OK commits area, point and size with readback. Back cancels staged edits. A failed
  confirmation attempts to restore the immediately preceding camera setting and
  keeps the editor open. Session exit restores the entry-time native point/area/size.
- The yellow marker maps to the full fitted preview bounds, including the display's
  pixel aspect correction. Its S/M/L outline is a size cue, not a claim of the
  firmware AF sensor's exact coverage. Actual alignment needs a camera check.

## Focus hold and receipt

A yellow **HOLD** badge appears beneath the focus icon after native `startFocusHold`
returns successfully, and clears after the corresponding native release. If release
must wait for capture processing, the badge stays on until the release is applied.
It is separate from AF-acquired feedback. Native state is also released on teardown.

A7 II receipts such as `DCIM/100MSDCF/` + `_DSC8045` now resolve to `_DSC8045.JPG`.
DCF basename validation, DCIM containment and JPEG checks are retained.

## Verification

Host regressions cover native/fallback slot selection, separate function namespaces,
disabled/empty slots, immutable assignment input, direct area→point transition,
size vs direction routing, staging/cancellation, rejected size rollback, retained Fn
selection, stale callbacks, shutter blocking, absent size APIs and exit restoration.
Hold tests cover refused start, C1 repeats, menu release, deferred release during
RAW processing and teardown. Full release checks include existing capture, cache,
numeric-ARGB processing, package identity, signing and source manifests.

On A7 II, compare Fn slots against the native menu; try S/M/L with an off-centre
point, cancel and confirm; check C1 HOLD on/off and JPEG confirmation. On 5R, verify
fallback layout and point editing with whichever sizes its firmware advertises.
Retain `LUTLITE/DIAG/TEST0.TXT` and `TEST1.TXT` if layout or size behaviour differs.

## Interface provenance

Public declarations, not Sony application implementation or artwork:

- [Settings](https://github.com/ma1co/OpenMemories-Framework/blob/master/stubs/src/main/jasmin/com/sony/scalar/sysutil/didep/Settings.j)
- [CustomLauncherFunction](https://github.com/ma1co/OpenMemories-Framework/blob/master/stubs/src/main/jasmin/com/sony/scalar/sysutil/didep/Settings%24CustomLauncherFunction.j)
- [ParametersModifier](https://github.com/ma1co/OpenMemories-Framework/blob/master/stubs/src/main/jasmin/com/sony/scalar/hardware/CameraEx%24ParametersModifier.j)
