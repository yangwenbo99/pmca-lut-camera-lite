# pmca-lut-camera-lite — implementation plan

**0.1.46 update:** [Live preview](LIVE_PREVIEW.md) implements per-style constrained
fits, matrix/gamma fitting, bundled/replacement calibration, error readouts and
mode/key preferences. Host validation covers ownership and capture barriers;
live-view/capture equivalence still requires camera verification.

**0.1.44 update:** [Developer-time colour calibration](COLOUR_CALIBRATION.md) now
provides bounded automated JPEG measurement with the owner's physical checker.
The collected camera/firmware-specific responses will inform native-settings
preview fitting. Measurement acceptance and live-preview integration are still open.
The starting-point status below is historical; see the milestone log for later work.

Status: **M1 single-shot capture demonstrated on 5R/A7 II; lifecycle/timing
acceptance still open**, with device evidence through 0.1.11-review1 and cleanup
checkpoint 0.1.12-m1, smoothness reports for both 0.1.13 menu renderers and
repeat/readback candidate 0.1.14-controls1. The owner accepts no photo review on 5R and confirms the newest
tested A7 II build still processes in a few seconds. Performance investigation is
deferred by request. The cleanup removes colour bars and review-only probes.
Widgets are the provisional maintainability choice, with Canvas for small icons/
overlays. Repeat capture and read-only settings/native bindings now await device
verification before editable controls. See [controls stage](CONTROL_READBACK.md),
[menu prototype](MENU_PROTOTYPE.md),
[current milestone audit](MILESTONES.md#current-audit-and-next-work)
and [M1_BUILD.md](M1_BUILD.md).

## Goal and feasibility

Reproduce the original LUT Camera's functionality and settings with a deliberately
plain, significantly more efficient UI on Sony PMCA cameras, starting with NEX-5R.
Visual polish is expendable; readable information, complete settings and fast
physical-key operation are the priorities.
This is feasible: Capture Test 0.4 already supplies an owner-confirmed working
full-LUT capture baseline. A faster UI is plausible, but requires measuring
both rendering and blocking work; switching widgets alone is not a proven fix.

After comparing Sony's portrait app with LUT Camera, the owner suspects simpler
drawing is the main reason for its lower lag. This is the leading hypothesis:
first compare the old renderer with deliberately simplified drawing under the
same workload. Keep the requested Android-widget/firmware-API comparison bounded
to practical available interfaces. The comparison and current API findings are in
[UI_COMPARISON.md](UI_COMPARISON.md). Feature scope and reuse sources are in
[FEATURES_AND_REUSE.md](FEATURES_AND_REUSE.md).
The executable backlog and completion gates are in [MILESTONES.md](MILESTONES.md).

### Requirements versus proposals

Owner requirements:

- Project name: **pmca-lut-camera-lite**.
- Reproduce original functions and settings with a plain, significantly faster UI.
- Do not copy code from Sony-developed applications. GPL-compatible code,
  including original LUT Camera code, may be reused.
- Compare both UI approaches before selecting one.
- Use the `org.paulyang` package-domain prefix.
- On bodies lacking the arbitrary RGB matrix/gamma interfaces, pursue a native
  camera-settings approximation for live colour (owner decision, 2026-11-27).

Proposed implementation defaults, open to adjustment:

- Independent APK, application ID **`org.paulyang.pmcalutlite`**, display name **PMCA LUT Camera Lite**;
  GPL-3.0-only for original/reused project code.
- NEX-5R first, then A6300 and representative original-app bodies. Support is
  recorded per tested model/firmware, rather than inherited from the old app.
- Preserve functionality, settings and familiar controls. Use text-based progress
  and a static thumbnail in place of decorative development animation.
- Use English for the implementation, UI text and documentation (owner decision).
- Separate app data at `LUTLITE/` on the SD card, with explicit import from the
  old library. Photos still use Sony's normal DCIM storage.

## Evidence at the starting point

| Evidence | What it establishes |
| --- | --- |
| Original source through `e1829c9`, including native controls in `e076e7b` | Feature and source baseline; not performance measurements |
| Capture Test 0.3, NEX-5R 1.03 logs | Ordinary capture, 1.558 s to ready, 719 ms camera open, 248 ms exit-to-release; Sony push-buffer surfaces report invalid even when working |
| Capture Test 0.4, owner: “This version works. The result is also good.” | Working LUT capture and acceptable result on the owner's tested camera; no new 0.4 log/file analysis yet |
| Original NEX-5R investigation | Startup and software mode selection fixed; original integrated capture failure still unresolved |
| UI source audit | Direct Canvas drawing plus some synchronous camera/settings paths; see comparison document |
| Owner's portrait-app comparison | Simpler drawing is the leading explanation to test; no controlled timing yet |

Capture Test 0.4 is a **single-shot test**, not a reusable multi-shot product
controller. Its successful capture does not establish repeated capture,
approximate live colour, all save modes, recovery, or other-body compatibility.
Its README predates the owner's latest success report; the report above is
additional evidence, not a claim that its existing validation text was updated.

## Plain UI design

- Flat, opaque fills; one rectangular selection highlight; fixed row geometry.
- Single-pass text on contrasting backgrounds rather than outlined/shadowed text.
  Cache text measurements and row layouts until their content or geometry changes.
- Shallow widget layouts or a small Canvas view, selected by measurement. Native
  firmware rendering is useful only where it actually reduces cost and complexity.
- No gradients, rounded-card decoration, transitions or negative-to-colour animation
  in the planned UI. Show real processing stages, elapsed time and a static preview.
- Redraw changed rows/readouts/overlay regions, not the whole screen on every event.
  Avoid per-frame object allocation and keep idle pages idle.
- Keep functional images: LUT reference, current-shot review and gallery photos.
  Preserve focus/grid feedback, all settings and camera-configured controls.
- Measure visual simplification separately from moving blocking operations, then
  combine both improvements. Do not trade image quality or functionality for speed.

## Proposed architecture

Use Java 7 / Android API 10 and C++11, with the existing toolchain and release
package checks. No dependency on modern Android UI libraries is needed.

Target layout (capture/session/build/tests and a placeholder settings shell exist;
library/gallery and real settings editors below are still planned):

```text
pmca-lut-camera-lite/
  README.md                    # project entry and documentation links
  docs/                        # plan, milestones, comparison and reuse matrix
  src/org/paulyang/pmcalutlite/
    LibraryActivity.java        # library, import, options
    CaptureActivity.java        # viewfinder, settings, processing/review
    GalleryActivity.java        # camera-free browsing/deletion
    CameraSession.java          # session state and camera command ownership
    InputRouter.java            # contextual keys/dials; no camera RPC
    ...                        # selected, adapted reusable components
  res/                         # layouts/strings/simple drawables
  native/                      # build wrapper/JNI namespace for GPL engine
  tests/                       # adapted behavioural and lifecycle tests
  build.sh                     # independent APK + package verification
```

Class names describe responsibilities, not an obligation to build a framework.
Use one UI implementation after the comparison; keep alternative candidates only
in the comparison prototype. Do not inherit the new Activity from
`PreJpegProbeActivity`.

### Thread and state ownership

| Owner | Responsibilities |
| --- | --- |
| Android UI thread | Focus/selection, immediate input feedback, view updates, lifecycle notifications; consumes immutable snapshots |
| Camera HandlerThread | Camera open/configure/close, exposure and focus commands/readback, callback normalization, authoritative session state |
| Capture worker | Owned RAW development, full LUT and blocking store; reports stage/result to camera coordinator |
| Library/image worker | SD scans/import, cache compilation/fitting, reference/review decoding; selected image work takes precedence over background preparation |
| Bounded log writer | Append/close log batches and export; never blocks UI/camera producers |

Add the original independent save-confirmation/index workers when M4 adds file
tracking: a blocked index query must not stop callback/file completion handling.
Create these workers on demand rather than a general task framework.

The camera/processing split is a proposal requiring M1/M2 device verification.
Open on the camera looper, record actual callback threads, and transfer callback
payload ownership explicitly. Only the capture worker touches its RAW/image
buffer. While it runs, the coordinator must not concurrently reconfigure or
release its camera/sequence. If an API requires a particular thread, serialize
that API there and measure it; keep blocking calls off the Android UI thread.

Use an explicit lifecycle such as:

`CLOSED → OPENING → READY → EXPOSING → PROCESSING → SAVING → REVIEW/READY`.

Exit/pause records a closing request; resource release follows the outstanding
operation's actual completion. Attach a session and shot ID to async results.
Discard stale display/readback results, but still release owned late buffers.
Keep “store returned”, “file confirmed” and “ready for next shot” separate facts.
Retain known completion/ownership behaviour as it is integrated, rather than
reducing everything to a single `busy` flag.

### Input and responsiveness rules

- Navigation updates highlight immediately. Do not wait for camera readback to
  move the cursor. Mark requested versus confirmed exposure values separately.
- ISO/WB selection uses latest-value coalescing (initially the existing 150 ms
  cadence), with final commit/cancel ordering. Cancel must also invalidate a
  queued preview write so it cannot overwrite the restored value later.
- Increment/decrement exposure commands preserve signed steps and reversals;
  they are not interchangeable with a latest absolute-value request.
- Capture, close, button releases and ownership events are ordered commands,
  not discardable telemetry. Remember the press-time binding for held controls.
- Snapshot camera telemetry once per update; render only changed fields. Start
  with at most 4 Hz display telemetry, while focus/input events update promptly.
- Worker-generated images carry request generations; obsolete work is skipped
  between stages and obsolete results are released. Avoid a long FIFO of fits
  delaying the LUT the user just selected.
- Cold start first displays an interactive shell, then indexes available LUTs.
  Show background readiness per entry. Prepare the chosen LUT before unrelated
  built-ins; block capture only on prerequisites for that selection.
- Persistence uses background snapshots. Where durable settings recovery must
  precede a camera mutation, await that acknowledgement on the coordinator,
  while the UI remains responsive.

### Capture foundation

First reproduce Capture Test 0.4's successful NEX-5R configuration: inherited
preview/open options, partial parameter updates, software shutter, one exposure
and one record, DefaultDevelopFilter and the complete UYVY LUT engine. Record
exact settings and map identity. Retain surface-lifecycle startup rather than
using `Surface.isValid()` as a gate on Sony push buffers.

Move to multiple captures by explicitly completing/releasing each attempt and
rearming. Compare against the unmodified 0.4 APK after each integration step.
Do not introduce original DirectShutter orchestration merely to obtain its UI.
Approximate-colour preview needs a separate tested handoff around half/full
press; the existing DirectShutter-oriented barriers are reference logic, not a
drop-in guarantee for the new software-triggered session.

Reuse the exact full-grid native engine first. Establish NEX-5R timings with
one worker and an 8 MiB cache, then tune only from measured results. Separate
RAW development, grading, store, confirmation and preview-recovery times.

### Live-colour fallback for older bodies (M3)

Use the matrix/gamma approximation where both interfaces are available. Otherwise
fit supported Creative Style, saturation/contrast and WB fine-tuning parameters
to the LUT, with original-colour preview remaining available. Recipe Lab's normal
preview demonstrates this low-overhead mechanism: it writes camera parameters,
and the camera renders the live view. This is not software per-frame LUT rendering.

Reference: Recipe Lab revision `53754b3196495e9d6c0b1f5dccbec3cf1a56fdd7`,
[`Params.preview()`](https://github.com/voxivoid/recipe-lab-sony-pmca/blob/53754b3196495e9d6c0b1f5dccbec3cf1a56fdd7/src/com/voxivoid/recipelab/Params.java#L458-L484).
Its direct-memory picture-profile feature is separate and does not list NEX-5R.
M3 needs calibration of actual parameter responses, supported-value/readback
checks and per-body/version fitting caches. It cannot assume recipe sliders
accurately reproduce an arbitrary imported CUBE. Keep exposure and sharpness
out of the initial colour fit; assess Picture Effects/DRO only if evidence shows
a benefit compatible with the capture path. Label the result as an approximation.

Snapshot the real capture baseline, including the user's WB; restore and confirm
it before capture/development, then reapply preview settings after processing.
Test that the preview look is not baked into the input and graded a second time.
M1 retains original-colour preview; this fallback is an M3 deliverable.

### Data, builds and provenance

- Pin reused files/commits and record modifications in a source manifest. The
  selected Capture Test sources are now included in the standalone checkpoint;
  original delivered-build hashes are retained in `docs/baseline/` and current
  build inputs are hashed in `SOURCES.json`.
- During development, build selected GPL native files from this repository via
  a resolved repository root, as Capture Test does. The release source bundle
  must include those files and dependencies needed by the documented build;
  it must not depend on an unrelated neighbouring checkout.
- Rename Java/JNI entry points consistently; verify exported symbols, manifest
  components, permissions and connector calls for the independent package.
- `LUTLITE/LIBRARY`, `LUTLITE/PHOTOS`, `LUTLITE/DIAG` use independent metadata. Keep
  original `SONYLUT` metadata untouched; import old LUT sources by digest and
  rebuild derived caches. Offer explicit copying of old photo records when
  gallery parity lands; do not duplicate JPEG/ARW files.
- Scan the existing card-root `LUTS`/`LUT` import folders. Preserve user source
  files, titles, deduplication and the original CUBE size/grid limits.
- New package means new private preferences. Do not promise automatic access
  to the original application's private settings or an in-place APK upgrade.
- Keep signing material in the established local location. Build distribution
  candidates in release mode and record which exact APK was camera-tested.
- Sony runtime API calls are part of this design; Sony application source,
  UI framework implementations, artwork and APK code are not reuse inputs.
  Existing project components still need source-origin review before copying.
  External maps and bundled photographic resources have separate provenance;
  see the reuse document for the unresolved packaging decision.

## Milestones and completion gates

| Milestone | User-visible result |
| --- | --- |
| M0 | Measured plain UI prototype and renderer decision |
| M1 | Independent app takes one full-LUT photo |
| M2 | Repeat shooting with original exposure/focus/native controls |
| M3 | Full LUT library, import and approximate live preview |
| M4 | Save options, review, gallery and diagnostic settings complete |
| M5 | Performance/parity acceptance and distributable build |

Each milestone is split into checkable work packages with dependencies and
completion criteria in [MILESTONES.md](MILESTONES.md). That file is the source
of truth for progress; this document describes the architecture.

## Verification strategy

- **Host:** adapt the relevant existing product/capture/compatibility/cache/fit
  suites to the new package and actual coordinators. Test async races, callback
  reordering, commit/cancel, stale images and buffer ownership, rather than
  merely asserting class names or copying the implementation into tests.
- **Numerical:** generated LUTs/images, reference-engine equality, stride and
  crop guards at full target dimensions. Reference thumbnail colour/orientation
  and final processed pixels are separate checks.
- **Build:** Java 7, API10 runtime references, DEX035, ARMv5/ARMv7 as appropriate,
  JNI exports, release manifest, v1 signature and zip alignment.
- **On-device UI/lifecycle:** physical keys, touch where present, focus, display
  aspect/colour, pause/resume and measured input-to-visible response.
- **Real capture:** separate evidence for saved files, output appearance,
  repeated shots, save modes and restoration. Host passes are not real photos.

## Decisions to resolve during implementation

The project name, `org.paulyang.pmcalutlite` package, launcher label and `LUTLITE`
data location are established by the standalone M1 implementation. They are no
longer unanswered setup decisions.

M1's local test build retains the working 0.4 Ilford/MAP6 asset pair. MAP6 is
1680 bytes of non-ELF memory-layout data, installed under a `.so` name for service
access, not loaded as executable code. The provenance and separate unresolved
public redistribution terms are recorded in [PROVENANCE.md](PROVENANCE.md).
Before product distribution, confirm the intended licensed LUT/reference set.
The planned native-settings preview fallback does not use direct-memory ISP
patching from Recipe Lab.

Startup correction 0.1.1-m1: reuse the original platform/pixel/revision selector
and add MAP24R1 data for A7 II; extract the LUT to SD instead of private cache.
The first 5R device log includes both startup ENOSPC failures and one completed
graded store call. Full device acceptance remains pending; see [M1_BUILD.md](M1_BUILD.md).
