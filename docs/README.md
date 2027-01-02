# 빌드빨리 (BuildPali) 문서 색인 (Single Source of Truth)

> **명칭 안내**: 한글 공식 명칭은 **"빌드빨리"**이며, 영문 명칭 **`BuildPali`**는 발음 편의를 위해 '빨리'를 `Pali`로 의역한 표기입니다.

빌드빨리(BuildPali) 문서는 **단일 책임 원칙(SRP)**에 따라 각 주제별 단 하나의 권위 있는(SSOT) 문서만 유지합니다.

원본 규칙(패키지 설명, 버전, 변경 이력, 새 문서)은 [`AGENTS.md`](../AGENTS.md)의 "Docs" 절에 있습니다. 에이전트가 매 세션 읽는 파일이라 그곳에 둡니다.

## 명세 찾기

| 찾는 내용 | 원본 |
|---|---|
| 제품 범위·원칙, 기능별 구현 진행도 | [기능 명세](spec/FEATURES.md) |
| 명령·도구·서버 설정의 입력과 결과 | [사용자 동작 명세](spec/USER_OPERATIONS.md) |
| 화면 표시·조작·단축키 | [GUI 화면 명세](spec/GUI_SCREEN_SPEC.md) |
| 등록된 명령 경로와 인자 | 하네스가 추출한 [명령 트리](spec/command-tree.txt). [명령 참조](spec/COMMANDS.md)는 이 트리와 게임 안 도움말에서 생성합니다. |
| 항목별 최근 검증 결과 | 명세 상태표 `docs/spec/STATUS.md`(로컬 생성 파일, `./gradlew specStatus`로 만듦). 세 명세의 ID와 검증 기록에서 생성합니다. |

여러 화면이나 명령이 같은 규칙을 사용하면 담당 명세에 한 번 기록하고, 다른 문서에서는 그 ID를 참조합니다.

## 1. 아키텍처 & 개발 표준

