# BuildPali MCP 서버 설계 (제안)

> 상태: `ai:logic` v1 어댑터·스키마·HTTP/Bearer 전송·제안/승인·stdio-to-HTTP 브리지(`McpStdioBridge`, `tools/mcp-bridge/`)·로컬 트레이스 옵트인/필터(`McpTraceRecorder`, `McpTraceDatasetFilter`, `McpGoldenEvaluationTest`), `ai:mod-fabric-1_21_1` 런타임 배선(`/bp ai mcp status|start|stop|proposals|approve|apply|reject|trace`, `FabricMcpService`, `FabricMcpWorldAccess`, `FabricMcpCoreServices`), S2C 고스트 블록 미리보기(`FabricMcpGhostBridge`), 인게임 종단 하네스(`mcp.propose_ghost_apply_and_reject`) 구현 및 실게임 검증 완료(2026-11-19). 파인튜닝·평가 세트 확장은 [ROADMAP](../../ROADMAP.md)을 따릅니다.

## 목적

지금의 `/bp ai`는 BP가 LLM을 직접 부릅니다. 이 문서의 설계는 방향을 뒤집어, **BP가 MCP 서버가 되고 모델(에이전트)이 BP의 도구를 호출하는** 구조입니다.
- 어떤 모델을 쓸지는 사용자가 고르는 설정이 됩니다. 로컬 모델(Ollama 등)이든 원격 고성능 모델이든 같은 서버에 붙습니다.
- 보안 경계는 BP가 맡습니다. 모델이 어디서 돌든 권한, 되돌리기, 승인, 데이터 최소화 규칙이 똑같이 적용됩니다.
- 도구 호출 기록은 나중에 평가 세트 확장과 파인튜닝 데이터가 됩니다([ROADMAP](../../ROADMAP.md) 8번).

## 원칙

1. **기존 계약 위에 얹기:** 도구는 `:api`의 `CoreServices`(`SelectionAccess`, `ClipboardAccess`, `HistoryService`, `BatchQueue`, `CommandRegistry`) 위의 얇은 어댑터입니다. 편집 로직을 새로 만들지 않습니다. 이미 촘촘히 테스트된 core/logic을 그대로 씁니다.
2. **명령과 같은 권한:** 도구 하나는 그에 대응하는 `/bp` 명령과 같은 권한 노드(`buildpali.edit`, `buildpali.history` 등, [서버 관리 가이드](../user-guides/SERVER_ADMIN_GUIDE.md))를 요구합니다. AI라서 더 많이 할 수는 없습니다.
3. **모든 쓰기는 되돌릴 수 있게:** 쓰기 도구는 `EditSession`과 히스토리를 거칩니다. 히스토리 출처(source id)는 프로그램마다 달라서, 그 프로그램이 한 작업만 골라 되돌릴 수 있습니다.
4. **미리보기 후 승인(기본값):** 쓰기 도구는 먼저 제안(proposal)을 만들고 고스트 미리보기로 보여 줍니다. 사람이 승인해야 적용됩니다. 승인 없이 할 수 있는 범위는 주인이 프로그램마다 단계로 정합니다([CMD-AI-MCP-05](../../spec/USER_OPERATIONS.md)).
5. **데이터 최소화:** 읽기 도구는 요청한 영역만, 크기 한도 안에서 요약해 돌려줍니다. 월드 전체, 플레이어 목록, 채팅은 내보내지 않습니다.

## 도구 (v1 초안)

| 도구 | 종류 | 대응 | 비고 |
|------|------|------|------|
| `selection.get` / `selection.set` | 읽기 / 쓰기(상태) | `SelectionAccess` | 선택은 월드를 바꾸지 않으므로 승인이 필요 없음 |
| `region.read` | 읽기 | `WorldView`, `WorldVoxelReader` | 영역의 블록 요약(팔레트와 개수, 높이맵). 부피 한도 |
| `region.inspect` | 읽기 | 분석기(구조 무결성 등) | 기존 평가기를 읽기 도구로 노출 |
| `edit.propose` | 쓰기(제안) | `BatchQueue` | 블록 변경 목록이나 명령을 받아 제안과 미리보기를 만듦. 변경 수와 영역을 돌려줌 |
| `edit.apply` / `edit.discard` | 쓰기 | `EditSession` | 승인된 제안만 적용. 승인 전 호출은 거절 |
| `clipboard.copy` / `clipboard.paste` | 읽기 / 쓰기(제안) | `ClipboardAccess` | 붙여넣기는 `edit.propose`와 같은 승인 흐름 |
| `history.list` / `history.undo` | 읽기 / 쓰기 | `HistoryService` | 그 프로그램의 편집만 대상 |
| `command.list` / `command.run` | 읽기 / 쓰기(제안) | `/bp` 명령은 게임의 명령 해석기(`FabricMcpCommandRunner`), 그 밖은 `CommandRegistry` | 명령 명세(`CommandSpec`, `ArgumentSpec`)에서 도구 스키마를 자동으로 만듦. 쓰기 명령은 제안으로 감쌈 |

