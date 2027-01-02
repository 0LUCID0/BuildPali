# 자동화 · 월드 · 이동 · 시스템 가이드 (`custom` · `run` · `world` · `navigate` · `system`)

반복 건축 작업을 별칭·변수·매크로·프리셋 팩으로 자동화하는 **`custom`**, 바닐라·타 모드 명령을 되돌리기 체계에 통합하는 **`run`**, 월드 조명·청크·바이옴을 관리하는 **`world`**, 건축 현장을 빠르게 오가는 **`navigate`**, 그리고 비동기 작업 큐와 성능을 제어하는 **`system`** 카테고리를 상세히 안내합니다.

---

## 1. 사용자화 및 자동화 (`/bp custom`)

### 1.1 타입 인자를 지원하는 별칭 (`/bp custom alias`)

단순 문자열 치환을 넘어, **인자 타입·허용 범위·기본값·방향 속성·수식 계산**까지 선언할 수 있습니다.

```bash
# 1. 단순 별칭
/bp custom alias add wall bp edit walls stone_bricks

# 2. 타입·범위·기본값을 선언한 별칭 (명령 본문을 따옴표로 감싸고 뒤에 선언)
/bp custom alias add glassball "bp generate sphere glass $radius -h" radius=integer(1..64,default=8)
/bp custom alias explain glassball 12       # 실행하지 않고 인자가 어떻게 채워지는지 미리 검증

# 3. 루트 명령(/wall, //wall) 등록 및 충돌 확인
/bp custom alias root add wall
/bp custom alias root list

# 4. 조회 · 이름 변경 · 공유 · 전역 공개 · 삭제
/bp custom alias list all
/bp custom alias info glassball
/bp custom alias rename glassball gball
/bp custom alias global add wall
/bp custom alias share wall Alex
/bp custom alias unshare wall Alex
/bp custom alias delete gball
```

| 자리 문법 | 설명 | 예시 |
|---|---|---|
| `n=integer(1..64)` | 타입과 범위 검증 (`integer` `number` `boolean` `word` `string` `pattern` `mask` `player` `direction`) | `radius=integer(1..64,default=8)` |
| `$seed?` | 값이 들어온 경우에만 `seed=값` 삽입, 생략 시 비움 | `bp edit set $b $seed?` |
| `b=list(pattern)` | 여러 단어를 받아 쉼표(`,`)로 연결 (`stone dirt` → `stone,dirt`) | `blocks=list(pattern)` |
| `$...` | 남은 단어 전체를 그대로 전달 | — |
| `$d.opposite` / `$d.axis` | 방향 인자(`direction`)나 `$facing`의 반대 방향·축 추출 | — |
| `$calc(...)` | 숫자 인자를 수식으로 계산해 삽입 | `$calc($n*2)` |
| 내장 컨텍스트 변수 | `$pos` `$pos1` `$pos2` `$facing` `$hand` `$player` | 호출한 플레이어 상태 자동 치환 |
| `$$이름` | 호출한 사람의 명령 변수(`/bp custom arguments`) 참조 | `$$wall` |

별칭 안에서 다른 별칭을 최대 5단계까지 호출할 수 있으며, 순환 참조는 저장 시점에 자동 차단됩니다.

### 1.2 명령 변수 (`/bp custom arguments`)

자주 쓰는 블록 팔레트, 마스크, 숫자 상수에 이름을 붙여 `/bp` 명령 어디서나 `$이름`으로 호출합니다.

```bash
# 개인 변수(arguments add) 또는 서버 전역 변수(arguments global add) 등록
/bp custom arguments add roof weight(3,deepslate_tiles),deepslate_tile_slab
/bp custom arguments add r 8

# 숫자 자리는 수식 자동 계산, 텍스트가 섞인 자리는 $calc(...) 사용
/bp edit set $roof
/bp edit replace $block air for=(block=$roof)     # 목록의 항목마다 한 번씩
/bp edit set $roof[0]                              # 항목 하나. 0부터 셈
/bp edit set $roof[$i] at=100+$i,64,0 for=(i=0..$roof.length-1)   # 번호 자체가 필요할 때
/bp generate sphere stone $r*2+1 at=100+$r,64,0
/bp edit set "sign(oak_sign,'$calc($r*2)층')"

# 뒤에 글자를 바로 붙일 때는 $(이름) 형식 사용
/bp custom arguments add wood spruce
/bp edit set "$(wood)_stairs"

# 목록 · 정보 · 삭제 (config/buildpali_args.json에 영구 저장)
/bp custom arguments list
/bp custom arguments info roof
/bp custom arguments delete roof
```

### 1.3 작업 녹화 매크로 (`/bp custom macro`)

여러 단계의 건축 명령을 순서대로 녹화해 두었다가 한 번에 재생합니다. **매크로 재생 전체가 `/bp history undo` 한 번으로 묶입니다.**

