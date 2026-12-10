# Architecture — 0.2.1

Application process-scoped default-network callback → unique one-shot WorkManager job → bounded HTTPS GET → strict response parser → shared preferences / main-thread StateHub → Activity / Quick Settings tile / diagnostics.

Only fixed status categories are persisted. Credential storage uses Android Keystore AES-GCM; original URL validation remains in Endpoint. IPv4-only response and exact `ok` recognition are based on the provided Windows 1.1.4 executable, not an independently published complete service contract.

The WorkManager executor is serial. OS events coalesce using a one-shot initial delay; no recurring network timer is added. Persistent request cooldown and server Retry-After are enforced before HTTP. Error budget is propagated through delayed jobs; it is not reset when a replacement Worker is constructed. Unknown bodies and auth errors do not have automatic retry loops.

Control/credential generation, stopped state, and current network are checked before accepting results. Already-sent requests cannot be recalled from the server. Network changes around OS callback delivery are not made atomic with remote HTTP side effects.

No permanent foreground service means callbacks do not survive process death. WorkManager execution can be deferred by Android; there is no guarantee of immediate boot/handover handling or detection of all public-IP changes. This patch does not change those architectural constraints.

Host fake-platform tests exercise production Kotlin workers and Java state/diagnostic code. They are NOT Android instrumentation tests and do not simulate scheduler timing, lifecycle, hardware, real TLS, Keystore or battery.
