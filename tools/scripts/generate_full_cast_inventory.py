#!/usr/bin/env python3
"""
BuildPali 프로젝트 내 모든 캐스팅(Type Cast) 구문 전수 추출 및 전수 목록 생성기
"""

from pathlib import Path
import re
import json

def extract_casts_from_file(filepath, root):
    try:
        content = filepath.read_text(encoding='utf-8', errors='ignore')
    except Exception:
        return []

    lines = content.splitlines()
    casts = []

    # 타입 캐스팅 패턴: (Type) expr
    cast_regex = re.compile(r'\((int|double|float|long|short|byte|char|[A-Z][a-zA-Z0-9_<>,\s\.]*)\)\s*([a-zA-Z0-9_\.()]+)')

    for idx, line in enumerate(lines, 1):
        stripped = line.strip()
        if stripped.startswith("//") or stripped.startswith("/*") or stripped.startswith("*"):
            continue

        for m in cast_regex.finditer(line):
            target_type = m.group(1).strip()
            expression = m.group(2).strip()

            rel_path = str(filepath.relative_to(root)).replace("\\", "/")
            casts.append({
                "file": rel_path,
                "line": idx,
                "target_type": target_type,
                "expression": expression,
                "code_snippet": stripped
            })

    return casts

def main():
    root = Path('.').resolve()
    print(f"[INFO] BuildPali 모든 캐스팅(Type Cast) 구문 전수 정밀 추출 시작: {root}\n")

    all_casts = []
    scanned_files = 0

    for java_file in root.glob('**/*.java'):
        parts = java_file.parts
        if 'build' in parts or '.gradle' in parts or '.git' in parts or '.gemini' in parts:
            continue

        scanned_files += 1
        casts = extract_casts_from_file(java_file, root)
        all_casts.extend(casts)

    # 모듈별 분류
    by_module = {}
    by_category = {
        "Primitive (원시 수치 캐스팅)": [],
        "Minecraft & NBT (도메인/월드 객체)": [],
        "OwO-UI & GUI (화면/컴포넌트)": [],
        "Java Standard & Collections (표준 컬렉션/String/JSON)": []
    }

    for item in all_casts:
        mod = item["file"].split("/")[0]
        by_module.setdefault(mod, []).append(item)

        tt = item["target_type"]
        if tt in ['int', 'double', 'float', 'long', 'short', 'byte', 'char']:
            by_category["Primitive (원시 수치 캐스팅)"].append(item)
        elif any(k in tt for k in ['Block', 'Item', 'Entity', 'Nbt', 'Identifier', 'World', 'Chunk']):
            by_category["Minecraft & NBT (도메인/월드 객체)"].append(item)
        elif any(k in tt for k in ['Component', 'Button', 'Layout', 'Screen', 'Sizing', 'Drawable']):
            by_category["OwO-UI & GUI (화면/컴포넌트)"].append(item)
        else:
            by_category["Java Standard & Collections (표준 컬렉션/String/JSON)"].append(item)

    print(f"[INFO] [전수 캐스팅 감사 결과 요약]")
    print(f" * 총 검사 자바 파일 수: {scanned_files}개")
    print(f" * 총 추출된 캐스팅(Type Cast) 구문: {len(all_casts)}개\n")

    print(f"[INFO] [카테고리별 캐스팅 통계]")
    for cat_name, items in by_category.items():
        print(f"  - {cat_name}: {len(items)}개 구문")

    print(f"\n[INFO] [모듈별 캐스팅 통계]")
    for mod_name, items in sorted(by_module.items()):
        print(f"  - {mod_name}: {len(items)}개 구문")

    # 대표 캐스팅 샘플 출력
    print("\n[INFO] [대표 모듈별 주요 캐스팅 구문 전수 샘플 (상위 10개)]")
    for item in all_casts[:10]:
        print(f"  [{item['file']}:{item['line']}] ({item['target_type']}) {item['expression']} -> {item['code_snippet']}")

if __name__ == '__main__':
    main()
