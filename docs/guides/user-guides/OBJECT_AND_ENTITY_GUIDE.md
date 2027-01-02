# 오브젝트 · 엔티티 가이드 (`object` · `entity`)

빌드빨리는 단순한 상자 복사·붙여넣기를 넘어, 월드의 나무·건물·장식을 **땅과 자동으로 분리된 독립 객체(`/bp object`)**로 다루고, **블록·아이템·글자 디스플레이와 갑옷 거치대(`/bp entity`)**를 3D 에디터 기즈모와 명령어로 정밀 제어하는 전용 카테고리를 제공합니다.

<figure class="bp-shot" markdown>
![비파괴 기울임 원기둥 오브젝트, 블록 디스플레이, 글자 디스플레이, 갑옷 거치대](../../assets/images/shot-object-entity.png)
<figcaption>실제 실행 결과 — 비파괴 기울임 석영 원기둥(<code>object=true</code>), 크기·방향을 조절한 블록·아이템 디스플레이, 텍스트 디스플레이, 자세를 지정한 갑옷 거치대</figcaption>
</figure>

---

## 1. 월드 객체화 (`/bp object`)

일반 월드 편집에서는 숲에서 나무 한 그루만 옮기거나 건물을 22.5도 기울이려면 선택 상자를 일일이 맞춰야 하고, 아래 땅이 함께 뜯기거나 회전을 반복할수록 블록 모양이 뭉개집니다. `/bp object`는 이 문제를 두 가지 구조로 해결합니다.

1. **자동 지형 분리와 개체 분할**: `/bp object scan`이 땅(지형)을 분리해 제외하고, 숲처럼 잎이 서로 맞닿아 있어도 줄기와 수관을 추적해 나무를 한 그루씩 나눕니다. 나무를 옮기거나 지워도 아래 땅에는 구멍이 나지 않습니다.
2. **원본 보존 비파괴 변환**: 오브젝트는 처음 스캔하거나 불러온 **원본 블록을 그대로 기억**합니다. 회전·크기 조절을 여러 번 시도해도 항상 원본에서 다시 계산하며, `/bp object reset`으로 언제든 처음 모습으로 되돌릴 수 있습니다.

<figure class="bp-shot" markdown>
![월드 객체화 비파괴 편집 흐름도](../../assets/images/object-entity-flow.svg)
<figcaption>자동 스캔(땅 분리) → 개체·종류 선택 → 자유 각도 회전·크기·수종 변경 → reset 복원 또는 bake 확정·.bpobj 영구 저장</figcaption>
</figure>

### 1.1 스캔과 객체 선택

| 명령 | 인자·옵션 | 설명 |
|---|---|---|
| `/bp object scan` | `[반경] [at=x,y,z]` | 선택 영역(선택 없으면 주변 15칸)을 스캔해 나무·건물·장식을 개별 객체로 분리 |
| `/bp object list` | — | 감지된 객체 번호, 분류(나무·건물 등), 크기 목록 출력 |
| `/bp object target` | — | 십자선(시선)이 가리키는 객체를 즉시 선택 |
| `/bp object use` | `<id\|종류> [kind=<세부>]` | ID·번호로 하나를 고르거나 `tree kind=oak`처럼 특정 종류를 한꺼번에 선택 |
| `/bp object next` / `prev` | — | 스캔한 객체 사이를 앞뒤로 순환 선택 |
| `/bp object info` / `analyze` | — | 선택된 객체의 경계 크기, 복셀 수, 연결성 분석 |
| `/bp object clear` | — | 현재 객체 선택 해제 |

### 1.2 이동 · 자유 회전 · 크기 · 수종 변경 · 일괄 정리

```bash
# 상대 이동 (-c 또는 copy=true를 붙이면 원본을 남기고 복사 이동)
/bp object move 10 0 -5
/bp object move 8 0 0 -c

# 임의 각도 회전 (-360..360도, 축: x|y|z 기본 y, mode=shear|smooth 선택 가능)
/bp object rotate 22.5 y                # 3중 전단(shear) 회전으로 부피와 틈 최소화
/bp object rotate 15 x mode=smooth     # 부드러운 보간 회전

# 크기 조절 (0.25..4배, 축별 x y z 지정 가능)
/bp object scale 1.5
/bp object scale 1.2 1.8 1.2

# 반전 (생략·me면 바라보는 방향, 또는 x|y|z|north|south|east|west)
/bp object flip me

# 복제 및 반복 무늬 이어 붙이기 (1..100회)
/bp object clone 6 0 0
/bp object repeat 4

# 오브젝트 안의 블록 치환 / 나무 수종 변경(가지·잎 모양은 그대로 유지!)
/bp object replace oak_planks spruce_planks
/bp object species cherry

# 스캔 결과 종류별 일괄 정리 (땅은 항상 유지)
/bp object delete tree                 # 자연 생성 나무만 삭제 (인공 나무 유지)
/bp object delete tree made=all        # 인공 나무까지 모두 삭제
/bp object keep tree                   # 나무와 땅만 남기고 건물·길·장식 삭제

# 원본 복원, 현재 배치 확정(reset 불가), .bpobj 영구 저장
/bp object reset
/bp object bake
/bp schematic save giant_cherry from=object
```

