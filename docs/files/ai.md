# 파일 지도: ai

> `./gradlew fileMap`이 만든 파일입니다. 손으로 고치지 마세요. 설명의 원본은 각 파일의 머리 설명, package-info.java, FILES.md입니다(AGENTS.md "Docs").

## ai

- `README.md` — 빌드빨리 (BuildPali) AI Module (`:ai`)

## ai/logic

- `README.md` — ai/logic
- `build.gradle.kts` — ai/logic - AI 편집 로직 (Java 8)

## ai/logic/src/main/java/dev/buildpali/ai/logic

Registers the editing services provided by this module.

- `BuildPaliAiExtension.java` — Minimal AI logic extension placeholder.

## ai/logic/src/main/java/dev/buildpali/ai/logic/agent

LLM이 하드코딩 없이 도구를 호출하며 주도적으로 건축을 완수하는 에이전틱 런타임 루프를 제공합니다.

- `AgentToolLoop.java` — 에이전트 도구 반복 실행 루프.
- `MasterSubagentOrchestrator.java` — 7대 객체 표현 계층(L7~L1)에 기반한 마스터-서브에이전트 오케스트레이터.
- `ObjectRepresentationLayer.java` — 7대 객체 표현 계층 (7 Hierarchical Layers of Object Representation).
- `ToolCallParser.java` — LLM 응답 텍스트에서 도구 호출(Tool Call) JSON 블록을 추출하고 파싱하는 유틸리티.

## ai/logic/src/main/java/dev/buildpali/ai/logic/analysis

Analyzes blocks, structural integrity and building style.

- `BlockHierarchyClassifier.java` — Classifies blocks into architectural role, family, and subtype hierarchies.
- `BlockVariantDeriver.java` — 블록 ID 명명 규칙(Minecraft naming convention)만으로 동일 재질의 형태 변형을 유도하는 순수 유틸리티.
- `BuildingStyleAnalyzer.java` — Analyzes architectural styles and suggests block palettes based on material composition.
- `MaterialClassifier.java` — 블록을 재료 타입별로 분류합니다.
- `MaterialTypeRuleEngine.java` — Engine for classifying block identifiers into primary material types.
- `PaletteHarmonyAnalyzer.java` — Analyzes architectural block palettes for color temperature, luminance contrast, visual noise / texture entropy, and detects discordant or clashing blocks.
- `PatternRecognition.java` — Selection 영역의 반복 패턴을 인식합니다.
- `StructuralIntegrityValidator.java` — Evaluates the physical/structural integrity of voxel architecture.
- `SymmetryAnalysis.java` — Selection 영역의 대칭성을 분석합니다.
- `TreeAnalyzer.java` — 원목이 자연적인 나무인지 건축물의 기둥인지 분석하는 유틸리티.
- `TreeNaturalnessScorer.java` — 나무 자연성 점수를 계산하는 전담 모듈.

## ai/logic/src/main/java/dev/buildpali/ai/logic/analysis/aesthetics

Measures a build's visual quality from voxels alone (wall depth, opening ratio and rhythm, and similar) without a target style.

- `AestheticCriteria.java` — 미적 평가 기준 설정.
- `AestheticEvaluator.java` — 복셀 데이터만으로 건축물의 미적 품질을 정량 측정하는 평가기.
- `AestheticMetric.java` — 미적 평가 지표 정의와 기본 허용 구간(band).
- `AestheticReport.java` — 미적 평가 결과: 지표별 측정값/점수, 종합 점수, 개선 지점 목록.

## ai/logic/src/main/java/dev/buildpali/ai/logic/analysis/evaluation

Assesses generated builds against evaluation criteria.

