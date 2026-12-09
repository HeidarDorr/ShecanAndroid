# Test report — 0.2.0

## Passed source checks
- Java deterministic core tests: 109,616 assertions passed (5,000 hostile URL hosts, 10,000 duplicate network events, 50,000 seeded state-machine events).
- Java syntax parser: 13 production Java files parsed; this is not Android symbol resolution.
- Structural checks: 50 checks passed, including manifest permissions, no permanent FGS, no periodic work/polling/WakeLock, WorkManager one-shot scheduling, bounded HTTPS response, Keystore credential storage and tile binding.
- AndroidManifest and resource XML parse.
- Kotlin sources were syntax-scanned by the standalone compiler; Android/AndroidX references were unresolved because Android SDK and Gradle dependencies are not installed. No Kotlin type-check/build success is claimed.

## Not tested
- Android Gradle compilation, Kotlin type resolution, manifest merge, Android Lint or APK assembly.
- Runtime WorkManager behavior on Android 17 / Pixel 7.
- Real Shecan endpoint success body and rate limits against a current account.
- Reboot, process death, Doze, VPN and battery measurements.

The environment used to prepare this source had Java 21 but no Android SDK or Gradle. This report is not an APK build success or a battery-performance claim.
