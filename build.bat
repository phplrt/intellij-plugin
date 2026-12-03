@echo off
setlocal

rem ----------------------------------------------------------------------------
rem  Builds the archive of the plugin into "build\distributions".
rem
rem    build.bat          the version written in "gradle.properties"
rem    build.bat 4.2.5    the given version
rem ----------------------------------------------------------------------------

set "PROGRAMS=%LOCALAPPDATA%\Programs"
set "VERSION=%~1"

rem Gradle needs a JDK, and every IDE of JetBrains ships one
if not defined JAVA_HOME if exist "%PROGRAMS%\PhpStorm\jbr\bin\java.exe" set "JAVA_HOME=%PROGRAMS%\PhpStorm\jbr"
if not defined JAVA_HOME if exist "%PROGRAMS%\IntelliJ IDEA\jbr\bin\java.exe" set "JAVA_HOME=%PROGRAMS%\IntelliJ IDEA\jbr"

if not defined JAVA_HOME (
    echo No JDK has been found: set JAVA_HOME to the one to build with.
    exit /b 1
)

if defined VERSION (
    call "%~dp0gradlew.bat" -p "%~dp0." buildPlugin "-PpluginVersion=%VERSION%"
) else (
    call "%~dp0gradlew.bat" -p "%~dp0." buildPlugin
)

if errorlevel 1 exit /b %ERRORLEVEL%

echo.
echo The plugin has been built:
dir /b /s "%~dp0build\distributions\*.zip"
