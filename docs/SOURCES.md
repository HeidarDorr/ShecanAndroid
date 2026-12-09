# Sources and provenance

Reviewed 2026-12-03. Public platform documentation is distinct from supplied-file evidence and our implementation decisions. This is not a claim that the APK or live account has been tested.

## User-supplied artifact

`ShecanTray-1.1.4-SessionSync-win-x64.zip`, SHA-256 `b4c57c3a1f3f8a0a6ba3bdd624fa4aa7489ac0d6b30ec85a43e8bf2990e84c0e`.

Read README.md, README_FA.txt, README_FA.html, SESSION_SYNC_REPORT.md, BOOT_FIX_REPORT.md, TEST_REPORT.md, SOURCES.md and inspected setup/diagnostic scripts plus executable PE metadata/ASCII/UTF-16 strings. See WINDOWS_REVIEW_FA.md for scope, conflicts and offsets. The original source was absent; the EXE was not executed. Bundled Windows test reports are reports from that artifact, not rerun results here.

## Official public references

* Android 17 SDK and API 37 configuration: https://developer.android.com/about/versions/17/setup-sdk
* Android 17 changes for all apps: https://developer.android.com/about/versions/17/behavior-changes-all
* Android 17 target-specific changes: https://developer.android.com/about/versions/17/behavior-changes-17
* AGP 9.2 compatibility and 9.2.1 fixes: https://developer.android.com/build/releases/agp-9-2-0-release-notes
* Event-driven default-network observation, network capabilities and LinkProperties: https://developer.android.com/develop/connectivity/network-ops/reading-network-state
* Quick Settings tiles: https://developer.android.com/develop/ui/views/quicksettings-tiles
* TileService lifecycle and launch APIs: https://developer.android.com/reference/android/service/quicksettings/TileService
* StatusBarManager requestAddTileService: https://developer.android.com/reference/android/app/StatusBarManager
* Foreground service types, specialUse rationale and review: https://developer.android.com/develop/background-work/services/fgs/service-types
* Background foreground-service start restrictions and exceptions: https://developer.android.com/develop/background-work/services/fgs/restrictions-bg-start
* dataSync/mediaProcessing foreground timeouts: https://developer.android.com/develop/background-work/services/fgs/timeout
* Doze and App Standby limitations: https://developer.android.com/training/monitoring-device-state/doze-standby
* PowerManager idle/light-idle APIs: https://developer.android.com/reference/android/os/PowerManager
* Platform Notification.Builder APIs (not AndroidX NotificationCompat): https://developer.android.com/reference/android/app/Notification.Builder
* Official Shecan service and separate DNS setup/account plans: https://shecan.ir/

The personal DDNS reply contract was not independently obtained as a public official API specification. The parser is inferred conservatively from observable supplied executable tokens, with unknown replies not counted as success. A real account integration test remains required. Do not infer a Private DNS hostname or plan capacity from this implementation.
