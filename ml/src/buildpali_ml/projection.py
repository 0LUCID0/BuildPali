"""Renders top, front and side views of a voxel volume, for validation images and model inputs."""

from __future__ import annotations

from pathlib import Path

import numpy as np
from PIL import Image

from .dataset import load_processed_index


def export_projection_triplets(processed_root: str | Path, output_root: str | Path, limit: int = 8) -> None:
    processed_root = Path(processed_root)
    output_root = Path(output_root)
    output_root.mkdir(parents=True, exist_ok=True)

    samples = load_processed_index(processed_root)[: max(0, int(limit))]
    for idx, sample in enumerate(samples):
        with np.load(sample.output_path) as payload:
            blocks = payload["blocks"].astype(np.int64)

        sample_dir = output_root / f"sample_{idx:03d}"
        sample_dir.mkdir(parents=True, exist_ok=True)

        _save_projection(sample_dir / "top.png", _top_view(blocks))
        _save_projection(sample_dir / "front.png", _front_view(blocks))
        _save_projection(sample_dir / "side.png", _side_view(blocks))


def _top_view(blocks: np.ndarray) -> np.ndarray:
    return blocks.max(axis=0)


def _front_view(blocks: np.ndarray) -> np.ndarray:
    return blocks.max(axis=2).T


def _side_view(blocks: np.ndarray) -> np.ndarray:
    return blocks.max(axis=1).T


def _save_projection(path: Path, image_data: np.ndarray) -> None:
    normalized = np.where(image_data > 0, 255, 0).astype(np.uint8)
    Image.fromarray(normalized, mode="L").save(path)
