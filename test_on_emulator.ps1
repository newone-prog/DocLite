# DocLite Automated Emulator Test Script
$adb = "E:\Development\Android SDK\platform-tools\adb.exe"
$apk = "E:\WebApps\DocLite\app\build\outputs\apk\debug\app-debug.apk"
$samplesDir = "E:\WebApps\DocLite\samples"
$screenshotsDir = "E:\WebApps\DocLite\screenshots"

if (-not (Test-Path $screenshotsDir)) {
    New-Item -ItemType Directory -Path $screenshotsDir -Force | Out-Null
}

Write-Host "=== 1. Waiting for Device / Emulator to be Ready ===" -ForegroundColor Cyan
& $adb wait-for-device

$booted = $false
while (-not $booted) {
    $out = (& $adb shell getprop sys.boot_completed)
    if ($out -and $out.Trim() -eq "1") {
        $booted = $true
    } else {
        Start-Sleep -Seconds 2
    }
}
Write-Host "Emulator is fully booted!" -ForegroundColor Green

Write-Host "`n=== 2. Installing DocLite APK ===" -ForegroundColor Cyan
& $adb install -r $apk
if ($LASTEXITCODE -eq 0) {
    Write-Host "DocLite installed successfully!" -ForegroundColor Green
} else {
    Write-Host "Installation failed!" -ForegroundColor Red
    exit 1
}

Write-Host "`n=== 3. Pushing Sample Test Documents to /sdcard/Download/ ===" -ForegroundColor Cyan
& $adb shell mkdir -p /sdcard/Download
$files = Get-ChildItem -Path $samplesDir -Include *.pdf, *.docx, *.xlsx, *.pptx, *.csv, *.txt -Recurse
foreach ($f in $files) {
    Write-Host "Pushing $($f.Name)..."
    & $adb push $f.FullName /sdcard/Download/
}

Write-Host "`n=== 4. Launching DocLite Home Screen ===" -ForegroundColor Cyan
& $adb shell am start -n com.doclite.app.debug/com.doclite.app.ui.MainActivity
Start-Sleep -Seconds 3

# Take Screenshot of Home Screen
& $adb shell screencap -p /sdcard/home_screen.png
& $adb pull /sdcard/home_screen.png "$screenshotsDir\01_home_screen.png"
Write-Host "Captured 01_home_screen.png" -ForegroundColor Green

Write-Host "`n=== 5. Testing Viewing Word Document (sample.docx) ===" -ForegroundColor Cyan
& $adb shell am start -a android.intent.action.VIEW -d "file:///sdcard/Download/sample.docx" -t "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
Start-Sleep -Seconds 3
& $adb shell screencap -p /sdcard/docx_view.png
& $adb pull /sdcard/docx_view.png "$screenshotsDir\02_docx_view.png"

Write-Host "`n=== 6. Testing Viewing Excel Spreadsheet (sample.xlsx) ===" -ForegroundColor Cyan
& $adb shell am start -a android.intent.action.VIEW -d "file:///sdcard/Download/sample.xlsx" -t "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
Start-Sleep -Seconds 3
& $adb shell screencap -p /sdcard/xlsx_view.png
& $adb pull /sdcard/xlsx_view.png "$screenshotsDir\03_xlsx_view.png"

Write-Host "`n=== 7. Testing Viewing PowerPoint (sample.pptx) ===" -ForegroundColor Cyan
& $adb shell am start -a android.intent.action.VIEW -d "file:///sdcard/Download/sample.pptx" -t "application/vnd.openxmlformats-officedocument.presentationml.presentation"
Start-Sleep -Seconds 3
& $adb shell screencap -p /sdcard/pptx_view.png
& $adb pull /sdcard/pptx_view.png "$screenshotsDir\04_pptx_view.png"

Write-Host "`n=== 8. Testing Viewing PDF (sample.pdf) ===" -ForegroundColor Cyan
& $adb shell am start -a android.intent.action.VIEW -d "file:///sdcard/Download/sample.pdf" -t "application/pdf"
Start-Sleep -Seconds 3
& $adb shell screencap -p /sdcard/pdf_view.png
& $adb pull /sdcard/pdf_view.png "$screenshotsDir\05_pdf_view.png"

Write-Host "`n=== 9. Measuring RAM Profile (dumpsys meminfo) ===" -ForegroundColor Cyan
$memInfo = & $adb shell dumpsys meminfo com.doclite.app.debug | Select-String "TOTAL PSS:|Native Heap|Java Heap"
Write-Host $memInfo -ForegroundColor Yellow

Write-Host "`n=== DocLite Emulator Verification Complete! ===" -ForegroundColor Green

