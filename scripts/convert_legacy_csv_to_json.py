#!/usr/bin/env python3
"""
convert_legacy_csv_to_json.py

Usage:
  python convert_legacy_csv_to_json.py input.csv output.json

Description:
  Convert a CSV/TSV or simple table (from minecraftitemids.com or similar) to
  a JSON mapping of legacy id:meta -> canonical resource id. The script tries
  to detect a header row (id, meta, canonical) but also supports positional
  columns (id,meta,canonical).

Notes:
  - If canonical is empty, a placeholder of the form "legacy:{id}_{meta}" is used.
  - If meta is empty or "*", it will be treated as "0". Modify as needed.
  - Output is a JSON object (keys are "id:meta").

Examples:
  python convert_legacy_csv_to_json.py downloads/legacy_ids.csv config/buildpali/legacy-mappings/legacy_from_site.json
"""
import csv
import json
import sys
from pathlib import Path


def normalize_resource(name: str):
    if not name:
        return None
    s = name.strip()
    if not s:
        return None
    # if already namespaced
    if ":" in s:
        return s.lower()
    # basic normalization: lowercase, spaces->underscore, remove parentheses
    s = s.lower().replace(" ", "_").replace("(", "").replace(")", "").replace("'", "")
    return "minecraft:" + s


def load_csv(path: Path):
    mappings = {}
    with open(path, newline='', encoding='utf-8') as fh:
        sample = fh.read(8192)
        fh.seek(0)
        try:
            dialect = csv.Sniffer().sniff(sample)
        except Exception:
            dialect = csv.excel
        reader = csv.reader(fh, dialect)
        # Try to detect header row
        first = next(reader, None)
        has_header = False
        cols = []
        if first:
            low0 = first[0].strip().lower()
            if low0 in ("id", "blockid", "legacy_id", "legacy") or any(c.strip().lower() in ("id","meta","canonical","name","resource") for c in first):
                has_header = True
                cols = [c.strip().lower() for c in first]
            else:
                # treat as data row
                fh.seek(0)
                reader = csv.reader(fh, dialect)
        for row in reader:
            if not row or all(not c.strip() for c in row):
                continue
            if has_header:
                # locate indices
                try:
                    id_idx = cols.index('id')
                except ValueError:
                    id_idx = 0
                try:
                    meta_idx = cols.index('meta')
                except ValueError:
                    meta_idx = 1 if len(row) > 1 else None
                can_idx = None
                for candidate in ('canonical','resource','name','block'):
                    if candidate in cols:
                        can_idx = cols.index(candidate)
                        break
                if can_idx is None:
                    can_idx = 2 if len(row) > 2 else None
                idv = row[id_idx].strip() if id_idx is not None and id_idx < len(row) else ''
                metav = row[meta_idx].strip() if (meta_idx is not None and meta_idx < len(row)) else ''
                canv = row[can_idx].strip() if (can_idx is not None and can_idx < len(row)) else ''
            else:
                idv = row[0].strip() if len(row) > 0 else ''
                metav = row[1].strip() if len(row) > 1 else ''
                canv = row[2].strip() if len(row) > 2 else ''
            if not idv:
                continue
            if metav == '' or metav == '*':
                metav = '0'
            key = f"{idv}:{metav}"
            canonical = normalize_resource(canv) or f"legacy:{idv}_{metav}"
            mappings[key] = canonical
    return mappings


def main():
    if len(sys.argv) < 3:
        print("Usage: python convert_legacy_csv_to_json.py input.csv output.json")
        sys.exit(2)
    inp = Path(sys.argv[1])
    out = Path(sys.argv[2])
    if not inp.exists():
        print("Input not found:", inp)
        sys.exit(1)
    mappings = load_csv(inp)
    out.parent.mkdir(parents=True, exist_ok=True)
    with open(out, 'w', encoding='utf-8') as fh:
        json.dump(mappings, fh, indent=2, ensure_ascii=False)
    print(f"Wrote {len(mappings)} mappings to {out}")


if __name__ == '__main__':
    main()

