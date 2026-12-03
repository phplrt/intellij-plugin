@echo off
setlocal

rem ----------------------------------------------------------------------------
rem  Starts PhpStorm with the plugin installed.
rem
rem    run-ide.bat                         the installed PhpStorm
rem    run-ide.bat "C:\path\to\PhpStorm"   the PhpStorm installed there
rem    run-ide.bat download                the PhpStorm the plugin is compiled against
rem ----------------------------------------------------------------------------

set "PROGRAMS=%LOCALAPPDATA%\Programs"
set "IDE=%~1"

if not defined IDE if exist "%PROGRAMS%\PhpStorm\product-info.json" set "IDE=%PROGRAMS%\PhpStorm"
if /i "%IDE%"=="download" set "IDE="

rem Gradle needs a JDK, and every IDE of JetBrains ships one
if not defined JAVA_HOME if defined IDE if exist "%IDE%\jbr\bin\java.exe" set "JAVA_HOME=%IDE%\jbr"
if not defined JAVA_HOME if exist "%PROGRAMS%\PhpStorm\jbr\bin\java.exe" set "JAVA_HOME=%PROGRAMS%\PhpStorm\jbr"
if not defined JAVA_HOME if exist "%PROGRAMS%\IntelliJ IDEA\jbr\bin\java.exe" set "JAVA_HOME=%PROGRAMS%\IntelliJ IDEA\jbr"

if not defined JAVA_HOME (
    echo No JDK has been found: set JAVA_HOME, or pass the path of an installed PhpStorm.
    exit /b 1
)

if defined IDE (
    echo Starting "%IDE%"
    call "%~dp0gradlew.bat" -p "%~dp0." runIde "-PplatformLocalPath=%IDE:\=/%"
) else (
    echo Starting the PhpStorm the plugin is compiled against
    call "%~dp0gradlew.bat" -p "%~dp0." runIde
)

exit /b %ERRORLEVEL%
