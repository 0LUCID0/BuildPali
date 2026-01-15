@echo off
REM Wrapper: project root에서 tools\scripts\test_minecraft.bat를 호출
chcp 65001 >nul
setlocal enabledelayedexpansion

REM 이 래퍼의 디렉토리 경로
set "WRAPPER_DIR=%~dp0"
set "SCRIPT=%WRAPPER_DIR%tools\scripts\test_minecraft.bat"

if exist "%SCRIPT%" (
    echo Running "%SCRIPT%"
    call "%SCRIPT%"
    exit /b %ERRORLEVEL%
) else (
    echo ERROR: "%SCRIPT%" not found.
    echo Expected at: "%SCRIPT%"
    exit /b 1
)
