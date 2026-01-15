#!/bin/bash
# Run core:logic tests for BuildPali
# Usage: ./run_tests.sh

set -e

#!/bin/bash
# Run BuildPali core:logic tests

echo ""
echo "================================"
echo "BuildPali Core Logic Tests"
echo "================================"
echo ""

# 프로젝트 루트로 이동
SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
ROOT_DIR="$(cd "$SCRIPT_DIR/../.." && pwd)"

cd "$ROOT_DIR" || exit 1

echo "Running tests..."
echo ""

./gradlew test -p core/logic

if [ $? -eq 0 ]; then
    echo ""
    echo "================================"
    echo "✅ Tests passed!"
    echo "================================"
    echo ""
    echo "Test report: core/logic/build/reports/tests/test/index.html"
    echo ""
else
    echo ""
    echo "================================"
    echo "❌ Tests failed!"
    echo "================================"
    echo ""
    echo "Run with --info for details:"
    echo "./gradlew test -p core/logic --info"
    echo ""
fi

