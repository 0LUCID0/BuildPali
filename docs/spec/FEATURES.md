# 기능 명세와 진행도

제품이 할 일을 기능 단위로 적고, 각 기능이 코드에 있는지와 무엇으로 검증되는지를 증거로 남깁니다. 진행도는 이 표에서 계산합니다. 인상 서술은 쓰지 않습니다.

이 표의 구현 진행도는 기능 범위를 기준으로 합니다. 세부 동작은 [사용자 동작 명세](USER_OPERATIONS.md)와 [GUI 화면 명세](GUI_SCREEN_SPEC.md)에 기록합니다. 최근 검증 결과는 명세 상태표(`docs/spec/STATUS.md`, `./gradlew specStatus`로 생성)에서 확인합니다.

## 제품 원칙 [정함]

화면과 명령의 모든 결정은 이 네 가지에 비춰 정합니다. 2026-12-01 사용자 지시(처음에는 GUI 화면 명세에 적었고, 명령에도 같이 적용되므로 2026-12-13 이리로 옮겼습니다).

1. **기본은 미니멀, 커스텀 자유도는 최대.** 처음 보이는 것은 적게, 펼치기·설정·키 바꾸기·별칭으로 바꿀 수 있는 것은 최대로 둡니다.
2. **제작자의 취향이 들어간 결과물은 두지 않고, 편의를 위한 프리셋은 둡니다.** 기준은 "BP 제작자의 자아가 사용자의 작품에 들어가는가"입니다. 제작자가 디자인한 건축물(미리 만든 아치·기둥·성벽 등)은 넣지 않습니다. 게임에 원래 있는 것(바닐라 나무·지물·구조물)은 제작자의 취향이 아니므로 괜찮습니다. 사용자가 만들어 저장하고 다시 부르는 것(패턴 프리셋, 도구 프리셋, 매크로, 별칭)과, 모양이 아니라 동작을 정하는 기능 프리셋(부드럽게·올리기 같은 브러시)은 둡니다.
3. **명령어와 GUI의 경계가 없습니다.** 서버 편집 동작은 GUI와 명령에서 같은 결과를 제공하도록 설계하며, 명령어로 할 수 있는 일은 GUI에서도 닿습니다(최소한 명령 팔레트로). GUI에서 실행한 동작은 그 명령을 볼 수 있고 복사할 수 있어야 합니다. GUI에서 만든 프리셋은 명령어에서도 이름으로 부를 수 있어야 합니다.
4. **명령어는 구조적이되, 별칭·매크로 인자·패턴 프리셋을 지원합니다.** 명령은 `/bp <분류> <동작> <인자>` 구조를 지키고, 그 위에 사용자가 별칭(타입 있는 인자 자리: 본문 `$radius`, 선언 `radius=integer(default=8)`), 매크로 인자, 이름 붙은 패턴 프리셋을 얹어 짧게 씁니다. GUI의 입력 칸은 이것들을 그대로 받습니다(재료 칸에 패턴 프리셋 이름, 명령 팔레트에 별칭).

## 읽는 법

| 열 | 값 |
|----|----|
| 기준 제품 | WorldEdit 명령(`//` 또는 `/`), Axiom 기능, MCP 설계 도구([MCP 서버 설계](../guides/ai/MCP_SERVER_DESIGN.md)의 도구 표) |
| 구현 | **완료**: 명령이나 화면이 등록되어 있음 · **일부**: 기준 제품 동작의 일부만 · **없음** · **미확인**: 코드에서 찾지 못했지만 다른 이름으로 있을 수 있음 |
| 검증 | **단위**: JUnit 테스트(`./gradlew unitTest`, CI에서 실행) · **통합**: 게임 안 하네스 케이스(`-PeditorTestOnly=<케이스>`, 사람이 실행) · **수동**: 사람이 써 보기만 함 · **없음** |
| 증거 | 테스트 클래스 이름(`...Test`) 또는 하네스 케이스 이름(`영역.케이스`). `./gradlew staticAudit`이 둘 다 실제로 있는지 확인합니다 |

- 진행도 = 검증된 기능 수 / 그 영역의 기능 수(범위 밖 제외). **검증된 기능**은 구현이 완료 또는 일부이고 검증이 단위 또는 통합인 것입니다. 일부 구현은 행 아래에 빠진 부분을 적습니다.
- **통합**은 하네스 케이스가 *있다*는 뜻입니다. 하네스는 CI에서 돌지 않으므로 마지막 실행 결과는 이 표가 보장하지 않습니다.
- 명령은 모두 `/bp` 아래에 있습니다(예: WorldEdit `//set` → `/bp set`). 구현 칸은 코어 Fabric 모듈에 그 명령 단어가 등록되어 있는지로 판단했습니다.
- 작성: 2026-11-17. 방법과 한계는 [AUDITS](../AUDITS.md)의 같은 날 항목에 있습니다.

## 요약

| 영역 | 기능 수 | 검증된 기능 | 진행도 | 그중 JUnit 증거 있음(CI가 지킴) |
|------|--------:|-----------:|-------:|------:|
| 1. 선택 | 10 | 10 | 100% | 5 |
| 2. 영역 편집 | 12 | 12 | 100% | 7 |
| 3. 생성 | 10 | 10 | 100% | 6 |
| 4. 클립보드 | 7 | 7 | 100% | 5 |
| 5. 스키매틱 | 5 | 5 | 100% | 2 |
| 6. 히스토리·스냅샷 | 6 | 6 | 100% | 5 |
| 7. 마스크·패턴 | 5 | 5 | 100% | 5 |
| 8. 브러시 | 12 | 12 | 100% | 7 |
| 9. 도구·슈퍼곡괭이 | 7 | 7 | 100% | 1 |
| 10. 이동·유틸리티 | 10 | 10 | 100% | 4 |
| 11. 지형 | 3 | 3 | 100% | 2 |
| 12. 스크립트·별칭 | 3 | 3 | 100% | 3 |
| 13. Axiom형 GUI | 22 | 22 | 100% | 9 |
| 14. AI (`/bp ai`, 현재) | 5 | 5 | 100% | 4 |
| 15. AI 도구 서버 (MCP) | 8 | 8 | 100% | 8 |
| **합계** | **125** | **125** | **100%** | 73 (58%) |

읽을 때 주의할 점:
- **하네스에 기대는 비율이 있습니다.** 검증된 125개 중 JUnit 증거가 있는 것은 73개이고, 나머지는 하네스 케이스만 증거로 둡니다. 하네스는 CI가 돌리지 않으므로, CI가 지키는 진행도는 58%입니다.
- GUI 100%는 "Axiom 기능마다 하네스 케이스가 하나 이상 있다"는 뜻이며, 9개 항목은 JUnit 단위 테스트(`ImGuiLayoutStateTest`, `EditorGuiScaleTest`, `RightActivityTest`, `ToastNotificationManagerTest` 등)도 함께 갖춥니다.
- MCP(`ai:logic`, `ai:mod-fabric-1_21_1`)는 v1 도구 서버·HTTP 전송·프로그램별 열쇠와 단계(`AccessKeys`, `AccessLevel`)·제안/승인·프로그램마다 따로 두는 히스토리·고정 스키마(`v1`)·사전 3D 구조 무결성 검사(`McpStructureIntegrityValidator`)·Fabric 런타임 배선(`/bp ai mcp`)·S2C 고스트 블록 미리보기 연동(`FabricMcpGhostBridge`)이 구현되었으며 JUnit(`McpToolServerTest`, `McpSchemaContractTest`, `FabricMcpServiceTest`, `McpGoldenEvaluationTest`, `McpPelicanBenchmarkTest`)과 인게임 하네스(`mcp.propose_ghost_apply_and_reject`)로 검증되었습니다.

