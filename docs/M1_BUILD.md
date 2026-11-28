# M1 build and camera test

**Current primary release: 0.1.43-gallery-embedded (versionCode 44).** The Sony preview variant remains an optional comparison build.
See [gallery build modes, controls and device comparison](GALLERY_TRIALS.md).
They include the following feature baseline.

Feature baseline: **0.1.36-buttons** (versionCode 37), adding [button-padding fixes](READABLE.md#button-padding-fix--0136-buttons) after [original-JPEG/RAW companion toggles](OUTPUT_MODES.md), [readable widgets, independent scales and EVF alignment](READABLE.md), [preview browsing/selection and image-quality changes](PREVIEW2.md), [SD LUT selection, sample preview and cache controls](LUT_LIBRARY.md), [aspect-dependent live-view overlay alignment](LIVEVIEW_BOUNDS.md), [focus-area alias corrections and Zone diagnostics](FOCUS2.md), [Fn fallback and six-slot layout corrections](FN_FALLBACK.md), [Wide AF and spot-position corrections](FOCUS1.md), [native-configured Fn, flexible-spot size and HOLD feedback](FN_MENU.md), [5R M/ISO correction and exposure feedback](CONTROLS4.md), [control/overlay/resume fixes](CONTROLS3.md) to [native shooting controls](SHOOTING_CONTROLS.md), [category settings](SETTINGS_MENU.md) and using [central app preferences
and SD-persisted text sizing](APP_CONFIG.md) alongside [screen-profile
identification and icon aspect correction](SCREEN_GEOMETRY.md) to [compact transparent
text overlays and an API/aspect-selected icon rail](CAPTURE_LAYOUT.md), building on [repeat shooting,
read-only settings/native assignments and icons](CONTROL_READBACK.md) and the
[menu prototype](MENU_PROTOTYPE.md). MENU opens settings; use Exit for native-camera
return. Editors and native-assigned actions are enabled; device verification is
pending. The numeric-ARGB thumbnail path remains; colour bars remain removed.
Historical results below retain their versions; current-build camera checks are pending.

Latest owner evidence on **0.1.11-review1**: no photo review on 5R (accepted as a
compromise), photo review on A7 II, and A7 II processing still takes only a few
seconds. This is a written observation, not a new measured stage breakdown.
The owner requested deferring the 5R performance investigation and moving forward.

## Build

From the repository root:

```sh
bash build.sh --release
```

Uses the repository-local JDK17, Android SDK36 and NDK r16b, overridable through
`JAVA_HOME`, `ANDROID_SDK`, `ANDROID_NDK`. Requires the existing `out/test.keystore`
and pinned MAP6/MAP24R1 dependencies from the root bootstrap script. It never replaces the
signing key or clears `out/`. Default output: `dist/PMCALutCameraLite-0.1.43-gallery-embedded.apk`, checksum
and JSON build/source report. Both invocations produce a non-debuggable test APK.

The independent app is `org.paulyang.pmcalutlite`, labelled **PMCA LUT Camera Lite**.
It can coexist with Capture Test and the original LUT Camera. This is a local
development-key build, not a public release.

## M1 functionality

- English menus, side state icons and bottom exposure values; original-colour live view.
- Sequential selected-LUT shots (default slay Neon) in one launch, rearming after successful
  store/cleanup and preview recovery. Inherit exposure, size and JPEG quality;
  prepare single-shot JPEG and restore changed capture settings on close.
- Physical half/full shutter and AF; MENU opens Settings with Exit app first.
  Clear caches is in Settings. MENU/Back closes the menu; a menu-closing
  half-press is consumed until release so it cannot accidentally take a shot.
- Real processing stage/elapsed-time feedback; static graded thumbnail up to
  640×480, fitted to display aspect when the firmware reports it. The native path hands
  numeric ARGB colours to Java for bitmap creation and draws into an explicit
  Canvas rectangle. The accepted 5R no-review limitation is described above.
- Camera command and processing workers are separate; close waits for exposed
  RAW processing/store to finish. Late results cannot display after close.
- Parameter readbacks and native assignment interpretation run on the camera
  worker while ready. The compact icon readout and menu display obtained values;
  controls inspection does not apply exposure/focus/WB changes. Missing values
  and unavailable assignments remain explicit. See the controls test above.
- Logs: SD `LUTLITE/DIAG/TEST0.TXT` and `TEST1.TXT`, bounded, asynchronously written
  and closed between events.
- Sony API 0/1 uses plain Android widgets and firmware-managed graphics, as in
  Capture Test: no DisplayManager, framebuffer-format override, graphics-output
  override or display listener. It opens after the current surface is available,
  performs native preflight, map/LUT preparation, capture settings and RAW
  registration, then Ready. Automatic preview starts during open without
  requiring a replayed event. Review uses the firmware's existing display
  precision and Android pixel geometry; this path does not query Sony physical
  aspect correction. Full-resolution JPEG grading is independent of that display.
  Newer/unknown APIs initialize graphics, then load map/LUT before acquiring the
  camera, retaining the successful A7 II 0.1.6 order. They open with automatic
  preview disabled, attach the preview
  listener, apply capture settings and explicitly request preview. That path waits
  for `PreviewStartListener` and returns to the camera event loop before registering
  RAW. Missing acknowledgement after 10 seconds closes setup; duplicate/late
  callbacks do not register twice or restart a closing session.
