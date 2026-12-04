# BuildPali 명령어 완전 레퍼런스

**최종 업데이트**: 2026-09-30  
**상태**: docs 완전 통합 (모든 명령어 최신 - object 및 ai 모듈 포함)

---

## 카테고리 구조
- 모든 명령은 `/bp <category> <subcommand>` 형식으로 호출됩니다.
- 주요 카테고리: `sel`, `edit`, `clip`, `shape`, `gen`, `tool` (브러시 포함), `object` (월드 객체화), `ai` (AI 어시스턴트/플래너), `schem`, `util`, `nav`, `history`, `sys` (작업, 매크로, 별칭 포함).
- 모든 명령은 `/bp <category> ...` 구조를 따릅니다.

## 권한
- 각 카테고리에 권한 노드가 있습니다(`buildpali.edit`, `buildpali.sel` 등).
- LuckPerms 같은 권한 모드가 허용/거부하면 그 답을 따르고, 설정이 없으면 OP 레벨 2(일부 3)로 판단합니다.
- 노드 목록, 노드 이름 바꾸기, 함께 쓰는 모드: [서버 관리 가이드](SERVER_ADMIN_GUIDE.md)

---

## 명령어 목록

### 도움말
```bash
/bp help                     # 카테고리 목록
/bp help <category>          # 카테고리 상세
/bp help <category> <cmd>    # 단일 명령어 도움말
/bp sys info                 # 버전, 메모리, 실행 중인 편집 작업
```

---

### 선택 영역

```bash
/bp sel wand              # 선택 도구 (나무 도끼)
```

#### Wand 사용법
| 동작 | 결과 | 거리 |
|------|------|------|
| **왼쪽 클릭** | pos1 설정 | 블록 직접 클릭 |
| **오른쪽 클릭** | pos2 설정 | 블록 직접 클릭 |
| **Shift+왼쪽 클릭** | hpos1 설정 | 최대 512블록 (레이트레이싱) |
| **Shift+오른쪽 클릭** | hpos2 설정 | 최대 512블록 (레이트레이싱) |

```bash
/bp sel pos1              # 현재 위치를 pos1으로
/bp sel pos2              # 현재 위치를 pos2로
/bp sel pos1 <x> <y> <z>  # 좌표로 pos1 지정

/bp sel hpos1             # 바라보는 블록을 pos1으로 (장거리)
/bp sel hpos2             # 바라보는 블록을 pos2로 (장거리)

/bp sel info              # 선택 영역 정보

# 도형 기반 선택
/bp sel sphere <cx> <cy> <cz> <radius>              # 구형 선택
/bp sel cyl <cx> <cy> <cz> <radius> <height>        # 원통형 선택
```

#### 영역 조작
```bash
/bp sel expand <량> [방향]    # 확장
/bp sel contract <량> [방향]  # 축소
/bp sel shift <량> [방향]     # 이동

# 방향: up, down, north, south, east, west, me (플레이어 시선)
# 예시:
/bp sel expand 10 up         # 위로 10블록 확장
/bp sel shift 5              # 바라보는 방향으로 5블록 이동
```

---

### 영역 채우기

```bash
/bp edit set <패턴>

# 예시
/bp edit set stone                            # 돌
/bp edit set 50%oak_log,50%stone             # 50% 혼합
/bp edit set 30%stone,30%dirt,40%grass_block # 가중치 패턴
```

---

### 편집 명령 (Edit - /bp edit)

선택 영역(Selection)을 대상으로 블록을 채우고, 교체하고, 이동/변형합니다.  
>  **좌표 인라인 오버라이드 지원:**  
> `set`, `replace`, `walls`, `faces`, `outline`, `center`, `line` 명령은 선택 영역 대신 명령어 끝에 `[x1 y1 z1 x2 y2 z2]` 6개 좌표를 직접 붙여 즉석 실행할 수 있습니다. (커맨드 블록 및 매크로 최적화)

#### 1. 기본 채우기 / 교체
```bash
/bp edit set <패턴> [x1 y1 z1 x2 y2 z2]           # 영역 전체 채우기
/bp edit replace <대상> <교체> [x1 y1 z1 x2 y2 z2] # 특정 블록을 교체 (대상 생략 시 공기 제외 전체 교체)
/bp edit overlay <패턴>                           # 노출된 표면 바로 위에 패턴 한 겹 덮기
/bp edit naturalize                              # 상단 1칸=잔디, 하단 3칸=흙, 그 밑=돌로 자동 자연화
/bp edit lay <패턴>                               # 영역 내 각 수직 기둥의 최상단 블록을 패턴으로 치환
/bp edit air                                     # 선택 영역을 즉시 공기로 채우기 (//air)
```

#### 2. 구조 윤곽 및 중공
```bash
/bp edit walls <패턴> [x1 y1 z1 x2 y2 z2]         # 4면 수직 벽면만 채우기
/bp edit faces <패턴> [x1 y1 z1 x2 y2 z2]         # 상하/좌우/앞뒤 6면 모두 감싸기
/bp edit outline <패턴> [x1 y1 z1 x2 y2 z2]       # 바운딩 박스의 12개 모서리 골조만 생성
/bp edit center <패턴> [x1 y1 z1 x2 y2 z2]        # 선택 영역의 기하학적 중심점 블록 배치
/bp edit line <패턴> [x1 y1 z1 x2 y2 z2]          # pos1에서 pos2로 이어지는 직선(Bresenham) 긋기
/bp edit hollow [두께]                            # 속 비우기 (두께: 1~10, 기본값: 1)
```

