@echo off
chcp 65001 >nul
setlocal DisableDelayedExpansion
title Dead Reckoning - Сборка мода (.jar) для Forge 1.20.1

set "PROJECT_DIR=%~dp0"
if "%PROJECT_DIR:~-1%"=="\" set "PROJECT_DIR=%PROJECT_DIR:~0,-1%"
cd /d "%PROJECT_DIR%"

echo ====================================================================
echo   DEAD RECKONING :: Автоматическая сборка мода Forge 1.20.1 (.jar)
echo ====================================================================
echo.
echo Папка проекта: "%PROJECT_DIR%"
echo.

REM --- Шаг 1: Поиск JDK 17 ---
set "FOUND_JDK="

if defined JAVA_HOME (
    call :try_jdk "%JAVA_HOME%"
)

if not defined FOUND_JDK if exist "%PROJECT_DIR%\.jdk17" (
    call :try_jdk "%PROJECT_DIR%\.jdk17"
    for /d %%D in ("%PROJECT_DIR%\.jdk17\*") do (
        if not defined FOUND_JDK call :try_jdk "%%~fD"
    )
)

if not defined FOUND_JDK (
    for /f "delims=" %%J in ('where javac 2^>nul') do (
        if not defined FOUND_JDK (
            for %%P in ("%%~dpJ..") do call :try_jdk "%%~fP"
        )
    )
)

if not defined FOUND_JDK (
    for %%R in (
        "%ProgramFiles%\Eclipse Adoptium"
        "%ProgramFiles%\Java"
        "%ProgramFiles%\Microsoft"
        "%ProgramFiles%\Amazon Corretto"
        "%ProgramFiles%\BellSoft"
        "%ProgramFiles%\Zulu"
        "%ProgramFiles%\Semeru"
        "%LOCALAPPDATA%\Programs\Eclipse Adoptium"
    ) do (
        if exist "%%~R" (
            for /d %%D in ("%%~R\*") do (
                if not defined FOUND_JDK call :try_jdk "%%~fD"
            )
        )
    )
)

REM --- Если JDK 17 не найден - скачиваем портативный Eclipse Temurin JDK 17 ---
if not defined FOUND_JDK (
    echo [!] JDK 17 не обнаружен на компьютере.
    echo [i] Скачиваю портативный Eclipse Temurin JDK 17 в папку ".jdk17"...
    echo     Это нужно сделать только один раз (около 190 МБ).
    echo.

    if not exist "%PROJECT_DIR%\.jdk17" mkdir "%PROJECT_DIR%\.jdk17"
    set "JDK_DEST=%PROJECT_DIR%\.jdk17"
    set "JDK_ZIP=%PROJECT_DIR%\.jdk17\temurin17.zip"
    set "JDK_URL=https://api.adoptium.net/v3/binary/latest/17/ga/windows/x64/jdk/hotspot/normal/eclipse?project=jdk"

    powershell -NoProfile -ExecutionPolicy Bypass -Command ^
        "[Net.ServicePointManager]::SecurityProtocol = [Net.SecurityProtocolType]::Tls12; " ^
        "$ProgressPreference = 'Continue'; " ^
        "Invoke-WebRequest -Uri $env:JDK_URL -OutFile $env:JDK_ZIP -UseBasicParsing"

    if errorlevel 1 (
        echo.
        echo [ОШИБКА] Не удалось скачать JDK 17. Проверьте подключение к интернету.
        echo          Вы также можете установить Eclipse Temurin JDK 17 вручную с https://adoptium.net/
        echo          и запустить build_mod.bat повторно.
        if exist "%PROJECT_DIR%\.jdk17\temurin17.zip" del /f /q "%PROJECT_DIR%\.jdk17\temurin17.zip"
        goto :fail
    )

    echo.
    echo [i] Распаковка JDK 17...
    powershell -NoProfile -ExecutionPolicy Bypass -Command ^
        "Expand-Archive -Path $env:JDK_ZIP -DestinationPath $env:JDK_DEST -Force"

    if errorlevel 1 (
        echo.
        echo [ОШИБКА] Не удалось распаковать архив JDK 17.
        goto :fail
    )

    del /f /q "%PROJECT_DIR%\.jdk17\temurin17.zip" >nul 2>&1

    for /d %%D in ("%PROJECT_DIR%\.jdk17\*") do (
        if not defined FOUND_JDK call :try_jdk "%%~fD"
    )
)

if not defined FOUND_JDK (
    echo [ОШИБКА] Не удалось подготовить JDK 17.
    echo          Установите JDK 17 (Temurin 17) и задайте JAVA_HOME, затем повторите запуск.
    goto :fail
)

set "JAVA_HOME=%FOUND_JDK%"
set "PATH=%JAVA_HOME%\bin;%PATH%"

