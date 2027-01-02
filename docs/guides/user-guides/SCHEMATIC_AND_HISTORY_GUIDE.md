# 설계도 · 기록 가이드 (`schematic` · `history`)

`/bp schematic`은 클립보드와 오브젝트를 파일이나 한 줄 공유 코드로 저장·교환하고 시공을 검증하는 카테고리이고, `/bp history`는 종류별·분기형 되돌리기, 멀티플레이 안전 되돌리기, 묶음 편집, 스냅샷, 플레이어 롤백까지 지원하는 안전한 복구 카테고리입니다.

---

## 1. 설계도 파일과 공유 (`/bp schematic`)

<div class="bp-symmetry" markdown>
<div class="bp-sym-col" markdown>
<span class="bp-sym-badge bp-sym-badge--cli">:material-console: CLI · 명령어 (/bp)</span>

```bash
/bp schematic save watchtower
/bp schematic load watchtower
/bp schematic paste watchtower -a
/bp schematic export watchtower overwrite=true
/bp schematic code watchtower
```
</div>
<div class="bp-sym-col" markdown>
<span class="bp-sym-badge bp-sym-badge--gui">:material-monitor-dashboard: GUI · 우측 Library 도크</span>

설계도·클립보드·기록 탭, 썸네일 브라우저, 3D/설계도 내보내기, 검색을 한 패널에서 다루며 OS 클립보드의 공유 코드(`bpstruct1:...`)도 자동 감지합니다.