## 1. 선택

| ID | 기능 | 기준 제품 | 구현 | 검증 | 증거 | 관련 코드 |
|----|------|-----------|------|------|------|----------|
| SEL-01 | 점 지정과 선택 막대 | `//pos1` `//pos2` `//hpos1` `//hpos2` `//wand` | 완료 | 통합 | `selection.set`, `wand.far_pos1`, `SelectionStorageTest` | `SelCommandExecutor`, `WandEventHandler`, `LongRangeClickHandler`, `SelectionService` |
| SEL-02 | 선택 모양(직육면체·다각형·타원체·구·원기둥·볼록) | `//sel <모양>` | 완료 | 통합 | `selection.lasso_triangle`, `PolygonRegionTest` | `SelGeometryHandler`, `PolygonRegion`, `SelLassoHandler`, `SelCommands` |
| SEL-03 | 선택 늘리기·줄이기·밀기 | `//expand` `//contract` `//shift` `//outset` `//inset` | 완료 | 통합 | `selection.expand`, `sel.trim_to_blocks` | `SelectionOperations`, `SelTransformHandler`, `SelMaskFilterHandler`, `SelCommands` |
| SEL-04 | 선택 정보 | `//size` `//count` `//distr` | 완료 | 단위 | `SelectionAndEnvCommandsTest`, `ChunkAndToolCommandsTest` | `UtilAnalysisHandler`, `SelCommandExecutor`, `UtilCommandExecutor` |
| SEL-05 | 청크 선택 | `//chunk` | 완료 | 단위 | `ChunkAndToolCommandsTest` | `SelChunkOperationsHandler`, `SelTransformHandler`, `SelCommands` |
| SEL-06 | 선택 해제·편집 막대 끄기 | `//desel` `/toggleeditwand` | 완료 | 통합 | `sel.toggleeditwand_report` | `SelCommandExecutor`, `WandEventHandler`, `SelCommands` |
| SEL-07 | 다중 선택(합집합) | Axiom 다중 선택 | 완료 | 통합 | `selection.union_fills_only_boxes` | `SelectionCombine`, `EditorOpActionDispatcher`, `SelStorageHandler` |
| SEL-08 | 마술 선택(같은 블록 이어 고르기) | Axiom Magic Select | 완료 | 통합 | `selection.magic_select_exact` | `ConnectedSelector`, `EditorOpActionDispatcher`, `SelTransformHandler`, `ActiveToolExecutionHandler` |
| SEL-09 | 올가미·자유 선택 | Axiom Lasso / Freehand | 완료 | 통합 | `selection.freehand_paint`, `selection.lasso_triangle` | `SelLassoHandler`, `SelMaskFilterHandler`, `ScreenLasso`, `EditorOpActionDispatcher` |
| SEL-10 | 선택 저장·유지 | (BP) 선택 저장 | 완료 | 단위 | `SelectionPersistenceKeepTest`, `SelectionStorageTest` | `SelectionPersistenceService`, `SelectionStorage`, `SelStorageHandler` |
| SEL-11 | 선택을 마스크로 거르기: 선택이 마스크에 맞는 칸만 남는다. 서버를 세우지 않고 따로 계산하며, 플레이어마다 마지막 요청 하나만 답하고, 그 답을 기다리는 동안 보낸 편집은 걸러진 선택에 순서대로 한다. 일치하는 칸이 없거나 필터가 거절·실패하면 기다리던 작업을 버리고 알린다. 불러오지 않은 청크는 불러오지 않고 빼며 몇 개인지 알린다 | Axiom Filter Selection | 완료 | 통합 | `selection.filter_mask`, `selection.filter_as_in_the_world_neighbour`, `NewestOnlyTest`, `HeldInOrderTest` | `SelectionFilter`, `LoadedGround`, `NewestOnly`, `HeldInOrder`, `ClientPackets` |

## 2. 영역 편집

| ID | 기능 | 기준 제품 | 구현 | 검증 | 증거 | 관련 코드 |
|----|------|-----------|------|------|------|----------|
| REG-01 | 채우기·바꾸기 | `//set` `//replace` | 완료 | 통합 | `selection.set`, `edit.replace_exact_and_type`, `EditSessionImplTest` | `SetSelectionCommand`, `ReplaceSelectionCommand`, `EditCommandExecutors`, `ShapeCommandExecutor` |
| REG-02 | 벽·면·외곽선 | `//walls` `//faces` `//outline` | 완료 | 통합 | `selection.walls` | `WallsSelectionCommand`, `FacesSelectionCommand`, `OutlineSelectionCommand`, `EditCommandExecutors` |
| REG-03 | 덮기·가운데 | `//overlay` `//center` | 완료 | 단위 | `SelectionAndEnvCommandsTest`, `ChunkAndToolCommandsTest` | `OverlaySelectionCommand`, `CenterSelectionCommand`, `EditCommandExecutors` |
| REG-04 | 쌓기·옮기기 | `//stack` `//move` | 완료 | 통합 | `selection.stack`, `selection.move` | `StackSelectionCommand`, `MoveSelectionCommand`, `EditCommandExecutors`, `ShapeCommandExecutor` |
| REG-05 | 매끄럽게·자연스럽게 | `//smooth` `//naturalize` | 완료 | 통합 | `edit.snowsmooth`, `SnowSmootherTest` | `SmoothSelectionCommand`, `NaturalizeSelectionCommand`, `SnowSmoothing`, `SnowSmoother` |
| REG-06 | 재생성 | `//regen` | 완료 | 통합 | `edit.regen_restores_terrain` | `RegenEngine`, `EditCommandExecutors` |
| REG-07 | 식으로 변형 | `//deform` | 완료 | 통합 | `edit.deform_moves_blocks`, `DeformExpressionTest` | `DeformSelectionCommand`, `DeformExpression`, `ExpressionParser`, `CompiledExpression`, `EditCommandExecutors` |
| REG-08 | 속 비우기 | `//hollow` | 완료 | 통합 | `clipboard.apply_hollow` | `HollowSelectionCommand`, `ClipboardEngine`, `BasicClipboardActionHandler` |
| REG-09 | 선·곡선 | `//line` `//curve` | 완료 | 통합 | `tool.path_curve`, `gen.path_flat_on_ground` | `LineSelectionCommand`, `CurveCommandHandler`, `CurveGenerator`, `GenPathCommandHandler`, `PathLineBuilder` |
| REG-10 | 숲·식물 | `//forest` `//flora` | 완료 | 통합 | `gen.flora_and_forest`, `FloraSelectionCommandTest` | `FloraSelectionCommand`, `FeatureScatter`, `EditCommandExecutors` |
| REG-11 | 큰 편집의 섹션 단위 쓰기 | (BP) 속도 | 완료 | 통합 | `edit.section_fill`, `edit.section_fill_undo`, `SectionRunsTest`, `BoxFillFastPathTest`, `SectionHistoryTest`, `SectionLightAndNotifyTest`, `OffThreadSectionPrepareTest`, `MixedSectionPlanTest`, `SectionHaloEditTest`, `ChunkUpdatePacerTest` | `WorldAccess`, `BoxFillBatchOperation`, `BatchQueueImpl`, `BatchQueuePumpController`, `EditSessionSectionFlusher`, `BulkBlockWriter`, `BatchBlockWriter`, `AsyncEditSession`, `SectionHaloReader`, `SectionHaloExecutor`, `FabricBulkPlacementHelper`, `FabricMixedSectionBuilder`, `FabricWorldAccess`, `FabricChunkAccessHelper`, `ChunkUpdatePacer`, `FabricChunkUpdatePacer`, `FullSectionShortSet`, `SectionVersioned`, `EditEvents` |
| REG-12 | 편집 작업 순서와 대기 | (BP) 비동기 작업 | 완료 | 단위 | `BatchQueuePackedTest`, `HistoryAwareBatchQueueSplitTest` | `BatchQueueImpl`, `HistoryAwareBatchQueue`, `PlayerWorkQueue` |

