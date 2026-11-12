# 빌드빨리 (BuildPali) API Module (`:api`)

`dev.buildpali.api` — 모듈 간 공유되는 순수 Java 인터페이스·이벤트·DTO·3D 지오메트리·절차적 지형/노이즈 계약 모듈. Minecraft/Fabric 의존성 없음. 모든 `*:logic` 모듈(`:core:logic`, `:terrain:logic`, `:3dio:logic`, `:ai:logic`)은 오직 `:api`에만 의존합니다.

## 주요 패키지

- `selection/` — 선택 영역(`Selection`), 영역 연산 인터페이스
- `clipboard/` — 클립보드(`Clipboard`), 블록 볼륨 데이터 모델
- `history/` — Undo/Redo 히스토리(`EditHistory`, `ChangeSet`) 인터페이스
- `mask/` — 블록 마스크(`BlockMask`) 계약
- `pattern/` — 블록 패턴(`BlockPattern`) 계약
- `world/` — 플랫폼 독립 월드/블록 추상화(`WorldAdapter`, `BlockType`, `BlockPos3i`)
- `event/` — 모듈 간 이벤트 버스 및 이벤트 타입
- `module/` — 서브모듈 라이프사이클(`BuildPaliModule`, `ModuleRegistry`)
- `service/` — 모듈 간 서비스 로케이터 계약
- `geometry/` — 공유 3D 폴리곤 메시(`PolygonMesh`, `MeshVertex`, `MeshFace`, `Vec3d`) 및 복셀라이저 계약(`VoxelGrid`, `Voxelizer`)
- `terrain/noise/` — 공유 절차적 노이즈 계약 및 구현(`NoiseGenerator`, `PerlinNoise`, `SimplexNoise`, `VoronoiNoise`)
- `terrain/gen/` — 공유 하이트맵·지층·절차적 지형 생성 계약(`HeightfieldSpec`, `GenerativeHeightmap`, `StrataRule`, `SimpleStrataRule`, `SurfacePainter`, `ProceduralTerrainGenerator`)
- `terrain/brush/` — 지형 브러시 계약(`TerrainBrush`)

## 의존성 규칙

- 외부 플랫폼(Minecraft, Fabric, Netty 등)에 절대 의존하지 않습니다.
- 모든 서브모듈의 `:logic` 및 `:mod-fabric-1_21_1`에서 참조 가능합니다.
