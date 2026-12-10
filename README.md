# ShecanAndroid 0.2.1

Unofficial personal Shecan IP updater. Native Android UI, Quick Settings tile and one-shot WorkManager jobs. No DNS/VPN changes, permanent foreground service, network polling or periodic worker.

[راهنمای فارسی](README_FA.md) · [Runtime fix and test report](docs/runtimefix3/RUNTIME_FIX_REPORT_FA.md)

## Runtimefix 3

Accept exact bare IPv4 and `ok` responses, matching the supplied Windows binary. Unknown HTTP 200 bodies remain unconfirmed. Bound 429/5xx retries across deferred workers; reject canceled/old-network/old-credential results. Export fixed diagnostic categories without secrets. Reuse the original Windows icon, with no hard-coded black adaptive background.

Build using the root `codemagic.yaml`. Expected artifact: `ShecanAndroid-0.2.1-debug.apk`. SDK37.0, AndroidX and WorkManager initialization fixes are included. No credentials belong in source or CI.

**Source delivery, not a verified APK.** JVM parser tests and production Kotlin worker tests against host fake APIs passed. Android assembly, Lint, device, real endpoint and battery tests have NOT been run for this revision. See the report for scope and known background-execution limitations.