#### 3. 이동, 복제, 돌출 (Move / Stack / Clone / Extrude)
```bash
/bp edit move <거리> [방향] [-s]                 # 블록 이동 (거리: 1~1000, 기본 방향: me)
/bp edit stack <횟수> [방향] [-s]                # 연속 반복 적재 (횟수: 1~100, 기본 방향: me)
/bp edit clone <거리> [방향] [-s]                # 원본 유지한 채 지정 오프셋에 복제본 생성
/bp edit extrude <거리> <방향>                   # 면 돌출/함몰 (거리: -64~64, 방향: north/south/east/west/up/down)

# 방향 인수: north, south, east, west, up, down, me (플레이어 시선)
# -s 플래그: 실행 후 선택 영역(Selection)도 함께 이동
```

#### 4. 회전 및 반전 (In-place Transform)
```bash
/bp edit rotate <각도>                           # 선택 영역 중심 기준 제자리 회전 (-270 ~ 270도)
/bp edit flip <x|y|z>                            # 선택 영역 중심 기준 제자리 반전 (축 지정)
```

#### 5. 자연 효과 및 생태계
```bash
/bp edit green                                   # 표면의 흙 블록을 잔디 블록으로 변환
/bp edit snow                                    # 표면 위에 1겹 눈 배치
/bp edit thaw                                    # 선택 영역 내 눈 레이어 및 얼음 제거
/bp edit flora [밀도]                             # 꽃/잔디 등 식생 무작위 배치 (밀도: 1~100%, 기본값: 10)
/bp edit forest [수종] [밀도]                     # 지표면에 숲 자동 식재 (수종: tree/oak/spruce/birch 등, 밀도: 0~100)
/bp edit smooth [반복횟수]                        # 지형 표면 높낮이 스무딩 (반복: 1~10, 기본값: 1)
/bp edit snowsmooth [반복] [최대적재]             # 눈 층 적설 스무딩 (반복: 1~10, 최대적재: 0~8)
```

#### 6. 월드 상태 및 물리 갱신
```bash
/bp edit fall                                    # 허공에 떠 있는 모래/자갈 등 중력 블록 낙하 처리
/bp edit update [shapes|physics]                 # 블록 연결 상태(펜스/유리판) 또는 물리 갱신
/bp edit fixblocks                               # 인접 블록 연결 모양 자동 보정
/bp edit light                                   # 선택 영역 주변 광원(Light) 강제 재계산
/bp edit regen                                   # 선택 영역을 월드 시드 기반 순수 원형으로 지형 재생성
```

#### 7. 변형 및 교환 (Deform / Swap / Remap)
```bash
/bp edit swap <블록1> <블록2>                     # 두 블록 종류를 서로 1:1 맞교환
/bp edit remap <원재질> <대상재질>                 # 목재/석재 등 재질 패밀리 일괄 변경 (`oak>spruce`도 됨)
/bp edit deform <수학식>                         # 3차원 수식 기반 형상 필터링/절삭
# 예: /bp edit deform "y+=sin(x/5)*3"            # 사인파 지형 왜곡
# 예: /bp edit deform "x^2+y^2+z^2 < 200"        # 구형 절삭
```

#### 마스크 (Mask) — 편집 필터 (유틸리티)
```bash
/bp util mask <식>                    # 마스크 설정 (현재 블록이 식에 맞는 위치만 편집)
/bp util mask                         # 마스크 해제 (인자 없이)
/bp util gmask <식>                   # 글로벌 마스크 설정 (모든 작업에 적용)
/bp util gmask                        # 글로벌 마스크 해제

# 마스크 식 문법:
# stone              → stone 블록만
# !air               → 공기 아닌 블록
# stone,dirt         → stone 또는 dirt
# !stone,dirt        → stone과 dirt가 아닌 블록
# y>64               → Y=64 이상
# y<128              → Y=128 미만
# y=64..128          → Y=64~128 범위
# mask1 & mask2      → AND 조합
# mask1 | mask2      → OR 조합
```

#### 통계 (유틸리티)
```bash
/bp util count <블록>                 # 선택 영역 내 특정 블록/패턴 수
/bp util distr [-d]                   # 블록 종류별 분포 통계 (-d: 블록 상태 포함)
/bp util searchitem <검색어> [페이지]  # 블록/아이템 ID·이름 검색

# 예시
/bp util count stone                  # stone 블록 수
/bp util distr                        # 선택 영역 블록 분포
/bp util distr -d                     # 블록 상태 포함 분포
/bp util searchitem stone             # stone 포함 블록/아이템 검색
/bp util searchitem stone 2           # 검색 결과 2페이지
```

---

### 도형 생성

- 모든 도형은 플레이어 위치에 생깁니다.
- 끝에 `h` 또는 `hollow`를 붙이면 속이 빈 도형이 됩니다.
- `<x> <y> <z>` 좌표를 받는 도형(구, 반구, 피라미드, 원)은 그 위치에 놓을 수 있습니다.

| 도형 | 명령 | 빈 도형 | 좌표 |
|---|---|---|---|
| 구 | `/bp shape sphere <블록> [반지름]` |  | `<x> <y> <z>` |
| 원기둥 | `/bp shape cylinder <블록> <반지름> <높이>` (`cyl`) |  | - |
| 원뿔 | `/bp shape cone <블록> <반지름> <높이>` |  | - |
| 피라미드 | `/bp shape pyramid <블록> <크기>` |  | `<x> <y> <z>` |
| 토러스 | `/bp shape torus <블록> <주반경> <부반경>` |  | - |
| 반구 | `/bp shape dome <블록> <반지름>` |  | `<x> <y> <z>` |
| 원 | `/bp shape circle <블록> <반지름> [축]` |  (테두리) | `<x> <y> <z>` |
| 타원체 | `/bp shape ellipsoid <블록> <rx> <ry> <rz>` |  | - |
| 직육면체 | `/bp shape cuboid <블록> <너비> <높이> <깊이>` |  | - |

