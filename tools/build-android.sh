#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
command -v java >/dev/null || { echo 'Install JDK 17 first.' >&2; exit 1; }
command -v gradle >/dev/null || { echo 'Install Gradle 9.4.1, or use the included GitHub Actions workflow.' >&2; exit 1; }
if [[ -z "${ANDROID_HOME:-${ANDROID_SDK_ROOT:-}}" && ! -f local.properties ]]; then
  echo 'Set ANDROID_HOME to an Android SDK containing platform 37.0 and build-tools 36.0.0.' >&2
  exit 1
fi
bash tools/test-core.sh
java tools/JavaSyntaxCheck.java
python3 tools/check-contracts.py
gradle --no-daemon :app:lintDebug :app:assembleDebug
printf '\nAPK: %s/app/build/outputs/apk/debug/app-debug.apk\n' "$PWD"
