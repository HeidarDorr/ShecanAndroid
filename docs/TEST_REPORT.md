# Test report — 0.2.0

## Source checks
- Kotlin sources added for application network observer and WorkManager worker.
- Foreground service component and FGS permissions removed from manifest.
- Permanent notification and service implementation removed.
- Unique work name serializes jobs; KEEP coalesces duplicate network events; manual update may replace pending work.
- No PeriodicWorkRequest, AlarmManager, WakeLock, or repeating Handler was introduced.

## Not tested
- Android Gradle compilation and Lint.
- Runtime WorkManager behavior on Android 17 / Pixel 7.
- Real Shecan endpoint success body and rate limits.
- Reboot, process death, Doze, VPN and battery measurements.

The environment used to prepare this source did not have Android SDK or Gradle installed; do not treat this report as an APK build success.
