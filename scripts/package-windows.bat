@echo off
setlocal
cd /d "%~dp0.."

where jpackage >nul 2>nul
if errorlevel 1 (
    echo jpackage was not found. Install/use JDK 17+ and make sure %%JAVA_HOME%%\bin is on PATH.
    exit /b 1
)

call mvn clean package
if errorlevel 1 exit /b %errorlevel%

if not exist dist mkdir dist

echo Building Windows installer with jpackage...
jpackage ^
  --type exe ^
  --name WorkHour ^
  --app-version 1.0.0 ^
  --vendor WorkHour ^
  --input target ^
  --main-jar WorkHour.jar ^
  --main-class com.workhour.WorkHourApplication ^
  --dest dist ^
  --icon src\main\resources\icons\workhour.ico ^
  --win-menu ^
  --win-shortcut ^
  --java-options "-Dfile.encoding=UTF-8"

echo.
echo Installer output folder: dist
