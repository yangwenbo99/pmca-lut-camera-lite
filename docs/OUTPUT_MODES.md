# Original JPEG and RAW companions — 0.1.35-output

VersionCode **36**. **MENU → LUT & output** includes **Save original JPEG** and
**Save RAW**. Both default to Off. The graded JPEG remains the main output.
Enabling either toggle switches the other off. The owner accepted mutually
exclusive extras rather than a new investigation of three-file capture.

Changes are accepted only while the camera is idle, apply to the next exposure,
and persist as `save_original_jpeg` / `save_raw` in `LUTLITE/CONFIG/APP.CFG`.
If an SD write fails, the session choice remains applied and pressing either
output toggle retries saving it. Size/LUT updates preserve output preferences.
Native camera image size, quality and exposure settings remain camera-sourced.
The temporary native `storage-fmt=jpeg` override is restored at session close;
RAW companions use the develop API rather than changing that override to rawjpeg.

## Original JPEG

One exposure declares `RECORD_COUNT=2`. The developed, ungraded image is stored
with `release_source=false`; after that call returns the retained buffer is
LUT-graded and stored with `release_source=true`. Both JPEGs use Sony's ordinary
DCF naming/indexing. The original therefore means the camera-developed image
before this app's LUT, including native development settings.

This follows the GPL original LUT Camera's retained-image paired-save contract.
Named-receipt checks are best-effort; legacy firmware can defer publication until
the second record. The first store's return is used as the encode handoff, as in
the upstream overlap path. Actual original-pixel preservation on A7 II/5R still
needs camera testing; host doubles cannot establish firmware encode timing.

If grading fails after the first store, the second declared record is drained
with the available image and reported as a fallback. A failure before any image
exists does not attempt two speculative RAW stores and does not rearm. An uncertain
store is never retried. A retained image involved in a failed first store is held
until sequence teardown rather than released under a potentially active encoder.

## RAW

One exposure declares `RECORD_COUNT=1`. Before development executes,
`DefaultDevelopFilter.setRawFileStoreEnabled(true)` requests the RAW companion
and its readback is checked. The filter owns the RAW source. The single final
graded-image store requests JPEG plus its associated ARW. No separate post-develop
`storeImage(RawData)` is issued for this mode.

The API sequence comes from the GPL original LUT Camera's
`android/capture/PreJpegProbeActivity.java` and its `docs/STATUS.md`: on A6300 2.01
the companion path wrote same-number ARW/JPEG, whereas a separate RAW store hung.
That is upstream evidence, not A7 II/5R verification. This app confirms JPEG
receipts where available and logs RAW as requested; it does not claim independently
validated ARW contents or filenames.

## Verification

Host regressions cover preference defaults/exclusivity/preservation, next-shot
record-count changes, repeated-shot registration, busy/closed changes, RAW ownership,
original-before-grade ordering, second-record fallback, refused RAW requests, and
no retry after uncertain first/second stores. Android UI compilation and the full
Java/native suites are required. Device acceptance remains pending.

For camera testing: try each mode, repeat captures, switch back to graded-only,
and exit/relaunch to confirm persistence. Inspect the original and graded JPEGs
in playback/on a computer, and check that RAW mode creates a readable ARW from
the same exposure. The readability-only checkpoint APK remains
`dist/PMCALutCameraLite-0.1.34-readable.apk` (commit `9b002ce`).