| 문서 | 책임 범위 (Responsibility) |
|------|---------------------------|
| [파일 지도 `docs/files/`](files/README.md) | (생성됨, 손대지 않음) 모든 추적 파일이 무엇인지. 원본은 각 파일의 머리 설명·package-info·`FILES.md`이고 `./gradlew fileMap`이 만듦. 규칙은 AGENTS.md "Docs" |
| 명세 상태 `docs/spec/STATUS.md` | (생성됨, 손대지 않음, git에 없는 로컬 파일) 문서의 명세 항목(`ID`·`증거`·`관련 코드` 표)마다 마지막 확인 시각, 확인 뒤 코드가 바뀐 항목, 의심 신호, 파일별 명세. `specVerify`(테스트·하네스 뒤 자동)·`specConfirm`·`specStatus`가 만듦 |
| [명령 참조 `docs/spec/COMMANDS.md`](spec/COMMANDS.md) | (생성됨, 손대지 않음) 모든 `/bp` 명령 경로·인자 형태·한 줄 설명. 하네스 `docs.command_tree_dump`가 쓴 `spec/command-tree.txt`와 게임 안 도움말에서 `commandRef`(하네스 뒤 자동)가 만듦. staticAudit는 문서의 `/bp` 명령이 이 트리에 있는지 검사함 |
| [`docs/external-names.txt`](external-names.txt) | 문서가 언급해도 되는 저장소 밖 클래스 이름(Minecraft·라이브러리). staticAudit 이름 검사가 읽음 |
| [`docs/STRUCTURE.md`](STRUCTURE.md) | 모듈·플랫폼 경계, 의존 방향, 패키지 배치와 책임 분리 기준의 원본 |
| [`docs/guides/ARCHITECTURE_RUNTIME.md`](guides/ARCHITECTURE_RUNTIME.md) | 런타임 편집 파이프라인, 스레드 모델, 비동기 배치 처리 흐름 |
| [멀티버전·멀티로더 도구 선택 가이드](guides/MULTIPLATFORM_TOOLING.md) | 대상별 빌드·검증·배포 도구의 필요성, 선택 기준과 권장 적용 순서 |
| [`docs/guides/dev-environment.md`](guides/dev-environment.md) | JDK 21 / UTF-8 / Windows 클래스패스 설정, 멀티모드 실행 태스크, `-P`/`-D` 실행 옵션 및 GUI 하네스 플래그 |
| [`docs/guides/DEVELOPER_PITFALLS.md`](guides/DEVELOPER_PITFALLS.md) | Mixin, Fabric 런타임에서 실제 발생했던 함정과 재발 방지 규칙 |
| [`docs/guides/MOD_COMPATIBILITY.md`](guides/MOD_COMPATIBILITY.md) | 사용자용: 함께 쓸 수 있는 모드의 버전·상태 표, 권한 모드, WorldEdit와 함께 쓰기 |
| [`docs/guides/MOD_COMPATIBILITY_INTERNALS.md`](guides/MOD_COMPATIBILITY_INTERNALS.md) | 개발자용: 다른 모드와 부딪히는 지점, 믹스인 고르기, 빛 엔진·Moonrise 청크 로딩의 처리, 새 모드 확인 순서 |
| [`docs/CHANGELOG.md`](CHANGELOG.md) | 사용자에게 보이는 주요 변경 사항 |
| [`docs/spec/FEATURES.md`](spec/FEATURES.md) | 기능 명세와 진행도(기준 제품 대비 구현·검증 상태와 증거). `staticAudit`이 증거를 확인 |
| [`docs/ROADMAP.md`](ROADMAP.md) | 목표와 아직 남은 장기 방향(매크로, 결함, 에디터 화면, 오브젝트 분류기, 공개 전 검사, 학습, 코드 나누기, 다버전). 완료 현황은 FEATURES.md·CHANGELOG.md |
| [건축 도구 기능 비교](FEATURE_COMPARISON.md) | WorldEdit·FAWE·Axiom·Litematica 등과 기능 하나씩 비교한 표와 출처, 없는 것·더 나은 것·BuildPali에만 있는 것. 비교 문장의 유일한 근거 |
| [최신 벤치마크](BENCHMARK.md) | 측정 기준, 완료 시각과 승리 규칙, 최신 기록(46개 작업) |
| [벤치마크 일지 아카이브](BENCHMARK_ARCHIVE.md) | 변경별 전후 비교와 지난 벤치마크·기각 실험의 날짜별 1줄 요약 일지 (상세 원문은 git 이력 보존) |
| [`docs/AUDITS.md`](AUDITS.md) | 판단이 필요한 점검의 이력(범위, 발견, 보지 않은 것). 기계적 검사는 `./gradlew staticAudit` |

## 2. 서브시스템 기술 명세

