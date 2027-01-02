# 클립보드 시스템 가이드

BuildPali의 클립보드 시스템을 사용하여 영역을 복사, 붙여넣기, 변환하는 방법입니다.

---

## 기본 개념

클립보드는 선택한 영역을 임시 저장하여 다른 위치에 붙여넣을 수 있는 기능입니다.

<figure class="bp-shot" markdown>
![선택 영역을 복사해 90도 회전한 뒤 옆에 붙여넣은 실제 결과](../../assets/images/shot-clipboard-paste.png)
<figcaption>실제 실행 결과 — 왼쪽 선택 영역(정면 랜턴)을 <code>/bp clipboard copy</code> → <code>rotate 90</code> → <code>paste -a</code>로 옆에 회전 복제한 모습</figcaption>
</figure>

```
선택 영역 → 복사 → 클립보드 → 붙여넣기
```

---

## 기본 명령어

### 복사 (Copy)
```bash
/bp clipboard copy                    # 선택 영역 복사
/bp clipboard copy -e                 # 엔티티 포함 복사
/bp clipboard copy entities=decor     # 액자·갑옷 거치대 같은 장식만 포함
/bp clipboard copy mask=oak_log|oak_leaves  # 이 블록만 복사
/bp clipboard copy -b                  # 바이옴 포함, lazy=true와 함께 사용 불가
/bp clipboard copy lazy=true          # 붙여넣는 순간의 원본을 읽는 참조 복사
```
- 공기도 함께 복사되므로, 붙여넣으면 원본의 빈 공간까지 그대로 옮겨집니다.
- `mask=`를 주면 마스크에 맞는 블록만 담습니다. 담지 않은 칸은 붙여넣을 때 그 자리의 블록이 남습니다. 맞는 블록이 없으면 알려 주고 클립보드를 바꾸지 않습니다.
- 구·원통·다각형 선택이면 그 모양 안의 블록만 복사됩니다.
- 선택 부피가 서버의 `maxSelectionVolume`(기본 1000만 블록)을 넘으면 복사하지 않습니다.
- `-e`(`entities=true`)는 선택 안에 선 엔티티를 이름, 자세, 장비까지 함께 담습니다. 붙여넣기, 회전, 뒤집기, 크기 바꾸기에서 블록을 따라가고 되돌리기도 한 번입니다. 90도로 눕히는 회전(`x`, `z`축)에서는 디스플레이만 모양이 함께 눕고 다른 엔티티는 자리만 옮깁니다.
- 엔티티를 담은 클립보드는 설계도로 저장하고 불러와도 엔티티가 남고, 클립보드 브러시로 찍을 때도 함께 놓입니다. 파일에서 온 엔티티 가운데 위험할 수 있는 것(명령 블록 수레, TNT 등)은 `buildpali.blockentity.privileged` 권한이 있어야 놓입니다.
- `-b`(`biomes=true`)는 바이옴도 복사합니다. 붙여넣을 때도 `-b`를 붙여야 칠해집니다. 붙여넣기의 `mask=`는 블록만 고르고, 바이옴은 복사한 상자 전체에 칠합니다.

**사용 예시:**
```bash
# 1. 영역 선택
/bp selection pos1
/bp selection pos2

# 2. 복사
/bp clipboard copy

# 결과: 선택 영역이 클립보드에 복사됨
```

### 잘라내기 (Cut)
```bash
/bp clipboard cut                     # 선택 영역 잘라내기
/bp clipboard cut -e                  # 엔티티도 함께 잘라내기
/bp clipboard cut mask=oak_log        # 이 블록만 잘라내기
/bp clipboard cut fill=grass_block    # 잘라낸 자리에 잔디 남기기
```
- `-e` 없이는 엔티티가 그 자리에 남습니다. 블록만 사라진 벽의 그림과 액자는 떨어집니다.

- `mask=`를 주면 맞는 블록만 잘라내고 나머지는 그 자리에 둡니다. `fill=`은 잘라낸 자리에 남길 블록이나 패턴입니다(기본은 공기).
- 편집기에서는 영역을 선택했을 때 왼쪽 도크의 '이 블록만'과 '잘라낸 자리에'에 적습니다. 복사·잘라내기 단추와 단축키가 모두 따릅니다.

**차이점:**
- **copy**: 원본 유지
- **cut**: 원본 제거 (공기나 `fill=`로 대체). `/bp history undo`로 되돌릴 수 있습니다.

