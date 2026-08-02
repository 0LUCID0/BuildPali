# Minecraft-free training environment

This folder is the offline ML workspace for building models without running Minecraft.

## Module position

- Workspace: `ml/` (Python, non-Gradle)
- Purpose: dataset preprocessing, offline training, validation visualization
- Boundary: does not import Minecraft runtime classes

## What it does

- reads existing structure files (`.litematic`)
- converts them into fixed-size voxel tensors
- builds a reusable block vocabulary
- trains a small 3D model on masked voxel patches
- exports orthographic projection images for validation

## Setup

```powershell
python -m venv .venv
.\.venv\Scripts\activate
pip install -r ml\requirements.txt
pip install -e ml
```

## Suggested workflow

1. Put raw structure files under `datasets/external/`
2. Run preprocessing to create `ml/data/processed/`
3. Train from masked voxel patches and export projection views for validation

## Commands

```powershell
python -m buildpali_ml.preprocess --input-root .\datasets\external --output-root .\ml\data\processed
python -m buildpali_ml.train --config .\ml\configs\default.yaml
```

## Notes

- This environment does not launch the game client.
- It is designed to work with exported structure data only.
- The training loop now prefers masked patch reconstruction so small datasets get reused more effectively.
- Validation projections are saved as PNG files under `ml/data/validation_views/` by default.
- Use the Java-side `3dio` module when you need `.schem` export/import in the main app.
