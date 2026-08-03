@echo off
REM Double-click me, or run "sync_mod.bat" / "sync_mod.bat -DryRun" from a terminal.
powershell -NoProfile -ExecutionPolicy Bypass -File "%~dp0sync_mod.ps1" %*
echo.
pause
