# BuildPali 서버 관리 가이드

> 최종 업데이트: 2026-12-05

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

> 2026-10-06 이전에는 존재하지 않는 API 메서드를 불러 권한 모드의 답이 무시됐고, 거부도 OP 레벨로 다시 허용됐습니다.

| 노드 | 기본 OP 레벨 | 대상 |
|---|---|---|
| `buildpali.sel` | 2 | 선택 영역 (`/bp sel`) |
| `buildpali.edit` | 2 | 편집 (`/bp edit`) |
| `buildpali.shape` | 2 | 도형 (`/bp shape`) |
| `buildpali.gen` | 2 | 생성 (`/bp gen`) |
| `buildpali.clip` | 2 | 클립보드 (`/bp clip`) |
| `buildpali.schem` | 2 | 스키매틱 (`/bp schem`) |
| `buildpali.brush` | 2 | 브러시 |
| `buildpali.sculpt` | 2 | 조형 도구 |
| `buildpali.terrain` | 2 | 지형 도구 |
| `buildpali.history` | 2 | 되돌리기 기록 (`/bp history`) |
| `buildpali.history.list.others` / `find.others` / `rollback.others` | 3 | 다른 플레이어의 기록 보기/찾기/되돌리기 |
| `buildpali.alias.manage` | 2 | 별칭 관리 |
| `buildpali.alias.global` / `unglobal` | 2 | 별칭 공개/해제 |
| `buildpali.alias.listall` | 2 | 모든 별칭 목록 |
| `buildpali.alias.admin` | 2 | 다른 플레이어 별칭 실행/관리 |
| `buildpali.args.global` | 2 | 전역 `$변수` 설정 |
| `buildpali.preset.manage` | 2 | 서버 공용 프리셋 팩 가져오기·내보내기·활성화·비활성화·삭제. 목록과 상세 정보는 권한 없이 조회할 수 있음 |
| `buildpali.editor` | 2 | 에디터 화면 열기 |
| `buildpali.ai` | 2 | AI 명령 |
| `buildpali.bypass.protection` | 4 | 땅 보호 건너뛰기 우회 |
| `buildpali.tutorial.apply` | 4 | 멀티플레이 튜토리얼 실제 월드 적용 |

LuckPerms 예:
```bash
/lp group builder permission set buildpali.edit true
/lp group builder permission set buildpali.history true
/lp user Steve permission set buildpali.edit false     # OP여도 편집 금지
```

| ID | 서술 | 증거 | 관련 코드 |
|---|---|---|---|
| ADM-PERM-01 | 권한 모드가 노드에 허용이나 거부를 답하면 OP 레벨과 상관없이 그 답을 따른다(거부한 노드는 OP에게도 거부) | `permissions.mod_answers_decide` | `PermissionService`, `BuildPaliCoreFabricMod`, `PermissionUtil` |
| ADM-PERM-02 | 권한 모드가 없거나 노드에 값이 없으면 그 노드의 기본 OP 레벨 이상인 플레이어만 허용한다 | `permissions.mod_answers_decide` | `PermissionService` |
| ADM-PERM-03 | 위 표의 각 명령 영역은 표의 노드를 표의 기본 OP 레벨로 검사한다 | 수동 | `PermissionService`, `SelCommands`, `EditCommands`, `BrushCommands` |

### 노드 이름 바꾸기 (`config/buildpali/permissions.csv`)

서버가 이미 쓰는 노드 체계에 맞추려면 BuildPali 노드를 다른 이름으로 바꿀 수 있습니다. 한 줄에 `BuildPali 노드,서버 노드`입니다.
```csv
# BuildPali 노드,서버 노드
buildpali.edit,server.region.edit
buildpali.history,server.region.undo
```
- 서버를 시작할 때 읽습니다. `#`로 시작하는 줄과 형식이 맞지 않는 줄은 건너뜁니다.
- 바꾼 노드는 권한 모드에게 새 이름으로 묻습니다.
- 예전 파일 이름 `permission_nodes.csv`가 있으면 그 파일을 먼저 씁니다.

