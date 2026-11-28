# SD LUT library — 0.1.32-luts

VersionCode **33**. Default: **slay Neon**, 33³, CC BY 4.0, by slay.
The [optional collection](../optional-luts/README.md) includes all five slay looks
and all five GTG LUTs (CC0). Only Neon and the resized sample photograph enter the APK.
The previous Ilford file has been removed from current assets and packaging.

## Copy and select

1. Copy chosen `.CUB` files to `LUTLITE/LUTS/` at the root of the SD card. Use the
   supplied 8.3 names. Other compatible `.CUB` / `.cube` files are also supported,
   case-insensitively, subject to the camera's filename support.
2. Open **Settings → LUT & output → LUT selection**. Opening scans this directory,
   without recursion. **Rescan LUTs** repeats discovery; no import/copy step is needed.
3. Wheel/up/down moves the highlight; left/right pages. Seven entries fit on a page:
   filename and optional `TITLE` on the first line, first `#` comment on the second.
   An asterisk marks the active look.
   The built-in entry remains available even when the SD source directory is empty.
4. OK or tapping a row loads the look and saves its identity in `LUTLITE/CONFIG/APP.CFG`.
   Failed loads leave the active handle and saved selection intact. If only the SD
   preference write fails, the loaded look remains active and the UI offers retry.

The parser accepts ordinary 3D CUBE tables, 2–65 points per axis, and optional domains.
Use developed-RGB looks rather than Log/scene-linear transforms needing a different
input colour space. Sample previews illustrate the look, not exact predictions for
every camera creative style, white balance or scene.

## Generate and preview

| Contextual key | C1/C2 cameras | NEX-5R |
| --- | --- | --- |
| Generate highlighted LUT | C1 | Soft key B (lower-right of LCD) |
| Preview highlighted LUT | C2 | ▶ playback |

Touch buttons provide both actions too. Generate reuses a valid cache and does not
activate the highlighted look. Preview loads/caches the highlighted LUT and applies
it to the bundled 640×427 sample without changing the shooting LUT. Since 0.1.33,
**arrows/wheel browse previous/next LUT**, **OK or C1/soft key B selects the displayed
LUT**, and **C2/playback toggles original/graded**. Touch Previous/Next, Select and
Compare buttons provide the same actions. Navigation stops at the first/last LUT
and skips utility rows. MENU returns to the list; a late preview cannot reopen it.
If loading the next LUT fails, the previous image stays labelled and Select still
applies that displayed look. See [preview changes](PREVIEW2.md).
The image is fitted without crop,
with pixel-aspect correction. Photo credit: **Paul Yang — CC BY-NC-SA 4.0**; full
[asset notices](../ASSET_LICENSES.md) are also in the APK and the JPEG's EXIF.

**Cache all LUTs** visits the built-in look and each discovered source, one at a time,
reusing valid caches and reporting progress, success count and failures. A malformed
file does not stop later files. MENU can leave during a job; cache-all stops between
files. An in-flight native load is allowed to finish, and stale previews are discarded.
The previously active shooting look remains selected throughout cache-all.

**Clear all caches** is available in the browser, LUT & output, and Tools. It removes
Lite's SD cache and private cache, including obsolete Ilford derived copies. It keeps
`LUTLITE/LUTS`, `LUTLITE/CONFIG`, photos and diagnostics. The in-memory active LUT remains
usable; generation/selection/startup rebuilds missing files when needed.

## Cache and lifecycle contract

- Source SHA-256 is computed before loading. Cache names are eight hexadecimal
  digits plus `.BIN` under `LUTLITE/CACHE/`; publication uses the matching `.TMP`.
  Native validation checks the **full** SHA-256, binary version, dimensions and CRC.
  A filename-prefix collision causes a rebuild, never reuse of the wrong look.
- Valid binaries bypass text parsing. Missing, stale or corrupt binaries rebuild
  from the source. A second source digest rejects files changed during preparation.
- Loading, generating, scanning and sample grading use the processing worker.
  Capture and LUT operations cannot own the pipeline concurrently. Close waits for
  the current LUT operation before releasing native handles and the camera.
- All source extraction/compilation and cache deletion use the existing cache lock.
  Clearing disk caches cannot invalidate an already loaded LUT.
- The LUT submenu inherits held-key release and half-press dismissal behaviour.
  The dismissing shutter gesture is consumed until release; it cannot trigger a shot.

## Soft key B correction

OpenMemories Scalar API declarations identify `ISV_KEY_SK2=513` and `ISV_KEY_PLAY=207`.
The app previously omitted 513 from candidate controls. It now routes soft key B
through the existing native logical/custom-assignment reader while shooting, and
shows it in assignment inspection. A reported Focus Magnifier/MF Assist assignment
therefore follows the existing native magnifier implementation. LUT-menu shortcuts
are contextual. Physical 5R verification and its assignment readback remain required.

## Verification

Host checks cover discovery/metadata, source identity, 8.3 names, directory boundaries,
config preservation, selection failure/handle ownership, generate/preview isolation,
preview-allocation failure, capture exclusion, job failure recovery and deferred close.
Native tests parse every curated LUT, round-trip its binary and compare numeric ARGB
sample grading with the same RGB engine. Release checks pin Neon/sample hashes,
assert exactly one LUT is in the APK and verify JNI symbols and signing.

Camera acceptance: browse both collections, preview and select several looks, shoot
repeatedly, relaunch to check selection, test warm/corrupt caches and cache-all, clear
caches while a look is active, and test MENU/half-press/exit during generation. On 5R
also confirm soft key B activates native MF Assist outside the browser.
