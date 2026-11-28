# Asset licensing

Original program code and documentation are GPL-3.0-only. External assets retain
their original terms; this project does not relicense them.

- `android-assets/SLNEON.CUB`: **slay Neon**, 33³, by
  [slay](https://www.slaycamera.com/), [source](https://github.com/slaycamera/luts),
  **[CC BY 4.0](https://creativecommons.org/licenses/by/4.0/)**. Credit: **LUTs: slay (CC BY 4.0)**.
  Paul Yang renamed the file and edited TITLE/comments; numeric data are unchanged.
  The full licence and upstream README are included in the APK as `SLAYLIC.TXT`
  and `SLAYINFO.TXT`. The README's additional as-is resale prohibition conflicts
  with its CC BY 4.0 grant; both upstream statements are retained.
  SHA-256: `ad6e77494ed43442656dc081074d083d41ef8b9c706f8cfc33b808d3487ff585`.
- `optional-luts/`: the slay collection (**CC BY 4.0**) and darkyboys' GTG collection
  (**CC0 1.0**). These external assets are excluded from APK packaging except the
  separately selected Neon copy above. See the [collection notices](optional-luts/README.md)
  and `optional-luts/SOURCES.json` for original names, pinned revisions and hashes.
- `android-assets/SAMPLE.JPG`: photograph **© Paul Yang**, licensed separately under
  **[CC BY-NC-SA 4.0](https://creativecommons.org/licenses/by-nc-sa/4.0/)** with the
  owner's permission. Resized from the owner's `_DSC8044.JPG` to 640×427, without
  cropping; source metadata stripped and credit/licence EXIF added. The sample and
  graded sample derivatives retain this licence, including its noncommercial and
  share-alike conditions. It does not license users' own photographs or program code.
  SHA-256: `97a1ea862c4b47ee2f3bc366d68f88f1897cc6539dec82016d85fde72e507cf3`.
- Sony capture memory maps: MAP6 and MAP24R1 are unchanged, non-executable
  configuration blobs fetched from the URLs and hashes in `dependencies.lock.json`.
  The audited upstream revision has no license file. Other entries retained in
  `config/capture-maps.json` are provenance/fingerprints, not bundled binaries.
- Numerical test fixtures are generated mathematically. The owner's full-size
  photograph and RAW remain local in `tmp/`, outside the APK and versioned assets.

The previous Ilford asset, whose redistribution terms were unconfirmed, was removed
from current source assets and packaging in 0.1.32. Historical commits/builds retain
their original contents and notices.

See [third-party notices](THIRD_PARTY_NOTICES.md) and [provenance](docs/PROVENANCE.md).
