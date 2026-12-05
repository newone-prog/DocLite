@echo off
title DocLite Android Phone Emulator
echo ======================================================================
echo   Starting DocLite Android Phone Emulator on Drive E:
echo   AVD: DocLitePhone (Android 14 / API 34, Google APIs, Pixel 6)
echo   Theme: Tinted Dark Liquid Glass
echo ======================================================================
echo.

set "ANDROID_AVD_HOME=E:\Development\Android-AVD"
set "ANDROID_USER_HOME=E:\Development\Android-AVD"
set "ANDROID_HOME=E:\Development\Android SDK"
set "ANDROID_SDK_ROOT=E:\Development\Android SDK"
set "TEMP=E:\WebApps\DocLite\.tmp"
set "TMP=E:\WebApps\DocLite\.tmp"

echo Launching Android Phone Emulator...
cd /d "E:\Development\Android SDK\emulator"
start "" "emulator.exe" -avd "DocLitePhone" -memory 4096 -cores 4 -accel on -gpu host -no-boot-anim

echo.
echo The phone emulator window will appear on your desktop.
echo DocLite with Tinted Dark Liquid Glass theme is ready to test!
echo.
pause
