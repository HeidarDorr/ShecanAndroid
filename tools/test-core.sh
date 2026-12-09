#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
OUT="build/host-tests"
mkdir -p "$OUT"
javac -encoding UTF-8 --release 17 -Xlint:all -Werror -d "$OUT" \
  app/src/main/java/ir/personal/shecan/core/*.java tests/CoreTests.java
java -ea -cp "$OUT" ir.personal.shecan.core.CoreTests