- Legacy APIs retain Capture Test's explicit inherit/media options and partial
  settings writes. Newer/unknown APIs retain the original app's inherit/media
  defaults and read/modify/write a complete parameter snapshot, including restore.
- Shutter/AF requests received before Ready are logged as `input_ignored` and
  discarded before queuing. An early half-release does not cancel AF during setup.
  Releases received during an actual pending capture still update focus intent
  without interrupting that capture.

Map selection uses the original GPL `CaptureMemoryMap`: exact platform/pixel
matching and revision ordering, preferring suitable firmware tables. Bundled
fallbacks are MAP6 (`unknown/16`, NEX-5R) and MAP24R1 (`ILDCSC_MUSASHI8Gb/24`, A7 II).
Map data is installed with the native libraries, avoiding private-cache writes.
Resolve the installed file's canonical path inside Android before adding Sony's
`/android` prefix; an unresolved library alias is not an equivalent AV path.
The bundled LUT is extracted to SD `LUTLITE/CACHE/SLNEON.CUB`, verified by SHA-256 and
reused. User sources stay in `LUTLITE/LUTS/`; failed bundled extraction removes its
partial file. Diagnostics include selected map,
LUT path/free space and the startup stage on failure.

The existing native compiled-LUT loader uses `LUTLITE/CACHE/XXXXXXXX.BIN` and
the source SHA-256. Valid binaries skip text parsing. Missing, stale, corrupt or
incompatible binaries rebuild from the source text LUT; cache-write failure
leaves the parsed in-memory LUT available. Publication uses `XXXXXXXX.TMP` and
rename. The log reports `cache=hit`, `rebuilt` or `write_failed` in `lut_prepared`.
Clear caches removes the contents of Lite's SD cache and Android private cache,
including partial files, on a background thread. Deletion is serialized with
extraction/compilation; the menu action becomes available when camera setup is allowed
or after setup failure. It does not invalidate the current in-memory LUT; the next
launch recreates the disk caches. Completion or failure is shown in a toast and
recorded in the journal.

LUT selection, sample previews, cache-all and native settings editors are available.
Live-colour approximation and gallery remain later milestones. Store confirmation
uses the existing receipt checks where supported; uncertain outcomes are not retried.

## Device acceptance (pending)

1. Exit any shooting app and bring the development connector forward before
   installing with ADB, or install the APK through PMCA.
2. Retest NEX-5R with 0.1.33-preview2, keeping the settings and scene from the currently
   working Capture Test 0.4 LUT ON run. First confirm ordinary
   native shooting works. Open Lite and wait for **Ready**. Expected log order:
   `startup_profile ... graphics=plain_android order=camera_lut_raw`,
   `display_mode plain_android sony_graphics=false`, `open_return`,
   `device_memory_api`, `lut_prepared`, `assets_ready camera_open=true`,
   `raw_registered`, `ready`, `ui_status stage=Ready`.
   There should be no Sony `display_open_begin` or `display_open_done` on this path.
   A7 II uses `order=display_lut_camera_raw`, retains its 0.1.6 open/options/parameter
   contract, and still needs a regression capture on this APK.
3. Half-press/full-press to shoot. Check that stage text and elapsed time remain
   responsive. A7 II should show a thumbnail; the 5R no-review compromise is accepted.
   Wait for Ready and take two more shots in the same launch. Check each output.
   A failed/canceled capture or failed rearm requires Exit/reopen in this candidate.
4. Select Exit; verify the full-size photo in native playback and that native
   shooting works. Record output appearance/dimensions separately from UI tests.
5. Check centre/directional keys report native assignments without taking a shot.
   Check MENU then centre activates Exit app on the first menu opening.
6. Check Exit/pause during opening, AF, before exposure and during processing.
   Confirm that exposed RAW is allowed to finish and the camera settings restore.
7. Follow the readback/binding/icon checks linked above and send `LUTLITE/DIAG/`
   plus APK identity. LUT-processing optimization remains deferred.
8. Relaunch: `lut_prepared` should report `cache=hit` and zero text-parse time.
   Select Settings → Clear caches; verify the cache directories are empty, then relaunch and
   check `cache=rebuilt`. Photos and `LUTLITE/DIAG/` should remain present.
9. On a separate launch, briefly press/release during startup. Expect
   `input_ignored` before Ready and normal AF/capture on a new press after Ready.
   Early input must not consume the session's one capture attempt.

If the 5R exposure remains pending, request Exit and wait for cleanup.
For the next comparison use the preserved `dist/SonyCaptureTest-0.4.apk`, **LUT
ON**, with the same native settings/flash state and scene. Pair its `CAPTEST/`
journal with Lite's `LUTLITE/DIAG/` journal. This distinguishes a Lite integration
difference from a condition also affecting the prototype; it is not evidence
already collected. The successful 0.1.0 log did not record flash state.

Record camera tests and real-photo results here after they happen. A successful
host build does not complete the M1 device acceptance gate or M0 UI comparison.

## First device reports — 0.1.0-m1, 2026-11-27

- A7 II: owner reported the explicit `unknown/16MP` setup restriction. It rejected
  the camera before selecting an A7 II map; this was an application restriction.
