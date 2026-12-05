param(
    [Parameter(Position = 0)]
    [string]$Task = ":app:assembleDebug",
    [switch]$Install
)

$ErrorActionPreference = "Stop"
$RepoRoot = Resolve-Path (Join-Path $PSScriptRoot "..")
$Tooling = Join-Path $RepoRoot ".cache\platform-tooling"

if (-not $env:JAVA_HOME) {
    if (Test-Path "C:\Env\jdk\jdk-17\bin\javac.exe") {
        $env:JAVA_HOME = "C:\Env\jdk\jdk-17"
    }
}
if (-not $env:ANDROID_HOME) {
    $env:ANDROID_HOME = Join-Path $Tooling "android-sdk"
}
$env:ANDROID_SDK_ROOT = $env:ANDROID_HOME
if (-not $env:GRADLE_USER_HOME) {
    $env:GRADLE_USER_HOME = Join-Path $Tooling "gradle"
}
$env:PATH = "$env:JAVA_HOME\bin;$env:ANDROID_HOME\platform-tools;$env:PATH"

Push-Location $PSScriptRoot
try {
    & ".\gradlew.bat" $Task "--no-daemon" "--console=plain"
    if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
    $apk = Join-Path $PSScriptRoot "app\build\outputs\apk\debug\app-debug.apk"
    if (Test-Path $apk) {
        Copy-Item -LiteralPath $apk -Destination (Join-Path $PSScriptRoot "app\build\outputs\apk\debug\MokiNaiv.apk") -Force
    }
    if ($Install) {
        & "adb" install -r $apk
    }
} finally {
    Pop-Location
}