### 붙여넣기 (Paste)
```bash
/bp clipboard paste                   # 복사할 때 서 있던 자리를 기준으로 붙여넣기
/bp clipboard paste corner=true       # 가장 작은 모서리를 내 블록에 맞추기
/bp clipboard paste -a                # 공기 블록 무시
/bp clipboard paste -o                # 원래 복사한 위치에 붙여넣기
/bp clipboard paste -b mask=stone      # 돌과 상자 전체의 바이옴 붙여넣기
/bp clipboard paste selectonly=true   # 블록을 놓지 않고 자리만 선택
/bp clipboard paste at=100,64,200     # 가장 작은 모서리 지정
/bp clipboard paste -s                # 붙여넣은 영역으로 선택 옮기기
/bp clipboard paste ground=true fillgap=true            # 땅에 맞추고 아래 틈 채우기
/bp clipboard paste randomrotate=true randomflip=true   # 무작위로 돌리고 뒤집기
```
- 기본은 복사할 때 서 있던 자리가 기준입니다. 건물 앞 세 칸에서 복사했다면, 붙여넣은 건물도 지금 선 자리에서 세 칸 앞에 놓입니다. 클립보드를 돌리거나 뒤집으면 이 자리도 함께 돌고, 저장한 파일(`.nbt`, `.schem`)과 공유한 클립보드에도 남습니다. 이 자리가 적혀 있지 않은 파일은 가장 작은 모서리를 씁니다.
- `corner=true`는 클립보드의 가장 작은 모서리(서·아래·북쪽 끝)를 지금 선 블록에 맞춥니다.
- `at=x,y,z`는 가장 작은 모서리를 그 좌표에 맞춥니다.
- `-o`(`origin=true`)는 복사한 원래 자리에 그대로 붙여넣습니다.
- 편집기에서 마우스로 놓을 때는 미리보기가 보이는 자리에 놓입니다.
- `-s`(`moveselection=true`)를 붙이면 붙여넣은 범위로 `pos1`/`pos2` 선택 영역이 바뀝니다. `-a`(`skipair=true`)는 클립보드의 공기 블록을 건너뜁니다.
- `ground=true`는 밑면이 땅에 닿을 때까지 전체를 내리거나 올립니다. 물과 풀은 땅으로 치지 않습니다. 아래에 땅이 없으면 놓지 않습니다. `fillgap=true`를 함께 쓰면 밑에 남은 틈을 그 자리의 땅과 같은 블록으로 채웁니다.
- `randomrotate=true`는 90도 단위로 돌리고 `randomflip=true`는 좌우나 앞뒤로 뒤집거나 그대로 둡니다. 클립보드의 원본은 바뀌지 않습니다. `seed=42`처럼 시드를 적으면 같은 모습이 다시 나옵니다.
- 붙여넣기는 언제나 편집 기록에 남아 `/bp history undo`로 되돌릴 수 있습니다(`-n`은 받지 않음).

---

## 변환 (Transform)

### 회전 (Rotate)
```bash
/bp clipboard rotate <각도>           # -360~360

# Y축(수직축) 회전
/bp clipboard rotate 90               # 90도 회전
/bp clipboard rotate 180              # 180도 회전
/bp clipboard rotate 270              # 270도 회전
/bp clipboard rotate -90              # = 270도
# 축 지정 회전
/bp clipboard rotate 90 x             # X축 기준 90도 회전
/bp clipboard rotate 90 z             # Z축 기준 90도 회전
```
- 90도 단위 회전은 계단·통나무·표지판 같은 블록의 방향도 함께 돌립니다.
- 각도 뒤에 축(`x`, `y`, `z`)을 지정하면 해당 축 기준으로 회전하고, 생략하면 Y축으로 돕니다.

**실전 예시:**
```bash
# 건물을 동쪽에서 남쪽으로 방향 전환
/bp clipboard copy
/bp clipboard rotate 90
/bp clipboard paste
```

### 뒤집기 (Flip)
```bash
/bp clipboard flip [방향]

/bp clipboard flip north              # 남북 뒤집기 (south도 같음)
/bp clipboard flip east               # 동서 뒤집기 (west도 같음)
/bp clipboard flip up                 # 위아래 뒤집기 (down도 같음)
/bp clipboard flip                    # 방향 생략 시 시선 기준
```
- `me` 또는 방향을 생략하면 플레이어 시선 방향(위/아래 45도 이상이면 `up`/`down`, 수평이면 바라보는 동서남북)으로 뒤집습니다.
- 블록의 방향(계단, 문 경첩 등)도 거울상으로 바뀝니다.

**대칭 구조 만들기:**
```bash
# 1. 왼쪽 절반 복사
/bp clipboard copy

# 2. 동서 뒤집기
/bp clipboard flip east

# 3. 오른쪽에 붙여넣기
/bp clipboard paste
```

