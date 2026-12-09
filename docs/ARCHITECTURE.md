# Shecan Android 0.2.0 architecture

## Changes from 0.1.0
- Kotlin Android integration added; the deterministic protocol reducer and tested legacy UI helpers remain Java for low-risk incremental migration.
- Removed the permanent Foreground Service and its notification/FGS permissions.
- A process-scoped `ConnectivityManager.registerDefaultNetworkCallback` observer enqueues a unique one-time WorkManager job on default-network and link-property events.
- `ShecanUpdateWorker` performs one bounded HTTPS request; WorkManager owns deferred exponential retry.
- Boot/package replacement uses the existing receiver to enqueue recovery only when user preference is enabled. No HTTP work runs in a receiver.
- Quick Settings tile remains a real `TileService`; it toggles the persisted desired state and queues/cancels work.
- No periodic work, polling loop, alarm, wake lock, DNS modification, VPN service, or permanent foreground service.

## Deliberate limitations
- A process-scoped callback is not a permanent OS listener. If Android kills the app process, a network transition can be missed until process recreation, a boot/package event, app resume, or manual update. WorkManager is deferred and not real-time.
- WorkManager jobs can be delayed by Doze, quotas, battery saver, and OEM policies.
- Link properties do not expose every public-IP change behind NAT.
- This is a staged Kotlin migration: Activity and small storage/UI helpers remain Java; new scheduling and worker integration are Kotlin.
- No device validation or APK build is claimed unless the build report says so.
