# 오브젝트 · 엔티티 가이드 (`object` · `entity`)

빌드빨리는 단순한 블록 상자 편집을 넘어, 월드의 구조물을 **독립된 객체(`/bp object`)**로 분리해 다루고 **디스플레이·갑옷 거치대(`/bp entity`)**를 정밀하게 제어하는 전용 카테고리를 제공합니다.

---

## 1. 월드 객체화 (`/bp object`)

일반 월드 편집에서는 숲에서 나무 한 그루만 옮기거나 건물을 22.5도 기울이려면 일일이 선택 상자를 맞추고 땅까지 잘려 나가는 문제가 생깁니다. `/bp object`는 **땅을 자동으로 제외하고 나무·건물·장식을 개체 단위로 분리**해 독립 조작합니다.

```mermaid
flowchart LR
    A["/bp object scan"] --> B["땅 분리 · 나무/구조물 자동 분할"]
    B --> C["/bp object use · target"]
    C --> D["move · rotate · scale · flip · species"]
    D --> E["원본 유지 (reset 복원 / bake 확정)"]
```

### 1.1 스캔과 객체 선택

| 명령 | 역할 | 예시 |
|---|---|---|
| `/bp object scan [반경]` | 선택 영역(선택 없으면 주변 15칸)을 스캔해 개별 객체로 분리 | `/bp object scan 24` |
| `/bp object list` | 감지된 객체 번호·종류·크기 목록 확인 | `/bp object list` |
| `/bp object target` | 지금 바라보는(시선) 객체 즉시 선택 | `/bp object target` |
| `/bp object use <id\|종류>` | 번호·ID 또는 종류(`tree kind=oak` 등)로 객체 선택 | `/bp object use tree kind=oak` |
| `/bp object next` / `prev` | 스캔한 객체 사이를 앞뒤로 순환 선택 | `/bp object next` |
| `/bp object info` / `analyze` | 선택된 객체의 크기·블록 수·연결성 확인 | `/bp object info` |
| `/bp object clear` | 객체 선택 해제 | `/bp object clear` |

!!! tip "숲 속 잎이 붙은 나무도 한 그루씩 분리됩니다"
    `/bp object scan`은 지형(땅)을 분리한 뒤 줄기와 수관을 추적해 잎이 맞닿은 숲에서도 나무를 한 그루씩 나눕니다. 나무를 옮기거나 지워도 아래 땅은 구멍 나지 않고 그대로 남습니다.

### 1.2 비파괴 변환과 일괄 작업

오브젝트는 **처음 스캔한 원본 블록을 기억**하므로, 회전이나 크기 조절을 여러 번 반복해도 누적 손실이 적으며 언제든 원래 상태로 되돌릴 수 있습니다.

```bash
# 상대 이동 (-c 또는 copy=true면 원본 유지하며 복사 이동)
/bp object move 10 0 -5
/bp object move 8 0 0 -c

# 아무 각도로 자유 회전 (축: x/y/z, 기본 y, mode=shear|smooth 선택 가능)
/bp object rotate 22.5 y
/bp object rotate 15 x mode=smooth

# 크기 조절 (0.25~4배, 축별 x y z 지정 가능)
/bp object scale 1.5
/bp object scale 1.2 1.8 1.2

# 반전 (생략·me면 시선 기준, 또는 x/y/z/동서남북)
/bp object flip me

# 복제 및 반복 무늬 이어 붙이기 (1~100회)
/bp object clone 6 0 0
/bp object repeat 4

# 블록 치환과 나무 수종 변경(모양 유지)
/bp object replace oak_planks spruce_planks
/bp object species birch

# 스캔 결과 종류별 정리
/bp object delete tree              # 자란 나무만 제거 (인공 나무 제외)
/bp object delete tree made=all     # 인공 나무까지 모두 제거
/bp object keep tree                # 나무와 땅만 남기고 건물·길·장식 정리

# 원본으로 복원 또는 현재 배치를 새 원본으로 확정
/bp object reset
/bp object bake
```

!!! tip "오브젝트를 파일(`.bpobj`)로 영구 보관하기"
    선택한 오브젝트는 `/bp schematic save <이름> from=object`로 저장하고, 나중에 `/bp schematic load`로 다시 불러올 수 있습니다.

---

## 2. 엔티티: 디스플레이와 갑옷 거치대 (`/bp entity`)

`/bp entity`는 바닐라 `/summon`이나 복잡한 SNBT 없이 **블록 디스플레이, 아이템 디스플레이, 글자 디스플레이, 갑옷 거치대**를 건축 요소처럼 배치하고 회전·크기 조절하는 카테고리입니다. 모든 변경은 `/bp history undo` 한 번으로 되돌아갑니다.

