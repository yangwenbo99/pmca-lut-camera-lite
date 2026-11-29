# Implementation milestones

Project: **pmca-lut-camera-lite**. Status reviewed **2026-11-28**, with device
evidence through **0.1.11-review1**, cleanup checkpoint **0.1.12-m1** and menu
comparison **0.1.13-menu1**, repeat/readback **0.1.14-controls1** and
button-free layout **0.1.15-layout1** and compact transparent overlay candidate
**0.1.16-layout2**, screen geometry **0.1.17-geometry1** (owner reports it looks fine),
and central app-preferences candidate **0.1.21-config2** (`APP.CFG`, 8.3 filenames,
backup-assisted replacement after the owner reported second-save failure in 0.1.20),
followed by [category menus/text-size picker](SETTINGS_MENU.md) in **0.1.22-menu2** and
[native-bound shooting controls/recovery](SHOOTING_CONTROLS.md) in **0.1.23-controls2**,
with [control/AF/grid/resume corrections](CONTROLS3.md) in **0.1.24-controls3** and
[5R M/ISO correction and readout feedback](CONTROLS4.md) in **0.1.25-controls4**, followed by
[native-configured Fn, flexible-spot size and HOLD feedback](FN_MENU.md) in **0.1.26-fn**.
**0.1.27-focus1** addresses [Wide AF clutter and spot-position feedback](FOCUS1.md)
from the owner's A7 II retest; other A7 II behaviour is reported working.
**0.1.28-fn2** addresses the 5R's reported [empty Fn grid](FN_FALLBACK.md).
**0.1.29-focus2** corrects [focus-area alias selection](FOCUS2.md); A7 II native Zone
being exposed as `multi` remains under investigation.
**0.1.30-liveview** corrects [overlay alignment to the top-left live-view image](LIVEVIEW_BOUNDS.md)
after the owner identified bottom/right margins rather than centred letterboxing.
**0.1.31-liveview2** refines this after further inspection: 3:2 is top-left on both
bodies; 16:9 is centred on A7 II.
**0.1.32-luts** adds [SD LUT browsing, sample previews, cache-all and soft key B routing](LUT_LIBRARY.md).
Slay Neon replaces Ilford; optional slay and GTG collections are outside the APK.
**0.1.33-preview2** adds [preview browsing/selection and display-sized post-shot review](PREVIEW2.md),
with image-time precision requests for the reported quantization. Camera verification is pending.
**0.1.34-readable** adds [bold widgets, independent size preferences through 200%,
and LCD/EVF-aware overlay alignment](READABLE.md). Large-scale layout refinement
is deferred by the owner. Checkpoint `a50fdfb` records the LUT/preview work through
0.1.33; this readability milestone is committed before its APK is generated.
Readability checkpoint **`9b002ce`** built as 0.1.34 with full checks passing.
**0.1.35-output** adds [mutually exclusive original-JPEG/RAW companion toggles](OUTPUT_MODES.md),
SD persistence, next-shot output registration and ownership regressions. Camera
acceptance remains pending; simultaneous original JPEG + RAW extras are deferred.
**0.1.36-buttons** removes button padding/font insets and theme minimum dimensions,
with centred single-line labels, for the reported bottom clipping at 100–120%.
**0.1.37-gallery** provides [Sony-API and embedded-preview comparison builds](GALLERY_TRIALS.md),
with DCIM browsing, rotary preview zoom and directional panning. Native playback
handoff is skipped pending an established round-trip protocol; camera tests are pending.
**0.1.38-gallery-detail** adds bounded full-JPEG region decoding in both viewers,
32× fit zoom, orientation-aware detail panning and coalesced/stale-safe reads.
**0.1.39-gallery-index** uses Sony's JPEG database and lazy selected-photo filename
resolution to avoid the initial DCIM walk. Owner reports 0.1.38 zoom/pan working
and embedded navigation more responsive, with slow initial listing in both;
database-first startup timing remains to be checked on camera.
**0.1.40-gallery-grid** adds a 3×3 thumbnail browser to both variants, with
visible-page/selected-first loading, a bounded two-page cache, A7 II AF/MF–AEL
and contextual 5R Down shortcuts. Grid timing and button mapping await camera tests.
**0.1.41-gallery-keys** reverses single-photo browsing to Left/counter-clockwise
older and Right/clockwise newer; A7 II C3 enters zoom, C3/AF-MF–AEL step out while
zoomed, and MENU returns zoom to fit. Held-key releases stay consumed across modes.
**0.1.42-gallery-thumb** addresses slow grid loading with the JPEG's small EXIF
thumbnail in both variants, falling back to the existing preview source when
absent or unusable. The supplied camera JPEG has a 160×120 / 12,246-byte thumbnail;
on-camera speed and quality of this new path remain to be checked.
**0.1.43-gallery** makes embedded previews primary, adds 2×2–5×5 grids (4×4
default), removes numbering and bottom viewing controls, and adds a persisted
zoom overview with gallery C1 toggle. Confirmed indexed deletion releases the
camera before entering a camera-free embedded gallery; RAW+JPEG pairs go together.
The owner reports that 0.1.43 appears fine.
**0.1.44-calibration** adds [automated colour-checker measurement](COLOUR_CALIBRATION.md):
up to 158 ungraded JPEGs, a 30-minute admission budget, repeated baselines,
held-out parameter combinations, per-image SD manifests and session restoration.
Measurement-tool hardware acceptance, reusable fitted profiles and both live-preview
methods remain pending; this is development-time collection tooling for M3.
**0.1.45-calibration2** follows the owner's first A7 II run: the camera returned
`_DSC8090` but the file boundary check failed. Primary-JPEG marker validation now
permits trailing data, calibration waits up to ten seconds for confirmation, and
failure diagnostics include path/file state. JPEG-only output is explicit in the UI.
The JPEG was not supplied; the precise camera-side cause and hardware fix remain unverified.
The owner subsequently requested offline calibration software before the main run.
The [Classic 24-patch analyzer](CALIBRATION_ANALYSIS.md) now provides annotation,
per-frame registration, patch extraction, quality/repeatability reports and a
held-out-validated candidate native-response model. Eleven host tests pass,
including a synthetic 79-frame end-to-end run. A six-photo real-checker trial is
requested before main capture; no camera-derived profile has yet been accepted.
The subsequent [seven-frame A7 II trial](CALIBRATION_TRIAL.md) registers successfully
(edge correlation above 0.997), but fails colour-quality checks for clipping/gamut.
Sony MPO primary-image loading and clearer spread diagnostics are now covered by
13 passing host tests. A short sRGB/Creative Style follow-up precedes the main run.
That [six-frame follow-up](CALIBRATION_TRIAL_V2.md) now shows good alignment and
repeatability, plus clear contrast/saturation effects. On reassessment all six
frames pass: near-endpoint JPEG channels are now informational rather than blanket
baseline failures. Per-channel endpoint diagnostics are exported, and all measured
channels remain in fitting/validation. Sixteen tests pass, including endpoint
interactions and collapsed neutral scales. The exposure-bracket request is withdrawn;
the full app-path capture and response validation are next.
The subsequent [RUN0002 analysis](CALIBRATION_RUN0002.md) confirms 158/158 saved
files in 18 min 27 s and a successful restoration record. All frames pass individual
measurement checks and all 36 held-out combinations pass error limits. Two startup
baselines cause the full-run stability rejection; the remaining 156-frame diagnostic
fit passes. The owner reports an uncertain possibility of a distant light being
switched off. The stable segment is now provisionally accepted for development
with explicit reviewed exclusions, original results preserved and cause unconfirmed.
The reviewed profile retains 14 baselines and all 36 held-out combinations.

