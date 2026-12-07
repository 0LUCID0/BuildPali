# 클립보드 시스템 가이드

> 최종 업데이트: 2026-12-05

BuildPali의 클립보드 시스템을 사용하여 영역을 복사, 붙여넣기, 변환하는 방법입니다.

각 절 끝의 표는 그 절이 약속하는 동작(스펙 항목)입니다. `증거`는 그 동작을 확인하는 JUnit 테스트나 하네스 케이스이고, `관련 코드`의 첫 항목이 동작을 정하는 곳입니다.

---

## 기본 개념

클립보드는 선택한 영역을 임시 저장하여 다른 위치에 붙여넣을 수 있는 기능입니다.

```
선택 영역 → 복사 → 클립보드 → 붙여넣기
```

---

## 기본 명령어

### 복사 (Copy)
```bash
/bp clip copy                    # 선택 영역 복사
/bp clip copy -e                 # 엔티티 포함 복사
```
- 공기도 함께 복사되므로, 붙여넣으면 원본의 빈 공간까지 그대로 옮겨집니다.
- 구·원통·다각형 선택이면 그 모양 안의 블록만 복사됩니다.
- 선택 부피가 서버의 `maxSelectionVolume`(기본 1000만 블록)을 넘으면 복사하지 않습니다.
- `-b`, `-eb` 옵션도 입력은 받지만 바이옴은 아직 복사하지 않습니다(`-eb`는 `-e`와 같음).

**사용 예시:**
```bash
# 1. 영역 선택
/bp sel pos1
/bp sel pos2

# 2. 복사
/bp clip copy

# 결과: 선택 영역이 클립보드에 복사됨
```

### 잘라내기 (Cut)
```bash
/bp clip cut                     # 선택 영역 잘라내기
```
- `-e`, `-b` 옵션은 입력은 받지만 아무 효과가 없습니다(엔티티를 함께 옮기려면 `copy -e` 후 직접 지우세요).

**차이점:**
- **copy**: 원본 유지
- **cut**: 원본 제거 (공기로 대체). `/bp history undo`로 되돌릴 수 있습니다.

### 붙여넣기 (Paste)
```bash
/bp clip paste                   # 현재 위치에 붙여넣기
/bp clip paste -a                # 공기 블록 무시
/bp clip paste -o                # 원래 복사한 위치에 붙여넣기
/bp clip paste -s                # 붙여넣은 영역으로 선택 옮기기
```
- 기본(`-o` 없음)에서는 플레이어가 서 있는 블록이 클립보드의 가장 작은 모서리(서·아래·북쪽 끝)가 됩니다. `-o`(`origin=true`)를 붙이면 복사한 원래 최소 모서리 위치에 붙여넣습니다.
- `-s`(`moveselection=true`)를 붙이면 붙여넣은 범위로 `pos1`/`pos2` 선택 영역이 바뀝니다. `-a`(`skipair=true`)는 클립보드의 공기 블록을 건너뜁니다.
- 붙여넣기는 언제나 편집 기록에 남아 `/bp history undo`로 되돌릴 수 있습니다(`-n`은 받지 않음).

| ID | 서술 | 증거 | 관련 코드 |
|---|---|---|---|
| CLG-COPY-01 | `/bp clip copy`는 선택 영역의 블록(공기 포함)을 클립보드에 담고 원본은 그대로 둔다 | `clipboard.copy_paste` | `ClipboardEngine`, `BasicClipboardActionHandler`, `ClipCommands` |
| CLG-COPY-02 | 구·원통·다각형 선택을 복사하면 모양 밖의 칸은 클립보드에 들어가지 않는다 | 수동 | `ClipboardEngine`, `SelectionService` |
| CLG-COPY-03 | 선택이 없으면 복사를 거절하고, 선택 부피가 `maxSelectionVolume`을 넘으면 클립보드 한도를 넘는다고 알린다 | 수동 | `ClipboardEngine`, `BasicClipboardActionHandler`, `BuildPaliConfig` |
| CLG-COPY-04 | `/bp clip copy -e`는 선택 안의 엔티티도 담아 붙여넣을 때 같은 상대 위치에 함께 놓는다 | 수동 | `EntityClipboardHandler`, `BasicClipboardActionHandler` |
| CLG-CUT-01 | `/bp clip cut`은 복사한 뒤 선택 안(모양 선택이면 모양 안)의 블록을 공기로 바꾸고, 그 지우기는 되돌릴 수 있다 | 수동 | `ClipboardEngine`, `SessionEditRunner` |
| CLG-PASTE-01 | `/bp clip paste`는 클립보드의 가장 작은 모서리를 플레이어가 서 있는 블록에 맞춰 붙여 넣고, 클립보드의 공기 칸은 그 자리를 비운다 | 수동 | `BasicClipboardActionHandler`, `ClipboardEngine` |
| CLG-PASTE-02 | `-a`를 붙이면 클립보드의 공기 칸은 건너뛰어 그 자리의 기존 블록이 남는다 | 수동 | `ClipboardEngine`, `BasicClipboardActionHandler` |
| CLG-PASTE-03 | 붙여넣기는 (`-n`을 붙여도) 편집 기록에 남아 `/bp history undo`로 되돌릴 수 있다 | 수동 | `ClipboardEngine`, `SessionEditRunner`, `BasicClipboardActionHandler` |
| CLG-PASTE-04 | 클립보드가 비어 있으면 붙여넣기는 아무것도 바꾸지 않고 비어 있다고 알린다 | 수동 | `ClipboardEngine`, `BasicClipboardActionHandler` |