### 크기 바꾸기 (Scale)
```bash
/bp clipboard scale <배율>            # 0.25~4
/bp clipboard scale 2                 # 블록 하나가 2x2x2가 됨
```
- 배율을 적용한 결과가 200만 블록을 넘으면 거절합니다.

---

## 클립보드 관리

### 정보 확인
```bash
/bp clipboard info                    # 클립보드 정보 표시
```

**출력 예시:**
```
클립보드: 9000블록
```
- 클립보드에 든 블록 수(공기 칸 포함)를 보여 줍니다. 비어 있으면 비어 있다고 알립니다.

### 클립보드 비우기
```bash
/bp clipboard clear                   # 클립보드 삭제 (클립보드 기록은 남음)
```

### 다른 플레이어와 나누기
```bash
/bp clipboard share Builder        # 내 클립보드를 그 플레이어에게 보내기
/bp clipboard received                # 받은 클립보드 목록
/bp clipboard received 1              # 1번(가장 최근)을 내 클립보드로 불러오기
```
- 받은 것은 따로 쌓이므로 지금 쓰던 클립보드가 바뀌지 않습니다.

### 편집기에서

=== "명령어 (/bp)"

    ```text
    /bp clipboard copy -e
    /bp clipboard rotate 90
    /bp clipboard paste -a -s
    ```

=== "편집기"

    ++ctrl+c++ 로 복사하고 ++ctrl+x++ 로 잘라냅니다. 미리보기에서는 ++ctrl+r++ 로 돌리고 ++ctrl+f++ 로 뒤집습니다.

    - **왼쪽 도크**: 영역을 선택하면 복사·잘라내기에 엔티티를 포함할지(끔·장식·전체) 고릅니다. 붙여넣는 동안에는 회전, 반전, 지면에 맞추기(켜면 아래 틈 채우기도), 무작위 회전, 무작위 반전이 나오고, 미리보기가 다음에 놓일 모습을 보여 줍니다.
    - ++ctrl+v++ 는 미리보기를 띄웁니다. 놓을 곳을 클릭하면 놓이고, 계속 클릭하면 또 놓입니다. ++esc++ 로 끝냅니다.
    - **오른쪽 도크 클립보드 패널**: '내가 복사한 것'과 '받은 것'이 쌓입니다. 클릭하면 그 항목이 클립보드가 되고, 더블클릭하면 바로 붙여넣기를 시작합니다.

---

## 클립보드 히스토리

### 히스토리 관리
```bash
/bp history clipboard list        # 히스토리 목록 (오래된 것부터 0번, 현재 위치에 표시)
/bp history undo clipboard        # 이전 클립보드로
/bp history redo clipboard        # 다음 클립보드로
/bp history clipboard use <번호>  # 특정 슬롯 선택 (0~9)
/bp history clear clipboard       # 히스토리 삭제
```
- 복사·잘라내기와 회전·뒤집기·크기·apply 변환이 각각 한 칸씩 기록됩니다. 플레이어마다 최근 10개까지 남습니다.
- 이전 클립보드로 돌아간 뒤 새로 복사하면, 그보다 뒤에 있던 기록은 사라집니다.

**사용 예시:**
```bash
# 1. 여러 번 복사
/bp clipboard copy  # 버전 1 (슬롯 0)
/bp clipboard copy  # 버전 2 (슬롯 1)
/bp clipboard copy  # 버전 3 (슬롯 2)

# 2. 이전 버전으로 되돌리기
/bp history undo clipboard
/bp history undo clipboard

# 3. 특정 버전 선택
/bp history clipboard use 1
```

---

## 고급 기능

### 클립보드 변형 (Apply)
```bash
# 중공으로 만들기
/bp clipboard apply hollow [두께]     # 두께 1~10, 생략하면 1
/bp clipboard apply hollow 1          # 1블록 두께 중공

# 가운데 칸 채우기
/bp clipboard apply center <패턴>
/bp clipboard apply center stone      # 중심에 돌 배치
```
- hollow는 바깥 공기에 닿은 껍질만 남기고 속을 비웁니다. 안에 갇힌 빈 공간은 바깥으로 치지 않습니다.
- center는 각 축의 가운데 칸(길이가 짝수인 축은 두 칸)을 채워, 최대 8칸을 바꿉니다.

---

## 실전 활용 예시

### 예시 1: 건물 복사
```bash
# 1. 건물 선택 (완드 사용)
/bp tool give selection
[왼쪽 클릭 - 모서리 1]
[오른쪽 클릭 - 모서리 2]

# 2. 복사
/bp clipboard copy

# 3. 위치 이동 후 붙여넣기
/bp clipboard paste
```