---

## 2. 엔티티: 디스플레이와 갑옷 거치대 (`/bp entity`)

바닐라 `/summon`이나 복잡한 JSON·SNBT를 외우지 않고도 **블록 디스플레이, 아이템 디스플레이, 글자 디스플레이, 갑옷 거치대**를 건축 부재처럼 정밀 배치·회전·크기 조절할 수 있습니다. 모든 변경은 `/bp history undo` 한 번으로 되돌아갑니다.

### 2.1 엔티티 배치 (`/bp entity place`)

| 명령 | 주요 옵션 | 예시 |
|---|---|---|
| `/bp entity place block <블록>` | `at=`, `scale=`, `yaw=`, `billboard=`, `brightness=`, `seed=` | `/bp entity place block oak_stairs[facing=east] scale=0.5 yaw=45` |
| `/bp entity place item <아이템>` | `at=`, `scale=`, `yaw=`, `billboard=`, `brightness=` | `/bp entity place item diamond_sword scale=1.5 yaw=45` |
| `/bp entity place text "<1>" ...` | 최대 4줄, `alignment=`, `background=`, `brightness=`, `shadow=`, `see_through=` | `/bp entity place text "왕립 도서관" "열람실 입구" alignment=center` |
| `/bp entity place armorstand` | `at=`, `arms=true`, `head=x,y,z`, `body=`, `left_arm=`, `right_arm=`, `left_leg=`, `right_leg=` | `/bp entity place armorstand arms=true head=0,30,0` |

!!! tip "시드 기반 무작위 배치 (`pick()`)"
    크기와 방향에 `pick()`과 `seed=`를 쓰면 자갈·소품 디스플레이를 자연스럽게 흩뿌리면서도 같은 결과를 재현할 수 있습니다.
    ```bash
    /bp entity place block stone scale=pick(0.5,1,2) yaw=pick(0..359) seed=7
    ```

### 2.2 조회 · 정밀 이동 · 중심 회전 · 크기 · 편집

대상(`<targets>`) 자리에는 `@e[type=block_display,distance=..5]` 같은 바닐라 선택자나 UUID를 씁니다. 빌드빨리는 **디스플레이·갑옷 거치대·마커만 안전하게 필터링**하므로 실수로 주변 주민·동물·플레이어가 지워지거나 움직일 걱정이 없습니다.

<div class="bp-symmetry bp-symmetry--panel" markdown>
<div class="bp-sym-col" markdown>
<span class="bp-sym-badge bp-sym-badge--cli">:material-console: CLI · 명령어 (/bp)</span>

```bash
# 가까운 순서대로 목록 출력 (채팅 줄 클릭 시 편집 명령 자동 입력)
/bp entity list 16

# 소수 칸 단위 정밀 이동 & 중심(Pivot) 기준 묶음 회전
/bp entity move @e[type=block_display,distance=..5] 0 0.25 0
/bp entity rotate @e[type=block_display,distance=..5] 22.5 y

# 크기 배율 · 복제 · 내용/속성 교체 · 초기화 · 삭제 · 아이템 정리
/bp entity scale @e[type=block_display,limit=1,sort=nearest] 1.5
/bp entity clone @e[type=armor_stand,limit=1,sort=nearest] 2 0 0
/bp entity set block @e[type=block_display,limit=1,sort=nearest] spruce_stairs[facing=east]
/bp entity set item @e[type=item_display,limit=1,sort=nearest] golden_sword
/bp entity set text @e[type=text_display,limit=1,sort=nearest] "새 안내문"
/bp entity edit @e[type=text_display,limit=1,sort=nearest] background=none brightness=15
/bp entity reset @e[type=block_display,limit=1,sort=nearest]
/bp entity delete @e[type=text_display,distance=..5]
/bp near remove entity item 40
```
</div>
<div class="bp-sym-col" markdown>
<span class="bp-sym-badge bp-sym-badge--gui">:material-monitor-dashboard: GUI · Entities 작업공간 (전체 인자)</span>

