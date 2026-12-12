# 파일 지도: ml

> `./gradlew fileMap`이 만든 파일입니다. 손으로 고치지 마세요. 설명의 원본은 각 파일의 머리 설명, package-info.java, FILES.md입니다(AGENTS.md "Docs").

## ml

- `README.md` — Minecraft-free training environment
- `pyproject.toml` — Python package definition of the offline ML workspace (`buildpali_ml`) and its entry points.
- `requirements.txt` — Python packages the offline ML workspace needs.

## ml/configs

- `default.yaml` — Training configurations for the offline ML workspace (`default` full run, `quick` smoke run).
- `quick.yaml` — Training configurations for the offline ML workspace (`default` full run, `quick` smoke run).

## ml/data/validation_views/sample_000

- `front.png` — Fixed validation renders of sample builds the ML evaluation compares predictions against.
- `side.png` — Fixed validation renders of sample builds the ML evaluation compares predictions against.
- `top.png` — Fixed validation renders of sample builds the ML evaluation compares predictions against.

## ml/data/validation_views/sample_001

- `front.png` — Fixed validation renders of sample builds the ML evaluation compares predictions against.
- `side.png` — Fixed validation renders of sample builds the ML evaluation compares predictions against.
- `top.png` — Fixed validation renders of sample builds the ML evaluation compares predictions against.

## ml/data/validation_views/sample_002

- `front.png` — Fixed validation renders of sample builds the ML evaluation compares predictions against.
- `side.png` — Fixed validation renders of sample builds the ML evaluation compares predictions against.
- `top.png` — Fixed validation renders of sample builds the ML evaluation compares predictions against.

## ml/data/validation_views/sample_003

- `front.png` — Fixed validation renders of sample builds the ML evaluation compares predictions against.
- `side.png` — Fixed validation renders of sample builds the ML evaluation compares predictions against.
- `top.png` — Fixed validation renders of sample builds the ML evaluation compares predictions against.

## ml/data/validation_views/sample_004

- `front.png` — Fixed validation renders of sample builds the ML evaluation compares predictions against.
- `side.png` — Fixed validation renders of sample builds the ML evaluation compares predictions against.
- `top.png` — Fixed validation renders of sample builds the ML evaluation compares predictions against.

## ml/data/validation_views/sample_005

- `front.png` — Fixed validation renders of sample builds the ML evaluation compares predictions against.
- `side.png` — Fixed validation renders of sample builds the ML evaluation compares predictions against.
- `top.png` — Fixed validation renders of sample builds the ML evaluation compares predictions against.

## ml/data/validation_views/sample_006

- `front.png` — Fixed validation renders of sample builds the ML evaluation compares predictions against.
- `side.png` — Fixed validation renders of sample builds the ML evaluation compares predictions against.
- `top.png` — Fixed validation renders of sample builds the ML evaluation compares predictions against.

## ml/data/validation_views/sample_007

- `front.png` — Fixed validation renders of sample builds the ML evaluation compares predictions against.
- `side.png` — Fixed validation renders of sample builds the ML evaluation compares predictions against.
- `top.png` — Fixed validation renders of sample builds the ML evaluation compares predictions against.

## ml/src/buildpali_ml

- `__init__.py` — Offline building model training utilities.
- `config.py` — Loads the YAML training configuration into typed data, model, training and validation settings.
- `dataset.py` — Finds litematic samples and serves them to PyTorch as whole volumes or masked patches for training.
- `litematic.py` — Reads Litematica .litematic files into block regions (palette and packed indices) without Minecraft.
- `model.py` — The voxel network that predicts the block at each masked cell of a building volume.
- `preprocess.py` — Builds the block vocabulary and fits samples into fixed cubes, with augmented variants, before training.
- `projection.py` — Renders top, front and side views of a voxel volume, for validation images and model inputs.
- `train.py` — Trains the voxel model with a masked cross-entropy loss from a YAML config (entry point of the ML workspace).
