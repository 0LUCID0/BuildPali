# 자동화 · 월드 · 이동 · 시스템 가이드 (`custom` · `run` · `world` · `navigate` · `system`)

반복 건축 작업을 자동화하는 **`custom`**과 **`run`**, 월드 상태를 관리하는 **`world`**, 건축 현장을 빠르게 오가는 **`navigate`**, 그리고 작업 큐와 성능을 제어하는 **`system`** 카테고리를 한눈에 정리한 가이드입니다.

---

## 1. 사용자화 및 자동화 (`/bp custom`)

### 1.1 타입 인자를 지원하는 별칭 (`/bp custom alias`)

자주 쓰는 긴 명령을 짧은 이름으로 저장하고, `$인자`와 타입·범위·기본값까지 지정할 수 있습니다.

```bash
# 단순 별칭
/bp custom alias add wall bp edit walls stone_bricks

# 타입과 기본값이 있는 별칭 (명령을 따옴표로 감싸고 뒤에 선언)
/bp custom alias add glassball "bp generate sphere glass $radius -h" radius=integer(default=8)
/bp custom alias explain glassball 12     # 실행하지 않고 채워진 명령 미리 확인

# 조회 · 이름 변경 · 삭제
/bp custom alias list all
/bp custom alias info glassball
/bp custom alias rename glassball gball
/bp custom alias delete gball
```

| 인자 자리 문법 | 설명 |
|---|---|
| `r=integer(1..64)` | 타입과 범위 제한 (`integer`, `number`, `boolean`, `word`, `string`, `pattern`, `mask`, `player`, `direction`) |
| `b=pattern(default=stone)` | 생략 시 기본값 사용 |
| `$seed?` | 값이 들어올 때만 `seed=값` 출력 |
| `b=list(pattern)` | 여러 단어를 쉼표로 묶어 전달 |
| `$pos` · `$pos1` · `$pos2` · `$facing` · `$hand` · `$player` | 호출한 플레이어의 위치·선택·방향·손 블록·이름 자동 치환 |
| `$calc($n*2)` | 인자 수식 계산 |

별칭을 `/이름`·`//이름` 루트 명령으로 등록하거나 서버 전체·다른 플레이어와 공유할 수 있습니다.

```bash
/bp custom alias root add wall            # /wall 또는 //wall로 바로 호출
/bp custom alias root list                # 충돌 여부와 등록 목록 확인
/bp custom alias global add wall          # 서버 전역 별칭으로 공개
/bp custom alias share wall Alex          # 특정 플레이어와 공유
```

### 1.2 명령 변수 (`/bp custom arguments`)

패턴, 마스크, 숫자에 이름을 붙여 어느 명령에서나 `$이름`으로 재사용합니다.

```bash
# 개인 변수 등록 (전역은 arguments global add)
/bp custom arguments add roof weight(3,deepslate_tiles),deepslate_tile_slab
/bp custom arguments add r 8

# 명령에서 바로 사용 (숫자 자리는 자동 계산, 글 안에서는 $calc(...) 사용)
/bp edit set $roof
/bp generate sphere stone $r*2+1 at=100+$r,64,0
/bp edit set "sign(oak_sign,'$calc($r*2)층')"

# 조회 및 삭제
/bp custom arguments list
/bp custom arguments info roof
/bp custom arguments delete roof
```

### 1.3 작업 녹화 매크로 (`/bp custom macro`)

연속된 건축 작업을 녹화해 두었다가 클릭이나 명령 한 줄로 재생합니다. **매크로 재생 전체가 되돌리기 한 번**으로 묶입니다.

```bash
# 1. 녹화 시작 → 평소처럼 편집(/bp 명령과 바닐라 명령 모두 녹화됨) → 중지
/bp custom macro record tower
/bp edit walls stone_bricks
/bp edit overlay mossy_stone_bricks
/bp custom macro stop                  # 취소는 /bp custom macro cancel

# 2. 재생 (전체 또는 특정 단계 번호만)
/bp custom macro play tower
/bp custom macro play tower 2

# 3. 단계 편집 (추가 · 삽입 · 이동 · 수정 · 건너뛰기 · 삭제)
/bp custom macro info tower
/bp custom macro step add tower edit smooth 2
/bp custom macro step insert tower 2 edit hollow 1
/bp custom macro step move tower 3 1
/bp custom macro step off tower 2      # 재생 시 2단계만 건너뛰기 (다시 켜기: on)
/bp custom macro step delete tower 2
```

### 1.4 사용자 플래그 · 저장 브러시 · 프리셋 팩

