# Gallery comparison — 0.1.39-gallery-index

Two APKs, both versionCode **40**, package `org.paulyang.pmcalutlite`, and the
existing development signing identity. Install either as an update, in either
order; they replace one another and share the SD preferences. No uninstall is
needed. The version name and source manifest identify the strategy.

| APK suffix | Preview source | Camera lifecycle |
| --- | --- | --- |
| `gallery-index-sony` | `AvindexGraphics.getScreenNail()` using the catalog's image ID at fit; full-JPEG regions when zoomed | Release capture completely, open a camera-free gallery Activity; return waits for the decoder to finish, then starts capture again |
| `gallery-index-embedded` | JPEG's MPF preview, or a bounded sampled decode of the main JPEG at fit; full-JPEG regions when zoomed | Keep the existing camera session open, block shooting while browsing, restore shooting on close |

The **Sony fit view has no file-preview fallback**, so success/failure actually
tests the Sony API. Both variants use Android's `BitmapRegionDecoder` on the full
JPEG for zoom detail. The embedded variant never invokes the Sony preview decoder.
Both list JPEGs from Sony's image database, including photos taken outside
this app; original and graded JPEGs appear as separate entries. This trial
is a single-photo browser with full-source detail zoom. There is no photo
modification or deletion.

## Database-first indexing

0.1.38 camera feedback: zooming and panning worked in both variants; the embedded
variant was more responsive between photos, but both spent seconds loading DCIM
before the first image. The implementation scanned every DCF directory and checked
each file before displaying the gallery.

0.1.39 queries `AvindexStore.Images.Media.EXTERNAL_CONTENT_URI` with
`exist_jpeg=1`, sorted by `rec_order DESC`. It reads only stable image IDs and DCF
folder/file numbers into the list. There are no per-photo filesystem checks or
metadata requests during database listing. Only the selected photo's filename is
resolved with `getImageInfo()`; that path is cached for the gallery session. The
Sony viewer reuses the listed image ID for its screen nail, avoiding a second
database lookup per photo. All index and metadata work runs on the gallery worker.

If the query fails or is unsupported, the previous DCIM scan is used and logged as
`gallery_index_fallback`. A successful empty query stays empty. The list is refreshed
on each gallery entry: newly saved/imported photos missing from Sony's database
will appear after the camera registers them and the gallery is reopened. Stale or
unavailable files report a load error; browse onward or reopen to refresh.

This removes the directory scan from normal entry; actual first-image timing still
depends on the provider, selected-photo metadata and preview decoding. Database
compatibility and timing on each camera still need testing.