- `AntiBiasBuildEvaluator.java` — 점수 편향(Goodhart's Law) 완화를 위한 건축 평가기.
- `BuildEvaluationRequest.java` — 편향 방지형 건축 평가 입력 모델.
- `BuildEvaluationResult.java` — 건축 평가 결과 모델.
- `EvaluationDimension.java` — 건축 품질 평가의 핵심 축입니다.
- `PlatformBuildScorer.java` — 플랫폼 독립적으로 마인크래프트 빌드의 점수를 계산하기 위한 SPI 인터페이스.
- `PlatformScorerRegistry.java` — 플랫폼 빌드 스코어러 구현체를 등록하고 조회하는 글로벌 레지스트리.
- `ResourcePackColorVarianceDetector.java` — 리소스팩별 블록 색 변동 폭을 계산합니다.

## ai/logic/src/main/java/dev/buildpali/ai/logic/analysis/redstone

Models redstone circuits for offline analysis.

- `RedstoneCircuitAnalyzer.java` — Counts redstone parts in a clipboard or block list and scores how compact the circuit is, with hints to shrink it.
- `RedstoneCircuitProfile.java` — Immutable result of a redstone scan: part counts by kind, size and density, a 0-100 compactness score, and hints.
- `VirtualRedstoneSimulator.java` — Simulates a small redstone circuit tick by tick with vanilla Java rules, to check that a source powers its target.

## ai/logic/src/main/java/dev/buildpali/ai/logic/bridge

외부 클라이언트/에디터 WebSocket 브리지 요청을 구독하고 AI 분석 결과를 응답으로 송신하는 플랫폼 독립 브리지 계층입니다.

- `AiAuditBridgeHandler.java` — AI 감사 리포트 요청(BUILDPALI_AUDIT_REQ)을 구독하고 처리하는 플랫폼 독립적인 브리지 핸들러.

## ai/logic/src/main/java/dev/buildpali/ai/logic/command

Static checks for vanilla Minecraft commands and datapack text before they reach the game.

- `CommandAstValidator.java` — Static AST and version-compatibility validator for Minecraft vanilla commands and datapacks.

## ai/logic/src/main/java/dev/buildpali/ai/logic/design

건축 형상 합성, 평면도 그래프 분할, 구조 자동 수복, 방폭/스폰 방지 조명 배치, 계단실 헤드룸 클리어런스 등 설계·시공 솔버 엔진을 제공합니다.

- `AntiSpawnLightingSolver.java` — Computes optimal, aesthetic interior lighting distribution to strictly prevent hostile mob spawning (guaranteeing block light level >= 1 everywhere on walkable floors in MC 1.18+).
- `FloorplanGraphPartitioner.java` — Procedural Floorplan Graph Partitioner & Room Division Solver.
- `ParametricFormSynthesizer.java` — Universal Atomic Parametric Form Synthesizer.
- `StairwellClearanceEngine.java` — Calculates and carves out stairwell headroom clearance voids (minimum 2.5 ~ 3 blocks) for multi-story buildings, preventing head collisions with upper floor slabs.
- `StructuralAutoRepairEngine.java` — Autonomous self-repair engine that synthesizes structural support pillars, load-bearing corbels, and foundation footings when stability flaws are detected.

## ai/logic/src/main/java/dev/buildpali/ai/logic/execution

Tells when a command the AI ran has finished its edits, and what they were, by edit ID rather than by guessing.

- `EditWatch.java` — Watches one source's edits while a command runs, so the caller knows by edit ID when they are done and how they ended.

## ai/logic/src/main/java/dev/buildpali/ai/logic/feedback

Collects build outcomes and uses them to refine generation.

- `ContinuousFeedbackLoop.java` — 연속 피드백 루프 피드백 수집 → 분석 → 학습 → 개선을 자동으로 반복합니다.
- `FeedbackAnalyzer.java` — 피드백 분석 엔진 사용자 피드백을 분석하여 패턴과 인사이트를 추출합니다.
- `FeedbackCollector.java` — 사용자 피드백 수집 엔진 AI 명령어에 대한 사용자 피드백을 수집하고 관리합니다.
- `FeedbackLearner.java` — 피드백 학습 엔진 사용자 피드백에서 패턴을 추출하고 프롬프트를 자동으로 개선합니다.
- `SentimentAnalyzer.java` — Scores Korean user feedback from -1 to 1 by matching a small positive/negative word list, for the feedback analyzer.
- `UserFeedback.java` — 사용자 피드백 데이터 모델 AI 명령어에 대한 사용자의 평가/의견을 저장합니다.

## ai/logic/src/main/java/dev/buildpali/ai/logic/golden

The "intent → command" golden set: natural-language build requests with the /bp commands that answer them, so the AI's first-try success can be measured the same way before and after the command redesign.

- `GoldenCase.java` — One golden case: a request a builder would type and the command forms that count as answering it on the first try.
- `GoldenScorer.java` — Scores a model's commands against golden cases, so first-try success is one number computed the same way each time.
- `GoldenSet.java` — Loads and validates the golden set file, so a broken case fails at load time instead of silently scoring zero.

## ai/logic/src/main/java/dev/buildpali/ai/logic/interaction

Provides multi-tier interactive world synthesis (pure Redstone Survival vs Command Block Adventure vs Hybrid) and deep version-aware intelligence across Minecraft 1.13 through 1.21.4+ and 1.22+.

- `InteractionTier.java` — Defines the execution tier of interactivity in the Minecraft world.
- `InteractiveContraptionSynthesizer.java` — Procedural synthesizer for interactive Minecraft mechanisms (Redstone Survival, Adventure Command Blocks, Hybrid).
- `VersionLogicMatrix.java` — Version-aware logic matrix providing precise understanding of redstone mechanics and command block syntax across Minecraft versions (1.13 through 1.21.4+ and 1.22+).

## ai/logic/src/main/java/dev/buildpali/ai/logic/mcp

Package dev.buildpali.ai.logic.mcp.

- `EditProposal.java` — Staged edit proposal created by MCP write tools prior to approval and world application.
- `InMemoryMcpWorldAccess.java` — Pure-Java in-memory McpWorldAccess implementation for testing and dry-run staging.
- `McpCallerContext.java` — Per-session caller identity and permission context for MCP tool calls.
- `McpCommandLineRunner.java` — Runs a /bp command line as the MCP caller through the game's own command parser, so a tool call gets the same type, range and permission checks as a typed command; the platform supplies it.
- `McpHttpServer.java` — Local-only Streamable HTTP transport for McpToolServer with bearer token authentication.
- `McpProposalStore.java` — Thread-safe in-memory store for staged MCP EditProposal instances.
- `McpSchemaGenerator.java` — Generates versioned (v1) MCP tool schemas and converts CommandSpec metadata into MCP-compatible JSON Schema definitions.
- `McpServerConfig.java` — Configuration for the BuildPali MCP v1 tool server.
- `McpStdioBridge.java` — Lightweight stdio-to-HTTP JSON-RPC 2.0 bridge so stdio-only MCP clients (Claude Desktop, Cursor, Codex, etc.) can connect to BuildPali's local loopback McpHttpServer.
- `McpStructureIntegrityValidator.java` — Pre-application 3D-SVG structural integrity validator for EditProposal voxel assemblies.
- `McpTokenManager.java` — Loads, generates, and validates the bearer authentication token stored at config/buildpali/mcp-token.
- `McpToolServer.java` — Answers MCP JSON-RPC tool calls from outside AI clients with BuildPali selection, region, edit and history tools.
- `McpTraceDatasetFilter.java` — Classifies sanitized MCP JSONL trace entries into positive (approved), negative (undo / rejected), and neutral/filtered buckets for ROADMAP phase 2 evaluation.
- `McpTraceRecorder.java` — Local opt-in recorder capturing sanitized MCP tool interactions (no PII, server host, or chat logs).
- `McpWorldAccess.java` — World adapter interface used by the MCP tool server in pure-Java logic.

## ai/logic/src/main/java/dev/buildpali/ai/logic/pipeline

Coordinates generation stages and passes build context between them.

- `AbstractBuildModule.java` — 기본 모듈 구현 베이스: 프롬프트 로더 사용, LLM의 직접 명령어 및 도구 호출(Tool Calls)을 파싱하여 실행합니다.
- `BuildContext.java` — 모듈 실행에 필요한 환경 정보.
- `BuildModule.java` — 한 가지 건축 작업(예: 도로 배치, 건물 외벽)을 담당하는 모듈.
- `BuildPipeline.java` — 모듈 시퀀스를 LLM과 함께 실행하는 오케스트레이터.
- `ChatFn.java` — 플랫폼 어댑터가 제공하는 LLM 호출 콜백.
- `ModuleArtifact.java` — 모듈 간 전달되는 산출물(예: RoadNetwork, PlotLayout).
- `ModuleInvocation.java` — 계획에 들어 있는 단일 모듈 호출 항목.
- `ModuleRegistry.java` — 기본 모듈을 보유하는 정적 등록소.
- `ModuleResult.java` — 모듈 실행 결과: 실행할 명령 목록 + 다음 모듈에 넘길 아티팩트 + 메모/주석.
- `PipelinePresets.java` — 시나리오별 모듈 조합.
- `PromptLoader.java` — 모듈 프롬프트 로딩.

## ai/logic/src/main/java/dev/buildpali/ai/logic/pipeline/artifacts

Carries terrain, road and building decisions between pipeline stages.

- `ArchitecturalStyleSpec.java` — Immutable architectural specification artifact that standardizes structural DNA (palette, floor height, window cadence, roof style) across all partitioned sectors to completely eliminate stylistic drift in macro builds.
- `BuildingFootprint.java` — 건물 모듈의 산출: 외곽 풋프린트 + 주재료/부재료/지붕재.
- `PlotLayout.java` — 부지 배치 모듈의 산출: 건물용 plot 직사각형 목록.
- `RoadNetwork.java` — Road graph artifact (nodes and width/material segments) that the road module hands to plot layout and decoration.
- `TerrainProfile.java` — 지형 생성/정지 모듈이 산출하는 지형 프로파일.

## ai/logic/src/main/java/dev/buildpali/ai/logic/pipeline/layout

Divides build sites into plots and road networks.

- `VoronoiLayoutGenerator.java` — 순수 수학적 Voronoi 알고리즘으로 공간 구획 및 도로망 위상 그래프를 생성하는 기하학적 유틸리티.

## ai/logic/src/main/java/dev/buildpali/ai/logic/pipeline/modules

Plans and validates individual stages of a generated settlement.

- `BuildingModule.java` — 건물 본체 구축 모듈.
- `DecorationModule.java` — 장식 및 환경 디테일링 모듈.
- `InteriorModule.java` — Pipeline module that prompts the AI to fit floors, stairs, doors, windows and lighting into a placed building footprint.
- `NatureModule.java` — Pipeline module that prompts the AI for gardens, trees, water and paths around the site; needs no earlier artifact.
- `PlotLayoutModule.java` — 부지 구획 모듈.
- `RedstoneOptimizationModule.java` — Pipeline module that prompts the AI to build compact redstone logic using parts the target Minecraft version offers.
- `RoadModule.java` — 도로망 구축 모듈.
- `TerrainModule.java` — 지형 생성 및 정지 모듈.
- `ValidationModule.java` — 검증 모듈: LLM 호출 없이 누적된 명령 및 물리적 구조 무결성(Structural Integrity)을 검사한다.

## ai/logic/src/main/java/dev/buildpali/ai/logic/pipeline/partition

대형 공간에 대한 계층적 공간 분할 및 구역별 독립 에이전트 파이프라인.

- `PartitionedPipelineRunner.java` — 대형 공간에 대한 계층적 공간 분할 및 구역별 독립 에이전트 파이프라인 러너.
- `SpatialPartitionPlan.java` — 대형 공간 분할 계획(Spatial Partition Plan) 아티팩트.
- `SpatialPartitioner.java` — 대형 공간을 수학적으로 독립된 섹터(SpatialSector) 및 주간선 연결망으로 분할하는 유틸리티.
- `SpatialSector.java` — 대형 정착지/도시 공간 내의 독립적인 구역(District/Sector).

## ai/logic/src/main/java/dev/buildpali/ai/logic/pipeline/schema

Defines build requests and generation results shared between pipeline stages.

- `BuildingGenerationModel.java` — 건축 생성 모델의 메타데이터.
- `BuildingGenerationRequest.java` — 건축 생성 요청 입력.
- `BuildingGenerationResponse.java` — 건축 생성 응답.
- `BuildingGenerationSchema.java` — 현재 모드/월드 컨텍스트를 바탕으로 거대 건축물을 생성하는 모델 계약.

## ai/logic/src/main/java/dev/buildpali/ai/logic/simulation

Replays generated edits in an in-memory world for preview and evaluation.

- `OfflineBlockPlacer.java` — 오프라인 블록 배치 처리
- `OfflineSimulationEngine.java` — 오프라인 시뮬레이션 엔진 실제 게임 없이 AI 명령어의 예상 결과를 시뮬레이션합니다.
- `SimulationMetrics.java` — 오프라인 시뮬레이션 성능 지표 수집
- `VirtualVoxelWorld.java` — 테스트 및 벤치마크 검증용 인메모리 가상 복셀 월드 시뮬레이터.
- `VirtualWorldContext.java` — 오프라인 시뮬레이션용 가상 월드 컨텍스트 실제 게임 없이 AI 명령어 실행 결과를 시뮬레이션합니다.
- `VoxelIsometricSnapshotRenderer.java` — 복셀 세계(VirtualVoxelWorld 또는 블록 맵)를 고해상도 인게임 3D 아이소메트릭 스냅샷 이미지로 렌더링하는 렌더러.

## ai/logic/src/main/java/dev/buildpali/ai/logic/strategy

Adapts build strategies using outcomes and performance signals.

- `AiOutcomeEvent.java` — Immutable event describing one AI generation outcome.
- `AiPerformanceAnomalyDetector.java` — Detects performance anomalies between a baseline snapshot and a current snapshot.
- `AiStrategyCircuitBreaker.java` — Per-strategy circuit breaker used to isolate repeated failures.
- `AiStrategyLearningOrchestrator.java` — Phase 10 orchestrator: online learning loop over strategy outcomes.
- `PolicyBanditOptimizer.java` — Epsilon-greedy bandit optimizer used to choose a prompt/model strategy.
- `PredictiveAnalyzer.java` — 예측 분석기 마르코프 체인과 패턴 매칭을 이용한 다음 사용자 행동 예측
- `RealtimeRetrainingEngine.java` — 실시간 재학습 엔진 사용자 피드백을 5초 이내에 반영하여 즉시 개선합니다.
- `UserProfile.java` — 사용자 프로필 플레이어의 선호도, 패턴, 성향을 저장합니다.
- `UserProfileLearner.java` — 사용자 프로필 학습기 사용자 패턴을 학습하고 맞춤 제안을 생성합니다.

## ai/logic/src/main/java/dev/buildpali/ai/logic/synthesis

Transforms build requirements into ordered construction steps.

- `BridgeLayer.java` — Optional-mod bridge for synthesis: tracks which economy/quest mods exist and emits their commands, or logs a skip.
- `DataLayer.java` — Turns a data schema into /bp db and /bp registry commands and gives each spatial element a stable id in a world registry.
- `LogicLayer.java` — Turns a state-machine schema into /bp logic commands, binding each trigger to an absolute position from the spatial anchor.
- `SpatialLayer.java` — Turns a spatial schema into build commands: one base cuboid at the anchor, then one block set per element.
- `SynthesisContext.java` — Where and in what world a synthesis runs: anchor position, ground level, biome, and the optional-mod bridge.
- `SynthesisEngine.java` — Turns a prompt into a system schema offline, validates it, and emits spatial, logic, data and mod commands in one pass.
- `SynthesisException.java` — Thrown when synthesis cannot go on: a schema fails design-first validation or a required mod has no isolation policy.
- `SynthesisResult.java` — Outcome of one synthesis: commands, schema JSON, logs, world registry, missing fields, and whether mods were isolated.

## ai/logic/src/main/java/dev/buildpali/ai/logic/synthesis/schema

Describes the data, logic and geometry required for a generated build.

- `DataSchema.java` — Data part of a synthesized system: registry namespace, variables to store, and database tables to create.
- `LogicSchema.java` — State-machine part of a synthesized system: states, initial state, transitions, and position-bound triggers.
- `ModSchema.java` — Mod part of a synthesized system: required mods and, per mod, what to do when it is missing (for example ISOLATE).
- `SpatialSchema.java` — Spatial part of a synthesized system: base size and material at an anchor, plus named elements at relative positions.
- `SystemSchema.java` — Root of a synthesized system that joins its spatial, logic, data and mod parts and converts to and from JSON.

## ai/logic/src/main/java/dev/buildpali/ai/logic/tools

하드코딩 0을 실현하기 위해 LLM에게 제공되는 자율 에이전트 도구(Agent Tools) 세트를 정의합니다.

- `AgentTool.java` — LLM이 자율적으로 환경을 인지하고 조작하기 위해 호출하는 도구(Tool / Function) 인터페이스.
- `AnalyzePaletteHarmonyTool.java` — Agent tool to analyze block palette harmony, color temperature, luminance contrast, and texture noise.
- `BuildShapeTool.java` — 피라미드, 원기둥, 돔, 구 등 기하학적 3차원 형상을 생성하는 조형 도구.
- `CalculateStairwellVoidTool.java` — Agent tool to construct staircases with guaranteed headroom clearance void.
- `CloneObjectTool.java` — 선택된 월드 오브젝트를 지정한 위치나 오프셋으로 복제(Clone) 배치하는 도구.
- `EvaluateAestheticsTool.java` — 현재까지 생성된 건축물의 복셀 배치를 정량 측정해 미적 점수와 개선 지점을 반환하는 평가 도구.
- `FillCuboidTool.java` — 지정된 3차원 바운딩 박스를 특정 블록으로 채우거나 속을 비우는 프리미티브 건축 도구.
- `FocusObjectTool.java` — 특정 월드 오브젝트를 타겟팅하여 현재 작업 컨텍스트(BBox/피벗)로 바인딩하는 도구.
- `GenerateGradientTool.java` — 두 블록 사이의 Oklab 색상 및 표면 질감 연속성을 최적화한 자연스러운 블록 그라디언트 사다리를 산출하는 도구.
- `PaintSurfaceTool.java` — 지형의 지질 표면 도색 규칙(Strata Rules)을 LLM이 직접 정의하는 도구.
- `PartitionFloorplanGraphTool.java` — Agent tool to partition hollow building envelopes into interconnected multi-room floorplans.
- `PlaceBlocksTool.java` — 개별 위치에 특정 디테일 블록들을 배치하는 정밀 배치 도구.
- `PlaceOpeningTool.java` — 의미론적 외벽 개구부(문, 창문, 아치) 배치 도구.
- `QueryEnvironmentTool.java` — 현재 마인크래프트 실행 환경(게임 버전, 바이옴, 활성화된 모드 목록)을 실시간으로 역조사하는 도구.
- `QueryHeightmapTool.java` — 지정된 영역의 3D 지형 높이 및 경사도를 조회하는 도구.
- `RepairStructuralIntegrityTool.java` — Agent tool for inspecting structural flaws (floating blocks, excessive cantilevers >5 blocks) and autonomously generating load-bearing pillars, corbels, and foundation footings.
- `ScanWorldObjectsTool.java` — 주변 월드의 복셀 클러스터를 3D 물리/의미론적 오브젝트로 스캔 및 인지하는 도구 (L5 객체 엔티티 계층).
- `SculptTerrainTool.java` — 0지형(평지/공허)에 LLM이 원하는 수학적 파라미터로 맞춤형 대지(산, 분지, 해안 절벽, 협곡)를 빚어내는 도구.
- `SearchBlocksTool.java` — 런타임 게임 레지스트리(Registries.BLOCK)에서 블록 ID를 실시간으로 검색하는 도구.
- `SimulateRedstoneCircuitTool.java` — Agent tool for simulating redstone circuit timing delays, repeater cascades, and T-flip-flop activations before committing to world construction.
- `SolveLightingDistributionTool.java` — Agent tool to solve optimal, aesthetic interior lighting distribution guaranteeing >= 1 light level across walkable floors to prevent mob spawning.
- `SynthesizeParametricFormTool.java` — Universal Atomic Primitive Tool to synthesize continuous mathematical 3D parametric forms, curves, and surfaces.
- `ToolContext.java` — 도구가 실행되는 런타임 환경 컨텍스트.
- `ToolExecutionResult.java` — 도구 실행 결과 객체.
- `ToolRegistry.java` — BuildPali 에이전트 도구 레지스트리.
- `TransformObjectTool.java` — 선택된 월드 오브젝트의 변형(이동, 회전, 뒤집기)을 수행하는 도구.

## ai/logic/src/main/java/dev/buildpali/ai/logic/tools/support

AgentTool 구현체들이 누적 실행 컨텍스트와 가상 복셀 월드를 조회·추론할 때 사용하는 공용 지원 유틸리티를 제공합니다.

- `BuildContextInspector.java` — 도구 실행 컨텍스트에 누적된 실제 빌드 명령을 시뮬레이션하여 재질·경계를 추론하는 헬퍼.

## ai/logic/src/main/java/dev/buildpali/ai/logic/vision

Provides Vision-Language Model (VLM) image deconstruction and visual critique closed-loop interfaces.

- `ImageToSpecDeconstructor.java` — Translates structured visual traits extracted by a Vision-Language Model (VLM) from a photograph or concept sketch into an immutable ArchitecturalStyleSpec.
- `VlmVisualCritique.java` — Result model emitted by a Vision-Language Model (VLM) inspecting a rendered 2D/3D viewpoint of a voxel construction.

## ai/logic/src/main/resources/META-INF/services

- `dev.buildpali.api.spi.BuildPaliExtension` — Java ServiceLoader registration: names the implementation a logic module offers for the interface in the file name.

## ai/logic/src/main/resources/ai/golden

- `intent-commands.json` — the AI "intent → command" golden set: builder requests with accepted /bp forms, re-measured before and after the command redesign.

## ai/logic/src/main/resources/ai/prompts

- `README.md` — BuildPali AI Prompts

## ai/logic/src/main/resources/mcp

- `mcp-tools-v1.schema.json` — JSON schema of the MCP tool contract (versioned in the file name) the AI tool server validates against.

## ai/logic/src/test/java/dev/buildpali/ai/logic

- `RoadmapExecutionTests.java` — Pins the redstone simulator's wire and repeater delay, the simulate-circuit tool's success output, and style-spec immutability.

## ai/logic/src/test/java/dev/buildpali/ai/logic/agent

- `AgentToolLoopTest.java` — Pins the agent tool loop: direct tool calls emit commands with an honest audit, multi-turn loops stop, doors place in pairs.
- `MasterSubagentOrchestratorTest.java` — Pins that the 7-layer master orchestrator runs every subagent layer in order and emits real commands, also when LLM-driven.

## ai/logic/src/test/java/dev/buildpali/ai/logic/analysis

- `AdvancedArchitecturalEnginesTests.java` — Pins stairwells keeping 3 blocks of headroom, interior lighting that leaves no dark floor, and both engines' agent tools.
- `BlockVariantDeriverAndInspectorTest.java` — Pins block variant names derived from naming rules, and tools that refuse empty context instead of defaulting to oak/stone.
- `CivilEngineeringAndArchitectureTests.java` — Pins splitting a hollow footprint into four wings and a corridor, and the floorplan-partition tool's output schema.
- `GrandMasterpieceFrontierTests.java` — Pins palette harmony analysis (temperature, contrast, noise, clashes) and the analyze-palette-harmony tool.
- `MaterialClassifierHierarchyTest.java` — Pins the role, family and subtype the material classifier gives known blocks, and its per-layer block counts.
- `ParametricFormSynthesizerTests.java` — Pins the parametric shapes: catenary arch, flared eaves, spiral stair, hyperboloid tower, dome, torus and extruded polygon.
- `StructuralAutoRepairTests.java` — Pins auto-repair adding support columns under floating blocks in a matching material, inside the pipeline and as a tool.
- `StructuralIntegrityValidatorTest.java` — Pins the structural validator passing a grounded pillar and failing a floating island and an overlong cantilever.

## ai/logic/src/test/java/dev/buildpali/ai/logic/analysis/aesthetics

- `AestheticEvaluatorTest.java` — Pins aesthetic scores: tiny builds not rated, flat boxes low, articulated builds high, noise penalised, metrics skippable.

## ai/logic/src/test/java/dev/buildpali/ai/logic/analysis/evaluation

Regression tests for ai logic analysis evaluation behavior.

- `AntiBiasBuildEvaluatorTest.java` — Pins that the build evaluator rejects low safety or performance and penalises a gap between visible and hidden scores.
- `ResourcePackColorVarianceDetectorTest.java` — Pins that blocks whose colour differs widely between resource packs are flagged as high variance.

## ai/logic/src/test/java/dev/buildpali/ai/logic/analysis/redstone

- `RedstoneCircuitAnalyzerTest.java` — Pins the redstone analyzer's counts, compactness score, summary and hints for a small circuit.
- `RedstonePhysicsOneToOneTests.java` — Pins vanilla redstone rules in the simulator: quasi-connectivity, weak/strong power, slopes, repeater lock, comparators, torches.

## ai/logic/src/test/java/dev/buildpali/ai/logic/command

- `CommandAstValidatorTest.java` — Pins the command validator flagging unbalanced brackets, legacy execute, pre-1.20.5 item NBT, and too-new entities.

## ai/logic/src/test/java/dev/buildpali/ai/logic/execution

- `EditWatchTest.java` — Checks that an edit watch follows one source's edits by ID: pending until finished, recorded ones counted, cancels seen.

## ai/logic/src/test/java/dev/buildpali/ai/logic/feedback

- `FeedbackLoopTest.java` — Unit tests for AI-05 feedback analysis and realtime retraining loop.

## ai/logic/src/test/java/dev/buildpali/ai/logic/golden

- `GoldenScorerTest.java` — Checks golden scoring: normalising, form matching, invented-command detection and the run summary.
- `GoldenSetTest.java` — Checks the golden set loader: the shipped set loads, covers every category, and names only commands that exist.

## ai/logic/src/test/java/dev/buildpali/ai/logic/interaction

- `InteractiveContraptionTests.java` — Pins version-aware contraptions: modern and classic secret doors, sculk alarm, crafter factory, and NPC, each gated by version.
- `VersionLogicMatrixTest.java` — Pins version comparison and which redstone and command features the version matrix offers per Minecraft version.

## ai/logic/src/test/java/dev/buildpali/ai/logic/mcp

- `McpGoldenEvaluationTest.java` — ROADMAP Phase 2 golden evaluation & opt-in trace filtering test suite.
- `McpPelicanBenchmarkTest.java` — ROADMAP Phase 2: 3D-SVG pre-application structural integrity & "3D Pelican" composite golden benchmark.
- `McpSchemaContractTest.java` — Schema contract test comparing generated MCP v1 schemas against the pinned resource file.
- `McpStdioBridgeTest.java` — End-to-end test for McpStdioBridge forwarding NDJSON requests over HTTP to McpHttpServer.
- `McpToolServerTest.java` — Unit tests covering MCP-01..MCP-10 and NF-10 security/approval/undo boundaries.

## ai/logic/src/test/java/dev/buildpali/ai/logic/pipeline

- `BuildPipelineRecursiveTest.java` — Pins that the build pipeline repeats until the goal is met and stops at the iteration limit when it never is.
- `SettlementPipelineIntegrationTest.java` — Pins the settlement preset running terrain, road, plot layout and building in order, each producing its artifact.

## ai/logic/src/test/java/dev/buildpali/ai/logic/pipeline/partition

- `PartitionedPipelineRunnerTest.java` — Pins that a large canvas is split into sectors, zoned into roles by the model, and each sector built by its own pipeline.

## ai/logic/src/test/java/dev/buildpali/ai/logic/pipeline/schema

- `BuildingGenerationSchemaTest.java` — Pins the building-generation model, request and response carrying hierarchy-aware data, and inline schema adapters.

## ai/logic/src/test/java/dev/buildpali/ai/logic/simulation

Regression tests for ai logic simulation behavior.

- `GoldenDatasetBenchmarkTest.java` — Pins golden cases: a watchtower meets structure and grounding criteria, placement batches round-trip, a tool loop is stable.

## ai/logic/src/test/java/dev/buildpali/ai/logic/strategy

Regression tests for ai logic strategy behavior.

- `AiPerformanceAnomalyDetectorTest.java` — Unit tests for anomaly detector behavior.
- `AiStrategyCircuitBreakerTest.java` — Unit tests for strategy circuit breaker behavior.
- `PolicyBanditOptimizerTest.java` — Pins strategy scoring rewarding good fast results, the bandit learning the better strategy, and the capped event window.

## ai/logic/src/test/java/dev/buildpali/ai/logic/synthesis

- `SynthesisEngineTest.java` — Pins synthesis: schema to commands, design-first refusals, asking on vague prompts, isolating missing mods, idempotent output.

## ai/logic/src/test/java/dev/buildpali/ai/logic/tools

- `EnvironmentAndSearchToolsTest.java` — Pins that the environment and block-search tools report the live game version, mods and matching blocks.
- `PlaceOpeningToolTest.java` — Pins the opening tool carving a wall gap and placing a correctly facing two-half door or a glass pane window.
- `TextureToolsTest.java` — Pins the gradient tool producing ordered block steps between two materials from the texture palette.

## ai/logic/src/test/java/dev/buildpali/ai/logic/vision

- `VlmVisionTests.java` — Pins reading a vision model's critique and turning its JSON or a palette into a style spec without preset defaults.

## ai/mod-fabric-1_21_1

- `build.gradle.kts` — Builds the AI Fabric 1.21.1 mod (/bp ai and the MCP tool server) on top of ai logic and the core mod.
- `gradle.properties` — ===== BuildPali Core Fabric 1.21.1 (Module Properties) ===== NOTE: minecraft_version, yarn_mappings, loader_version, fabric_version are inherited from root gradle.properties (SSOT)

## ai/mod-fabric-1_21_1/src/main/java/dev/buildpali/ai/logic/pipeline

Coordinates generation stages and passes build context between them.

- `PromptLoader.java` — Runtime prompt loader fallback for Fabric AI module startup.

## ai/mod-fabric-1_21_1/src/main/java/dev/buildpali/ai/platform/fabric/v1_21_1

Initializes the module and connects it to the game.

- `BuildPaliAiFabricMod.java` — Fabric entrypoint for BuildPali AI module (1.21.1).

## ai/mod-fabric-1_21_1/src/main/java/dev/buildpali/ai/platform/fabric/v1_21_1/ai

Manages AI requests, replies and configuration.

- `AiCommandHistory.java` — AI-specific command history manager.
- `AiConfig.java` — Configuration for the AI bridge.
- `AiConfigLoader.java` — Loads AI config from disk (config/buildpali/ai/config.json).
- `AiReplySanitizer.java` — Separates human-readable LLM prose/summaries from executable commands and tool-call JSON so the AI chat panel shows natural replies instead of raw command or JSON dumps.
- `AiResponse.java` — One AI reply as returned by the AI service: the model's raw text plus the commands pulled out of it.
- `AiRuntime.java` — Holds AI config, sessions, and pending executions.
- `AiServerException.java` — The AI server answered with an HTTP error: its status and what it said, for the message shown to the player.
- `AiService.java` — Minimal OpenAI/local LLM chat client for generating BuildPali commands.
- `AiSession.java` — Per-player AI chat history kept by the AI runtime, with optional images, so follow-up requests carry earlier turns.
- `AiSessionMessage.java` — One turn in an AI session: its role, its text, and an optional base64 image for vision models.
- `AiStrategySnapshotReader.java` — Reads strategy snapshot JSONL data and computes recent trend metrics.
- `AiStrategySnapshotWriter.java` — Appends strategy runtime snapshots to a JSONL file.
- `BpCommandReference.java` — A compact one-line-per-command reference of the build commands, read from the live command tree so the model is told the commands and argument forms that actually exist instead of a hand-written list that drifts.
- `BpCommandSet.java` — The live set of top-level bp subcommand names, learned from the command dispatcher at runtime (server start and after /reload) rather than hard-coded, so it never drifts from the real command set.
- `PlanState.java` — Per-world saved AI build plan (goal, text, status, revisions, edit log) so plans survive restarts and can run in steps.

## ai/mod-fabric-1_21_1/src/main/java/dev/buildpali/ai/platform/fabric/v1_21_1/analysis

Analyzes blocks, structural integrity and building style.

- `FabricTreeAnalyzer.java` — Fabric 플랫폼용 TreeAnalyzer 구현.

## ai/mod-fabric-1_21_1/src/main/java/dev/buildpali/ai/platform/fabric/v1_21_1/command

Registers and dispatches editor commands.

- `AiCommandExecutor.java` — Tracks the execution completion of AI commands.
- `AiCommands.java` — /bp ai commands (chat + agent) with auto execution and history.
- `ModuleCommands.java` — /bp ai module ...

## ai/mod-fabric-1_21_1/src/main/java/dev/buildpali/ai/platform/fabric/v1_21_1/command/handlers

Dispatches player requests to AI planning and analysis services.

- `AiAgentHandler.java` — /bp ai 의 핵심 에이전트 핸들러 (i18n).
- `AiAnalysisHandler.java` — 구조/나무 분석 명령 핸들러 (i18n).
- `AiConfigHandler.java` — /bp ai configuration 서브커맨드 핸들러 (i18n).
- `AiHistoryHandler.java` — /bp ai history 서브커맨드 핸들러 (i18n).
- `AiMcpHandler.java` — /bp ai mcp ...
- `AiPlanHandler.java` — /bp ai plan ...
- `AiStatusHandler.java` — /bp ai status 명령 핸들러.
- `AiStrategyHandler.java` — Strategy performance monitoring command handlers (i18n).
- `BuildEvaluationHandler.java` — 건축물 평가(Build Evaluation) 및 리소스팩 색상 편차(Color Variance) 분석 핸들러.
- `ModulePipelineExecutor.java` — Handles asynchronous pipeline and module execution via BuildPipeline.
- `PipelineSubCommandHandler.java` — Command registrations and handlers for /bp ai pipeline subcommands.
- `PromptsSubCommandHandler.java` — Command handlers for inspecting, listing, and reloading AI prompt overrides.

## ai/mod-fabric-1_21_1/src/main/java/dev/buildpali/ai/platform/fabric/v1_21_1/command/handlers/plan

Executes and presents multi-step construction plans.

- `AiPlanMultiStepHandler.java` — Handles multi-step plan generation, execution, advancing, feedback, and status inspection.
- `AiPlanPresentationHelper.java` — Helper for formatting and displaying plan messages, summaries, and step parsing.

## ai/mod-fabric-1_21_1/src/main/java/dev/buildpali/ai/platform/fabric/v1_21_1/command/support

Prepares build requests and execution context for AI commands.

- `AiBuildingRequestFactory.java` — Builds structured generation requests and catalogs block registry snapshots for AI building pipelines.
- `AiCommandRunner.java` — AI 에이전트가 생성한 명령 시퀀스의 실행 파이프라인.
- `AiContextSupport.java` — Context gathering, localization, and response execution support for AI commands.
- `AiErrorText.java` — Says in the player's language why an AI request or command failed, instead of the exception's own English text.
- `AiLocaleSupport.java` — AI 프롬프트용 locale i18n 해석 유틸.
- `AiObjectInference.java` — Model-based (LLM) reasoning layer on top of the geometric WorldObjectScanner.
- `AiPromptSupport.java` — Plan/멀티스텝 LLM 프롬프트 빌더 및 텍스트 파서.
- `AiSelectionSupport.java` — AI 컨텍스트용 플레이어 Selection 블록 구성, 대칭/패턴 및 레드스톤 회로 분석 헬퍼.
- `AiSpatialAnchorHelper.java` — Handles spatial anchor resolution, offset command transformation, and terrain height detection.
- `AiStructureSupport.java` — AI 컨텍스트용 구조물/Selection 분석 헬퍼.
- `AiTextSupport.java` — 결합도 0인 순수 유틸리티(시간/지면/진행 메시지).
- `CloudModelCache.java` — Detects cloud (OpenAI-compatible) models from the provider's /v1/models endpoint when an API key is set, caches the result, and feeds Brigadier suggestions.
- `FabricBlockRegistryQuery.java` — Live Fabric implementation of BlockRegistryQuery querying actual runtime Minecraft registries, active mods from FabricLoader, and player biome.
- `FabricWorldVoxelReader.java` — Thread-safe and chunk-safe Fabric ServerWorld implementation of WorldVoxelReader.
- `LocalModelCache.java` — Ollama 로컬 모델 목록 캐시 + Brigadier suggestion 헬퍼.
- `WorldObjectScanner.java` — Reads a bounded region of the world and recognises connected clusters of player-placed (non-natural) blocks as discrete objects (buildings, walls, towers…), rather than treating the world as loose blocks.

## ai/mod-fabric-1_21_1/src/main/java/dev/buildpali/ai/platform/fabric/v1_21_1/mcp

Connects the local MCP server to Fabric world access, proposal previews and server lifecycle events.

- `FabricMcpCommandRunner.java` — Runs MCP command.run lines as the calling player on the server thread, through the server's own dispatcher, so a tool call is checked (types, ranges, permission nodes) exactly as the same command typed in chat.
- `FabricMcpCoreServices.java` — The core's selections, clipboards and history as the MCP tools read and change them, so that an assistant works on the same ones as the player.
- `FabricMcpGhostBridge.java` — Shows the blocks of a proposed MCP edit (EditProposal) as ghost blocks to the players it concerns.
- `FabricMcpService.java` — Runtime lifecycle manager for the BuildPali Fabric MCP v1 HTTP JSON-RPC server.
- `FabricMcpWorldAccess.java` — Fabric McpWorldAccess adapter backed by the active ServerWorld, falling back to an in-memory world when no server world is active (e.g., headless tests).

## ai/mod-fabric-1_21_1/src/main/java/dev/buildpali/ai/platform/fabric/v1_21_1/mixin

Mixins the AI module needs inside Minecraft itself; registered in the AI module's mixins JSON.

- `WorldSetBlockStateMixin.java` — Keeps model-recognised objects in sync with the world: every block write on the server funnels through World.setBlockState(pos, state, flags, maxUpdateDepth), so invalidating remembered objects here covers all destruc...

## ai/mod-fabric-1_21_1/src/main/java/dev/buildpali/ai/platform/fabric/v1_21_1/network

Exchanges editor messages across the platform boundary.

- `AiChatEventBridge.java` — Sends the steps of an AI turn (status, reply, progress, done, error) to a player's editor as structured events, so that it need not read them out of the chat.
- `FabricBuildScorer.java` — Fabric 환경에서 플레이어 데이터 및 블록 데이터를 수집하여 점수를 계산하는 PlatformBuildScorer의 Fabric 전용 구현체.

## ai/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric

Starts the development game client with the module classpath.

- `LauncherWrapper.java` — Dev-run main class that unpacks Gradle's pathing-jar classpath so Fabric's Knot loader sees every entry, then starts Knot.

## ai/mod-fabric-1_21_1/src/main/resources

- `buildpali-ai.mixins.json` — Mixin configuration of the module: which mixin classes apply on which side.
- `fabric.mod.json` — Fabric metadata of the module: id, version, entry points, mixin configs and dependencies.

## ai/mod-fabric-1_21_1/src/main/resources/assets/buildpali-ai

- `icon.png` — The mod icon the Fabric mod list shows for the module whose asset namespace holds it.

## ai/mod-fabric-1_21_1/src/main/resources/assets/buildpali-ai/lang

- `en_us.json` — English UI and chat strings of the module whose asset namespace holds it (the key source every other language follows).
- `ko_kr.json` — Korean UI and chat strings of the module whose asset namespace holds it.

## ai/mod-fabric-1_21_1/src/test/java/dev/buildpali/ai/platform/fabric/v1_21_1/ai

- `AiArchitectureHarnessTest.java` — Pins that a local LLM can design a watchtower of over 100 voxels and that a snapshot image of it is written.
- `AiReplySanitizerTest.java` — Pins that AI replies keep prose but drop commands and fenced tool JSON, and become empty when only commands remain.
- `AiSessionNoteTest.java` — Checks that the command-result note rides on the next user message once, keeping the user/assistant turn order.
- `BpCommandReferenceTest.java` — Checks that the AI's command reference is read from the command tree: forms, optional arguments, filtered categories.
- `GoldenBaselineRunner.java` — Measures a local model's first-try success on the golden set with the production prompt and today's command tree (golden-set baseline); a tool run by ./gradlew :ai:mod-fabric-1_21_1:goldenBaseline, not a test.
- `LocalLlmInGameIntegrationTest.java` — Pins live local-LLM chat returning commands, and @offset commands resolving to absolute positions around a player anchor.
- `MultimodalSessionTest.java` — Pins that an AI session stores user messages with their base64 images and reports which messages carry one.

## ai/mod-fabric-1_21_1/src/test/java/dev/buildpali/ai/platform/fabric/v1_21_1/command

- `ModuleCommandsTreeTest.java` — The /bp ai module, pipeline and prompts paths as the dispatcher reads them.

## ai/mod-fabric-1_21_1/src/test/java/dev/buildpali/ai/platform/fabric/v1_21_1/command/handlers

- `AiConfigHandlerToggleTest.java` — Pins that AI toggle parsing accepts canonical on/off and legacy true/false while rejecting invalid values.

## ai/mod-fabric-1_21_1/src/test/java/dev/buildpali/ai/platform/fabric/v1_21_1/command/support

- `AiCommandResultNoteTest.java` — Checks the note that tells the model which of its commands failed, with each command's own message.
- `AiErrorTextTest.java` — Checks that AI failures and progress lines reach the player as language keys both language files have.
- `AiSpatialAnchorHelperTest.java` — Pins @offset translation: plain commands pass through, setblock and /bp commands get absolute coordinates from the anchor.

## ai/mod-fabric-1_21_1/src/test/java/dev/buildpali/ai/platform/fabric/v1_21_1/mcp

- `FabricMcpServiceTest.java` — Pins the in-game MCP service: HTTP lifecycle, propose/approve/apply and reject, /bp mcp subcommands, tracing, and ghost previews.
- `InMemoryCoreServices.java` — Selections and history kept in memory, for tests of the MCP service that run without the core mod.

## ai/mod-forge-1_21_1

- `build.gradle.kts` — Skeleton build of the AI Forge 1.21.1 port; not a supported target yet.
- `gradle.properties` — Gradle properties of the module that override the root gradle.properties for this module only.
