# Gallery comparison — 0.1.42-gallery-thumb

Two APKs, both versionCode **43**, package `org.paulyang.pmcalutlite`, and the
existing development signing identity. Install either as an update, in either
order; they replace one another and share the SD preferences. No uninstall is
needed. The version name and source manifest identify the strategy.

| APK suffix | Preview source | Camera lifecycle |
| --- | --- | --- |
| `gallery-thumb-sony` | Grid: EXIF thumbnail first, Sony screen nail fallback. Fit: `AvindexGraphics.getScreenNail()`. Zoom: full-JPEG regions | Release capture completely, open a camera-free gallery Activity; return waits for the decoder to finish, then starts capture again |
| `gallery-thumb-embedded` | Grid: EXIF thumbnail first, MPF/sampled JPEG fallback. Fit: MPF/sampled JPEG. Zoom: full-JPEG regions | Keep the existing camera session open, block shooting while browsing, restore shooting on close |

The **Sony fit view has no file-preview fallback**, so success/failure there
tests the Sony API. The grids now share an EXIF-thumbnail fast path. Both variants use Android's `BitmapRegionDecoder` on the full
JPEG for zoom detail. The embedded variant never invokes the Sony preview decoder.
Both list JPEGs from Sony's image database, including photos taken outside
this app; original and graded JPEGs appear as separate entries. This trial
provides a thumbnail grid and single-photo browser with full-source detail zoom. There is no photo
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
- At fit: **Left / counter-clockwise** goes to older photographs, and **Right /
  clockwise** goes to newer ones, stopping at the ends. Up follows Left; Down
  follows Right except for the 5R grid shortcut. Touch Previous/swipe right goes
  older; Next/swipe left goes newer. This reverses the earlier single-photo order;
  grid movement remains spatial and zoom arrows still pan.
- **A7 II C3** enters zoom from fit, or opens the selected photo from the grid.
  While zoomed, **C3 and AF/MF–AEL** each zoom out one step (divide by 1.25),
  returning to fit at 1×. Use the wheel to zoom further in.
- Outside zoom, **A7 II AF/MF–AEL button** toggles grid/single-photo view. The existing physical
  combined-button code 638 and AEL/AF-MF aliases 532/533 are accepted in the gallery.
- **5R Down** opens the grid from fit view. In the grid, Down moves one row down;
  while zoomed, it continues to pan. These physical mappings need camera confirmation.
- **Grid** on screen opens the same 3×3 mode; it changes to **Photo** in the grid.
  In the grid, **wheel** selects sequentially, **arrows** move across columns/rows,
  **OK/Open** opens the selected photo, and **Previous/Next** changes pages.
  Tap a thumbnail to open it, or swipe horizontally to change pages. Selection
  stops at the catalog ends; the last page may contain fewer than nine photos.
- **OK** enters zoom at approximately 2× fit. While zoomed, **wheel** changes
  magnification from 1× to 32× fit and **arrows** pan. **OK** returns to fit.
- **MENU while zoomed returns to fit**, cancelling pending detail reads. Holding
  that press must not then exit the gallery; a new MENU press at fit/grid returns
  to shooting. C3 and grid-key repeats/releases are also consumed across mode changes.
- **PLAY, Back or half-press** returns to shooting from any gallery mode. The exit shutter gesture
  is consumed until release; it must not also take a photograph.
- Touch: Previous, Zoom/Fit (Open in grid), Grid/Photo, Next, Retry and Back. Tap the image to toggle zoom;
  swipe to browse at fit, or pan in zoom mode.
- In the LUT sample preview, PLAY on 5R retains its existing comparison function.

