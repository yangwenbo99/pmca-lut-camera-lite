# Feature parity and code reuse

This is the functionality/settings checklist for the [plan](PLAN.md) and
[milestones](MILESTONES.md). The baseline
is the original source plus [PRODUCT_UI.md](https://github.com/EnglandLobster/sony-lut-camera/blob/e1829c9ce02f441e4c2c9a49f1ee6d6d0aad375a/PRODUCT_UI.md),
[architecture](https://github.com/EnglandLobster/sony-lut-camera/blob/e1829c9ce02f441e4c2c9a49f1ee6d6d0aad375a/docs/ARCHITECTURE.md) and
[native controls](https://github.com/EnglandLobster/sony-lut-camera/blob/e1829c9ce02f441e4c2c9a49f1ee6d6d0aad375a/docs/SONY_CONTROLS.md), including unreleased controls.
Some older README/version wording is stale; graded-only is the current default.

## Feature matrix

This matrix describes full target parity, not current feature completion.
Single-shot capture is demonstrated on 5R/A7 II; repeat recovery and native-bound
editors/actions are implemented in 0.1.23 but device acceptance is pending. Review/lifecycle/timing acceptance
remains open. See the [milestone audit](MILESTONES.md#current-audit-and-next-work)
for current status and [M1_BUILD.md](M1_BUILD.md) for functionality. Milestones
indicate when each row is fully restored; support remains device-specific.

Current subset: SD LUT selection with bundled slay Neon, camera-sourced exposure and inherited size/JPEG quality, basic
shutter/AF/cancel/exit, graded-only save, SD binary cache/Clear caches, stage text,
trial static review and bounded logs. The settings shell offers matched Widget/Canvas
rows; 0.1.23 adds [native-bound exposure/focus controls, editors and recovery](SHOOTING_CONTROLS.md)
on top of parameter/native-assignment readbacks and icons. [0.1.24](CONTROLS3.md)
adds AF/native-grid feedback and control/resume corrections. Battery/quality
overlays and the highest-supported JPEG policy remain open.
The [LUT browser](LUT_LIBRARY.md) adds discovery, selection, sample preview and cache-all;
explicit import is replaced by SD directory scanning. There is no live LUT approximation, gallery,
save-mode selector or diagnostic-export UI yet. Power-cycle launch recovery is
[implemented pending camera verification](POWER_SAVING.md).

| Function | New UI/behaviour | Milestone and acceptance |
| --- | --- | --- |
| Built-in library and remembered selection | Selected backend's list; background population with per-entry readiness | M3: chosen LUT survives restart, missing item has deterministic fallback; asset set resolved separately |
| CUBE import and deletion | `LUTS`/`LUT`, `.CUB`/`.cube`, DOS 8.3 card guidance, TITLE display, digest dedup, 2–65³ / 64 MiB, cancel-first delete | M3: valid/invalid/duplicate batch results, preserved source files, deleting selection updates cache/selection |
| Reference image | Bounded image view, latest-request wins, exact full LUT engine | M3: orientation, pixel aspect and colour verified with generated fixtures; rapid selection has no stale image |
| Binary and fitted caches | Versioned source-digest caches, prioritized selected entry | M3: missing/corrupt caches rebuild; UI usable throughout |
| Approximate live colour | Matrix/curve fit where supported; calibrated native Creative Style/colour/WB parameter fit on older bodies such as 5R; per-LUT original/approximate choice and fit-quality notice | M3: supported-value readback, body-specific calibration, shutter restores the user's capture baseline and re-applies preview; no double grading |
| Full-size full-grid output | Sony RAW/develop → original UYVY LUT engine → Sony JPEG | M1/M2: result, dimensions and repeat shooting verified; highest supported JPEG quality, legacy FINE fallback |
| Save options | Graded-only default; +original independent JPEG; +RAW paired ARW | Implemented in [0.1.35](OUTPUT_MODES.md), with mutually exclusive companion toggles, next-shot record counts and SD persistence; hardware file/identity acceptance remains open |
| Exposure | PASM, physical dial following, software mode on dial-less bodies, Tv/Av/EV via buttons or wheels, ISO/WB preview/commit/cancel | M2: NEX-5R A/S/M and button-only editing; compare native settings before/after exit |
| Native assignments | Read logical/custom bindings, dial swap/EV priority, AEL and AF/MF hold/toggle, focus hold, program shift, Tv/Av switching | M2/M5: correct press/release across menu/capture; explicitly unassigned stays unassigned; unsupported functions identified |
| Focus controls | Focus mode/area/point, face priority, AF callback feedback, rejected-setting readback | M2: current point retained, correct feedback, no UI-thread readback |
| MF assistance | Native magnifier, actual ratio/position, key/dial navigation, MF/DMF ring trigger and Sony timeout preference | M2/M5: half-press/menu/mode/exit stop correctly; stale callbacks cannot restart it |
| Other existing native controls | Metering, flash mode/compensation and settings restoration | M2/M5: capability-filtered lists and confirmed values |
| Viewfinder overlay | Full-area preview, compact telemetry/quality/battery, missing values `--`, DISP, all existing grid choices | M2: unobscured preview, correct frame coordinates and magnified-mode overlay |
| App preferences and session restoration | Persist only app-owned UI/LUT/output/review choices in [APP.CFG](APP_CONFIG.md); obtain exposure/focus and other native settings from the camera. Temporary native-setting restoration snapshots are session-only | M2/M5: native settings never replayed from SD; restoration, delayed readback and physical switch/dial authority verified |
| Processing presentation | Plain capture/develop/grade/save text, elapsed time and bounded static current-shot thumbnail | M1 status; M4 complete feedback, ≤300×200 thumbnail initially; update on stage/image changes and bounded timer ticks, no decorative animation |
| Immediate review | Correct orientation/aspect, LUT label, original comparison from small memory image where appropriate, half-press returns | M1 basic image; M4 full behaviour, no previous-shot image leak |
| Gallery | Ordered photo list, original/LUT toggle when available, info toggle, bounded preload, catalog/index rebuild and absent-file handling | [0.1.43 embedded gallery](GALLERY_TRIALS.md): configurable EXIF-first grid (4×4 default), enlarged photo area, zoom overview, confirmed indexed deletion after camera release, Sony database list and full-JPEG region zoom/pan; camera acceptance pending |
| Gallery during live session | Browse without camera reopen where supported; half-press returns to shoot | Embedded trial retains capture; Sony-API trial releases/reopens it. Worker ownership covered by host tests; camera return reliability/latency pending |
| Delete photo | Confirm, release camera, then Sony index deletion in camera-free gallery; paired ARW/original handling | M4/M5: correct target, no camera-held delete hang, stop at preceding photo and half-press reopens capture |
| Exit, suspend and errors | Native shooting return; pending capture finishes ownership cleanup; diagnostics distinguish cancel/failure/pending save | M1 basic; M4/M5 full lifecycle and recovery cases |
| Logs/export and test connection entry | Bounded batched logs; more-menu export/status; optional connector integration | M1 logs; M4 export, no photo/LUT contents in reports, no permanently open SD/private log handles |
| Multiple bodies/crops/displays | Capability-based geometry/map/quality, APS-C output, LCD/EVF aspect and graphics precision | M5: recorded per-body evidence rather than an inherited compatibility claim |

Original unsupported native functions (such as focus peaking, burst/video and
the entire Sony Fn-menu system) do not become promised features through this
rewrite. This plan restores the original app's implemented functionality.
Visual parity is deliberately not a goal: flat rows, single-pass text and static
progress imagery replace decoration while preserving information and actions.
For each original setting, verify its entry point, choices/default, apply/cancel,
app-preference persistence or native readback source, and exit restoration; matching the label alone is insufficient.

## Reuse map

Paths below are primarily in the original Sony LUT Camera source at the revision
linked above. Only the selected engine, Java helpers and Capture Test reference
sources listed in [PROVENANCE.md](PROVENANCE.md) are included in this standalone
repository; planned reuse files are not already implemented Lite dependencies.
Reuse GPL implementations after checking dependencies and provenance; retain
notices and relevant tests. Avoid copying a complete Activity for a small helper.

| Sources | Treatment |
| --- | --- |
| `native/core.cpp`, `lut_cache.cpp`, `uyvy.cpp` and their headers | Reuse exact full-grid processing and cache format; adapt JNI build naming, preserve numerical tests |
| `native/device_memory.cpp`, `device_memory_api.hpp`, `device_memory_span.hpp` | Reuse original bridge subject to origin review; validate old/new device-memory paths and transferred-buffer ownership |
| `native/preview_fit.cpp`, `android/preview/PreviewFitting.java`, `PreviewProfileStore.java`, `NativePreviewProfile.java` | Reuse fit math/cache identity; new priority scheduler |
| `android/preview/NativePreviewSession.java`, `CameraNativePreviewDriver.java`, `AutoPreviewGate.java`, `PreviewCaptureBarrier.java` | Adapt preview ownership/handoff logic to software trigger; test ordering afresh |
| `capture-test/src/org/paulyang/capturetest/CaptureTestActivity.java`, `Attempt.java`, `LutCapture.java` | Behavioural baseline and selected independently authored helpers; replace one-attempt control with explicit rearm/cleanup; audit code origins before reuse |
| `android/capture/CaptureGeometry.java`, `CaptureMemoryMap.java`, `CaptureJpegQuality.java`, `CaptureSetup.java` | Reuse capability/geometry/quality knowledge incrementally; do not overwrite the working 5R settings wholesale |
| `android/capture/ManualExposure.java`, `FocusControls.java`, `NativeSettings.java`, `ControlLayout.java`, `ViewfinderControls.java` | Reuse domain behaviour/tests; split synchronous driver calls from immediate UI selection; don't assume the current classes are async-ready |
| `android/capture/SonyControlAssignments.java`, `SonyShootingControls.java`, `SonyCameraFunctions.java`, `CameraInputs.java` | Reuse original input translation, context and press-time binding; read runtime settings on camera worker |
| `android/capture/FocusMagnifier.java`, `CameraFocusMagnifier.java`, `FocusFeedback.java`, `FocusNotifications.java` | Reuse tested state/coordinate logic; change callback/UI-thread assumptions at the adapter boundary |
| `android/capture/CaptureStoreCompletion.java`, `CaptureStoreEvents.java`, `CaptureStoreIndex.java`, `CaptureIndexQueries.java`, `PhotoFiles.java`, `CaptureRecoveryFence.java` | Integrate completion, exact identity and outstanding-ownership handling in M4; retain model-specific evidence and fault tests |
| `android/storage/LutLibrary.java`, `LutBinaryCache.java`, `BuiltinLuts.java`, `ProductFiles.java` | Adapt storage root, incremental initialization and content selection; keep parser/dedup/cache contracts |
| `android/storage/PhotoCatalog.java`, `JpegPreview.java`; `android/ui/ReviewLoader.java`, `ReviewGeometry.java`, `PreviewCache.java`, `LutPreview.java` | Reuse catalog, MPF/decode, geometry and bounded-cache logic; connect to new image views/work queues |
| `android/platform/PhotoDelete.java`, `PhotoDeleteTarget.java`, `NativeExitGate.java`, `SonyAppPolicy.java`, `SonyGraphicsPrecision.java` | Adapt platform wrappers and package/connector references; test actual firmware lifecycle |
| `android/storage/DiagnosticStore.java`, `DiagnosticText.java`; `capture-test/.../Journal.java`, `LogWriter.java` | Use product export/redaction with the proven nonblocking bounded-writer pattern; consolidate into one logging path |
| `android/ui/CompositionGrid.java`, `CaptureSettingsNotice.java`; current-shot thumbnail handling | Reuse functional geometry/content and owned static images; replace `DevelopingPreview`/`DevelopTimeline` animation with plain stage feedback |
| `android/ui/CameraPage.java`, `PhotoHud.java`; `android/app/LibraryActivity.java`; `android/capture/PreJpegProbeActivity.java` | Benchmark/reference only as whole screens/controllers; implement new thin pages rather than porting synchronous orchestration |

Use the original repository's `android-tests/` and host scripts as the regression inventory.
Move tests alongside the actual adapted code; original-suite success alone
does not prove the new callbacks/threading work.

## Source and asset boundary

The owner's restriction is on **copying Sony-developed application code**.
Calling firmware services through their runtime interfaces is how the camera
and both UI candidates work. Implement those integrations independently or
reuse verified GPL-compatible implementations.

- Do not copy Sony application Java/C++/XML implementations or package their
  APK classes/resources as a UI dependency. Do not treat decompiled code as
  newly licensed merely because a repository contains it.
- Original project native-control documentation cites Sony apps as protocol
  references. Audit the particular implementation before copying; interface
  names and observed behaviour are evidence, not a license for source code.
- OpenMemories-Framework's inspected revision is MIT; retain its notice for any
  copied wrapper/stub code, and use stubs as compile-time declarations rather
  than shipping replacements for firmware classes.
- Record origin, version/hash, license and modifications for each reused source
  group. GPL compatibility of the main repository does not settle every file
  or external asset's origin.

Material decisions, separate from executable-code reuse:

| Material | Current evidence / next action |
| --- | --- |
| Capture maps including MAP6 | Current local builds use the pinned, verified non-ELF MAP6/MAP24R1 data dependencies and prefer matching camera-resident maps. Delivery/provenance is recorded in `PROVENANCE.md`; public redistribution terms remain separate from source licensing. |
| Original ten-LUT bundle | Replaced by bundled slay Neon and optional slay/GTG SD collections; licences and provenance are recorded in `ASSET_LICENSES.md`. |
| Original reference photograph | Not included in Lite. Use generated references for tests; product reference choice remains open. |
| Noto subset | Not included in Lite, which currently uses platform text rendering. Retain OFL attribution if later reused. |
| libjpeg-turbo / NDK runtime | Lite does not currently link libjpeg-turbo. The linked NDK GNU STL notice is packaged; retain notices for any later dependencies. |

See [ASSET_LICENSES.md](../ASSET_LICENSES.md),
[THIRD_PARTY_NOTICES.md](../THIRD_PARTY_NOTICES.md) and
[capture map provenance](../config/capture-maps.json).
No Sony application implementation is added by these planning documents.