`command.*`는 기존 `/bp` 명령 전체를 별도 코드 없이 노출하는 통로입니다. 위의 전용 도구들은 모델이 자주 쓰는 작업을 명확한 스키마로 제공하는 것이고, 둘이 같은 권한과 승인 규칙을 따릅니다.

## 권한과 한도

- **프로그램 단위 신원:** 연결하는 프로그램마다 열쇠와 주인(플레이어)이 있습니다. 게임 안에서는 `OwnedBuilder`라는 대리 플레이어로 움직여 선택·클립보드·기록이 따로이고, 권한·땅 보호·한도는 요청할 때마다 주인에게 묻습니다. 사람과 같은 편집 경로를 쓰므로 AI가 아닌 도구도 같은 방식으로 연결합니다.
- **작업량 한도:** 제안 하나당 최대 블록 수와 최대 영역은 서버 설정의 작업량 제한을 따르고, AI용 한도를 따로 더 낮게 둘 수 있습니다.
- **영역 제한:** `selection` 단계는 주인이 지금 선택한 영역 안에서만 스스로 씁니다. 땅 보호와 같은 검사로 칸마다 막으므로 명령으로도 넘지 못합니다.
- **속도 제한:** 세션별 호출 수에 상한을 둡니다.

## 전송과 인증

- **전송:** MCP의 Streamable HTTP를 `127.0.0.1`에 엽니다(기본값 꺼짐, 포트 설정 가능). 게임 서버 프로세스 안에서 돌기 때문에 stdio는 쓰지 않습니다. stdio만 지원하는 클라이언트를 위해서는 HTTP로 중계하는 작은 실행 파일을 둡니다.
- **인증:** 요청의 `Authorization: Bearer <열쇠>`로 어느 프로그램인지 압니다. 열쇠는 만들 때 한 번만 보여 주고 `keys.json`에는 해시만 둡니다. 이 컴퓨터 밖에서는 연결할 수 없습니다.
- **프로토콜 버전:** 구현을 시작할 때 최신 MCP 명세 버전에 맞추고, 그 버전을 서버 정보에 표시합니다.

## 도구 스키마 버전

- 도구 이름과 인자 스키마에 버전(`v1`)을 매기고, 서버 정보에 표시합니다.
- 호환이 깨지는 변경은 새 버전으로만 합니다. 기록과 파인튜닝 데이터가 스키마에 묶이기 때문입니다.
- 스키마는 코드에서 생성하고, 생성된 스키마를 저장소에 고정 파일로 둡니다. 계약 테스트가 고정 파일과 비교해, 스키마가 모르게 바뀌면 실패하게 합니다.

## 기록 (로드맵의 평가 세트·파인튜닝 항목과 연결)

- 기록 단위는 요청, 맥락 요약, 도구 호출 순서, 결과, 사람의 반응(승인/거절/undo)입니다.
- 기본으로 로컬에만 저장합니다. 학습에 쓰는 것은 옵트인입니다. 플레이어 이름, 서버 주소, 채팅은 기록하지 않습니다.

## 테스트

- **도구 어댑터:** 게임 없이 단위 테스트합니다. 가짜 `WorldAccess`로 제안, 승인, 적용, undo 흐름을 확인합니다.
- **권한:** 권한이 없는 신원은 모든 쓰기 도구에서 거절되는지 확인합니다.
- **스키마 계약 테스트:** 위의 고정 파일과 비교합니다.
- **종단 테스트:** 게임 안 하네스에 MCP 클라이언트 시나리오를 추가합니다.

## 정하지 않은 것

- 클라이언트 쪽 단독 실행(싱글플레이)에서 서버를 어디에 띄울지: 통합 서버 안에 띄울지, 클라이언트 모드로 따로 둘지
- 기존 `/bp ai` 파이프라인의 처리: 유지할지, MCP 클라이언트로 다시 쓸지