- NEX-5R 1.03/platform 1.1: local `external/5r/LUTLITE/DIAG/TEST0.TXT`
  contains three sessions. `ef44be99…` and `0a04bc39…` failed with ENOSPC during
  LUT preparation, before `device_memory_api`. At that point the only explicit
  application file write was the 437,636-byte LUT extraction to private cache.
  This strongly supports internal-cache exhaustion; the log has no stack trace
  or filesystem-space measurement proving the exact failing syscall.
- Session `6e4f1deb…` reached Ready and processed a physical shutter request:
  RAW development 457 ms, LUT 8,234 ms, graded store call 530 ms; request to store
  return 9.55 s. Output buffer was 4912×3264. Save returned and UI reached Complete.
  File contents, thumbnail appearance, post-capture exit and native shutter recovery
  are not established by this log. LUT computation dominates this recorded shot;
  it is not a matched M0 UI benchmark.

## Follow-up reports — 0.1.1-m1, 2026-11-27

- A7 II 4.01/platform 2.10: `external/a7ii/LUTLITE/DIAG/TEST0.TXT`, session
  `a206eb30…`, successfully selects bundled MAP24R1 and loads the LUT from SD.
  It changes storage format to JPEG, then fails with
  `RuntimeException: setShutterSequenceCallbackMode failed`; restoration to RAW+JPEG
  and camera release complete. The log cannot distinguish the first from the second
  callback-registration call. Owner reports no viewfinder appeared.
- Source comparison: Lite omitted `Camera.startPreview()` and registered RAW
  immediately. The original GPL app starts preview and waits for the firmware
   callback first. 0.1.2-m1 added explicit preview startup but retained automatic
   preview during open, so it did not reproduce the original ordering completely
   (see the next report). The A7 II RAW-registration failure remains unconfirmed
   as fixed.
  Callback options remain those of the working Capture Test 0.4 baseline.
- NEX-5R: owner reports a stall at Preparing capture, black screen after waiting,
  live view without UI after a keypress, and an eventual app crash. The available
  5R file still contains only 0.1.0-m1 sessions; there is no log or crash trace for
  this new failure yet. Its cause is unresolved.
- 0.1.2-m1 records begin/end around settings, sequence open, both registrations and
  unlocks, with distinct UI stages. Activity logs window focus, surface destruction,
  stop/destroy and a one-time UI heartbeat after ten seconds in a timed stage.
  These distinguish a worker stuck in a camera call from paused/stopped UI in the
  next log; they do not establish that a native hang or crash has been fixed.

## Preview timeout — 0.1.2-m1, 2026-11-27

- Owner reports `No preview-start callback after 10 seconds` on both bodies.
  A7 II sessions `bcf20d31…` and `761fc5db…` in the same local log confirm two
  attempts: `startPreview()` returns in 4 and 6 ms, respectively; no preview-start
  event is recorded before the ten-second timeout. Settings restore and camera
  release complete. RAW sequence registration is never attempted in these runs.
- Source error: 0.1.2-m1 still passed `OpenOptions.setPreview(true)`. The original
  GPL app passes `false`, explicitly noting that preview's initial notification
  can otherwise be lost during `open()`, before a listener can be installed.
  Calling `startPreview()` again on an already-running preview need not replay it.
- 0.1.3-m1 changes the open option to `false`, retaining inherited settings and
  target media. The subsequent listener/start/callback/registration sequence is
  unchanged. No timeout extension or proceed-without-callback fallback is added.
  The logs are consistent with the missed-event explanation but do not record
  the event inside `open()`; device validation of this correction is pending.
- The previous host stub incorrectly ignored `OpenOptions.setPreview(true)` and
  generated a callback on every `startPreview()`. It now models auto-start during
  open and idempotent preview start. The new test fails against 0.1.2's coordinator
  and passes after the open-option correction.

## Subsequent owner report — 0.1.3-m1

- A7 II: stalled with Preparing LUT displayed, returned to the native camera,
  then showed a black screen when the owner opened application selection.
  Battery removal was required to recover. A later launch reported the earlier
  shutter-sequence error again. The subsequently supplied logs locate the
  registration failure below; they do not establish which run produced the
  camera-wide black screen.
- NEX-5R: UI disappeared again; owner subsequently reported an app crash.
- These are owner-observed failures, not successful device acceptance. Both local
  files have now been updated through 0.1.3-m1. The displayed stage alone does not
  identify the blocking/crashing call, and the return to the native camera does
  not establish successful resource release.
- Source review confirms that startup and cleanup share the camera worker; a
  blocked startup call also delays queued close. Lite additionally changes Sony
  graphics precision during setup, unlike Capture Test 0.4, and its Activity
  closes on pause without reopening a closed session on resume. These are code
  facts to compare against the new lifecycle logs, not established causes of the
  reported camera-wide black screen or crashes.

### Supplied 0.1.3 logs

- A7 II `150898c5…` (`external/a7ii/LUTLITE/DIAG/TEST0.TXT`, lines 135–189):
  LUT preparation completes in 1,680 ms. `startPreview()` itself takes 29,977 ms;
  its callback then arrives. Sequence open succeeds, but the first registration
  (`default_register_begin options=null`) throws
  `setShutterSequenceCallbackMode failed`. There is no `default_register_done`
  or `map_register_begin`. Settings restoration and release both return.
  The UI heartbeat for Starting live view is recorded only after approximately
  thirty seconds; it does not demonstrate a responsive UI during the native call.
