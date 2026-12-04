"""Loads the YAML training configuration into typed data, model, training and validation settings."""

from __future__ import annotations

from dataclasses import dataclass, field
from pathlib import Path
from typing import Any

import yaml


@dataclass(slots=True)
class DataConfig:
    input_root: Path = Path("datasets/external")
    output_root: Path = Path("ml/data/processed")
    cube_size: int = 64
    patch_size: int = 32
    mask_ratio: float = 0.30
    max_samples: int = 0
    augment: bool = False


@dataclass(slots=True)
class TrainConfig:
    batch_size: int = 2
    epochs: int = 10
    learning_rate: float = 3e-4
    num_workers: int = 0
    device: str = "auto"
    seed: int = 42


@dataclass(slots=True)
class ValidationConfig:
    projection_output_root: Path | None = None
    projection_limit: int = 8


@dataclass(slots=True)
class ModelConfig:
    in_channels: int = 5
    base_channels: int = 32
    num_classes: int = 512


@dataclass(slots=True)
class Config:
    data: DataConfig = field(default_factory=DataConfig)
    train: TrainConfig = field(default_factory=TrainConfig)
    validation: ValidationConfig = field(default_factory=ValidationConfig)
    model: ModelConfig = field(default_factory=ModelConfig)


def _coerce_path(value: Any, default: Path) -> Path:
    if value is None:
        return default
    return Path(str(value))


def _coerce_optional_path(value: Any) -> Path | None:
    if value is None:
        return None
    text = str(value).strip()
    if not text:
        return None
    return Path(text)


def load_config(path: str | Path | None) -> Config:
    if path is None:
        return Config()

    config_path = Path(path)
    if not config_path.exists():
        return Config()

    with config_path.open("r", encoding="utf-8") as handle:
        raw = yaml.safe_load(handle) or {}

    data_raw = raw.get("data", {})
    train_raw = raw.get("train", {})
    validation_raw = raw.get("validation", {})
    model_raw = raw.get("model", {})

    return Config(
        data=DataConfig(
            input_root=_coerce_path(data_raw.get("input_root"), Path("datasets/external")),
            output_root=_coerce_path(data_raw.get("output_root"), Path("ml/data/processed")),
            cube_size=int(data_raw.get("cube_size", 64)),
            patch_size=int(data_raw.get("patch_size", 32)),
            mask_ratio=float(data_raw.get("mask_ratio", 0.30)),
            max_samples=int(data_raw.get("max_samples", 0)),
            augment=bool(data_raw.get("augment", False)),
        ),
        train=TrainConfig(
            batch_size=int(train_raw.get("batch_size", 2)),
            epochs=int(train_raw.get("epochs", 10)),
            learning_rate=float(train_raw.get("learning_rate", 3e-4)),
            num_workers=int(train_raw.get("num_workers", 0)),
            device=str(train_raw.get("device", "auto")),
            seed=int(train_raw.get("seed", 42)),
        ),
        validation=ValidationConfig(
            projection_output_root=_coerce_optional_path(validation_raw.get("projection_output_root")),
            projection_limit=int(validation_raw.get("projection_limit", 8)),
        ),
        model=ModelConfig(
            in_channels=int(model_raw.get("in_channels", 5)),
            base_channels=int(model_raw.get("base_channels", 32)),
            num_classes=int(model_raw.get("num_classes", 512)),
        ),
    )
