# AI 건축 모듈식 파이프라인 (1차)

## 개요
거대한 단일 LLM 시스템 프롬프트와 3,500줄짜리 `AiCommands.java`로 묶여 있던
건축 흐름을, 9개 작업 모듈로 분할하고 조합 실행할 수 있는 파이프라인 계층을
  `ai/logic` 모듈에 신설했다.

## 9개 기본 모듈
| ID | 이름 | 역할 |
|----|------|------|
| `terrain` | 지형 정지 | 평탄화/기초 |
| `road` | 도로/길 배치 | 직선·격자·곡선 도로망 |
| `plotLayout` | 부지 배치 | 도로망 위 건물 부지 마킹 |
| `building` | 건물 본체 | 기초→벽→비우기→지붕 |
| `interior` | 인테리어 | 바닥/계단/문/창 |
| `decoration` | 장식 | 조명/가구/간판 |
| `nature` | 자연/조경 | 정원/나무/물/분수 |
| `redstone` | 레드스톤 최적화 | 회로 압축/신호 경로 단순화 |
| `validation` | 명령 검증 | 후처리(LLM 호출 없음) |

## 사전 정의 프리셋
- `house`    = terrain → building → interior → decoration → validation
- `tower`    = terrain → building → decoration → validation
- `garden`   = terrain → nature → decoration → validation
- `road`     = terrain → road → validation
- `redstone` = redstone → validation
- `village`  = terrain → road → plotLayout → building → interior → decoration → nature → validation
- `city`     = (village와 동일 시퀀스)
- `complex`  = 9개 모두 순차 실행

## 새 명령
> 기존 `/bp ai agent`, `/bp ai plan ...` 등은 그대로 유지된다.
>
> **2026-10-06 기준:** 아래 `module`/`pipeline` 명령과 뒤의 `prompts` 명령은 처리 코드만 있고 명령 트리에 연결되어 있지 않다. `ModuleCommands.attach`(module, pipeline)를 부르는 곳이 없고, `PromptsSubCommandHandler`는 `ModuleCommands`의 위임 메서드에서만 쓰인다. 입력하면 "알 수 없는 명령"이 나온다.

```
/bp ai module list
/bp ai module info <id>
/bp ai module run <id> <목표>
/bp ai module run-until <id> [maxCycles] <목표>

/bp ai pipeline list
/bp ai pipeline run <preset> <목표>
/bp ai pipeline run-until <preset> [maxCycles] <목표>
/bp ai pipeline define <name> <csv>     # 예: my=terrain,building,decoration
```

`run-until`은 모듈/프리셋을 재귀적으로 반복 실행하면서 목표 도달 여부를 판정한다.
기본 반복 횟수는 5회이며, 목표 달성 마커(`GOAL_REACHED`, `목표 달성`) 또는
추가 실행 명령이 더 이상 생성되지 않으면 조기 종료한다.

## 아키텍처
- `dev.buildpali.ai.logic.pipeline.BuildModule` — 모듈 인터페이스 (`buildSystemPrompt`, `buildUserPrompt`, `parseResponse`)
- `dev.buildpali.ai.logic.pipeline.BuildContext` — 불변 컨텍스트 (앵커, 바이옴, 환경 요약, 누적 아티팩트)
- `dev.buildpali.ai.logic.pipeline.ModuleResult` — 실행 결과(commands + artifacts + notes)
- `dev.buildpali.ai.logic.pipeline.ModuleArtifact` — 키-값 산출물 (예: `road.network`, `plot.layout`)
- `dev.buildpali.ai.logic.pipeline.BuildPipeline` — 모듈 시퀀스 오케스트레이터 (artifact를 다음 모듈에 자동 주입)
- `dev.buildpali.ai.logic.pipeline.ChatFn` — 플랫폼 어댑터가 제공하는 LLM 호출 콜백 (Minecraft 의존성 제거)
- `dev.buildpali.ai.logic.pipeline.PromptLoader` — 클래스패스 `/ai/prompts/<id>.md` 우선, 없으면 모듈 인라인 기본값
- `dev.buildpali.ai.logic.pipeline.ModuleRegistry` / `PipelinePresets` — 정적 등록소