echo [OK] Используется JDK 17: "%JAVA_HOME%"
echo.

REM --- Шаг 2: Проверка gradle-wrapper.jar ---
set "WRAPPER_JAR=%PROJECT_DIR%\gradle\wrapper\gradle-wrapper.jar"
if not exist "%WRAPPER_JAR%" (
    echo [!] gradle-wrapper.jar отсутствует. Загружаю официальный Gradle Wrapper 8.8...
    if not exist "%PROJECT_DIR%\gradle\wrapper" mkdir "%PROJECT_DIR%\gradle\wrapper"
    powershell -NoProfile -ExecutionPolicy Bypass -Command ^
        "[Net.ServicePointManager]::SecurityProtocol = [Net.SecurityProtocolType]::Tls12; " ^
        "Invoke-WebRequest -Uri 'https://raw.githubusercontent.com/MinecraftForge/MinecraftForge/d13dd327bd/gradle/wrapper/gradle-wrapper.jar' -OutFile $env:WRAPPER_JAR -UseBasicParsing"
    if errorlevel 1 (
        echo [ОШИБКА] Не удалось скачать gradle-wrapper.jar. Проверьте интернет-соединение.
        goto :fail
    )
    echo [OK] gradle-wrapper.jar загружен.
    echo.
)

REM --- Шаг 3: Запуск сборки Gradle ---
echo [i] Запускаю сборку Forge 1.20.1 (первая сборка скачает Minecraft и Forge, это займет 2-5 минут)...
echo.

call "%PROJECT_DIR%\gradlew.bat" build --no-daemon
if errorlevel 1 (
    echo.
    echo ====================================================================
    echo   [ОШИБКА] Сборка завершилась с ошибкой. Смотрите лог выше.
    echo   Частые причины:
    echo     1. Нет доступа к maven.minecraftforge.net / services.gradle.org
    echo     2. Нехватка оперативной памяти (по умолчанию -Xmx3G в gradle.properties)
    echo ====================================================================
    goto :fail
)

REM --- Шаг 4: Копирование готового .jar в папку output ---
set "OUTPUT_DIR=%PROJECT_DIR%\output"
if not exist "%OUTPUT_DIR%" mkdir "%OUTPUT_DIR%"
del /f /q "%OUTPUT_DIR%\deadreckoning-*.jar" >nul 2>&1

set "BUILT_JAR="
for %%F in ("%PROJECT_DIR%\build\libs\*.jar") do (
    echo %%~nF | findstr /i /c:"-sources" /c:"-javadoc" /c:"-slim" /c:"-unobfuscated" /c:"-dev" >nul
    if errorlevel 1 (
        set "BUILT_JAR=%%~fF"
        set "BUILT_NAME=%%~nxF"
    )
)

if not defined BUILT_JAR (
    echo.
    echo [ОШИБКА] Сборка прошла, но итоговый .jar файл не найден в "build\libs\".
    goto :fail
)

copy /y "%BUILT_JAR%" "%OUTPUT_DIR%\%BUILT_NAME%" >nul
if errorlevel 1 (
    echo [ОШИБКА] Не удалось скопировать .jar в папку output.
    goto :fail
)

echo.
echo ====================================================================
echo   [УСПЕХ] Мод успешно собран
echo.
echo   Готовый файл: "%OUTPUT_DIR%\%BUILT_NAME%"
echo   Исходный путь: "%BUILT_JAR%"
echo.
echo   Установка:
echo     Скопируйте "%BUILT_NAME%" в папку .minecraft\mods\
echo     (требуется Minecraft 1.20.1 + Forge 47.x).
echo ====================================================================
echo.

start "" explorer.exe "%OUTPUT_DIR%"
pause
exit /b 0

:try_jdk
set "CANDIDATE=%~1"
if not exist "%CANDIDATE%\bin\java.exe" exit /b 0
if not exist "%CANDIDATE%\bin\javac.exe" exit /b 0
set "JVER="
if exist "%CANDIDATE%\release" (
    for /f "usebackq tokens=1,* delims==" %%A in ("%CANDIDATE%\release") do (
        if /i "%%~A"=="JAVA_VERSION" set "JVER=%%~B"
    )
)
if not defined JVER (
    for /f "tokens=3" %%V in ('call "%CANDIDATE%\bin\java.exe" -version 2^>^&1') do (
        set "JVER=%%~V"
        goto :check_ver
    )
)
:check_ver
if not defined JVER exit /b 0
if "%JVER%"=="17" set "FOUND_JDK=%CANDIDATE%"
if "%JVER:~0,3%"=="17." set "FOUND_JDK=%CANDIDATE%"
exit /b 0

:fail
echo.
pause
exit /b 1