> 2026-10-06 이전에는 이 파일을 읽기만 하고 적용하지 않았습니다.

권한 판정은 2초 동안 캐시합니다(`-Dbp.perm.cache.ttl_ms=<밀리초>`로 변경, 최소 100). 권한 모드에서 바꾼 값은 늦어도 그 시간 안에 적용되며, 접속 중인 클라이언트 에디터의 잠금 표시(`permissions_summary` 패킷)도 2초마다 확인해 함께 갱신됩니다. 지형·AI·3D I/O 모듈이 하는 검사(`buildpali.terrain`, `buildpali.ai`, 3D I/O 모듈 명령의 `buildpali.schem`)는 모듈 쪽에서 한 번 더 같은 시간만큼 캐시하므로 최대 두 배까지 걸릴 수 있습니다.

- **싱글플레이:** 치트 허용을 꺼도 월드 주인은 에디터 열기와 모든 기능을 사용할 수 있습니다(권한 모드가 명시적으로 거부한 노드는 예외). LAN으로 접속한 다른 플레이어는 위 표의 OP 레벨·권한 모드 규칙을 따릅니다.

| ID | 서술 | 증거 | 관련 코드 |
|---|---|---|---|
| ADM-PERM-04 | `permissions.csv`에서 바꾼 노드는 권한 모드에게 새 이름으로 묻고, 그 답이 허용/거부를 정한다 | `permissions.mod_answers_decide` | `PermissionService`, `PermissionMapper` |
| ADM-PERM-05 | `permissions.csv`는 서버 시작 때 읽으며, `permission_nodes.csv`가 있으면 그 파일을 먼저 쓰고, 주석과 잘못된 줄은 건너뛴다 | `PermissionMapperTest` | `PermissionMapper`, `CoreLifecycleBootstrap` |
| ADM-PERM-06 | 권한 판정은 `bp.perm.cache.ttl_ms`(기본 2000, 최소 100) 동안 캐시되어, 권한 모드에서 바꾼 값이 그 시간 안에 적용된다 | 수동 | `PermissionService`, `PermissionUtil` |
| ADM-PERM-07 | 클라이언트 에디터는 서버가 보낸 권한 요약에 따라 허용되지 않은 기능을 잠그고, 서버는 접속 중 2초마다 요약을 다시 계산해 바뀌었을 때 보낸다 | `ui.permission_lock_gate` | `PermissionSyncService`, `ClientPermissionStore` |
| ADM-PERM-08 | 싱글플레이 월드 주인은 치트 설정과 상관없이 OP 레벨 4 이하 노드가 모두 허용되고, 권한 모드가 명시적으로 거부한 노드만 막힌다 | 수동 | `PermissionService` |

### 땅 보호 연동 (`landProtection`)

개인 땅·클레임 모드(Common Protection API 지원 모드: Flan, FTB Chunks, ItsOurs 등)가 설치된 멀티플레이 서버에서 남의 땅을 수정하지 않도록 편집 범위를 자동으로 잘라 낼 수 있습니다.

- `config/buildpali-core.json` 또는 `/bp sys config landProtection true`로 켭니다(기본값 `false`).
- 켜면 편집 대상 블록마다 권한을 검사해 남의 땅은 건너뛰고, 완료 시 건너뛴 개수를 알립니다. 건너뛴 블록은 실행 취소(`/bp undo`) 기록에 남지 않습니다.
- `buildpali.bypass.protection`(기본 OP 레벨 4)이 있으면 건너뛰지 않고 모두 수정합니다.