---

## 변환 (Transform)

### 회전 (Rotate)
```bash
/bp clip rotate <각도>           # -360~360

# Y축(수직축) 회전
/bp clip rotate 90               # 90도 회전
/bp clip rotate 180              # 180도 회전
/bp clip rotate 270              # 270도 회전
/bp clip rotate -90              # = 270도
# 축 지정 회전
/bp clip rotate 90 x             # X축 기준 90도 회전
/bp clip rotate 90 z             # Z축 기준 90도 회전
```
- 90도 단위 회전은 계단·통나무·표지판 같은 블록의 방향도 함께 돌립니다.
- 각도 뒤에 축(`x`, `y`, `z`)을 지정하면 해당 축 기준으로 회전하고, 생략하면 Y축으로 돕니다.

**실전 예시:**
```bash
# 건물을 동쪽에서 남쪽으로 방향 전환
/bp clip copy
/bp clip rotate 90
/bp clip paste
```

### 뒤집기 (Flip)
```bash
/bp clip flip [방향]

/bp clip flip north              # 남북 뒤집기 (south도 같음)
/bp clip flip east               # 동서 뒤집기 (west도 같음)
/bp clip flip up                 # 위아래 뒤집기 (down도 같음)
/bp clip flip                    # 방향 생략: 동서 뒤집기
```
- `me` 또는 방향을 생략하면 플레이어 시선 방향(위/아래 45도 이상이면 `up`/`down`, 수평이면 바라보는 동서남북)으로 뒤집습니다.
- 블록의 방향(계단, 문 경첩 등)도 거울상으로 바뀝니다.

**대칭 구조 만들기:**
```bash
# 1. 왼쪽 절반 복사
/bp clip copy

# 2. 동서 뒤집기
/bp clip flip east

# 3. 오른쪽에 붙여넣기
/bp clip paste
```

### 크기 바꾸기 (Scale)
```bash
/bp clip scale <배율>            # 0.25~4
/bp clip scale 2                 # 블록 하나가 2x2x2가 됨
```
- 배율을 적용한 결과가 200만 블록을 넘으면 거절합니다.

| ID | 서술 | 증거 | 관련 코드 |
|---|---|---|---|
| CLG-ROT-01 | `/bp clip rotate <각도> [x/y/z]`는 지정 축(기본 Y축)으로 클립보드를 돌리며, 90도 단위면 크기·위치와 블록 방향 상태가 정확히 돌아간다 | `clipboard.rotate`, `ClipboardTransformTest` | `ClipboardTransformService`, `ClipboardEngine`, `BasicClipboardActionHandler` |
| CLG-ROT-02 | 90도 단위가 아닌 각도는 회전한 각 칸이 가장 가까운 원래 칸을 가져와 다시 찍는다 | `ClipboardFreeRotationTest` | `ClipboardTransformService`, `ClipboardTransform` |
| CLG-FLIP-01 | `/bp clip flip`은 north/south면 남북, up/down이면 위아래, east/west면 동서로, `me`·생략이면 플레이어 시선 방향으로 뒤집고 블록 방향 상태도 거울상으로 바꾼다 | `ClipboardTransformTest`, `ClipboardFlipDirectionTest` | `ClipboardTransformService`, `ClipboardTransform`, `BasicClipboardActionHandler` |
| CLG-SCALE-01 | `/bp clip scale <0.25~4>`는 클립보드를 가장 가까운 블록 방식으로 늘리거나 줄이고 계단 방향 같은 상태는 유지한다 | `clipboard.scale_up` | `ClipboardTransformService`, `ClipboardEngine`, `BasicClipboardActionHandler` |

---

## 클립보드 관리

### 정보 확인
```bash
/bp clip info                    # 클립보드 정보 표시
```

**출력 예시:**
```
클립보드: 9000블록
```
- 클립보드에 든 블록 수(공기 칸 포함)를 보여 줍니다. 비어 있으면 비어 있다고 알립니다.