| 문서 | 책임 범위 (Responsibility) |
|------|---------------------------|
| [`docs/spec/GUI_SCREEN_SPEC.md`](spec/GUI_SCREEN_SPEC.md) | (1차 검토 끝) 에디터 GUI 화면 명세: 화면 골격, 도구·패널·모달·설정·단축키, 사용자 관점 검토 항목. UI 라이브러리와 무관한 이전·포팅 기준 |
| [`docs/guides/gui-development/RENDERING_CLIPPING_GUIDE.md`](guides/gui-development/RENDERING_CLIPPING_GUIDE.md) | UI 시저 클리핑(Scissor), HUD 도킹 오버레이, 커스텀 렌더링 규약 |
| [`docs/guides/TEXTURE_FEATURES.md`](guides/TEXTURE_FEATURES.md) | 절차적 텍스처, 팔레트 그라디언트, 표면 페인팅 명세 |
| [`docs/guides/OBJECT_CLASSIFIER_DESIGN.md`](guides/OBJECT_CLASSIFIER_DESIGN.md) | 오브젝트 분류기: 땅 분리와 나무 나누기의 이유와 평가 결과, 남은 단계(목록 화면, 나머지 종류, AI 확장) |
| [`docs/guides/BUILD_PHYSICS_DESIGN.md`](guides/BUILD_PHYSICS_DESIGN.md) | (설계, 1단계 만듦) 건축물 물리 검사: 게임 규칙(거리 모양, 이동 수치, 떨어지는 블록), 검사 기준의 이유, 몹 경로와 다음 단계 |
| [`docs/guides/OBJECT_TRANSFORM_DESIGN.md`](guides/OBJECT_TRANSFORM_DESIGN.md) | (설계, 승인) 오브젝트·클립보드·도형의 원본을 지키는 변환과 손실 없는 회전(전단 세 번), 반 칸 피벗, 밑그림, 어긋남, `:api` 변경 |
| [`docs/guides/PATTERN_GRAMMAR_DESIGN.md`](guides/PATTERN_GRAMMAR_DESIGN.md) | (설계 제안) 패턴·마스크 문법 구조화: 기호 하나에 뜻 하나, 함수 형식, 이름 붙인 값(`$이름`), WorldEdit·FAWE 호환 입력 |
| [`docs/guides/SURFACE_PAINT_DESIGN.md`](guides/SURFACE_PAINT_DESIGN.md) | (설계, 1·2단계 구현) 곡면 재료 칠하기: 법선·곡률·깊이 점수, Oklab 팔레트 램프, 블루 노이즈 떨림, 물리 거르기, 결정성 (선택 프리셋) |
| [`docs/guides/COMMAND_STRUCTURE_DESIGN.md`](guides/COMMAND_STRUCTURE_DESIGN.md) | (설계 제안) `/bp` 명령 트리 정리: 명령 하나에 경로 하나, `util` 나누기, 옵션 표기 통일, 정할 것과 단계 |
| [`docs/guides/COMMAND_FORM_DESIGN.md`](guides/COMMAND_FORM_DESIGN.md) | (설계, 정함) 명령 표준 형태(도메인 축 AST)와 `/bp` 한 줄 전체의 기호 표: `$` 치환, 값 식 두 층의 경계, 별칭 선언 |
| [`docs/guides/SMOOTH_BRUSH_DESIGN.md`](guides/SMOOTH_BRUSH_DESIGN.md) | (설계, 구현) 표면 다듬기 브러시: 결함만 고치고 부피·모서리·재료를 지키는 이유, 높이맵·3D 방식, 만들며 바꾼 것과 남은 것 |
| [`docs/guides/LIGHT_PLACEMENT_DESIGN.md`](guides/LIGHT_PLACEMENT_DESIGN.md) | (설계, 1차 구현) 광원 배치 도구: 목표 최소 블록 빛을 가장 적은 광원으로, 실제 빛 퍼뜨리기로 잰 범위의 집합 덮기, 잰 품질, 곡면 안팎, 빛 정확성 검증 |
| [`docs/guides/networking/PACKET_SPECIFICATION.md`](guides/networking/PACKET_SPECIFICATION.md) | 클라이언트-서버 CustomPayload 패킷 규격, 청크 분할 전송, Netty 버퍼 한도 |
| [`docs/guides/ai/AI_AGENT_GUIDE.md`](guides/ai/AI_AGENT_GUIDE.md) | AI에게 건축 부탁하기, 되돌리기, 단계로 나누기, MCP 서버(내부 구조는 `ai/README.md`) |
| [`docs/guides/ai/LOCAL_LLM_GUIDE.md`](guides/ai/LOCAL_LLM_GUIDE.md) | Ollama·LM Studio·OpenAI 모델 고르기와 연결 |
| [`docs/guides/ai/MCP_SERVER_DESIGN.md`](guides/ai/MCP_SERVER_DESIGN.md) | (설계 제안) BP를 MCP 도구 서버로: 도구 목록, 권한·승인, 전송·인증, 스키마 버전 |

## 3. 사용자 가이드 및 모듈 README

