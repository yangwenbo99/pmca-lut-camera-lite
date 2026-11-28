# Third-party materials

- **Sony LUT Camera**: GPL-3.0-only code from
  <https://github.com/EnglandLobster/sony-lut-camera>, imported at source revision
  `e1829c9ce02f441e4c2c9a49f1ee6d6d0aad375a`. Reused native engine, Java wrappers
   and their paths are documented in `docs/PROVENANCE.md`. Gallery trials also adapt
   its GPL MPF/EXIF preview reader and synthetic tests. Full license: `LICENSE`.
   The indexed gallery deletion protocol follows its GPL `PhotoDelete.java`
   at revision `aa8c88cefd6115f2210a127306335972a309b33d`, including releasing
   the capture camera before deletion. Lite's target validation and UI are local.
- **Capture Test 0.4 and Lite 0.1.9**: independently authored GPL sources from
  the working tree accompanying that revision. Exact delivered-build source
  hashes are retained in `docs/baseline/0.1.9-original-build.json`.
- **GNU STL from NDK r16b**: the APK includes `GNU-STL-NOTICE.txt` from the NDK;
  the runtime uses the GCC runtime library exception. The NDK is an external tool.
- **Sony PictureEffectPlus memory configurations**: two data files pinned to
  upstream revision `23383c34b855c987c89e7f5922c168e7f610850b`. Upstream has no
  license file at that revision. No rights are claimed or granted here.
- **slay LUTs**: by [slay](https://www.slaycamera.com/), **CC BY 4.0**, from
  [slaycamera/luts](https://github.com/slaycamera/luts). Numeric tables unchanged;
  Paul Yang added TITLE/comments and 8.3 filenames. Neon is bundled; the remaining
  looks are optional SD assets. Full upstream licence and README are retained.
- **GTG LUTs**: by darkyboys, **CC0 1.0**, from
  [darkyboys/gtgluts](https://github.com/darkyboys/gtgluts). Optional SD assets;
  metadata edited by Paul Yang, numeric tables unchanged.
- **Preview photograph**: © Paul Yang, **CC BY-NC-SA 4.0**, resized from
  `_DSC8044.JPG` with permission. Attribution and licence appear in preview UI,
  JPEG EXIF and `ASSET_LICENSES.md`.

See [asset licences](ASSET_LICENSES.md) for full provenance, licence links and the
slay README/licence discrepancy. External assets retain their own licences.

No Sony-developed application source, layouts or artwork is included.