**0.1.46-live1** integrates [live approximation](LIVE_PREVIEW.md): bundled A7 II
response and custom CAMERA.CAL export/import, one constrained fit per supported
measured style, matrix/shared-gamma fitting through the production LUT engine,
MAE/p95 readouts with sampling scope, mode and optional toggle-key preferences,
transactional restoration and a new-preview-event capture barrier. Independent
host numerical/export/ownership tests accompany the existing regressions. Live-view
equivalence, ISP ordering and capture appearance still need hardware verification.

**0.1.47-live2** replaces the live-view mode and toggle-key cycling rows with
selection submenus. Each opens at the current value; navigation previews the
selection only, OK applies, and Back cancels. Explicit mode selection reports
unavailability; the capture-screen toggle key continues cycling supported modes.

**0.1.48-calibration3** adds a separate [seven-style supplementary capture](CALIBRATION_EXTRA.md):
211 A7 II JPEGs including independent Mono/Sepia WB sweeps, 56 held-out combinations
and 20 Standard references. Saturation is omitted for tonal styles. Offline review
checks cross-run setup/reference compatibility and preserves the earlier profile;
supplemental results are not automatically merged into the app calibration.

**0.1.49-calibration4** replaces the supplementary capture with
[all 13 styles in one setup](CALIBRATION_FULL.md): 365 JPEGs, 92 held-out combinations
and 32 Standard references. There is no overall capture time cap. Successful
completion/restoration starts a 60-second idle-exit countdown, cancelled by input
or leaving the calibration screen. Full-run analysis builds a self-contained
`lutlite-chart-response-2` review artifact without using the old run's measurements.

