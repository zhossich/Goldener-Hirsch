@echo off
setlocal
cd /d "%~dp0"
set "GH_JAVA="
for /d %%J in ("%ProgramFiles%\Java\jdk-21*") do if exist "%%~fJ\bin\java.exe" set "GH_JAVA=%%~fJ\bin\java.exe"
if not defined GH_JAVA if defined JAVA_HOME if exist "%JAVA_HOME%\bin\java.exe" set "GH_JAVA=%JAVA_HOME%\bin\java.exe"
if not defined GH_JAVA set "GH_JAVA=java"
if exist "target\goldener-hirsch.jar" (
    "%GH_JAVA%" -jar "target\goldener-hirsch.jar" %*
) else (
    "%GH_JAVA%" -jar "goldener-hirsch.jar" %*
)
if errorlevel 1 pause