```bash
# 1. 녹화 시작 → 평소처럼 /bp 명령이나 바닐라 명령 실행 → 저장(취소는 cancel)
/bp custom macro record tower
/bp edit walls stone_bricks
/bp edit overlay mossy_stone_bricks
/setblock ~ ~3 ~ lantern                # 바닐라 명령도 run setblock ... 형태로 자동 녹화
/bp custom macro stop                   # 저장하지 않으려면 대신 /bp custom macro cancel

# 2. 재생 (전체 또는 특정 단계 번호만)
/bp custom macro play tower
/bp custom macro play tower 2

# 3. 단계 편집 (추가 · 삽입 · 이동 · 수정 · 임시 끄기/켜기 · 삭제)
/bp custom macro info tower
/bp custom macro step add tower edit smooth 2
/bp custom macro step insert tower 2 edit hollow 1
/bp custom macro step move tower 3 1
/bp custom macro step set tower 2 edit smooth 4
/bp custom macro step off tower 2       # 재생 시 2단계만 건너뛰기 (다시 켜기: on)
/bp custom macro step delete tower 2

# 4. 매크로를 /이름 · //이름 루트 명령으로 등록
/bp custom macro root add tower
```

- `$이름` 변수와 `for=(...)`는 녹화 시점의 식 그대로 저장되고, 재생할 때 현재 값으로 평가됩니다.
- 매크로 1개당 최대 256단계, 플레이어 1명당 최대 256개까지 저장할 수 있으며, 에디터 GUI의 **매크로** 패널에서는 드래그로 순서를 바꿀 수 있습니다.

### 1.4 사용자 플래그 · 저장 브러시 · 프리셋 팩

```bash
# 빈 한 글자 플래그에 나만의 옵션 뜻 정하기
/bp custom flag list
/bp custom flag set k mask=!air
/bp custom flag delete k

# 현재 손에 든 브러시(명령·크기·마스크·변형·휠 설정)를 이름으로 저장·불러오기
/bp custom brush save cliff_tool
/bp custom brush list
/bp custom brush load cliff_tool

# 프리셋 팩: 별칭·매크로·패턴·마스크·변형·갑옷 거치대 자세·도구를 JSON 하나로 내보내고 공유
/bp custom preset list
/bp custom preset info we_compat
/bp custom preset on we_compat
/bp custom preset off we_compat
/bp custom preset export my_pack all
/bp custom preset import my_pack
/bp custom preset import overwrite my_pack
/bp custom preset delete my_pack
```

프리셋 팩 파일은 `config/buildpali/presets/` 폴더에 저장되며, 가져온 프리셋은 출처 파일 이름이 표시되고 묶음 단위로 켜거나 끌 수 있습니다.

---

## 2. 바닐라·타 모드 명령 연동 (`/bp run`)

`/bp run` 뒤에 바닐라 명령(`/fill`, `/summon`, `/kill`, `/clone` 등)이나 다른 모드의 명령을 적으면 **진행 중인 비동기 편집이 끝난 뒤 순서대로 실행**하고, 바뀐 블록·상자 내부 아이템·엔티티를 `/bp history undo` 한 번으로 되돌릴 수 있게 기록합니다.

```bash
/bp run fill $pos1 $pos2 dirt replace stone
/bp run summon armor_stand ~ ~ ~ {ShowArms:1b}
/bp run kill @e[type=item,distance=..20]
```

!!! note "권한과 되돌리지 않는 항목"
    `/bp run`은 내부 명령의 권한을 우회하지 않으므로 해당 명령의 권한이 별도로 필요합니다. 시간·날씨·점수판·플레이어 인벤토리·`/item`·`/loot`·실행 뒤 자연 번짐(물·불·식물)·다른 차원 변경은 되돌리기 대상에 포함되지 않습니다.

---

## 3. 월드 관리 (`/bp world`)

| 명령 | 동작 | 예시 |
|---|---|---|
| `/bp world relight` | 현재 차원에 로드된 모든 청크의 조명을 다시 계산 | `/bp world relight` |
| `/bp world chunk info` | 서 있는 청크의 좌표와 리전 파일(`.mca`) 경로 출력 | `/bp world chunk info` |
| `/bp world chunk pregenerate [반경]` | 선택 영역 또는 반경의 청크를 미리 생성해 탐험·대형 편집 시 렉 방지 | `/bp world chunk pregenerate 16` |
| `/bp world chunk pregenerate status` / `/bp world chunk pregenerate stop` | 청크 사전 생성 진행률 확인 / 중지 | `/bp world chunk pregenerate status` |
| `/bp world biome info` / `list [페이지]` | 현재 위치 바이옴 확인 및 등록된 전체 바이옴 목록 | `/bp world biome list 1` |

---

## 4. 빠른 이동 (`/bp navigate`)