- A7 II `bdbb2f84…` (lines 190–243): LUT preparation completes in 1,788 ms;
  `startPreview()` returns in 38 ms and the callback arrives. The same first
  registration fails, again before the memory map is submitted. Settings restore
  and release return. Thus the registration error also occurs without the long
  preview-start delay. Neither session contains a shutter request or crash trace.
  The lower monotonic timestamp of the second session indicates a different
  uptime timeline; no boot identifier is recorded to correlate the battery event.
- The original app uses an explicit options object with
  `AUTO_RELEASE_LOCK_ENABLED=true` for this first registration. Lite passes null.
  This is a concrete difference at the failing operation; the log alone does not
  prove that changing the option resolves it or the separate black-screen report.
- NEX-5R `36cf4672…` (`external/5r/LUTLITE/DIAG/TEST0.TXT`, lines 204–261):
  LUT preparation completes in 4,642 ms, preview start returns in 136 ms and its
  callback arrives. Both registrations and unlocks return; the camera worker logs
  Ready 7,458 ms after session start. The log ends there, without key, pause,
  release or exception records. Ready is a worker event, not confirmation that
  the UI displayed it. The missing UI and subsequent crash remain unexplained.
- Both newly supplied 5R 0.1.1 sessions likewise reach Ready and end there.
  The evidence therefore does not support a persistent LUT-loading stall in
  these recorded runs. Android system logs/ANR traces or a crash report are still
  needed to distinguish main-thread blockage, graphics output loss and process
  termination; the app journal cannot determine the crash mechanism.

## Targeted startup correction — 0.1.4-m1

- First RAW registration now passes explicit options with
  `AUTO_RELEASE_LOCK_ENABLED=true`, as in the original GPL app. This targets the
  exact null-options call rejected in the A7 II logs. The configured second
  registration retains the Capture Test software-trigger settings (one record,
  automatic release lock false, interim preview true). The subsequent A7 II test
  below confirms that explicit defaults do not resolve the failure.
- Graphics/display acquisition, callbacks, graphics output and precision release
  are owned by the UI thread through `DisplaySession`. Display setup completes
  before LUT preparation is queued. Map/LUT preparation completes before camera
  acquisition; the UI checks the current surface again before opening. Surface
  recreation during display/asset preparation therefore does not close a camera
  session that has not yet been opened.
- Display callbacks restore graphics output on the UI thread and ignore events
  from released display instances. Pause/close releases graphics ownership.
  Like the original app, the page requests `FLAG_KEEP_SCREEN_ON`. A paused, closed
  session resumed later finishes after release instead of leaving a closed capture
  page active; it does not reopen the camera automatically.
- `ui_status` logs UI-thread application of each stage, separately from worker
  stage events. This is not a guarantee that the firmware displayed the pixels.
- These changes address concrete initialization/thread/lifecycle differences.
  The 5R crash and A7 II camera-wide black screen have no system crash trace, so
  this build is a candidate correction, not a claim that those failures are fixed.
  Camera RPCs still run on the camera worker and process-isolation/fresh-JNI
  handling remains different from the original app.

## A7 II follow-up — 0.1.4-m1, 2026-11-27

- Source: `external/a7ii/LUTLITE/DIAG/TEST0.TXT`, lines 244–308, session
  `68166ab1-3061-44cc-91fe-735559c47c74`, ILCE-7M2 4.01/platform 2.10.
- UI-thread display initialization and asset preparation finish before camera
  acquisition. Preview start returns in 22 ms and its callback arrives. Sequence
  open returns, but the first registration with explicit
  `AUTO_RELEASE_LOCK_ENABLED=true` still throws
  `RuntimeException: setShutterSequenceCallbackMode failed`.
- `default_register_begin` is at 745618 ms; cleanup begins at 745635 ms.
  Neither `default_register_done` nor `map_register_begin` occurs. This failure
  precedes submission of Lite's memory map, the configured second registration,
  shutter triggering, development and grading. Null options are not a sufficient
  explanation: the first registration fails with both null and explicit options.
- Settings restoration and camera release return; display closes on `main` and
  the UI applies Error. MENU subsequently exits through pause/stop/destroy.
  These establish this run's cleanup path, not recovery from the separately
  reported camera-wide black screen. No capture occurs in this session.
- Comparison with the original GPL app leaves untested differences: camera RPCs
  on a worker rather than UI thread, explicit inherit/target-media open options,
  partial rather than full parameter writes, and process reuse. Lite records only
  a small initial parameter subset; it does not record the complete state at the
  failing registration. None of these differences is an established cause.
- The first-registration host test checks arguments supplied by Lite; its mock
  rejection of null options is not evidence of a firmware requirement. Host
  passes do not demonstrate that this device failure is fixed.
- `/opt/android-sdk/platform-tools/adb` is available, but `adb devices -l` lists
  no devices. The supplied directory contains the app journal and cached LUT,
  without a system crash/service log. Next collect existing Android/Sony service
  logs before requesting another reproduction of the camera-wide lockup. Root
  cause and a verified correction remain open; no new runtime change follows
  from this journal alone.