```bash
/bp shape sphere stone 10
/bp shape sphere glass 15 hollow          # 속이 빈 유리 구
/bp shape sphere stone 10 100 64 200      # 좌표 지정
/bp shape cylinder oak_log 5 20
/bp shape cone dirt 10 20 h
/bp shape torus stone 20 5
/bp shape circle stone 10 z               # 원만 축을 받음: x, y(기본), z
/bp shape cuboid stone 10 20 15 hollow
```

- 원기둥과 원뿔은 늘 세로(Y축)입니다.
- 반구는 늘 위쪽입니다.
- 블록 자리에는 패턴(`50%stone,50%glass`, `$변수`)을 쓸 수 있습니다.

자연물:
```bash
/bp shape flora <반지름> [밀도]
/bp shape forest <종류> <반지름> [밀도]
/bp shape pumpkins <반지름> [밀도]
```

### 좌표와 영역 지정

- `/bp shape ...` 명령은 기본적으로 플레이어 위치를 기준으로 실행됩니다. 특정 좌표에 배치하려면 명령 끝에 `<x> <y> <z>`를 추가하세요.
  - 예: `/bp shape sphere stone 10 100 64 200`
- 편집 명령(`/bp edit set`, `replace`, `walls` 등)은 선택 영역이 필요합니다. `/bp sel wand`로 pos1/pos2를 지정한 뒤 실행하세요.
- 콘솔/커맨드 블럭에서 실행할 때도 동일하게 숫자 좌표를 명시하거나, 명령 전에 선택 영역을 만들어둬야 합니다.

---

### 클립보드 (Clipboard - /bp clip)

선택 영역을 메모리에 복사, 잘라내기, 변형(회전/반전), 붙여넣기 및 슬롯 파일로 관리합니다.

#### 1. 복사 및 잘라내기 (Copy & Cut)
```bash
/bp clip copy                      # 기본 복사 (플레이어 발 위치가 origin)
/bp clip copy -e                   # 엔티티(Entity) 포함 복사
/bp clip copy -b                   # 바이옴(Biome) 정보 포함 복사
/bp clip copy -eb                  # 엔티티 및 바이옴 동시 포함 복사
/bp clip lazycopy                  # 참조 기반 가상 복사 (붙여넣을 때 원본을 실시간 참조, FAWE 스타일)

/bp clip cut                       # 잘라내기 (클립보드 저장 후 원본은 공기로 치환)
/bp clip cut -e                    # 엔티티 포함 잘라내기
/bp clip cut -b                    # 바이옴 포함 잘라내기
```

#### 2. 붙여넣기 (Paste) 및 고급 플래그
```bash
/bp clip paste                     # 현재 플레이어 위치(origin 기준)에 붙여넣기

# 플래그 옵션 (단독 및 다중 조합 가능):
/bp clip paste -a                  # [-a] 공기(Air) 블록 무시 (기존 배경 블록 보존)
/bp clip paste -o                  # [-o] 원본 복사 위치(Origin)에 그대로 붙여넣기
/bp clip paste -s                  # [-s] 붙여넣은 영역을 자동으로 선택 영역(Selection)으로 지정
/bp clip paste -n                  # [-n] 히스토리(Undo)를 생성하지 않음 (대규모 작업 시 메모리 절약)

# 복합 플래그 예시:
/bp clip paste -a -o               # 원본 위치에 공기 제외하고 덮어쓰기
/bp clip paste -a -o -s            # 원본 위치에 공기 제외 붙여넣고 즉시 영역 선택
```

#### 3. 클립보드 변형 및 관리 (Transform & Manage)
```bash
/bp clip rotate <각도>             # 클립보드 회전 (-360~360도, 주로 90, 180, 270, -90)
/bp clip flip [방향]               # 클립보드 반전 (기본값: me - 시선 방향)
/bp clip share <플레이어>          # 다른 접속자에게 현재 클립보드 전송 및 공유
/bp clip info                      # 클립보드 크기(X×Y×Z), 블록 수, 원점(Origin) 정보
/bp clip clear                     # 클립보드 메모리 비우기
```

#### 4. flip 방향 옵션
| 방향 인수 | 설명 |
| :--- | :--- |
| `me` (또는 생략) | 플레이어가 바라보는 시선 방향 기준 반전 |
| `north`, `south`, `n`, `s` | Z축 기준 반전 (남북 뒤집기) |
| `east`, `west`, `e`, `w` | X축 기준 반전 (동서 뒤집기) |
| `up`, `down`, `u`, `d` | Y축 기준 반전 (상하 뒤집기) |

#### 5. 이름 기반 슬롯 관리
```bash
/bp clip save <이름>               # 현재 클립보드를 이름 슬롯에 저장
/bp clip load <이름>               # 저장된 슬롯을 활성 클립보드로 불러오기
/bp clip slots                     # 저장된 슬롯 목록 및 용량 확인
/bp clip delete <이름>             # 슬롯 삭제
```

---

### 고급 생성 (Gen)

복잡한 생성 명령어들을 다룹니다.

