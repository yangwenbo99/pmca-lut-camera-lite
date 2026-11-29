# M1 source and asset provenance

Original implementation: GPL-3.0-only, as in the repository `LICENSE`.
No Sony application Java/C++ implementation, XML layouts or artwork is copied
into Lite. Reflection calls existing Sony firmware interfaces.

| Input | Use and changes |
| --- | --- |
| `capture-test` 0.4, independently authored GPL source | Working sequence/open/options/partial-setting protocol, single-shot lifecycle and exit; Lite separates the coordinator and processing worker and adds an owned static thumbnail |
| `capture-test` `Exit`, `Journal`, `LogWriter` | Compiled from selected source with package relocation; logger thread renamed. Behavioural log tests also run against the relocated classes |
| Original `android/platform/SonyGraphicsPrecision.java` | Original GPL runtime-interface wrapper; package relocation only |
| Original `android/capture/CaptureMemoryMap.java` | GPL exact platform/pixel/revision selector. Bundled-map hash enforcement removed; size checks retained. Two bundled entries generated from `config/capture-maps.json` |
| Original `native/core`, `lut_cache`, `uyvy`, `device_memory` and headers | Compiled directly; JNI entry symbols renamed by build definitions. Exact full-grid engine, one worker, 8 MiB cache; bounded thumbnail generated in the grading pass |
| New Lite Activity/coordinator/tests | Independently implemented plain English UI and async integration |
| Original `android/storage/JpegPreview.java` and `android-tests/JpegPreviewTest.java` | GPL MPF/EXIF reader and synthetic fixtures adapted for 0.1.37 gallery trials; English errors, compact formatting, package relocation and expanded orientation cases |
| Lite `DisplaySession` and startup correction (0.1.4) | Existing Lite reflection wrapper moved to UI ownership; ordering and explicit default registration follow the original GPL app. No Sony application implementation copied |
| API-specific startup and SD cache (0.1.5) | Capture Test 0.4 automatic-preview/null-default protocol for Sony API 0/1; platform parser follows the original GPL `CaptureJpegQuality`. Existing GPL native compiled-LUT loader; independently implemented cache deletion/UI |
| Canonical maps and modern pre-registration setup (0.1.6) | Restores Capture Test/Lite 0.1.0 canonical file resolution; modern open defaults follow GPL `PreJpegProbeActivity.open`, full parameter writes follow GPL `CameraExposureDriver.write`. No Sony-developed application code copied |
| Legacy initialization rollback (0.1.7) | Camera-before-LUT and RAW-before-display ordering from the preserved GPL Lite 0.1.0 build and its successful 5R journal; UI-thread display acknowledgement independently implemented. No Sony application code copied |
| Early graphics and startup input correction (0.1.8) | Restores Lite 0.1.6 graphics-before-camera order while retaining legacy camera-before-LUT loading; independently implemented receive-time input gate and regression tests. No Sony application code copied |
| Plain legacy display (0.1.9) | Removes Lite-only Sony graphics overrides on API 0/1 to follow Capture Test 0.4's plain Android output approach. Independently implemented display selection/tests; no Sony application code copied |
| Review diagnostics (historical 0.1.10-diag1) | Independently implemented read-only Java bitmap sampling and generated Canvas/Bitmap swatches. Diagnostic source is archived locally and excluded from the 0.1.12 progress commit; historical observations are retained in docs |
| Simple review trial (0.1.11-review1) | Independently added numeric-ARGB JNI handoff and Java-created bitmap using the existing GPL fused sampler; explicit fitted Canvas view replaces ImageView scaling. Native processing algorithms and camera/display startup remain unchanged; native bridge and tests are extended |
| Review cleanup (0.1.12-m1) | Retains the functional numeric-ARGB handoff and fitted Canvas view, removes review-only diagnostic controls/probes/timings, and reclaims the colour-bar area. No Sony application code copied |
| Settings comparison (0.1.13-menu1) | Independently implemented shared placeholder model, fixed widget/Canvas rows, contextual input/release routing and opt-in bounded timings. Sony key values follow the original GPL UiKeys/ControlLayout interface mappings; no Sony application implementation copied |
| Repeat/readback stage (0.1.14-controls1) | Independently extended repeat-shot ownership, callback generations and rearm; native protocol interpretation/readback formatting adapted from original GPL SonyControlAssignments, CameraInputs and CaptureReadout. Icons are independently drawn Canvas/Drawable geometry, not extracted artwork |
| Screen geometry (0.1.17-geometry1) | Independently implemented model matching and geometric icon correction. Rear-LCD facts and PMCA compatibility are documented with sources in [SCREEN_GEOMETRY.md](SCREEN_GEOMETRY.md); no Sony application code/artwork copied |
| Shooting controls (0.1.23-controls2) | Original GPL `ParameterDriver`, `ManualExposure`, `NativeSettings`, `FocusControls`, `ControlLayout`, `SonyControlAssignments`, `SonyCameraFunctions`, `CameraExposureDriver`, `CameraControlDriver`, `CameraInputs`, `FocusMagnifier`, `CameraFocusMagnifier`, `CaptureStoreEvents` copied from the same upstream revision into `android/capture/`; English labels and legacy partial-write adaptation. Build relocates their package. `ManualExposureTest` is reused against relocated classes |