### 클립보드 비우기
```bash
/bp clip clear                   # 클립보드 삭제 (클립보드 기록은 남음)
```

| ID | 서술 | 증거 | 관련 코드 |
|---|---|---|---|
| CLG-INFO-01 | `/bp clip info`는 클립보드의 칸 수를 알리고, 비어 있으면 비어 있다고 알린다 | 수동 | `BasicClipboardActionHandler`, `ClipboardEngine` |
| CLG-CLEAR-01 | `/bp clip clear`는 현재 클립보드와 붙여넣기 미리보기를 비우고, 클립보드 기록은 그대로 둔다 | 수동 | `BasicClipboardActionHandler`, `ServerClipboardHandler` |

---

## 클립보드 히스토리

### 히스토리 관리
```bash
/bp history clip list            # 히스토리 목록 (오래된 것부터 0번, 현재 위치에 표시)
/bp history clip undo            # 이전 클립보드로
/bp history clip redo            # 다음 클립보드로
/bp history clip slot <번호>     # 특정 슬롯 선택 (0~9)
/bp history clip clear           # 히스토리 삭제
```
- 복사·잘라내기와 회전·뒤집기·크기·apply 변환이 각각 한 칸씩 기록됩니다. 플레이어마다 최근 10개까지 남습니다.
- 이전 클립보드로 돌아간 뒤 새로 복사하면, 그보다 뒤에 있던 기록은 사라집니다.

**사용 예시:**
```bash
# 1. 여러 번 복사
/bp clip copy  # 버전 1 (슬롯 0)
/bp clip copy  # 버전 2 (슬롯 1)
/bp clip copy  # 버전 3 (슬롯 2)

# 2. 이전 버전으로 되돌리기
/bp history clip undo
/bp history clip undo

# 3. 특정 버전 선택
/bp history clip slot 1
```

| ID | 서술 | 증거 | 관련 코드 |
|---|---|---|---|
| CLG-HIST-01 | 복사와 클립보드 변환은 기록에 한 칸씩 남고, `/bp history clip undo`/`redo`는 이전/다음 칸을 현재 클립보드로 만든다 | `clipboard.history_undo` | `ClipboardHistory`, `BasicClipboardActionHandler`, `ClipboardTransformService` |
| CLG-HIST-02 | 기록은 플레이어마다 최근 10개까지이고, `slot <0~9>`는 오래된 것부터 센 번호의 클립보드를 고른다 | 수동 | `ClipboardHistory`, `BasicClipboardActionHandler` |
| CLG-HIST-03 | 이전 칸으로 돌아간 뒤 새 클립보드가 생기면 그 뒤의 기록은 버려진다 | 수동 | `ClipboardHistory` |

---

## 고급 기능

### 클립보드 변형 (Apply)
```bash
# 중공으로 만들기
/bp clip apply hollow [두께]     # 두께 1~10, 생략하면 1
/bp clip apply hollow 1          # 1블록 두께 중공

# 중심점 변경
/bp clip apply center <패턴>
/bp clip apply center stone      # 중심에 돌 배치
```
- hollow는 바깥 공기에 닿은 껍질만 남기고 속을 비웁니다. 안에 갇힌 빈 공간은 바깥으로 치지 않습니다.
- center는 각 축의 가운데 칸(길이가 짝수인 축은 두 칸)을 채워, 최대 8칸을 바꿉니다.

| ID | 서술 | 증거 | 관련 코드 |
|---|---|---|---|
| CLG-APPLY-01 | `/bp clip apply hollow [두께]`는 클립보드에서 바깥 껍질(두께만큼)만 남기고 안쪽을 비운다 | `clipboard.apply_hollow` | `ClipboardTransformService`, `ClipboardEngine`, `BasicClipboardActionHandler` |
| CLG-APPLY-02 | `/bp clip apply center <패턴>`은 클립보드의 가운데 칸(짝수 축은 두 칸, 최대 8칸)만 패턴으로 바꾼다 | `clipboard.apply_center` | `ClipboardTransformService`, `ClipboardEngine`, `BasicClipboardActionHandler` |

---

## 실전 활용 예시

### 예시 1: 건물 복사
```bash
# 1. 건물 선택 (완드 사용)
/bp sel wand
[왼쪽 클릭 - 모서리 1]
[오른쪽 클릭 - 모서리 2]

# 2. 복사
/bp clip copy

# 3. 위치 이동 후 붙여넣기
/bp clip paste
```

### 예시 2: 건물 4개 방향 배치
```bash
# 원본 복사
/bp clip copy

# 북쪽 배치
/bp clip paste

# 동쪽 배치
/bp clip rotate 90
/bp clip paste

# 남쪽 배치
/bp clip rotate 90
/bp clip paste

# 서쪽 배치
/bp clip rotate 90
/bp clip paste
```

