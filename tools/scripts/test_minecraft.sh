#!/bin/bash
# BuildPali Minecraft Test Script for Linux/Mac

echo "================================"
echo "BuildPali Minecraft Build Test"
echo "================================"
echo ""

# 프로젝트 루트로 이동 (tools/scripts에서 2단계 위로)
SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
ROOT_DIR="$(cd "$SCRIPT_DIR/../.." && pwd)"

cd "$ROOT_DIR" || exit 1

echo "루트 디렉토리: $ROOT_DIR"
echo ""


echo "[1/2] Building and launching Minecraft..."
echo "Gradle: :core:mod-fabric-1_21_1:runClient"
echo ""

# Run Minecraft client
./gradlew :core:mod-fabric-1_21_1:runClient

if [ $? -ne 0 ]; then
    echo ""
    echo "ERROR: 게임 실행 실패"
    echo ""
    echo "확인 사항:"
    echo "- Java 21 설치 확인"
    echo "- Gradle 캐시 정리: ./gradlew clean"
    echo "- 로그: ~/.minecraft/logs/latest.log"
    echo ""
    exit 1
fi

echo ""
echo "✅ 테스트 완료"