## NEX-5R follow-up and API-specific startup — 0.1.5-m1

- The new 0.1.4 log (`external/5r/LUTLITE/DIAG/TEST0.TXT`, lines 262–379,
  session `e005768d-91ac-4890-8333-2087cc69778f`) reaches both worker and UI Ready.
  The full-press request returns; autofocus succeeds. There is no shutter-success
  or RAW callback. After about 50 seconds MENU requests cancellation, shutter
  status 1 arrives, settings restore, release returns and the Activity exits.
  This is a pending exposure, not a LUT-processing or binary-cache failure.
- Comparison with Capture Test 0.4 confirms that Lite changed automatic preview
  during open into explicit start/callback gating, and changed the first null
  registration into explicit automatic-release-lock options. The prototype's
  successful hardware result did not validate these substitutions. Neither log
  identifies which difference causes the pending exposure. The initial suggestion
  that half-release cancels AF during a pending shot was a source-reading error:
  both implementations already guard that call; no AF change was made.
- Per the owner's direction, startup now branches on the Sony platform's second
  component (`hardware.API[.revision]`), not Android SDK or camera model. API 0/1
  uses the prototype's automatic-preview/null-default sequence; API 2+ and unknown
  values retain explicit preview/default options. `1.1` selects legacy; `2.10`
  selects explicit. The 0/1 grouping follows the repository's existing legacy API
  classification, but successful capture evidence is only for the 5R prototype.
  This is an integration correction awaiting hardware testing, not proof of a
  universal firmware requirement. Both paths keep the software shutter and the
  mapped registration's existing one-record/auto-lock-false/interim-review options.
- The native memory-symbol preflight now runs after camera open, matching the
  prototype. Text/binary LUT preparation remains before camera acquisition.
  UI-owned graphics and separate processing remain Lite integration differences.
- Binary caching reuses the original GPL native loader; its format checks include
  source digest, version, length, CRC and grid/axis bounds. The current compiled
  LUT is approximately 197 KB for the 25-cube grid. Startup previously spent
  3,406.64 ms parsing text in this 5R session; device cache-hit timing is pending.
- No 0.1.5 on-camera run or real-photo result is available yet. A7 II registration
  failure, earlier UI/crash reports and complete M1 acceptance remain open.

## Reference comparison after 0.1.5 failures — 0.1.6-m1

### Device findings

- NEX-5R `215ed8e9-39e3-4895-bf5c-3c5b2aa1b2eb`, local
  `external/5r/LUTLITE/DIAG/TEST0.TXT`, lines 380–525: the selected API 0/1 path
  does open with automatic preview and null initial options. Both registrations
  and unlocks return. AF succeeds before the full press. `burstableTakePicture`
  returns, but no shutter success or RAW follows. Cancel after approximately
  112 seconds produces shutter status 1. Subsequent presses make no new request
  because M1 allows one attempt per launch. Exit restores settings and releases.
  Thus the API-specific preview/default-options change did not resolve capture.
- A7 II `cc06e023-6db1-4a16-bc26-6b348fd6aa46`, local
  `external/a7ii/TEST0.TXT`, lines 309–373: preview starts and the first explicit
  registration fails with `setShutterSequenceCallbackMode failed`, before a map
  is submitted. Cleanup returns. It is a different failure boundary from the 5R.
- Both 0.1.5 sessions report binary cache `rebuilt`: writing took 262.858 ms on
  5R and 77.5095 ms on A7 II. These runs demonstrate cache publication returning,
  not a subsequent cache hit. No successful 0.1.5 capture is recorded.

### Concrete map-path regression

- Capture Test's `LutCapture.java` passes `/android` plus
  `map.getCanonicalPath()`. The preserved Lite 0.1.0 class also does so, verified
  with `javap` from `out/lut-lite/build.XXdFPX`; its source report matches the
  `dist/PMCALutCameraLite-0.1.0-m1.json` build report. Lite 0.1.0 session
  `6e4f1deb...` records shutter status 0, RAW development, grading and store return.
- In 0.1.1 the map-selector reuse changed this to `Selection.avPath()`, which
  prefixes the absolute path without resolving aliases. That helper previously
  received extracted cache files in the original app; Lite supplies installed
  library paths instead. Java can read/hash a linked library path while Sony's
  service, outside Android's filesystem root, resolves its links differently.
- 0.1.6 canonicalizes bundled library files before passing them to the selector.
  The actual-selector regression uses a linked library directory and asserts the
  exact submitted path. It fails against 0.1.5's source before the correction.
  The new `map_path_resolved` event exposes both paths on hardware. This establishes
   a code regression and restores the prototype's contract. At delivery, device
   logs did not show the resolved target. The subsequent 0.1.6 log below shows
   identical installed/canonical paths: alias resolution does not explain that
   5R failure. It also cannot explain A7 II's earlier first-registration failure.

### A7 II pre-registration alignment

- The original `PreJpegProbeActivity.open()` sets only `OpenOptions.preview=false`.
  Lite additionally forced inherited settings and the first media ID. Modern Lite
  now leaves those two options at the original defaults; legacy retains the PoC's
  explicit settings.
