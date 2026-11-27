#!/usr/bin/env bash
set -euo pipefail
build="$1"
src=src/org/paulyang/pmcalutlite
tests=tests
mkdir -p "$build/pure-tests" "$build/pipeline-tests" "$build/session-tests"
javac --release 7 -Xlint:-options -d "$build/pure-tests" "$src/CaptureAttempt.java" "$tests/CaptureAttemptTest.java" \
  "$build/generated/Journal.java" "$build/generated/LogWriter.java" "$build/generated/JournalTest.java" "$build/generated/LogWriterTest.java"
javac --release 7 -Xlint:-options -d "$build/pure-tests" "$src/ReviewFit.java" "$tests/ReviewFitTest.java"
java -Xmx24m -cp "$build/pure-tests" org.paulyang.pmcalutlite.ReviewFitTest
for name in CaptureAttemptTest JournalTest LogWriterTest; do java -Xmx24m -cp "$build/pure-tests" "org.paulyang.pmcalutlite.$name" "$build/log-test"; done
find "$tests/stubs" -name '*.java' | sort > "$build/stubs.txt"
for kind in pipeline session; do
  find "$tests/$kind" -name '*.java' | sort > "$build/$kind-tests.txt"
  if [[ "$kind" == pipeline ]]; then echo "$src/LutCapture.java" >> "$build/$kind-tests.txt"; fi
  javac --release 7 -encoding UTF-8 -Xlint:-options -d "$build/$kind-tests" @"$build/stubs.txt" @"$build/$kind-tests.txt" \
    "$src/CameraSession.java" "$src/CaptureAttempt.java" "$src/CaptureStartup.java" "$src/DisplaySession.java" "$src/LutCacheFiles.java" "$build/generated/SonyGraphicsPrecision.java" "$build/generated/CaptureMemoryMap.java"
done
java -Xmx24m -cp "$build/pipeline-tests" org.paulyang.pmcalutlite.LutCaptureTest
java -Xmx24m -cp "$build/pipeline-tests" org.paulyang.pmcalutlite.StartupTest "$build/startup-test"
java -Xmx24m -cp "$build/pipeline-tests" org.paulyang.pmcalutlite.CacheFilesTest "$build/cache-test"
java -Xmx24m -cp "$build/session-tests" org.paulyang.pmcalutlite.CameraSessionTest
java -Xmx24m -cp "$build/session-tests" org.paulyang.pmcalutlite.DisplaySessionTest
python3 "$tests/native_review.py" "$build"
