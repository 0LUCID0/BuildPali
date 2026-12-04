"""Reads Litematica .litematic files into block regions (palette and packed indices) without Minecraft."""

from __future__ import annotations

import math
from dataclasses import dataclass
from pathlib import Path

import nbtlib
import numpy as np


@dataclass(slots=True)
class LitematicRegion:
    name: str
    size: tuple[int, int, int]
    position: tuple[int, int, int]
    palette: list[str]
    blocks: np.ndarray

    @property
    def volume(self) -> int:
        return int(self.size[0] * self.size[1] * self.size[2])


def load_litematic(path: str | Path) -> list[LitematicRegion]:
    root = nbtlib.load(Path(path))
    regions_tag = root.get("Regions", {})

    regions: list[LitematicRegion] = []
    for region_name, region_tag in regions_tag.items():
        size = _read_vec3(region_tag.get("Size"))
        position = _read_vec3(region_tag.get("Position"))

        palette_tag = region_tag.get("BlockStatePalette", [])
        palette = [_format_palette_entry(entry) for entry in palette_tag]
        if not palette:
            palette = ["minecraft:air"]

        block_states = region_tag.get("BlockStates", [])
        volume = size[0] * size[1] * size[2]
        indices = _unpack_palette_indices(block_states, len(palette), volume)
        target_shape = (size[1], size[2], size[0])
        try:
            blocks = indices.reshape(target_shape)
        except Exception:
            blocks = np.zeros(target_shape, dtype=np.int32)

        regions.append(
            LitematicRegion(
                name=str(region_name),
                size=size,
                position=position,
                palette=palette,
                blocks=blocks,
            )
        )

    return regions


def _read_vec3(tag) -> tuple[int, int, int]:
    if tag is None:
        return (0, 0, 0)
    if hasattr(tag, "keys"):
        return (
            max(0, int(tag.get("x", 0))),
            max(0, int(tag.get("y", 0))),
            max(0, int(tag.get("z", 0))),
        )
    values = list(tag)
    if len(values) >= 3:
        return (max(0, int(values[0])), max(0, int(values[1])), max(0, int(values[2])))
    return (0, 0, 0)


def _format_palette_entry(entry) -> str:
    if entry is None:
        return "minecraft:air"
    name = str(entry.get("Name", "minecraft:air"))
    properties = entry.get("Properties")
    if not properties:
        return name
    props = []
    for key in sorted(properties.keys()):
        props.append(f"{key}={properties[key]}")
    return f"{name}[{','.join(props)}]"


def _unpack_palette_indices(block_states: list[int], palette_size: int, volume: int) -> np.ndarray:
    if volume <= 0:
        return np.zeros(0, dtype=np.int32)

    if palette_size <= 1:
        return np.zeros(volume, dtype=np.int32)

    bits_per_block = max(1, math.ceil(math.log2(palette_size)))
    mask = (1 << bits_per_block) - 1
    words = [int(word) & ((1 << 64) - 1) for word in block_states]
    if not words:
        return np.zeros(volume, dtype=np.int32)

    out = np.zeros(volume, dtype=np.int32)
    for index in range(volume):
        bit_index = index * bits_per_block
        word_index = bit_index // 64
        shift = bit_index % 64

        if word_index >= len(words):
            break

        value = (words[word_index] >> shift) & mask
        bits_used = 64 - shift
        if bits_used < bits_per_block and word_index + 1 < len(words):
            value |= (words[word_index + 1] & ((1 << (bits_per_block - bits_used)) - 1)) << bits_used

        out[index] = int(value)

    return out
