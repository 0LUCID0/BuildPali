# BuildPali 서버 관리 가이드

권한, 함께 쓰는 모드, 로그, 저장 파일을 서버 관리자 입장에서 정리한 문서입니다.

각 절 끝의 표는 그 절이 약속하는 동작(스펙 항목)입니다. `증거`는 그 동작을 확인하는 JUnit 테스트나 하네스 케이스이고, `관련 코드`의 첫 항목이 동작을 정하는 곳입니다.

---

## 권한

BuildPali는 Fabric Permissions API(`me.lucko:fabric-permissions-api` 0.3.1)로 권한을 묻습니다.
- 이 API는 Fabric 권한 모드(LuckPerms 등)가 공통으로 답하는 창구입니다.
- BuildPali jar 안에 들어 있으므로, 권한 모드가 없어도 따로 설치할 것이 없습니다.

**판정 규칙**
1. **권한 모드의 답:** 허용(true)이나 거부(false)를 답하면 그대로 따릅니다. 거부한 노드는 OP에게도 거부됩니다.
2. **설정 없음:** 아무 값이 없거나 권한 모드가 없으면, 아래 표의 OP 레벨로 판단합니다.

**서바이벌에서는 도구가 꺼집니다**

BuildPali 도구는 크리에이티브용입니다. 서바이벌·모험 모드 플레이어는 OP나 싱글플레이 월드 주인이어도 명령, 도구 아이템, 에디터를 쓸 수 없습니다.
- 나무 도끼와 나침반, 브러시를 묶은 아이템은 평범한 아이템으로 돌아갑니다. OP가 야생에서 만든 나무 도끼로도 나무를 캘 수 있습니다.
- `/bp`를 치면 크리에이티브 모드나 `buildpali.survival` 권한이 필요하다고 알려 줍니다.
- 서바이벌에서도 쓰게 하려면 권한 모드에서 `buildpali.survival`을 허용합니다. OP 레벨로는 열리지 않습니다. 이 권한은 게임 모드 제한만 풀며, `buildpali.edit` 같은 각 노드는 그대로 따로 확인합니다.
- `buildpali.*`를 허용한 그룹에는 `buildpali.survival`도 포함될 수 있습니다. 그 그룹의 서바이벌 사용을 막으려면 이 노드만 거부합니다.
- 크리에이티브와 관전 모드, 콘솔에는 이 제한이 없습니다. 별칭·변수·프리셋·서버 설정 관리도 게임 모드와 상관없습니다.

| 노드 | 기본 OP 레벨 | 대상 |
|---|---|---|
| `buildpali.survival` | 없음 (권한 모드로만 허용) | 서바이벌·모험 모드에서도 도구 쓰기 |
| `buildpali.config` | 4 | 서버 설정 바꾸기(`/bp system configuration`의 서버 항목, `/bp system reload`), 진단 보고서(`/bp system report`), AI 설정과 MCP 서버 켜기·끄기. 자기 편집 설정(`fast`, `output` 등)과 보기에는 필요 없음 |
| `buildpali.selection` | 2 | 선택 영역 (`/bp selection`) |
| `buildpali.edit` | 2 | 편집 (`/bp edit`)과 오브젝트 (`/bp object`) |
| `buildpali.navigate` | 2 | 이동 (`/bp navigate`), 나침반, 걷기·비행 속도 (`/bp system speed`) |
| `buildpali.generate` | 2 | 도형·생성 (`/bp generate`) |
| `buildpali.clipboard` | 2 | 클립보드 (`/bp clipboard`) |
| `buildpali.schematic` | 2 | 스키매틱 (`/bp schematic`) |
| `buildpali.brush` | 2 | 브러시와 묶은 도구 (`/bp tool`) |
| `buildpali.sculpt` | 2 | 조형 도구 |
| `buildpali.history` | 2 | 되돌리기 기록 (`/bp history`) |
| `buildpali.history.list.others` / `find.others` / `rollback.others` | 3 | 다른 플레이어의 기록 보기/찾기/되돌리기 |
| `buildpali.custom` | 2 | 별칭·매크로·전역 단축어 등 `/bp custom` 전체. 아래 별칭·단축어 노드는 이 노드도 있어야 쓸 수 있음 |
| `buildpali.alias.manage` | 2 | 다른 사람의 별칭을 지우고 실행하기. 자기 별칭은 `buildpali.custom`만으로 만들고 지움 |
| `buildpali.alias.global` / `unglobal` | 2 | 별칭 공개/해제 |
| `buildpali.alias.listall` | 2 | 모든 별칭 목록 |
| `buildpali.alias.admin` | 2 | 다른 플레이어 별칭 실행/관리 |
| `buildpali.blockentity.privileged` | 2 | 블록 엔티티 데이터를 그대로 쓰기(명령 블록의 명령, 표지판의 명령 클릭 등). 없으면 허용 목록과 값 검사를 거치며, AI가 실행한 명령은 이 노드와 상관없이 늘 거침 |
| `buildpali.args.global` | 2 | 전역 `$변수` 설정 |
| `buildpali.preset.manage` | 2 | 서버 공용 프리셋 팩 가져오기·내보내기·활성화·비활성화·삭제. 목록과 상세 정보는 권한 없이 조회할 수 있음 |
| `buildpali.editor` | 2 | 에디터 화면 열기 |
| `buildpali.ai` | 2 | AI 명령과 외부 프로그램 연결(`/bp ai mcp key`). 외부 프로그램은 허락한 플레이어의 권한을 넘지 못함. AI는 건축 명령만 실행할 수 있고, OP가 쓰더라도 `/op` 같은 서버 명령과 서버 설정은 실행하지 못함 |
| `buildpali.region.read` | 2 | 외부 프로그램이 월드의 블록을 읽기(주인에게 물음) |
| `buildpali.command` | 2 | 외부 프로그램이 `/bp` 명령을 실행하기(주인에게 물음). 명령마다 그 영역의 노드도 따로 확인함 |
| `buildpali.bypass.protection` | 4 | 땅 보호 건너뛰기 우회 |
| `buildpali.tutorial.apply` | 4 | 멀티플레이 튜토리얼 실제 월드 적용 |