#### 미로 (Maze) — 선택 영역 필요
```bash
/bp gen maze <벽 패턴> [방크기] [벽두께] [옵션...] [x y z]
# 벽 패턴: 블록 하나(stone) 또는 섞임(50%stone,50%andesite), 상태 포함(oak_leaves[persistent=true])

# 옵션 (순서 자유)
# -a <알고리즘>   dfs(기본), prim, kruskal, grow, div, eller, bsp
# 원형·선택 모양·여러 층에서는 dfs/prim/kruskal/grow (div·eller·bsp는 dfs로)
# -s <모양>       rect(기본: 선택 영역 모양), circle, half, quarter
# -e <입구>       개수(3, 0은 닫힘) 또는 위치 목록: n ne e se s sw w nw, 45d(북쪽 기준 시계 방향 각도),
# X/Z(그 블록 자리에), in(반원·사분원의 중심 방에서 평평한 변/모서리로)
# 여러 층이면 층을 앞에: 3:n(아래부터 1), top:n. 없으면 1층 무작위 1개
# -l <층 수>      선택 높이를 나눠 쌓은 입체 미로(층마다 높이 3 이상), 층 사이는 비계
# -v <퍼센트>     층마다 위층으로 가는 방의 비율 (기본 2 — 층 사이 길은 지름길이라 많으면 쉬워짐)
# -c <방식>       층 사이: scaffolding(기본, 비계) 또는 ladder(서쪽 벽에 붙은 사다리; 원형은 비계)
# -w <너비>       문·통로 너비 (기본 2, 방보다 넓지 않게, 곡선에서는 2 이상)
# -r <시드>       같은 시드면 같은 미로 (결과 메시지에 쓴 시드가 나옴)
# -b <퍼센트>     막다른 곳을 그 비율만큼 옆 방과 뚫어 순환 길을 만듦 (기본 0: 길이 하나뿐인 미로)
# -g <블록>       입구에서 가장 먼 방(길을 따라)에 그 블록을 놓음 (목표)
# -p <블록>       그 방에서 가장 가까운 출구까지의 길(정답)에 블록을 깜. 걷는 층에 놓이니 카펫 같은
# 얇은 블록이면 그대로 걸을 수 있음(0.2칸보다 높은 블록이면 결과에 경고). 입구가 없으면(-e 0) 깔지 않음
# -p <블록>,first: 가장 가까운 출구 대신 첫 입구까지
# -m <재질/재질/...> 층마다 벽 재질(아래층부터, 모자라면 처음부터 다시). 각 재질은 패턴: 50%stone,50%andesite
# -d <난이도>     easy(prim, 순환 25%, 위층 길 10%) / normal(kruskal, 3%)
# hard(1%, div·grow·dfs 중 이 미로에서 가장 어려운 것을 재서 고름)
# 직접 쓴 옵션이 우선, 나머지만 채움
# x y z           반원·사분원이 향할 지점 (GUI는 조준한 블록을 보냄)

# 예시
/bp gen maze stone 3 1                          # 상자 미로, 입구 무작위 1개
/bp gen maze stone 5 1 -a prim                  # Prim 알고리즘
/bp gen maze stone_bricks 2 1 -s circle -e n,s  # 원형, 북·남 입구
/bp gen maze oak_leaves[persistent=true] 2 1 -s quarter -e ne,in   # 사분원, 바깥 입구 + 모서리 출구
/bp gen maze stone 3 1 -e 120/-45               # 그 블록 자리에 입구
/bp gen maze stone_bricks 2 1 -l 3 -v 20 -e s   # 3층, 방의 20%에 위층 길
/bp gen maze stone 3 1 -w 3 -r 42               # 문 너비 3, 시드 42
/bp gen maze stone 3 1 -b 30                    # 막다른 곳 30%를 뚫은 순환 미로
/bp gen maze stone_bricks 2 1 -l 3 -d hard -c ladder -g gold_block -e s,top:n   # 어려운 3층, 사다리, 목표, 맨 위 출구
/bp gen maze stone 3 1 -g gold_block -p red_carpet   # 목표와, 거기서 출구까지 빨간 카펫
/bp gen maze stone 3 1 -e n,s -g gold_block -p red_carpet,first   # 첫 입구(북쪽)에서 목표까지
/bp gen maze stone_bricks 2 1 -l 3 -m stone_bricks/mossy_stone_bricks/cracked_stone_bricks   # 층마다 다른 벽
```
> 선택 영역(pos1/pos2)을 먼저 설정해야 합니다. 원기둥·타원체·다각형 선택이면 미로가 그 모양을 따릅니다(방과 둘레 벽이 통째로 들어가는 칸만 씀). 벽 높이는 선택 영역 높이입니다.
> 마스크가 켜져 있으면 상자·선택 모양 미로는 마스크가 허락한 곳에 맞춰 만들어집니다(벽에 틈이 생기지 않음). 원형·반원·사분원은 선택 모양이나 마스크가 자른 방을 빼고, 남은 방 중 가장 큰 덩어리로 만듭니다. 빠진 방과 맞닿은 곳에는 벽이 남아 틈이 생기지 않습니다. 남는 방이 둘보다 적거나 바깥 둘레에 방이 하나도 없으면 거절합니다.
> div·eller는 꽉 찬 상자에서만 쓸 수 있습니다. 원형 미로나 잘린 선택 모양에서는 dfs로 만들고, 결과 메시지에 그렇게 적습니다. 원형 미로에 사다리를 고르면 벽이 휘어 있어 비계를 씁니다(이것도 메시지에 나옴).
> GUI에서는 왼쪽 도구 줄의 **미로** 도구(배치 묶음)를 쓰면 됩니다. 설정은 도구 칸에 있고, 선택 영역 위에 미리보기가 보이며, 월드를 클릭하면 만들어집니다. 미리보기는 서버와 같은 계산으로 미로를 미리 보여 줍니다. 켜면 시드가 정해져서, 그대로 생성하면 미리보기와 같은 미로가 됩니다. 선택 모양(원기둥 등)은 미리보기에 반영되지만, 마스크는 반영되지 않습니다. 기본 설정 아래 네 묶음(층 / 알고리즘·문·순환 길 / 입구·목표·정답 길 / 시드·미리보기)은 눌러서 펼칩니다.
> 미로마다 모든 방이 정확히 한 길로 이어집니다(여러 층이면 층을 오가는 길까지 포함).

