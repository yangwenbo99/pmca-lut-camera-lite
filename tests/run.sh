#!/usr/bin/env bash
set -euo pipefail
build="$1"
src=src/org/paulyang/pmcalutlite
tests=tests
mkdir -p "$build/pure-tests" "$build/pipeline-tests" "$build/session-tests"
javac --release 7 -Xlint:-options -d "$build/pure-tests" "$src/CaptureAttempt.java" "$tests/CaptureAttemptTest.java" \
  "$build/generated/Journal.java" "$build/generated/LogWriter.java" "$build/generated/JournalTest.java" "$build/generated/LogWriterTest.java"
javac --release 7 -Xlint:-options -d "$build/pure-tests" "$src/ReviewFit.java" "$src/ReadoutLayout.java" "$tests/ReviewFitTest.java"
java -Xmx24m -cp "$build/pure-tests" org.paulyang.pmcalutlite.ReviewFitTest
javac --release 7 -Xlint:-options -d "$build/pure-tests" "$src/LiveViewFit.java" "$tests/LiveViewFitTest.java"
java -Xmx24m -cp "$build/pure-tests" org.paulyang.pmcalutlite.LiveViewFitTest
javac --release 7 -Xlint:-options -d "$build/pure-tests" "$build/generated/JpegPreview.java" "$tests/JpegPreviewTest.java" "$src/GalleryFiles.java" "$src/GalleryTransform.java" "$src/ReviewFit.java" "$src/MenuKeys.java" "$tests/GalleryTest.java"
java -Xmx24m -cp "$build/pure-tests" org.paulyang.pmcalutlite.JpegPreviewTest "$build/jpeg-preview-test"
java -Xmx24m -cp "$build/pure-tests" org.paulyang.pmcalutlite.GalleryTest "$build/gallery-test"
javac --release 7 -Xlint:-options -d "$build/pure-tests" "$src/GalleryRegion.java" "$tests/GalleryRegionTest.java" "$src/GalleryGrid.java" "$src/MenuKeys.java" "$tests/GalleryGridTest.java"
java -Xmx24m -cp "$build/pure-tests" org.paulyang.pmcalutlite.GalleryRegionTest
java -Xmx24m -cp "$build/pure-tests" org.paulyang.pmcalutlite.GalleryGridTest
mkdir -p "$build/gallery-tests"
android_jar="${ANDROID_SDK:-vendor/toolchains/android-sdk}/platforms/android-36/android.jar"
find "$tests/gallery" -name '*.java' | sort > "$build/gallery-tests.txt"
javac --release 7 -Xlint:-options -cp "$android_jar" -d "$build/gallery-tests" @"$build/gallery-tests.txt" "$src/CalibrationView.java" "$src/GalleryDelete.java" "$src/GalleryLoader.java" "$src/GalleryGrid.java" "$src/GalleryIndex.java" "$src/GalleryRegion.java" "$src/GalleryView.java" "$src/GalleryFiles.java" "$src/GalleryTransform.java" "$src/ReviewFit.java" "$src/MenuKeys.java" "$src/NativeBindings.java" "$build/generated/JpegPreview.java" "$tests/JpegPreviewTest.java"
java -Xmx24m -cp "$build/gallery-tests:$android_jar" org.paulyang.pmcalutlite.GalleryIndexTest "$build/gallery-index-test"
java -Xmx24m -cp "$build/gallery-tests:$android_jar" org.paulyang.pmcalutlite.GalleryLoaderTest "$build/gallery-loader-test"
java -Xmx24m -cp "$build/gallery-tests:$android_jar" org.paulyang.pmcalutlite.GalleryThumbnailTest "$build/gallery-thumbnail-test"
java -Xmx24m -cp "$build/gallery-tests:$android_jar" org.paulyang.pmcalutlite.GalleryViewTest "$build/gallery-view-test"
java -Xmx24m -cp "$build/gallery-tests:$android_jar" org.paulyang.pmcalutlite.GalleryGridWorkerTest "$build/gallery-grid-test"
java -Xmx24m -cp "$build/gallery-tests:$android_jar" org.paulyang.pmcalutlite.GalleryKeysTest "$build/gallery-keys-test"
java -Xmx24m -cp "$build/gallery-tests:$android_jar" org.paulyang.pmcalutlite.GalleryDeleteTest "$build/gallery-delete-test"
java -Xmx24m -cp "$build/gallery-tests:$android_jar" org.paulyang.pmcalutlite.CalibrationViewTest
javac --release 7 -Xlint:-options -d "$build/pure-tests" "$src/AppConfig.java" "$src/SettingsMenu.java" "$src/ControlPanel.java" "$src/MenuKeys.java" "$src/MenuTiming.java" "$src/CameraSettings.java" "$src/NativeBindings.java" "$src/ScreenGeometry.java" "$tests/MenuTest.java" "$tests/CameraSettingsTest.java" "$tests/ScreenGeometryTest.java"
java -Xmx24m -cp "$build/pure-tests" org.paulyang.pmcalutlite.MenuTest
java -Xmx24m -cp "$build/pure-tests" org.paulyang.pmcalutlite.CameraSettingsTest
java -Xmx24m -cp "$build/pure-tests" org.paulyang.pmcalutlite.ScreenGeometryTest
javac --release 7 -Xlint:-options -d "$build/pure-tests" "$src/AppConfig.java" "$tests/AppConfigTest.java"
java -Xmx24m -cp "$build/pure-tests" org.paulyang.pmcalutlite.AppConfigTest "$build/config-test"
javac --release 7 -Xlint:-options -d "$build/pure-tests" "$src/LutFiles.java" "$src/LutMenu.java" "$src/NativeBindings.java" "$tests/LutFilesTest.java"
java -Xmx24m -cp "$build/pure-tests" org.paulyang.pmcalutlite.LutFilesTest "$build/lut-files-test"
controls=()
preview=()
for name in StylePreview NativePreviewProfile PreviewFit PreviewCache CameraCacheInfo PreviewOwner PreviewCamera CameraNativePreviewDriver; do preview+=("$src/$name.java"); done
javac --release 7 -Xlint:-options -d "$build/pure-tests" "$src/StylePreview.java" "$src/NativePreviewProfile.java" "$src/PreviewOwner.java" "$tests/StylePreviewTest.java" "$tests/PreviewOwnerTest.java"
python3 tests/preview_fixture.py "$build/pure-tests"
java -Xmx24m -cp "$build/pure-tests" org.paulyang.pmcalutlite.StylePreviewTest "$build/pure-tests/LEGACY.CAL" android-assets/A7II.CAL "$build/pure-tests/PREDICT.BIN"
java -Xmx24m -cp "$build/pure-tests" org.paulyang.pmcalutlite.PreviewOwnerTest
for name in ParameterDriver ManualExposure NativeSettings FocusControls ControlLayout SonyControlAssignments SonyCameraFunctions FocusMagnifier FocusFeedback; do controls+=("$build/generated/$name.java"); done
javac --release 7 -encoding UTF-8 -Xlint:-options -d "$build/pure-tests" "${controls[@]}" "$build/generated/ManualExposureTest.java"
java -Xmx24m -cp "$build/pure-tests" org.paulyang.pmcalutlite.ManualExposureTest
javac --release 7 -Xlint:-options -d "$build/pure-tests" "$src/StoreReceipt.java" "$tests/StoreReceiptTest.java"
java -Xmx24m -cp "$build/pure-tests" org.paulyang.pmcalutlite.StoreReceiptTest "$build/receipt-test"
javac --release 7 -Xlint:-options -d "$build/pure-tests" "$src/CalibrationPlan.java" "$src/CalibrationRun.java" "$src/StoreReceipt.java" "$tests/CalibrationTest.java"
java -Xmx24m -cp "$build/pure-tests" org.paulyang.pmcalutlite.CalibrationTest "$build/calibration-test"
javac --release 7 -Xlint:-options -d "$build/pure-tests" "$src/ResumeRecovery.java" "$tests/ResumeRecoveryTest.java"
java -Xmx24m -cp "$build/pure-tests" org.paulyang.pmcalutlite.ResumeRecoveryTest
for name in CaptureAttemptTest JournalTest LogWriterTest; do java -Xmx24m -cp "$build/pure-tests" "org.paulyang.pmcalutlite.$name" "$build/log-test"; done
find "$tests/stubs" -name '*.java' | sort > "$build/stubs.txt"
for kind in pipeline session; do
  find "$tests/$kind" -name '*.java' | sort > "$build/$kind-tests.txt"
  if [[ "$kind" == pipeline ]]; then echo "$src/LutCapture.java" >> "$build/$kind-tests.txt"; fi
  if [[ "$kind" == session ]]; then echo "$tests/StylePreviewTest.java" >> "$build/$kind-tests.txt"; fi
  for name in CameraExposureDriver CameraControlDriver CameraInputs CameraFocusMagnifier CaptureStoreEvents; do echo "$build/generated/$name.java" >> "$build/$kind-tests.txt"; done
  javac --release 7 -encoding UTF-8 -Xlint:-options -d "$build/$kind-tests" @"$build/stubs.txt" @"$build/$kind-tests.txt" "${preview[@]}" \
    "${controls[@]}" "$src/AppConfig.java" "$src/LutFiles.java" "$src/ViewfinderState.java" "$src/StoreReceipt.java" "$src/CalibrationPlan.java" "$src/CalibrationRun.java" "$src/FnSlots.java" "$src/ShootingControls.java" "$src/ControlPanel.java" "$src/MenuKeys.java" "$src/CameraSession.java" "$src/CaptureAttempt.java" "$src/CaptureStartup.java" "$src/DisplaySession.java" "$src/LutCacheFiles.java" "$src/CameraSettings.java" "$src/CameraSettingsReader.java" "$src/NativeBindings.java" "$build/generated/SonyGraphicsPrecision.java" "$build/generated/CaptureMemoryMap.java"
