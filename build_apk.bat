@echo off
chcp 65001 >nul
cd /d "%~dp0"
echo ===== Omer PDF build started %date% %time% ===== > build_log.txt
if exist "%USERPROFILE%\dev-tools\jdk17\bin\java.exe" set "JAVA_HOME=%USERPROFILE%\dev-tools\jdk17"
if not defined JAVA_HOME for /d %%D in ("%USERPROFILE%\dev-tools\jdk17\*" "%USERPROFILE%\dev-tools\jdk21\*") do if exist "%%~D\bin\java.exe" set "JAVA_HOME=%%~D"
if not defined JAVA_HOME (
  for /d %%D in ("C:\Program Files\Android\Android Studio\jbr" "C:\Program Files\Eclipse Adoptium\jdk-17*" "C:\Program Files\Eclipse Adoptium\jdk-21*" "C:\Program Files\Microsoft\jdk-17*" "C:\Program Files\Microsoft\jdk-21*" "C:\Program Files\Java\jdk-17*" "C:\Program Files\Java\jdk-21*" "C:\Program Files\Java\jdk*") do if exist "%%~D\bin\java.exe" set "JAVA_HOME=%%~D"
)
echo JAVA_HOME=%JAVA_HOME% >> build_log.txt
call gradlew.bat assembleRelease --no-daemon --console=plain >> build_log.txt 2>&1
if errorlevel 1 (
  echo BUILD_FAILED >> build_log.txt
  exit /b 1
)
copy /Y "app\build\outputs\apk\release\app-release.apk" "dist\OmerPDF-Android-v1.5.1.apk" >> build_log.txt
echo BUILD_OK >> build_log.txt