## Fabric 어댑터
- `ai/mod-fabric-1_21_1` 의 `command/ModuleCommands.java`
  - `AiCommands.register` 안에서 `attach(ai)` 로 호출
  - `AiService.chatWithSystemPrompt(...)` 신규 오버로드를 통해 모듈별 시스템 프롬프트로 LLM 호출
  - `AiCommands.buildContext(src)` 와 `AiCommands.runCommands(...)` 를 패키지 가시성으로 노출하여 재사용

## 하위 호환
- `/bp ai agent`, `/bp ai chat`, `/bp ai plan ...`, `/bp ai history ...` 모두 그대로 동작
- `AiService.chat`, `AiService.chatConversation` API 변경 없음
- `PlanState` NBT 포맷 변경 없음 (모듈 기반 plan 마이그레이션은 2차)

## 다음 단계 (TODO)
1. ~~강타입 아티팩트(`RoadNetwork`, `PlotLayout`, `BuildingFootprint`) 도입~~ ✅ (2차 완료)
2. ~~`PlanState` 를 모듈 시퀀스(`List<ModuleInvocation>`) 기반으로 일반화~~ ✅ (2차 완료, dual-read/write)
3. ~~사용자 오버라이드 프롬프트(`<world>/buildpali/ai/prompts/`) 핫리로드~~ ✅ (2차 완료)
4. Forge 어댑터 포팅 _(보류 — 사용자 요청에 따라 제외)_
5. `AiCommands.java` 3,500줄 → 핸들러별 분할

---

## 2차 추가사항 (강타입 아티팩트 + PlanState 호환 + 프롬프트 오버라이드)

### 강타입 아티팩트 (`ai.logic.pipeline.artifacts`)
- `TerrainProfile` (KEY=`terrain.profile`) — 부지 원점/크기/표면재
- `RoadNetwork` (KEY=`road.network`) — Node/Segment 그래프
- `PlotLayout` (KEY=`plot.layout`) — Plot 직사각형 목록
- `BuildingFootprint` (KEY=`building.footprint`) — 건물 외곽 + 재료
- `MaterialPalette` (KEY=`material.palette`) — primary/secondary/accents

`TerrainModule`, `RoadModule`, `PlotLayoutModule`, `BuildingModule` 의 `parseResponse`가 위 강타입 아티팩트를 직접 산출하도록 갱신. (LLM 응답 정밀 파싱은 후속 작업, 현재는 컨텍스트 기반 기본값 채움.)

### PlanState 호환
- 신규 필드 `invocations: List<ModuleInvocation>` 추가 (NBT 키 `invocations`).
- `writeNbt` 는 기존 `steps` + 신규 `invocations` 둘 다 저장 (dual-write).
- `readNbt` 는 `invocations` 우선, 없으면 기존 `steps` 텍스트를 `building` 모듈 호출로 자동 변환 (dual-read 호환).
- 신규 API: `getInvocations()`, `initializeModuleInvocations(invs, player)`.

### 사용자 오버라이드 프롬프트
- `BuildPaliAiFabricMod` 가 `<gameDir>/buildpali/ai/prompts/` 디렉토리를 자동 생성/등록.
- 우선순위(높→낮): in-memory override → 외부 디렉토리 `.md` 파일 → 클래스패스 리소스 → 모듈 인라인 기본값.
- 명령(아직 연결되지 않음, 위 참고):
  ```
  /bp ai prompts list           # 외부 .md 파일 목록
  /bp ai prompts reload         # 캐시 비우기 (핫리로드)
  /bp ai prompts show <id>      # 현재 적용 중인 프롬프트 출력
  /bp ai prompts reset <id>     # in-memory 오버라이드 제거
  ```
- `PromptLoader.setOverrideDir(Path)`, `reload()`, `listOverrides()` API 추가.

### 빌드 검증
`./gradlew :ai:logic:build` ✅

