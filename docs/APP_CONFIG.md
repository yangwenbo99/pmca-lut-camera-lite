# Central app preferences: 0.1.22-menu2

The single preference file is **`LUTLITE/CONFIG/APP.CFG`**, with **`APP.TMP`**
used during saves and **`APP.BAK`** for replacement recovery. All names meet DOS 8.3. `APP` describes ownership rather
than limiting the file to UI settings.

## Persistence policy

The camera is the source of truth for native shooting settings. Read its current
settings on launch and follow verified native changes during the session. Never
serialize `CameraSettings`, a `Camera.Parameters` map, or native key assignments
into the app config, and never replay such values from SD on launch.

| App-owned preference | Persistence plan |
| --- | --- |
| Capture text size | Implemented now: `text_scale_percent` |
| Menu text and icon sizes | Implemented in 0.1.34: `menu_scale_percent`, `icon_scale_percent` |
| App-drawn overlay visibility and grid choices | Save when implemented; native display/grid preferences, where used, still come from the camera |
| Selected LUT | Implemented in 0.1.32: `selected_lut`, a filename within `LUTLITE/LUTS/` or `@SLNEON` for the bundled look |
| Live preview mode and optional toggle key | Implemented in 0.1.46: `live_view_mode` (0 Off, 1 Creative Style, 2 matrix/gamma), `live_view_key` (0 None or a supported physical key code); temporary native colour/WB settings remain session-only |
| Graded-only / also save original / also save RAW | Implemented in 0.1.35: `save_original_jpeg` and `save_raw`, mutually exclusive extras; distinct from native quality/size/storage-format parameters |
| App-generated graded-shot review | Save its enable/duration choice when those controls are implemented |
| Library/gallery presentation | Save user-facing sort/filter/info choices if those controls are added; not a last-photo reference or transient selection |

Three size preferences, selected LUT, two output toggles, gallery grid/overview and
live-preview mode/key are currently saved. The other rows define where existing planned
features' preferences belong; they add no new settings or speculative keys now.

**Always obtain from the camera, not APP.CFG:** exposure mode, aperture, shutter
speed, ISO, exposure compensation, white balance, focus mode/area/point, face
priority, metering, flash settings, drive mode, native image size/quality, custom
button assignments, dial preferences and native MF-assist preferences.

In-app editors must operate through the camera APIs and verified readbacks rather
than a persistent shadow copy. Temporary capture/preview overrides may retain
an **in-memory** restoration snapshot for the current session; that snapshot is
not an app preference and is never loaded from this config after restart.

Hardware capabilities, screen geometry and current exposure readouts are detected
afresh. Compiled LUTs, preview fits and library/catalog data remain separate
derived caches or library records. Pending captures, hold/lock state, menu cursor
and diagnostic timing/renderer-comparison state are not persistent preferences.

## Current text-size control

Since versionCode **35**, **MENU → Display** offers Capture text size, Menu text
size and Icon size. Each opens **80%, 100%, 120%, 140%, 170%, 200%**. It starts at the applied size; moving the highlight
does not apply or save anything. Confirm with OK or tap a size to apply/save and
return to Display. Back cancels selection. Default is 100%. See [menu controls](SETTINGS_MENU.md).

The setting scales the capture status line and shutter/aperture/ISO/EV values.
Header height, exposure-row height, rail offset and review margins follow the
selected text size. Menu text and icons use their independent choices; all default
to 100%. Large sizes retain the fixed row counts and may clip or overlap, as
requested for this first iteration. See [readability changes](READABLE.md).

## SD storage

The confirmed choice is applied immediately and saved automatically to:

```
LUTLITE/CONFIG/APP.CFG
```

Example contents (a comment/date header is also written):

```properties
text_scale_percent=120
menu_scale_percent=100
icon_scale_percent=100
selected_lut=@SLNEON
save_original_jpeg=false
save_raw=false
live_view_mode=0
live_view_key=0
```

Allowed percentages are 80, 100, 120, 140, 170 and 200. The file is created on the first menu
change and read on each launch. It may also be edited while the app is closed.
If `APP.CFG` is missing, a surviving `APP.BAK` is read instead. Missing both files,
missing keys or invalid percentages use 100%. A read failure uses the default
and reports the problem without rewriting the file. To reset manually, delete
`APP.CFG` and any `APP.BAK` while the app is closed.

