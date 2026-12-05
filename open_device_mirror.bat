@echo off
title Android Device Hub Screen Mirror
echo ======================================================================
echo   Launching Android Device Hub Mirror for DocLite
echo   Device: emulator-5554 (Pixel 6, Android 14)
echo ======================================================================
echo.

set "ANDROID_AVD_HOME=E:\Development\Android-AVD"
set "ANDROID_USER_HOME=E:\Development\Android-AVD"
set "ANDROID_HOME=E:\Development\Android SDK"
set "PATH=E:\Development\Android-AVD\bin;E:\Development\Android SDK\platform-tools;%PATH%"

echo Checking for connected emulator...
adb devices | findstr /i "device" | findstr /i "emulator-5554" >nul
if %errorlevel% neq 0 (
    echo Emulator is starting up on Drive E:...
    cd /d "E:\Development\Android SDK\emulator"
    start "" "emulator.exe" -avd "DocLitePhone" -no-audio -no-boot-anim -accel on
    echo Waiting for emulator to connect...
    adb wait-for-device
)

echo Waiting for emulator to be ready...
adb wait-for-device

echo Starting interactive real-time screen mirror...
"E:\Development\Android-AVD\bin\android-cli.exe" device hub --device=emulator-5554
pause
