# Standalone build

The repository contains all required program sources. No sibling checkout is
needed. Tested host: Linux x86_64. Application: Java 7/API 10, C++11, ARMv5/v7.

## Tools

Install Python 3, Git, CMake, make and clang++ for host tests. Supply JDK 17,
Android SDK `platforms;android-36` and `build-tools;36.0.0`, and **NDK r16b**.
Newer NDKs do not provide this ARMv5/GNU STL combination.

- SDK packages: `sdkmanager 'platforms;android-36' 'build-tools;36.0.0'`
- NDK: <https://dl.google.com/android/repository/android-ndk-r16b-linux-x86_64.zip>
- NDK r16b clang may require the host's compatibility `libncurses.so.5` and
  `libtinfo.so.5` packages.

Set `JAVA_HOME`, `ANDROID_SDK`, and `ANDROID_NDK` to their absolute installation
directories, or place them under `vendor/toolchains/` as `jdk-17`, `android-sdk`,
and `android-ndk-r16b`. Toolchains are ignored by Git.

## Dependencies and signing

```sh
python3 scripts/bootstrap_dependencies.py
python3 scripts/bootstrap_dependencies.py --check
```

This downloads only the two pinned non-ELF map blobs, validates SHA-256 and
preserves existing mismatching inputs for inspection. The LUT is already present.
No Sony application code, SDK stubs, libjpeg or parent project is needed.

The build requires `out/test.keystore` and never creates or replaces it. For this
working tree, the existing development identity was copied locally to preserve
installed-app update compatibility. For a new developer's first installation:

```sh
mkdir -p out
test ! -e out/test.keystore && "$JAVA_HOME/bin/keytool" -genkeypair \
  -keystore out/test.keystore -storepass android -keypass android \
  -alias androiddebugkey -keyalg RSA -keysize 2048 -validity 10000 \
  -dname 'CN=Android Debug,O=Android,C=US'
```

A new key cannot update an installation signed with the existing key.

## Build and verify

```sh
bash build.sh --release
```

The build runs capture ownership, asynchronous lifecycle, graphics, logging,
cache and full-LUT numerical host tests; then compiles Java/DEX/native code,
signs and aligns the APK, and checks API10/DEX035, ARM architectures, JNI exports,
manifest and asset hashes. Output is under `dist/`, with checksum and source report.
`--release` is accepted explicitly; both invocations build the same non-debuggable
M1 package. Native symbols are still retained in the checkpoint build.

These are host/build checks. They do not constitute camera installation or capture
verification. See `CHECKPOINT.md` for the separate owner-reported device result.