<div class="bp-sym-scroll" markdown>
![빌드빨리 에디터 우측 도크 Library / Schematics 패널](../../assets/images/shot-editor-blueprints.png#only-dark)
![빌드빨리 에디터 우측 도크 Library / Schematics 패널](../../assets/images/shot-editor-blueprints-light.png#only-light)
</div>
</div>
</div>

### 1.1 지원 파일 형식과 호환성

기본 Core 모듈만으로 바닐라 구조물(`.nbt`)과 오브젝트(`.bpobj`)를 다루며, 선택 모듈 **3DIO(`buildpali-3dio`)**를 설치하면 WorldEdit·FAWE·Axiom·Litematica·MCEdit 파일까지 통합 지원합니다.

| 형식 | 출처 / 호환 대상 | 읽기 | 쓰기 | 필요 모듈 | 특징 |
|---|---|---|---|---|---|
| `.nbt` | 바닐라 구조물 블록 · `/place template` | O | O (`/bp schematic save`) | Core | **기본 저장 형식**. 구·원기둥·올가미 등 비직육면체 선택의 모양 안쪽 칸만 보존 |
| `.bpobj` | 빌드빨리 오브젝트 | O | O (`save <이름> from=object`) | Core | 오브젝트 원본 블록과 변환 상태 보존 |
| `.schem` | WorldEdit · FAWE · Axiom (Sponge v1~v3) | O | O (v3, `/bp schematic export`) | 3DIO | 직육면체 상자 형식. WorldEdit 폴더 파일도 목록에 자동 표시(읽기 전용) |
| `.litematic` | Litematica | O | X | 3DIO | 모든 영역(Regions)을 읽으며 공기 칸 제외 |
| `.schematic` | MCEdit 구형 설계도 | O | X | 3DIO | 과거 숫자 블록 ID를 최신 블록 상태로 자동 매핑 |

서버에서 읽을 수 있는 형식은 `/bp schematic formats`로 확인하세요. `/bp schematic list`에는 WorldEdit 폴더의 파일도 표시됩니다. 이 파일은 목록에서 불러올 수 있지만 삭제할 수 없습니다.

### 1.2 저장 · 불러오기 · 내보내기 · 정리

| 명령 | 동작 | 예시 |
|---|---|---|
| `/bp schematic save <이름> [from=object]` | 활성 클립보드(또는 오브젝트)를 `config/buildpali/schematics/`에 저장 | `/bp schematic save watchtower` |
| `/bp schematic load <이름>` | 설계도를 클립보드로 불러오고 GUI 유령 미리보기 갱신 | `/bp schematic load watchtower` |
| `/bp schematic paste <이름> [옵션]` | 불러오기와 붙여넣기를 한 번에 실행 (옵션은 `/bp clipboard paste`와 같음: `-a` 공기 제외, `corner=true` 모서리 기준, `-o` 원위치) | `/bp schematic paste watchtower -a` |
| `/bp schematic list` | 저장된 설계도 및 WorldEdit 폴더 파일 목록 | `/bp schematic list` |
| `/bp schematic info <이름>` | 설계도 또는 `.bpobj`의 크기·블록 수 확인 | `/bp schematic info watchtower` |
| `/bp schematic materials [이름]` | 클립보드 또는 설계도 파일의 전체 재료 명세표 출력 | `/bp schematic materials watchtower` |
| `/bp schematic move <이름> <폴더>` | 설계도를 하위 폴더로 이동·정리 | `/bp schematic move watchtower medieval/towers` |
| `/bp schematic export <이름> [overwrite=true]` | WorldEdit 폴더에 `.schem`(v3)로 내보내기 (3DIO 필요) | `/bp schematic export watchtower overwrite=true` |
| `/bp schematic delete <이름>` | 저장된 설계도 파일 삭제 | `/bp schematic delete watchtower` |

### 1.3 폴더 랜덤 배치 (`loadall`) — 숲·바위·소품 변형 찍기

비슷한 나무 5종이나 중세 집 3종을 한 폴더에 저장해 두면, 붙여넣을 때마다 **무작위로 하나씩 골라 자연스럽게 배치**합니다.

```bash
# 1. 폴더 안의 설계도를 묶음으로 불러오기
/bp schematic loadall pine_trees

# 2. 붙여넣기나 클립보드 브러시로 찍을 때마다 매번 다른 변형이 놓임!
/bp tool brush clipboard
/bp clipboard paste -a

# 3. 묶음에서 특정 파일만 빼거나 전체 비우기
/bp schematic unload pine_trees/tree_01
/bp schematic clear
```

### 1.4 공유 코드 (`schematic code`) — 파일 전송 없이 복붙 공유

```bash
/bp schematic code watchtower
```

실행하면 `bpstruct1:...` 형태의 압축 문자열이 생성되며, 채팅 링크를 눌러 복사한 뒤 메신저나 디스코드로 보낼 수 있습니다. 상대방이 그 코드를 복사한 채 빌드빨리 에디터를 열면 OS 클립보드에서 공유 코드를 자동 감지해 라이브러리와 클립보드로 원클릭 설치할 수 있습니다.

### 1.5 시공 검증 (`schematic verify`, 3DIO)

서바이벌이나 팀 건축에서 설계도대로 정확히 지어졌는지 빠진 블록과 잘못 놓인 블록을 검사합니다. 결과는 에디터가 색으로 그리므로 내 게임에도 모드가 있어야 합니다.

```bash
/bp schematic verify start watchtower at=100,64,200
/bp schematic verify status
/bp schematic verify stop
```

---

## 2. 기록 · 분기형 되돌리기 · 스냅샷 · 롤백 (`/bp history`)

### 2.1 종류별 되돌리기와 다시 실행

빌드빨리는 **블록 편집(`block`), 선택 변경(`selection`), 클립보드(`clipboard`), 도구 설정(`tool`)**의 네 가지 기록 줄기를 분리해 보관합니다.

```bash
# 기본: 가장 최근 작업을 종류 자동 판별해 되돌리기 / 다시 실행
/bp history undo
/bp history redo

# 종류와 횟수 지정 (1..1000)
/bp history undo block 3            # 블록 편집만 3회 되돌리기
/bp history undo selection          # 잘못 잡은 선택 영역만 직전으로 복원
/bp history undo clipboard          # 실수로 덮어쓴 클립보드 복원
/bp history undo tool               # 바꾼 브러시 설정 복원
/bp history undo all 5              # 종류 무관하게 5회 되돌리기

# 목록·요약·마지막 편집의 블록 증감 분포 확인
/bp history list
/bp history info
/bp history distribution
/bp history clear block             # 종류별 기록 비우기 (all|block|selection|clipboard|tool)
```

### 2.2 멀티플레이 안전 되돌리기 (타인 작업 보호)

- `/bp history undo`는 내 편집을 되돌립니다. 나중에 다른 사람이 바꾼 칸은 그대로 두고 그 수를 알려 줍니다. 그 사람도 되돌리면 두 편집 전의 블록이 돌아옵니다.
- `/bp history redo`는 새 편집처럼 적용됩니다. 다른 사람의 블록을 덮으면 그 수를 알려 줍니다. 다시 되돌리면 덮어쓴 블록이 돌아옵니다.
- 이 보호는 기록에 남는 편집에 적용됩니다. 손으로 직접 놓거나 캔 블록은 보호되지 않을 수 있습니다.

큰 편집이 겹치면 어느 칸을 남길지 확인하는 데 시간이 걸립니다. 서버는 계속 동작하지만 다른 편집은 되돌리기가 끝날 때까지 기다립니다. 그동안 기록 목록에는 되돌리기 전 상태가 보입니다.

### 2.3 분기형 기록 (`history branch`) — 되돌린 뒤 새 편집해도 과거 유지

세 단계를 되돌리고 다른 시안을 만들어도 취소한 세 단계는 별도 분기로 남습니다. 목록에서 번호를 확인하고 원하는 분기로 전환하세요.

```bash
# 보존된 실행 취소 분기 목록 보기
/bp history branch list

# 이전 분기로 전환해 취소했던 시안 다시 불러오기
/bp history branch use 2
```

### 2.4 묶음 편집 (`history compound`)과 클립보드 슬롯 (`history clipboard`)

```bash
# 여러 명령을 실행 취소 1회 단위로 묶기
/bp history compound start gate_frame
/bp edit walls stone_bricks
/bp edit overlay mossy_stone_bricks
/bp history compound end

# 이전에 복사했던 클립보드 슬롯으로 복귀
/bp history clipboard list
/bp history clipboard use 2
```

### 2.5 영역 스냅샷 (`history snapshot`)

이름을 생략하면 `default`로 저장합니다. `use`로 스냅샷을 고르고 `restore`로 찍은 차원에서 복원하세요. 같은 차원의 현재 선택 영역과 겹치면 겹친 부분만 복원합니다. 시각으로 고르기 전에 시간대를 확인하세요.

지붕 디자인 A안과 B안을 비교하거나 대규모 변형 실험을 하기 전, 현재 선택 영역을 스냅샷으로 찍어 둡니다.

```bash
# 현재 선택 영역을 이름으로 저장 (생략 시 default)
/bp history snapshot save before_roof

# 목록 확인 · 선택 · 복원 (찍은 차원에서만 복원)
/bp history snapshot list
/bp history snapshot use before_roof
/bp history snapshot restore before_roof

# 시각 기준 선택 및 시간대 설정
/bp history timezone Asia/Seoul
/bp history snapshot before 2026-12-01T18:00
/bp history snapshot after 2026-12-01T12:00

# 삭제
/bp history snapshot delete before_roof
```

### 2.6 주변 편집 추적과 롤백 (`find` · `rollback` · `rerun`)

누가 언제 이 구역을 수정했는지 추적하고, 특정 플레이어나 작업 ID의 변경만 깔끔하게 롤백합니다. 다른 플레이어의 기록 조회·롤백에는 OP 레벨 3 또는 `buildpali.history.*.others` 권한이 필요합니다.

```bash
# 최근 30분 동안 내 주변 반경 20칸에서 일어난 편집 추적 (결과에 바로 롤백 링크 표시)
/bp history find 30 20

# 특정 플레이어의 최근 15분 편집을 반경 30칸 안에서 롤백 (선택 영역은 inselection=true)
/bp history rollback Steve 15 30

# 특정 비동기 작업 ID의 편집만 정확히 롤백
/bp history rollback job 12

# 실수로 롤백했다면 원래 편집을 그대로 재적용
/bp history rerun Steve 15 30
```

롤백과 재적용 자체도 실행한 사람의 기록에 남으므로 `/bp history undo`로 다시 취소할 수 있습니다. 큰 롤백은 되돌리기처럼 진행을 보여 주고 `/bp system job cancel`로 멈출 수 있습니다. 한 번에 계산하기에 너무 크면 바꾸지 않고 알려 주니, 반경을 주거나 분을 줄이세요.

---

## 3. 자주 겪는 문제 해결

??? warning "`.schem`이나 `.litematic` 파일이 목록에 뜨지 않거나 열리지 않아요"
    `.schem`, `.litematic`, `.schematic` 형식은 선택 모듈 **`buildpali-3dio`**가 필요합니다. `/bp schematic formats`를 실행해 현재 서버에 로드된 형식을 확인하세요.

??? warning "엔티티가 포함된 설계도를 불러왔는데 TNT 수레나 명령 블록이 빠졌어요"
    보안을 위해 파일에서 불러오는 위험 블록 엔티티·엔티티(명령 블록, 명령 표지판, TNT 등)는 `buildpali.blockentity.privileged` 권한이 있어야 그대로 배치됩니다.

??? warning "스냅샷을 복원하려는데 다른 차원이라며 거절돼요"
    스냅샷은 찍은 차원(오버월드·네더·엔드)의 좌표를 기록합니다. 실수로 다른 차원에 덮어쓰는 사고를 막기 위해 원래 차원에서만 복원할 수 있습니다.

---

## 관련 가이드

- [클립보드 가이드](CLIPBOARD_GUIDE.md) — 복사·잘라내기·붙여넣기·회전·공유
- [오브젝트·엔티티 가이드](OBJECT_AND_ENTITY_GUIDE.md) — `.bpobj` 오브젝트 저장과 변환
- [서버 관리 가이드](SERVER_ADMIN_GUIDE.md) — `buildpali.history.*`, `buildpali.blockentity.privileged` 권한 설정
