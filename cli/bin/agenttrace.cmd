@echo off
setlocal
set "SCRIPT_DIR=%~dp0"
for %%I in ("%SCRIPT_DIR%..") do set "CLI_DIR=%%~fI"
set "JAR_PATH=%CLI_DIR%\target\agenttrace-cli.jar"

if not exist "%JAR_PATH%" (
    for %%I in ("%CLI_DIR%\..") do set "REPO_ROOT=%%~fI"
    call mvn -f "%REPO_ROOT%\pom.xml" -pl cli -am package -DskipTests -q
    if errorlevel 1 exit /b %errorlevel%
)

java -jar "%JAR_PATH%" %*
exit /b %errorlevel%
