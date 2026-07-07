# BuildPali 명령어 완전 레퍼런스

**최종 업데이트**: 2026-02-04  
**상태**: docs 완전 통합 (모든 명령어 최신)

---

## 카테고리 구조
- 모든 명령은 `/bp <category> <subcommand>` 형식으로 호출됩니다.
- 주요 카테고리: `sel`, `edit`, `clip`, `shape`, `gen`, `tool` (브러시 포함), `schem`, `util`, `nav`, `history`, `sys` (작업, 매크로, 별칭 포함).
- 모든 명령은 `/bp <category> ...` 구조를 따릅니다.

## 권한
모든 `/bp` 명령어는 OP(퍼미션 레벨 2) 이상 필요

---

## 📚 명령어 목록

### 도움말
```bash
/bp help                     # 카테고리 목록
/bp help <category>          # 카테고리 상세
/bp help <category> <cmd>    # 단일 명령어 도움말
/bp info                     # 모드 정보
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

### 편집 명령 (Edit)

#### 기본 채우기 / 교체
```bash
/bp edit set <패턴>                   # 선택 영역 전체 채우기
/bp edit replace <대상> <교체>        # 특정 블록 교체
/bp edit overlay <패턴>               # 표면 위에 패턴 덮기
/bp edit naturalize                   # 상단=잔디, 하단=흙 자동 자연화
```

#### 구조 윤곽
```bash
/bp edit walls <패턴>                 # 4면 수직 벽
/bp edit faces <패턴>                 # 6면 모두
/bp edit outline <패턴>               # 12개 모서리 선
/bp edit center <패턴>                # 중심 블록
/bp edit line <패턴>                  # pos1→pos2 직선
/bp edit hollow [두께]                 # 내부 비우기 (기본 두께=1)
```

#### 자연 효과
```bash
/bp edit green                        # 표면 흙→잔디로 변환
/bp edit snow                         # 표면 위에 눈 배치
/bp edit thaw                         # 선택 영역 내 눈/얼음 제거
/bp edit flora [밀도]                  # 식생 배치 (밀도 1~100, 기본=10)
/bp edit smooth [횟수]                 # 지형 평탄화 (기본=1)
/bp edit light                        # 조명 업데이트 마크
```

#### 이동 / 스택
```bash
/bp edit move <거리> [방향] [-s]      # 선택 영역 블록 이동
/bp edit stack <횟수> [방향] [-s]     # 선택 영역 N번 반복 적재

# 방향: north, south, east, west, up, down, me(플레이어 시선)
# -s 플래그: 작업 후 선택 영역도 함께 이동

# 예시
/bp edit move 10 north               # 북쪽으로 10블록 이동
/bp edit stack 5 east                # 동쪽으로 5번 복사
/bp edit stack 3 up -s               # 위로 3번 스택 + 선택 영역도 이동
```

#### 변형
```bash
/bp edit deform <수학식>              # 수식 기반 형상 필터링
# - 상대 좌표(rx, ry, rz)에서 수식이 참인 위치만 블록 유지, 나머지 공기로 제거
# - 예시:
/bp edit deform "x^2+y^2+z^2 < 200"     # 구형 절삭
/bp edit deform "abs(x)+abs(z) < 15"    # 다이아몬드 단면
/bp edit deform "y < sin(x/5)*5+0"      # 사인파 경계

/bp edit swap <블록1> <블록2>          # 두 블록 종류 서로 교환
/bp edit remap <원재질> <대상재질>    # 재질 단위 일괄 교체 (oak→spruce 등)
/bp edit regen                         # 지형 재생성

# remap 예시
/bp edit remap oak spruce              # oak_log→spruce_log, oak_planks→spruce_planks 등
/bp edit remap stone deepslate        # stone 계열 → deepslate 계열
```

#### 마스크 (Mask) — 편집 필터 (유틸리티)
```bash
/bp util mask <식>                    # 마스크 설정 (현재 블록이 식에 맞는 위치만 편집)
/bp util unmask                       # 마스크 해제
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
/bp util count [블록]                 # 선택 영역 블록 수 (전체 또는 특정 블록)
/bp util distr                        # 블록 종류별 분포 통계 (상위 10종)

# 예시
/bp util count                        # 전체 비-공기 블록 수
/bp util count stone                  # stone 블록 수
/bp util distr                        # 선택 영역 모든 블록 분포
```

---

### 도형 생성

모든 도형은 플레이어 위치 기준이며, 명령 끝에 `<x> <y> <z>` 좌표를 추가하면 원하는 위치에 배치할 수 있습니다.

#### 구 (Sphere)
```bash
/bp shape sphere <블록> <반지름> [h]
/bp shape hsphere <블록> <반지름>         # 중공

# 예시
/bp shape sphere stone 10
/bp shape sphere glass 15 h               # 중공 유리 구
/bp shape sphere stone 10 100 64 200      # 좌표 지정
```

#### 원기둥 (Cylinder)
```bash
/bp shape cylinder <블록> <반지름> <높이> [축] [h]
/bp shape cyl <블록> <반지름> <높이>      # 단축형
/bp shape hcylinder <블록> <반지름> <높이> # 중공