#### 수식 기반 생성 (Generate) — 선택 영역 필요
```bash
/bp gen generate <블록패턴> <수학식>

# 수학식: 상대 좌표 (rx, ry, rz) 기준, 참인 위치에 블록 배치
# 예시
/bp gen generate stone x^2+y^2+z^2<100          # 구
/bp gen generate glass x^2+y^2<50               # 원기둥
/bp gen generate dirt sqrt(x^2+z^2)<20          # 원
/bp gen generate stone abs(x)+abs(z)<10         # 다이아몬드
/bp gen generate stone y < sin(x/5)*5           # 사인파 경계
```

#### 레이어 적용 (Layers) — 선택 영역 필요
```bash
/bp gen layers <레이어정의>

# 레이어정의: y=start-end:block,y=start-end:block,...  (Y 좌표 범위로 블록 지정)
# 예시
/bp gen layers y=0-10:stone,y=11-20:dirt,y=21-50:grass_block
/bp gen layers 0-5:bedrock,6-30:stone,31-60:dirt,61-64:grass_block
```

#### 높이맵 적용 (Heightmap)
```bash
/bp gen heightmap <파일> <블록패턴> [최대높이]

# 파일: 높이맵 이미지 파일 (PNG, JPG)
# 예시
/bp gen heightmap mountain.png stone 100
/bp gen heightmap terrain.jpg dirt,grass 200
```

#### 노이즈 지형 (Noise) — 선택 영역 필요
```bash
/bp gen noise <타입> [스케일]

# 타입: perlin, simplex, ridged, billow, voronoi, cellular, value
# 스케일: 0.01~100 (높을수록 거친 지형, 기본=1.0)
# 예시
/bp gen noise perlin 1.0                # 부드러운 Perlin 지형
/bp gen noise ridged 2.0               # 능선 지형
/bp gen noise voronoi 0.5              # 셀룰러/크랙 패턴
/bp gen noise billow 1.5               # 구름 모양 지형
```

#### 광석 생성 (Ore) — 선택 영역 필요
```bash
/bp gen ore <블록> <크기> [개수]

# 크기: 광맥 반지름 (1~64)
# 개수: 생성할 광맥 수 (기본=1)
# 예시
/bp gen ore diamond_ore 3 10           # 반지름 3의 다이아 광맥 10개
/bp gen ore iron_ore 5 20              # 반지름 5의 철 광맥 20개
```

#### 동굴 생성 (Caves) — 선택 영역 필요
```bash
/bp gen caves [밀도]

# 밀도: 0.1(조금)~1.0(많이), 기본=0.5
# 예시
/bp gen caves                          # 기본 밀도 (0.5)
/bp gen caves 0.3                      # 적은 동굴
/bp gen caves 0.8                      # 많은 동굴
```

#### 나무 생성 (Tree)
```bash
/bp gen tree <타입> [x y z]

# 타입: oak, birch, spruce, jungle, acacia, dark_oak, cherry, mangrove, bamboo, azalea
# big_oak, mega_spruce, mega_jungle
# 예시
/bp gen tree oak
/bp gen tree mega_spruce 100 64 200    # 좌표 지정
```

#### 바이옴 설정 (GenerateBiome)
```bash
/bp gen generatebiome <바이옴>

# 예시
/bp gen generatebiome forest
/bp gen generatebiome desert
/bp gen generatebiome swamp
```

---

원하는 서버에서 WorldEdit 호환 별칭이나 예제 돌 패턴을 사용하려면 [선택 설치용 팩](../../../examples/presets)의 해당 JSON을 서버의 `config/buildpali/presets/`에 넣고 서버를 시작하세요. 설치한 팩은 `/bp sys preset list`에서 확인할 수 있습니다.

### 별칭 (Alias)

자주 쓰는 명령어를 짧은 이름으로 저장

```bash
# 인자 문법·자동완성·내보내기: ALIAS_GUIDE.md
/bp sys alias add <이름> <명령어>
/bp sys alias info <이름>
/bp sys alias list
/bp sys alias remove <이름>
/bp sys alias clear

# 예시
/bp sys alias add stone10 bp shape sphere stone 10
/bp sys alias add wall bp edit set stone_bricks

# 인자 자리가 있는 별칭
/bp sys alias add glassball bp shape sphere glass {radius:int=8} hollow
/bp glassball 20            # → /bp shape sphere glass 20 hollow
```

**제한사항**: 기본 명령어 이름(set, sphere, undo 등)은 별칭으로 사용 불가

---

### 실행 취소 / 다시 실행

```bash
/bp history undo              # 마지막 작업 취소
/bp history undo <횟수>       # 여러 작업 취소
/bp history redo              # 다시 실행
/bp history redo <횟수>
```

---

### 플레이어 속도

```bash
/bp util speed               # 현재 이동 속도 표시
/bp util speed <배수>        # 걷기/비행 속도 설정 (0.1~10.0)
/bp util speed reset         # 기본 속도(1.0x)로 초기화

# 예시
/bp util speed 2             # 2배 빠르게
/bp util speed 0.5           # 절반 속도
```

