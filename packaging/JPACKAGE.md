# WorkHour packaging notes

WorkHour uses Maven Shade to create a runnable JAR at:

```text
target/WorkHour.jar
```

Build it with:

```bash
mvn clean package
```

Run it directly with:

```bash
java -jar target/WorkHour.jar
```

## Windows installer

Use a JDK that includes `jpackage`.

```bat
scripts\package-windows.bat
```

or PowerShell:

```powershell
.\scripts\package-windows.ps1
```

The installer is written to:

```text
dist
```

## Linux app image

```bash
scripts/package-linux.sh
```

## Notes

- The runtime app icon is loaded from `src/main/resources/icons/workhour.png`.
- The Windows installer uses `src/main/resources/icons/workhour.ico`.
- User data is not bundled into the installer. The local database remains in `<user-home>/.workhour/workhour.mv.db`.
- Always use the app's Backup / Restore screen before testing restore or migration behavior.
