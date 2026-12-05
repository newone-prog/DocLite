# Launch DocLite Android Phone Emulator on Drive E:
$env:ANDROID_AVD_HOME = "E:\Development\Android-AVD"
$env:ANDROID_USER_HOME = "E:\Development\Android-AVD"
$env:ANDROID_HOME = "E:\Development\Android SDK"
$env:ANDROID_SDK_ROOT = "E:\Development\Android SDK"
$env:TEMP = "E:\WebApps\DocLite\.tmp"
$env:TMP = "E:\WebApps\DocLite\.tmp"

Write-Host "======================================================================" -ForegroundColor Cyan
Write-Host "  Starting DocLite Android Phone Emulator on Drive E:" -ForegroundColor Green
Write-Host "  AVD: DocLitePhone (Android 14 / API 34, Google APIs, Pixel 6)" -ForegroundColor White
Write-Host "======================================================================" -ForegroundColor Cyan

Start-Process -FilePath "E:\Development\Android SDK\emulator\emulator.exe" -ArgumentList "-avd DocLitePhone -memory 4096 -cores 4 -accel on -gpu host -no-boot-anim"

Write-Host "`nEmulator launched! The interactive phone window is opening on your desktop." -ForegroundColor Green
