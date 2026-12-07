@echo off
setlocal

echo ==================================================
echo       Restaurant POS - Application Installer     
echo ==================================================
echo.

:: 1. Check Java
echo [1/4] Checking Java installation...
java -version >nul 2>&1
if %ERRORLEVEL% neq 0 (
    echo ERROR: Java is not installed or not found in PATH.
    echo Please install Java 21 or higher from https://adoptium.net/
    pause
    exit /b 1
)

set "JAVA_SPEC="
set "JAVA_MAJOR="
for /f "tokens=2 delims==" %%A in ('java -XshowSettings:properties -version 2^>^&1 ^| findstr /C:"java.specification.version ="') do (
    for /f "tokens=1 delims= " %%B in ("%%~A") do set "JAVA_SPEC=%%B"
)
if not defined JAVA_SPEC goto :java_ok
for /f "tokens=1 delims=." %%M in ("%JAVA_SPEC%") do set "JAVA_MAJOR=%%M"
if not defined JAVA_MAJOR goto :java_ok
set "NON_DIGIT="
for /f "delims=0123456789" %%C in ("%JAVA_MAJOR%") do set "NON_DIGIT=%%C"
if defined NON_DIGIT goto :java_ok
if %JAVA_MAJOR% lss 21 (
    echo ERROR: Java %JAVA_SPEC% detected. Java 21 or higher is required.
    echo Please install Java 21 or higher from https://adoptium.net/
    pause
    exit /b 1
)
:java_ok
echo Java runtime detected: OK

:: 2. Check or build JAR
echo [2/4] Verifying executable package...
set "SCRIPT_DIR=%~dp0"
set "JAR_PATH=%SCRIPT_DIR%target\app.jar"

if exist "%JAR_PATH%" goto :jar_ready
echo Building application JAR using Maven...
pushd "%SCRIPT_DIR%"
call mvn -B -ntp clean verify
set "MVN_EXIT=%ERRORLEVEL%"
popd
if %MVN_EXIT% neq 0 (
    echo ERROR: Maven build failed. Please ensure Maven is installed.
    pause
    exit /b 1
)
:jar_ready

:: 3. Create install directory
echo [3/4] Installing application files...
set "INSTALL_DIR=%LOCALAPPDATA%\RestaurantPOS"
if not exist "%INSTALL_DIR%" mkdir "%INSTALL_DIR%"

copy /Y "%JAR_PATH%" "%INSTALL_DIR%\app.jar" >nul

:: Create run batch file
(
echo @echo off
echo cd /d "%%~dp0"
echo start javaw -jar "%%~dp0app.jar"
) > "%INSTALL_DIR%\restaurant-pos.bat"

:: 4. Create desktop shortcut via PowerShell
echo [4/4] Creating desktop shortcuts...
powershell -NoProfile -Command "$ws = New-Object -ComObject WScript.Shell; $s = $ws.CreateShortcut([System.Environment]::GetFolderPath('Desktop') + '\Restaurant POS.lnk'); $s.TargetPath = Join-Path $env:INSTALL_DIR 'restaurant-pos.bat'; $s.WorkingDirectory = $env:INSTALL_DIR; $s.Save()" >nul 2>&1

echo.
echo ==================================================
echo         Installation Completed Successfully!      
echo ==================================================
echo.
echo You can launch the application from the 'Restaurant POS' icon on your Desktop.
echo.
pause
