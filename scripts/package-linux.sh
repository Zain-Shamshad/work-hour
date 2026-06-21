#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."

if ! command -v jpackage >/dev/null 2>&1; then
  echo "jpackage was not found. Install/use JDK 17+ and make sure JAVA_HOME/bin is on PATH." >&2
  exit 1
fi

mvn clean package
mkdir -p dist
jpackage \
  --type app-image \
  --name WorkHour \
  --app-version 1.0.0 \
  --vendor WorkHour \
  --input target \
  --main-jar WorkHour.jar \
  --main-class com.workhour.WorkHourApplication \
  --dest dist \
  --icon src/main/resources/icons/workhour.png \
  --java-options "-Dfile.encoding=UTF-8"
