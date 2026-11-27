# Working baseline before review diagnostics

Date: 2026-11-27. Version: **0.1.9-m1**, versionCode **10**.
Package: `org.paulyang.pmcalutlite`.

## Device evidence

The owner reports that 0.1.9 now fires the NEX-5R shutter and saves an image that
looks correctly graded. Its post-capture screen image is red rather than grey.
The owner reports A7 II works correctly. Current local journals predate 0.1.9;
these statements are owner observations, not new pixel measurements or log review.
Complete lifecycle and native-shutter-after-exit acceptance is still pending.

Original delivered APK: 3,314,432 bytes, SHA-256
`4bfa200868115444012e24e1494480b5194ccddb7d0020d3ac39e388104cdfe4`.
Its original source/build manifest is in `baseline/0.1.9-original-build.json`.
The APK and signing identity are preserved locally in ignored `dist/baseline/`
and `out/`; neither belongs in the source commit.

## Standalone extraction

Lite was extracted from the working tree of Sony LUT Camera at
`e1829c9ce02f441e4c2c9a49f1ee6d6d0aad375a`. Lite and Capture Test were uncommitted
there. The source report records their actual file hashes, rather than claiming
they were included in that upstream commit.

- Lite sources, tests, plans and build files are at this repository's root.
- Required native engine files and the five reused Java helpers are copied here.
- Capture Test Java sources are retained as a reference baseline; only Exit,
  Journal and LogWriter are compiled into Lite, with package relocation.
- Build/test paths were adjusted for the standalone layout; notices were scoped
  to Lite; the two map dependencies are hash-pinned. Source manifests also support
  the initial verification build before the first commit exists.
- Application Java and native processing implementations are unchanged from the
  delivered 0.1.9. Packaging metadata and notices differ, so a rebuild is not
  claimed to be the same APK or to have been tested on camera.

## Checkpoint verification

- Standalone dependency download/check and full `bash build.sh --release`: passed.
- Host tests: capture ownership/lifecycle, display selection, logging, cache,
  full-grid LUT and review sampling passed.
- Build: Java 7, API10 manifest, DEX035, ARMv5/v7, JNI exports, asset hashes,
  APK v1 signature and zip alignment passed.
- Application Java/native input hashes match the delivered source report.
  Rebuilt DEX, LUT and map payloads are byte-identical. All loadable native
  sections match except the build ID; debug paths changed with the repository.
- Signing certificate matches the original delivered APK. The original APK is
  preserved separately. The standalone rebuild has not been installed or shot
  on a camera.

## Next diagnostic build

Commit this baseline before implementing any diagnostic instrumentation.
The next build will compare Java thumbnail pixel readback with synthetic greys
and primary-colour swatches rendered on screen. This is a diagnostic experiment:
it must not adjust LUT colours or restore the removed legacy Sony display overrides.
Equal RGB values displayed red would implicate downstream rendering; red bitmap
values would implicate thumbnail conversion. The cause is not yet established.
