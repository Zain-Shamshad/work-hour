$ErrorActionPreference = "Stop"
Set-Location (Join-Path $PSScriptRoot "..")

if (-not (Get-Command jpackage -ErrorAction SilentlyContinue)) {
    throw "jpackage was not found. Use JDK 17+ and make sure JAVA_HOME/bin is on PATH."
}

mvn clean package
if (-not (Test-Path "dist")) { New-Item -ItemType Directory -Path "dist" | Out-Null }

jpackage `
  --type exe `
  --name WorkHour `
  --app-version 1.0.0 `
  --vendor WorkHour `
  --input target `
  --main-jar WorkHour.jar `
  --main-class com.workhour.WorkHourApplication `
  --dest dist `
  --icon src/main/resources/icons/workhour.ico `
  --win-menu `
  --win-shortcut `
  --java-options "-Dfile.encoding=UTF-8"

Write-Host "Installer output folder: dist"
