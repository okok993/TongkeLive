@echo off
setlocal
set "ROOT=%~dp0"
set "JAVA_HOME=%ROOT%tools\jdk\jdk-21.0.2"
set "ANDROID_HOME=%ROOT%tools\android-sdk"
set "ANDROID_SDK_ROOT=%ANDROID_HOME%"
set "ANDROID_USER_HOME=%ROOT%tools\android-home"
set "GRADLE_USER_HOME=%ROOT%tools\gradle-home"
set "TEMP=%ROOT%tools\tmp"
set "TMP=%TEMP%"
if not exist "%TEMP%" mkdir "%TEMP%"
call "%ROOT%tools\gradle-8.9\bin\gradle.bat" -p "%ROOT%." assembleDebug --console=plain --no-daemon
if errorlevel 1 exit /b %errorlevel%
echo.
echo APK: %ROOT%app\build\outputs\apk\debug\app-debug.apk
pause
