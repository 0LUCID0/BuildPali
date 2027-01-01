# 설계도 · 기록 가이드 (`schematic` · `history`)

`/bp schematic`은 클립보드와 오브젝트를 파일이나 공유 코드로 보관·교환하고 시공을 검증하는 카테고리이고, `/bp history`는 모든 편집을 안전하게 되돌리고 스냅샷·롤백으로 복구하는 카테고리입니다.

---

## 1. 설계도 파일과 공유 (`/bp schematic`)

### 1.1 지원 파일 형식

기본 Core 모듈만으로 바닐라 구조물 파일(`.nbt`)과 오브젝트 파일(`.bpobj`)을 읽고 쓰며, **3DIO 모듈(`buildpali-3dio`)**을 함께 설치하면 타 모드 설계도 형식까지 통합 지원합니다.

| 형식 | 출처 / 용도 | 읽기 | 쓰기 | 필요 모듈 |
|---|---|---|---|---|
| `.nbt` | 바닐라 구조물 블록 · `/place template` 호환 (기본 저장 형식) | O | O (`/bp schematic save`) | Core |
| `.bpobj` | 빌드빨리 오브젝트(원본·변환 유지) | O | O (`/bp schematic save <이름> from=object`) | Core |
| `.schem` | WorldEdit · FAWE · Axiom (Sponge v1~v3) | O | O (v3, `/bp schematic export`) | 3DIO |
| `.litematic` | Litematica (모든 영역 읽기, 공기 칸 제외) | O | X | 3DIO |
| `.schematic` | MCEdit 구형 설계도(블록 ID 자동 매핑) | O | X | 3DIO |

!!! tip "구·원기둥·올가미 모양 보존"
    `.nbt` 저장은 선택 영역의 모양(구·원기둥·올가미 등) 안쪽 칸만 저장하므로, 붙여넣을 때 바깥 블록을 덮지 않습니다. 현재 서버가 지원하는 형식 목록은 `/bp schematic formats`로 확인할 수 있습니다.

### 1.2 저장 · 불러오기 · 관리

```bash
# 클립보드를 config/buildpali/schematics/<이름>.nbt로 저장
/bp schematic save watchtower

# 설계도 불러오기 (클립보드에 적재 + GUI 유령 미리보기 갱신)
/bp schematic load watchtower

# 불러오면서 바로 붙여넣기
/bp schematic paste watchtower -a

# 목록, 정보, 재료 개수, 폴더 이동, 삭제
/bp schematic list
/bp schematic info watchtower
/bp schematic materials watchtower
/bp schematic move watchtower medieval/towers
/bp schematic delete watchtower

# WorldEdit 폴더로 .schem v3 내보내기 (3DIO 모듈 필요)
/bp schematic export watchtower overwrite=true
```

### 1.3 폴더 랜덤 배치 (`loadall`)

나무나 바위, 집 변형 여러 개를 한 폴더에 모아 두면 붙여넣을 때마다 **무작위로 하나씩 골라 배치**할 수 있습니다.

```bash
# 폴더 안의 설계도를 묶음으로 불러오기
/bp schematic loadall pine_trees

# 이제 클립보드 붙여넣기나 클립보드 브러시로 찍을 때마다 매번 다른 나무가 나옴
/bp clipboard paste -a

# 묶음에서 하나 빼기 또는 비우기
/bp schematic unload pine_trees/tree_01
/bp schematic clear
```

### 1.4 공유 코드 (`schematic code`)

파일을 주고받지 않고 **문자열 코드 한 줄(`bpstruct1:...`)**로 클립보드나 설계도를 다른 사람에게 바로 공유합니다.

```bash
/bp schematic code watchtower
```

채팅에 나온 링크를 눌러 복사해 메신저·디스코드에 붙여넣으면, 받는 사람이 빌드빨리 에디터를 열 때 OS 클립보드의 공유 코드를 감지해 라이브러리와 클립보드로 바로 가져올 수 있습니다.

### 1.5 설계도 시공 검증 (`schematic verify`, 3DIO)

서바이벌이나 팀 건축에서 설계도대로 정확히 지었는지 틀린 블록·빠진 블록을 표시합니다.

```bash
/bp schematic verify start watchtower at=100,64,200
/bp schematic verify status
/bp schematic verify stop
```

---

## 2. 기록과 되돌리기 (`/bp history`)