건축물 내부 층간 이동과 원거리 이동을 돕습니다. 기본 나침반(또는 `/bp tool bind navwand`로 묶은 아이템)의 좌·우클릭으로도 실행됩니다.

| 명령 | 나침반 단축 조작 | 동작 |
|---|---|---|
| `/bp navigate jumpto` | 왼쪽 클릭 | 바라보는 먼 블록 위로 즉시 순간이동 |
| `/bp navigate through` | 오른쪽 클릭 | 바라보는 벽·천장·바닥 반대편 빈 공간으로 통과 |
| `/bp navigate ascend [층수]` | — | 바로 위층 바닥으로 이동 |
| `/bp navigate descend [층수]` | — | 바로 아래층 바닥으로 이동 |
| `/bp navigate ceil [여유]` | — | 천장 바로 아래로 이동하고 발밑에 유리 발판 설치 |
| `/bp navigate up <거리>` | — | 지정 높이만큼 위로 올라가 발밑에 유리 발판 설치 |
| `/bp navigate unstuck` | — | 블록 안에 끼었을 때 가장 가까운 위쪽 빈 공간으로 탈출 |

---

한 층씩 오르내리거나, 천장 아래에 여유를 두고 이동하거나, 위로 열 칸 올라가는 예시입니다.

```text
/bp navigate ascend 1
/bp navigate descend 1
/bp navigate ceil 2
/bp navigate up 10
```

## 5. 시스템 · 작업 제어 (`/bp system`)

### 5.1 비동기 작업 큐 제어 (`/bp system job`)

대형 편집은 서버 틱 예산을 지키며 백그라운드 큐에서 단계적으로 실행됩니다. 잘못 실행한 초대형 작업도 중간에 멈추거나 깔끔하게 롤백할 수 있습니다.

```bash
/bp system job status                  # 전체 작업 큐 요약
/bp system job list                    # 활성·대기 작업 ID와 진행률
/bp system job pause all               # 내 작업 일시정지 (특정 ID 지정 가능)
/bp system job resume all              # 일시정지한 작업 재개
/bp system job stop all                # 여기서 중지 (지금까지 바꾼 블록은 유지)
/bp system job cancel all              # 작업 취소 (지금까지 바꾼 블록을 원래대로 롤백)
/bp system job confirm                 # 확인 한도를 넘어 대기 중인 대형 편집 승인
```

### 5.2 이동 속도 · 고속 모드 · 출력 제어 · 유틸리티

```bash
# 걷기·비행 속도 배율 (0.1..10.0)
/bp system speed 3
/bp system speed reset

# 개인 편집·출력 설정
/bp system configuration fast on                           # 고속 배치 모드
/bp system configuration output.alias_expand always        # 별칭→정식 명령 표시 (first|always|off)
/bp system configuration output.result verbose             # 완료 요약 자세함 (summary|verbose|off)
/bp system configuration output.coalesce on                # 반복 완료 줄 액션바 묶기
/bp system configuration output.progress actionbar         # 진행률 위치 (actionbar|chat|off)
/bp system configuration output.error_hints on             # 오류 시 허용 옵션 힌트 표시

# 수식 계산기, 블록·아이템 검색, 상태·진단
/bp system calculate "sin(deg(30)) * 20"
/bp system searchitem deepslate 1
/bp system info                                            # 버전, 메모리, 실행 중 작업
/bp system threads                                         # JVM 스레드 및 작업 대기열
/bp system reload                                          # 설정 및 functions.json 다시 읽기
/bp system report                                          # 진단 보고서 파일 생성
/bp system tips                                            # 사용 팁 보기
```

---

## 6. 자주 겪는 문제 해결

??? warning "루트 별칭(`/wall`)을 등록했는데 다른 모드 명령이 실행돼요"
    빌드빨리는 바닐라나 다른 모드가 이미 점유한 `/이름` 명령을 덮어쓰지 않습니다. `/bp custom alias root list`로 충돌 목록을 확인하고, 충돌 시에는 `/bp <별칭이름>`으로 호출하거나 별칭 이름을 바꾸세요.

??? warning "매크로 녹화 중 브러시로 칠한 내용이 기록되지 않아요"
    매크로는 명령(`/bp ...`, 바닐라 명령)을 순서대로 기록합니다. 마우스 클릭 붓질이나 드래그 선택은 명령이 아니므로 녹화되지 않습니다. 반복 작업은 `/bp near`나 `/bp edit` 명령으로 녹화하세요.

---

## 관련 가이드

- [WorldEdit·FAWE에서 오기](FROM_WORLDEDIT.md) — `we_compat` 프리셋과 단축 별칭
- [서버 관리 가이드](SERVER_ADMIN_GUIDE.md) — 권한 노드, 작업 한도, 서버 설정 키 전체
- [명령어 종합 예시](COMMAND_GUIDE.md) — 명령 블록·데이터팩 연동과 `functions.json`