| 문서 | 책임 범위 (Responsibility) |
|------|---------------------------|
| [`docs/index.md`](index.md) | GitHub Pages 공식 사용자 문서 홈 (한국어): 빌드빨리 정체성, 실제 스크린샷 갤러리, 18개 카테고리 전체 지도 |
| [`docs/en/index.md`](en/index.md) | GitHub Pages 영문 공식 사용자 문서 홈(`/en/`) 및 영문 가이드 모음(`docs/en/guides/`). 한국어 메뉴의 모든 쪽에 영어 쪽이 하나씩 있고, 짝은 `docs/javascripts/bp-docs.js`의 `PAGES`에 적습니다 |
| [`docs/guides/user-guides/GETTING_STARTED.md`](guides/user-guides/GETTING_STARTED.md) | 설치, 모듈 구성, 첫 5분 튜토리얼, `/bp <카테고리>` 문법 및 공통 옵션(`mask=`·`box=`·`at=`·`seed=`·`for=`) |
| [`docs/guides/user-guides/EDITOR_GUI_GUIDE.md`](guides/user-guides/EDITOR_GUI_GUIDE.md) | 에디터 GUI 사용법: 5영역 화면 구성, 단계 노출, 3D 기즈모, 명령 팔레트, 단면 보기, 단축키 |
| [`docs/guides/user-guides/COMMAND_GUIDE.md`](guides/user-guides/COMMAND_GUIDE.md) | `/bp` 명령어 종합 예시 레퍼런스 |
| [`docs/guides/user-guides/FROM_WORLDEDIT.md`](guides/user-guides/FROM_WORLDEDIT.md) | WorldEdit·FAWE 사용자를 위한 안내: 아는 명령 그대로 시작하기(`we_compat`), 정식 문법이 쉬운 이유, WorldEdit에 없는 것, 없거나 다른 것 |
| [`docs/guides/user-guides/FROM_AXIOM.md`](guides/user-guides/FROM_AXIOM.md) | Axiom 사용자를 위한 안내: GUI 기능 대응, GUI와 명령이 하나인 구조·서버 작업·권한의 차이, 없는 것, 옮기기 |
| [`docs/guides/user-guides/SELECTION_GUIDE.md`](guides/user-guides/SELECTION_GUIDE.md) | `selection` 카테고리: 선택 영역(직육면체, 다각형, 구, 원기둥, 올가미, 마술봉, 합/교/차, 물리 검사) 가이드 |
| [`docs/guides/user-guides/EDIT_GUIDE.md`](guides/user-guides/EDIT_GUIDE.md) | `edit` · `mask` 카테고리: 선택 편집, 광원 배치, 수학식·광석·동굴, 패턴·마스크 문법 및 전역 마스크 가이드 |
| [`docs/guides/user-guides/NEAR_GUIDE.md`](guides/user-guides/NEAR_GUIDE.md) | `near` 카테고리: 선택 영역 없는 주변 즉시 편집(정리·액체·조각·지형·식생·상태/표지판) 가이드 |
| [`docs/guides/user-guides/GENERATE_GUIDE.md`](guides/user-guides/GENERATE_GUIDE.md) | `generate` 카테고리: 3D 도형 9종·비파괴 도형 오브젝트, 미로, 곡선·곡면, 이미지·지도 아트, 높이맵, 나무·구조물 가이드 |
| [`docs/guides/user-guides/BRUSH_GUIDE.md`](guides/user-guides/BRUSH_GUIDE.md) | `tool` 카테고리: 지형 브러시, 스무딩, 침식, 식생 브러시, 완드 및 대칭 사용 가이드 |
| [`docs/guides/user-guides/CLIPBOARD_GUIDE.md`](guides/user-guides/CLIPBOARD_GUIDE.md) | `clipboard` 카테고리: 클립보드 복사/붙여넣기, 회전/반전, 다중 슬롯, 플레이어 공유 가이드 |
| [`docs/guides/user-guides/SCHEMATIC_AND_HISTORY_GUIDE.md`](guides/user-guides/SCHEMATIC_AND_HISTORY_GUIDE.md) | `schematic` · `history` 카테고리: 설계도 입출력·공유 코드·검증 및 분기형 되돌리기·스냅샷·롤백 가이드 |
| [`docs/guides/user-guides/OBJECT_AND_ENTITY_GUIDE.md`](guides/user-guides/OBJECT_AND_ENTITY_GUIDE.md) | `object` · `entity` 카테고리: 월드 객체화 스캔·비파괴 변환과 디스플레이·갑옷 거치대 제어 가이드 |
| [`docs/guides/user-guides/AUTOMATION_AND_WORLD_GUIDE.md`](guides/user-guides/AUTOMATION_AND_WORLD_GUIDE.md) | `custom` · `run` · `world` · `navigate` · `system` 카테고리: 별칭·변수·매크로·프리셋, 바닐라 명령 연동, 월드·이동·작업 제어 가이드 |
| [`docs/guides/user-guides/SERVER_ADMIN_GUIDE.md`](guides/user-guides/SERVER_ADMIN_GUIDE.md) | 서버 권한, 작업량 제한, 안티 그리핑 및 성능 튜닝 가이드 |
| [`docs/guides/reference/PATTERNS_REFERENCE.md`](guides/reference/PATTERNS_REFERENCE.md) · [`MASKS_REFERENCE.md`](guides/reference/MASKS_REFERENCE.md) · [`EXPRESSIONS_REFERENCE.md`](guides/reference/EXPRESSIONS_REFERENCE.md) | 패턴 문법, 마스크 문법·연산자 우선순위, 수학식·`for=`·`functions.json` 독립 레퍼런스 |
| [`docs/guides/reference/SERVER_CONFIG_REFERENCE.md`](guides/reference/SERVER_CONFIG_REFERENCE.md) · [`FAQ.md`](guides/reference/FAQ.md) | `config/buildpali-core.json` 및 `/bp system configuration` 전체 키 레퍼런스와 통합 FAQ |
| [`docs/guides/reference/DEVELOPER_API_GUIDE.md`](guides/reference/DEVELOPER_API_GUIDE.md) · [`CONTRIBUTING_GUIDE.md`](guides/reference/CONTRIBUTING_GUIDE.md) · [`CONTRIBUTING.md`](../CONTRIBUTING.md) | `:api`(MIT) 애드온 개발자 API 가이드와 기여자 가이드라인 (영문 대응: `docs/en/reference/`) |
| [`docs/en/reference/COMMANDS.md`](en/reference/COMMANDS.md) | (생성됨, 손대지 않음) `./gradlew commandRef`가 `command-tree.txt`와 `en_us.json`으로 생성하는 영문 전체 명령 참조표 |
| [`README.md`](../README.md) · [`README.en.md`](../README.en.md) | 깃허브 첫 화면(한국어·영어). 모드를 쓰려는 사람이 무엇을 할 수 있고 어떻게 시작하는지. 개발 내용은 `CONTRIBUTING.md`에 둠 |
| [`api/README.md`](../api/README.md) · [`core/README.md`](../core/README.md) · [`gui/README.md`](../gui/README.md) · [`terrain/README.md`](../terrain/README.md) · [`3dio/README.md`](../3dio/README.md) · [`ai/README.md`](../ai/README.md) | 각 Gradle 모듈의 패키지 지도와 모듈 경계 |