C3 uses the public `ISV_KEY_CUSTOM3` code 659 from
[ScalarInput declarations](https://github.com/ma1co/OpenMemories-Framework/blob/f8df3504d8684433a331ee869e64f67cc8be9730/stubs/src/main/jasmin/com/sony/scalar/sysutil/ScalarInput.j).
Gallery shortcuts are intercepted before capture/menu routing in both APKs.

At fit, the footer names the actual preview source and decoded dimensions. When
zoomed, it reports full-JPEG dimensions and detail sampling: **detail 1:1** means
the region was decoded at source-pixel resolution (display magnification remains
relative to fit). Lower zoom levels can use 1:2, 1:4, etc. to match the screen.
Portrait EXIF
orientation and mirrored orientations are applied before fitting, including the
active display's physical pixel aspect. The existing image precision requests
are used for both viewers.

## Resource and lifecycle behaviour

### Thumbnail grid

After the owner reported both grids comparably slow, 0.1.42 adds the same fast
path to both: Android `ExifInterface.getThumbnail()` retrieves the JPEG's small
EXIF thumbnail, then the existing bounded decoder applies EXIF orientation.
When successful, it skips the larger MPF read or Sony screen-nail call entirely.
The locally supplied camera JPEG contains a **160×120**, **12,246-byte** EXIF
thumbnail; availability and size vary by file. This local inspection does not
measure on-camera latency of the Android EXIF implementation.

Missing, empty, unreadable or undecodable EXIF thumbnails fall back to each
variant's earlier preview source. The decode cap remains a 256-pixel long edge
and 49,152 pixels per thumbnail. Tiny thumbnails are fitted to the cells, so grid
images can look softer; opening a photo still loads its normal larger fit preview,
and zoom still uses full-JPEG regions. No Sony application code or artwork is copied.

Only the visible page is loaded, selected cell first, through the same serial
worker used for single-photo/detail decoding. Each cell appears as it completes;
navigation does not wait for the page. A page change or grid/photo switch cancels
queued intent, and stale in-flight results are recycled before the latest view
is loaded. Failed cells show **Unavailable / Retry**, and Retry reloads only the
selected cell. There is no automatic retry loop.

An in-memory cache retains at most 18 thumbnails (two nine-photo pages), with
visible cells protected from eviction. At the decode cap this is at most 3.375 MiB
of retained ARGB pixel data, plus object overhead and temporary decoding buffers.
The cache survives grid/photo switches but is freed on gallery close; no persistent
SD cache or off-page preloading is added. Opening the selected photo loads its
normal fit preview; zoom then loads full-JPEG detail as before.

The first uncached page still resolves up to nine filenames and reads their EXIF
metadata/thumbnails. Files using the fallback still pay the larger preview-read
cost. Compare cold-page population, rapid selection and warm-page revisits
separately; the two grids now use the same source whenever EXIF thumbnails work.

### Single photo and detail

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
failure paths. Besides the small grid cache, only the fit preview and current detail region are retained;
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
and dimensions shown. Enter the grid with the physical shortcut and the touch
button. Compare first-page population, wheel/arrow responsiveness while cells
load, opening a photo, and returning to a cached page. Check thumbnail orientation
and appearance against the opened photo, including graded images. Try rapid page changes,
the partly filled last page, and half-press while thumbnails are loading.
Check that Left/counter-clockwise selects older photos at fit. On A7 II, try C3
to enter zoom, then C3 and AF/MF–AEL to reduce it. Hold MENU while detail is loading:
it should stop at fit until release, with no camera handoff.
Then browse single photos, zoom with the wheel until **detail 1:1**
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
Grid events: `gallery_grid` records mode switches, `gallery_thumbnail` records
individual load time/errors, and `gallery_grid_ready` reports time until every
visible cell has either a thumbnail or an error placeholder. Cached revisits are
included, so compare those separately from first loads.
The EXIF path logs `gallery_exif_thumbnail` (encoded bytes and metadata/thumbnail
read time), `gallery_exif_fallback` on failure, and `gallery_source` with
`source=EXIF thumbnail` plus decoded dimensions. These distinguish fast-path hits
from the larger preview fallback without guessing from the thumbnail appearance.

## Build and checks

```sh
GALLERY_MODE=sony bash build.sh --release
GALLERY_MODE=embedded bash build.sh --release
```

Default is `embedded`. Build the variants sequentially because the existing native
build directories are shared. Generated `GalleryBuild.java`, APK version name and
`SOURCES.json` all derive from the validated mode. APK filenames are
`dist/PMCALutCameraLite-0.1.42-gallery-thumb-sony.apk` and
`dist/PMCALutCameraLite-0.1.42-gallery-thumb-embedded.apk`.

Host tests cover MPF bounds/bytes, both TIFF byte orders, all EXIF orientation
values, missing MPF, DCF ordering/path boundaries, zoom/pan geometry, physical pixel
aspect, cross-Activity shutter isolation, and the real camera-session browse gate.
Catalog tests cover the JPEG-filtered database query and capture order, lazy path
resolution/cache, filename matching, metadata/cursor cleanup, empty indexes,
fallback on query failure, and screen-nail ID reuse without another query.
Grid tests exercise row/rotary/touch navigation and partial pages, shortcut contexts
and held-key isolation, the actual worker's selected-first/visible-only loading,
failed-cell retry, cache reuse/eviction, rendered selection, stale-page disposal
and close/drain ordering. Both preview loaders are checked against the smaller
thumbnail decode cap. Actual thumbnail quality, speed and keys need camera tests.
EXIF fast-path tests use Android test doubles to verify that both variants skip
their larger sources on success, preserve all eight orientation cases, fall back
on missing/empty/failed/undecodable thumbnails, and retain their fit-view sources.
The firmware EXIF parser and its performance require camera testing.
Binding tests exercise physical/Android arrow codes, rotary pulses/MULTIPLE,
touch directions, contextual C3/AEL aliases, MENU-to-fit during an active detail
read, simultaneous/held-key releases, and half-press return to capture.
Detail tests cover all eight EXIF crop mappings, fractional/edge bounds, source-pixel
sampling and memory caps. Android test doubles exercise the actual loader's
region-only decode and cleanup on decode/rotation failures, plus the actual
viewer's coalescing, stale-result disposal, fit cancellation and close/drain order.
Actual firmware JPEG region decoding and pixel rendering require camera testing.
The full existing Java/native suites, Android compilation, APK packaging and
signing checks are required for each variant. These do not establish native
preview availability or on-camera round-trip reliability.