---

### 작업 관리

```bash
/bp sys job status             # 작업 큐 상태
/bp sys job list               # 활성 작업 목록
/bp sys job pause [id|all]     # 작업 일시정지
/bp sys job resume [id|all]    # 작업 재개
/bp sys job stop [id|all]      # 작업 중지(변경 유지)
/bp sys job cancel [id|all]    # 작업 취소(변경 롤백)
```

---

### 성능

```bash
/bp sys info          # 버전, Java, 메모리, 실행 중인 편집 작업
/bp sys threads       # 스레드 수, 편집 작업 스레드 수, 내 대기열
/bp sys report        # 진단 보고서를 파일로 저장
```

---

스레드 수를 바꾸는 명령은 없습니다. `/bp sys threads`는 보기만 합니다.

---

## 패턴 문법

| 형식 | 예시 | 설명 |
|------|------|------|
| 단일 | `stone` | 돌 블록 |
| 네임스페이스 | `minecraft:stone` | 전체 ID |
| 모드 | `create:cogwheel` | 모드 블록 |
| 랜덤 | `stone,dirt,sand` | 균등 분포 |
| 가중치 | `50%stone,50%dirt` | 비율 지정 |

---

## 팁

### 탭 자동완성
```bash
/bp shape sphere [TAB]              # 블록 목록
/bp shape sphere minecraft:oa[TAB]  # oak 관련 필터
```

### 이동 속도 권장값
- 기본: 1.0
- 빠르게: 2.0~3.0
- 매우 빠르게: 5.0~10.0
- 느리게: 0.5

### 중공(Hollow) 옵션
```bash
/bp shape sphere stone 10 h      # h 접미사
/bp shape sphere stone 10 hollow # hollow 키워드
```

---

## 주의사항

1. `/bp edit set`은 선택 영역 필요 (`pos1`, `pos2`)
2. 도형은 플레이어 위치 기준이며, 필요하면 `<x> <y> <z>` 좌표를 명시
3. 큰 도형(반지름 50+)은 서버 렉 가능
4. WorldEdit과 **별개 모드** - `/bp`만 사용

---

## 추가된 기능 (v0.5 ~ v0.7)

### 마스크 (유틸리티)
```bash
/bp util mask #existing                    # 공기가 아닌 모든 블록
/bp util mask #surface                     # 공기에 노출된 블록
/bp util mask #wall                        # 수평 방향만 노출된 블록
/bp util mask #underground                 # 전혀 노출되지 않은 블록
/bp util mask "#noise[0.1,0.7]"            # Perlin 노이즈 마스크
/bp util mask "#offset[0,-1,0]stone"       # 아래 블록이 stone인 위치만
/bp util mask "%50"                        # 50% 확률로만 적용 (새)
/bp util mask "%25"                        # 25% 확률
```

### 패턴
```bash
/bp edit set #clipboard                    # 클립보드 내용을 공간적 패턴으로
/bp edit set ##                            # 현재 블록 유지
/bp edit set #hand                         # 손에 든 블록
/bp edit set #biome                        # 바이옴 표면 블록
/bp edit set "%2%grass_block"              # 상위 2레이어 표면만
/bp edit set "#perlin[0.05](stone,dirt,grass_block)"  # 노이즈 패턴 (새)
```

### 선택
```bash
/bp sel fuzzy [max]                        # 연결된 같은 블록 전부 선택
/bp sel sphere <cx cy cz r>               # 구형 선택
/bp sel cyl <cx cy cz r h>               # 원통형 선택
/bp sel ellipsoid <cx cy cz rx ry rz>    # 타원체 선택 (새)
/bp sel grow [amount]                     # 인접 블록으로 확장 (새)
/bp sel union                             # 현재 + 저장 영역 합집합 (새)
/bp sel intersect                         # 교집합 (새)
/bp sel subtract                          # 차집합 (새)
/bp sel expandvert                        # 전체 높이로 확장
```

### 유틸리티 (위치/분석/도구)
```bash
/bp util drain [radius]                   # 물/용암 제거
/bp util fill <pattern> <r> [depth]       # 구멍 채우기
/bp util removeabove/removebelow          # 상/하 블록 제거
/bp util extinguish [radius]              # 불 끄기
/bp edit fall                             # 중력 시뮬레이션 (선택 영역)
/bp util butcher [radius] [-p/-n/-a]     # 몹 제거
/bp util fixlighting                      # 조명 갱신
/bp util distr -d                         # 블록 상태까지 세부 분포 (새)
# 블록 엔티티 NBT 보기/편집: 편집기의 NBT 패널
```

### 스냅샷
```bash
/bp history snapshot [name]               # 선택 영역 스냅샷 저장
/bp history restore [name]                # 스냅샷 복원
/bp history snapshots                     # 목록
/bp history delsnap <name>               # 삭제
```

### 클립보드
```bash
/bp clip copy -e                          # 엔티티 포함 복사
/bp clip share <플레이어>                 # 클립보드 공유 (새)
/bp clip save/load/slots/delete          # 이름 기반 슬롯
```

