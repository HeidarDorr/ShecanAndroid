# Validation report — 0.1.0

Date: 2026-12-03. **Delivery is source-only: no Android APK was built.**

## Executed in this environment

The production core (`Endpoint`, `Reply`, `UpdateEngine`) was compiled using OpenJDK 21.0.12.1 with Java 17 release compatibility, all javac lint warnings enabled and treated as errors:

```text
javac -encoding UTF-8 --release 17 -Xlint:all -Werror ...
java -ea ... ir.personal.shecan.core.CoreTests
```

The final checks were rerun after notification permission synchronization and HTTP cleanup changes. Actual captured outputs are in `reports/` alongside this file.

| Check | Actual result | Scope |
|---|---|---|
| `bash tools/test-core.sh` | PASS, 109,616 assertions | Production pure-Java core and deterministic fake scheduler/transport |
| Hostile endpoint inputs | 5,000 generated host cases | Strict host/parser rejection; part of the assertion total, not separate live security tests |
| Duplicate network events | 10,000 repeated events | Reducer does not schedule unnecessary requests after confirmation |
| Seeded reducer sequence | 50,000 generated events, fixed seed 20261203 | State-machine invariants and regression coverage, not 50,000 device scenarios |
| `java tools/JavaSyntaxCheck.java` | PASS, 16 production Java files | `JavacTask.parse()` syntax only, **no Android symbol resolution** |
| `python3 tools/check-contracts.py` | PASS, 51 checks | Permissions, XML syntax, source structure, one HTTP boundary and security/lifecycle markers |
| Bash syntax | PASS for both shell scripts | Parsing only; actual Android build command was not run |
| Workflow YAML | Parsed and basic expected-job/step structure checked | Not a GitHub Actions execution, shellcheck, actionlint or Gradle build |
| Final source archive | CRC and source SHA-256 manifest checked at packaging | Packaging integrity, not build or runtime correctness |

### Core scenario coverage

The hand-written scenarios cover accepted/rejected URL shapes and credential-safe error messages; conservative reply classification; Retry-After seconds/date parsing and overflow handling; event debounce and minimum request spacing; absence of steady-state polling; network transition and stale-reply discard; off/re-enable invalidation; offline/VPN/captive/blocked/idle gates; bounded retry exhaustion; manual retry without bypassing server cooldown; and authentication-error suppression. The fuzz test repeatedly checks basic state/cooldown invariants.

The assertion count includes repeated deterministic fuzz assertions. It must **not** be presented as 109,616 independent real-world tests, a coverage percentage, or proof of battery efficiency.

### Exact output

```text
PASS: 109616 assertions; 5000 hostile hosts; 10000 duplicate network events; 50000 seeded state-machine events.
Scope: production Java core only. Not an Android compilation, device test, HTTP integration test or battery measurement.
PASS: syntax parsed for 16 production Java files (no Android symbol resolution).
PASS: 51 structural checks; 16 production Java sources; XML resources parsed.
Scope: source structure only; not Android API resolution, manifest merge, Lint, emulator or device validation.
PASS: both Bash scripts parsed; Android build script not executed.
```

## Not executed / not established

* Android Gradle build, Android API attribution, resource linking, manifest merging, DEX generation, APK signing/verification and Android Lint.
* GitHub Actions or a local Windows PowerShell build. The scripts/workflow are provided instructions, not successful runs.
* Emulator installation, Pixel 7 / Android 17 installation or other hardware acceptance.
* Android lifecycle, real tile updates, notification permission changes, process death, boot restore, Doze/App Standby or foreground-service runtime behavior.
* Live authenticated Shecan requests, real reply grammar, DNS/VPN routing, IPv4/IPv6 registration, redirects/captive networks or account plan behavior.
* Real Keystore integration and data-extraction/backup tests on a device.
* CPU, RAM, wakeup, network-byte or battery-energy measurement. No numerical performance claim is made.

The environment had no Android SDK/build toolchain. Attempts to obtain the SDK were blocked by environment/download access; therefore this package must not be called a tested or installable Android release. The original Windows EXE was inspected, not executed or rebuilt. Its bundled test report is not evidence that these Android tests ran.

## Reproduction

```sh
bash tools/test-core.sh
java tools/JavaSyntaxCheck.java
python3 tools/check-contracts.py
bash -n tools/build-android.sh
bash -n tools/test-core.sh
```

After obtaining the toolchain, run the actual Android build/Lint and then the device checklist in `DEVICE_TESTS_FA.md`. Preserve failures instead of suppressing checks to obtain a nominal artifact. Live testing should not disclose the credential-bearing URL or raw service response.
