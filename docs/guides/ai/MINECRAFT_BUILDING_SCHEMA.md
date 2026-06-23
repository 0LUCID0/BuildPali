# Minecraft 건축 생성 모델 입출력 스키마

## 목적
이 문서는 `buildpali` 프로젝트에서 사용할 **현재 모드 기반 건축 생성 모델**의
입력/출력 형식을 표준화하기 위한 설계 문서다.

핵심은 다음과 같다.

- 현재 모드와 월드 정보를 입력으로 받는다.
- 블록은 여러 계층으로 분류한다.
- 생성은 `occupancy -> role -> family -> subtype -> blockId/state` 순서로 진행한다.
- 최종 결과는 실제 월드 배치 또는 schematic export로 연결한다.

---

## 1. 입력 스키마

### 1.1 World Context
모델이 건축을 생성하기 전에 반드시 알아야 하는 기본 정보다.

```json
{
  "modLoader": "fabric",
  "minecraftVersion": "1.21.1",
  "activeMods": ["examplemod", "buildpali"],
  "allowedBlocks": ["minecraft:stone_bricks", "minecraft:oak_planks", "minecraft:glass"],
  "forbiddenBlocks": ["minecraft:barrier", "minecraft:structure_block"],
  "biome": "plains",
  "terrain": {
    "surfaceHeight": 72,
    "slope": 0.12,
    "waterNearby": false
  }
}
```

### 1.2 Build Intent
사용자가 원하는 건축 목표를 나타낸다.

```json
{
  "style": "medieval",
  "structureType": "castle",
  "scale": "large",
  "theme": "stone_heavy",
  "priority": ["stability", "symmetry", "detail"]
}
```

### 1.3 Spatial Constraints
생성 범위와 제약 조건이다.

```json
{
  "origin": [0, 72, 0],
  "size": [64, 32, 64],
  "rotation": "north",
  "mirror": false,
  "grounded": true
}
```

---

## 2. 계층형 라벨 스키마

### 2.1 Level 0: Occupancy
```json
{
  "occupied": true
}
```

값:
- `false` : 비어 있음
- `true` : 블록 존재

### 2.2 Level 1: Role
```json
{
  "role": "structural"
}
```

권장 값:
- `structural`
- `decorative`
- `functional`
- `transparent`
- `fluid`
- `empty_space`

### 2.3 Level 2: Material Family
```json
{
  "family": "stone"
}
```

권장 값:
- `stone`
- `wood`
- `glass`
- `metal`
- `plant`
- `cloth`
- `clay`
- `modded`

### 2.4 Level 3: Subtype
```json
{
  "subtype": "stairs"
}
```

권장 값:
- `wall`
- `slab`
- `stairs`
- `pane`
- `pillar`
- `roof`
- `floor`
- `door`
- `window`
- `light`

### 2.5 Level 4: Exact Block
```json
{
  "blockId": "minecraft:stone_brick_stairs",
  "blockState": {
    "facing": "north",
    "half": "bottom",
    "shape": "straight"
  }
}
```

---

## 3. 출력 스키마

### 3.1 Occupancy Map Output
```json
{
  "type": "occupancy_map",
  "size": [64, 32, 64],
  "voxels": [
    { "x": 0, "y": 0, "z": 0, "occupied": true },
    { "x": 1, "y": 0, "z": 0, "occupied": false }
  ]
}
```

### 3.2 Hierarchical Prediction Output
```json
{
  "type": "hierarchical_prediction",
  "voxels": [
    {
      "x": 0,
      "y": 0,
      "z": 0,
      "occupied": true,
      "role": "structural",
      "family": "stone",
      "subtype": "wall",
      "blockId": "minecraft:stone_bricks"
    }
  ]
}
```

### 3.3 Final Placement Output
```json
{
  "type": "placement_plan",
  "placements": [
    {
      "x": 0,
      "y": 0,
      "z": 0,
      "blockId": "minecraft:stone_bricks",
      "blockState": {}
    }
  ]
}
```

---

## 4. 추천 모델 인터페이스

### 4.1 Encoder
입력: world context + spatial context + build intent
출력: latent representation

### 4.2 Occupancy Head
출력: occupied / empty

### 4.3 Hierarchy Heads
출력:
- role
- family
- subtype
- exact block

### 4.4 Validator
출력:
- mod compatibility
- structural validity
- block availability
- placement safety

### 4.5 Exporter
출력:
- world placement commands
- schematic format

---

## 5. 학습 순서

권장 학습 순서는 다음과 같다.

1. `occupied / empty`
2. `role`
3. `family`
4. `subtype`
5. `blockId`
6. `blockState`

이 순서는 coarse-to-fine 학습과 curriculum learning을 함께 사용하기 좋다.

---

## 6. 손실 구성 예시

```text
L = w1 * L_occ
  + w2 * L_role
  + w3 * L_family
  + w4 * L_subtype
  + w5 * L_block
  + w6 * L_state
```

설명:
- `L_occ` : occupancy loss
- `L_role` : role classification loss
- `L_family` : material family loss
- `L_subtype` : subtype loss
- `L_block` : exact block loss
- `L_state` : block state loss

---

## 7. 프로젝트 적용 지점

이 스키마는 다음 모듈과 연결하기 좋다.

- `ai/logic` : 분류/생성/검증
- `core/logic` : 명령과 실행 흐름
- `3dio/logic` : schematic 입출력
- `core/mod-fabric-1_21_1` : 실제 배치
- `core/mod-forge-1_21_1` : Forge 연동

---

## 8. 요약
이 스키마의 목표는 단순하다.

- 현재 mod를 조건으로 넣고
- 블록을 계층적으로 분류하고
- occupancy-first 방식으로 생성하며
- 마지막에 실제 배치 가능한 건축물을 얻는다.

즉, **현재 Minecraft mod를 반영하는 계층형 건축 생성 표준**을 만드는 것이다.

