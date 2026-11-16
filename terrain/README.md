# 빌드빨리 (BuildPali) Terrain Module (`:terrain`)

지형 브러시 모듈입니다. 노이즈, 하이트맵·지층 생성, 브러시 계약(`TerrainBrush`)은 `:api`의 `terrain/*` 패키지에 있고, 이 모듈은 그것을 구현합니다. 각 패키지의 책임은 그 패키지의 `package-info.java`가 원본입니다.

## 서브프로젝트

### `:terrain:logic` (`dev.buildpali.terrain.logic`)
순수 Java, `:api`에만 의존합니다.
- `brush/`: 지형 브러시(`RaiseBrush`, `LowerBrush`, `SmoothBrush`, `ErodeBrush`)와, 이들을 `:api` 브러시 계약에 잇는 `TerrainBrushAdapter`
- `analysis/`: 하이트맵에서 노이즈 매개변수를 추정(`InverseNoiseEstimator`)
- `BuildPaliTerrainExtension`: 확장 등록 진입점

### `:terrain:mod-fabric-1_21_1` (`dev.buildpali.terrain.platform.fabric.v1_21_1`)
Fabric 1.21.1 어댑터: 모드 진입점(`BuildPaliTerrainFabricMod`, `client/BuildPaliTerrainModClient`)과 명령 등록(`TerrainCommands`)

### `:terrain:mod-forge-1_21_1`
Forge 1.21.1 어댑터 자리(아직 빌드 파일만 있음)
