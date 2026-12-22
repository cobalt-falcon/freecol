@echo off
setlocal
cd /d "%~dp0"
set "HERALDRY_JAVA=javaw.exe"
if defined JAVA_HOME if exist "%JAVA_HOME%\bin\javaw.exe" set "HERALDRY_JAVA=%JAVA_HOME%\bin\javaw.exe"
if not exist "jar\FreeCol.jar" (
  echo FreeCol.jar is missing. Build the project first.
  pause
  exit /b 1
)
start "FreeCol Heraldry Editor" "%HERALDRY_JAVA%" -cp "%~dp0jar\FreeCol.jar;%~dp0jar\*" net.sf.freecol.tools.HeraldryEditor --data-dir "%~dp0data" %*
