@echo off
REM BuildPali 모드를 Minecraft mods 폴더에 복사하는 스크립트
REM UTF-8 인코딩 사용을 위해 chcp 65001 설정

chcp 65001 >nul

setlocal enabledelayedexpansion

REM 프로젝트 루트로 이동 (tools/scripts에서 2단계 위로)
cd /d "%~dp0\..\..\"
set "ROOT_DIR=%cd%"
set "BUILDPALI_JAR=%ROOT_DIR%\core\mod-fabric-1_21_1\build\libs\buildpali-core-fabric-1_21_1-0.1.0-SNAPSHOT.jar"
set "MINECRAFT_MODS=%appdata%\.minecraft\mods"

echo ================================
echo BuildPali 모드 설치
echo ================================
echo.
echo 루트 경로: %ROOT_DIR%
echo JAR 파일: %BUILDPALI_JAR%
echo.

REM 1. JAR 파일 확인
if not exist "!BUILDPALI_JAR!" (
    echo ERROR: 모드 파일을 찾을 수 없습니다.
    echo 경로: !BUILDPALI_JAR!
    echo.
    echo 해결책:
    echo 1. 프로젝트 빌드 실행:
    echo    cd "!ROOT_DIR!"
    echo    .\gradlew build
    echo.
    popd
    pause
    exit /b 1
)

echo ✓ 모드 파일 발견: !BUILDPALI_JAR!
echo.

REM 2. mods 폴더 확인
if not exist "!MINECRAFT_MODS!" (
    echo mods 폴더를 찾을 수 없습니다. 생성 중...
    mkdir "!MINECRAFT_MODS!"
    echo ✓ mods 폴더 생성됨: !MINECRAFT_MODS!
) else (
    echo ✓ mods 폴더 확인됨: !MINECRAFT_MODS!
)

echo.

REM 3. 파일 복사
echo 모드 파일을 복사 중...
copy "!BUILDPALI_JAR!" "!MINECRAFT_MODS!\buildpali-core-fabric-1_21_1-0.1.0-SNAPSHOT.jar"

if !errorlevel! equ 0 (
    echo.
    echo ✓ 모드 파일이 성공적으로 설치되었습니다!
    echo.
    echo 다음 단계:
    echo 1. Minecraft Launcher 실행
    echo 2. Fabric 프로필 선택
    echo 3. 플레이 버튼 클릭
    echo 4. Mods 버튼에서 "buildpali-core" 확인
    echo.
) else (
    echo.
    echo ERROR: 파일 복사 실패!
    echo.
)

echo 설치 위치: !MINECRAFT_MODS!
echo.

popd
pause