## 3. 생성

| ID | 기능 | 기준 제품 | 구현 | 검증 | 증거 | 관련 코드 |
|----|------|-----------|------|------|------|----------|
| GEN-01 | 구·속 빈 구 | `//sphere` `//hsphere` | 완료 | 통합 | `shape.sphere`, `shape.hollow_sphere`, `ShapeBlockResolverTest` | `SphereShape`, `SphereShapeCommand`, `ShapeCommandExecutor` |
| GEN-02 | 원기둥·속 빈 원기둥 | `//cyl` `//hcyl` | 완료 | 통합 | `shape.cylinder` | `CylinderShape`, `CylinderShapeCommand`, `ShapeCommandExecutor` |
| GEN-03 | 피라미드 | `//pyramid` `//hpyramid` | 완료 | 단위 | `ShapeBlockResolverTest` | `PyramidShape`, `PyramidShapeCommand`, `ShapeCommandExecutor` |
| GEN-04 | 식으로 생성 | `//generate` | 완료 | 단위 | `ExpressionParserTest`, `CompiledExpressionTest`, `SelectionAndEnvCommandsTest` | `GenerateSelectionCommand`, `ExpressionParser`, `CompiledExpression`, `EditCommandExecutors`, `EditCommands` |
| GEN-05 | 식으로 바이옴 생성 | `//generatebiome` | 완료 | 통합 | `tool.biome_paint_undo` | `ShapeBiomeGhostHelper`, `BiomeEdits`, `GenTerrainCommandHandler`, `ShapeCommandExecutor` |
| GEN-06 | 도넛 등 BP 추가 모양 | (BP) `torus` 외 | 완료 | 통합 | `shape.torus` | `TorusShape`, `TorusShapeCommand`, `ShapeCommandExecutor` |
| GEN-07 | 나무 모양 생성 | (BP) 절차적 나무 | 완료 | 단위 | `TreeShapeGeneratorTest` | `TreeShapeGenerator`, `TreeShapeCommand`, `GenMazeAndShapeCommandHandler` |
| GEN-08 | 미로 | (BP) `/bp edit maze` | 완료 | 통합 | `gen.maze_three_levels`, `MazeLevelsTest`, `RegionMazeTest` | `RegionMaze`, `MazeLevels`, `MazeSelectionCommand`, `GenExecutionHelper` |
| GEN-09 | 바닐라 지형지물·구조물 | (BP) `/bp generate feature` `/bp generate structure` | 완료 | 통합 | `gen.vanilla_feature`, `gen.vanilla_structure` | `VanillaGeneration`, `GenVanillaStructureCommandHandler`, `ServerEditorActionHandler` |

## 4. 클립보드

| ID | 기능 | 기준 제품 | 구현 | 검증 | 증거 | 관련 코드 |
|----|------|-----------|------|------|------|----------|
| CLIP-08 | 지면에 맞추기·아래 틈 채우기·무작위 회전과 반전 | 클립보드 붙여넣기와 브러시 | 구현 | 단위·통합 | `PasteStampTest`, `clipboard.drop_ground`, `clipboard.random_stamp` | `PasteStamp`, `ClipboardEngine`, `PastePreview`, `ClipboardToolOptions` |
| CLIP-01 | 복사·잘라내기·붙여넣기 | `//copy` `//cut` `//paste` | 완료 | 통합 | `clipboard.copy_paste`, `ClipboardImplTest` | `ClipboardEngine`, `ClipboardImpl`, `BasicClipboardActionHandler`, `ClipCommands` |
| CLIP-02 | 회전·뒤집기 | `//rotate` `//flip` | 완료 | 통합 | `clipboard.rotate`, `ClipboardTransformTest`, `ClipboardAxisRotationTest` | `ClipboardTransformService`, `ClipboardTransform`, `ClipboardEngine`, `BasicClipboardActionHandler` |
| CLIP-03 | 블록 상태 보존(방향·반 블록) | WorldEdit 동작 | 완료 | 통합 | `state.rotate_all_properties`, `state.flip_y_slab` | `MinecraftStateTransformer`, `ClipboardTransformService`, `ClipboardEngine` |
| CLIP-04 | 자유 각도 회전·확대 | (BP) | 완료 | 통합 | `clipboard.scale_up`, `ClipboardFreeRotationTest` | `ClipboardTransform`, `ClipboardTransformService`, `BasicClipboardActionHandler` |
| CLIP-05 | 지연 복사 | FAWE `//lazycopy` | 완료 | 통합 | `clip.lazycopy_reads_at_paste` | `ClipboardEngine`, `ClipCommands` |
| CLIP-06 | 클립보드 기록 | Axiom Clipboard History | 완료 | 통합 | `clip.history_modal`, `ClipboardHistoryStoreTest` | `ClipboardHistory`, `BasicClipboardActionHandler`, `ClipboardHistoryStore` |
| CLIP-07 | 붙여넣기 미리보기(유령 블록) | Axiom 미리보기 | 완료 | 단위 | `ClipboardGhostStoreTest` | `ClipboardGhostStore`, `ShapeBiomeGhostHelper`, `GhostBlockRenderer` |

`//clearclipboard`는 `/bp clipboard clear`로 구현되어 있습니다(`BasicClipboardActionHandler`, `ChunkAndToolCommandsTest`).

## 5. 스키매틱

| ID | 기능 | 기준 제품 | 구현 | 검증 | 증거 | 관련 코드 |
|----|------|-----------|------|------|------|----------|
| SCH-01 | 저장·불러오기·목록·지우기 | `/schem save/load/list/delete` | 완료 | 통합 | `schem.cli_roundtrip`, `schem.browser_delete` | `SchemIOCommandHandler`, `SchematicManagerState`, `EditorSchemActionHandler`, `ClipboardFormats` |
| SCH-02 | WorldEdit 형식 호환(.schem) | `/schem formats` | 완료 | 통합 | `schem.worldedit_interop`, `schem.export_to_worldedit` | `SpongeSchemIO`, `ClipboardFormats`, `BuildPali3dioFabricMod` |
| SCH-03 | 옛 형식(.schematic) | WorldEdit 옛 형식 | 완료 | 단위 | `LegacySchematicFormatTest`, `LegacyIdMetaMapperTest` | `LegacySchematicIO`, `LegacySchematicFormat`, `LegacyIdMetaMapper` |
| SCH-04 | 블록 엔티티 보존(상자 내용) | WorldEdit 동작 | 완료 | 통합 | `blockentity.schem_roundtrip_chest`, `BlockEntityTransformerTest` | `BlockEntityTransformer`, `SpongeSchemIO` |
| SCH-05 | 스키매틱 브라우저(썸네일·폴더) | Axiom Blueprint Browser | 완료 | 통합 | `schem.browser_thumbnail`, `schem.browser_folders_search` | `EditorSchemActionHandler`, `BlueprintThumbnail`, `SchematicListStore`, `BlueprintThumbnailTexture` |