| ID | 서술 | 증거 | 관련 코드 |
|---|---|---|---|
| ADM-LAND-01 | `landProtection`은 기본 꺼져 있고, `buildpali-core.json`이나 `/bp sys config landProtection true`로 켠다 | 수동 | `BuildPaliConfig`, `SysConfig`, `FabricLandProtectionService` |
| ADM-LAND-02 | 켜져 있으면 편집이 플레이어가 수정할 수 없는 블록을 건너뛰고 그 개수를 세며, 건너뛴 블록은 되돌리기 기록에 넣지 않는다 | `LandProtectionGuardTest` | `LandProtectionGuard`, `FabricLandProtectionService`, `FabricWorldAccess` |
| ADM-LAND-03 | `buildpali.bypass.protection`이 있는 플레이어의 편집은 땅 보호로 건너뛰지 않는다 | 수동 | `FabricLandProtectionService`, `PermissionService` |

---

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

| ID | 서술 | 증거 | 관련 코드 |
|---|---|---|---|
| ADM-MOD-01 | WorldEdit과 함께 설치하면 WorldEdit이 이미 가진 명령 이름의 BuildPali 별칭은 루트 명령으로 등록하지 않고 `/bp <이름>`으로만 실행된다 | 수동 | `DynamicRootCommandManager` |
| ADM-MOD-02 | Litematica가 저장한 `.litematic`을 3D I/O 모듈이 블록 상태와 상자 내용까지 읽는다 | `schem.reads_real_litematic` | `LitematicIO` |
| ADM-MOD-03 | BuildPali가 저장한 `.nbt`는 게임의 구조물 코드가 블록 방향과 상자 내용을 유지해 놓는다 | `schem.vanilla_places_our_nbt` | `SchematicManagerState` |

---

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

| ID | 서술 | 증거 | 관련 코드 |
|---|---|---|---|
| ADM-LOG-01 | `-Dbuildpali.log=<영역>:<수준>,…`은 그 영역의 `buildpali-<영역>` 로거를 그 수준으로 올려 게임 로그와 콘솔에 남기고, `*`는 BuildPali 로거 전체에 적용된다 | 수동 | `LogLevels` |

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
| `buildpali-core.json`의 반경 한도 | `maxBrushRadius`(드래그로 칠하는 브러시: 지형·구·지형지물·구조물, 기본 24, 1~128), `maxShapeRadius`(한 번 클릭하는 도형, 기본 64, 최대 64), `maxBiomeRadius`(바이옴 브러시, 기본 64, 최대 256). 에디터의 슬라이더와 Ctrl+휠은 접속한 서버의 이 값과 `maxSelectionVolume`·`clipboardMaxBlocks`·기록 개수에서 멈춥니다. `/bp tool brush …` 명령은 이 한도가 아니라 명령마다 정한 범위를 씁니다 |
| `buildpali/schematics/` | 설계도. 저장은 바닐라 구조물 `.nbt`. 3D I/O 모듈이 있으면 `.schem`, `.schematic`, `.litematic`도 읽음. `config/worldedit/schematics`의 파일도 목록에 함께 나옴(BuildPali에서 지우지 않음. `/bp schem export`만 그 폴더에 씀) |

| ID | 서술 | 증거 | 관련 코드 |
|---|---|---|---|
| ADM-CFG-01 | `selections.json`은 최근 30일 안에 저장된 플레이어 선택만, 최신 1000명분까지 남기고 나머지는 버린다 | `SelectionPersistenceKeepTest` | `SelectionPersistenceService` |
| ADM-CFG-02 | 반경 한도는 `maxBrushRadius` 1~128(기본 24), `maxShapeRadius` 1~64(기본 64), `maxBiomeRadius` 1~256(기본 64)로 잘리고, 에디터가 보내는 편집은 이 한도에 맞춰진다 | 수동 | `BuildPaliConfig`, `EditLimits`, `EditorBrushActionDispatcher` |
| ADM-CFG-03 | `config/worldedit/schematics`의 설계도도 BuildPali 설계도 목록에 나오고 불러올 수 있으며, BuildPali에서 그 폴더의 파일을 지우지는 않는다 | `schem.worldedit_interop` | `SchematicManagerState` |