0.1.24 also adapts GPL `FocusFeedback` from the same pinned revision. Native AF
callback metadata follows the original GPL `FocusNotifications` protocol; Lite's
`ViewfinderState`, `ViewfinderOverlay` and resume gate are independently implemented.
Grid API signatures/constants come from public OpenMemories metadata, not Sony
application implementation/artwork; see [0.1.24 notes](CONTROLS3.md).

0.1.26's Fn grid and HOLD indicator are independently implemented widgets/Canvas
text. Fn assignments and flexible-spot size method/constant declarations use public
OpenMemories metadata, linked in [Fn notes](FN_MENU.md). The existing GPL focus
controller/driver is extended for staged size, point and session restoration.

Lite's `ShootingControls`, `ControlPanel`, `ControlEditorView`, `StoreReceipt` and
worker/input integration are independently implemented. All reused controls are
owned by the camera worker rather than the original UI owner. Reused `Memory` and
`NativeSettings.Pending` serialization helpers are not connected to storage: Lite
passes empty memory objects and no prior-session native snapshot. The delivered
source manifest includes every reused control source and its modified-file hash.

Readback references were inspected in the original repository at HEAD
`e1829c9ce02f441e4c2c9a49f1ee6d6d0aad375a`; file hashes identify its actual local inputs:

| Original `android/capture/` file | SHA-256 |
| --- | --- |
| `SonyControlAssignments.java` | `6bf5e0ac049be88b503fccb20dcb0107c3bdcd9bd4e3c727648184423642d042` |
| `CameraInputs.java` | `d88e62bc6970a2d0effe78a36d4476b6eef6988e2e25023616a5362003c337c5` |
| `CaptureReadout.java` | `2e90015dafcf2ae88053df93a43e729925d850d3b5e440b0dca0ad2fc0148291` |

Physical labels were cross-checked against OpenMemories-Framework's ScalarInput
declarations at `f8df3504d8684433a331ee869e64f67cc8be9730`: 532 is AEL, 533 AF/MF,
632 Preview, 622/623 Custom 1/2. These are protocol declarations, not copied Sony
application implementations. The older menu candidate's local source snapshot is
`results/menu1-before-controls.tar.gz`.

Every build includes `assets/SOURCES.json`: source commit **and individual
working-tree file hashes**, including the Capture Test baseline. The adjacent APK
JSON contains the same manifest. The commit is not claimed to contain uncommitted
Capture Test or Lite files. Build inputs use paths within this repository; source
distribution must include the listed reused sources and dependency instructions.

## Gallery sources

