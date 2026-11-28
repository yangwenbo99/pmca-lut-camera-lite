# Plain UI comparison and measurement protocol

Status reviewed 2026-11-27: source/API audit complete to the extent described
below; **controlled device comparison not yet run**. The
[0.1.13 menu prototype](MENU_PROTOTYPE.md) provides matched fixed Widget/Canvas
rows, shared navigation and opt-in bounded timings. It covers the first settings
comparison; original-renderer, large-library and firmware-runtime comparisons
remain open. `UI_DECISION.md` is still pending.
The owner reports both simple candidates look smooth and prioritizes simplicity
and extensibility. Widgets are recommended for menus/editors, with small Canvas
Drawables for icons/overlays; 0.1.14 adds those icons and actual readbacks. This
is a maintainability direction rather than a measured speed ranking.
This document specifies M0 of the [plan](PLAN.md).

The owner's comparison with Sony's portrait app makes **simpler drawing** the
leading hypothesis. First isolate its effect: old drawing versus plain drawing,
with the same content, input and backend workload. Then measure the additional
benefit of removing blocking UI-thread work. Sony's app is a visual/responsiveness
reference; its implementation code is not a reuse source.

## 1. What the original source shows

The source paths in this section refer to the original Sony LUT Camera repository,
not to classes already ported into the standalone Lite implementation.

| Source | Observation | Consequence to test |
| --- | --- | --- |
| `android/ui/CameraPage.java`, `onDraw`, `row`, `fit` | Direct Canvas text/shapes, text measuring/truncation and temporary rectangles; reference image is a bitmap | Rendering/allocation work may matter, but this is not a bitmap-screen renderer |
| `android/ui/PhotoHud.java`, `update`, `onDraw` | Live overlay generally invalidates the whole view; outlined live text is drawn twice; processing already uses bounded animation/partial invalidation | Measure draw cost by mode before replacing it |
| `android/app/LibraryActivity.java`, `render`, `requestPreview` | Rebuilds row models; already runs initialization/import/reference rendering on a background executor, with preview cache/generation checks | Measure allocation, queue contention and first-use preparation separately |
| `LibraryActivity.cycleSaveMode`, startup `UiFont.get` | Synchronous preferences commit / first font load on UI paths | Time these calls and move blocking preparation/persistence off input paths |
| `PreJpegProbeActivity.applySelection`, `syncDial`, `controlHost` | UI-handler paths call controls which can write/read camera parameters | Widget replacement alone cannot remove RPC stalls |
| `PreJpegProbeActivity.saveLeftSettings` | UI-delayed runnable performs `controlDriver.read()` even when preferences use async `apply()` | Async disk writing does not make camera readback asynchronous |
| `PreJpegProbeActivity.saveControlMemory` | Exposure refresh and synchronous preferences commit | Include save/exit in measurements |

These are source-level findings, **not measured attribution of the reported
lag**. The original application already moves full-LUT processing and much SD
work off the UI thread. Android widgets also use drawing/layout and can be
slower than a small Canvas view; “native” does not imply faster or GPU-backed
on Android 2.3.

## 2. Firmware interface findings

