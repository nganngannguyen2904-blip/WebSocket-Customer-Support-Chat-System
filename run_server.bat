@echo off
chcp 65001 >nul
setlocal enabledelayedexpansion

title WebSocket Customer Support Chat System - Spring Boot Server

echo ====================================================================
echo   WEBSOCKET CUSTOMER SUPPORT CHAT SYSTEM (Spring Boot + STOMP)
echo ====================================================================
echo.

:: 1. Kiem tra Java (JDK 21)
echo [1/3] Kiem tra moi truong Java...
where java >nul 2>&1
if errorlevel 1 (
    echo [LOI] Khong tim thay Java trong PATH!
    echo       Vui long cai dat JDK 21 va cau hinh bien moi truong JAVA_HOME.
    pause
    exit /b 1
)
for /f "tokens=3" %%g in ('java -version 2^>^&1 ^| findstr /i "version"') do (
    echo       Da tim thay Java: %%g
)

:: 2. Kiem tra Maven
echo [2/3] Kiem tra cong cu build Maven...
set "MVN_CMD="
where mvn >nul 2>&1
if not errorlevel 1 (
    set "MVN_CMD=mvn"
) else if exist "%~dp0mvnw.cmd" (
    set "MVN_CMD=%~dp0mvnw.cmd"
) else (
    echo [LOI] Khong tim thay Maven (mvn) trong PATH!
    pause
    exit /b 1
)
echo       Su dung lenh: %MVN_CMD%

:: 3. Khoi dong Spring Boot (tu dong pop up trinh duyet khi Tomcat san sang)
echo [3/3] Dang khoi dong Spring Boot Server...
echo       Trinh duyet se TU DONG POP UP tai http://localhost:8080 ngay khi san sang.
echo       (Nhan Ctrl + C de dung server)
echo.

cd /d "%~dp0"
call %MVN_CMD% spring-boot:run -Dspring-boot.run.arguments="--app.browser.auto-open=true"

if errorlevel 1 (
    echo.
    echo ====================================================================
    echo [LOI] Khoi dong Spring Boot that bai!
    echo       Vui long kiem tra xem cong 8080 co dang bi chiem khong.
    echo ====================================================================
    pause
    exit /b 1
)

endlocal
