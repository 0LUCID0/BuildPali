@echo off
REM BuildPali Minecraft 빌드 테스트 스크립트
REM IDE에서 runClient로 게임 직접 실행

chcp 65001
setlocal enabledelayedexpansion

REM 프로젝트 루트로 이동 (tools/scripts에서 2단계 위로)
REM pushd 사용: 현재 디렉터리 보존, drive 변경도 처리
pushd "%~dp0\..\..\"

echo ================================
echo BuildPali Minecraft Build Test
echo ================================
echo.

set ROOT_DIR=%cd%

echo 루트 디렉토리: %ROOT_DIR%
echo.

REM Fabric 모듈의 runClient 작업 실행
echo [1/2] Building and launching Minecraft...
echo Gradle: :core:mod-fabric-1_21_1:runClient
echo.

if not exist "%ROOT_DIR%\gradlew.bat" (
    echo ERROR: gradlew.bat을 찾을 수 없습니다: %ROOT_DIR%\gradlew.bat
    echo 스크립트 위치를 확인하세요.
    popd
    pause
    exit /b 1
)

call "%ROOT_DIR%\gradlew.bat" :core:mod-fabric-1_21_1:runClient

if %ERRORLEVEL% EQU 0 (
    echo.
    echo [2/2] 게임 종료 ✓
) else (
    echo.
    echo ERROR: 게임 실행 실패
    echo.
    echo 확인 사항:
    echo - Java 설치 및 버전 확인 (권장: JDK 17 또는 프로젝트 설정에 따름)
    echo - Gradle 캐시 정리: .\gradlew.bat clean
    echo - 로그: %appdata%\.minecraft\logs\latest.log
)

popd

echo.
pause
