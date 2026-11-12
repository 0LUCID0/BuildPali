# 빌드빨리 (BuildPali) Terrain Module (`:terrain`)

지형 브러시, 침식 시뮬레이션, 식생 생성을 담당하는 모듈입니다. 공유 노이즈(`NoiseGenerator`, `PerlinNoise`, `SimplexNoise`, `VoronoiNoise`), 절차적 지형/하이트맵 계약(`ProceduralTerrainGenerator`, `GenerativeHeightmap`, `StrataRule`), 브러시 계약(`TerrainBrush`)은 모듈 간 공유를 위해 `:api` 모듈에 위치하며 `:terrain:logic`은 이를 구현·확장합니다.

## 서브프로젝트 구성

### `:terrain:logic` (`dev.buildpali.terrain.logic`)
순수 Java 지형 알고리즘 (Minecraft 의존성 없음, `:api`에만 의존):
- `brush/` — 구형, 실린더, 스무딩, 침식, 레이즈/로워 등 지형 브러시 구현체 (`SphereBrush`, `CylinderBrush`, `SmoothBrush`, `RaiseLowerBrush`, `FlattenBrush`, `LineBrush`)
- `erosion/` — 수력/열 침식 시뮬레이션 (`HydraulicErosion`, `ThermalErosion`)
- `flora/` — L-System 수목 및 식생 배치 알고리즘 (`TreeGenerator`, `ScatterBrush`)

### `:terrain:mod-fabric-1_21_1` (`dev.buildpali.terrain.platform.fabric`)
Fabric 1.21.1 플랫폼 어댑터:
- `command/` — `/bp brush`, `/bp terrain` 명령어 핸들러
- 브러시 아이템 바인딩 및 레이캐스트 지형 편집 연동
