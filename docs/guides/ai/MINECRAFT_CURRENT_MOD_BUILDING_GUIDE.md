# Minecraft 현재 모드 기반 건축 생성 가이드

## 개요
이 문서는 `buildpali` 프로젝트에서 **현재 활성화된 Minecraft 모드/버전/사용 가능 블록 목록**을 생성 조건으로 사용해,
거대한 건축물을 만드는 파이프라인을 설계하기 위한 가이드다.

핵심 아이디어는 다음과 같다.

1. **먼저 블록의 존재 여부(occupancy)** 를 예측한다.
2. **그 다음 블록의 재질/종류(material)** 를 채운다.
3. **마지막으로 현재 모드의 블록 제약** 에 맞춰 실제 월드에 배치한다.

즉, 이 프로젝트에서는 `shape first, material later` 방식이 기본이 된다.

---

## 왜 이 방식이 맞는가
Minecraft 건축은 일반 이미지 생성보다 **구조 안정성**이 더 중요하다.
특히 큰 건축물은 다음 순서로 생성할 때 품질이 높아진다.

- 전체 윤곽과 빈 공간을 먼저 결정
- 벽/바닥/지붕/기둥 같은 핵심 구조를 확보
- 이후 장식/창문/계단/재질을 채움

이 방식은 다음 문제를 줄여준다.

- 내부 공간이 사라지는 문제
- 대형 구조에서 형태가 무너지는 문제
- 존재하지 않는 블록을 사용하는 문제
- 모드/버전별 블록 차이로 인한 배치 실패

---

## 현재 모드를 조건으로 쓰는 이유
현재 프로젝트는 Fabric/Forge 및 1.21.1 모듈 구조를 갖고 있으므로,
건축 생성 모델이 다음 정보를 조건으로 사용하기 좋다.

- 로더 정보: Fabric / Forge
- 마인크래프트 버전
- 현재 모드가 추가한 블록 목록
- 현재 월드의 허용 블록/재질
- 스타일 프리셋(중세, 현대, 판타지 등)
- 규모(집, 탑, 성, 초대형 구조)

이렇게 하면 모델이 **실제로 배치 가능한 블록만** 사용하도록 유도할 수 있다.

---

## 권장 생성 파이프라인

### 1단계: 모드/월드 컨텍스트 수집
입력으로 아래 정보를 모은다.

- 현재 활성 모드 정보
- 버전 정보
- 사용 가능 블록 리스트
- 사용 불가 블록 리스트
- 대상 위치의 지형 요약
- 건축 스타일 / 크기 / 목적

### 2단계: occupancy 맵 생성
각 voxel에 대해 `빈칸/블록 있음`을 결정한다.

예시 출력:

```text
0 = empty
1 = occupied
```

이 단계는 건축의 외곽선, 벽 위치, 기둥, 바닥 면적을 잡는 역할을 한다.

### 2-1단계: 다단계 블록 분류
occupancy를 판정한 뒤에는 블록을 한 번에 정확한 ID로 맞히기보다,
**상위 카테고리 → 하위 카테고리 → 세부 블록** 순서로 좁혀 간다.

예시 계층은 다음과 같다.

- Level 0: `empty` / `occupied`
- Level 1: `structural` / `decorative` / `functional` / `transparent` / `fluid`
- Level 2: `stone` / `wood` / `glass` / `metal` / `plant` / `cloth` / `modded`
- Level 3: `stairs` / `slab` / `pillar` / `wall` / `pane` / `lamp`
- Level 4: 실제 블록 ID + state

이 방식은 다음 장점이 있다.

- 희귀 블록을 바로 맞히는 부담을 줄인다.
- 큰 구조와 디테일을 분리해 학습한다.
- 현재 mod에 없는 블록을 더 쉽게 걸러낸다.
- 학습이 진행될수록 더 세부적인 블록으로 내려갈 수 있다.

즉, 모델은 처음에는 "이 칸이 구조물인가?"를 배우고,
그다음 "무슨 재질인가?", 마지막으로 "정확히 어떤 블록인가?"를 배우게 된다.

### 3단계: material 맵 생성
occupancy가 1인 위치에 대해 블록 타입을 할당한다.

예시 출력:

```text
stone_bricks
oak_planks
glass
spruce_stairs
```

이 단계는 현재 모드의 블록 제약을 반드시 반영해야 한다.

이때 material 맵은 단일 분류가 아니라 계층형 분류 결과를 사용할 수 있다.

예:

- `structural -> stone -> stairs -> stone_bricks_stairs`
- `transparent -> glass -> pane -> glass_pane`
- `decorative -> light -> lamp -> lantern`

이렇게 하면 모델이 먼저 넓은 범주를 맞히고, 이후 정확한 블록으로 좁히는 방식이 된다.

### 4단계: 구조 보정
생성된 결과를 검사해 아래를 수정한다.

