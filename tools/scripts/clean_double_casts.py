#!/usr/bin/env python3
"""
BuildPali (Screen)(Object) 및 (Component)(Object) 불필요 이중 형변환 전수 정제 스크립트
"""

from pathlib import Path
import re

def clean_file(filepath):
    try:
        content = filepath.read_text(encoding='utf-8', errors='ignore')
    except Exception:
        return False

    original = content

    # 1. (Screen)(Object) new OwoScreen() -> new OwoScreen()
    content = re.sub(r'\((?:net\.minecraft\.client\.gui\.screen\.)?Screen\)\s*\([O|o]bject\)\s*', r'', content)

    # 2. (ButtonComponent)(Object) btn -> btn
    content = re.sub(r'\(ButtonComponent\)\s*\([O|o]bject\)\s*', r'', content)

    # 3. (Component)(Object) comp -> dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.w(comp) 또는 깔끔한 캐스팅
    # 웰컴 오버레이 및 헤더바 컴포넌트 변환
    content = re.sub(r'\(io\.wispforest\.owo\.ui\.core\.Component\)\s*\([O|o]bject\)\s*', r'', content)
    content = re.sub(r'\(Component\)\s*\([O|o]bject\)\s*', r'', content)

    if content != original:
        filepath.write_text(content, encoding='utf-8')
        return True
    return False

def main():
    root = Path('.').resolve()
    print(f"[INFO] BuildPali (Screen)(Object) 불필요 이중 형변환 정제 시작: {root}\n")

    cleaned = 0
    scanned = 0

    for java_file in root.glob('**/*.java'):
        parts = java_file.parts
        if 'build' in parts or '.gradle' in parts or '.git' in parts:
            continue

        scanned += 1
        if clean_file(java_file):
            cleaned += 1
            print(f"  [OK] 이중 형변환 정제 완료: {java_file.relative_to(root)}")

    print(f"\n[OK] 전수 정제 완료! 총 {scanned}개 파일 중 {cleaned}개 파일 정제 완료.")

if __name__ == '__main__':
    main()