# 축: x, y(기본), z
# 예시
/bp shape cylinder oak_log 5 20         # 수직 (Y축)
/bp shape cyl stone 5 30 x              # 수평 (X축)
/bp shape cyl stone 5 30 z h            # Z축 방향 중공
```

#### 피라미드 (Pyramid)
```bash
/bp shape pyramid <블록> <크기> [h]
/bp shape hpyramid <블록> <크기>          # 중공

# 예시
/bp shape pyramid sandstone 15
/bp shape pyramid quartz_block 20 h
```

#### 원뿔 (Cone)
```bash
/bp shape cone <블록> <반지름> <높이> [축] [h]
/bp shape hcone <블록> <반지름> <높이>    # 중공

# 축: x, y(기본), z
# 예시
/bp shape cone dirt 10 20               # 위쪽 (Y축)
/bp shape cone stone 8 15 x             # X축 방향
/bp shape cone stone 8 15 z h           # Z축 방향 중공
```

#### 토러스/도넛 (Torus)
```bash
/bp shape torus <블록> <주반경> <부반경> [h]

# 예시
/bp shape torus stone 20 5
/bp shape torus glass 15 3 h
```

#### 반구 (Dome)
```bash
/bp shape dome <블록> <반지름> [방향] [h]

# 방향: up(기본), down, north, south, east, west
# 예시
/bp shape dome stone 10                 # 위쪽 반구
/bp shape dome stone 10 down            # 아래쪽 반구 (그릇)
/bp shape dome glass 15 north h         # 북쪽 중공 반구
```

#### 원 (Circle)
```bash
/bp shape circle <블록> <반지름> [축] [h]

# 축: x(YZ평면), y(수평, 기본), z(XY평면)
# h: 테두리만 (hollow)
# 예시
/bp shape circle stone 10               # 수평 원 (바닥)
/bp shape circle stone 10 h             # 수평 원형 테두리
/bp shape circle stone 10 z             # 수직 원 (XY평면)
/bp shape circle glass 15 x h           # YZ평면 원형 테두리
```

#### 타원체 (Ellipsoid)
```bash
/bp shape ellipsoid <블록> <rx> <ry> <rz> [h]

# 예시
/bp shape ellipsoid stone 10 5 8
/bp shape ellipsoid glass 20 10 15 h
```

---

### 좌표와 영역 지정

- `/bp shape ...` 명령은 기본적으로 플레이어 위치를 기준으로 실행됩니다. 특정 좌표에 배치하려면 명령 끝에 `<x> <y> <z>`를 추가하세요.
  - 예: `/bp shape sphere stone 10 100 64 200`
- 편집 명령(`/bp edit set`, `replace`, `walls` 등)은 선택 영역이 필요합니다. `/bp sel wand`로 pos1/pos2를 지정한 뒤 실행하세요.
- 콘솔/커맨드 블럭에서 실행할 때도 동일하게 숫자 좌표를 명시하거나, 명령 전에 선택 영역을 만들어둬야 합니다.

---

### 클립보드

```bash
/bp clip copy              # 선택 영역 복사 (플레이어 위치가 origin)
/bp cut               # 선택 영역 잘라내기
/bp clip paste             # origin 기준 상대 위치에 붙여넣기
/bp clip paste <x> <y> <z> # 지정 좌표에 붙여넣기

/bp clip rotate <각도>      # 클립보드 회전 (90, 180, 270, -90)
/bp clip flip [방향]        # 클립보드 뒤집기

# 이름 기반 슬롯
/bp clip save <이름>        # 현재 클립보드를 이름 슬롯에 저장
/bp clip load <이름>        # 이름 슬롯을 활성 클립보드로 불러오기
/bp clip slots              # 저장된 슬롯 목록
/bp clip delete <이름>      # 슬롯 삭제
```

#### flip 방향 (WorldEdit 스타일)
```bash
/bp clip flip              # 플레이어가 바라보는 방향
/bp clip flip me           # 플레이어가 바라보는 방향

/bp clip flip north        # Z축 뒤집기 (north/south/n/s)
/bp clip flip south
/bp clip flip east         # X축 뒤집기 (east/west/e/w)
/bp clip flip west
/bp clip flip up           # Y축 뒤집기 (up/down/u/d)
/bp clip flip down
```

---

### 고급 생성 (Gen)

복잡한 생성 명령어들을 다룹니다.

#### 미로 (Maze) — 선택 영역 필요
```bash
/bp gen maze <벽블록> [방크기] [벽두께] [-a 알고리즘]

