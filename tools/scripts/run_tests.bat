@echo off
REM Run core:logic tests
REM Usage: run_tests.bat

setlocal enabledelayedexpansion

REM 프로젝트 루트로 이동 (tools/scripts에서 2단계 위로)
cd /d "%~dp0\..\..\"

echo.
echo ================================
echo BuildPali Core Logic Tests
echo ================================
echo.
echo Running tests...
echo.

.\gradlew.bat test -p core/logic

if !ERRORLEVEL! EQU 0 (
    echo.
    echo ================================
    echo [OK] Tests passed!
    echo ================================
    echo.
    echo Test report: core/logic/build/reports/tests/test/index.html
    echo.
) else (
    echo.
    echo ================================
    echo [FAIL] Tests failed!
    echo ================================
    echo.
    echo Run with --info for details:
    echo .\gradlew.bat test -p core/logic --info
    echo.
)

pause