Text-size reading and saving use a dedicated serial worker. LUT selection saves
on the processing worker; startup reads selection during LUT preparation.
All config operations synchronize on `AppConfig` so each read/modify/write retains
the other app-owned preference. Missing/unloadable selected LUTs fall back to Neon
with a diagnostic event, without overwriting the saved preference.
Output toggles default to false; if a manually edited file enables both, original
JPEG takes precedence. See [output modes](OUTPUT_MODES.md) for next-shot application
and save-failure retry behaviour.
Live preview defaults to Off with no toggle binding. Invalid mode/key values use
those defaults; unsupported modes are skipped when cycling. Since 0.1.54, hot-key
mode changes do not write `APP.CFG`; only accepted mode selections in Settings save
the startup mode. Saving a key binding preserves that preferred mode, even if the
current session is using another mode. [Live preview](LIVE_PREVIEW.md)
documents the choices and `LUTLITE/CONFIG/CAMERA.CAL` calibration override. Native
colour recipes are fitted on the processing worker and cached under
`LUTLITE/CACHE/STYLES`; matrix/gamma fits use `LUTLITE/CACHE/MATRIX`. These disposable
fits are separate from `APP.CFG`. See [cache reuse and baseline warnings](LIVE_PREVIEW_TEST.md).
**Export camera info** writes `LUTLITE/CONFIG/CAMERA.INF`, a checksummed snapshot of
calibration/capabilities for the [desktop cache builder](PC_CACHE.md). It does not
change `CAMERA.CAL` or app preferences, and cache clearing leaves it intact.
Each save writes and syncs a same-directory `APP.TMP` file, moves an existing
`APP.CFG` to `APP.BAK`, then publishes the temporary file to the now-unused
`APP.CFG` name. Every rename targets an unused name. An older backup is removed
before rotating an existing config; if only the backup remains from an interrupted
save, it is kept until publication succeeds. Failure to publish attempts to restore
the backup; if that fails too, startup still reads the backup. A surviving backup
after successful publication is ignored in favour of `APP.CFG`. Incomplete `.TMP`
contents are never loaded. This handles interrupted handoff without promising
SD hardware-level power-loss durability.

The menu shows **Saving to SD...** until completion; if it
fails, the current size still applies to this session. Open the picker and confirm
that size to retry, or select another size. Confirmation waits while config is
loading/saving. Activity teardown lets an already submitted save finish.

Clear caches does not remove `LUTLITE/CONFIG`. There is no private-storage copy
that could silently override the SD card's choice.

All config path components use uppercase DOS 8.3 names. Earlier prototype config
names are not read or migrated. The loader reads only explicitly supported app
keys, and the writer emits only those keys; unrelated/native keys are not copied
forward. Future implemented preferences must extend this explicit schema.

## Verification

The preceding save-fix candidate passed release build, host suites, source/APK identity and signing continuity.
Artifact: `dist/PMCALutCameraLite-0.1.21-config2.apk`, **3,344,816 bytes**, SHA-256
`db63f4fe1cc453d585c28faaec5cec932cd33f227bfdc75a2019b6f1135b42ec`.

The owner reports that 0.1.20 saved the first text-size change but failed on the
second. That is consistent with rename-over-existing rejection; a device log is
still needed to confirm the exact firmware error. A host filesystem double that
rejects such renames reproduced that first-success/second-failure pattern in the
old implementation. The replacement flow is tested with the same restriction.

Host tests cover repeated saves with overwrite-renames forbidden, failed publication
and rollback, failed rollback with backup recovery, interrupted handoff and active
config priority. They also cover exclusion of native keys, 8.3 path components, the default, every supported percentage, replacement/reload,
invalid values, incomplete temporary files, failed writes preserving the earlier
config, malformed-read reporting, category/picker navigation and cache clearing
preserving the SD config. The release build checks both Android UI renderers.

Camera checks: change the setting at least four times, waiting for each save to
finish; return to capture and check text fit, then exit and relaunch to confirm
the final selected size returns. Check the SD file and verify Clear
caches leaves it intact. Restart persistence and actual font fit still need the
camera check.