- Original `CameraExposureDriver.write()` modifies a complete `getParameters()`
  snapshot. Modern Lite now uses that contract for settings and restoration;
  legacy retains the PoC's empty/partial updates. Before and immediately prior to
  RAW setup, logs record exposure/format, HDR/effect, zoom, focus, flash and crop
  parameters. Previously these preconditions were largely absent from the journal.
- These changes align concrete reference operations. They do not prove why the
  Sony service rejected registration. Camera RPC thread ownership still differs
  from the original app, and no A7 II service trace is available. ADB lists no
  attached camera. No 0.1.6 camera capture or release-recovery result is claimed.
- SD binary caching and Clear caches remain available.

## Supplied 0.1.6 logs — A7 II and NEX-5R

### NEX-5R: pending exposure, cause not established

- Source: `external/5r/LUTLITE/DIAG/TEST0.TXT`, lines 526–658, session
  `3e043d14-02fc-4ae3-8b9d-36df854b18c1`, firmware 1.03/platform 1.1.
- Installed and canonical paths both equal
  `/data/lib/org.paulyang.pmcalutlite/lib/libMAP6.so`. MAP6 has the expected hash.
  The previous map-alias explanation is ruled out for this run; the linked-path
  host regression demonstrates a code contract, not the camera's failure cause.
- Both RAW registrations and explicit unlock calls return. AF reports success at
  705130 ms. Full press dispatches `burstableTakePicture` at 705712 ms; it returns
  at 705734 ms. No shutter-success or RAW follows. MENU requests cancellation
  approximately 32.7 seconds later; shutter status 1 arrives at 738474 ms and
  cleanup returns. This locates the failure before exposure/RAW delivery, not in
  grading or JPEG saving. A returned request/unlock is not proof of firmware
  readiness, and the journal contains no service-side blocking reason.
- The successful Lite 0.1.0 session `6e4f1deb...`, lines 21–70 of the same file,
  uses DMF/AF-S, the same initial size/quality/drive/storage settings, the same
  MAP6 content and configured sequence options. It gets shutter success 60 ms
  after the request, then RAW, grading and a store return. The working prototype
  is real evidence that the 5R can execute this LUT path.
- The integration is not an unchanged port: the successful 0.1.0 run opens the
  camera, prepares the LUT, registers RAW, then initializes display management.
  Current Lite initializes UI-owned graphics and prepares the LUT before opening
  the camera. Capture Test prepares the LUT after camera open and has no Lite
  display owner. Current legacy open/registration arguments match the PoC again,
  but the surrounding initialization order still differs. No isolated device
  comparison establishes whether that difference matters.
- Current preconditions include `flash-mode=on`, 1/80 s, HDR/effect off and all
  three zoom flags false. The successful 0.1.0 journal did not record flash, so
  it is an uncontrolled condition, not an established changed setting or cause.
  Half-release does not call `cancelAutoFocus` while a capture is pending in either
  implementation. Replacing startup options again without a controlled comparison
  would not resolve the missing causal evidence.

### A7 II: capture success, focus-control gaps

- Source: `external/a7ii/TEST0.TXT`, lines 374–769. Sessions `f1a9735b...` and
  `0ad85124...` both record shutter status 0, RAW delivery, full 6000×4000
  development, LUT processing and graded store return, followed by cleanup.
  Request-to-store-return is approximately 6.54 s and 6.04 s. The owner reports
  correct-looking LUT output; files were not independently inspected here.
- The owner clarifies that AF works when AF-S is selected outside the app, but
  the AF button does nothing, and MF has no peaking colour. The on-screen AF
  action only requests `Camera.autoFocus()`; it does not switch MF to AF or show
  AF-result feedback. After the one attempt, the coordinator ignores new AF
  requests even though the button remains enabled. Physical custom AF/AF-MF
  assignments and peaking integration are absent from this M1 implementation.
  The journal does not log on-screen AF clicks or all unhandled physical keys,
  so it cannot identify which button path the owner exercised.
- In `0ad85124...`, initial parameters and `parameters_before` show
  `focus-mode=auto af-mode=af-s`; `raw_preconditions` shows `focus-mode=manual`.
  This occurs before opening CameraSequence. The intended write only lists
  `{storage-fmt=jpeg}`, but sends a full snapshot; startup half-press/release and
  preview start also occur in this interval. The exact submitted focus value and
  intermediate readbacks are absent, so none of these operations is established
  as the cause. Cleanup restores storage format only. The next session starts
  in MF. This cannot be dismissed as merely entering the app in MF.
- Modern open defaults and full parameter writes changed together in 0.1.6;
  successful captures do not isolate which removed the earlier rejection.

### SD cache evidence

- 5R reports `cache=hit`, binary read 113.617 ms, native preparation 121.655 ms,
  text parsing 0. Its complete Preparing LUT stage is 978 ms.
- A7 II reports cache hits with binary reads of 45.617–61.606 ms and text parsing
  0. These are actual device cache hits, beyond the earlier publication tests.

## Legacy initialization rollback — 0.1.7-m1

- Owner resolved the peaking report: it appears with MF selected in the native
  settings menu; temporary AF/MF-button changes do not persist into the app.
  Absence of Lite peaking-control code did not mean the camera could not display
  peaking. The current task is the unresolved NEX-5R shutter.
