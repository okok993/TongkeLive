@echo off
setlocal
set "ROOT=%~dp0"
set "TEMP=%ROOT%tools\tmp"
set "TMP=%TEMP%"
set "ADB=%ROOT%tools\android-sdk\platform-tools\adb.exe"
"%ADB%" devices
"%ADB%" install -r --no-streaming "%ROOT%dist\TongkeLive-1.2.1.apk"
pause
