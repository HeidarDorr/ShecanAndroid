# Shecan Android 0.2.0

Low-activity Android client for submitting a personal Shecan IP-update URL. Native Android UI and legacy deterministic Java protocol helpers are retained; scheduling/network observation are Kotlin.

- Process-scoped `ConnectivityManager.registerDefaultNetworkCallback`
- Unique one-time WorkManager jobs for HTTPS updates and deferred retries
- No permanent foreground service, notification, periodic work, polling loop, alarm or wake lock
- Quick Settings `TileService` toggles the desired auto-update state
- Update URL encrypted with Android Keystore AES-GCM; never put the URL in Git
- Does not configure DNS, Private DNS, APN or VPN; no Windows Guard equivalent

See `README_FA.md`, `docs/ARCHITECTURE.md`, and `docs/DEVICE_TESTS_FA.md`.

**Build state:** source checks and host core tests pass. Android Gradle compilation, APK creation and Pixel 7 runtime/battery tests have not been performed in this environment.