- Rechecked preserved Lite 0.1.0 bytecode in `out/lut-lite/build.XXdFPX`; its source
  manifest equals the distribution report. `CameraSession$4` opens the camera and
  prepares the LUT/capture sequence before calling display setup. The session
  journal `6e4f1deb...` confirms that order followed by a successful LUT capture.
- API 0/1 now opens the camera, preflights the native memory interface, prepares
  the SD-cached LUT, applies capture settings, registers/unlocks RAW, then requests
  UI-owned graphics and waits for its acknowledgement before Ready. The modern
  path retains graphics → LUT → camera → explicit preview → RAW → Ready.
- Graphics remains UI-thread-owned, unlike 0.1.0. SD caching, the current map
  selector and the separate processing worker remain in use. This is a rollback
  of initialization order, not a byte-identical reproduction of the old app.
  No flash/AF settings or shutter protocol are changed in this candidate.
- The order regression fails against the prior coordinator (LUT before camera)
  and passes after the rollback. Host tests cover both complete startup orders,
  presses before display acknowledgement, closing while that acknowledgement is
  pending, late acknowledgement, and failed/canceled LUT preparation before or
  after camera acquisition. Pipeline/compatibility and native-cache tests pass.
- This does not establish initialization order as the firmware's blocking cause.
  No camera is attached to ADB; installation, a real 5R LUT capture and native
  shooting after exit remain pending for 0.1.7. A7 II capture on 0.1.6 is not
  relabelled as acceptance of this APK.

### Owner follow-up: 5R UI disappears again on 0.1.7

- Owner clarifies: live view continues, buttons/text disappear or freeze at
  Registering RAW map, and the UI/shutter do not respond. The owner suspects an
  early shutter press, but this is not proof of a crash or its cause.
- The new `external/5r/LUTLITE/DIAG/TEST0.TXT` session `4860fb15...`, lines 741–819,
  records an S1 half-press/release during LUT loading at 1097493–1097549 ms.
  It contains no S2 full-press or `capture_request`.
- Map registration returns in 49 ms (1098928–1098976). Display setup returns at
  1099141, the worker reaches Ready at 1099148, and the UI applies Ready at
  1099157. The journal ends there. Thus the visible Registering RAW map text is
  stale relative to this run's execution, not evidence of a blocked registration.
- There are no surface-destruction, pause, close, exception or crash events in
  this session. The earlier surface-recreation/closure hypothesis is not supported
  by this log. Display completion and UI status do not prove pixels were visible,
  nor do they establish continued responsiveness after the final recorded event.

## Early graphics and startup input correction — 0.1.8-m1

- Move graphics acquisition before camera open, as in the 0.1.6 runs with visible
  UI. Retain 0.1.7's camera-before-LUT order on API 0/1. Expected order is now
  graphics → camera → LUT → RAW → Ready. Modern graphics → LUT → camera → RAW
  ordering and both paths' capture options remain the same.
- Source inspection found an independent startup-input defect: a half-release
  queued during setup can call `cancelAutoFocus()` although no app AF was started.
  Admission was checked only when queued work ran; a blocked worker could also
  make earlier input eligible after startup. Input admission is now checked on
  receipt using published Ready state, with the existing worker checks retained.
- A host regression queued half-press/full-press/half-release while Sony open
  was blocked. Before correction it failed with `AF=0 cancel=1 take=0`. Tests now
  cover blocked open and LUT loading on both platforms, require zero early camera
  commands, and verify a fresh AF/capture afterward. This reproduces a code defect,
  not the firmware display failure; no causal link between the early cancel and
  that failure has been established.
- 0.1.7 is not an accepted 5R fix. 0.1.8 still requires camera validation for both
  responsive UI and actual shutter/RAW delivery. No crash is attributed to the
  owner's early press on the supplied evidence.

## Current reference comparison and plain legacy display — 0.1.9-m1

- Owner reports 0.1.8 still does not fire the 5R shutter and explicitly confirms
  unchanged Capture Test 0.4 with LUT ON still takes a photo under the same current
  camera settings. This is a current working control, not only the earlier PoC
  result. The local Lite journal currently ends at 0.1.7; no 0.1.8 callback sequence
  is inferred from the older log.
- Compared `Attempt.take`, `CaptureAttempt.take`, both Activities/coordinators and
  the two LUT setup implementations. The software trigger, legacy open arguments,
  capture-setting targets/partial writes, MAP6 bytes, two registrations/unlocks
  and configured sequence option values match. Differences in cancellation after
  shutter/RAW cannot explain an exposure that never delivers either callback.
- A substantial addition in Lite is Sony DisplayManager plus
  `Gpelibrary.changeFrameBufferPixel(ABGR8888)` and `controlGraphicsOutputAll(true)`.
  Capture Test never calls these APIs. Moving them later caused the reported UI
  regression; moving them earlier did not recover the shutter. The new candidate
  removes these operations altogether on API 0/1 rather than rearranging them.
- `DisplaySession.open(false)` returns after logging plain Android mode. Its
  subsequent show/close calls have no Sony graphics owner to operate on. The
  modern path still uses UI-owned Sony graphics, including precision restoration.
  SD binary caching, early-input protection and separate processing remain in Lite;
  this is not a claim that all execution details are identical to Capture Test.