### 예시 3: 대칭 궁전 만들기
```bash
# 1. 왼쪽 절반 건축
# 2. 복사
/bp clip copy

# 3. 좌우 반전
/bp clip flip east

# 4. 오른쪽에 붙여넣기
/bp clip paste
```

### 예시 4: 탑 쌓기
```bash
# 한 층 복사
/bp clip copy

# 위로 이동 후 반복 붙여넣기
/bp clip paste
[위로 이동]
/bp clip paste
[위로 이동]
/bp clip paste
```

---

## 스케매틱과의 연동

클립보드 내용을 파일로 저장하려면:

```bash
# 클립보드를 스케매틱으로 저장
/bp schem save <이름>

# 스케매틱을 클립보드로 로드
/bp schem load <이름>

# 클립보드로 붙여넣기
/bp clip paste
```

| ID | 서술 | 증거 | 관련 코드 |
|---|---|---|---|
| CLG-SCHEM-01 | `/bp schem save <이름>`으로 저장한 클립보드는 클립보드를 비운 뒤에도 `/bp schem load <이름>`으로 다시 클립보드에 불러올 수 있다 | `schem.cli_roundtrip` | `SchemIOCommandHandler`, `SchemCommands` |

---

## 팁 & 트릭

### 빠른 복사-붙여넣기
```bash
# 공기 무시하고 빠르게 붙여넣기
/bp clip copy
/bp clip paste -a               # 공기 무시
```

### 정확한 위치 붙여넣기
```bash
# 붙여넣을 자리의 가장 작은 모서리(서·아래·북쪽 끝)에 서서 붙여넣기
/bp clip paste
```

### 여러 번 회전
```bash
# 90도를 네 번 = 360도 = 원위치
/bp clip rotate 90
/bp clip rotate 90
/bp clip rotate 90
/bp clip rotate 90

# 또는 음수 각도 사용
/bp clip rotate -90  # = 270도
```

### 클립보드 크기 확인
```bash
# 붙여넣기 전에 항상 크기 확인
/bp clip info
```

---

## 주의사항

**클립보드는 플레이어별로 개별 관리됩니다**
- 각 플레이어가 자신만의 클립보드를 가집니다

**서버 재시작 시 클립보드는 사라집니다**
- 영구 보관하려면 스케매틱으로 저장하세요

**너무 큰 영역은 메모리 문제가 발생할 수 있습니다**
- 권장 최대 크기: 100 x 100 x 100 (100만 블록)

**변환은 누적됩니다**
```bash
/bp clip rotate 90
/bp clip rotate 90
# = 180도 회전 (90도 × 2)
```

| ID | 서술 | 증거 | 관련 코드 |
|---|---|---|---|
| CLG-OWN-01 | 클립보드는 플레이어마다 따로 있고 메모리에만 있어 서버를 재시작하면 사라진다 | 수동 | `ServerClipboardHandler`, `ClipboardHistory` |
| CLG-XFORM-01 | 회전·뒤집기 같은 변환은 지금 클립보드에 이어서 적용되어 누적된다 | `ClipboardTransformTest` | `ClipboardTransformService`, `ClipboardTransform` |

---

## 체크리스트

클립보드 사용 전:
- [ ] 영역을 정확히 선택했는가?
- [ ] 복사할 내용이 맞는가? (`/bp sel info`)
- [ ] 충분한 메모리가 있는가?

붙여넣기 전:
- [ ] 붙여넣을 위치가 맞는가?
- [ ] 회전/뒤집기가 필요한가?
- [ ] 공기 블록을 포함할 것인가? (`-a` 옵션)

---

## 이름 기반 클립보드 슬롯 (Named Slots)

```bash
/bp clip save <이름>             # 활성 클립보드를 이름 슬롯에 저장 (최대 20개)
/bp clip load <이름>             # 저장된 슬롯을 활성 클립보드로 불러오고 미리보기 갱신
/bp clip list                    # 저장된 슬롯 목록 및 블록 수 확인
/bp clip delete <이름>           # 이름 슬롯 삭제
```
- `/bp clip copy`와 동일한 활성 클립보드 저장소(`NamedClipboardStore`)를 사용하므로 저장·불러오기·미리보기·`paste`·`history`가 모두 연동됩니다.
- 메모리에만 유지되므로 영구 보관하려면 `/bp schem save <이름>`을 함께 사용하세요.

---

## 관련 가이드

- [COMMAND_GUIDE.md](COMMAND_GUIDE.md) - 전체 명령어 레퍼런스
- 스케매틱 가이드 (준비 중)
