@echo off
rem Builds the mod. The finished jar appears in build\libs
if not defined JAVA_HOME set "JAVA_HOME=%USERPROFILE%\.jdks\temurin-21.0.13"
call "%~dp0gradlew.bat" -p "%~dp0." build %*
exit /b %ERRORLEVEL%