LuckPerms 예:
```bash
/lp group builder permission set buildpali.edit true
/lp group builder permission set buildpali.history true
/lp user Steve permission set buildpali.edit false     # OP여도 편집 금지
/lp group builder permission set buildpali.survival true   # 서바이벌에서도 사용
```

실제 서버에서 시험한 권한 모드는 **LuckPerms 5.4.140**입니다. 명령 영역별 노드의 허용과 거부, `buildpali.survival`, 그룹별 한도가 접속 중인 플레이어에게 바로 적용되는 것을 확인했습니다. 다른 권한 모드는 확인하지 않았습니다.

### 노드 이름 바꾸기 (`config/buildpali/permissions.csv`)

서버가 이미 쓰는 노드 체계에 맞추려면 BuildPali 노드를 다른 이름으로 바꿀 수 있습니다. 한 줄에 `BuildPali 노드,서버 노드`입니다.
```csv
# BuildPali 노드,서버 노드
buildpali.edit,server.region.edit
buildpali.history,server.region.undo
```
- 서버를 시작할 때 읽습니다. `#`로 시작하는 줄과 형식이 맞지 않는 줄은 건너뜁니다.
- 바꾼 노드는 권한 모드에게 새 이름으로 묻습니다.

> 2026-10-06 이전에는 이 파일을 읽기만 하고 적용하지 않았습니다.

권한 판정은 2초 동안 캐시합니다(`-Dbp.perm.cache.ttl_ms=<밀리초>`로 변경, 최소 100). 권한 모드에서 바꾼 값은 늦어도 그 시간 안에 적용되며, 접속 중인 클라이언트 에디터의 잠금 표시(`permissions_summary` 패킷)도 2초마다 확인해 함께 갱신됩니다. AI·3D I/O·지형 모듈이 하는 검사(`buildpali.ai`, 3D I/O 모듈 명령의 `buildpali.schematic`, 지형 모듈의 `generate terrain`이 거는 `buildpali.generate`)는 모듈 쪽에서 한 번 더 같은 시간만큼 캐시하므로 최대 두 배까지 걸릴 수 있습니다.

- **싱글플레이:** 치트 허용을 꺼도 월드 주인은 크리에이티브 모드에서 에디터 열기와 모든 기능을 사용할 수 있습니다(권한 모드가 명시적으로 거부한 노드는 예외). LAN으로 접속한 다른 플레이어는 위 표의 OP 레벨·권한 모드 규칙을 따릅니다.

### 땅 보호 연동 (`landProtection`)

