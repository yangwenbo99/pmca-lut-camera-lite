# Asset licensing

Original program code and documentation are GPL-3.0-only. External assets retain
their original terms; this project does not relicense them.

- `android-assets/ILDEL400.CUB`: Ilford Delta 400, 25³, unchanged from the original
  LUT Camera's maintainer-selected collection. The file retains its embedded
  IWLTBAP LUT Generator comment. The supplied file includes no license text;
  public redistribution terms remain unconfirmed. Its SHA-256 is
  `9ccfbd2b30600dd2aaa8d8866c63c1ccfe29317de545b37dcbf32e14c4389bc0`.
- Sony capture memory maps: MAP6 and MAP24R1 are unchanged, non-executable
  configuration blobs fetched from the URLs and hashes in `dependencies.lock.json`.
  The audited upstream revision has no license file. Other entries retained in
  `config/capture-maps.json` are provenance/fingerprints, not bundled binaries.
- Test LUTs and images are generated mathematically. User photographs and LUT
  collections are not part of this repository.

See [third-party notices](THIRD_PARTY_NOTICES.md) and [provenance](docs/PROVENANCE.md).
