# Category settings: 0.1.22-menu2

Current camera-setting editors and additional capture/focus entries are documented
in [0.1.23 shooting controls](SHOOTING_CONTROLS.md). The read-only restrictions below
describe the preceding category-menu candidate.

VersionCode **23**. Both Widgets (default) and Canvas use the same menu tree,
five-row pages, row selection and actions. Entry IDs are independent of visible
row positions. All existing settings/readbacks remain reachable.

## Structure

- **Exit app** — first root entry.
- **Capture & focus** — mode, shutter/aperture/EV, ISO, WB, focus, MF assistance,
  metering/flash, refresh readback.
- **LUT & output** — LUT selection/import, live colour, save mode, review/gallery.
- **Display** — capture text size, grid/display, display geometry.
- **Native controls** — button-assignment submenu, dial preferences, refresh readback.
- **Tools** — clear caches, UI renderer, menu timings, log export, other app preferences.

Native settings/bindings are read-only pending camera verification. Unimplemented
entries still say so. Categories do not enable their planned editors.

**Display → Capture text size** opens 80%, 100%, 120%, and 140%, highlighting the
applied value and marking it **Current**. OK/tap confirms, applies and saves via [APP.CFG](APP_CONFIG.md), then
returns to Display. Moving the highlight has no effect on capture text or SD.
Back cancels. Loading/saving blocks confirmation; a failed save can be retried by
confirming the same size. Text size only affects the capture overlay.

## Navigation

- Wheel/dial or up/down selects rows at every level. Left/right moves five rows.
- OK/centre/Enter or a tap opens a category/submenu or activates its selected entry.
- MENU, Android Back or the footer returns one level, retaining the parent selection.
  At root it returns to capture. Holding MENU/Back does not pop multiple levels.
- Half-press closes all settings and consumes the
  rest of that shutter gesture. Release fully before a new focus/shoot press.
- Reopening settings starts at root. Session-only category cursors and renderer
  choice are retained; the size picker always starts at the applied value.

## Rotary handling and diagnosis

Sony wheel (522/523), dial 1 (525/526), dial 2 (528/529), dial 3 (635/634), and
ring (648/649) use the same navigation path. Physical scan code takes precedence
over logical key code. DOWN pulses, including repeated DOWN without UP, move one
row; UP is consumed without another movement. Android MULTIPLE events move their
reported repeat count (at least one, bounded by the current list length). No dial
held-state is latched. Outside menus these events retain their prior routing.

The preceding version already recognized these codes on DOWN. No failing camera
event trace is available, so the owner's rotary failure is **not yet diagnosed**.
This candidate adds scan precedence and MULTIPLE handling; neither is claimed as
the confirmed camera-specific cause. The first 48 key events per menu opening
are written asynchronously as `menu_input key=... scan=... action=... repeat=...`
in `LUTLITE/DIAG/TEST0.TXT`. Physical mode notifications still reach readback inspection.

## Verification

Release build, host suites, API10/DEX035/ARMv5/v7/JNI checks, source/APK identity
and signing continuity passed. Artifact: `dist/PMCALutCameraLite-0.1.22-menu2.apk`,
**3,346,333 bytes**, SHA-256
`4a110ca9e1f1ed55d17d3726401b846ae85061417c0fe3925e053777bb2ec798`.

Host tests exercise every old entry's reachability, parent-selection restoration,
picker cancellation/selection/retry/loading states, pagination, renderer-independent
selection, all rotary code pairs in scan/key fields, pulse/repeat/MULTIPLE routing,
MENU/Back repeat suppression, shutter isolation and fresh shooting-key pass-through.
The release build compiles both Android renderers; hardware behaviour requires
the following camera checks:

1. Open MENU and turn each available wheel/dial both ways. Check root, a category,
   assignments across page boundaries, and the text-size picker.
2. Select sizes several times, waiting for each save; cancel a different highlighted
   size and confirm it was not applied. Restart and verify the last confirmed size.
3. Check footer/Back/MENU parent selection, root MENU close, and half-press close from the
   picker. Release fully and take a fresh shot.
4. Switch renderer under Tools and repeat navigation/touch checks. If rotary still
   fails, reopen MENU, turn it a few clicks before other inputs, and provide the
   `LUTLITE/DIAG/` logs plus camera model and which physical dial was used.