Gallery reuse is from the same original repository revision
`e1829c9ce02f441e4c2c9a49f1ee6d6d0aad375a`. Original file SHA-256:
`JpegPreview.java`: `681d3b705c6653c8c6fccbb1dcf8b4b6a22052d031d9279c4c34ceef00d6213b`;
`JpegPreviewTest.java`: `838bb76e630fb0c4869ce148080358102ff2f4f5d8429a237d01a3744b4b539a`.
Gallery UI, worker integration, discovery and zoom geometry are independently
implemented. Sony index/screen-nail signatures follow the original GPL
`SonyPhotoPreview`; no Sony-developed viewer, layouts or artwork is copied.
`SOURCES.json` records `gallery_mode` and `version_name` as well as source hashes.

Bundled `SLNEON.CUB`, `SAMPLE.JPG` and memory maps are not restricted to fixed
content hashes. Replacing those build inputs does not require updating hash
constants. Memory-map sizes must still match the catalog. The bundled LUT is
refreshed from the installed APK when loaded; editable SD LUTs belong in
`LUTLITE/LUTS`. Compiled LUT caches still use the actual source content hash and
their own checksum to detect stale or damaged cache data.

## Calibration sources

The 0.1.44 calibration plan, manifest, UI and lifecycle integration are independently
implemented GPL project code. Native colour parameter names/ranges and the
magenta-positive WB convention were cross-checked against public
[Recipe Lab Params.java at 53754b3](https://github.com/voxivoid/recipe-lab-sony-pmca/blob/53754b3196495e9d6c0b1f5dccbec3cf1a56fdd7/src/com/voxivoid/recipelab/Params.java).
No Recipe Lab implementation, native-memory patching code or Sony application
implementation/artwork is included in this change. Capture/development uses the
existing Lite/GPL pipeline described above.

`tools/calibrate.py`, the offline annotation page and synthetic checker tests are
independently implemented GPL project code. Workstation dependencies are NumPy,
OpenCV and Pillow/LittleCMS, installed separately rather than bundled into the APK.
Synthetic test colours are illustrative, not certified checker reference data.

0.1.48's supplementary capture design and analyzer extension are independently
implemented project code. The seven additional style identifiers come from the
owner's A7 II parameter manifest. Monochrome/Sepia response tables must come from
new measurements; no synthetic response is substituted into the bundled profile.

0.1.50 supersedes the six-style bundle with the owner's RUN0003 fitted candidate
(`config/A7II-FIT.json`). Its source/hash identifies the complete model, explicit
startup exclusions, remaining CV failures and the owner-authorized linear estimate
for obstructed Neutral contrast −3 (shot 74). The estimate is labelled as synthetic
and derived only from that run's Neutral −2/−1 captures. The reusable fitter,
review recipe and exporter are included in the source hash manifest. LTCAL002
stores the fitted interaction coefficients and tonal WB without substituting old
run tables. See [test-profile provenance](LIVE_PREVIEW_TEST.md).

## Live-preview sources (0.1.46)

The original GPL LUT Camera repository at observed HEAD
`e1829c9ce02f441e4c2c9a49f1ee6d6d0aad375a` supplies the matrix fitter, profile parser
and runtime gamma driver. Actual source-file hashes (including upstream local work):

| File | SHA-256 |
| --- | --- |
| `native/preview_fit.cpp` | `1dd4d9ad2fa0c315c8f93a557eb831bc77a812473e0a4ec183704fe8d3b58cd9` |
| `native/preview_fit.hpp` | `7a2e9beceed3a8b761b3e0d4792933314dc07532a78a9fa567e5a05951afec1e` |
| `android/preview/NativePreviewProfile.java` | `907e6a40f349823fa10d8dd4def0c55ff67a1a8e829e70ef498bf9436fb1d1af` |
| `android/preview/CameraNativePreviewDriver.java` | `8c57b98cd1839b8ab2d5b02fb5c41c29ca83dc458deb522068ccd3405efc942a` |

The native fitter is copied unchanged; Java packages are relocated and the driver's
old session-interface declaration is removed. Lite adds the loaded-handle JNI entry,
per-style response fitter/exporter, transactional owner, worker/barrier integration,
preferences/UI and regression tests. The original GPL `PreviewCaptureBarrier`
informed the restore/new-preview-notification ordering. No Sony application code
or artwork is included.

`config/A7II.json` is the reviewed numerical response derived from the owner's
RUN0002 JPEGs (source SHA-256
`515eeacea76da555efd1b1a24616da6f9d45eb38e608d464fa3b4ba716f5a759`). The original
rejected report is preserved locally. `tools/export_calibration.py` generates
`android-assets/A7II.CAL` (35,078 bytes, SHA-256
`1255c71772788c424e0e3122135e872a60f3893cd3d5dc265c6ce80b386b6282`). These are
measurement tables/provenance, not checker artwork or a certified reference table.
The APK source manifest hashes both artifacts and both calibration tools.

## Current LUT and sample assets

0.1.32 replaces Ilford with **slay Neon** from `slaycamera/luts` revision
`a1709044efe115640dde1dee17d4185fc059af0d` (CC BY 4.0). The optional collection also
contains GTG LUTs from `darkyboys/gtgluts` revision
`200a50cbe4e07ce5ceef3774f381edb770048bf4` (CC0 1.0). Numeric tables are unchanged;
8.3 filenames, titles and comments are edited. Original/distributed digests are in
`optional-luts/SOURCES.json`. A 640×427 derivative of the owner's `_DSC8044.JPG` is
bundled with permission under CC BY-NC-SA 4.0, credited to Paul Yang. See
[asset notices](../ASSET_LICENSES.md) and the [workflow](LUT_LIBRARY.md).

Soft key B routing adds the OpenMemories protocol declarations `ISV_KEY_SK2=513`
and playback `ISV_KEY_PLAY=207`; it reuses the existing native assignment reader.

## Historical baseline assets (through 0.1.31)

M1 retains the owner's successfully tested 0.4 asset pair; 0.1.1-m1 adds the
original LUT Camera's A7 II-compatible map fallback:

- `ILDEL400.CUB`: Ilford Delta 400, 25³,
  SHA-256 `9ccfbd2b30600dd2aaa8d8866c63c1ccfe29317de545b37dcbf32e14c4389bc0`.
- MAP6: 1680-byte Sony-origin memory-layout configuration,
  SHA-256 `eb71c58665c1441e9d1dac024711bc86ce56705cf300e367e222a4dc5b59ce6b`.
  This is not an ELF executable/library; the `.so` packaging name makes Android
  install it where the camera service can read it. It is not loaded as code.
  Its provenance remains `config/capture-maps.json`; original authorship and
  redistribution terms are not changed by renaming or bundling it.
- MAP24R1: 1860-byte Sony-origin memory-layout configuration,
  SHA-256 `843b70399744074e9544d69982d8b37964747f9c93f907389c3c7b9efb759ee0`.
  Same non-ELF/data-only handling and provenance as MAP6. Installed filenames are
  `libMAP6.so` and `libMAP24R1.so`; neither is loaded as code. Suitable matching
  `/system/etc/memmap` tables take precedence through the original selector.

M1 retains the configuration-data dependency of the accepted capture baseline;
it does not import Sony application code. Public asset redistribution terms
remain as documented in the repository `ASSET_LICENSES.md` and
`THIRD_PARTY_NOTICES.md`; this build does not assert new licenses for the LUT/map.
Those notices and the GNU STL runtime notice are included in the APK. No reference
photograph or Sony application resource is packaged. Host image/LUT correctness
tests use mathematically generated fixtures, not the bundled LUT or user photos.

Recipe Lab is an interface/behaviour reference for the planned M3 parameter-based
preview fallback. No Recipe Lab code or direct-memory ISP patch is used in M1.
