"""Builds the block vocabulary and fits samples into fixed cubes, with augmented variants, before training."""

from __future__ import annotations

import argparse
import json
from collections import Counter
from pathlib import Path

import numpy as np

from .config import load_config
from .litematic import load_litematic


def build_vocab(source_root: str | Path) -> dict[str, int]:
    block_counter: Counter[str] = Counter()
    for file_path in sorted(Path(source_root).rglob("*.litematic")):
        for region in load_litematic(file_path):
            block_counter.update(region.palette)

    block_to_id = {"minecraft:air": 0}
    for block_id, _ in block_counter.most_common():
        if block_id not in block_to_id:
            block_to_id[block_id] = len(block_to_id)
    return block_to_id


def fit_cube(blocks: np.ndarray, cube_size: int) -> np.ndarray:
    depth, height, width = blocks.shape
    target = np.zeros((cube_size, cube_size, cube_size), dtype=np.int32)

    src_d0 = max(0, (depth - cube_size) // 2)
    src_h0 = max(0, (height - cube_size) // 2)
    src_w0 = max(0, (width - cube_size) // 2)

    dst_d0 = max(0, (cube_size - depth) // 2)
    dst_h0 = max(0, (cube_size - height) // 2)
    dst_w0 = max(0, (cube_size - width) // 2)

    copy_d = min(depth, cube_size)
    copy_h = min(height, cube_size)
    copy_w = min(width, cube_size)

    target[
        dst_d0 : dst_d0 + copy_d,
        dst_h0 : dst_h0 + copy_h,
        dst_w0 : dst_w0 + copy_w,
    ] = blocks[
        src_d0 : src_d0 + copy_d,
        src_h0 : src_h0 + copy_h,
        src_w0 : src_w0 + copy_w,
    ]
    return target


def augment_variants(blocks: np.ndarray) -> list[tuple[str, np.ndarray]]:
    variants: list[tuple[str, np.ndarray]] = []
    for rotation in range(4):
        rotated = np.rot90(blocks, k=rotation, axes=(1, 2))
        variants.append((f"rot{rotation * 90}", rotated))
        variants.append((f"rot{rotation * 90}_mx", np.flip(rotated, axis=2)))
    return variants


def main() -> int:
    parser = argparse.ArgumentParser(description="Preprocess litematic files into fixed-size voxel tensors")
    parser.add_argument("--config", default="ml/configs/default.yaml")
    parser.add_argument("--input-root", default=None)
    parser.add_argument("--output-root", default=None)
    args = parser.parse_args()

    config = load_config(args.config)
    input_root = Path(args.input_root or config.data.input_root)
    output_root = Path(args.output_root or config.data.output_root)
    output_root.mkdir(parents=True, exist_ok=True)

    block_to_id = build_vocab(input_root)
    with (output_root / "vocab.json").open("w", encoding="utf-8") as handle:
        json.dump({"block_to_id": block_to_id, "num_classes": len(block_to_id)}, handle, ensure_ascii=False, indent=2)

    samples: list[dict[str, object]] = []
    sample_count = 0
    max_samples = int(config.data.max_samples)
    augment = bool(getattr(config.data, "augment", False))

    for file_path in sorted(input_root.rglob("*.litematic")):
        for region in load_litematic(file_path):
            if max_samples and sample_count >= max_samples:
                break

            mapped = np.vectorize(lambda idx: block_to_id.get(region.palette[int(idx)], 0), otypes=[np.int32])(region.blocks)
            variants = augment_variants(mapped) if augment else [("base", mapped)]
            for variant_name, variant_blocks in variants:
                if max_samples and sample_count >= max_samples:
                    break

                fitted = fit_cube(variant_blocks, config.data.cube_size)
                relative_name = f"{file_path.stem}__{region.name}__{variant_name}.npz"
                output_file = output_root / relative_name
                np.savez_compressed(
                    output_file,
                    blocks=fitted,
                    source_path=str(file_path),
                    region_name=region.name,
                    variant=variant_name,
                    size=np.array(region.size, dtype=np.int32),
                    position=np.array(region.position, dtype=np.int32),
                )

                samples.append(
                    {
                        "source_path": str(file_path),
                        "region_name": region.name,
                        "variant": variant_name,
                        "output_path": str(output_file),
                        "size": list(region.size),
                    }
                )
                sample_count += 1
        if max_samples and sample_count >= max_samples:
            break

    with (output_root / "index.json").open("w", encoding="utf-8") as handle:
        json.dump({"samples": samples}, handle, ensure_ascii=False, indent=2)

    print(f"preprocessed {len(samples)} source-backed samples into {output_root}")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
