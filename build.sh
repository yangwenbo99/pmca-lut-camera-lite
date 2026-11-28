#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
root="$PWD"
gallery="${GALLERY_MODE:-embedded}"
case "$gallery" in sony|embedded) ;; *) echo 'GALLERY_MODE must be sony or embedded' >&2; exit 2 ;; esac
export GALLERY_MODE="$gallery"
if [[ "$#" != 0 && !( "$#" == 1 && "$1" == --release ) ]]; then
  echo 'Usage: bash build.sh [--release]' >&2; exit 2
fi
export JAVA_HOME="${JAVA_HOME:-$root/vendor/toolchains/jdk-17}"
export ANDROID_SDK="${ANDROID_SDK:-$root/vendor/toolchains/android-sdk}"
export ANDROID_NDK="${ANDROID_NDK:-$root/vendor/toolchains/android-ndk-r16b}"
export PATH="$JAVA_HOME/bin:$PATH"
bt="$ANDROID_SDK/build-tools/36.0.0"
jar="$ANDROID_SDK/platforms/android-36/android.jar"
[[ -f out/test.keystore ]] || { echo 'Existing out/test.keystore required; it will not be replaced.' >&2; exit 1; }
mkdir -p out/lut-lite dist
build="$(mktemp -d "$root/out/lut-lite/build.XXXXXX")"
mkdir -p "$build/classes" "$build/dex"
python3 tools/package.py prepare "$build"
bash tests/run.sh "$build"
for abi in armeabi armeabi-v7a; do
  cmake -S native -B "out/lut-lite/native-$abi" \
    -DCMAKE_TOOLCHAIN_FILE="$ANDROID_NDK/build/cmake/android.toolchain.cmake" \
    -DANDROID_ABI="$abi" -DANDROID_PLATFORM=android-14 -DANDROID_STL=gnustl_static \
    -DCMAKE_BUILD_TYPE=Release -DCMAKE_POLICY_VERSION_MINIMUM=3.5 > "$build/native-$abi.log" 2>&1 || { cat "$build/native-$abi.log"; exit 1; }
  cmake --build "out/lut-lite/native-$abi" -j4 >> "$build/native-$abi.log" 2>&1 || { cat "$build/native-$abi.log"; exit 1; }
done
"$bt/aapt2" link -o "$build/unsigned.apk" --manifest AndroidManifest.xml -I "$jar" --min-sdk-version 10 --target-sdk-version 10 --replace-version --version-name "0.1.38-gallery-detail-$gallery"
find src -name '*.java' | sort > "$build/sources.txt"
find "$build/generated" -name '*.java' ! -name '*Test.java' | sort >> "$build/sources.txt"
javac -encoding UTF-8 --release 7 -Xlint:-options -cp "$jar" -d "$build/classes" @"$build/sources.txt"
find "$build/classes" -name '*.class' | sort > "$build/classes.txt"
java -cp "$bt/lib/d8.jar" com.android.tools.r8.D8 --min-api 10 --lib "$jar" --output "$build/dex" @"$build/classes.txt"
python3 tools/package.py pack "$build"
"$bt/zipalign" -f 4 "$build/unsigned.apk" "$build/aligned.apk"
apk="dist/PMCALutCameraLite-0.1.38-gallery-detail-$gallery.apk"
"$bt/apksigner" sign --ks out/test.keystore --ks-pass pass:android --key-pass pass:android \
  --min-sdk-version 10 --v1-signing-enabled true --v2-signing-enabled false --v3-signing-enabled false \
  --out "$apk" "$build/aligned.apk"
"$bt/apksigner" verify --min-sdk-version 10 --verbose "$apk"
"$bt/zipalign" -c 4 "$apk"
python3 tools/package.py verify "$build"