개인 땅·클레임 모드가 설치된 멀티플레이 서버에서는 편집이 남의 땅을 저절로 건너뜁니다. Common Protection API로 자기 땅을 알려 주는 모드와 Open Parties and Claims를 지킵니다. 서버 시작 로그의 `Land protection check` 줄에 연결된 모드가 나옵니다.

- **Open Parties and Claims**는 이 API를 쓰지 않아 그 모드의 공개 API로 따로 연결합니다. 모드 버전이 달라 연결하지 못하면 서버 로그와 관리자의 채팅에 알립니다.
- 실제 서버에서 시험한 모드는 **Flan 1.12.9**와 **Open Parties and Claims 0.34.1**입니다. 채우기·바꾸기·붙여넣기·도형·브러시·조각·스키매틱·재생성·물체 옮기기·되돌리기·다시 실행·엔티티 편집·`/bp navigate up`과, 주인 대신 편집하는 외부 AI가 남의 땅을 건너뛰는 것을 확인했습니다.
- **FTB Chunks, ItsOurs** 등 다른 모드는 확인하지 않았습니다.
- 엔티티 편집도 남의 땅을 건너뜁니다. `/bp run`으로 실행한 바닐라 명령은 채팅에 직접 친 것과 같아 땅 보호를 보지 않습니다.
- `config/buildpali-core.json` 또는 `/bp system configuration landProtection false`로 끕니다(기본값 `true`).
- 편집 대상 블록마다 권한을 검사해 남의 땅은 건너뛰고, 완료 시 건너뛴 개수를 알립니다. 건너뛴 블록은 실행 취소(`/bp history undo`) 기록에 남지 않습니다.
- `buildpali.bypass.protection`(기본 OP 레벨 4)이 있으면 건너뛰지 않고 모두 수정합니다.

---

## 서버와 플레이어의 버전

서버와 플레이어의 BuildPali 버전이 달라도 접속은 됩니다. 두 버전이 서로 통하지 않으면 그 플레이어는 에디터만 열 수 없고, 서버의 버전을 받을 곳을 안내받습니다. `/bp` 명령은 그대로 됩니다.

## 함께 쓰는 모드

| 모드 | 상태 | 비고 |
|---|---|---|
| Sodium 0.8.13 | 지원 | 개발 실행과 하네스가 항상 함께 돌림 |
| ScalableLux 0.1.0.1 | 지원 | 하네스의 빛 테스트 8개 통과. 빛 계산 메모리가 크게 줄어듦(아래) |
| WorldEdit 7.3.8 | 함께 설치 가능 | WorldEdit이 쓰는 명령 이름의 별칭은 `/bp <이름>`으로만 실행 |
| Litematica 0.19.61 | 파일 호환 | Litematica가 저장한 `.litematic`을 3D I/O 모듈이 읽음(하네스로 확인). BuildPali의 `.nbt`는 구조물 블록과 Litematica가 열 수 있음 |
| Moonrise 0.1.0-beta.15 | 기본 동작 확인 | 하네스의 빛·편집·자유 카메라 테스트, 넓은 편집 116/117 통과. Fabric API 0.110~0.115.x 필요 |

**ScalableLux 효과:** 보기 거리 32청크, 같은 장면에서 측정했습니다.
- 총 메모리 할당: 49.5GB → 24.7GB
- 빛 데이터 복사: 19.3GB → 0

**Moonrise:** 단계적으로 맞추고 있습니다.
- 확인한 것:
  - 빛 작업을 미루는 방법을 지원하지 않아 생기던 크래시를 고쳤습니다.
  - 자유 카메라 주변 청크가 Moonrise의 플레이어 청크 로더로 옵니다.
  - 빠른 편집의 빛이 일반 배치와 같습니다(섹션 채우기와 그 되돌리기 포함).
  - `setblocklight`/`setskylight`/`removelighting`이 Moonrise의 빛 저장 방식에서도 동작합니다.
- Fabric API는 0.110~0.115.x를 쓰세요. 더 낮으면 Moonrise가 필요로 하는 이벤트가 없고, 0.116 이상은 Moonrise와 충돌합니다.
- 아직 확인하지 않은 것: 지형 재생성 이외의 청크 기능(미리 생성, 종료 시 저장, 대규모 편집 중 청크 로딩).

부딪히는 지점과 처리 방법의 자세한 내용은 [모드 호환성](../MOD_COMPATIBILITY.md)에 있습니다.