### 설계도 (스키매틱)
```bash
/bp schem save <이름>                     # 클립보드를 config/buildpali/schematics/<이름>.nbt로 저장
/bp schem load <이름>                     # 불러오기 (.nbt, 3D I/O 모듈이 있으면 .schem .schematic .litematic도)
/bp schem list                            # 목록 (WorldEdit 폴더의 파일도 함께, 읽기 전용)
/bp schem export <이름> [-f]              # WorldEdit 폴더에 .schem으로 내보내기 (3D I/O 모듈 필요)
/bp schem code [이름]                     # 공유 코드(bpstruct1:...)를 복사
/bp schem formats                         # 이 서버가 읽고 쓰는 형식
/bp schem materials                       # 클립보드 재료 목록
/bp schem verify start <파일> [x y z]     # 설계도대로 지었는지 표시 (3D I/O 모듈)
```
- 저장 형식은 바닐라 구조물 파일(`.nbt`)입니다. 구조물 블록과 `/place template`도 이 파일을 읽습니다.
- 구·원기둥·올가미로 복사하면 그 모양 안의 칸만 저장되어, 붙여 넣을 때 모양 밖은 그대로 남습니다. `.schem`은 상자 하나를 채우는 형식이라 빈칸이 공기로 저장됩니다.
- 2026-10 이전의 `.bpschem` 파일과 `bpschem1:` 공유 코드는 더 이상 열리지 않습니다.

### Curve / Gen
```bash
/bp gen curve waypoint [x y z]           # 웨이포인트 추가
/bp gen curve run <pattern> [t] [thick]  # 곡선 생성
/bp gen maze stone 3 1 -a prim -s circle   # 미로 (7 알고리즘, 4 모양, 입구·층 옵션)
```

> **스크립팅 대신 매크로**: `/bp sys macro record <이름>` → 실행 → `/bp sys macro stop`  
> 재생: `/bp sys macro play <이름>` | 목록: `/bp sys macro list`

---

## 문제 해결

| 오류 | 해결 |
|------|------|
| "No selection" | `/bp sel wand`로 영역 선택 |
| "Unknown block" | `/bp shape sphere [TAB]`으로 확인 |
| 별칭 안됨 | `/bp sys alias list`로 확인 |
| 비행 느림 | `/bp util speed 3` |
| #surface 작동 안함 | WorldAwareMask — 편집 실행 시 자동 주입됨 |

---

**BuildPali는 독립 모드입니다. `/bp` 명령어만 사용하세요!**

---

### 지형 명령어

#### 브러시 설정
```bash
/bp terrain brush <type> [radius] [intensity]
```
- **type**: `smooth`, `erode`, `raise`, `lower`
- **radius**: 브러시 반경 (기본값: 5, 최대: 50)
- **intensity**: 강도 (기본값: 0.5, 범위: 0.0~1.0)

#### 지형 생성
```bash
/bp terrain generate <type> [radius] [seed]
```
- **type**: `perlin`, `simplex`, `flat`
- **radius**: 생성 반경 (기본값: 32, 최대: 128)
- **seed**: 노이즈 생성 시드 (기본값: 현재 시간)

---

### 네비게이션 명령어

#### 나침반 사용
- **왼쪽 클릭**: `/bp nav jumpto <x> <y> <z>`
- **오른쪽 클릭**: `/bp nav thru <x> <y> <z>`

---

### 매개변수 활용

#### 사용자 정의 매개변수 (`$변수`)
```bash
/bp sys args add <name> <value>
/bp edit set $<name>          # 단어 안에서도: 50%$<name>,dirt
/bp edit set $<name>[2]       # 목록의 두 번째 항목
/bp edit set $<name>?         # 비율에 따라 하나를 무작위로
```
- 문자 그대로의 `$`는 `$$`로 씁니다. 없는 변수는 그대로 두고 알려 줍니다.
- 변수는 `config/buildpali_args.json`에 저장되어 재시작 후에도 남습니다.
- 예시:
  ```bash
  /bp sys args add blocks stone,dirt,grass_block
  /bp edit set $blocks
  ```
- 결과: `stone,dirt,grass_block`으로 치환

---

### 성능 및 부작용 제어

#### 고속 모드 및 부작용 설정
```bash
/bp util fast [on|off]                # 고속 배치 모드 토글/설정
/bp util perf [effect] [state]        # 조명/이웃 갱신 등 배치 부작용 제어
```
- 대규모 편집 시 불필요한 블록 갱신/조명 계산을 줄여 처리 속도를 높입니다.

---

### 월드 객체화 (World Object - /bp object)

월드 내 연결된 구조체나 건축물을 단일 **독립 객체(Object)**로 감지하고, 선택, 이동, 복제, 회전, 변환할 수 있는 기능입니다.

#### 1. 객체 탐지 및 선택
```bash
/bp object scan [radius]       # 주변 구조체 스캔 (반경 5~50, 기본값: 15)
/bp object list                # 감지된 객체 목록 표시
/bp object select <id>         # 특정 ID의 객체 선택
/bp object target              # 시선(Raycast)이 향하는 객체 즉시 선택
/bp object next                # 다음 객체 순차 선택
/bp object prev                # 이전 객체 순차 선택
/bp object deselect            # 객체 선택 해제
/bp object info                # 선택된 객체의 크기, 블록 수, 경계 정보 확인
```

#### 2. 객체 조작 및 변형
```bash
# 객체 상대 이동 (선택적 -copy 옵션으로 복사 이동 지원)
/bp object move <dx> <dy> <dz> [-copy]

# 객체 회전 (-360 ~ 360도)
/bp object rotate <degrees>

# 축 기준 반전 (x, y, z)
/bp object flip <axis>

# 객체 복제 (오프셋 지정 가능)
/bp object clone [dx] [dy] [dz]

# 객체 삭제 (공기 블록으로 치환)
/bp object delete

# 객체 내 특정 블록 치환
/bp object replace <from> <to>

# 객체 배치 레시피 반복 실행 (1~100회)
/bp object recipe repeat <count>

# 객체 구조 및 연결성 분석
/bp object analyze
```

---

