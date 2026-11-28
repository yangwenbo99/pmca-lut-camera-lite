# Optional LUT collection

Copy the `.CUB` files you want from `slay/` and `gtg/` into **`LUTLITE/LUTS/`**
at the root of your camera's SD card. Open **Settings → LUT & output → LUT selection**.
The app scans that directory when opening the browser; **Rescan LUTs** refreshes it.
Only **slay Neon** is bundled with the APK. This directory is excluded from APK packaging.

| File | Look |
| --- | --- |
| `slay/SLAMBER.CUB` | slay Amber |
| `slay/SLFADE.CUB` | slay Fade |
| `slay/SLNEON.CUB` | slay Neon (also the built-in default) |
| `slay/SLFILM.CUB` | slay Film |
| `slay/SLPORTR.CUB` | slay Portrait |
| `gtg/GTGSKIN.CUB` | GTG Entry Level Skin Separator |
| `gtg/GTGWARM2.CUB` | GTG Skin Warmer V2 |
| `gtg/GTGWARM.CUB` | GTG Skin Warmer V2.1 |
| `gtg/GTGTEAL.CUB` | GTG Skin Warmer V2.1 Teal Base |
| `gtg/GTGTEALX.CUB` | GTG Skin Warmer V2.1 Teal Base XT |

All copies use DOS 8.3 names. Paul Yang added descriptive `TITLE` and comment metadata;
the numeric tables are unchanged. `SOURCES.json` records pinned upstream revisions,
original filenames, original and distributed SHA-256 hashes, and licences.
`tools/collect_luts.py` reproduces these copies from upstream.

## Sources and licences

- **slay:** [slaycamera/luts](https://github.com/slaycamera/luts),
  [slaycamera.com](https://www.slaycamera.com/), **CC BY 4.0**.
  Credit: **LUTs: slay (CC BY 4.0)**. See `slay/LICENSE.TXT` and the preserved
  `slay/UPSTREAM.TXT`. The upstream README additionally says not to sell the files
  as-is, whereas its CC BY 4.0 licence permits commercial redistribution. Both
  statements are preserved here rather than presenting them as consistent terms.
- **GTG:** [darkyboys/gtgluts](https://github.com/darkyboys/gtgluts), **CC0 1.0**.
  The author identifies these as original LUTs and dedicates the collection to the
  public domain. See `gtg/LICENSE.TXT` and `gtg/UPSTREAM.TXT`.

## Other LUTs

You may also put your own compatible 3D `.CUB` or `.cube` files in `LUTLITE/LUTS/`.
Use 8.3 `.CUB` names for maximum compatibility with camera SD filesystems.
The current parser supports 2–65 points per axis, optional `TITLE`, `#` comments
and `DOMAIN_MIN`/`DOMAIN_MAX`. It does not support 1D LUTs or combined shaper LUTs.
Use looks intended for developed RGB images: this app does not convert Sony Log
or scene-linear input into a LUT's expected colour space.

Additional CUB files are available in the
[original LUT Camera collection](https://github.com/EnglandLobster/sony-lut-camera/tree/main/android-assets).
**Only use those files in compliance with local laws and their applicable licences.**
Their presence in that repository does not establish permission to redistribute them.
