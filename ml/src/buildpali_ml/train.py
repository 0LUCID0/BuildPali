"""Trains the voxel model with a masked cross-entropy loss from a YAML config (entry point of the ML workspace)."""

from __future__ import annotations

import argparse
from pathlib import Path

import torch
from torch import nn
from torch.utils.data import DataLoader
from tqdm import tqdm

from .config import load_config
from .dataset import MaskedPatchVoxelDataset
from .model import BuildingVoxelNet
from .projection import export_projection_triplets


def _resolve_device(value: str) -> torch.device:
    if value != "auto":
        return torch.device(value)
    return torch.device("cuda" if torch.cuda.is_available() else "cpu")


def _masked_cross_entropy(logits: torch.Tensor, target: torch.Tensor, loss_mask: torch.Tensor) -> torch.Tensor:
    masked_logits = logits.permute(0, 2, 3, 4, 1)[loss_mask]
    masked_target = target[loss_mask]
    if masked_target.numel() == 0:
        flattened_logits = logits.permute(0, 2, 3, 4, 1).reshape(-1, logits.shape[1])
        flattened_target = target.reshape(-1)
        return nn.functional.cross_entropy(flattened_logits, flattened_target)
    return nn.functional.cross_entropy(masked_logits, masked_target)


def main() -> int:
    parser = argparse.ArgumentParser(description="Train a Minecraft-free building model")
    parser.add_argument("--config", default="ml/configs/default.yaml")
    args = parser.parse_args()

    config = load_config(Path(args.config))
    device = _resolve_device(config.train.device)

    torch.manual_seed(config.train.seed)
    dataset = MaskedPatchVoxelDataset(
        config.data.output_root,
        patch_size=config.data.patch_size,
        mask_ratio=config.data.mask_ratio,
        seed=config.train.seed,
    )
    loader = DataLoader(
        dataset,
        batch_size=config.train.batch_size,
        shuffle=True,
        num_workers=config.train.num_workers,
    )

    if config.validation.projection_output_root is not None:
        export_projection_triplets(
            processed_root=config.data.output_root,
            output_root=config.validation.projection_output_root,
            limit=config.validation.projection_limit,
        )

    model = BuildingVoxelNet(
        in_channels=config.model.in_channels,
        base_channels=config.model.base_channels,
        num_classes=dataset.num_classes,
    ).to(device)
    optimizer = torch.optim.AdamW(model.parameters(), lr=config.train.learning_rate)

    model.train()
    for epoch in range(config.train.epochs):
        running_loss = 0.0
        for batch in tqdm(loader, desc=f"epoch {epoch + 1}/{config.train.epochs}"):
            features = batch["features"].to(device)
            target = batch["target"].to(device)
            loss_mask = batch["loss_mask"].to(device).bool()

            logits = model(features)
            loss = _masked_cross_entropy(logits, target, loss_mask)

            optimizer.zero_grad(set_to_none=True)
            loss.backward()
            optimizer.step()

            running_loss += float(loss.item())

        average_loss = running_loss / max(1, len(loader))
        print(f"epoch {epoch + 1}: loss={average_loss:.4f}")

    return 0


if __name__ == "__main__":
    raise SystemExit(main())
