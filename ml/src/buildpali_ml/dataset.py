"""Finds litematic samples and serves them to PyTorch as whole volumes or masked patches for training."""

from __future__ import annotations

import json
from dataclasses import dataclass
from pathlib import Path

import numpy as np
import torch
from torch.utils.data import Dataset

from .litematic import load_litematic


@dataclass(slots=True)
class SampleIndex:
    source_path: Path
    region_name: str
    output_path: Path
    size: tuple[int, int, int]


def discover_litematic_samples(input_root: str | Path) -> list[Path]:
    root = Path(input_root)
    return sorted(root.rglob("*.litematic"))


def load_processed_index(output_root: str | Path) -> list[SampleIndex]:
    index_path = Path(output_root) / "index.json"
    if not index_path.exists():
        return []

    with index_path.open("r", encoding="utf-8") as handle:
        payload = json.load(handle)

    samples: list[SampleIndex] = []
    for item in payload.get("samples", []):
        samples.append(
            SampleIndex(
                source_path=Path(item["source_path"]),
                region_name=item["region_name"],
                output_path=Path(item["output_path"]),
                size=tuple(item["size"]),
            )
        )
    return samples


class BuildingVoxelDataset(Dataset):
    def __init__(self, processed_root: str | Path):
        self.processed_root = Path(processed_root)
        self.samples = load_processed_index(self.processed_root)
        if not self.samples:
            raise FileNotFoundError(
                f"No processed samples found in {self.processed_root}. "
                "Run preprocess first."
            )

        vocab_path = self.processed_root / "vocab.json"
        if not vocab_path.exists():
            raise FileNotFoundError(f"Missing block vocabulary: {vocab_path}")
        with vocab_path.open("r", encoding="utf-8") as handle:
            self.vocab = json.load(handle)
        self.num_classes = int(self.vocab.get("num_classes", len(self.vocab["block_to_id"])))

    def __len__(self) -> int:
        return len(self.samples)

    def __getitem__(self, index: int) -> dict[str, torch.Tensor]:
        sample = self.samples[index]
        with np.load(sample.output_path) as payload:
            blocks = payload["blocks"].astype(np.int64)

        features = _full_volume_features(blocks, np.zeros_like(blocks, dtype=bool))

        return {
            "features": torch.from_numpy(features),
            "target": torch.from_numpy(blocks),
        }


class MaskedPatchVoxelDataset(Dataset):
    def __init__(
        self,
        processed_root: str | Path,
        patch_size: int = 32,
        mask_ratio: float = 0.30,
        seed: int = 42,
    ):
        self.processed_root = Path(processed_root)
        self.samples = load_processed_index(self.processed_root)
        if not self.samples:
            raise FileNotFoundError(
                f"No processed samples found in {self.processed_root}. "
                "Run preprocess first."
            )

        vocab_path = self.processed_root / "vocab.json"
        if not vocab_path.exists():
            raise FileNotFoundError(f"Missing block vocabulary: {vocab_path}")
        with vocab_path.open("r", encoding="utf-8") as handle:
            self.vocab = json.load(handle)

        self.num_classes = int(self.vocab.get("num_classes", len(self.vocab["block_to_id"])))
        self.patch_size = max(1, int(patch_size))
        self.mask_ratio = max(0.0, min(1.0, float(mask_ratio)))
        self.seed = int(seed)

    def __len__(self) -> int:
        return len(self.samples)

    def __getitem__(self, index: int) -> dict[str, torch.Tensor]:
        sample = self.samples[index]
        with np.load(sample.output_path) as payload:
            blocks = payload["blocks"].astype(np.int64)

        rng = np.random.default_rng(self.seed + index)
        patch = _random_patch(blocks, self.patch_size, rng)
        loss_mask = _sample_mask(patch.shape, self.mask_ratio, rng)
        masked_patch = patch.copy()
        masked_patch[loss_mask] = 0

        features = _full_volume_features(masked_patch, loss_mask)
        return {
            "features": torch.from_numpy(features),
            "target": torch.from_numpy(patch),
            "loss_mask": torch.from_numpy(loss_mask),
        }


def _coordinate_channels(shape: tuple[int, int, int]) -> np.ndarray:
    depth, height, width = shape
    z = np.linspace(0.0, 1.0, depth, dtype=np.float32)[:, None, None]
    y = np.linspace(0.0, 1.0, height, dtype=np.float32)[None, :, None]
    x = np.linspace(0.0, 1.0, width, dtype=np.float32)[None, None, :]
    zz = np.broadcast_to(z, shape)
    yy = np.broadcast_to(y, shape)
    xx = np.broadcast_to(x, shape)
    return np.stack([zz, yy, xx], axis=0)


def _full_volume_features(blocks: np.ndarray, loss_mask: np.ndarray) -> np.ndarray:
    occupancy = (blocks > 0).astype(np.float32)
    mask = loss_mask.astype(np.float32)
    coords = _coordinate_channels(blocks.shape)
    return np.concatenate([occupancy[None, ...], mask[None, ...], coords], axis=0).astype(np.float32)


def _random_patch(blocks: np.ndarray, patch_size: int, rng: np.random.Generator) -> np.ndarray:
    depth, height, width = blocks.shape
    if patch_size >= depth and patch_size >= height and patch_size >= width:
        return blocks.copy()

    patch_d = min(depth, patch_size)
    patch_h = min(height, patch_size)
    patch_w = min(width, patch_size)

    start_d = int(rng.integers(0, depth - patch_d + 1)) if depth > patch_d else 0
    start_h = int(rng.integers(0, height - patch_h + 1)) if height > patch_h else 0
    start_w = int(rng.integers(0, width - patch_w + 1)) if width > patch_w else 0
    return blocks[
        start_d : start_d + patch_d,
        start_h : start_h + patch_h,
        start_w : start_w + patch_w,
    ].copy()


def _sample_mask(shape: tuple[int, int, int], mask_ratio: float, rng: np.random.Generator) -> np.ndarray:
    if mask_ratio <= 0.0:
        return np.zeros(shape, dtype=bool)

    mask = rng.random(shape) < mask_ratio
    if not mask.any():
        mask.flat[int(rng.integers(mask.size))] = True
    if mask.all():
        mask.flat[int(rng.integers(mask.size))] = False
    return mask


def discover_and_load_regions(input_root: str | Path) -> list[tuple[Path, object]]:
    records: list[tuple[Path, object]] = []
    for file_path in discover_litematic_samples(input_root):
        for region in load_litematic(file_path):
            records.append((file_path, region))
    return records
