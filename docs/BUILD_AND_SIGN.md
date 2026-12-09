# Build, signing and handoff

## Current status

**No APK, Android compilation, Android Lint run or remote CI execution accompanies this source delivery.** The host environment had OpenJDK 21, but no Android SDK, Gradle, aapt/d8/apksigner or device. SDK downloads failed. Java production core compiles with `--release 17`; Android-dependent files were syntax-parsed without attribution. All Android build and install claims must wait for actual output.

## Pinned toolchain

| Item | Version |
|---|---|
| Android Gradle plugin | 9.2.1 |
| Gradle | 9.4.1 |
| JDK for Android build | 17 |
| compileSdk / targetSdk | 37 / 37 |
| minSdk | 34 |
| Build-Tools | 36.0.0 |
| Android integration language | AGP built-in Kotlin (KGP 2.2.10 with AGP 9.2.x) |
| Existing UI / deterministic core | Java 17 retained as a staged migration to reduce regression risk |
| Work scheduling | AndroidX WorkManager 2.11.0 |
| Runtime dependencies | WorkManager only; no Compose, WebView, analytics, ads or native .so |

AGP 9.0+ has built-in Kotlin support; this project intentionally does not apply the obsolete separate `org.jetbrains.kotlin.android` plugin. Android's migration guide states AGP 9.0 through 9.5 supplies KGP 2.2.10. The AGP 9.2 compatibility page explicitly supports API 37 and lists Gradle 9.4.1, Build-Tools 36.0.0 and JDK 17. The SDK setup page also discusses newer Build-Tools; this project explicitly pins the compatible minimum/default rather than relying on implicit installed-tool choice. No fake wrapper JAR is provided. Build artifacts require dependency access to official Google/Maven/Gradle repositories.

## Local build

Windows: install the prerequisites, set JAVA_HOME/PATH and ANDROID_HOME as appropriate, then run `Build-Windows.cmd`. Its PowerShell script locates the SDK, downloads the official Gradle distribution with SHA-256 comparison, compiles/runs host core tests, parses Java syntax, and asks Gradle to run `:app:lintDebug :app:assembleDebug`. The Windows route does not require Python and does not run the optional structural Python checker.

Linux/macOS: install Gradle 9.4.1, JDK 17, Python 3 and the Android SDK, accept SDK licenses, then run:

```sh
export ANDROID_HOME=/absolute/path/to/Android/Sdk
sdkmanager 'platforms;android-37' 'build-tools;36.0.0'
bash tools/build-android.sh
```

Successful debug output: `app/build/outputs/apk/debug/app-debug.apk`. Debug package: `ir.personal.shecan.debug`. It is for testing, not a Play release. Keep build logs when a task fails; do not rename a ZIP as an APK or skip failed compilation.

## GitHub Actions

Place the project files at repository root, including `.github/workflows/build.yml`. The workflow runs manually or on main/master pushes, installs SDK packages, runs host checks and Android Lint/build, verifies APK signatures and uploads `ShecanAndroid-build-output`.

The workflow has been supplied, not executed or registered in a connected account. The Kotlin plugin and WorkManager artifacts are downloaded by Gradle from configured repositories. On failure it tries to upload logs; the artifact may contain only reports, so check the job result and actual APK. It has read-only contents permission and does not publish releases or deploy to a phone.

Without signing secrets it builds debug. Fresh CI runners do not share a debug key, so subsequent debug APKs may require uninstall/reinstall, which loses local configuration. For stable upgrades, create and safely back up a persistent release key. Never send the private keystore or personal update link in a support archive.

Example key creation on your own secure machine; keytool prompts for passwords:

```sh
keytool -genkeypair -v -keystore shecan-personal.jks -alias shecan \
  -keyalg RSA -keysize 3072 -validity 10000
```

Keep the key outside the source tree. Put these **repository Actions secrets** in GitHub:

| Secret | Content |
|---|---|
| ANDROID_KEYSTORE_BASE64 | Base64-encoded keystore bytes |
| ANDROID_STORE_PASSWORD | Keystore password |
| ANDROID_KEY_ALIAS | Alias, e.g. shecan |
| ANDROID_KEY_PASSWORD | Key password |

Base64 is encoding, not encryption; treat its entire value as a private signing key. The workflow decodes it to the runner temp directory, builds a signed release, removes the temporary file on shell exit, verifies the APK and produces a SHA-256 file. Avoid untrusted workflow changes or untrusted code while secrets are accessible. GitHub-hosted CI is a separate trust boundary.

Release package: `ir.personal.shecan`. Debug and release are different apps and have separate local configuration/tile services. Switching to release is not an in-place debug upgrade; disable/remove the old test app to avoid two active updaters.

For local release signing, set `SHECAN_KEYSTORE_FILE` (absolute path), `SHECAN_STORE_PASSWORD`, `SHECAN_KEY_ALIAS`, `SHECAN_KEY_PASSWORD`, then run:

```sh
gradle --no-daemon :app:lintRelease :app:assembleRelease
```

Without these environment variables, a release build is unsigned and not an installable signed deliverable. A signing key is not included in this project. Losing the release key generally prevents an ordinary in-place update with the same package identity; preserve it securely.

## Developer handoff priorities

1. Run the actual Android/Kotlin build and Lint with the pinned SDK; fix any Android API/manifest/resource/Gradle issues without weakening security checks.
2. Run device acceptance on Pixel 7 / Android 17, especially Quick Settings lifecycle, WorkManager recovery, process restart, rapid stop/start and user-present handling.
3. Test the reply parser against the real service using the user's own credential only on their device. Do not log full URLs, raw bodies or secrets to diagnose unknown replies.
4. Measure idle CPU/wakeups and request counts, then battery under controlled conditions. No percentage or zero-overhead claim is established by host tests.
5. Keep the reducer/one-state-source/no-polling architecture and add regression tests for any discovered race. Live network and Android lifecycle tests remain necessary beyond deterministic host tests.
