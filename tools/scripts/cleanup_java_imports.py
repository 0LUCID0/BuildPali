"""
Enhanced Java Import Cleanup & Package Wildcard Consolidation Tool
===================================================================
1. FQR → Short class name + import statement conversion (wildcard aware)
2. Collapse package imports to wildcard (import pkg.*;) when N or more classes
   from the same package are imported in a single file (default threshold = 4).
3. Remove exact duplicate imports safely.

Usage:
    python tools/scripts/cleanup_java_imports.py [--wildcard-threshold 4] [--dry-run]
"""
import argparse
import os
import re
import sys
from collections import defaultdict

GUI_PATH = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "..", "gui", "mod-fabric-1_21_1", "src", "client", "java")

FQR_PATTERN = re.compile(
    r'(?<!["\w])'
    r'((?:[a-z_]\w*\.){3,})'
    r'([A-Z]\w*)'
    r'(?:\.([A-Z]\w*))?'
    r'(?![\w])'
)

SKIP_LINE_PATTERNS = [
    re.compile(r'^\s*package\s+'),
    re.compile(r'^\s*import\s+'),
    re.compile(r'^\s*\*'),
    re.compile(r'^\s*//'),
    re.compile(r'^\s*/\*'),
    re.compile(r'@see\s+'),
    re.compile(r'\{@link\s+'),
    re.compile(r'\{@code\s+'),
]

def should_skip_line(line):
    for pat in SKIP_LINE_PATTERNS:
        if pat.search(line):
            return True
    return False

def get_package(lines):
    for line in lines:
        m = re.match(r'^\s*package\s+([\w.]+)\s*;', line)
        if m:
            return m.group(1)
    return ""

def get_existing_imports(lines):
    import_paths = set()
    wildcard_pkgs = set()
    for line in lines:
        m = re.match(r'^\s*import\s+(?:static\s+)?([\w.*]+)\s*;', line)
        if m:
            path = m.group(1)
            import_paths.add(path)
            if path.endswith('.*'):
                wildcard_pkgs.add(path[:-2])
    return import_paths, wildcard_pkgs

def find_import_insert_point(lines):
    last_import_idx = -1
    package_idx = -1
    for idx, line in enumerate(lines):
        if re.match(r'^\s*package\s+', line):
            package_idx = idx
        if re.match(r'^\s*import\s+', line):
            last_import_idx = idx
    if last_import_idx >= 0:
        return last_import_idx + 1
    if package_idx >= 0:
        return package_idx + 2
    return 0