SCH-04의 `BlockEntityTransformer` 회전(상자 180° 슬롯 반전, 표지판 회전·내장 텍스트 컴포넌트 좌표, `Pos` 배열·NBT 스트림 왕복)은 `:api`와 `packedTest`의 `BlockEntityTransformerTest`에서 검증됩니다(2026-11-19).

## 6. 히스토리·스냅샷

| ID | 기능 | 기준 제품 | 구현 | 검증 | 증거 | 관련 코드 |
|----|------|-----------|------|------|------|----------|
| HIS-01 | 되돌리기·다시 하기 | `//undo` `//redo` | 완료 | 통합 | `keys.ctrl_z_undoes`, `history.undo_big_chunk_edit`, `HistoryServiceImplTest` | `HistoryServiceImpl`, `HistoryCommandHandler`, `UnifiedHistoryHandler`, `EditorKeyActions` |
| HIS-02 | 기록 지우기 | `//clearhistory` | 완료 | 단위 | `SelectionAndEnvCommandsTest`, `ChunkAndToolCommandsTest` | `HistoryCommandHandler`, `HistoryServiceImpl`, `HistoryCommands`, `UnifiedHistoryHandler` |
| HIS-03 | 기록 목록·찾기·시점 이동 | FAWE `/history`, Axiom 타임라인 | 완료 | 통합 | `history.list_find`, `history.timeline_jump` | `HistoryBrowse`, `HistoryCommands`, `HistoryListStore`, `EditorOpActionDispatcher` |
| HIS-04 | 반경 되돌리기(블록 기록) | FAWE `//rollback` | 완료 | 통합 | `history.rollback_radius`, `BlockHistoryManagerTest` | `HistoryRollback`, `HistoryCommands` |
| HIS-05 | 스냅샷 | `/snapshot list/use/sel/before/after` `/restore` | 완료 | 통합 | `history.snap_select_restore`, `SnapshotSelectionTest` | `SnapshotManager`, `HistorySnapshotHandler`, `HistoryCommands` |
| HIS-06 | 변경 묶음 저장 | (BP) | 완료 | 단위 | `ChangeSetImplTest`, `BlockChangeTableTest`, `SectionHistoryTest`, `BinaryChangeSetCodecTest`, `HistoryStorageModeTest` | `ChangeSetImpl`, `BlockChangeTable`, `CompressedSection`, `HistoryServiceImpl`, `BinaryChangeSetCodec`, `DiskBackedChangeSet`, `HistoryStorageMode`, `SimpleBlock`, `FabricWorldAccess`, `FabricBulkPlacementHelper` |

## 7. 마스크·패턴

| ID | 기능 | 기준 제품 | 구현 | 검증 | 증거 | 관련 코드 |
|----|------|-----------|------|------|------|----------|
| MP-01 | WorldEdit 마스크 문법 | `//gmask`, 마스크 문법 | 완료 | 통합 | `mask.we_offset_gmask`, `mask.we_biome_expr_state`, `MaskTest`, `MaskPatternSyntaxTest` | `MaskParser`, `MaskBinding`, `UtilCommandExecutor` |
| MP-02 | WorldEdit 패턴 문법 | 패턴 문법 | 완료 | 통합 | `pattern.we_state_random_tag`, `SingleBlockPatternTest` | `PatternParser`, `PatternArgumentType` |
| MP-03 | FAWE 마스크 확장 | FAWE 마스크 | 일부 | 통합 | `mask.fawe_adjacent_angle_yaxis`, `FaweMaskSyntaxTest` | `FaweMaskSyntax`, `MaskParser` |
| MP-04 | FAWE 패턴 확장 | FAWE 패턴 | 일부 | 통합 | `pattern.fawe_cycle_offset_typeswap`, `FawePatternSyntaxTest` | `PatternFunctions`, `PatternParser` |
| MP-05 | 색·그라디언트 패턴 | (BP) | 완료 | 통합 | `edit.gradient_and_scatter`, `GradientPatternTest`, `ColorPatternTest` | `GradientPattern`, `ColorPattern`, `PatternParser` |

MP-03·MP-04가 "일부"인 이유: `#fullcopy`는 하지 않습니다(범위 밖 절).

## 8. 브러시

| ID | 기능 | 기준 제품 | 구현 | 검증 | 증거 | 관련 코드 |
|----|------|-----------|------|------|------|----------|
| BR-01 | 구·원기둥 브러시 | `/brush sphere` `/brush cylinder` | 완료 | 통합 | `brush.sphere`, `BrushSystemTest` | `SphereBrush`, `CylinderBrush`, `BrushCommandExecutor`, `EditorBrushActionDispatcher` |
| BR-02 | 클립보드 브러시 | `/brush clipboard` | 완료 | 통합 | `brush.sweep_clipboard`, `SweepPathTest` | `ClipboardBrush`, `SweepBrush`, `SweepPath`, `BrushCommandExecutor` |
| BR-03 | 매끄럽게·올리기·내리기 | `/brush smooth` `raise` `lower` | 완료 | 통합 | `brush.raise`, `brush.flatten` | `RaiseBrush`, `SmoothBrush`, `FlattenBrush`, `EditorBrushActionDispatcher` |
| BR-04 | 중력 | `/brush gravity` | 완료 | 통합 | `brush.gravity_clipboard_fall`, `GravityBrushTest` | `GravityBrush`, `EditorBrushActionDispatcher` |
| BR-05 | 칠하기·덮어쓰기 | `/brush paint` `/brush set` `/brush apply` | 완료 | 통합 | `brush.paint`, `brush.replace_mask` | `PaintBrush`, `BrushApplyExecutor`, `BrushCommandExecutor`, `EditorBrushActionDispatcher` |
| BR-06 | 숲·흩뿌리기 | `/brush forest`, FAWE `scatter` | 완료 | 통합 | `brush.feature_forest`, `brush.scatter` | `FeatureBrush`, `ScatterBrush`, `ProceduralBrushHandler`, `EditorBrushActionDispatcher` |
| BR-07 | 몹 지우기·불 끄기 | `/brush butcher` `/brush extinguish` | 완료 | 통합 | `util.extinguish` | `ExtinguishBrush`, `RemoveMobsBrush`, `UtilSubcommandExecutors` |
| BR-08 | 스플라인·현수선·표면 스플라인 | FAWE `spline` `catenary` `surfacespline` | 완료 | 통합 | `brush.spline_joins_shapes`, `brush.catenary_hangs`, `SplineBrushTest`, `CatenaryBrushTest`, `SurfaceSplineBrushTest` | `SplineBrush`, `CatenaryBrush`, `SurfaceSplineBrush`, `BrushBindingHelpers` |
| BR-09 | 높이맵·이미지 | FAWE `heightmap` `image` | 완료 | 통합 | `gen.heightmap_image_and_brush`, `brush.image_paints_ground`, `HeightmapBrushTest`, `ImageBrushTest` | `HeightmapBrush`, `ImageBrush`, `Heightmaps`, `BrushBindingHelpers` |
| BR-10 | 깨뜨리기·녹이기·거칠게·틈 메우기 | FAWE `shatter`, Axiom 조각 브러시 | 완료 | 통합 | `brush.shatter_cracks`, `brush.melt_rounds_cube`, `brush.roughen_remove_add`, `brush.fillgaps_fills_inside_corner`, `ShatterBrushTest`, `MorphBrushTest` | `ShatterBrush`, `MorphBrush`, `MeltBrush`, `RoughenBrush` |
| BR-11 | 브러시 크기·마스크·변환·저장 | `/size` `/mask` `/material`, FAWE `/transform` | 완료 | 통합 | `brush.scroll_size`, `brush.transform_and_smask`, `brush.save_load`, `BrushTransformTest` | `BrushBindingHelpers`, `BrushTransform`, `BrushRecipes`, `BrushCommandExecutor` |
| BR-12 | 손으로 그리기·이음 메우기 | Axiom 자유 그리기 | 완료 | 통합 | `brush.freehand_draw_joins`, `brush.weld_holes`, `brush.blend_seam` | `DrawBrush`, `WeldBrush`, `BlendBrush`, `EditorBrushActionDispatcher` |