빌드빨리의 기록 시스템은 단순한 선형 스택이 아니라 **종류 분리 · 분기 보존 · 멀티플레이 안전 되돌리기 · 영역 스냅샷 · 플레이어 롤백**을 모두 지원합니다.

### 2.1 종류별 되돌리기와 다시 실행

```bash
# 가장 최근 작업 되돌리기 / 다시 실행 (블록·선택·클립보드·도구 자동 판별)
/bp history undo
/bp history redo

# 종류 지정 및 횟수 지정 (1~1000)
/bp history undo block 3           # 블록 편집만 3회 취소
/bp history undo selection         # 선택 영역 변경만 취소
/bp history undo clipboard         # 클립보드 변경만 취소
/bp history undo tool              # 브러시·도구 설정 변경만 취소
/bp history undo all 5             # 종류 상관없이 5회 취소

# 기록 정보와 마지막 편집 블록 분포 확인
/bp history info
/bp history list
/bp history distribution
/bp history clear block            # 종류별 기록 비우기 (all|block|selection|clipboard|tool)
```

### 2.2 멀티플레이 안전 되돌리기

여러 건축가가 같은 구역에서 동시에 작업할 때도 서로의 작업을 덮어쓰지 않습니다.

- **`undo`**: 내 편집만 되돌립니다. 내 편집 이후 **다른 사람이 수정한 칸은 건드리지 않고** 보호된 칸 수를 알려 줍니다. 나중에 그 사람이 되돌리면 두 편집 이전의 원래 블록이 복원됩니다.
- **`redo`**: 새 편집과 동일하게 적용되며, 그사이 다른 사람이 바꾼 칸이 있으면 수를 안내합니다.

### 2.3 분기형 기록 (`history branch`)

되돌리기 후 새 편집을 해도 이전에 취소했던 작업 줄기가 영영 사라지지 않고 **분기(Branch)**로 보존됩니다.

```bash
# 분기 목록 확인
/bp history branch list

# 다른 분기로 전환해 이전 작업 줄기 복구
/bp history branch use 2
```

### 2.4 묶음 편집 (`history compound`)

여러 명령을 실행하면서 하나의 되돌리기 단위로 묶고 싶을 때 사용합니다.

```bash
/bp history compound start gate_frame
/bp edit walls stone_bricks
/bp edit overlay mossy_stone_bricks
/bp history compound end
# 이제 /bp history undo 한 번으로 두 편집이 함께 취소됨
```

### 2.5 클립보드 슬롯 기록 (`history clipboard`)

이전에 복사했던 클립보드로 돌아갈 수 있습니다.

```bash
/bp history clipboard list
/bp history clipboard use 2
```

### 2.6 영역 스냅샷 (`history snapshot`)

큰 실험을 하기 전 현재 선택 영역 상태를 이름이나 시각 기준으로 찍어 두고, 마음에 들지 않으면 통째로 복원합니다.

```bash
# 현재 선택 영역을 스냅샷으로 저장 (이름 생략 시 default)
/bp history snapshot save before_roof

# 목록 확인, 선택, 복원 (찍은 차원에서만 복원)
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

### 2.7 주변 변경 추적과 롤백 (`find` · `rollback` · `rerun`)

누가 최근 내 주변을 바꿨는지 추적하고, 특정 플레이어나 작업 ID의 변경만 깔끔하게 롤백합니다. (다른 플레이어 기록 조회·롤백은 OP 레벨 3 또는 `buildpali.history.*.others` 권한 필요)

```bash
# 최근 30분 동안 내 주변 반경 20칸에서 일어난 편집 추적
/bp history find 30 20

# 특정 플레이어의 최근 15분 편집을 반경 30칸 안에서 되돌리기 (선택 영역은 inselection=true)
/bp history rollback Steve 15 30

# 특정 작업 ID의 편집만 되돌리기
/bp history rollback job 12

# 롤백으로 되돌린 편집을 다시 적용하기
/bp history rerun Steve 15 30
```

롤백과 재적용 역시 실행한 사람의 기록에 남으므로 `/bp history undo`로 다시 취소할 수 있습니다.

---

## 관련 가이드

- [클립보드 가이드](CLIPBOARD_GUIDE.md) — 복사·잘라내기·붙여넣기·회전·공유
- [오브젝트·엔티티 가이드](OBJECT_AND_ENTITY_GUIDE.md) — `.bpobj` 오브젝트 다루기
- [서버 관리 가이드](SERVER_ADMIN_GUIDE.md) — 타인 기록 조회·롤백 권한(`buildpali.history.*`)
