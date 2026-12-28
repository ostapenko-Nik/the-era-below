@echo off
setlocal
cd /d "%~dp0"
title The Era Below
if not exist gradlew.bat (
  echo gradlew.bat not found. Extract the whole zip first, then run START.bat again.
  pause
  exit /b 1
)
set "JDK=%~dp0.jdk"
if exist "%JDK%\bin\java.exe" goto local
if defined JAVA_HOME "%JAVA_HOME%\bin\java.exe" -version 2>&1 | findstr /r /c:"version .21" >nul && goto run
if not defined JAVA_HOME java -version 2>&1 | findstr /r /c:"version .21" >nul && goto run
echo Java 21 not found. It will be downloaded from adoptium.net into this folder (about 200 MB).
echo Nothing is installed into Windows. Close this window to cancel.
pause
powershell -NoProfile -Command "$ErrorActionPreference='Stop'; $ProgressPreference='SilentlyContinue'; [Net.ServicePointManager]::SecurityProtocol='Tls12'; Invoke-WebRequest -UseBasicParsing 'https://api.adoptium.net/v3/binary/latest/21/ga/windows/x64/jdk/hotspot/normal/eclipse' -OutFile 'jdk.zip'; Expand-Archive 'jdk.zip' '.jdk-tmp' -Force; Move-Item (Get-ChildItem '.jdk-tmp' -Directory | Select-Object -First 1).FullName '.jdk'; Remove-Item 'jdk.zip'; Remove-Item '.jdk-tmp' -Recurse"
if not exist "%JDK%\bin\java.exe" (
  echo Java download failed. Send a screenshot of this window.
  pause
  exit /b 1
)
:local
set "JAVA_HOME=%JDK%"
:run
echo Starting Minecraft. The first start downloads files and takes a while.
call gradlew.bat runClient
echo.
echo Finished. If the game did not open, send a screenshot of this window.
pause