## 4. 그 밖의 문서

| 문서 | 책임 범위 (Responsibility) |
|------|---------------------------|
| [`gui/mod-fabric-1_21_1/README.md`](../gui/mod-fabric-1_21_1/README.md) | Dear ImGui 클라이언트 에디터의 진입점과 설계 원칙 |
| [`core/mod-fabric-1_21_1/README.md`](../core/mod-fabric-1_21_1/README.md) | Core Fabric 모듈 진입점과 아이콘 위치 |
| [`ai/logic/README.md`](../ai/logic/README.md) | AI 빌드 평가기(점수 편향 완화) |
| [`ai/logic/src/main/resources/ai/prompts/README.md`](../ai/logic/src/main/resources/ai/prompts/README.md) | AI 프롬프트 리소스 폴더 |
| [`ml/README.md`](../ml/README.md) | Minecraft 없이 모델을 만드는 오프라인 ML 작업 공간 |
| [MCP 브리지 실행 안내](../tools/mcp-bridge/README.md) | stdio 클라이언트 연결과 로컬 HTTP 서버 설정 |
| [`tools/audit/bp_audit.py`](../tools/audit/bp_audit.py) | Tree-Sitter Java AST·의존성 그래프 정적 감사 도구(전체/증분·baseline·JSON/Markdown)와 회귀 테스트(`test_bp_audit.py`) |
| [`tools/scripts/README.md`](../tools/scripts/README.md) | 자동화 스크립트 목록과 사용법 |
| [`AGENTS.md`](../AGENTS.md) · [`.agents/`](../.agents) | AI 에이전트 작업 규칙(모든 에이전트가 읽는 한 파일. `CLAUDE.md`는 이 파일을 불러오기만 함)과 필요할 때 읽는 스킬(빌드 관리 `bp-build`, GUI 점검, 문구·번역 `bp-i18n`, 디버깅 `bp-debugging`, 테스트 설계 `bp-testing`, 변경 리뷰 `bp-review`). Claude Code는 `.claude/skills/`만 읽으므로(gitignore 됨) 새 기기에서는 `New-Item -ItemType Junction -Path .claude\skills\<이름> -Target .agents\skills\<이름>`으로 연결합니다 |
