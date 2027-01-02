# AI 에이전트 · 플래너 · MCP 서버

> AI 기능은 아직 준비 중입니다. 명령과 설정이 바뀔 수 있습니다.

AI 모듈을 함께 설치하면, 짓고 싶은 것을 말로 적었을 때 BuildPali가 `/bp` 명령으로 바꿔 지어 줍니다. 먼저 모델을 연결하세요: [AI 모델 연결하기](LOCAL_LLM_GUIDE.md).

---

## 1. 건축 부탁하기

```bash
/bp ai agent "2층 참나무 집을 지어줘"     # 계획을 세워 보여 줌
/bp ai approve                            # 승인하고 짓기
/bp ai reject                             # 계획 버리기
```

- 승인하기 전에는 아무것도 짓지 않습니다. 묻지 않고 바로 짓게 하려면 `/bp ai configuration autoexecute on`을 쓰고, `buildpali.ai.autoexecute` 권한도 있어야 합니다.
- AI는 내가 쓸 수 있는 `/bp` 명령만 씁니다. `/op` 같은 서버 명령은 실행하지 못합니다.
- 정해진 곳에만 짓게 하려면 먼저 영역을 선택하세요.
- 짓지 않고 묻기만 하려면 `/bp ai chat "심층암에 어울리는 블록은?"`처럼 씁니다.

크기, 재료, 자리를 짧고 정확하게 적을수록 잘 됩니다.

---

## 2. AI가 지은 것 되돌리기

```bash
/bp ai history undo          # AI가 마지막으로 지은 것 전부
/bp ai history undo 3        # 마지막 AI 명령 세 개 (1~50)
/bp ai history redo          # 되돌린 것을 다시 실행
/bp ai history list          # 최근 AI 명령
/bp ai history clear         # 목록 비우기
```

목록은 사람마다 따로이고 명령 100개까지 남습니다. AI의 편집은 보통 기록에도 있어서 `/bp history undo`로도 되돌릴 수 있습니다.

---

## 3. 큰 건축을 단계로 나누기

```bash
/bp ai plan start "언덕 위 망루와 안뜰 담장"
/bp ai plan refine "지붕은 심층암 타일로"     # 계획 고치기
/bp ai plan finalize                          # 계획 확정
/bp ai plan execute                           # 지금 단계 짓기
/bp ai plan next                              # 다음 단계로
/bp ai plan status                            # 어디까지 왔는지
/bp ai plan auto on                           # 단계를 이어서 자동으로
```

벽이나 지붕처럼 한 부분만 맡기려면 모듈 하나를 실행하고, 여러 부분을 차례로 맡기려면 파이프라인을 실행합니다.

```bash
/bp ai module list
/bp ai module run <id> <목표>
/bp ai pipeline list
/bp ai pipeline run <프리셋> <목표>
```

`/bp ai evaluate`는 선택한 건축물을 평가합니다.

---

## 4. 다른 프로그램 연결하기 (MCP 서버) { #mcp }

Claude Desktop, Cursor 같은 AI 프로그램이나 직접 만든 도구가 MCP로 연결해 함께 지을 수 있습니다. 연결한 프로그램은 자기 이름을 가진 다른 플레이어처럼 움직이고, 허락한 사람(주인)보다 많은 일을 하지 못하며, 주인이 게임에 있을 때만 움직입니다.

```bash
/bp ai mcp start                       # 이 컴퓨터에서 오는 연결만 받기 (포트 25580)
/bp ai mcp key add cursor propose      # 프로그램 허락. 열쇠는 이때 한 번만 보임 (눌러서 복사)
/bp ai mcp key list                    # 내가 허락한 프로그램
/bp ai mcp key level cursor selection  # 단계 바꾸기
/bp ai mcp proposals                   # 승인을 기다리는 제안
/bp ai mcp apply 1                     # 제안을 승인하고 짓기
/bp ai mcp reject 1                    # 거절
/bp ai mcp undo cursor                 # 그 프로그램의 마지막 편집 되돌리기
/bp ai mcp key remove cursor           # 연결 끊기
/bp ai mcp stop
```

| 단계 | 스스로 하는 일 |
|---|---|
| `look` | 블록을 읽기만 함 |
| `propose` (기본) | 편집을 제안하고, 내가 승인하면 적용 |
| `selection` | 내가 선택한 영역 안에서는 스스로 편집하고, 밖은 제안 |
| `owner` | 내가 할 수 있는 만큼 스스로 편집 |

연결을 끊기 전에 되돌릴 편집이 있으면 먼저 되돌리세요. 끊은 뒤에는 이름으로 찾을 수 없습니다.

---

## 문제 해결 { #troubleshooting }

- **아무 일도 일어나지 않거나 API 키를 달라고 함**: `/bp ai status`로 연결을 확인하고 [AI 모델 연결하기](LOCAL_LLM_GUIDE.md)의 문제 해결을 보세요.
- **계획이 마음에 들지 않음**: `/bp ai reject` 뒤에 크기와 재료를 적어 다시 부탁하세요.
- **잘못 지음**: `/bp ai history undo`.

## 관련 문서

- [AI 모델 연결하기](LOCAL_LLM_GUIDE.md)
- [서버 관리 가이드](../user-guides/SERVER_ADMIN_GUIDE.md): `buildpali.ai` 권한
- [설계도 · 기록 가이드](../user-guides/SCHEMATIC_AND_HISTORY_GUIDE.md): 되돌리는 다른 방법
- [명령 안내](../user-guides/COMMAND_GUIDE.md): `/bp ai` 명령 전체