## 9. 도구·슈퍼곡괭이

| ID | 기능 | 기준 제품 | 구현 | 검증 | 증거 | 관련 코드 |
|----|------|-----------|------|------|------|----------|
| TL-01 | 나무·나무 지우기 도구 | `/tool tree` `/tool deltree` | 완료 | 통합 | `tool.tree`, `tool.deltree_click` | `ToolActionExecutors`, `ToolEventHandler`, `ToolCommands` |
| TL-02 | 원거리 막대·원거리 놓기 | `/tool farwand` `/tool longrangebuild` | 완료 | 통합 | `tool.lrbuild_far_right`, `tool.lrbuild_far_left` | `LongRangeClickHandler`, `ToolActionExecutors`, `WandEventHandler`, `ToolTrace` |
| TL-03 | 상태 순환·정보·대체 | `/tool cycler` `/tool info` `/tool repl` | 완료 | 통합 | `tool.cycler_click`, `tool.repl_pick_and_place` | `ToolActionExecutors`, `ToolEventHandler`, `ToolCommands` |
| TL-04 | 쌓기 도구 | `/tool stacker` | 완료 | 통합 | `tool.stacker` | `ToolActionExecutors`, `ToolEventHandler` |
| TL-05 | 채우기 도구 | `/tool floodfill` (`/bp tool bind flood`) | 완료 | 단위 | `ChunkAndToolCommandsTest` | `ToolActionExecutors`, `ToolCommands`, `ToolEventHandler` |
| TL-06 | 슈퍼곡괭이 | `//sp single/area/recursive` | 완료 | 통합 | `tool.superpickaxe_area` | `ToolActionExecutors`, `ToolCommands`, `ToolEventHandler` |
| TL-07 | 도구 범위·추적 마스크 | `/range` `/tracemask` | 완료 | 통합 | `tool.range_tracemask` | `ToolTrace`, `ToolCommands` |

## 10. 이동·유틸리티

| ID | 기능 | 기준 제품 | 구현 | 검증 | 증거 | 관련 코드 |
|----|------|-----------|------|------|------|----------|
| UT-01 | 위·아래 층·천장·통과·점프 | `/ascend` `/descend` `/ceil` `/thru` `/jumpto` `/up` `/unstuck` | 완료 | 통합 | `tool.compass_far_jump` | `NavCommandExecutor`, `NavVerticalHandler`, `NavThruHandler`, `CompassService` |
| UT-02 | 물 빼기·용암/물 고치기 | `//drain` `//fixlava` `//fixwater` | 완료 | 통합 | `util.drain` | `UtilEditEngine`, `UtilCommandExecutor`, `UtilCommands` |
| UT-03 | 위·아래·근처 지우기 | `//removeabove` `//removebelow` `//removenear` | 완료 | 통합 | `util.removeabove` | `UtilEditEngine`, `UtilCommandExecutor`, `UtilCommands` |
| UT-04 | 근처 바꾸기 | `//replacenear` | 완료 | 통합 | `util.replacenear` | `UtilEditEngine`, `UtilCommandExecutor`, `UtilCommands` |
| UT-05 | 눈·녹이기·풀 | `//snow` `//thaw` `//green` | 완료 | 단위 | `SelectionAndEnvCommandsTest`, `ChunkAndToolCommandsTest` | `SnowSelectionCommand`, `ThawSelectionCommand`, `GreenSelectionCommand`, `EditCommandExecutors` |
| UT-06 | 몹·엔티티 지우기 | `/butcher` `/remove` | 완료 | 통합 | `entities.panel_ops`, `entities.remove_undo` | `UtilEntityCleanupHandler`, `EditorEntityActionHandler`, `EntityHistory`, `UtilCommandExecutor` |
| UT-07 | 계산기 | `//calc` | 완료 | 단위 | `SelectionAndEnvCommandsTest`, `ChunkAndToolCommandsTest` | `ExpressionEvaluator`, `UtilCommandExecutor` |
| UT-08 | 바이옴 목록·정보·설정 | `world biome list` `world biome info` `edit biome set` | 완료 | 통합 | `tool.biome` | `UtilBiomeHandler`, `EditCommands`, `GenExecutionHelper`, `BiomeEdits` |
| UT-09 | 청크 정보 | `/chunkinfo` `/listchunks` | 완료 | 단위 | `ChunkAndToolCommandsTest` | `SelChunkOperationsHandler`, `SelTransformHandler`, `SelCommands` |
| UT-10 | 아이템 찾기 | `/searchitem` (`/bp system searchitem`) | 완료 | 단위 | `ChunkAndToolCommandsTest` | `UtilSearchItemHandler`, `UtilCommands` |

## 11. 지형

| ID | 기능 | 기준 제품 | 구현 | 검증 | 증거 | 관련 코드 |
|----|------|-----------|------|------|------|----------|
| TER-01 | 지형 브러시(terrain 모듈) | (BP) core 브러시 레지스트리에 등록(전용 명령 없음) | 완료 | 단위 | `TerrainBrushesTest` | `terrain/logic/src/main/java/dev/buildpali/terrain/logic/brush`, `TerrainCommands`, `BuildPaliTerrainExtension` |
| TER-02 | 절차적 지형 생성 | (BP) `/bp generate terrain` | 완료 | 단위 | `TerrainGenerationNoiseTest` | `TerrainCommands`, `PerlinNoise`, `SimplexNoise`, `InverseNoiseEstimator` |
| TER-03 | 광석 생성 | FAWE `//ore` `//ores` | 완료 | 통합 | `gen.ores_in_stone` | `OresSelectionCommand`, `OreSelectionCommand`, `EditCommands` |

TER-02: `TerrainCommands`가 `<type> [radius] [seed]` 인자를 받아 `PerlinNoise`/`SimplexNoise`로 지형을 생성하며, `TerrainGenerationNoiseTest`가 노이즈 결정성·범위와 `InverseNoiseEstimator`를 검증합니다.

## 12. 스크립트·별칭

| ID | 기능 | 기준 제품 | 구현 | 검증 | 증거 | 관련 코드 |
|----|------|-----------|------|------|------|----------|
| SC-02 | 별칭·매크로 | FAWE `/alias`(BP 확장) | 완료 | 단위 | `AliasArgsTest`, `CommandAliasRegistryTest`, `MacroStorageTest` | `CommandAliasRegistry`, `AliasArgs`, `MacroStorage`, `AliasCommands` |
| SC-03 | 명령 인자 검사·자동 완성(옵션 칸은 명령이 선언한 이름과 종류만 받고, 탭 완성도 그 선언을 따름) | (BP) | 완료 | 단위 | `CommandOptionsTest`, `OptionsSiblingOrderingTest` | `CommandOptions`, `OptionsArgument` |

