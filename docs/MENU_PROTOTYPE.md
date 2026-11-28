# Settings menu and drawing comparison: 0.1.13-menu1

Current hierarchy and controls: [0.1.22 category settings](SETTINGS_MENU.md).

This records the initial comparison. [0.1.14-controls1](CONTROL_READBACK.md) extends
the menu with obtained settings, native binding rows and icons; its capture path
also supports successful-shot rearm. The original 20-row layout below is historical.

VersionCode **14**. This prototype supplies a configuration-menu shell and a
matched **Widgets / Canvas** comparison inside the existing capture Activity.
The owner reports that both renderers appear smooth with this simple menu.
Complete navigation/lifecycle acceptance and measured timing comparisons remain
open; the report does not identify the tested body or supply timing summaries.

## Owner feedback and implementation direction

The owner requests prioritizing implementation simplicity and extensibility,
given the similar perceived responsiveness. Recommended direction: plain Android
widgets for menus/editors, with small custom Drawables/Canvas views for camera
icons and spatial viewfinder overlays. This is a maintainability recommendation,
not a measured rendering-speed winner or a completed renderer migration.

Both renderers can share independently authored cached icon bitmaps or a small
Canvas-based icon Drawable. Widgets can place them beside text or in ImageViews;
the Canvas menu draws them at explicit coordinates. Artwork and rasterization cost
need not differ. Widgets add view/layout overhead but supply text/layout/scrolling
behaviour; a full Canvas menu must implement those behaviours as it expands.
Sony physical-key translation remains app-owned with either choice. Native-style
icons do not require a Sony menu API or copying Sony application assets.

Build verification passed: menu/input/timing tests (including dial pulses with no
key-up), existing capture/lifecycle/cache/display/native suites, API10/DEX035,
ARMv5/v7, JNI and release APK checks. Signing identity matches 0.1.12; colour-bar
diagnostic classes are absent. Artifact size **3,327,208 bytes**, SHA-256
`81b295cff1880a19cea975622dc402ea0e59e29ccfbc7fa249de296aaf74c206`.

## Controls and scope

- **MENU** or the **Settings** button opens the menu. MENU/Back closes it.
  A half-press also closes it, consuming that shutter gesture: release fully,
  then make a fresh press to focus/shoot. Full shutter while the menu is open
  is consumed, not a capture request.
- Up/down or supported Sony rotary events select rows; left/right moves five
  rows. Centre/Enter activates a row. On a touch body, tap a row to activate it.
- **UI renderer** switches Widgets/Canvas while retaining the selected row.
  The default is Widgets on each app launch. The choice is session-only.
- **Measure menu UI** enables optional bounded timings. Default is off. Close,
  stop measuring or switch renderer to emit one summary through the normal
  asynchronous journal. Switching while measuring starts a fresh segment for
  the new renderer; closing turns measurement off.
- **Clear caches** moved into the menu; its existing background implementation
  remains available after camera setup. **Exit to native camera** uses the
  existing deferred close/save/release flow, as does the capture screen's Exit.
  Selecting native playback specifically remains future work.
- The other rows are placeholders: LUT selection/import/live colour, save mode,
  exposure/ISO/WB, focus/magnifier, metering/flash, grids, assignments, review/
  gallery, remembered settings and log export. They report "not implemented yet"
  when activated. "Camera setting" means inherited, not newly queried/read back.
  No pretend option changes are applied or persisted.

The camera preview surface remains attached below an opaque menu overlay. No
second Activity is launched. Opening releases any held AF intent on the existing
camera worker; menu navigation does not read/write camera parameters or files.
Capture workers and stage notifications continue while the menu is open.
Pause/exit hides the menu and preserves existing deferred processing cleanup.

## Matched candidates

Both use the same 20 rows, five visible rows, pagination, input controller,
selection fill (`#444444`), black background, white 20-pixel labels and grey
16-pixel values. Shared header/footer surround the candidate area.

- **Widgets:** five reusable, shallow pairs of TextViews. Selection-only changes
  update the two row backgrounds; page changes update row text.
- **Canvas:** one View with cached Paint/font metrics and explicit text baselines.
  Selection-only invalidation covers the old/new rows; page changes invalidate
  the candidate area. Android/firmware may expand dirty regions.

This tests fixed settings rows, not a 100-item ListView, the original decorated
renderer, image APIs or a firmware menu implementation. The API audit found no
general firmware menu primitives. Those wider M0 comparisons and the final
renderer decision remain open; no speed winner is claimed.

## Camera test

1. Install `dist/PMCALutCameraLite-0.1.13-menu1.apk`. Start with NEX-5R, then A7 II.
   Wait for Ready. Open settings and check all four pages in both renderers:
   readable text, correct highlights, page boundaries, touch where supported.
2. Activate placeholder entries and verify the explanatory message. Return to
   capture with MENU and half-press. Verify no accidental shot/exit on key release,
   then take one shot with a fresh shutter gesture. Confirm saved-photo appearance
   and native shooting after Exit. Colour bars should never appear.
3. Compare responsiveness first with measurement **off**. Then enable measurement,
   start at the same row and repeat the same up/down/page sequence for each UI.
   Avoid activating cache clearing or Exit during a navigation sample.
4. Aim for 200 completed navigation draws per renderer/run, with three runs and
   alternating renderer order. The 256-sample cap is per segment; stop/restart
   measurement for the next run. Record model/firmware, display, APK, stage and
   physical-key versus touch input. Keep the same scene/exposure/card settings.
5. On separate launches, open the menu during actual LUT processing and repeat
   the sequence. The shared title shows the current stage; label these runs as
   processing rather than idle. Reopen the app for another capture (still one
   shot per launch). Stop/close to write summaries, then copy `LUTLITE/DIAG/`.

`menu_timing` records `renderer`, `reason`, `samples`, `coalesced`, `overflow`,
`pending`, and p50/p95/max triples for:

- `input_draw_ms`: input event uptime to completion of menu child drawing;
- `queue_ms`: input event uptime to dispatch into the menu controller;
- `draw_us`: elapsed time inside menu `dispatchDraw`, including child traversal.

Events merged before one draw are counted as `coalesced`; latency refers to the
latest event represented by that draw. Samples beyond 256 are counted as overflow.
An event pending when closing/switching/stopping is flagged, not presented as
drawn. Shared stage redraws without a pending input do not add navigation samples.
Renderer switches and first-open construction are not timed as navigation.
Draw timing excludes layout and does not measure physical display visibility.
The numbers are software proxies; written observations remain valuable, and an
external high-frame-rate recording is optional for actual input-to-visible timing.
Compare measurement on/off to check its overhead.

Host tests cover pagination/selection, placeholder non-mutation, Sony/Android key
translation, held-input suppression across menu closure, fresh shooting-key
pass-through, coalesced timings and bounded storage. Existing capture/session/
cache/display/native tests remain required. They do not validate camera screens.
