# 📋 클립보드 시스템 가이드

> 최종 업데이트: 2026-02-07

BuildPali의 클립보드 시스템을 사용하여 영역을 복사, 붙여넣기, 변환하는 방법입니다.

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
/bp clip copy -b                 # 바이옴 포함 복사
/bp clip copy -eb                # 엔티티 + 바이옴 복사
```

**사용 예시:**
```bash
# 1. 영역 선택
/bp sel pos1
/bp sel pos2

# 2. 복사
/bp clip copy

# ✅ 결과: 선택 영역이 클립보드에 복사됨
```

### 잘라내기 (Cut)
```bash
/bp clip cut                     # 선택 영역 잘라내기
/bp clip cut -e                  # 엔티티 포함
/bp clip cut -b                  # 바이옴 포함
```

**차이점:**
- **copy**: 원본 유지
- **cut**: 원본 제거 (공기로 대체)

### 붙여넣기 (Paste)
```bash
/bp clip paste                   # 현재 위치에 붙여넣기
/bp clip paste -a                # 공기 블록 무시
/bp clip paste -o                # 원점 위치에 붙여넣기
/bp clip paste -s                # 붙여넣은 영역 자동 선택
/bp clip paste -n                # Undo 기록 안함 (빠름)
```

**옵션 조합:**
```bash
/bp clip paste -a -o -s          # 공기 무시 + 원점 위치 + 영역 선택
/bp clip paste -o -a             # 원점 위치 + 공기 무시
```

---

## 변환 (Transform)

### 회전 (Rotate)
```bash
/bp clip rotate <각도> [축]

# Y축 회전 (기본)
/bp clip rotate 90               # 90도 회전
/bp clip rotate 180              # 180도 회전
/bp clip rotate 270              # 270도 회전

# 다른 축 회전
/bp clip rotate 90 x             # X축 기준 90도
/bp clip rotate 90 z             # Z축 기준 90도
```

**실전 예시:**
```bash
# 건물을 동쪽에서 남쪽으로 방향 전환
/bp clip copy
/bp clip rotate 90
/bp clip paste
```

### 뒤집기 (Flip)
```bash
/bp clip flip <방향>

# 방향: north, south, east, west, up, down, me
/bp clip flip north              # 북쪽 기준 뒤집기
/bp clip flip south              # 남쪽 기준
/bp clip flip up                 # 위아래 뒤집기
/bp clip flip me                 # 플레이어 보는 방향
```

**대칭 구조 만들기:**
```bash
# 1. 왼쪽 절반 복사
/bp clip copy

# 2. 동서 뒤집기
/bp clip flip east

# 3. 오른쪽에 붙여넣기
/bp clip paste
```

---

## 클립보드 관리

### 정보 확인
```bash
/bp clip info                    # 클립보드 정보 표시
```

**출력 예시:**
```
클립보드 크기: 20 x 15 x 30 (9,000 블록)
원점: (10, 5, 15)
블록 종류: 45가지
```

### 클립보드 비우기
```bash
/bp clip clear                   # 클립보드 삭제
```

---

## 클립보드 히스토리

### 히스토리 관리
```bash
/bp clip history list            # 히스토리 목록
/bp clip history undo            # 이전 클립보드로
/bp clip history redo            # 다음 클립보드로
/bp clip history slot <번호>     # 특정 슬롯 선택
/bp clip history clear           # 히스토리 삭제
```

**사용 예시:**
```bash
# 1. 여러 번 복사
/bp clip copy  # 버전 1
/bp clip copy  # 버전 2
/bp clip copy  # 버전 3

# 2. 이전 버전으로 되돌리기
/bp clip history undo
/bp clip history undo

# 3. 특정 버전 선택
/bp clip history slot 1
```

---

## 고급 기능

### 클립보드 변형 (Apply)
```bash
# 중공으로 만들기
/bp clip apply hollow [두께]
/bp clip apply hollow 1          # 1블록 두께 중공

# 중심점 변경
/bp clip apply center <패턴>
/bp clip apply center stone      # 중심에 돌 배치
```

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

---

## 팁 & 트릭

### 💡 빠른 복사-붙여넣기
```bash
# 공기 무시하고 빠르게 붙여넣기
/bp clip copy
/bp clip paste -a               # 공기 무시
```

### 💡 정확한 위치 붙여넣기
```bash
# 원점 기준으로 정확히 붙여넣기
/bp clip paste -o
```

### 💡 여러 번 회전
```bash
# 45도 회전 (90도를 반복)
/bp clip rotate 90
/bp clip rotate 90
/bp clip rotate 90
/bp clip rotate 90
# = 360도 = 원위치

# 또는 음수 각도 사용
/bp clip rotate -90  # = 270도
```

### 💡 클립보드 크기 확인
```bash
# 붙여넣기 전에 항상 크기 확인
/bp clip info
```

---

## 주의사항

⚠️ **클립보드는 플레이어별로 개별 관리됩니다**
- 각 플레이어가 자신만의 클립보드를 가집니다

⚠️ **서버 재시작 시 클립보드는 사라집니다**
- 영구 보관하려면 스케매틱으로 저장하세요

⚠️ **너무 큰 영역은 메모리 문제가 발생할 수 있습니다**
- 권장 최대 크기: 100 x 100 x 100 (100만 블록)

⚠️ **변환은 누적됩니다**
```bash
/bp clip rotate 90
/bp clip rotate 90
# = 180도 회전 (90도 × 2)
```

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

## 📂 이름 기반 클립보드 슬롯 (Named Slots)

클립보드를 이름으로 저장하고 나중에 불러올 수 있습니다.  
슬롯은 플레이어별로 분리되며 서버 재시작까지 메모리에 유지됩니다.

```bash
/bp clip save <이름>      # 현재 클립보드를 이름 슬롯에 저장
/bp clip load <이름>      # 이름 슬롯을 활성 클립보드로 불러오기
/bp clip slots            # 저장된 슬롯 목록 보기
/bp clip delete <이름>    # 슬롯 삭제
```

### 예시 워크플로우

```bash
# 1. 건물 A 복사 후 저장
/bp sel wand               # 영역 선택
/bp clip copy
/bp clip save buildingA    # "buildingA" 슬롯에 저장

# 2. 나무 복사 후 저장
/bp clip copy
/bp clip save tree01

# 3. 슬롯 목록 확인
/bp clip slots
# [BuildPali] 클립보드 슬롯 목록 (2개):
#   buildingA — 1234 블록
#   tree01    — 87 블록

# 4. 나중에 buildingA 불러오기
/bp clip load buildingA
/bp clip paste
```

> **팁**: 슬롯 이름은 대소문자를 구분하지 않습니다. `BuildingA`와 `buildingA`는 동일한 슬롯입니다.

---

## 관련 가이드

- [COMMAND_GUIDE.md](COMMAND_GUIDE.md) - 전체 명령어 레퍼런스
- [SHAPE_GUIDE.md](SHAPE_GUIDE.md) - 도형 생성 가이드
- 스케매틱 가이드 (준비 중)

---

**마지막 업데이트**: 2026-07-02
