# Gallery comparison — 0.1.37-gallery

Two APKs, both versionCode **38**, package `org.paulyang.pmcalutlite`, and the
existing development signing identity. Install either as an update, in either
order; they replace one another and share the SD preferences. No uninstall is
needed. The version name and source manifest identify the strategy.

| APK suffix | Preview source | Camera lifecycle |
| --- | --- | --- |
| `gallery-sony` | Sony index lookup and `AvindexGraphics.getScreenNail()` | Release capture completely, open a camera-free gallery Activity; return waits for the decoder to finish, then starts capture again |
| `gallery-embedded` | JPEG's MPF preview, or a bounded sampled decode of the main JPEG | Keep the existing camera session open, block shooting while browsing, restore shooting on close |

The **Sony variant has no file-preview fallback**, so success/failure actually
tests the Sony API. The embedded variant never invokes the Sony preview decoder.
Both list DCF JPEG files directly from `DCIM`, including photos taken outside
this app; original and graded JPEGs appear as separate entries. This first trial
is a single-photo browser, with fit-relative preview zoom rather than full-source
pixel inspection. There is no photo modification or deletion.

## Controls

- From capture: **PLAY**, or **MENU → LUT & output → Review / gallery**.
  Gallery entry is accepted by the camera worker only when idle.
- At fit: **wheel or arrows** browse previous/next photographs, stopping at ends.
- **OK** enters zoom at approximately 2× fit. While zoomed, **wheel** changes
  magnification from 1× to 8× and **arrows** pan. **OK** returns to fit.
- **MENU, PLAY, Back or half-press** returns to shooting. The exit shutter gesture
  is consumed until release; it must not also take a photograph.
- Touch: Previous, Zoom/Fit, Next, Retry and Back. Tap the image to toggle zoom;
  swipe to browse at fit, or pan in zoom mode.
- In the LUT sample preview, PLAY on 5R retains its existing comparison function.

The footer names the actual preview source and decoded dimensions. Portrait EXIF
orientation and mirrored orientations are applied before fitting, including the
active display's physical pixel aspect. The existing image precision requests
are used for both viewers.

## Resource and lifecycle behaviour

At most one preview request runs per gallery instance. Rapid navigation replaces
the desired photo rather than queueing all intermediate reads. Results for old
selections or closed viewers are recycled, and the old bitmap is removed as soon
as selection changes, so filenames never describe a different displayed image.
Only the current bitmap is retained; there is no full-resolution decode/cache.
Decode size is capped at a 1920-pixel long edge and 2,073,600 pixels, with power-of-two
sampling. An embedded preview read is capped at 4 MiB; rotation can temporarily
require a second bitmap.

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
and dimensions shown. Browse rapidly, zoom with the wheel, pan to the edges,
return with half-press, release it, then take another shot. Repeat gallery entry
and return several times. Compare time to first photo and time back to shooting.
Retry is available for a photo not yet present in Sony's index or a failed read.

Logs: `LUTLITE/DIAG/TEST0.TXT` and `TEST1.TXT` contain capture, embedded-gallery and
Sony handoff events. The camera-free Sony viewer logs to
`LUTLITE/GALDIAG/TEST0.TXT` and `TEST1.TXT` to avoid concurrent journal ownership.
Events include `gallery_request`, `gallery_launch`, `gallery_source`, `gallery_load`,
`gallery_leave`, `gallery_drained` and `gallery_return`.

## Build and checks

```sh
GALLERY_MODE=sony bash build.sh --release
GALLERY_MODE=embedded bash build.sh --release
```

Default is `embedded`. Build the variants sequentially because the existing native
build directories are shared. Generated `GalleryBuild.java`, APK version name and
`SOURCES.json` all derive from the validated mode. APK filenames are
`dist/PMCALutCameraLite-0.1.37-gallery-sony.apk` and
`dist/PMCALutCameraLite-0.1.37-gallery-embedded.apk`.

Host tests cover MPF bounds/bytes, both TIFF byte orders, all EXIF orientation
values, missing MPF, DCF ordering/path boundaries, zoom/pan geometry, physical pixel
aspect, cross-Activity shutter isolation, and the real camera-session browse gate.
The full existing Java/native suites, Android compilation, APK packaging and
signing checks are required for each variant. These do not establish native
preview availability or on-camera round-trip reliability.