### 2.1 배치 (`/bp entity place`)

```bash
# 블록 디스플레이 (소수 크기, 회전, 빌보드, 밝기 지원)
/bp entity place block oak_stairs[facing=east] scale=0.5 yaw=45

# 시드 기반 무작위 크기·방향
/bp entity place block stone scale=pick(0.5,1,2) yaw=pick(0..359) seed=7

# 아이템 디스플레이
/bp entity place item diamond_sword yaw=45

# 글자 디스플레이 (따옴표로 묶은 줄 최대 4줄)
/bp entity place text "왕립 도서관" "열람실 입구" alignment=center

# 갑옷 거치대 (팔 표시, 관절 자세 지정)
/bp entity place armorstand arms=true head=0,30,0
```

### 2.2 조회 · 이동 · 회전 · 크기 · 편집

대상(`<targets>`) 자리에는 `@e[type=block_display,distance=..5]` 같은 바닐라 선택자나 UUID를 씁니다. 디스플레이·갑옷 거치대·마커만 안전하게 처리하며 일반 몹이나 플레이어는 건너뜁니다.

```bash
# 가까운 디스플레이·갑옷 거치대 목록 (채팅 줄을 누르면 편집 명령 자동 채움)
/bp entity list 16

# 소수 칸 단위 정밀 이동
/bp entity move @e[type=block_display,distance=..5] 0 0.25 0

# 회전 (여러 개를 선택하면 전체 중심 기준으로 함께 회전)
/bp entity rotate @e[type=block_display,distance=..5] 22.5 y

# 현재 크기의 배수로 확대·축소 (축별 y z 생략 가능)
/bp entity scale @e[type=block_display,limit=1,sort=nearest] 1.5
/bp entity scale @e[type=block_display,limit=1,sort=nearest] 2 0.5 1

# 복제 (거리 생략 시 X축 반 칸)
/bp entity clone @e[type=armor_stand,limit=1,sort=nearest] 2 0 0

# 내용·옵션 수정 및 초기화·삭제
/bp entity set block @e[type=block_display,limit=1,sort=nearest] spruce_stairs[facing=east]
/bp entity set item @e[type=item_display,limit=1,sort=nearest] golden_sword
/bp entity set text @e[type=text_display,limit=1,sort=nearest] "새 안내문"
/bp entity edit @e[type=text_display,limit=1,sort=nearest] background=none brightness=15
/bp entity reset @e[type=block_display,limit=1,sort=nearest]
/bp entity delete @e[type=text_display,distance=..5]
```

---

## 3. 에디터 GUI에서 기즈모로 엔티티·오브젝트 다루기

에디터 GUI(`Right Shift`)에서는 명령을 일일이 치지 않고 3D 화면에서 직접 조작할 수 있습니다.

- **좌측 엔티티 편집 패널**: 절대/상대 이동·회전·크기 입력, 디스플레이 블록·아이템·텍스트 속성, 갑옷 거치대 관절 슬라이더와 자세 프리셋 저장.
- **우측 엔티티·오브젝트 패널**: 근처 엔티티와 스캔된 오브젝트를 목록으로 살펴보고 다중 선택.
- **3D 기즈모**: 중심 기준 회전축 강조, 방향별 크기 조절과 AABB 8개 꼭짓점 핸들, 단방향 확장과 증분 조절, 작은 블록 디스플레이도 가리지 않는 선택 보조.

---

## 4. 실전 레시피

### 레시피 1: 참나무 숲을 모양 그대로 벚나무 숲으로 바꾸기

```bash
/bp object scan 32
/bp object use tree kind=oak
/bp object species cherry
```

### 레시피 2: 건물 정면에 15도 기울어진 미니 간판 디스플레이 만들기

```bash
/bp entity place block dark_oak_planks scale=2.5,0.6,0.15
/bp entity place text "빌드빨리 공방" alignment=center
/bp entity rotate @e[type=block_display,distance=..3] 15 y
```

---

## 관련 가이드

- [에디터 GUI 가이드](EDITOR_GUI_GUIDE.md) — 3D 기즈모와 좌·우 엔티티 패널 사용법
- [생성 가이드](GENERATE_GUIDE.md) — `object=true`로 비파괴 도형 오브젝트 만들기
- [설계도·기록 가이드](SCHEMATIC_AND_HISTORY_GUIDE.md) — `.bpobj` 저장과 되돌리기