- 문과 입구가 막혔는지
- 지붕이 끊기지 않았는지
- 계단 연결이 자연스러운지
- 내부 공간이 너무 비지 않았는지
- 현재 모드에서 없는 블록이 섞였는지

### 5단계: 실제 배치
검증이 끝난 뒤에만 실제 월드에 블록을 놓는다.

---

## 이 프로젝트에서의 연결 지점
이 가이드는 아래 모듈들과 잘 맞는다.

### `ai/logic`
- 구조 분석
- occupancy 예측
- 재질 선택
- 생성 파이프라인
- 사후 검증

### `core/logic`
- 명령 처리
- 편집 작업
- 스키매틱/저장
- undo/redo 기반 실행

### `3dio/logic`
- 건축 데이터 입출력
- schematic 변환
- 블록 팔레트 관리

### `core/mod-fabric-1_21_1`, `core/mod-forge-1_21_1`
- 실제 게임 내 모드 연동
- 블록 배치
- 플레이어 입력/명령 등록

---

## 추천 데이터 표현

### occupancy 샘플
```json
{
  "size": [64, 32, 64],
  "voxels": [
    { "x": 0, "y": 0, "z": 0, "occupied": 1 },
    { "x": 1, "y": 0, "z": 0, "occupied": 0 }
  ]
}
```

### material 샘플
```json
{
  "blockPalette": ["stone_bricks", "glass", "oak_planks"],
  "placements": [
    { "x": 0, "y": 0, "z": 0, "block": "stone_bricks" },
    { "x": 1, "y": 0, "z": 0, "block": "glass" }
  ]
}
```

### context 샘플
```json
{
  "modLoader": "fabric",
  "minecraftVersion": "1.21.1",
  "style": "medieval",
  "scale": "large",
  "allowedBlocks": ["stone_bricks", "oak_planks", "glass"]
}
```

### hierarchical label 샘플
```json
{
  "occupied": true,
  "role": "structural",
  "family": "stone",
  "subtype": "stairs",
  "blockId": "minecraft:stone_brick_stairs",
  "blockState": {
    "facing": "north",
    "half": "bottom"
  }
}
```

---

## 계층형 학습 전략

### 학습 순서
1. occupancy 예측
2. 역할(role) 예측
3. 재질군(family) 예측
4. 세부 유형(subtype) 예측
5. 블록 ID 및 state 예측

### 학습 방식
- 초기에는 상위 레벨만 supervision을 준다.
- 안정화되면 하위 레벨 손실을 추가한다.
- 마지막에는 전체 레벨을 동시에 학습한다.

### 권장 손실 구성
- `L_occ` : occupancy loss
- `L_role` : role classification loss
- `L_family` : material family loss
- `L_subtype` : subtype loss
- `L_block` : exact block loss

전체 손실은 아래처럼 조합할 수 있다.

```text
L = w1*L_occ + w2*L_role + w3*L_family + w4*L_subtype + w5*L_block
```

이 구조는 curriculum learning처럼 동작해서, 학습 초기에 불안정한 세부 분류를 완화해 준다.

---

## 구현 우선순위

### 1순위
- 현재 모드 컨텍스트 수집기
- 사용 가능 블록 필터
- occupancy-first 출력 포맷

### 2순위
- 재질 선택기
- 구조 보정기
- schematic/export 연결

### 3순위
- 실제 월드 배치 최적화
- 대형 구조 분할 배치
- 스타일별 프리셋 추가

---

## 현재 구현 연결 상태

다음 코드 경로에서 "현재 모드 블록 탐색 -> 레이어 분류 -> 요청 스키마 연결"이 실제로 연결되어 있다.

- `ai/mod-fabric-1_21_1/.../AiContextSupport.java`
  - `discoverBlockRegistry(...)`: Fabric 레지스트리의 블록 전체(모드 포함) 탐색
  - `buildGenerationRequest(...)`: 탐색 결과를 `BuildingGenerationRequest`에 주입
  - `toRequestArtifact(...)`: 파이프라인 artifact용 축약 데이터 생성

- `ai/logic/.../MaterialClassifier.java`
  - `classifyHierarchy(...)`: `role/family/subtype` 계층 분류
  - `summarizeLayers(...)`: 레이어별 집계

- `ai/mod-fabric-1_21_1/.../ModuleCommands.java`
  - 파이프라인 실행 시 `BuildingGenerationRequest`를 생성하고
    `building.generation.request` artifact로 `BuildContext`에 연결

---

## 최종 목표
이 프로젝트의 최종 목표는 다음과 같다.

- 현재 모드를 읽는다
- 그 모드에 맞는 블록만 사용한다
- 블록 존재 여부를 먼저 정한다
- 그 위에 재질을 입힌다
- 실제로 배치 가능한 거대 건축물을 만든다

즉, **현재 Minecraft mod를 조건으로 쓰는 occupancy-first 건축 생성기**를 만드는 것이다.