**0.1.50-live3** bundles the fitted RUN0003 13-style candidate for camera tests.
LTCAL002 export/read preserves tonal WB, inactive saturation and selected pairwise
interactions; LTCAL001 overrides remain supported. Preview application/restoration
omits inactive tonal saturation. Neutral's −3 endpoint is explicitly estimated;
remaining cross-validation failures and quality-rejected frames are documented.

**0.1.51-live4** persists preview fits on SD and adds batch precomputation for all
LUTs. Creative Style uses a fixed Standard/zero-offset baseline, with a capture
warning icon and detailed current/expected settings in LUT & output. Matrix/gamma
is cached per LUT and selecting that mode skips Creative Style fitting. Corrupt or
stale caches are rebuilt; capture settings retain their existing restoration rules.

**0.1.52-live5** exports camera identity, active calibration and relevant capabilities
to `LUTLITE/CONFIG/CAMERA.INF`. The desktop utility reuses production Java/C++ code to
generate compatible compiled CUB binaries and both preview-fit caches, with an
independent binaries-only mode. Export/generation/app-read interoperability is tested.
Compatible capability snapshots are also reused across sessions, avoiding the native
style sweep; first-use discovery saves automatically, and explicit export refreshes it.

**0.1.53-live6** moves missing-file capability discovery to startup before Ready,
including with preview Off, and publishes on the processing worker. Mode cycling
prepares only its destination, skips fit work for Off, and removes the extra 350 ms
wait after fit preparation. Restore/prepare/apply timings are logged separately.

**0.1.54-live7** makes hot-key preview-mode changes session-only. Explicit accepted
Settings selections save the startup mode; changing the key binding preserves that
preference rather than persisting a temporary hot-key mode. Readback/restoration
verification remains enabled.
Single-shot LUT capture is demonstrated on NEX-5R and A7 II;
M1 remains open for complete lifecycle checks and matched timings. The owner
accepts Review1's absent 5R photo review; A7 II shows review and still processes
in a few seconds on the newest tested version. Colour bars and review-only probes
are removed for 0.1.12. Performance investigation is deferred by owner request. M0 device
comparison has owner-reported smoothness for both simple renderers. Widgets are
the maintainability recommendation, not a measured speed winner.
Goal: reproduce original functions and settings with visibly faster, deliberately
plain drawing. See [PLAN.md](PLAN.md) for architecture and
[FEATURES_AND_REUSE.md](FEATURES_AND_REUSE.md) for the parity inventory.

## Roadmap

| Gate | Deliverable | Current status | Depends on |
| --- | --- | --- | --- |
| M0 | Measured plain UI comparison and renderer decision | Matched Widget/Canvas settings prototype available; device timings and renderer decision pending | Existing source/API audit |
| M1 | Independent single-shot LUT app | Foundation and capture achieved; review trial and lifecycle/timing acceptance in progress | M0 selection provisional; owner requested proceeding |
| M2 | Repeat shooting and complete shooting controls | Native-bound controls/recovery plus AF/grid/responsiveness/resume fixes implemented; camera acceptance and remaining battery/quality/display-preference work pending | M1 |
| M3 | LUT library/import and live approximation | SD discovery, metadata, selection, sample browsing and per-LUT cache controls implemented; live approximation/fitting pending | M2 |
| M4 | Save modes, gallery and remaining app settings | Save policies implemented; Sony/embedded gallery trials with full-JPEG detail zoom/pan available; camera acceptance and remaining product workflows pending | M3 |
| M5 | Performance/parity acceptance and release artifacts | Development build/signing/provenance checks exist; product acceptance and public release pending | M4 |

## Current audit and next work

The standalone source checkpoint is `346fff1` (working 0.1.9). Checkpoint `d9dfa67`
retains the functional review implementation and milestone audit, excluding the
review-only diagnostics. Build reports identify individual source hashes.
The historical Review1 artifact is
`dist/PMCALutCameraLite-0.1.11-review1.apk`, SHA-256
`c8b9e6e2d6b28ef9662983e7e8ab3e9fc7b19339716219b3ed33a32cf72b8286`.
Its source hashes matched the earlier milestone audit. The current source targets
the primary `dist/PMCALutCameraLite-0.1.45-calibration2-embedded.apk`; calibration camera acceptance is pending. Prior
diagnostic sources/APKs are preserved locally outside the progress commit.