```bash
# 빈 한 글자 플래그에 나만의 옵션 뜻 정하기
/bp custom flag list
/bp custom flag set k mask=!air

# 현재 손에 든 브러시 설정(명령·크기·마스크·변형·휠)을 이름으로 저장·불러오기
/bp custom brush save cliff_tool
/bp custom brush list
/bp custom brush load cliff_tool

# 프리셋 팩 관리 (별칭·매크로·패턴·마스크·변형·자세·도구를 JSON 한 파일로 공유)
/bp custom preset list
/bp custom preset info we_compat
/bp custom preset on we_compat
/bp custom preset off we_compat
/bp custom preset export my_pack all
/bp custom preset import my_pack
```

---

## 2. 바닐라·타 모드 명령 연동 (`/bp run`)

바닐라 `/fill`, `/summon`, `/kill`이나 다른 모드의 명령을 `/bp run` 뒤에 적어 실행하면, **앞선 비동기 편집이 끝난 뒤 순서대로 실행**되며 바뀐 블록·상자 내용·엔티티를 `/bp history undo` 한 번으로 되돌릴 수 있습니다.

```bash
/bp run fill $pos1 $pos2 dirt replace stone
/bp run summon armor_stand ~ ~ ~ {ShowArms:1b}
/bp run kill @e[type=item,distance=..20]
```

!!! note "권한과 되돌리기 범위"
    실행할 바닐라·모드 명령의 권한은 별도로 필요합니다. 시간·날씨·점수판·플레이어 소지품처럼 월드 블록·엔티티 밖의 상태는 되돌리지 않습니다.

---

## 3. 월드 관리 (`/bp world`)

```bash
# 현재 차원에 로드된 모든 청크의 조명 다시 계산
/bp world relight

# 서 있는 청크의 좌표와 리전 파일 확인
/bp world chunk info

# 선택 영역 또는 반경의 청크 미리 생성 (서버 렉 사전 방지)
/bp world chunk pregenerate 16
/bp world chunk pregenerate status
/bp world chunk pregenerate stop

# 바이옴 조회 및 전체 바이옴 목록
/bp world biome info
/bp world biome list 1
```

---

## 4. 빠른 이동 (`/bp navigate`)

건축물 안팎을 빠르게 넘나드는 이동 명령과 나침반 연동입니다.

| 명령 | 동작 |
|---|---|
| `/bp navigate jumpto` | 바라보는 블록 위로 순간이동 (나침반 왼쪽 클릭) |
| `/bp navigate through` | 바라보는 벽 반대편으로 통과 (나침반 오른쪽 클릭) |
| `/bp navigate ascend [층수]` | 위층 바닥으로 올라가기 |
| `/bp navigate descend [층수]` | 아래층 바닥으로 내려가기 |
| `/bp navigate ceil [여유]` | 천장 아래로 올라가 유리 발판 놓기 |
| `/bp navigate up <거리>` | 지정 높이만큼 올라가 발밑에 유리 발판 놓기 |
| `/bp navigate unstuck` | 블록 속에 끼었을 때 가장 가까운 위쪽 빈 공간으로 탈출 |

나침반 대신 원하는 아이템에 이동 도구를 묶으려면 `/bp tool bind navwand`를 씁니다.

---

## 5. 시스템 · 작업 제어 (`/bp system`)

### 비동기 작업 큐 제어 (`/bp system job`)

대형 편집은 서버 틱 예산을 지키며 백그라운드 큐로 실행됩니다. 작업 도중 언제든 멈추거나 취소할 수 있습니다.

```bash
/bp system job status                  # 전체 작업 큐 상태
/bp system job list                    # 실행·대기 중인 작업 목록과 ID
/bp system job pause all               # 내 작업 일시정지 (개별 ID 지정 가능)
/bp system job resume all              # 일시정지한 작업 재개
/bp system job stop all                # 여기서 중지 (지금까지 바꾼 블록 유지)
/bp system job cancel all              # 작업 취소 (바꾼 블록 원래대로 롤백)
/bp system job confirm                 # 확인 한도를 넘어 대기 중인 대형 편집 승인
```

### 이동 속도 · 고속 모드 · 출력 제어 · 유틸리티

```bash
# 걷기·비행 속도 배율 (0.1~10.0)
/bp system speed 3
/bp system speed reset

# 고속 배치 모드 및 채팅·액션바 출력 조절
/bp system configuration fast on
/bp system configuration output.alias_expand always
/bp system configuration output.result summary
/bp system configuration output.progress actionbar

# 수식 계산기와 블록/아이템 검색
/bp system calculate "sin(deg(30)) * 20"
/bp system searchitem deepslate 1

# 상태 점검, 설정 리로드, 진단 보고서, 팁
/bp system info
/bp system threads
/bp system reload
/bp system report
/bp system tips
```

---

## 관련 가이드

- [WorldEdit·FAWE에서 오기](FROM_WORLDEDIT.md) — `we_compat` 프리셋과 단축 별칭
- [서버 관리 가이드](SERVER_ADMIN_GUIDE.md) — 작업량 제한, 권한, 서버 설정 키 전체
- [명령어 종합 예시](COMMAND_GUIDE.md) — 명령 블록·데이터팩 연동과 `functions.json`