- Tests check the actual coordinator selects plain output for API 1 and Sony
  output for API 10. Actual DisplaySession tests require zero DisplayManager
  acquisitions and zero framebuffer changes throughout plain open/show/close,
  even when the mock Sony graphics APIs are configured to fail. Existing modern
  lifecycle/graphics and capture ownership checks remain.
- The owner requires stable UI and a working shutter in the same build. Only
  camera tests demonstrating both satisfy that gate. No host test or removed
  code difference establishes the firmware-level root cause or 0.1.9 acceptance.

### Owner result after 0.1.9 delivery: 5R capture works, review is red

- Owner reports: 5R now fires, the captured image appears correctly graded, but
  the screen image is shades of red rather than grey. A7 II is reported to work
  correctly. The review interpretation assumes this means the post-capture
  thumbnail; live view is intentionally ungraded in M1.
- Current local logs still end at 5R 0.1.7 and A7 II 0.1.6. Record this as owner
  hardware evidence, not independently checked 0.1.9 callbacks or JPEG pixels.
- Relative to 0.1.8, runtime changes select plain display on API 0/1 and skip
  DisplayManager creation/listeners/output overrides plus framebuffer-format
  acquisition/restoration. Native engine, maps and LUT payloads are byte-identical
  between the delivered APKs. A7 II retains the managed Sony graphics path.
- This result strongly implicates Lite's added graphics integration in the 5R
  failure under the owner's test conditions. Both graphics mechanisms were removed
  together; it does not identify the exact offending API or firmware interaction.
  It is not evidence that all Sony graphics API use is incompatible with 5R.
- JPEG and review diverge after grading: the full-size UYVY image goes to Sony
  storage; `previewRow` samples the same graded rows into an RGBA byte buffer,
  exposed as an Android ARGB_8888 Bitmap and drawn by ImageView. The correct-looking
  JPEG therefore does not verify the bitmap/display conversion.
- The leading review hypothesis is a legacy bitmap/compositor/framebuffer format
  or alpha interpretation mismatch now exposed by leaving Sony output at its
  inherited format. The actual 5R output format has not been read in this run.
  Correct low-bit-depth conversion would cause banding, not a strong red cast;
  swapping RGB channels alone also cannot turn neutral grey into red. A host
  RGBA sampling test cannot validate the camera's downstream display pipeline.
- Next isolate thumbnail contents from rendering using Java pixel readback and
  synthetic neutral/primary-colour swatches. Equal RGB values before drawing but
  red output implicate display conversion; already-red bitmap values implicate
  thumbnail/native-to-Bitmap conversion. No LUT adjustment or renewed graphics
  override is justified by the present evidence alone.

## Host/build verification — 2026-11-27

- Host: actual coordinator concurrency/lifecycle, actual RAW pipeline ownership/
  fallback, bounded asynchronous logging and partial settings restore pass.
- 0.1.1-m1 startup regressions cover both bundled map identities, firmware revision
  preference/floor, wrong/corrupt maps, SD cache reuse and failed extraction,
  narrowly scoped old-cache removal and restoration after sequence setup failure.
- 0.1.2-m1 tests enforce preview request/acknowledgement before registration,
  duplicate/missing/late acknowledgement handling, close while waiting, and
  preview/registration failure cleanup. Pipeline tests exercise both registration
  steps and their diagnostic boundaries.
- 0.1.3-m1 regression models a preview event emitted during open, before listener
  installation; the actual coordinator must reach Ready with one explicit start
  and one RAW registration. Host simulation is separate from hardware evidence.
- 0.1.4-m1 tests check explicit first-registration options and preservation of the
  configured map options, canceled/failed preparation without camera acquisition,
  and actual display-owner UI-thread calls, callback dispatch, stale-event rejection
  and cleanup after partial graphics setup. Camera lifecycle and RAW ownership
  regressions remain part of the build.
- 0.1.5-m1 host tests pass for Sony API parsing and both startup paths (legacy
  automatic-preview notification lost during open; newer explicit callback gate,
  duplicates, late events and timeout), plus both default-registration arguments.
  These test integration behavior, not camera firmware acceptance.
- The production native `prepareLut` loader passes generated-fixture cold build,
  warm hit with no text file, corrupted/stale binary rebuild, failed-write fallback,
  and continued in-memory use after deletion. The Java cache-clear test passes for
  SD/private/nested/partial caches, serialized deletion, repeat clearing and
  preserving photos, logs, imported sources and settings, including link boundaries.
- Native: generated-fixture fused-thumbnail checks compare both full-resolution
  output and the thumbnail with the separate-pass reference, including guards.
- Original regression suites: `scripts/test_capture_pipeline.sh` and
  `scripts/test_capture_compatibility.sh` pass; logs are in `out/lut-lite/`.
- Build: Java 7 compilation, minSDK10 declaration, DEX035, ARMv5/v7 source objects,
  JNI exports, asset hashes, release manifest, v1 signature and alignment pass.
  Compiled against SDK36. A7 II owner-observed shutter/LUT success after delivery
   and the supplied device logs are recorded above.
- Device acceptance: **not passed**. Owner reports 0.1.9 capture progress on both
  bodies; 5R review colour and full lifecycle/native-shutter-after-exit acceptance
  remain open. Earlier crash reports do not acquire a proven cause from this result.

Use the adjacent `.apk.sha256` and `.json` report for the exact APK identity.