# 알고리즘: dfs, prim, kruskal, bsp, grow, div, eller
# 예시
/bp gen maze stone                       # 기본 설정 (방크기=5, 두께=1, dfs)
/bp gen maze oak_log 10 2               # 방크기 10, 벽두께 2
/bp gen maze stone 5 1 -a prim          # Prim 알고리즘
/bp gen maze stone 8 2 -a eller         # Eller 알고리즘
```
> 선택 영역(pos1/pos2)을 먼저 설정해야 합니다. 선택 영역 안에 미로가 생성됩니다.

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
/bp gen layers <레이어���의>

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
# 개수: ���성할 광맥 수 (기본=1)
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
#       big_oak, mega_spruce, mega_jungle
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

### 별칭 (Alias)

자주 쓰는 명령어를 짧은 이름으로 저장

```bash
/bp sys alias add <이름> "<명령어>"
/bp sys alias list
/bp sys alias remove <이름>
/bp sys alias clear
/bp sys alias reload

# 예시
/bp sys alias add stone10 "sphere stone 10"
/bp sys alias add wall "set stone_bricks"

# 매개변수 별칭
/bp sys alias add dome "hsphere glass {radius}"
/bp shape dome 20           # /bp shape hsphere glass 20 실행

# 다른 플레이어 별칭 사용 (이름이 중복될 때)
/bp myalias:PlayerName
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
/bp sys job priority <id> <1-10> # 우선순위 조정
```

---

### 성능

```bash
/bp perf              # 서버 성능 통계 (TPS, 메모리 등)
```

---

### 스레드 관리 (새로 추가)

`/bp threads [count]` 명령으로 서버에서 BuildPali가 사용하는 작업 스레드 풀 크기를 확인하거나 변경할 수 있습니다.

```bash
/bp threads           # 현재 할당된 스레드 수와 하드웨어 코어 수를 출력
/bp threads <count>   # 스레드 풀 크기를 1..hardware 범위로 조정
```

동작 요약:
- 인자를 주지 않으면 현재 ThreadManager의 스레드 수와 하드웨어 코어 수가 표시됩니다.
- 인자를 주면 입력값은 1 이상 하드웨어 코어 수 이하로 자동으로 클램프됩니다.
- 변경 시 기존 풀은 graceful shutdown 되며 새 크기의 풀로 교체됩니다. (로그에 변경 사항이 INFO 레벨로 기록됩니다.)

안전성 / 권장사항:
- 너무 작은 값(예: 1)으로 설정하면 대량 작업 처리 성능이 떨어질 수 있습니다.
- 너무 큰 값은 CPU 경쟁과 컨텍스트 스위칭 오버헤드를 유발할 수 있습니다.
- 기본값은 Math.max(1, availableProcessors() - 2)로 설정되어 일반적인 서버에 안전한 값을 제공합니다.

참고: `/bp transforms to schematic <name>` 형태의 "transform를 schematic 파일에 적용하여 저장" 기능은 현재 개발 중인 schematic I/O API 차이로 인해 임시로 제거되었습니다. 해당 항목은 자세한 변경 내역을 `docs/implementation/CHANGELOG_2025-12-30.md`에서 확인하세요.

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

## 💡 팁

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
/bp shape hsphere stone 10       # h 접두사 명령어
```

---

## ⚠️ 주의사항

1. `/bp edit set`은 선택 영역 필요 (`pos1`, `pos2`)
2. 도형은 플레이어 위치 기준이며, 필요하면 `<x> <y> <z>` 좌표를 명시
3. 큰 도형(반지름 50+)은 서버 렉 가능
4. WorldEdit과 **별개 모드** - `/bp`만 사용

---

## 🆕 추가된 기능 (v0.5 ~ v0.7)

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
/bp util fall [reverse]                   # 중력 시뮬레이션
/bp util butcher [radius] [-p/-n/-a]     # 몹 제거
/bp util fixlighting                      # 조명 갱신
/bp util distr -d                         # 블록 상태까지 세부 분포 (새)
/bp util nbt                              # 시선 블록 엔티티 NBT 뷰어 (새)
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

### 스키매틱
```bash
/bp schem materials                       # 클립보드 재료 목록 (새)
/bp schem save <이름>.schem              # Sponge v2
/bp schem save <이름>.nbt               # MC 구조물
/bp schem save <이름>.schematic         # MCEdit 레거시
/bp schem save <이름>.litematic         # Litematica
```

### Curve / Gen
```bash
/bp gen curve waypoint [x y z]           # 웨이포인트 추가
/bp gen curve run <pattern> [t] [thick]  # 곡선 생성
/bp gen maze stone -a prim               # 미로 (7 알고리즘)
```

> **스크립팅 대신 매크로**: `/bp sys macro record <이름>` → 실행 → `/bp sys macro stop`  
> 재생: `/bp sys macro play <이름>` | 목록: `/bp sys macro list`

---

## 🔧 문제 해결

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

#### 사용자 정의 매개변수
```bash
/bp args add <name> <value>
/bp edit set $<name>
```
- 예시:
  ```bash
  /bp args add blocks stone,dirt,grass_block
  /bp edit set $blocks
  ```
- 결과: `stone,dirt,grass_block`으로 치환

---

### 성능 자동 조정

#### 자동 모드 활성화
```bash
/bp util speed auto
```
- 서버 상태(TPS, 메모리)에 따라 속도를 자동으로 조정합니다.
