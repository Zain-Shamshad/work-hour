@echo off
setlocal
cd /d "%~dp0.."
echo Building WorkHour runnable JAR...
call mvn clean package
if errorlevel 1 exit /b %errorlevel%
echo.
echo Created: target\WorkHour.jar
echo Run with: java -jar target\WorkHour.jar
