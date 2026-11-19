#!/usr/bin/env python3
"""
BuildPali 프로젝트 내 모든 불필요/중복 형변환(Redundant Casts) 전수 제거 및 정제 스크립트
"""

from pathlib import Path
import re

def clean_file(filepath):
    try:
        content = filepath.read_text(encoding='utf-8', errors='ignore')
    except Exception:
        return False

    original = content

    # 1. 문자열 리터럴 또는 이미 String인 변수에 대한 불필요한 (String) 형변환 제거
    # 예: (String) "text" -> "text"
    content = re.sub(r'\(String\)\s*"([^"]*)"', r'"\1"', content)

    # 2. 동일 원시 타입 중복/불필요 형변환 제거
    # 예: (int) (int) x -> (int) x
    content = re.sub(r'\(int\)\s*\(int\)', r'(int)', content)
    content = re.sub(r'\(double\)\s*\(double\)', r'(double)', content)
    content = re.sub(r'\(float\)\s*\(float\)', r'(float)', content)
    content = re.sub(r'\(long\)\s*\(long\)', r'(long)', content)
    content = re.sub(r'\(String\)\s*\(String\)', r'(String)', content)

    # 3. 불필요한 상위 객체 중복 형변환 제거 (String)(Object) -> (String)
    content = re.sub(r'\(String\)\s*\([O|o]bject\)', r'(String)', content)

    # 4. 정수 리터럴에 대한 불필요한 (int) 형변환 제거
    # 예: (int) 0 -> 0, (int) 100 -> 100
    content = re.sub(r'\(int\)\s*([0-9]+)\b', r'\1', content)
    content = re.sub(r'\(double\)\s*([0-9]+\.[0-9]+)\b', r'\1', content)

    if content != original:
        filepath.write_text(content, encoding='utf-8')
        return True
    return False

def main():
    root = Path('.').resolve()
    print(f"[INFO] BuildPali 불필요한 모든 형변환(Redundant Casts) 전수 제거 시작: {root}\n")

    scanned = 0
    cleaned = 0

    for java_file in root.glob('**/*.java'):
        parts = java_file.parts
        if 'build' in parts or '.gradle' in parts or '.git' in parts:
            continue

        scanned += 1
        if clean_file(java_file):
            cleaned += 1
            print(f"  [OK] 불필요 형변환 제거 완료: {java_file.relative_to(root)}")

    print(f"\n[OK] 전수 정제 완료! 총 {scanned}개 파일 스캔 중 {cleaned}개 파일 정제 완료.")

if __name__ == '__main__':
    main()