done
java -Xmx24m -cp "$build/pipeline-tests" org.paulyang.pmcalutlite.LutCaptureTest
java -Xmx24m -cp "$build/pipeline-tests" org.paulyang.pmcalutlite.StartupTest "$build/startup-test"
java -Xmx24m -cp "$build/pipeline-tests" org.paulyang.pmcalutlite.CacheFilesTest "$build/cache-test"
java -Xmx24m -cp "$build/pipeline-tests" org.paulyang.pmcalutlite.LutWorkflowTest "$build/lut-workflow-test"
java -Xmx24m -cp "$build/pipeline-tests" org.paulyang.pmcalutlite.PreviewCacheTest "$build/preview-cache-test"
java -Xmx24m -cp "$build/session-tests" org.paulyang.pmcalutlite.CameraSessionTest
java -Xmx24m -cp "$build/session-tests" org.paulyang.pmcalutlite.PreviewCameraTest
java -Xmx24m -cp "$build/session-tests" org.paulyang.pmcalutlite.PreviewSessionTest
java -Xmx24m -cp "$build/session-tests" org.paulyang.pmcalutlite.CalibrationSessionTest "$build/calibration-session-test"
java -Xmx24m -cp "$build/session-tests" org.paulyang.pmcalutlite.ShootingControlsTest
java -Xmx24m -cp "$build/session-tests" org.paulyang.pmcalutlite.ViewfinderTest
java -Xmx24m -cp "$build/session-tests" org.paulyang.pmcalutlite.DisplaySessionTest
python3 "$tests/native_review.py" "$build"
python3 "$tests/offload_cache.py" "$build"