API reference: [Sony image columns](https://github.com/ma1co/OpenMemories-Framework/blob/f8df3504d8684433a331ee869e64f67cc8be9730/stubs/src/main/jasmin/com/sony/scalar/provider/AvindexStore$Images$ImageColumns.j).

## Controls

- From capture: **PLAY**, or **MENU → LUT & output → Review / gallery**.
  Gallery entry is accepted by the camera worker only when idle.
- At fit: **wheel or arrows** browse previous/next photographs, stopping at ends.
- **OK** enters zoom at approximately 2× fit. While zoomed, **wheel** changes
  magnification from 1× to 32× fit and **arrows** pan. **OK** returns to fit.
- **MENU, PLAY, Back or half-press** returns to shooting. The exit shutter gesture
  is consumed until release; it must not also take a photograph.
- Touch: Previous, Zoom/Fit, Next, Retry and Back. Tap the image to toggle zoom;
  swipe to browse at fit, or pan in zoom mode.
- In the LUT sample preview, PLAY on 5R retains its existing comparison function.

At fit, the footer names the actual preview source and decoded dimensions. When
zoomed, it reports full-JPEG dimensions and detail sampling: **detail 1:1** means
the region was decoded at source-pixel resolution (display magnification remains
relative to fit). Lower zoom levels can use 1:2, 1:4, etc. to match the screen.
Portrait EXIF
orientation and mirrored orientations are applied before fitting, including the
active display's physical pixel aspect. The existing image precision requests
are used for both viewers.

## Resource and lifecycle behaviour

At most one preview request runs per gallery instance. Rapid navigation replaces
the desired photo rather than queueing all intermediate reads. Results for old
selections or closed viewers are recycled, and the old bitmap is removed as soon
as selection changes, so filenames never describe a different displayed image.
The current fit preview stays visible while a detail region loads. Zoom/pan
invalidates the old region immediately; stale results are recycled, with only
the latest requested view decoded next. Returning to fit cancels pending detail.
Retry while zoomed retries the current region without resetting zoom/pan. Failed
or unavailable region decoding leaves the preview visible and reports the error.

Each decoded bitmap is capped at a 1920-pixel long edge and 2,073,600 pixels, with
power-of-two sampling. Detail reads map the visible viewport through EXIF
orientation into an outward-rounded source rectangle, then rotate/mirror that
region for display. The decoder is opened and recycled per request, including
failure paths. Only the fit preview and current detail region are retained;
rotation can temporarily require one extra region bitmap. No whole-image
full-resolution bitmap is allocated. An embedded preview read is capped at 4 MiB.

The embedded viewer returns to capture without waiting for its file read, but
another gallery cannot open until that old reader drains. The Sony viewer waits
for its native decoder before starting a new camera session. Backgrounding the
Sony viewer drains and finishes it. Sony API availability, same-process camera
reopening, display precision and return latency still require A7 II/5R testing.

## Native-playback handoff: skipped

The owner prefers Sony's complete native viewer if a reliable round trip can be
established. This remains unverified. Public OpenMemories metadata exposes
`DAConnectionManager.finish()`, `finishComp()` and `registerCustomKeyInfo()`, but
does not specify a playback target/return protocol. PMCADemo's PlaybackActivity
is an in-app browser, not a native handoff. The app's existing Exit returns to
native camera operation but does not prove playback selection or app return.
No speculative native-handoff APK is presented as a working gallery.

References:
- [DAConnectionManager declarations](https://github.com/ma1co/OpenMemories-Framework/blob/f8df3504d8684433a331ee869e64f67cc8be9730/stubs/src/main/jasmin/android/app/DAConnectionManager.j)
- [PMCADemo PlaybackActivity](https://github.com/ma1co/PMCADemo/blob/master/app/src/main/java/com/github/ma1co/pmcademo/app/PlaybackActivity.java)
- [Earlier handoff investigation](SIMPLE_REVIEW.md#requested-native-playback-and-processing-speed)

## Camera comparison

For each APK on each body, open a landscape and portrait JPEG; note the source
and dimensions shown. Browse rapidly, zoom with the wheel until **detail 1:1**
appears, check fine text/texture, and pan to all edges. Check that detail stays
aligned with the preview on portrait images and that rapid panning settles on
the latest view. Return to fit while detail is loading, then zoom again. Finally,
return with half-press, release it, then take another shot. Repeat gallery entry
and return several times. Compare time to first photo and time back to shooting.
Retry is available for a photo not yet present in Sony's index or a failed read.

Logs: `LUTLITE/DIAG/TEST0.TXT` and `TEST1.TXT` contain capture, embedded-gallery and
Sony handoff events. The camera-free Sony viewer logs to
`LUTLITE/GALDIAG/TEST0.TXT` and `TEST1.TXT` to avoid concurrent journal ownership.
Events include `gallery_request`, `gallery_launch`, `gallery_source`, `gallery_load`,
`gallery_leave`, `gallery_drained` and `gallery_return`. High-resolution zoom adds
`gallery_region` (source rectangle, sample and orientation) and `gallery_detail`
(read duration and failure).
`gallery_index` reports the catalog source, row count and listing time separately
from `gallery_load`, which includes the selected-photo metadata/preview time.
Check these events if the initial wait remains long.

## Build and checks

```sh
GALLERY_MODE=sony bash build.sh --release
GALLERY_MODE=embedded bash build.sh --release
```

Default is `embedded`. Build the variants sequentially because the existing native
build directories are shared. Generated `GalleryBuild.java`, APK version name and
`SOURCES.json` all derive from the validated mode. APK filenames are
`dist/PMCALutCameraLite-0.1.39-gallery-index-sony.apk` and
`dist/PMCALutCameraLite-0.1.39-gallery-index-embedded.apk`.

Host tests cover MPF bounds/bytes, both TIFF byte orders, all EXIF orientation
values, missing MPF, DCF ordering/path boundaries, zoom/pan geometry, physical pixel
aspect, cross-Activity shutter isolation, and the real camera-session browse gate.
Catalog tests cover the JPEG-filtered database query and capture order, lazy path
resolution/cache, filename matching, metadata/cursor cleanup, empty indexes,
fallback on query failure, and screen-nail ID reuse without another query.
Detail tests cover all eight EXIF crop mappings, fractional/edge bounds, source-pixel
sampling and memory caps. Android test doubles exercise the actual loader's
region-only decode and cleanup on decode/rotation failures, plus the actual
viewer's coalescing, stale-result disposal, fit cancellation and close/drain order.
Actual firmware JPEG region decoding and pixel rendering require camera testing.
The full existing Java/native suites, Android compilation, APK packaging and
signing checks are required for each variant. These do not establish native
preview availability or on-camera round-trip reliability.
