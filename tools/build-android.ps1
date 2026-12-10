# Build locally on Windows. The first run downloads Gradle from its official distribution service.
# Android SDK platform 37.0 + build-tools 36.0.0 and JDK 17 must already be installed.
$ErrorActionPreference = 'Stop'
Set-Location (Split-Path $PSScriptRoot -Parent)
$version = '9.4.1'
if (-not (Get-Command java -ErrorAction SilentlyContinue) -or -not (Get-Command javac -ErrorAction SilentlyContinue)) {
    throw 'Install JDK 17 and put java/javac on PATH. The GitHub Actions workflow is an alternative without local SDK setup.'
}
if (-not $env:ANDROID_HOME) {
    if ($env:ANDROID_SDK_ROOT) { $env:ANDROID_HOME = $env:ANDROID_SDK_ROOT }
    elseif (Test-Path "$env:LOCALAPPDATA\Android\Sdk") { $env:ANDROID_HOME = "$env:LOCALAPPDATA\Android\Sdk" }
}
if (-not $env:ANDROID_HOME -or -not (Test-Path "$env:ANDROID_HOME\platforms\android-37.0\android.jar")) {
    throw 'Install Android SDK platform 37.0 in Android Studio > SDK Manager, then set ANDROID_HOME.'
}
if (-not (Test-Path "$env:ANDROID_HOME\build-tools\36.0.0")) {
    throw 'Install Android SDK Build-Tools 36.0.0 in SDK Manager.'
}
$cache = Join-Path $env:LOCALAPPDATA 'ShecanAndroidBuildTools'
$gradle = Join-Path $cache "gradle-$version\bin\gradle.bat"
if (-not (Test-Path $gradle)) {
    New-Item -ItemType Directory -Force $cache | Out-Null
    $zip = Join-Path $cache "gradle-$version-bin.zip"
    $base = "https://services.gradle.org/distributions/gradle-$version-bin.zip"
    [Net.ServicePointManager]::SecurityProtocol = [Net.SecurityProtocolType]::Tls12
    Invoke-WebRequest -UseBasicParsing -Uri $base -OutFile $zip
    $expected = ((Invoke-WebRequest -UseBasicParsing -Uri "$base.sha256").Content).Trim().ToLowerInvariant()
    if ($expected -notmatch '^[0-9a-f]{64}$') { throw 'Invalid official checksum response.' }
    $actual = (Get-FileHash -Algorithm SHA256 $zip).Hash.ToLowerInvariant()
    if ($actual -ne $expected) { Remove-Item $zip -Force; throw 'Gradle checksum verification failed.' }
    Expand-Archive -Path $zip -DestinationPath $cache -Force
}
New-Item -ItemType Directory -Force 'build\host-tests' | Out-Null
$core = @(Get-ChildItem 'app\src\main\java\ir\personal\shecan\core\*.java' | ForEach-Object { $_.FullName })
& javac -encoding UTF-8 --release 17 -Xlint:all -Werror -d 'build\host-tests' @core 'tests\CoreTests.java'
if ($LASTEXITCODE -ne 0) { throw 'Core compilation failed.' }
& java -ea -cp 'build\host-tests' ir.personal.shecan.core.CoreTests
if ($LASTEXITCODE -ne 0) { throw 'Core tests failed.' }
& java 'tools\JavaSyntaxCheck.java'
if ($LASTEXITCODE -ne 0) { throw 'Source syntax check failed.' }
& $gradle --no-daemon :app:lintDebug :app:assembleDebug
if ($LASTEXITCODE -ne 0) { throw 'Android build failed. Preserve the output for diagnosis.' }
Write-Host "APK created: $((Get-Location).Path)\app\build\outputs\apk\debug\app-debug.apk"
Write-Host 'This is a debug-signed test build, not a Play release or device validation.'