SC-03의 옵션 검사와 탭 완성은 `CommandOptionsTest`와 `OptionsSiblingOrderingTest`로 검증됩니다. MCP가 읽는 명령 설명(`CommandSpec`)의 계약은 `CommandModelContractTest`가 봅니다.

## 13. Axiom형 GUI

| ID | 기능 | 기준 제품 | 구현 | 검증 | 증거 | 관련 코드 |
|----|------|-----------|------|------|------|----------|
| GUI-01 | 기즈모 이동 | Axiom Gizmo (Move) | 완료 | 통합 | `gizmo.drag_move_negative`, `mouse.arrow_moves` | `SelectionGrabDragController`, `SelectionGrabHandler`, `EditorOpActionDispatcher`, `MoveSelectionCommand` |
| GUI-02 | 기즈모 회전·뒤집기 | Axiom Gizmo (Rotate/Flip) | 완료 | 통합 | `gizmo.ring_rotate`, `gizmo.rotate_inplace`, `gizmo.flip_inplace` | `ClipboardEngine`, `SelectionGrabDragController`, `SelectionGrabHandler`, `EditorOpActionDispatcher` |
| GUI-03 | 면 밀어내기·깎기 | Axiom Extrude | 완료 | 통합 | `gizmo.extrude_out`, `gizmo.extrude_carve`, `mouse.face_extrudes` | `ClipboardEngine`, `SelectionGrabDragController`, `EditorOpActionDispatcher` |
| GUI-04 | 상자 선택 끌기 | Axiom Box Select | 완료 | 통합 | `mouse.box_select_drag`, `mouse.box_face_resize` | `ViewportMouseInteractionHandler`, `ShapedBoxSelect`, `SelectionGrabHandler` |
| GUI-05 | 편집 카메라 | Axiom Editor Camera | 완료 | 통합 | `camera.editor_cam_moves_view`, `camera.chunks_follow_camera`, `FirstPersonBuilderModeTest` | `EditorCameraManager`, `CameraChunkSync`, `EditorCameraChunks`, `FirstPersonToolMode` |
| GUI-06 | 저장한 시점 | Axiom Views | 완료 | 통합 | `views.saved_view_round_trip`, `SavedViewStoreTest` | `SavedViewStore`, `EditorCameraManager` |
| GUI-07 | 조각 모드·클릭 바꾸기 | Axiom Sculpt / Replace | 완료 | 통합 | `tools.sculpt_mode`, `tools.sculpt_keeps_states`, `tools.click_replace` | `SculptModeHandler`, `ServerSculptHandler`, `ClickInteractionHandler` |
| GUI-08 | 대칭 | Axiom Symmetry | 완료 | 통합 | `tool.symmetry_mirrors_shape`, `tool.symmetry_rotate4`, `tool.symmetry_slices`, `tool.symmetry_panel`, `SymmetryStateTest` | `SymmetryState`, `EditorOpActionDispatcher` |
| GUI-09 | 경로 도구 | Axiom Path Tool | 완료 | 통합 | `tool.path_curve`, `row.path`, `row.path_flat` | `PathLineBuilder`, `CurveCommandHandler`, `CurveGenerator`, `GuiEditorPackets` |
| GUI-10 | 글자 도구 | Axiom Text Tool | 완료 | 통합 | `tool.text_places_letters`, `ui.text_tool` | `BlockText`, `EditorBrushActionDispatcher`, `TextToolLogic`, `ActiveToolExecutionHandler` |
| GUI-11 | 바이옴 칠하기 | Axiom Biome Painting | 완료 | 통합 | `tool.biome_paint_undo`, `biome.panel_picks_biome`, `BiomeAutocompleteTest` | `BiomeEdits`, `ShapeBiomeGhostHelper`, `BiomeAutocomplete` |
| GUI-12 | 월드 속성(시간·게임 규칙) | Axiom World Properties | 완료 | 통합 | `world.properties_panel`, `world.time_field`, `world.block_rules`, `world.all_rules_covered` | `EditorOpActionDispatcher`, `WorldRuleStore` |
| GUI-13 | 능력(손 닿는 거리·노클립·강제 놓기 등) | Axiom Capabilities | 완료 | 통합 | `capabilities.reach_replace_angel_tinker`, `capabilities.no_clip`, `capabilities.force_place`, `capabilities.phantom`, `capabilities.no_updates`, `capabilities.bulldozer_fastplace` | `Capabilities`, `CapabilityState`, `CapabilityClient`, `EditorOpActionDispatcher` |
| GUI-14 | 단면 보기 | Axiom Slice | 완료 | 통합 | `world.slice_rules`, `SliceLayoutTest` | `SliceLayout`, `WorldSliceCanvas` |
| GUI-15 | 디스플레이 엔티티 | Axiom Display Entity | 완료 | 통합 | `display.place_remove_undo`, `display.rotate_selection`, `gizmo.entity_editor_sync`, `entities.display_gizmo_transform`, `entities.workspace_places_and_picks`, `EntityGizmoMathTest`, `DisplayPoseTest` | `DisplayEdits`, `DisplayPose`, `EntityGizmoController`, `EntityGizmoMath`, `ImGuiEntityPanels`, `EditorOpActionDispatcher` |
| GUI-16 | NBT 편집기 | Axiom NBT 편집 | 완료 | 통합 | `nbt.editor_roundtrip`, `ItemPropertyValidatorTest` | `NbtEdit`, `ItemPropertiesPanel`, `ItemPropertyValidator`, `NbtViewStore` |
| GUI-17 | 메모(주석) | Axiom Annotations | 완료 | 통합 | `annotations.pin_and_draw` | `AnnotationStore`, `AnnotationRenderer` |
| GUI-18 | 블록 팔레트·스포이트 | Axiom Block Palette | 완료 | 통합 | `palette.pick_block`, `mouse.eyedropper_and_click_replace`, `ui.palette_hub`, `BlockPatternModelShareTest` | `BlockPatternModel`, `BlockCatalogRegistry`, `BlockEyedropper`, `ClickInteractionHandler` |
| GUI-19 | 핫바 기록 | Axiom Hotbar History | 완료 | 통합 | `creative.hotbar_history`, `BlockHistoryManagerTest` | `BlockHistoryManager` |
| GUI-20 | 단축키 | Axiom 단축키 | 완료 | 통합 | `keys.ctrl_c_ctrl_v`, `keys.r_rotates_clipboard`, `BuildPaliKeybindingManagerTest` | `BuildPaliKeybindingManager`, `EditorKeyActions` |
| GUI-21 | 도킹 창·패널·화면 크기 대응 | Axiom 에디터 UI | 완료 | 통합 | `ui.every_panel_and_modal_opens`, `ui.window_stack_and_escape`, `ui.permission_lock_gate`, `ui.tutorial_parts_and_callout`, `ui.responsive_and_viewport_bar`, `DockLayoutStoreTest`, `DockZoneManagerTest`, `ResponsiveLayoutMathTest`, `ImGuiLayoutStateTest`, `ImGuiWindowManagerTest`, `EditorScreenIdTest`, `ClientPermissionStoreTest`, `EditorTutorialManagerTest`, `BasicMaskChipCodecTest`, `ActivitySidebarLayoutCalculatorTest`, `RightActivityTest`, `EditorGuiScaleTest`, `FocusManagerTest` | `ImGuiLayoutState`, `ImGuiWindowManager`, `DockLayoutStore`, `ClientPermissionStore` |
| GUI-22 | 작업 모니터·설정 | (BP) | 완료 | 통합 | `jobs.monitor_live`, `settings.pages_apply`, `ToastQueueTest`, `ToastNotificationManagerTest`, `EditorStyleTest`, `AiProjectManagerTest` | `JobListStore`, `PlayerJobControlManager`, `EditorConfigPersistenceManager`, `ToastNotificationManager` |