| Area | Evidence now available | Still open |
| --- | --- | --- |
| Build/repository | Standalone repository, pinned data dependencies, Java7/API10 manifest/DEX035, ARMv5/v7, JNI, signature and alignment checks | Public release/source bundle belongs to M5 |
| Capture | Owner-confirmed single shots on both bodies; 0.1.14 repeat path is host-tested with rearm and callback generations | Repeat-shot camera acceptance and independent file confirmation remain open |
| Post-capture review | Review1 owner report: no photo review on 5R; A7 II shows review and colour bars. Owner accepts this compromise | Missing 5R review was unintended; cause unestablished without Review1 logs. Earlier DIAG1 cropping/readback findings remain specific to DIAG1 |
| Lifecycle | Host ownership/cancel/deferred-release tests pass; normal completed-shot exits log settings restore and release on both bodies | Device exits during open/focus/exposure/processing, suspend/resume, and explicit native-shutter-after-exit confirmation |
| Cache | SD binary cache hits in both bodies' logs; Clear caches and loaded-LUT lifetime covered by host tests | Multi-LUT scheduling/indexing/fitted caches remain M3; camera clear/rebuild acceptance is not recorded |
| Controls | Native-bound controls/editors, direct ISO rotary, batched adjustments, focus/face/magnifier, AF feedback and system guidelines | Verify native actions/readbacks and overlay alignment on cameras; finish remaining quality/battery/display-preference work |
| Performance | Stage timings exist; owner confirms newest tested A7 II build still takes a few seconds | 5R speed investigation deferred by request; no matched comparison or proven cache explanation |

**Recommended order from here:**

1. Test [native-bound controls and 20-shot recovery](SHOOTING_CONTROLS.md), [category/picker/rotary navigation](SETTINGS_MENU.md), [repeated app-preference saves](APP_CONFIG.md) and [layout](CAPTURE_LAYOUT.md) on
   5R/A7 II: the owner now requests implementing executable controls after the
   read-only stage. Verify readbacks/bindings and editor cancellation, then run
    the 20-shot gate. Test [0.1.24 fixes](CONTROLS3.md), including first launch after
    power-off. Keep the separate 5R LUT-processing-speed investigation deferred.
