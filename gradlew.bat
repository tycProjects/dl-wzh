@echo off
setlocal
set DIR=%~dp0
set WRAPPER=%DIR%gradle\wrapper\gradle-wrapper.jar
if exist "%WRAPPER%" (
  java %JAVA_OPTS% %GRADLE_OPTS% -Dorg.gradle.appname=gradlew -classpath "%WRAPPER%" org.gradle.wrapper.GradleWrapperMain %*
  exit /b %ERRORLEVEL%
)
echo gradle-wrapper.jar missing. Run with a system Gradle 8.13 installation or use the Linux build bot.
exit /b 1
