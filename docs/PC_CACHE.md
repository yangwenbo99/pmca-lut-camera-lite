# PC cache builder — 0.1.53-live6

The desktop utility generates **compiled CUB binaries**, **Creative Style fits** and
**matrix/gamma fits** in the same formats used by the camera app. The generated files
can be copied into SD `LUTLITE/CACHE`, or generated there directly with the card in a
PC reader. Keep the original `.CUB`/`.CUBE` files: the app uses their content hashes
to locate and validate caches.

## 1. Export the camera information

Install `dist/PMCALutCameraLite-0.1.53-live6-embedded.apk`. In the app select:

**Settings → LUT & output → Export camera info**

Wait for the exported-path message. The file is:

```text
LUTLITE/CONFIG/CAMERA.INF
```

This single, checksummed binary file contains:

- Camera model/platform/firmware identification, where available.
- The **exact active calibration binary**, including a custom `CAMERA.CAL` if loaded.
- Detected supported styles and their relevant control values/ranges.
- Matrix/gamma support and cache/fitter version identifiers.

This action explicitly refreshes capabilities: the app probes styles on its camera
worker and restores the original settings, then writes the export on its processing
worker. No LUT fitting is required for export. Repeat the export if calibration, camera/firmware, relevant capability
restrictions or fitter versions change. Export in the shooting mode you intend to
use; some styles/control ranges may be unavailable in other modes. Exposure readings
and instantaneous AWB results are not exported as fitting inputs.

Normal Creative Style preview and batch caching **reuse this capability record**
when the camera identity, calibration and relevant mode settings match. If the file
is missing, the app scans and saves `CAMERA.INF` at startup before Ready, even with
preview Off. Existing files skip that startup scan; subsequent style use checks
compatibility. Changing exposure readings, the starting style,
contrast/saturation or WB offsets does not by itself require another scan. Changing
the shooting mode, WB preset or other recorded processing-mode context can require
a refresh. Snapshots without explicit bounds for active controls are re-probed because
their fixed current values may have changed. Actual preview application still checks
camera readback. Use **Export camera info** to force a fresh scan if needed.

## 2. Generate caches on the PC

Run from this repository. Requirements: **Python 3.8+, JDK 17+, and clang++ or g++**
with C++11/pthreads support. Linux, macOS or Windows through WSL are suitable; native
Windows is not currently supported. No Android SDK/NDK, NumPy or SciPy is required.
The utility builds its small host helpers in `out/pc-cache` on each invocation.
It respects `JAVA_HOME` and `CXX`; the repository's bundled JDK is used when present
and `JAVA_HOME` is unset.

Example with the SD card mounted at `/media/CARD`:

```sh
python3 tools/cache_luts.py \
  --camera-info /media/CARD/LUTLITE/CONFIG/CAMERA.INF \
  --luts /media/CARD/LUTLITE/LUTS \
  --output /media/CARD/LUTLITE/CACHE
```

The utility scans the specified LUT directory nonrecursively for `.CUB` and `.CUBE`
(case-insensitive). It also includes the app's built-in `slay Neon` LUT automatically.
For a staging workflow, use a local output directory and copy **its contents**, including
the `STYLES` and `MATRIX` subdirectories, into SD `LUTLITE/CACHE` afterward. Do not copy
the export to `CAMERA.CAL`; `CAMERA.INF` is an information snapshot, not a calibration
override.

Inspect the exported information without generating caches:

```sh
python3 tools/cache_luts.py --inspect /media/CARD/LUTLITE/CONFIG/CAMERA.INF
```

Compile only CUB binaries, without camera information or any preview fitting:

```sh
python3 tools/cache_luts.py --binaries-only \
  --luts /media/CARD/LUTLITE/LUTS \
  --output /media/CARD/LUTLITE/CACHE
```

Both operations retain valid existing caches and rebuild missing/corrupt ones.
Each LUT reports generated/reused results. A bad LUT is reported and other LUTs
continue; any failed LUT produces a nonzero exit status. Version-incompatible or
damaged camera information is rejected before generating files. If the camera
exports no calibrated styles or no matrix support, that preview method is skipped
with the capabilities shown in the report; binary compilation still works.

## 3. Use the results

Return the SD card to the camera and reopen the app. Select a LUT and preview mode.
The app checks the same full identities and checksums as for locally generated
caches. Compatible files are loaded without recomputing the fit. Changed LUTs,
calibration data, style capabilities or fitting algorithms trigger the usual cache
miss/rebuild rather than applying an incompatible result.

- Compiled LUTs: `LUTLITE/CACHE/XXXXXXXX.BIN` (`SLUTB001`).
- Style fits: `LUTLITE/CACHE/STYLES/XXXXXXXX.FIT`.
- Matrix/gamma fits: `LUTLITE/CACHE/MATRIX/XXXXXXXX.FIT`.

Generated names are DOS 8.3. Full hashes are checked inside each cache even though
filenames use a prefix. The source CUBs, calibration override and app preferences are
not modified by the PC utility. **Clear all caches** also removes PC-generated caches.

Creative Style fitting still assumes **Standard, contrast 0, saturation 0 and both
WB offsets 0**. The warning icon and detailed baseline warning menu remain applicable;
PC generation does not normalize camera settings. AWB and auto exposure are allowed.

## Implementation and verification

`tools/cache_luts.py` drives `tools/CacheBuilder.java` and `tools/cache_native.cpp`.
The Java helper uses the app's actual `StylePreview`, `PreviewCache`, `CameraCacheInfo`
and `NativePreviewProfile` classes. The native helper links the production `core.cpp`,
`lut_cache.cpp` and `preview_fit.cpp`. This preserves LUT parsing, domain handling,
integer interpolation, calibration interactions and cache serialization.

Host regressions export information using the actual app method, generate caches
with the utility, and load them through the actual app pipeline with fitting calls
counted. They also compare compiled values/axes and 65,536 RGB samples against the
production CUB parser, plus exercise reuse, corrupted files and failed LUTs. Actual
camera live-preview accuracy remains subject to the existing hardware tests.