def process_file(file_path, wildcard_threshold=4, dry_run=False):
    try:
        with open(file_path, "r", encoding="utf-8") as f:
            content = f.read()
        lines = content.split('\n')
    except Exception as e:
        print(f"  ERROR reading {file_path}: {e}")
        return 0

    filename = os.path.basename(file_path)
    file_package = get_package(lines)
    existing_imports, wildcard_pkgs = get_existing_imports(lines)
    changes = []
    new_imports_to_add = set()

    # ── STEP 1: Replace FQR with short names ──────────────────────
    new_lines = []
    for idx, line in enumerate(lines):
        if should_skip_line(line):
            new_lines.append(line)
            continue

        new_line = line
        offset = 0

        for m in FQR_PATTERN.finditer(line):
            pkg_path = m.group(1).rstrip('.')
            class_name = m.group(2)
            inner_class = m.group(3)
            full_qualified = pkg_path + '.' + class_name

            # Skip inside string literal
            before = line[:m.start()]
            quote_count = before.count('"') - before.count('\\"')
            if quote_count % 2 == 1:
                continue

            replacement = class_name + ('.' + inner_class if inner_class else '')

            if pkg_path != file_package:
                already_covered = (
                    full_qualified in existing_imports or
                    pkg_path in wildcard_pkgs or
                    any(full_qualified.startswith(wp + '.') for wp in wildcard_pkgs)
                )
                if not already_covered:
                    new_imports_to_add.add(f"import {full_qualified};")

            new_line = new_line[:m.start() + offset] + replacement + new_line[m.end() + offset:]
            offset += len(replacement) - (m.end() - m.start())
            changes.append(f"  [L{idx+1}] FQR→short: {m.group(0)} → {replacement}")

        new_lines.append(new_line)

    lines = new_lines

    # ── STEP 2: Add new imports ──────────────────────────────────
    existing_imports_updated, wildcard_pkgs_updated = get_existing_imports(lines)

    imports_actually_added = set()
    for imp_stmt in sorted(new_imports_to_add):
        imp_match = re.match(r'import\s+(?:static\s+)?([\w.]+);', imp_stmt)
        if not imp_match:
            continue
        imp_path = imp_match.group(1)
        imp_pkg = '.'.join(imp_path.split('.')[:-1])

        if imp_path not in existing_imports_updated and imp_pkg not in wildcard_pkgs_updated:
            imports_actually_added.add(imp_stmt)
            changes.append(f"  [ADD IMPORT] {imp_stmt}")

    if imports_actually_added:
        insert_point = find_import_insert_point(lines)
        for imp_stmt in sorted(imports_actually_added, reverse=True):
            lines.insert(insert_point, imp_stmt)

    # ── STEP 3: Remove exact duplicate imports ───────────────────
    seen_imports = {}
    lines_to_remove = set()
    for idx, line in enumerate(lines):
        m = re.match(r'^\s*(import\s+(?:static\s+)?[\w.*]+\s*;)', line)
        if m:
            key = m.group(1).strip()
            if key in seen_imports:
                lines_to_remove.add(idx)
                changes.append(f"  [L{idx+1}] REMOVE DUPLICATE: {key}")
            else:
                seen_imports[key] = idx

    if lines_to_remove:
        lines = [l for i, l in enumerate(lines) if i not in lines_to_remove]

    # ── STEP 4: Package Wildcard Consolidation (>= threshold) ────
    # Group non-static class imports by package
    pkg_import_map = defaultdict(list)
    for idx, line in enumerate(lines):
        m = re.match(r'^\s*import\s+([\w.]+)\.([A-Z]\w*)\s*;', line)
        if m:
            pkg = m.group(1)
            cls = m.group(2)
            pkg_import_map[pkg].append((idx, line.strip(), cls))

    for pkg, items in pkg_import_map.items():
        if len(items) >= wildcard_threshold:
            # Check if wildcard for this pkg already exists
            wildcard_exists = any(re.match(r'^\s*import\s+' + re.escape(pkg) + r'\.\*\s*;', l) for l in lines)
            
            # Find index of first import from this package to preserve insert position
            first_idx = min(item[0] for item in items)
            idxs_to_remove = set(item[0] for item in items)
            
            lines = [l for i, l in enumerate(lines) if i not in idxs_to_remove]
            
            if not wildcard_exists:
                wildcard_stmt = f"import {pkg}.*;"
                insert_idx = min(first_idx, len(lines))
                lines.insert(insert_idx, wildcard_stmt)
                changes.append(f"  [WILDCARD CONSOLIDATE] Collapsed {len(items)} imports from '{pkg}' → '{wildcard_stmt}'")

    # ── Write results ────────────────────────────────────────────
    if changes:
        new_content = '\n'.join(lines)
        if new_content != content:
            if not dry_run:
                with open(file_path, "w", encoding="utf-8") as f:
                    f.write(new_content)
            print(f"\n[FILE] {filename} ({len(changes)} changes)")
            for c in changes:
                print(c)
            return 1
    return 0

def main():
    parser = argparse.ArgumentParser(description="Java Import Cleanup & Wildcard Consolidation Tool.")
    parser.add_argument("--wildcard-threshold", type=int, default=4, help="Number of imports from same package to collapse into wildcard (default: 4)")
    parser.add_argument("--dry-run", action="store_true", help="Show changes without modifying files")
    args = parser.parse_args()

    print("=" * 80)
    print("ENHANCED JAVA IMPORT CLEANUP & WILDCARD CONSOLIDATION")
    print(f"  Wildcard Threshold: >= {args.wildcard_threshold} imports per package")
    print("  1. FQR → short name + import")
    print("  2. Package Wildcard Consolidation")
    print("  3. Remove exact duplicate imports")
    print("=" * 80)

    if args.dry_run:
        print("\n[WARN] DRY RUN MODE\n")

    java_files = []
    for root, dirs, files in os.walk(GUI_PATH):
        for file in files:
            if file.endswith(".java"):
                java_files.append(os.path.join(root, file))

    total_cleaned = 0
    for fp in sorted(java_files):
        total_cleaned += process_file(fp, wildcard_threshold=args.wildcard_threshold, dry_run=args.dry_run)

    print(f"\n{'=' * 80}")
    print(f"{'DRY RUN: ' if args.dry_run else ''}Cleaned {total_cleaned} / {len(java_files)} files")
    print(f"{'=' * 80}")

if __name__ == "__main__":
    main()