GUI 영역의 기준 목록은 Axiom 공개 기능 설명에서 뽑은 것이고, 하네스 케이스가 있는 기능을 먼저 적었습니다. 하네스 케이스가 없는 Axiom 기능을 빠뜨렸을 수 있습니다(AUDITS의 "보지 않은 것").

## 14. AI (`/bp ai`, 현재)

| ID | 기능 | 기준 제품 | 구현 | 검증 | 증거 | 관련 코드 |
|----|------|-----------|------|------|------|----------|
| AI-01 | 계획·승인·거절·되돌리기 | (BP) `/bp ai plan/approve/reject/undo` | 완료 | 단위 | `ModuleCommandsTreeTest`, `AgentToolLoopTest` | `AiPlanHandler`, `PlanState`, `AgentToolLoop`, `AiCommands` |
| AI-02 | 로컬·원격 모델 설정과 키 저장 | (BP) `/bp ai configuration`, 설정 화면 | 완료 | 통합 | `settings.ai_provider_key`, `gen.ai_llm_watchtower` | `AiConfig`, `AiConfigLoader`, `AiConfigHandler`, `EditorBackendSyncManager` |
| AI-03 | 건축 평가기(편향 완화) | (BP) `/bp ai evaluate` | 완료 | 단위 | `AntiBiasBuildEvaluatorTest`, `AestheticEvaluatorTest` | `AntiBiasBuildEvaluator`, `AestheticEvaluator`, `BuildEvaluationHandler` |
| AI-04 | 구조 무결성 검사 | (BP) | 완료 | 단위 | `StructuralIntegrityValidatorTest`, `McpPelicanBenchmarkTest` | `StructuralIntegrityValidator`, `McpStructureIntegrityValidator` |
| AI-05 | 피드백·학습 | (BP) `/bp ai feedback` | 일부 | 단위 | `FeedbackLoopTest` | `FeedbackAnalyzer`, `RealtimeRetrainingEngine` |
| AI-06 | AI가 실행한 명령의 완료와 실패를 편집 ID로 판정(편집이 끝나야 다음 명령, 작업 안의 거절·취소·시간 초과는 실패) | (BP) `/bp ai` 자동 실행 | 완료 | 단위·하네스 | `EditWatchTest`, `HistoryAwareBatchQueueEditEventsTest`, `ai.runner_reports_failures` | `EditWatch`, `EditEvents`, `AiCommandRunner`, `HistoryAwareBatchQueue`, `ShapeProgressCoordinator` |
| AI-07 | AI 명령의 위치 기준(`@offset`)은 `at` 옵션을 선언한 명령에만 `at=`을 붙이고(명령이 `at=`을 직접 썼으면 그 값을 그대로 둠), 나머지(`clipboard`, `history`, `selection` 등)는 쓴 그대로 실행 | (BP) `/bp ai` 자동 실행 | 완료 | 단위 | `AiSpatialAnchorHelperTest` | `AiSpatialAnchorHelper`, `OptionsArgument`, `AiCommandRunner`, `AiContextSupport` |
| AI-08 | 골든 세트를 모델 답의 실제 실행 결과로 채점(사례의 맥락대로 월드를 꾸미고 모든 명령이 성공하면 통과, `-PgoldenReplies`) | (BP) | 완료 | 하네스 | `ai.golden_runs` | `GoldenRunCases`, `AiCommandRunner`, `GoldenBaselineRunner` |
| AI-09 | AI 요청과 명령이 실패한 까닭(서버에 닿지 않음, 시간 초과, API 키 거절, 사용 한도, 잘못된 명령)과 진행 표시를 게임 언어로 알림. AI 서버가 보낸 글은 그대로 덧붙임 | (BP) `/bp ai` | 완료 | 단위 | `AiErrorTextTest` | `AiErrorText`, `AiServerException`, `AiTextSupport` |

AI-05: `FeedbackAnalyzer`, `RealtimeRetrainingEngine`의 분석·프로필 갱신·검증 임계값 흐름은 `FeedbackLoopTest`로 단위 검증했습니다(2026-11-19). 실제 모델 가중치 파인튜닝은 ROADMAP 8번입니다.

## 15. AI 도구 서버 (MCP)

기준은 [MCP 서버 설계](../guides/ai/MCP_SERVER_DESIGN.md)의 "도구 (v1 초안)" 표입니다. 순수 Java 8 `ai:logic` 어댑터(`McpToolServer`, `McpHttpServer`, `McpSchemaGenerator`, `McpStructureIntegrityValidator`)와 `ai:mod-fabric-1_21_1` 런타임 배선(`FabricMcpService`, `FabricMcpGhostBridge`)이 구현되어 단위·스키마 계약·골든 벤치마크 및 인게임 하네스로 검증되었습니다.

| ID | 기능 | 기준 제품 | 구현 | 검증 | 증거 | 관련 코드 |
|----|------|-----------|------|------|------|----------|
| MCP-01 | 선택 읽기·쓰기 | `selection.get` / `selection.set` | 완료 | 단위 | `McpToolServerTest`, `McpSchemaContractTest`, `FabricMcpServiceTest` | `McpToolServer`, `McpWorldAccess`, `FabricMcpWorldAccess` |
| MCP-02 | 영역 요약 읽기 | `region.read` | 완료 | 단위 | `McpToolServerTest`, `McpSchemaContractTest`, `McpGoldenEvaluationTest` | `McpToolServer`, `McpWorldAccess`, `FabricMcpWorldAccess` |
| MCP-03 | 영역 분석 | `region.inspect` | 완료 | 단위 | `McpToolServerTest`, `McpSchemaContractTest` | `McpToolServer`, `McpWorldAccess` |
| MCP-04 | 편집 제안·미리보기 | `edit.propose` | 완료 | 단위 | `McpToolServerTest`, `McpSchemaContractTest`, `FabricMcpServiceTest`, `McpPelicanBenchmarkTest` | `McpToolServer`, `McpProposalStore`, `McpStructureIntegrityValidator`, `FabricMcpGhostBridge` |
| MCP-05 | 승인된 제안 적용·버리기 | `edit.apply` / `edit.discard` | 완료 | 단위 | `McpToolServerTest`, `McpSchemaContractTest`, `FabricMcpServiceTest`, `McpGoldenEvaluationTest` | `McpToolServer`, `McpProposalStore`, `FabricMcpService` |
| MCP-06 | 클립보드 | `clipboard.copy` / `clipboard.paste` | 완료 | 단위 | `McpToolServerTest`, `McpSchemaContractTest` | `McpToolServer`, `FabricMcpCoreServices` |
| MCP-07 | 히스토리(프로그램마다 따로) | `history.list` / `history.undo` | 완료 | 단위 | `McpToolServerTest`, `McpSchemaContractTest`, `McpGoldenEvaluationTest` | `McpToolServer`, `McpCallerContext`, `FabricMcpCoreServices` |
| MCP-08 | 명령 목록·실행(명세에서 스키마 생성). `/bp` 명령의 `command.run`은 `command.list`가 적은 인자 순서대로 명령 줄을 만들어 부른 사람으로 게임의 명령 해석기에 넘기므로, 채팅에 친 것과 같은 타입·범위·권한 노드 검사를 거친다. 빠진 필수 인자·없는 인자 이름은 게임에 닿기 전에 거절 | `command.list` / `command.run` | 완료 | 단위 | `McpToolServerTest`, `McpSchemaContractTest` | `McpToolServer`, `FabricMcpCommandRunner`, `McpSchemaGenerator`, `FabricMcpCoreServices` |
| MCP-09 | 구조 결과와 편집 ID(반환값 0 이하는 실패, 되돌리기는 되돌린 편집 ID를 가리킴, 기록에도 같은 결과) | (BP) 모든 도구 결과의 `result` | 완료 | 단위 | `McpToolServerTest`, `HistoryAwareBatchQueueEditEventsTest` | `McpToolServer`, `EditIds`, `HistoryService`, `McpTraceRecorder` |
| MCP-10 | 실행 전 명령·계획 검사(`command.validate`: 월드를 바꾸지 않고 `/bp` 줄과 `$var`/`$calc` 계획을 해석해 오류 위치·허용 토큰·고친 예시를 돌려주며 `AiCommandRunner`도 같은 검사 후 실행) | `command.validate` | 완료 | 단위 | `CommandValidationTest`, `FormReaderValidationTest`, `McpToolServerTest`, `McpSchemaContractTest` | `CommandValidation`, `ValueTemplate`, `FormReader`, `McpToolServer`, `FabricMcpCommandRunner`, `AiCommandRunner` |

