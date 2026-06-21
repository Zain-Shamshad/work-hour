@echo off
setlocal
cd /d "%~dp0.."
echo Running WorkHour in development mode...
call mvn clean test exec:java