### 예시 2: 건물 4개 방향 배치
```bash
# 원본 복사
/bp clipboard copy

# 북쪽 배치
/bp clipboard paste

# 동쪽 배치
/bp clipboard rotate 90
/bp clipboard paste

# 남쪽 배치
/bp clipboard rotate 90
/bp clipboard paste

# 서쪽 배치
/bp clipboard rotate 90
/bp clipboard paste
```

### 예시 3: 대칭 궁전 만들기
```bash
# 1. 왼쪽 절반 건축
# 2. 복사
/bp clipboard copy

# 3. 좌우 반전
/bp clipboard flip east

# 4. 오른쪽에 붙여넣기
/bp clipboard paste
```

### 예시 4: 탑 쌓기
```bash
# 한 층 복사
/bp clipboard copy

# 위로 이동 후 반복 붙여넣기
/bp clipboard paste
[위로 이동]
/bp clipboard paste
[위로 이동]
/bp clipboard paste
```

---

## 스케매틱과의 연동

클립보드 내용을 파일로 저장하려면:

```bash
# 클립보드를 스케매틱으로 저장
/bp schematic save tower

# 스케매틱을 클립보드로 로드
/bp schematic load tower

# 클립보드로 붙여넣기
/bp clipboard paste
```

---

## 팁 & 트릭

### 빠른 복사-붙여넣기
```bash
# 공기 무시하고 빠르게 붙여넣기
/bp clipboard copy
/bp clipboard paste -a               # 공기 무시
```

### 정확한 위치 붙여넣기
```bash
# 붙여넣을 자리의 가장 작은 모서리(서·아래·북쪽 끝)에 서서 붙여넣기
/bp clipboard paste corner=true
```

### 여러 번 회전
```bash
# 90도를 네 번 = 360도 = 원위치
/bp clipboard rotate 90
/bp clipboard rotate 90
/bp clipboard rotate 90
/bp clipboard rotate 90

# 또는 음수 각도 사용
/bp clipboard rotate -90  # = 270도
```

### 클립보드 크기 확인
```bash
# 붙여넣기 전에 항상 크기 확인
/bp clipboard info
```

---

## 주의사항

**클립보드는 플레이어별로 개별 관리됩니다**
- 각 플레이어가 자신만의 클립보드를 가집니다

**서버 재시작 시 클립보드는 사라집니다**
- 영구 보관하려면 스케매틱으로 저장하세요

**너무 큰 영역은 메모리 문제가 발생할 수 있습니다**
- 큰 건물은 나눠서 복사하세요.

**변환은 누적됩니다**
```bash
/bp clipboard rotate 90
/bp clipboard rotate 90
# = 180도 회전 (90도 × 2)
```

---

## 문제 해결

- 재시작 뒤에도 쓰려면 미리 `/bp schematic save tower`로 저장하세요.
- 그림과 액자가 떨어지면 잘라낼 때 `/bp clipboard cut -e`로 함께 담으세요.
- 바이옴은 복사와 붙여넣기 양쪽에 `-b`가 필요합니다.
- 반복 배치는 복사 후 `/bp tool brush clipboard`로 찍으세요.

## 체크리스트

클립보드 사용 전:
- [ ] 영역을 정확히 선택했는가?
- [ ] 복사할 내용이 맞는가? (`/bp selection info`)
- [ ] 충분한 메모리가 있는가?

붙여넣기 전:
- [ ] 붙여넣을 위치가 맞는가?
- [ ] 회전/뒤집기가 필요한가?
- [ ] 공기 블록을 포함할 것인가? (`-a` 옵션)

---

## 설계도 파일로 저장·불러오기 (`/bp schematic`)

```bash
/bp schematic save tower             # 활성 클립보드를 파일로 저장 (from=object로 오브젝트 저장 가능)
/bp schematic load tower             # 저장된 설계도(.nbt/.schem/.bpobj)를 불러오고 미리보기 갱신
/bp schematic info tower             # 저장된 설계도의 크기와 블록 수 보기
/bp schematic list                    # 저장된 목록 및 블록 수 확인
/bp schematic delete tower           # 설계도 파일 삭제
```
- 영구 보관은 `/bp schematic save tower`을 사용합니다.

---

## 관련 가이드

- [COMMAND_GUIDE.md](COMMAND_GUIDE.md) - 전체 명령어 레퍼런스
- [설계도·기록 가이드](SCHEMATIC_AND_HISTORY_GUIDE.md) - 설계도 파일 입출력, 공유 코드, 되돌리기와 스냅샷

- [브러시](BRUSH_GUIDE.md)