2. Accept the reported 5R no-review compromise; verify normal native shooting
   after exit and remaining lifecycle cases. Investigate the requested playback
   button → native playback handoff; its firmware protocol is still unverified.
   See [Review1 follow-up](SIMPLE_REVIEW.md#requested-native-playback-and-processing-speed).
3. Complete **M2.1 repeat-shooting acceptance** and native-control/restoration
   acceptance; finish the remaining M2 battery/quality/display-preference work.
4. Complete the remaining M0 comparisons before expanding
   those screens. It can be prepared independently of the review experiment;
   successful colour bars do not constitute the widget/Canvas/firmware benchmark.
5. Continue M2 controls, then M3 library/live approximation and M4 workflows.
6. Revisit processing speed later, as requested. Available 5R LUT timings are
   **21.650 s** (0.1.9) and **31.468 s** (DIAG1), with store calls **538 / 532 ms**.
   These are different shots, not a controlled comparison. Future matched timing
   and cache-fallback measurements should establish the cause before tuning.

Shot counts, cycle counts and latency percentages below are proposed engineering
validation targets, not additional owner requirements. Checkboxes describe their
own work package; completing one does not automatically complete the milestone.

Complete substeps in order unless they are independent. Each substep should be
a focused change with its own verification, rather than one large rewrite.
Every device gate records APK/source identity, model/firmware, measurements and
observed limitations. Keep host tests, builds, device UI tests and real captures
as distinct evidence. No checkbox is complete merely because code was written.

## M0 — prove the plain UI approach

**Deliverable:** a small list/settings/overlay demo and `docs/UI_DECISION.md`.

- [ ] **M0.1 — baseline.** Measure original draw/layout, allocations, input delay
  and camera-call timing. Record the owner's portrait-app comparison as a visual
  reference, without copying its code or assuming the cause is already proven.
- [x] **M0.2 — simplify drawing.** Prototype fixed rows, flat opaque backgrounds,
  a rectangular selection highlight, single-pass text and changed-region redraws.
  Remove decorative animation; keep the same useful content and actions.
  Implemented for the shared placeholder settings menu in 0.1.13; real-device
  acceptance and the original-renderer comparison remain M0.3 work.
- [ ] **M0.3 — compare implementations.** Compare minimal Canvas and shallow
  Android widgets against the original renderer under the same workload. Finish
  the bounded firmware API feasibility check; benchmark usable firmware features
  where available. An absent menu API is a recorded result, not an open-ended task.
- [ ] **M0.4 — decide.** Select the simplest renderer meeting the targets and
  document the plain layout rules. Measure backend scheduling changes separately.

Current evidence: [UI_COMPARISON.md](UI_COMPARISON.md) contains the source/API
audit and wider experiment proposal. [MENU_PROTOTYPE.md](MENU_PROTOTYPE.md)
describes the fixed-row Widget/Canvas prototype and opt-in measurements.
`UI_DECISION.md` has not been created; no renderer performance winner is measured.

**Completion gate:** physical-key/touch navigation and display geometry work on
NEX-5R. Target p95 selection response ≤100 ms idle, ≤150 ms under load, draw/layout
p95 ≤25 ms, and ≥30% lower p95 response in the original laggy scenario. These are
targets to validate, not measured results. Explain any miss before proceeding;
do not declare a faster UI based on appearance alone.

**Scope of measurement:** use fixed/generated content and available camera
baseline now. Rerun import, capture and gallery workloads when those features
exist. Full protocol: [UI_COMPARISON.md](UI_COMPARISON.md).

## M1 — take one LUT photo in the new app

**Deliverable:** independent APK with the chosen plain UI and a single LUT shot.

- [x] **M1.1 — app/build foundation.** Add the proposed
  `org.paulyang.pmcalutlite` package, launcher, JNI namespace, release build and
  source/asset records. Resolve capture-map delivery as described in the plan.
- [x] **M1.2 — working capture path.** Port the verified Capture Test 0.4 behaviour
  into a camera-owned session, with physical shutter and focused-button activation.
  Use one LUT and the existing full-grid engine; retain the working surface gate.
  Implemented and host-tested; physical-shutter single-shot capture is demonstrated
  on the tested 5R/A7 II configurations, with owner-confirmed saved-image appearance.
  This credits the capture path, not complete review/lifecycle or other-body support.
- [ ] **M1.3 — simple feedback.** Show real capture/develop/grade/save stages,
  elapsed time and a static current-shot image. Keep input feedback responsive
  while camera/processing workers run.
  Stage/elapsed feedback is implemented. Review1 shows review and colour bars on
  A7 II; no review is shown on 5R, accepted by the owner as a compromise. The literal
  static-image target remains unmet on 5R, but is no longer a functional blocker.
- [ ] **M1.4 — lifecycle.** Handle pause/exit during open, focus, exposure and
  processing, with owned buffers released and native settings restored.
  Host tests and normal post-shot release logs exist. The complete device lifecycle
  and native-shutter-after-exit checks remain outstanding.

**Completion gate:** launch → ready → full-LUT JPEG → native shooting works on
NEX-5R. Compare the result and matched stage timings with Capture Test 0.4; investigate
more than 10% median integration overhead. Pass API10/Java7/DEX/JNI/signature checks
and actual coordinator ownership tests. Capture success and file confirmation
are reported separately.

### Earlier implementation history

The entries below record evidence as it arrived; the audit above supersedes their
then-pending status. Initially, all M1 code was present but M1.2–M1.4 were left
unchecked pending camera evidence. The release-mode build and actual
coordinator/pipeline host tests pass, including blocked processing with responsive
camera-command handling, deferred release, stale image cleanup, cancel races,
single-store fallback and partial settings restoration. The original capture
pipeline/compatibility suites also pass. Native fused-review numerical checks
use generated LUTs/images. Owner testing of 0.1.0-m1 subsequently found A7 II and
NEX-5R startup failures; one 5R session also completed processing and returned from
the graded save. Version 0.1.1-m1 changes map selection and LUT cache storage;
replacement device acceptance remains pending. [Evidence and test procedure](M1_BUILD.md).

Follow-up: 0.1.1-m1 passes A7 II map/LUT preparation but fails RAW callback
registration. Owner also reports a new 5R setup hang, lost UI and eventual crash;
the updated 5R log is pending. 0.1.2-m1 explicitly starts preview before RAW
registration and adds precise setup/lifecycle diagnostics. Device acceptance
remains open.

0.1.2-m1 subsequently timed out waiting for preview on both cameras (A7 II logs
provided). 0.1.3-m1 corrects the remaining automatic-preview-on-open mismatch and
adds a regression for an initial notification emitted before listener installation.
Device acceptance is still pending; see [M1_BUILD.md](M1_BUILD.md).

0.1.3 logs now locate A7 II failure at the first null-options RAW registration;
5R reaches worker Ready but the owner reports disappearing UI/crash. 0.1.4 uses
explicit initial registration options and UI-owned graphics before LUT preparation
and camera acquisition. Targeted host regressions cover those changes; device
acceptance and the crash/black-screen investigation remain open.

The supplied A7 II 0.1.4 log confirms that the first registration still fails with
explicit options. Preview starts and cleanup returns in this run, but there is no
capture. The null-options hypothesis did not yield a fix; system/service logs are
needed to investigate the rejection. See [M1_BUILD.md](M1_BUILD.md).

The 5R 0.1.4 log reaches visible Ready but stalls after the capture request,
without shutter-success or RAW. 0.1.5 restores Capture Test startup for Sony API
0/1 and retains explicit preview for newer APIs. It also enables SD binary LUT
caching and adds Clear caches. Hardware capture and cache-hit timing still await
validation; these changes do not complete the M1 gate.

Both failures persist in 0.1.5. 0.1.6 restores a lost canonical-map-path step from
the 5R PoC/Lite 0.1.0 and aligns modern camera-open defaults and full parameter
writes with the original app. A linked-directory test reproduces the path
regression; hardware causality and successful capture are still unconfirmed.

The supplied 0.1.6 journals now show two A7 II shutter/RAW/LUT/store-return
sequences and real binary-cache hits on both cameras. The owner confirms A7 II
AF works with externally selected AF-S; the AF-button complaint and missing MF
peaking remain open. One A7 II session changes AF to MF during startup; the cause
is not established. On 5R, AF succeeds but exposure stays pending until canceled.
Installed/canonical map paths are identical, ruling out the map-alias explanation
for that run. Initialization order still differs from successful Lite 0.1.0;
its effect has not been isolated. M1 capture/lifecycle acceptance remains open.

0.1.7 restores API 0/1 camera-before-LUT and RAW-before-graphics startup, checked
against the preserved successful Lite 0.1.0 build. Modern startup retains the
A7 II 0.1.6 order/options. Host order and setup-cancellation regressions pass;
5R capture recovery remains unconfirmed on hardware. The owner resolved the
peaking report through the native MF menu setting; no peaking change is needed.

Owner follow-up on 0.1.7: live view remains but the UI disappears/freezes and
shutter input is unresponsive. The supplied journal completes RAW-map registration
in 49 ms and reaches UI Ready; no capture request or crash is recorded. 0.1.8 moves
graphics acquisition before camera open while retaining legacy camera-before-LUT
ordering, and rejects early input before queuing it. A host regression reproduces
and corrects startup half-release issuing an unwanted AF cancel. Hardware UI and
shutter recovery remain pending; the early press is not an established crash cause.

0.1.8 owner result: 5R shutter still fails. The owner confirms that unchanged
Capture Test 0.4 with LUT ON currently works under the same settings. 0.1.9 removes
Lite's Sony display-manager/framebuffer/output overrides on API 0/1 and follows
the PoC's plain Android display approach. Modern display handling is retained.
Acceptance requires both responsive UI and a real 5R LUT capture on this APK;
removing a reference difference and passing host tests do not complete the gate.

Owner follow-up after 0.1.9: 5R shutter now fires and its saved image looks correctly
graded, but the on-screen review is red instead of grey. A7 II is reported to work
correctly. At that point the result was owner evidence and local journals predated
0.1.9. The later 5R 0.1.9/DIAG1 journals now also confirm the capture sequence.
Capture has progressed; review-colour and complete lifecycle acceptance remain
open. Bitmap/display format interpretation is a hypothesis to test independently
of the working full-resolution capture/LUT path.

## M2 — repeat shooting and reproduce shooting settings

**Deliverable:** usable shooting session with original exposure/focus controls.

- [ ] **M2.1 — repeat captures.** Complete/release each shot and rearm explicitly;
  distinguish exposure, processing, store return, confirmation and recovery.
  Prove 20 consecutive graded shots in one session before layering more controls.
  0.1.14 implements successful-shot rearm with retained LUT cache, callback tags,
  modern preview acknowledgement and busy-input gating. Host tests cover sequential
  shots and failure refusal; camera acceptance and the full recovery/file-confirmation
  workflows remained open at that stage. 0.1.23 adds acknowledged pre-exposure
  cancellation recovery, safe processing-fallback recovery, modern stop/start preview,
  20-shot host loops and bounded named-receipt JPEG boundary checks. Uncertain
  ownership/store outcomes and failed rearm still require Exit/reopen. Actual 20-shot
  file/grading confirmation on both bodies remains open; unsupported receipt APIs
  are reported as unconfirmed rather than treated as file evidence.
- [ ] **M2.2 — exposure.** Implement P/A/S/M, aperture, shutter, EV, ISO and WB;
  support button-only editors and software modes on dial-less bodies. Preserve
  preview/confirm/cancel ordering and show requested versus confirmed values.
  Implemented in 0.1.23: native-step/button-only editors, software modes on detected
  dial-less bodies, ISO/direct WB presets, marked EV priority, readback and cancel
  restoration. Inherited custom WB remains usable; Kelvin/custom-WB creation is
  not added. 0.1.24 adds direct rotary ISO, batching and dial-capability notification
  gating. Device acceptance, including delayed readback/fixed rings, remains open.
- [ ] **M2.3 — native assignments.** Honour logical/custom keys, wheel assignments,
  Tv/Av swap, marked EV dial, program shift and press-time hold/toggle bindings.
  Verify releases arriving during capture are eventually applied correctly.
  Implemented in 0.1.23: original logical/custom resolver executes supported
  functions, dial swap/EV priority, program shift/shared Tv/Av, lever selection,
  hold/toggle controls and press-time release routing before menu handling. Deferred
  releases during RAW are host-tested. Unsupported/unassigned/API-unavailable cases
  stay distinct. Native binding execution still needs device verification.
- [ ] **M2.4 — focus and other settings.** Restore focus mode/area/point, face
  priority, AF feedback, MF/DMF magnifier/ring assistance, metering and flash.
  0.1.23 implements capability-driven editors, staged/verified AF points, face
  priority without native face-box overlays, native magnifier/ring assistance,
  metering/flash and session restoration. 0.1.24 implements native AF-area/result
  graphics; hardware point framing and native APIs still need testing.
- [ ] **M2.5 — overlay and memory.** Add DISP, all grid choices, compact readouts,
  quality/battery and app-owned preferences in [APP.CFG](APP_CONFIG.md). Exposure,
  focus and other native settings must come from the camera, never SD config.
  Restore temporary native overrides from session-only snapshots on exit,
  including delayed manual exposure readback and fixed-ring handling.
  Highest-supported JPEG selection/fallback is also outstanding: current M1
  deliberately inherits JPEG quality and size from the camera.
  A compact read-only mode/shutter/aperture/ISO/WB/EV/focus display and original
  camera icons are implemented in 0.1.14. 0.1.23 adds session DISP and session-only
  exposure/focus/hold restoration using the original delayed-readback/fixed-ring
  logic. 0.1.24 follows all four native grid settings. Still missing: battery/quality readouts, app display
  preference persistence and highest-supported JPEG size/quality/fallback policy.

**Why M2 remains open:** substantial control/repeat implementation is now present,
but host tests are not the 20-shot/10-exit camera acceptance gate. The remaining
implementation is chiefly M2.5 battery/quality/display-preference work, plus
body-specific unsupported functions and legacy file-confirmation coverage. The
owner's first-launch power-cycle report is addressed by the 0.1.24 paused-session
relaunch gate; hardware validation and possible firmware-readiness causes remain
open. See [power-cycle notes](POWER_SAVING.md).

**Completion gate:** 20-shot test plus 10 enter/exit cycles pass; native shooting
works afterward. Exercise rapid dial reversals, menu cancellation, mode changes,
held-button release and magnifier exit. For each setting check its entry point,
choices/default, application, cancellation, persistence and restoration against
the original. Mark body-specific controls pending until tested on suitable hardware.
Recheck UI latency with real readbacks, not only simulated controls.

## M3 — restore LUT management and live colour preview

**Deliverable:** original LUT workflow through plain lists and functional images.

- [ ] **M3.1 — library.** Add selection, built-ins, import results and deletion,
  preserving CUBE limits, TITLE names, deduplication and source files. Add explicit
  import from the original library into independent app metadata.
- [ ] **M3.2 — efficient preparation.** Add exact caches, selected-LUT priority,
  background indexing/fitting and bounded reference-image caching. Show readiness
  per entry; do not wait for all built-ins before accepting navigation.
  0.1.32 adds SD discovery/selection, persisted filename identity, reference sample
  preview, sequential cache-all, digest-validated reuse and Clear all caches.
  The owner replaced explicit import with directory scanning. Advanced library
  deletion/deduplication and live fitting remain outside this implementation.
- [ ] **M3.3 — live approximation.** Restore per-LUT approximate/original choices,
  fit-quality notices and capability fallback. Adapt preview/shutter handoff to
  the new capture session and verify original-colour input before full LUT grading.
  On bodies without RGB matrix/gamma support (including NEX-5R), calibrate and fit
  native Creative Style/colour/WB settings instead. Verify supported parameters,
  fit quality, restoration of the user's capture baseline and absence of double
  grading. This owner-approved fallback uses the camera's live image pipeline.

**Completion gate:** 10- and 100-entry libraries remain responsive during import
and fitting; stale image results never replace the selected reference. Verify
reference colour/orientation with generated fixtures. Shoot with multiple LUTs
and repeat M2's 20-shot gate with approximate preview enabled. Corrupt/missing
caches rebuild without losing LUT sources or settings.

## M4 — complete save modes, playback and app settings

**Deliverable:** feature-complete Lite candidate with plain presentation.

- [ ] **M4.1 — save options.** Restore graded-only default, +original JPEG and
  +RAW. Integrate completion/index/catalog handling, bounded JPEG confirmation,
  correct record counts and ownership. Keep known overlap behaviour where supported.
- [ ] **M4.2 — review and gallery.** Add immediate original/LUT comparison,
  orientation/aspect-correct images, gallery navigation, info toggle and bounded
  preload. Support old photo-record import without copying image files.
- [ ] **M4.3 — deletion and handoff.** Confirm deletion, release the camera, then
  delete via Sony's media index. Handle original/RAW pairing and return to the
  preceding photo; half-press reopens shooting.
- [ ] **M4.4 — remaining settings and diagnostics.** Complete the original more/
  settings menus, save/preview preferences, diagnostic export, test-connection
  entry and actionable error feedback. Keep progress text/static thumbnails;
  do not restore decorative animation as a parity requirement.

**Completion gate:** 10 shots per supported save mode on each acceptance body;
correct file pairing and full dimensions; gallery browse/delete/return works.
Check all settings against the parity matrix. Test delayed/missing callbacks,
late index publication, canceled actions and close with outstanding work using
host fault injection; check ordinary card/lifecycle cases on hardware. No new
full ARW/original-file reread is required. Rerun UI targets during storage work.

## M5 — demonstrate the improvement and prepare distribution

**Deliverable:** measured feature/parity report and release-ready APK/source bundle.

- [ ] **M5.1 — parity audit.** Account for every original function and setting in
  the matrix. Record implemented/tested/body-unavailable status; decoration is
  intentionally simplified, while useful information/actions remain available.
- [ ] **M5.2 — performance acceptance.** Repeat matched original-versus-Lite
  scenarios for navigation, settings, import, processing and gallery. Report
  median/p95/max, draw cost and memory, identifying drawing and scheduling gains.
- [ ] **M5.3 — compatibility and lifecycle.** Validate NEX-5R and A6300, then
  available A7 II/A7R/RX1R II class bodies for APS-C geometry, late/absent callbacks,
  aperture rings, native controls and LCD/EVF switching. Test natural standby/wake
  and repeated native-camera return. Record actual per-model evidence.
- [ ] **M5.4 — artifacts.** Build/verify release APK, complete source bundle,
  notices and checksums. Identify the exact camera-tested APK and publish build/
  install instructions. Publish a public release when the owner requests it.

**Completion gate:** functional/settings parity and a significant responsiveness
improvement are demonstrated on the primary body, with complete output-quality
checks and no growing resource leak in repeated use. Remaining per-body gaps
are explicit; support is not inferred from the original app's model list.

## Progress record

After the standalone 0.1.9 checkpoint (`346fff1`), DIAG1 established incorrect
photo-thumbnail alpha at Java readback on 5R while its Java-created controls
displayed correctly. The owner reports A7 II's UI is correct. The owner approved
trying a simpler review path: [0.1.11-review1](SIMPLE_REVIEW.md) uses numeric ARGB
handoff, Java bitmap creation and explicit Canvas bounds. Camera acceptance of
this alternative remains pending.

For each completed substep, append its commit/source identity, verification and
remaining device checks here or in a linked result summary. Raw logs/video stay
under the repository's local `results/` directory. Build-time `SOURCES.json` and
the adjacent APK JSON record exact working-tree inputs and artifact identity.
