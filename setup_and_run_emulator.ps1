# Master Script: Setup AVD & Run End-to-End Verification on Drive E:
param(
    [switch]$SkipExtraction = $false
)

$ErrorActionPreference = "Stop"

$env:JAVA_HOME = "E:\Development\Android Studio\jbr"
$env:ANDROID_HOME = "E:\Development\Android SDK"
$env:ANDROID_SDK_ROOT = "E:\Development\Android SDK"
$env:ANDROID_AVD_HOME = "E:\Development\Android-AVD"
$env:ANDROID_USER_HOME = "E:\Development\Android-AVD"
$env:TEMP = "E:\WebApps\DocLite\.tmp"
$env:TMP = "E:\WebApps\DocLite\.tmp"

$adb = "E:\Development\Android SDK\platform-tools\adb.exe"
$emulator = "E:\Development\Android SDK\emulator\emulator.exe"
$avdmanager = "E:\Development\Android SDK\cmdline-tools\latest\bin\avdmanager.bat"
$zipPath = "E:\WebApps\DocLite\.tmp\x86_64-34_r14.zip"
$sysImgDir = "E:\Development\Android SDK\system-images\android-34\google_apis"
$avdDir = "E:\Development\Android-AVD"
$apkPath = "E:\WebApps\DocLite\app\build\outputs\apk\debug\app-debug.apk"
$samplesDir = "E:\WebApps\DocLite\samples"
$screenshotsDir = "E:\WebApps\DocLite\screenshots"

if (-not (Test-Path $screenshotsDir)) {
    New-Item -ItemType Directory -Path $screenshotsDir -Force | Out-Null
}

# 1. Extraction
if (-not $SkipExtraction) {
    Write-Host "=== 1. Extracting System Image ===" -ForegroundColor Cyan
    if (-not (Test-Path "$sysImgDir\x86_64\system.img")) {
        if (-not (Test-Path $zipPath)) {
            Write-Error "System image zip not found at $zipPath"
        }
        Write-Host "Extracting $zipPath into $sysImgDir..."
        if (-not (Test-Path $sysImgDir)) {
            New-Item -ItemType Directory -Path $sysImgDir -Force | Out-Null
        }
        tar.exe -xf $zipPath -C $sysImgDir
        Write-Host "Extraction completed successfully!" -ForegroundColor Green
    } else {
        Write-Host "System image already extracted at $sysImgDir\x86_64" -ForegroundColor Yellow
    }
}

# 2. Create AVD if not already created
Write-Host "`n=== 2. Creating AVD on Drive E: ===" -ForegroundColor Cyan
if (-not (Test-Path $avdDir)) {
    New-Item -ItemType Directory -Path $avdDir -Force | Out-Null
}

$avdPath = "$avdDir\DocLitePhone.avd"
"no" | & $avdmanager create avd -n "DocLitePhone" -k "system-images;android-34;google_apis;x86_64" --device "pixel_6" -p $avdPath -f
Write-Host "AVD created successfully at $avdPath" -ForegroundColor Green

# 3. Configure AVD for minimal resource consumption
$configIni = "$avdPath\config.ini"
if (Test-Path $configIni) {
    Write-Host "Optimizing AVD config for low RAM and smooth performance..."
    $content = Get-Content $configIni
    # Adjust RAM to 2048 MB, heap to 256 MB
    $content = $content | ForEach-Object {
        if ($_ -match "^hw.ramSize=") { "hw.ramSize=2048" }
        elseif ($_ -match "^vm.heapSize=") { "vm.heapSize=256" }
        else { $_ }
    }
    $content | Set-Content $configIni
}

# Ensure DocLitePhone.ini points to $avdPath
$iniFile = "$avdDir\DocLitePhone.ini"
@"
avd.ini.encoding=UTF-8
path=$avdPath
path.rel=DocLitePhone.avd
target=android-34
"@ | Set-Content $iniFile -Encoding Ascii

Write-Host "AVD configuration confirmed on Drive E:." -ForegroundColor Green

