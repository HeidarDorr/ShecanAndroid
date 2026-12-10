#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
command -v kotlinc >/dev/null || { echo 'Host worker tests require Kotlin CLI (tested with 1.9.0); production Android compilation uses AGP.' >&2; exit 1; }
OUT=build/worker-host-tests
mkdir -p "$OUT/java" "$OUT/kotlin" "$OUT/reports"
find tests/host-stubs -name '*.java' -print > "$OUT/java-sources.txt"
find app/src/main/java/ir/personal/shecan/core -name '*.java' -print >> "$OUT/java-sources.txt"
for f in Store StateHub Diagnostics Messages; do
  echo "app/src/main/java/ir/personal/shecan/$f.java" >> "$OUT/java-sources.txt"
done
javac -encoding UTF-8 --release 17 -d "$OUT/java" @"$OUT/java-sources.txt"
kotlinc -jvm-target 17 -classpath "$OUT/java" \
  tests/host-stubs/androidx/work/Builders.kt \
  app/src/main/java/ir/personal/shecan/ShecanApplication.kt \
  app/src/main/java/ir/personal/shecan/ShecanUpdateWorker.kt \
  tests/WorkerHostTests.kt -d "$OUT/kotlin"
kotlin -classpath "$OUT/java:$OUT/kotlin" ir.personal.shecan.WorkerHostTestsKt
