#!/usr/bin/env python3
"""
Build a balanced dataset manifest from external Minecraft structure samples.

Input:
- datasets/external/*/manifest.json

Output:
- datasets/curated/balanced/manifest_all.json
- datasets/curated/balanced/train.json
- datasets/curated/balanced/val.json
- datasets/curated/balanced/test.json

Optional k-fold output:
- datasets/curated/kfold/fold_00_train.json
- datasets/curated/kfold/fold_00_val.json
- ...

The script reduces source/category bias by:
1) capping samples per source,
2) capping samples per super-category,
3) shuffling with fixed seed,
4) writing reproducible splits.
"""

from __future__ import annotations

import argparse
import json
import random
from collections import defaultdict
from pathlib import Path
from typing import Dict, Iterable, List, Tuple


def infer_super_category(name: str, category: str, path_in_repo: str) -> str:
    text = " ".join([name or "", category or "", path_in_repo or ""]).lower()

    if any(k in text for k in ["house", "hus", "barn", "shop", "build", "portal", "tower", "castle", "village"]):
        return "architecture"
    if any(k in text for k in ["farm", "raid", "mob", "shulker", "obsidian", "cobble", "wither", "slime", "tree"]):
        return "farm"
    if any(k in text for k in ["redstone", "piston", "door", "crafter", "converter", "loader"]):
        return "redstone"
    if any(k in text for k in ["minigame", "spleef", "game"]):
        return "minigame"
    if any(k in text for k in ["qr", "logo", "pixel", "art"]):
        return "decorative"
    return "misc"


def load_records(external_root: Path) -> List[Dict[str, object]]:
    records: List[Dict[str, object]] = []

    for manifest_path in sorted(external_root.glob("*/manifest.json")):
        source_dir = manifest_path.parent
        with manifest_path.open("r", encoding="utf-8") as f:
            manifest = json.load(f)

        source_repo = manifest.get("source_repo", source_dir.name)
        source_license = manifest.get("license", "UNKNOWN")
        files = manifest.get("files", [])

        for item in files:
            name = item.get("name", "")
            category = item.get("category", "")
            path_in_repo = item.get("path_in_repo", "")

            # Try direct path first, then category/name path used by local copy.
            local_candidates = [
                source_dir / name,
                source_dir / category / name,
            ]
            local_path = next((p for p in local_candidates if p.exists()), None)
            if local_path is None:
                continue

            record = {
                "source_repo": source_repo,
                "source_license": source_license,
                "source_dataset": source_dir.name,
                "name": name,
                "category": category,
                "super_category": infer_super_category(name, category, path_in_repo),
                "path_in_repo": path_in_repo,
                "local_path": str(local_path.as_posix()),
                "size_bytes": int(item.get("size_bytes", local_path.stat().st_size)),
            }
            records.append(record)

    return records


def cap_by_key(records: Iterable[Dict[str, object]], key: str, cap: int, rng: random.Random) -> List[Dict[str, object]]:
    if cap <= 0:
        return list(records)

    grouped: Dict[str, List[Dict[str, object]]] = defaultdict(list)
    for rec in records:
        grouped[str(rec.get(key, "unknown"))].append(rec)

    out: List[Dict[str, object]] = []
    for _, group in grouped.items():
        rng.shuffle(group)
        out.extend(group[:cap])
    return out


def split_records(records: List[Dict[str, object]], train_ratio: float, val_ratio: float) -> Tuple[List[Dict[str, object]], List[Dict[str, object]], List[Dict[str, object]]]:
    n = len(records)
    train_end = int(n * train_ratio)
    val_end = train_end + int(n * val_ratio)
    return records[:train_end], records[train_end:val_end], records[val_end:]


def build_stratified_folds(
    records: List[Dict[str, object]],
    k_folds: int,
    stratify_key: str,
    rng: random.Random,
) -> List[List[Dict[str, object]]]:
    if k_folds <= 1:
        raise ValueError("k_folds must be >= 2")

    grouped: Dict[str, List[Dict[str, object]]] = defaultdict(list)
    for rec in records:
        grouped[str(rec.get(stratify_key, "unknown"))].append(rec)

    folds: List[List[Dict[str, object]]] = [[] for _ in range(k_folds)]
    for group in grouped.values():
        rng.shuffle(group)
        for idx, rec in enumerate(group):
            folds[idx % k_folds].append(rec)

    for fold in folds:
        rng.shuffle(fold)
    return folds