---

## 되돌리기 기록의 보관

- 되돌리기 기록과 이름 붙인 스냅샷은 월드 폴더의 `buildpali/history`에 남습니다. 서버를 다시 켜도 플레이어는 이어서 되돌릴 수 있고, 월드를 복사하거나 백업하면 기록도 따라갑니다.
- 다시 켜기 전의 편집을 되돌릴 때는 지금 블록과 비교해, 그 뒤에 바뀐 칸은 두고 개수를 알려 줍니다. 서버가 갑자기 꺼져 월드가 일부만 저장됐어도 안전합니다.
- 기록 파일이 깨졌으면 그 편집만 이름을 알리고 건너뜁니다. 한 번 더 되돌리면 그 앞 편집으로 이어집니다.
- 스냅샷은 찍은 차원에서만 복원됩니다.
- `/bp system configuration`으로 정합니다.
  - `historyMaxDiskMb`(기본 1024): 모든 플레이어의 기록이 쓰는 디스크 한도입니다. 넘으면 오래된 것부터 잊습니다. 스냅샷은 따로 같은 한도까지 쓰고, 저절로 지워지지 않는 대신 새로 만들 수 없게 됩니다.
  - `historyKeepDays`(기본 30): 이보다 오래된 기록은 편집할 때와 월드를 열 때 잊습니다.
  - `historyMaxUndoCount`(기본 20): 플레이어마다 되돌릴 수 있는 편집 수입니다.
  - `historyPersistenceMode`를 `MEMORY`로 하면 디스크에 남기지 않습니다.

## 로그

- BuildPali 로그는 영역별 로거(`buildpali-<영역>`)로 나뉩니다.
- 평소에는 시작 요약 몇 줄만 남습니다.
- 문제를 볼 때는 실행 옵션으로 영역별 수준을 올립니다.
```bash
-Dbuildpali.log=edit:debug,history:trace     # *:debug 는 BuildPali 전체
```

**수준 기준**

| 수준 | 언제 |
|---|---|
| ERROR | 요청한 작업이 실패했거나 데이터를 잃을 수 있을 때 |
| WARN | 실패했지만 대체 동작으로 넘어갔을 때 |
| INFO | 세션당 몇 줄 |
| DEBUG | 사용자 조작 하나당 한 줄 |
| TRACE | 묶음, 청크, 틱 단위 |

---

## 저장 파일 (`config/`)

| 파일 | 내용 |
|---|---|
| `buildpali_aliases.json` | 플레이어 별칭(공개, 공유 포함) |
| `buildpali_args.json` | `$변수` |
| `buildpali/presets/` | 기본 별칭 프리셋 |
| `buildpali/alias_exports/` | 별칭 내보내기 파일 |
| `buildpali/selections.json` | 플레이어 선택 영역. 30일, 최대 1000명분 보관. 접속하면 복원 |
| `buildpali/permissions.csv` | 권한 노드 이름 바꾸기 |
| `buildpali-core.json`의 반경 한도 | `maxBrushRadius`(브러시 반경: 기본 64, 1~128), `maxShapeRadius`(한 번 클릭하는 도형: 기본 64, 최대 64), `maxBiomeRadius`(바이옴 브러시: 기본 64, 최대 256), `maxSearchRadius`(주변 탐색 반경: 기본 128, 1~512), `maxWorkloadRadius`(도구 채우기·쌓기 거리·개수: 기본 256, 1~512). `/bp tool brush`, `/bp tool bind flood`/`stacker`, `/bp near` 명령과 에디터의 슬라이더·Ctrl+휠은 접속한 서버의 이 값과 `maxSelectionVolume`·`clipboardMaxBlocks`·기록 개수에서 멈춥니다 |
| `buildpali/mcp/keys.json` | 허락한 외부 프로그램의 이름·주인·단계와 열쇠의 해시. 지우면 모든 연결이 끊김 |
| `buildpali/schematics/` | 설계도. 저장은 바닐라 구조물 `.nbt`. 3D I/O 모듈이 있으면 `.schem`, `.schematic`, `.litematic`도 읽음. `config/worldedit/schematics`의 파일도 목록에 함께 나옴(BuildPali에서 지우지 않음. `/bp schematic export`만 그 폴더에 씀) |

[상세 동작 명세](../../spec/USER_OPERATIONS.md#서버-관리-동작-명세)
