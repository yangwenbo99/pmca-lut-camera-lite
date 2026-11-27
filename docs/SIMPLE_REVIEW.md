# Simple review trial: 0.1.11-review1

VersionCode **12**, package `org.paulyang.pmcalutlite`, same development signing
identity. The owner requested this alternative after the DIAG1 observations in
[review diagnostics](REVIEW_DIAGNOSTICS.md). This is a preview implementation
trial, not the earlier measurements-only build. Initial owner observations are
recorded below; complete lifecycle/timing acceptance remains open.

## Cleanup checkpoint: 0.1.12-m1

At the owner's request, the next build retains the functional thumbnail handoff
and fitted Canvas view, but removes colour bars, Java pixel/display probes,
geometry logging and review-only timing instrumentation. The review area reclaims
the bars' 80 pixels; normal capture/lifecycle/cache/stage logs remain. Diagnostic
code is excluded from the progress commit. The local pre-cleanup source snapshot
is `results/review1-before-cleanup.tar.gz`; prior APKs remain in `dist/`.

Sections below describe the historical Review1 trial and its observations, not
diagnostics present in 0.1.12. Cleanup-build camera acceptance is pending.

The 0.1.12 release build passed Java capture/session/display/cache/log suites,
native exact-output/ARGB/cache tests and APK API10/DEX035/ARMv5/v7/JNI/signing
checks. Artifact: `dist/PMCALutCameraLite-0.1.12-m1.apk`, **3,319,896 bytes**, SHA-256
`65eae02cb7e0a61c18cfb0094cd93e7e4bf45581e6b93efa917baf797704b860`.

## Owner result and accepted compromise (2026-11-27)

The owner reports **no photo review on NEX-5R**, and **photo review with colour
bars on A7 II**. The intention was to show the review on both bodies; the absent
5R review was not an intentional speed optimization. The owner accepts this as
a practical compromise. Restoring the 5R thumbnail is therefore not a blocker
for the next functional increment.

The owner additionally confirms that **the newest tested A7 II version
(0.1.11-review1) still takes only a few seconds** to process a shot. This is direct
owner evidence, not inferred from the older 0.1.6 logs. Exact phase timings and a
matched comparison are unavailable. The owner requests **deferring the processing
speed investigation** and moving forward with functional development.

No Review1 5R journal is currently available locally, so the cause and whether
bitmap creation/drawing occurred are unknown. An absent displayed image does
not establish that thumbnail processing was skipped or that processing is faster.
The earlier DIAG1 pixel/cropping evidence describes that earlier build only.

## Requested native playback and processing speed

Investigation status (2026-11-27): no playback handoff or speed change implemented.
The performance ideas below are deferred follow-up work, not current tasks. Cache
pressure, scene/noise differences and CPU/memory differences are possible factors;
none is established as the explanation for the inter-camera speed gap.