`ai:logic`의 8개 도구 그룹, `127.0.0.1` Streamable HTTP·프로그램별 열쇠와 단계, 제안/승인 게이트, 사전 3D-SVG 구조 무결성 피드백(`McpStructureIntegrityValidator`), 프로그램마다 따로 두는 히스토리, 고정 스키마(`v1`), Fabric 서버 부트스트랩(`/bp ai mcp`) 및 고스트 블록 미리보기(`FabricMcpGhostBridge`)가 단위·통합 테스트되었습니다.

## 비기능 요구

| ID | 요구 | 구현 | 검증 | 증거 | 관련 코드 |
|----|------|------|------|------|----------|
| NF-01 | 권한 노드(서버 권한 체계와 같은 규칙) | 완료 | 단위 | `PermissionMapperTest` | `PermissionMapper`, `PermissionService`, `PermissionSyncService` |
| NF-02 | 작업량 한도와 확인 | 완료 | 통합 | `util.confirm_over_limit`, `util.timeout_stops_generate` | `ServerPreflightManager`, `EditLimits`, `UtilSubcommandExecutors`, `ShapeCommandExecutor` |
| NF-03 | 모든 편집을 되돌릴 수 있음 | 완료 | 통합 | `history.undo_big_chunk_edit`, `edit.section_fill_undo` | `HistoryServiceImpl`, `HistoryAwareBatchQueue`, `ChangeSetImpl` |
| NF-04 | 서버 전체 작업 대기열(한 사람이 서버를 막지 않음) | 완료 | 통합 | `edit.jobs_apply_in_order`, `edit.bad_biome_frees_slot` | `PlayerWorkQueue`, `JobFootprint`, `JobEta` |
| NF-05 | 무거운 계산은 서버 스레드 밖에서 | 완료 | 통합 | `gen.maze_preview_off_thread`, `gen.maze_big_server_ticks` | `ShapeCommandExecutor`, `AsyncEditSession`, `FabricScheduler` |
| NF-06 | 편집 속도(WorldEdit·FAWE 비교 측정) | 완료 | 수동 | `BenchmarkHarnessTest`(benchmark 태그, CI 밖) | `BatchQueueImpl`, `BulkBlockWriter`, `EditSessionSectionFlusher` |
| NF-07 | 빛 계산이 바닐라와 같음 | 완료 | 통합 | `light.fast_matches_vanilla`, `light.sphere_matches_vanilla`, `SectionLightAndNotifyTest`, `StarlightChunkRelighterTest`, `VanillaBulkRelighterTest`, `LightPortionsTest` | `DeferredLighting`, `SectionLightPlan`, `VanillaBulkRelighter`, `LightPortions`, `StarlightChunkRelighter`, `StarlightLightWriter`, `BulkBlockWriter` |
| NF-08 | 번역 키 누락 없음(영어·한국어) | 완료 | 단위 | `BuildPaliI18nTest`, `GuiLangKeysTest`, `InputExceptionKeysTest` | `core/mod-fabric-1_21_1/src/main/resources/assets/buildpali-core/lang`, `gui/mod-fabric-1_21_1/src/main/resources/assets/buildpali/lang`, `LocalizationService`, `GuiText` |
| NF-09 | AI 키 저장과 로컬 모델 우선 | 일부 | 통합 | `settings.ai_provider_key` | `AiConfig`, `AiConfigLoader`, `AiService` |
| NF-10 | AI 편집 승인·권한·기록(MCP 보안 경계) | 완료 | 단위 | `McpToolServerTest`, `McpSchemaContractTest`, `FabricMcpServiceTest`, `McpGoldenEvaluationTest` | `McpToolServer`, `AccessKeys`, `AccessLevel`, `McpCallerContext`, `FabricMcpService` |
| NF-11 | 외부 모드 호환(Sodium, 빛 엔진 등) | 일부 | 수동 | 수동 | `StarlightLightWriter`, `core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/mixin` |

## 범위 밖

일부러 하지 않기로 한 것입니다. 진행도 계산에서 뺍니다.

| 기능 | 기준 제품 | 이유 |
|------|-----------|------|
| 청크 지우기 | `/delchunks` | 되돌릴 수 없는 오프라인 작업 |
| 작업 순서 바꾸기·감시견 | `//reorder`, `//watchdog` | BP 작업 대기열이 대신함 |
| 월드 전환 | `/world` | 서버 하나의 플레이어 월드만 편집 |
| 선택 표시 CUI | `/drawsel`, WorldEdit CUI | BP GUI가 직접 그림 |
| CraftScripts | `/cs` `/.s` 스크립트 실행 | 넣지 않음. 반복 작업은 매크로(`/bp custom macro`)와 별칭이 맡고, 매크로 하나가 여러 명령을 순서대로 묶습니다 |
| FAWE 오프라인 리전 파일 작업 | FAWE anvil | 되돌릴 수 없음 |
| FAWE 기록 가져오기·웹 업로드 | FAWE history import, web download | 웹 서비스 없음 |
| 제작자가 디자인한 건축물 | (BP) 구조 레시피(기둥·아치·나선 계단·성벽) | [제품 원칙](#제품-원칙-정함) 2. 모양은 도형·편집 명령을 조합해 사용자가 정합니다 |
| FAWE 전체 복사 패턴 | `#fullcopy` | 한 칸이 선택 밖까지 바꿔 되돌리기·작업 크기·보호 구역 검사와 맞지 않음. 클립보드 흩뿌리기 브러시가 대신함 |
| 다른 로더·버전 | Forge, 1.21.1 밖 | [ROADMAP](../ROADMAP.md) 9번에서 다룸 |