Inspected OpenMemories-Framework at
[`f8df3504d8684433a331ee869e64f67cc8be9730`](https://github.com/ma1co/OpenMemories-Framework/tree/f8df3504d8684433a331ee869e64f67cc8be9730),
including its MIT license, stub inventory and the declarations below. This is
interface information from a GPL-compatible project, not Sony application
implementation code. Stubs describe signatures; they do not prove availability
or behaviour on the NEX-5R.

| API declaration under `stubs/src/main/jasmin/` | Observed interface coverage |
| --- | --- |
| `com/sony/scalar/widget/OptimizedImageView.j` | A `SurfaceView` for `OptimizedImage`, with scale/translation/rotation and callbacks; no general list/menu/text controls in this declaration |
| `com/sony/scalar/hardware/avio/DisplayManager.j` | Output selection, display/video geometry, graphics enable and OSD output/listeners; `setOSDOutput` is marked V3+, not an arbitrary text/list drawing API |
| `com/sony/scalar/sysutil/didep/Gpelibrary.j` | Framebuffer format, update and Activity/window notifications; no menu primitives |
| `com/sony/scalar/sysutil/didep/Caution.j` | Caution mode/factor/trigger and callback methods; not evidence of an app-defined list toolkit |
| `com/sony/scalar/hardware/indicator/SubLCD.j` | Named segments/strings for a hardware indicator; not evidence of a main-screen menu renderer |
| `com/sony/scalar/sysutil/ScalarInput.j` | Native logical-input access; useful with either renderer |

**Finding:** no general firmware list/menu toolkit was found in this inspected
stub inventory. This is not proof that no other firmware interface exists.
Do not confuse Sony runtime `com.sony.scalar.*` services with reusable
`com.sony.imaging.app.*` application framework implementations.

Bounded firmware comparison: record boot-classpath/runtime class availability and public
signatures on the target body using a small independently written probe; check
any relevant additional interface documentation. Test known image/output APIs
with generated content. Do not import decompiled application classes to make
the firmware candidate work. Capture device API/version exceptions as results.
If no usable general-menu primitives emerge, record the result and proceed with
the measured plain Android renderer; M0 does not require discovering a new toolkit.

## 3. Candidates

### A — Android widgets plus a small overlay

- Shallow `ListView` with recycled rows for LUTs/settings; `TextView`, `Button`,
  ordinary confirmation dialogs and a bounded `ImageView` preview.
- Native camera preview surface beneath a small custom View for grids, AF
  rectangles and magnification position. Update only changing overlay regions.
- Use flat opaque fills, rectangular selection and single-pass text, with no
  rounded cards, shadows, outlined text or row animation. Measure
  font loading and layout with both Chinese and Latin names.
- Reconcile display pixel aspect and touch coordinates on the actual body;
  default widget geometry must not silently stretch on non-square-pixel output.

### B — firmware UI where the runtime actually supplies it

- First demonstrate app-defined text/list/selection/input if a usable menu API
  is discovered. Show the same content and actions as A before timing it.
- Separately test `OptimizedImageView` against `ImageView` for reference/review
  images, including conversion time, memory ownership, overlays and lifecycle.
- If only image presentation and OSD switching are available, B is **partial**.
  Hardware image output may be useful with A; it does not implement LUT lists.
- Do not substitute an entire rasterized menu uploaded as an image and describe
  it as firmware menu primitives. If tested, label it as such and include its
  rasterization/upload cost.

### C — minimal Canvas candidate

- Fixed rows, precomputed text/layout, one rectangular highlight and cached
  drawing objects. Invalidate only affected rows/readouts; no idle redraw loop.
- Use the same functional content as A. Preserve image previews, AF/grid marks
  and all available actions, with plain stage text and static processing images.
- Compare a stripped-down version of the existing renderer first, so the effect
  of decoration/redraw reduction can be measured independently of widgets.

### D — original baseline

Keep the original screens as the control, both in the fixed-data harness and
in the integrated app. Compare A/C against D before changing backend scheduling.
Choose the cheapest usable renderer, including Canvas if it wins.

## 4. Controlled experiment

Use one comparison harness with fixed generated content and the same navigation
model, font size, visible row count, reference dimensions and input sequence.
Then integrate the winning candidate with the same camera workload. Do not
credit a renderer for unrelated cache/backend changes.

Record old versus plain rendering with identical threading first, then plain
rendering with asynchronous camera/file work. This separates the owner's drawing
hypothesis from RPC/queue stalls. Keep results for each change rather than only
one before/after number.

Run on NEX-5R 1.03 first; repeat the winner/baseline on A6300 when available.
Record model from Sony properties (not just `Build.MODEL`), firmware, platform,
APK/source hash, card, picture size, exposure, font, display, LUT size/cache and
logging mode. Use the same card/scene/settings for each matched comparison.
Alternate candidate order to reduce cache/temperature bias.

Test scenarios:

M0 covers the fixed-data list/settings/overlay and available camera baseline.
Repeat the full scenarios below as M1–M4 add their real features, then at M5;
the UI decision does not wait for a finished gallery or import system.

1. Cold app launch and warm reopen; first visible shell, usable list, selected
   LUT ready and capture-ready are separate timestamps.
2. Navigate 10 and 100 LUTs, including page boundaries, long Chinese/Latin titles,
   empty library and rapid direction reversals; reference image cold/cache hit.
3. Import/compile/fit generated 25³ and 65³ LUTs while navigating. Confirm the
   latest selected preview is serviced rather than waiting behind all imports.
4. Open settings, scroll ISO/WB, confirm/cancel and adjust aperture/shutter/EV
   with buttons and dials. Run once with a simulated slow driver and once with
   real camera readbacks; distinguish visual response from applied values.
5. Live AF/grid/telemetry, MF magnifier, display switching where supported,
   processing feedback, review navigation and gallery deletion handoff.
6. Repeat navigation while grading/saving and while exporting logs. Include
   a test with logging disabled to quantify instrumentation overhead.

For each candidate collect at least 200 navigation events over three runs,
10 launches (cold/warm labelled) and 10 matched captures where supported.
Report median/p95/max and sample count; a handful of cold launches is not a
reliable p95, so report those individually/range as well. Use physical keys
for the final input check; injected keys are only a repeatability aid.

### Timing and memory instrumentation compatible with API10

- `KeyEvent.getEventTime()` → dispatch start → model change → draw completion,
  all on the uptime clock. Record monotonic pipeline stage durations separately.
- `System.nanoTime()` around draw/layout and blocking calls, plus per-thread CPU
  time where available; log queue wait separately from execution time.
- A short UI-handler heartbeat measures scheduling delay, including intervals
  when no redraw occurs. Measure its overhead; batch bounded logs off-thread.
- Draw completion is a **software proxy**, not proof the pixels are visible.
  Validate input-to-visible timing with an external high-frame-rate video and
  visible key action/highlight change. Record video timing resolution. This
  Android version has no modern FrameMetrics/Choreographer workflow.
- Sample Java heap, native heap and process memory at startup, peak, idle and
  after repeated cycles; include native LUT table, preview and image buffers.
  Correlate GC events and allocation spikes where diagnostics permit.

## 5. Proposed acceptance targets and decision rule

Targets below are engineering goals, **not existing measurements or guarantees**.
Revisit them explicitly if M0 demonstrates a hardware limit.

| Metric | Initial target on NEX-5R |
| --- | --- |
| Key/touch to visible selection | p95 ≤100 ms idle, ≤150 ms during import/processing; no unexplained >250 ms navigation stall |
| Camera-independent menu open/close | p95 ≤150 ms |
| UI draw/layout | p95 ≤25 ms for the comparison scenes |
| Main-thread blocking application work | No camera RPC, SD scan/decode/fit or synchronous file persistence on input paths |
| First responsive library shell | ≤1 s warm / ≤2 s cold; report LUT-ready time separately |
| Cached reference-image selection | p95 ≤200 ms; uncached preparation stays visibly pending without blocking navigation |
| Capture integration overhead | Matched median stage times within 10% of the working baseline before adding optional features; investigate larger regressions |
| Repeated-use memory | No monotonic growth after warmup across 20 shots/100 selections; report actual peaks before choosing final cache budgets |

For the reported lag, also seek at least **30% lower p95 input response** versus
the original integrated app in the offending scenario. If the original is
already under target there, report that instead of manufacturing an improvement.

Select only after measuring:

1. Reject a general-menu candidate that cannot provide arbitrary app content,
   key focus, usable geometry, lifecycle cleanup or the required source boundary.
2. Among functionally usable candidates meeting latency/memory goals, choose the
   simpler implementation. If results differ by less than 10%, treat them as
   similar unless repeated runs show a meaningful advantage.
3. Choose firmware components when a measured advantage justifies their device
   dependencies. If neither candidate meets goals, use the timing breakdown to
   address blocking work or rendering hot spots and rerun the failing scenario.

The resulting `UI_DECISION.md` should contain API availability by body,
screenshots/video references, raw-result locations, metric tables, missing
capabilities and the chosen backend. It is a future deliverable, not a decision
already made by this plan. Keep raw logs/video under local `results/`.
