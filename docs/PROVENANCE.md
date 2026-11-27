# M1 source and asset provenance

Original implementation: GPL-3.0-only, as in the repository `LICENSE`.
No Sony application Java/C++ implementation, XML layouts or artwork is copied
into Lite. Reflection calls existing Sony firmware interfaces.

| Input | Use and changes |
| --- | --- |
| `capture-test` 0.4, independently authored GPL source | Working sequence/open/options/partial-setting protocol, single-shot lifecycle and exit; Lite separates the coordinator and processing worker and adds an owned static thumbnail |
| `capture-test` `Exit`, `Journal`, `LogWriter` | Compiled from selected source with package relocation; logger thread renamed. Behavioural log tests also run against the relocated classes |
| Original `android/platform/SonyGraphicsPrecision.java` | Original GPL runtime-interface wrapper; package relocation only |
| Original `android/capture/CaptureMemoryMap.java` | GPL exact platform/pixel/revision selector and hash checks; package relocation only. Two bundled entries generated from `config/capture-maps.json` |
| Original `native/core`, `lut_cache`, `uyvy`, `device_memory` and headers | Compiled directly; JNI entry symbols renamed by build definitions. Exact full-grid engine, one worker, 8 MiB cache; bounded thumbnail generated in the grading pass |
| New Lite Activity/coordinator/tests | Independently implemented plain English UI and async integration |
| Lite `DisplaySession` and startup correction (0.1.4) | Existing Lite reflection wrapper moved to UI ownership; ordering and explicit default registration follow the original GPL app. No Sony application implementation copied |
| API-specific startup and SD cache (0.1.5) | Capture Test 0.4 automatic-preview/null-default protocol for Sony API 0/1; platform parser follows the original GPL `CaptureJpegQuality`. Existing GPL native compiled-LUT loader; independently implemented cache deletion/UI |
| Canonical maps and modern pre-registration setup (0.1.6) | Restores Capture Test/Lite 0.1.0 canonical file resolution; modern open defaults follow GPL `PreJpegProbeActivity.open`, full parameter writes follow GPL `CameraExposureDriver.write`. No Sony-developed application code copied |
| Legacy initialization rollback (0.1.7) | Camera-before-LUT and RAW-before-display ordering from the preserved GPL Lite 0.1.0 build and its successful 5R journal; UI-thread display acknowledgement independently implemented. No Sony application code copied |
| Early graphics and startup input correction (0.1.8) | Restores Lite 0.1.6 graphics-before-camera order while retaining legacy camera-before-LUT loading; independently implemented receive-time input gate and regression tests. No Sony application code copied |
| Plain legacy display (0.1.9) | Removes Lite-only Sony graphics overrides on API 0/1 to follow Capture Test 0.4's plain Android output approach. Independently implemented display selection/tests; no Sony application code copied |
| Review diagnostics (historical 0.1.10-diag1) | Independently implemented read-only Java bitmap sampling and generated Canvas/Bitmap swatches. Diagnostic source is archived locally and excluded from the 0.1.12 progress commit; historical observations are retained in docs |
| Simple review trial (0.1.11-review1) | Independently added numeric-ARGB JNI handoff and Java-created bitmap using the existing GPL fused sampler; explicit fitted Canvas view replaces ImageView scaling. Native processing algorithms and camera/display startup remain unchanged; native bridge and tests are extended |
| Review cleanup (0.1.12-m1) | Retains the functional numeric-ARGB handoff and fitted Canvas view, removes review-only diagnostic controls/probes/timings, and reclaims the colour-bar area. No Sony application code copied |

Every build includes `assets/SOURCES.json`: source commit **and individual
working-tree file hashes**, including the Capture Test baseline. The adjacent APK
JSON contains the same manifest. The commit is not claimed to contain uncommitted
Capture Test or Lite files. Build inputs use paths within this repository; source
distribution must include the listed reused sources and dependency instructions.

## Baseline assets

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