### AI 어시스턴트 및 플래너 (AI - /bp ai)

LLM(로컬 Ollama 또는 클라우드 OpenAI 모델)을 기반으로 인게임 건축 계획 수립, 다단계 빌드 파이프라인, 대화형 코파일럿을 지원합니다.  
*(※ 상세 가이드: `docs/guides/ai/LOCAL_LLM_GUIDE.md` 참조)*

#### 1. 대화 및 에이전트 인터랙션
```bash
/bp ai chat <message>          # AI 어시스턴트와 자유 대화 및 건축 자문
/bp ai agent <prompt>          # 자연어 프롬프트를 바탕으로 건축 계획 수립 및 대기열 등록
/bp ai approve                 # 제안된 AI 건축 변경 사항 승인 및 실행
/bp ai reject                  # 제안된 AI 대기 작업 취소 및 폐기
/bp ai status                  # 현재 AI 세션 상태, 대기 작업 수 확인
/bp ai reload                  # AI 설정 및 프롬프트 템플릿 재로딩
/bp ai reset                   # 현재 세션 대화 및 상태 초기화
```

#### 2. 다단계 건축 플래너 (Multi-Step Plan)
```bash
/bp ai plan start [force] <goal>       # 목표 기반 건축 계획 생성 (대형 작업 시 force)
/bp ai plan large [force] <goal>       # 대규모 구조물 전용 플랜 생성
/bp ai plan refine <note>              # 생성된 플랜에 추가 피드백/수정사항 반영
/bp ai plan finalize                   # 플랜 확정
/bp ai plan status                     # 현재 플랜의 진행 단계 확인
/bp ai plan execute                    # 현재 단계 연산 실행
/bp ai plan next                       # 다음 단계로 이동
/bp ai plan auto <true|false>          # 각 단계를 자동으로 연속 실행할지 설정
/bp ai plan feedback <message>         # 실행 결과에 대한 피드백 전송
```

#### 3. 모듈 & 파이프라인 (Build Modules)
```bash
# 모듈 단위 실행
/bp ai module list                     # 등록된 빌드 모듈(기초, 벽, 지붕 등) 목록
/bp ai module info <id>                # 모듈 상세 설명 및 요구사항 확인
/bp ai module run <id> <goal>          # 특정 모듈 단독 실행
/bp ai module run-until <id> [max] <goal> # 결과가 충분할 때까지 다시 실행 (max 1~20, 기본 5)

# 파이프라인 프리셋 실행
/bp ai pipeline list                   # 파이프라인 프리셋 목록
/bp ai pipeline run <preset> <goal>    # 프리셋 일괄 실행
/bp ai pipeline run-until <preset> [max] <goal> # 결과가 충분할 때까지 다시 실행 (max 1~20, 기본 5)
/bp ai pipeline define <name> <csv>    # 모듈 id로 프리셋 만들기 (예: terrain,building,decoration)

# 모듈이 쓰는 프롬프트
/bp ai prompts list                    # 덮어쓰기 폴더의 프롬프트 파일 목록
/bp ai prompts reload                  # 프롬프트 파일 다시 읽기
/bp ai prompts show <id>               # 모듈이 지금 쓰는 프롬프트
/bp ai prompts reset <id>              # 메모리 안 덮어쓰기 지우기
```

#### 4. AI 전용 히스토리
```bash
/bp ai history list                    # AI 생성 작업 기록 조회
/bp ai history undo [count]            # AI 작업만 선택적 되돌리기 (1~50회)
/bp ai history redo [count]            # AI 작업 다시 실행 (1~50회)
/bp ai history clear                   # AI 히스토리 비우기
```

#### 5. 실시간 설정 관리
```bash
/bp ai config                          # 현재 AI 설정 요약
/bp ai config useLocal <true|false>    # 로컬 LLM(Ollama 등) 사용 여부
/bp ai config model <model>            # 클라우드 모델 선택 (gpt-4o, o1-mini 등)
/bp ai config localModel <name>        # 로컬 모델 이름 지정
/bp ai config apiKey <key>             # OpenAI API Key 설정
/bp ai config temperature <val>        # 생성 온도 설정 (0.0 ~ 1.0)
/bp ai config autoExecute <true|false> # 승인 과정 없이 즉시 실행할지 여부
/bp ai config maxTokens <count>        # 최대 출력 토큰 수
```

#### 6. 건축 분석 및 품질 평가
```bash
/bp ai evaluate [scores]               # 선택 영역 건축물 품질 평가 감사
/bp ai colorvariance                   # 블록 색상 대비 및 분산도 분석
/bp ai analyzeTree                     # 구조물/나무 프랙탈 분석
/bp ai strategy status                 # 전략별 성능 및 성공률 모니터링
```

#### 7. MCP 도구 서버 (`/bp ai mcp`)
```bash
/bp ai mcp status                      # 로컬 MCP v1 HTTP 서버 상태 및 토큰 파일 경로 확인
/bp ai mcp start [port]                # 로컬 루프백(127.0.0.1) MCP 서버 시작 (기본 포트 25580)
/bp ai mcp stop                        # MCP 서버 중지
/bp ai mcp proposals                   # 외부 에이전트가 제출한 대기 중 편집 제안 목록 조회
/bp ai mcp approve <id>                # 대기 중인 MCP 편집 제안 승인
/bp ai mcp apply <id>                  # 대기 또는 승인된 MCP 편집 제안을 월드에 적용
/bp ai mcp reject <id>                 # MCP 편집 제안 거절(폐기)
/bp ai mcp trace [on|off]              # 옵트인 로컬 MCP 트레이스 기록 확인 및 전환
```