def write_kfold_outputs(output_root: Path, records: List[Dict[str, object]], k_folds: int, stratify_key: str, seed: int) -> None:
    rng = random.Random(seed)
    folds = build_stratified_folds(records, k_folds, stratify_key, rng)

    fold_meta = {
        "seed": seed,
        "k_folds": k_folds,
        "stratify_key": stratify_key,
        "total": len(records),
        "fold_sizes": [len(fold) for fold in folds],
    }

    summary = []
    for i, val in enumerate(folds):
        train = [rec for j, fold in enumerate(folds) if j != i for rec in fold]
        write_json(output_root / f"fold_{i:02d}_train.json", {"meta": {**fold_meta, "fold_index": i, "split": "train"}, "records": train})
        write_json(output_root / f"fold_{i:02d}_val.json", {"meta": {**fold_meta, "fold_index": i, "split": "val"}, "records": val})
        summary.append({"fold": i, "train": len(train), "val": len(val)})

    write_json(output_root / "kfold_summary.json", {"meta": fold_meta, "folds": summary})


def write_json(path: Path, payload: object) -> None:
    path.parent.mkdir(parents=True, exist_ok=True)
    with path.open("w", encoding="utf-8") as f:
        json.dump(payload, f, ensure_ascii=False, indent=2)


def main() -> int:
    parser = argparse.ArgumentParser(description="Build balanced dataset manifests from external sample sets")
    parser.add_argument("--external-root", default="datasets/external", help="Root folder containing source datasets")
    parser.add_argument("--output-root", default="datasets/curated/balanced", help="Output folder for balanced manifests")
    parser.add_argument("--seed", type=int, default=42, help="Random seed")
    parser.add_argument("--max-per-source", type=int, default=60, help="Max samples per source dataset")
    parser.add_argument("--max-per-super-category", type=int, default=60, help="Max samples per super-category")
    parser.add_argument("--train-ratio", type=float, default=0.8, help="Train split ratio")
    parser.add_argument("--val-ratio", type=float, default=0.1, help="Validation split ratio")
    parser.add_argument("--kfolds", type=int, default=0, help="If >1, also generate stratified k-fold outputs")
    parser.add_argument("--kfold-output-root", default="datasets/curated/kfold", help="Output folder for k-fold manifests")
    parser.add_argument("--kfold-stratify-key", default="super_category", help="Record key used for stratified k-fold splitting")
    args = parser.parse_args()

    if args.train_ratio <= 0 or args.val_ratio < 0 or args.train_ratio + args.val_ratio >= 1:
        raise ValueError("Invalid split ratios: require train>0, val>=0, and train+val<1")

    external_root = Path(args.external_root)
    output_root = Path(args.output_root)

    rng = random.Random(args.seed)

    records = load_records(external_root)
    if not records:
        raise RuntimeError(f"No records found under {external_root}")

    rng.shuffle(records)
    records = cap_by_key(records, "source_dataset", args.max_per_source, rng)
    records = cap_by_key(records, "super_category", args.max_per_super_category, rng)
    rng.shuffle(records)

    train, val, test = split_records(records, args.train_ratio, args.val_ratio)

    meta = {
        "seed": args.seed,
        "source_count": len({r["source_dataset"] for r in records}),
        "total": len(records),
        "train": len(train),
        "val": len(val),
        "test": len(test),
        "max_per_source": args.max_per_source,
        "max_per_super_category": args.max_per_super_category,
        "super_category_counts": dict(sorted((k, sum(1 for r in records if r["super_category"] == k)) for k in {r["super_category"] for r in records})),
    }

    write_json(output_root / "manifest_all.json", {"meta": meta, "records": records})
    write_json(output_root / "train.json", {"meta": meta, "records": train})
    write_json(output_root / "val.json", {"meta": meta, "records": val})
    write_json(output_root / "test.json", {"meta": meta, "records": test})

    if args.kfolds and args.kfolds > 1:
        write_kfold_outputs(Path(args.kfold_output_root), records, args.kfolds, args.kfold_stratify_key, args.seed)

    print("Balanced dataset manifests generated:")
    print(f"- total: {len(records)}")
    print(f"- train/val/test: {len(train)}/{len(val)}/{len(test)}")
    print(f"- output: {output_root}")
    print(f"- super_category_counts: {meta['super_category_counts']}")
    if args.kfolds and args.kfolds > 1:
        print(f"- k-folds: {args.kfolds} -> {args.kfold_output_root}")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())