- Physical playback is key/scan **207**, also declared as `ISV_KEY_PLAY` by
  [OpenMemories-Framework](https://github.com/ma1co/OpenMemories-Framework/blob/f8df3504d8684433a331ee869e64f67cc8be9730/stubs/src/main/jasmin/com/sony/scalar/sysutil/ScalarInput.j).
  Wiring the button into the existing deferred exit is small work. Selecting
  native playback after release is still unverified: the declared
  [DAConnectionManager API](https://github.com/ma1co/OpenMemories-Framework/blob/f8df3504d8684433a331ee869e64f67cc8be9730/stubs/src/main/jasmin/android/app/DAConnectionManager.j)
  exposes `finish()`, `finishComp()` and `registerCustomKeyInfo`, but no playback
  argument. PMCADemo's PlaybackActivity is an in-app browser, not a native handoff.
  Establish the firmware handoff protocol before changing AppInfo keys/categories.
  A request during grading/saving must wait for existing processing ownership and
  camera release before leaving the app.
- Available 5R examples: RAW development **193 / 543 ms**, LUT **21,650 / 31,468 ms**,
  store **538 / 532 ms** (0.1.9 / DIAG1). These are different shots, not matched
  benchmarks. The LUT stage dominates both; no Review1 speedup is established.
- Both shots fill the **8 MiB** YUV acceleration cache. Uncached colours fall back
  to repeated exact interpolation. Cache pressure is a concrete hypothesis, not
  yet a measured fallback rate. Current code admits pages in scan order on a cold
  cache; scene sampling/retention only runs when the cache is already full at
  `prepare()`. Both recorded shots start with zero populated entries.
- Smallest useful profiling trial: count cache-hit, newly populated and fallback
  pixel pairs per worker, reporting once per image; retain phase timings and
  record available memory/CPU information. Use a fixed scene, exposure, ISO and
  image size over repeated launches. Check instrumentation overhead before tuning.
- Candidate exact-output improvements: prioritize commonly used colours on the
  first shot, compare a modestly larger cache if memory permits, and retain the
  table between shots when repeat shooting is implemented. Verify native output
  equality and device timing/memory before adopting any change. More workers need
  evidence of usable parallel CPU capacity; a speedup cannot be assumed on 5R.
  The SD binary cache accelerates LUT loading, not this per-session YUV table.

## Implementation

1. The existing full-grid LUT pass still samples the graded UYVY rows into a
   thumbnail of at most 300×200. The sampling destination is now an app-owned
   native buffer rather than locked Android Bitmap memory.
2. The buffer's RGBA bytes are converted to numeric `0xAARRGGBB` integer values
   and copied to a Java `int[]` through JNI. The thumbnail path does not call
   `AndroidBitmap_getInfo` or `AndroidBitmap_lockPixels`. The original bridge
   exports remain in the reused native source but are not called for this review.
3. After the existing Sony store call returns, Java calls
   `Bitmap.createBitmap(colours, width, height, ARGB_8888)`, the same API used for
   DIAG1's correctly displayed colour controls. A failure to create the optional
   bitmap is logged; it does not repeat the photo save or fail the completed shot.
4. A plain custom View draws black across its area and then draws the full bitmap
   into an explicit fitted destination rectangle. It uses bitmap pixel dimensions
   directly, avoiding ImageView matrices and BitmapDrawable density scaling.
   Modern cameras retain the existing physical pixel-aspect correction; legacy
   cameras retain square Android pixel geometry.

The two diagnostic colour rows and Java thumbnail readback remain. No Sony
framebuffer or output-routing operation is added to the legacy path. Full-size
grading, camera startup, shutter control, map selection and save-call ownership
retain their existing implementations.

## Cost and measurements

At the 60,000-pixel limit, each native buffer or Java integer array is 240,000
bytes. Native sampling/packing uses one buffer in place; it is freed on JNI return,
before Java creates the bitmap. This adds approximately one small image buffer
to peak live pixel storage compared with the previous path, excluding VM copies
and object overhead. There is no additional full-resolution image pass or file read.

- `lut_done` includes `review_transport=java_argb` in its JSON and
  `review_argb_ms` for integer packing and JNI array transfer.
- `review_bitmap_created` records Java bitmap creation time after saving.
- `review_pixels` should now report opaque alpha (`255,255,255` min/max/mean).
  It still records RGB values rather than assuming the image is neutral.
- `review_geometry` records the View's parent-relative bounds, bitmap dimensions,
  destination rectangle, local Canvas clip and Canvas density on the first draw
  after image/size/aspect changes.

## Test on the cameras

Install `dist/PMCALutCameraLite-0.1.11-review1.apk` as an update after leaving the
shooting app. On 5R, take one shot and report:

- Whether the shutter still fires and the saved photo looks correct.
- Whether the photo review is correctly coloured and shows the whole frame.
- Whether live view still appears between the photo and colour bars.
- Whether both colour rows still look correct.

Repeat on A7 II to check its previously correct UI. A written visual report is
sufficient; a screen photograph is optional. Copy `LUTLITE/DIAG/TEST0.TXT` and
`TEST1.TXT` if available for the pixel, geometry and timing measurements.

The previous DIAG1 APK remains in `dist/`. Its exact source inputs, tests and
field-analysis documents were also preserved locally under
`results/diag1-before-simple-review/` before this implementation. The committed
0.1.9 baseline remains `346fff1`.

## Host/build checks

The build runs generated-fixture tests for numeric ARGB channel order/alpha,
sampling across the complete thumbnail, buffer bounds and byte-identical graded
full-resolution output. Java pipeline tests check that bitmap creation happens
after store return and that bitmap failure never causes a second save. Geometry
tests cover the 5R's 640×272 review region, portrait/landscape inputs and modern
physical pixel-aspect correction. The existing capture/lifecycle/cache/display
suites and APK verification also run. These checks do not establish firmware
Bitmap semantics or physical-screen correctness.
