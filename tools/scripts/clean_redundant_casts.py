#!/usr/bin/env python3
"""
BuildPali 불필요한 형변환 제거 스크립트 (Clean Redundant Casts Script)
자바 코드 내 (int)(int) 및 (double)(double) 등의 중복/불필요한 형변환 패턴을 정제한다.
"""

from pathlib import Path
import re

def clean_file(filepath):
    try:
        content = filepath.read_text(encoding='utf-8', errors='ignore')
    except Exception:
        return False

    original = content

    # 1. 동일 원시 타입 중복 형변환 제거예: (int)(int) -> (int), (double)(double) -> (double)
    content = re.sub(r'\(int\)\s*\(int\)', r'(int)', content)
    content = re.sub(r'\(double\)\s*\(double\)', r'(double)', content)
    content = re.sub(r'\(float\)\s*\(float\)', r'(float)', content)
    content = re.sub(r'\(String\)\s*\(String\)', r'(String)', content)

    # 2. (String)(Object) -> (String)
    content = re.sub(r'\(String\)\s*\([O|o]bject\)', r'(String)', content)

    if content != original:
        filepath.write_text(content, encoding='utf-8')
        return True
    return False

def main():
    root = Path('.').resolve()
    print(f"[INFO] BuildPali 불필요한 형변환 탐색 시작: {root}")

    modified_count = 0
    scanned_count = 0

    for java_file in root.glob('**/*.java'):
        # Ignore build, .gradle, .git
        parts = java_file.parts
        if 'build' in parts or '.gradle' in parts or '.git' in parts:
            continue
        scanned_count += 1
        if clean_file(java_file):
            modified_count += 1
            print(f"  [OK] 불필요한 형변환 정제 완료: {java_file.relative_to(root)}")

    print(f"\n[OK] 탐색 완료! 총 {scanned_count}개 파일 스캔 중 {modified_count}개 파일 정제 완료.")

if __name__ == '__main__':
    main()