<div class="bp-panel-pair" markdown>
<div class="bp-panel-dock" markdown>
<div class="bp-panel-dock-bar"><span>Entities · 전체 패널</span><span>스크롤 ↕</span></div>
<div class="bp-panel-scroll" markdown>
![엔티티 작업공간 전체 인자 스크롤 패널](../../assets/images/panel-entity-full.png#only-dark)
![엔티티 작업공간 전체 인자 스크롤 패널](../../assets/images/panel-entity-full-light.png#only-light)
</div>
</div>
<div markdown>
![빌드빨리 에디터 좌측 Entities 작업공간과 3D 회전 기즈모 및 우측 인스펙터](../../assets/images/shot-entity-gizmo.png#only-dark)
![빌드빨리 에디터 좌측 Entities 작업공간과 3D 회전 기즈모 및 우측 인스펙터](../../assets/images/shot-entity-gizmo-light.png#only-light)

- **좌측 Entities 스크롤 패널**: 생성 4종, 복제·삭제·`/summon` 복사, 위치·각도·상대 증분, 토글 5종(`Show Arms`~`Disable Gravity`), 관절 6축(`Head`~`Right Leg`), 포즈 슬롯, `Edit NBT`, 주변 엔티티 목록, `Clear Dropped Items`.
- **3D 기즈모 & 우측 인스펙터**: 중심 회전축 강조와 실시간 수치 읽기 전용 확인.
- **기즈모의 축**: 엔티티 하나는 자기 축을 따라 움직이고 돕니다. 패널의 **좌표 기준**에서 월드 축으로 바꿀 수 있습니다. 갑옷 거치대는 몸이 향한 쪽만 따르고, 크기는 언제나 자기 축을 따릅니다. 여러 개를 고르면 월드 축과 공통 중심을 씁니다. 블록 선택 영역은 늘 월드 축입니다.
</div>
</div>
</div>
</div>

---

## 3. 실전 워크플로

### 워크플로 1: 참나무 숲 전체를 모양 그대로 벚나무 숲으로 변신시키기

```bash
/bp object scan 32
/bp object use tree kind=oak
/bp object species cherry
```

### 워크플로 2: 기울어진 미니 디스플레이 간판과 전시대 꾸미기

```bash
# 1. 간판 바탕 블록 디스플레이와 글자 디스플레이 배치
/bp entity place block dark_oak_planks scale=2.5,0.7,0.15
/bp entity place text "빌드빨리 공방" "오전 9시 개장" alignment=center brightness=15

# 2. 두 디스플레이를 중심 기준으로 함께 15도 회전
/bp entity rotate @e[type=block_display,distance=..4] 15 y
/bp entity rotate @e[type=text_display,distance=..4] 15 y
```

---

## 4. 자주 겪는 문제 해결

??? warning "`/bp object reset`을 눌렀는데 처음 모습으로 돌아가지 않아요"
    `/bp object bake`를 실행하면 현재 배치가 새 원본으로 굳어지며 이전 원본은 버려집니다. 되돌리기가 필요하다면 `/bp history undo`를 사용하세요.

??? warning "작은 블록 디스플레이(`scale=0.2`)를 뷰포트에서 잡기 어려워요"
    에디터 우측 **엔티티** 패널 목록에서 클릭해 선택하거나, 좌측 엔티티 편집 패널의 **상대 증분** 버튼으로 정밀하게 크기와 위치를 조절하세요.

??? warning "명령 블록이나 `/execute as <몬스터>`로 `/bp entity`를 실행했더니 거절돼요"
    엔티티 명령은 플레이어 실행 컨텍스트에서만 동작합니다. 데이터팩·자동화 연동 시에는 `/bp edit` 또는 `/bp generate`를 사용하세요.

---

## 관련 가이드

- [에디터 GUI 가이드](EDITOR_GUI_GUIDE.md) — 3D 기즈모와 좌·우 엔티티 패널 사용법
- [생성 가이드](GENERATE_GUIDE.md) — `object=true`로 비파괴 도형 오브젝트 만들기
- [설계도·기록 가이드](SCHEMATIC_AND_HISTORY_GUIDE.md) — `.bpobj` 파일 저장과 분기형 되돌리기
