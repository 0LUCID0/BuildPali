# 수식 · 반복(`for=`) · 사용자 정의 함수 레퍼런스

빌드빨리는 수학식 기반 도형·변형, 월드 블록 조건 조회 `is()`, 한 줄 반복 `for=`, 외부 목록 파일 `list()`, 그리고 `config/buildpali/functions.json`으로 나만의 패턴·마스크 함수를 정의하는 기능까지 제공합니다.

---

## 1. 수학식 문법 (`/bp edit generate` · `deform` · `system calculate`)

### 1.1 좌표계와 연산자

- `/bp edit generate <패턴> "<수식>"`: `x`, `y`, `z`는 선택 영역 중심 기준 상대 블록 좌표이며, 수식이 참(0이 아님)인 칸에 블록을 놓습니다.
- `/bp edit deform "<수식>"`: 기본적으로 선택 영역을 `-1..1` 정규화 좌표로 변형합니다(`raw=true`는 월드 좌표, `origin=true`는 플레이어 위치 기준).
- `/bp system calculate "<수식>"`: 채팅에서 수식을 바로 계산합니다.
- 산술·비교·논리: `+`, `-`, `*`, `/`, `%`, `**`(거듭제곱), `<`, `<=`, `>`, `>=`, `==`, `!=`, `&&`, `||`, `!`.
- 삼각함수(`sin`, `cos`, `tan` 및 역함수)는 라디안 기준입니다. 도 단위는 `deg(30)`, 라디안 명시는 `rad(0.5)`를 씁니다.
- 부동소수점 근사 비교: `approx(a, b)`.

```bash
/bp edit generate stone "x**2 + y**2 + z**2 < 100"
/bp edit generate stone "y < tan(deg(30))*x"
/bp edit generate stone "abs(x) + abs(z) < 12"
/bp edit deform "y -= 0.25 * sin(x * 3.14159)"
/bp system calculate "approx(1, 0.999999999)"
```

### 1.2 노이즈 함수와 월드 조회 `is()`

- **3D 노이즈 함수 (0..1 반환, 같은 좌표면 항상 같은 값)**: `simplex(x,y,z)`, `perlin(x,y,z)`, `ridged(x,y,z)`, `voronoi(x,y,z)`. 좌표를 숫자로 나눠 무늬 크기를 조절합니다(`x/12` → 12칸 크기).
- **월드 조회 `is('마스크'[, dx, dy, dz])`**: 현재 칸에서 `(dx, dy, dz)` 떨어진 블록이 마스크에 일치하면 `1`, 아니면 `0`을 반환합니다(`edit generate`, `mask set =...`, GUI 스크립트 브러시에서 사용 가능; `edit deform`과 `system calculate`에서는 거절).

```bash
/bp edit generate stone "simplex(x/12,y/12,z/12) > 0.5"
/bp mask set "=is('grass_block',0,-1,0) && is('air')"
/bp mask set none   # 작업을 마치면 해제
/bp edit generate oak_leaves "is('air') && is('notair()',0,-1,0) && simplex(x/4,y/4,z/4) > 0.6"
```

---

## 2. 한 줄 반복 실행 (`for=`)과 외부 목록 파일 (`list()`)

어떤 `/bp` 명령 뒤에든 `for=(...)`를 붙이면 변수 값을 바꿔 가며 최대 **4,096회**까지 반복 실행하고, 전체를 **되돌리기 1회**로 묶습니다.

```bash
# x=10, 20, 30, 40, 50에 구 5개 생성
/bp generate sphere stone 3 at=$i*10,64,0 for=(i=1..5)

# 2중 반복 (모든 조합) + 앞 변수 참조
/bp edit set "sign(oak_sign,'$f층 $r호')" at=100+$r,63+$f,0 for=(f=1..4,r=1..$f)

# 조건 필터 where=로 가운데 5번 기둥만 건너뛰기
/bp generate cylinder stone 1 8 at=$i*6,64,0 for=(i=1..9,where=$i!=5)
```

- 좌표·반지름 등 숫자 자리는 `$i*10`, `63+$f`처럼 자동 계산합니다. 어느 한 번이라도 값이 틀리면 아무것도 놓지 않고 오류 위치를 알려 줍니다.
- **외부 파일 읽기(`list(이름)`)**: 서버의 `config/buildpali/lists/<이름>.txt`(UTF-8)에 한 줄씩 값을 적어 두면 `list(이름)`으로 불러옵니다. 쉼표로 구분된 열은 `$name[0]`, `$name[1]`로 참조합니다. 줄도 열도 0부터 세므로 같은 `$i`가 `$wall[$i]`와 `list(names,$i)`에 맞습니다.

```bash
# config/buildpali/lists/names.txt 예:
#   Kim,101
#   Lee,102
/bp edit set "cycle(sign(oak_sign,'$name[0]','$name[1]호',name=list(names)))"
/bp edit set "sign(oak_sign,'$name[0]')" at=100+$i,64,0 for=(i=0..49,name=list(names,$i))
```

---

## 3. 사용자 정의 패턴·마스크 함수 (`config/buildpali/functions.json`)

자주 쓰는 복잡한 `if(...)`·좌표·마스크 조합을 JSON 함수로 등록하고 `/bp system reload`로 바로 적용할 수 있습니다.

### 3.1 함수 정의 예시

```json
[
  {
    "name": "paint_if",
    "type": "pattern",
    "parameters": [
      {"name": "where", "type": "mask"},
      {"name": "paint", "type": "pattern"},
      {"name": "otherwise", "type": "pattern", "fallback": "same()"}
    ],
    "body": "if($where,$paint,$otherwise)"
  },
  {
    "name": "zone",
    "type": "mask",
    "parameters": [
      {"name": "center", "type": "position"},
      {"name": "radius", "type": "number", "fallback": "length(offset(3,4,0))"}
    ],
    "body": "within($center,$radius)"
  }
]
```

등록 후 `/bp system reload`를 실행하면 일반 내장 함수처럼 바로 호출됩니다.

```bash
/bp edit set paint_if(stone,dirt)
/bp edit set paint_if(stone,dirt,sand)
/bp edit set if(zone(position(10,64,20)),gold_block)
```

### 3.2 지원 타입 5종과 내장 연산

| 타입 | 값 예시 | 사용 위치 |
|---|---|---|
| `mask` | `stone\|dirt` | `if` 조건, 편집 필터 |
| `pattern` | `stone,dirt` | 블록 배치, 브러시 패턴 |
| `number` | `2.5`, `length(offset(3,4,0))` | 가중치, 반경, 크기 |
| `position` | `position(10,64,20)` | 월드 절대 블록 좌표(정수) |
| `offset` | `offset(0,1,0)` | 기준점에서의 정수 이동량 |

- **좌표·벡터 함수**: `translate(위치, 오프셋)`, `difference(끝위치, 시작위치)`, `distance(위치1, 위치2)`, `length(오프셋)`, `x(p)` / `y(p)` / `z(p)`, `within(중심, 반경)`.
- **연산**: 숫자 `+ - * /`, 오프셋 덧셈·뺄셈(`$a + $b`), 오프셋 정수 배(`$step * 3`, `-$step`).
- 멀티플레이에서는 서버의 `functions.json`을 사용하며, 클라이언트 미리보기에도 반영하려면 같은 파일을 클라이언트 설정 폴더에 두고 재시작합니다.

---

## 관련 문서

- [패턴 문법 레퍼런스](PATTERNS_REFERENCE.md)
- [마스크 문법 레퍼런스](MASKS_REFERENCE.md)
- [자동화·월드·시스템 가이드](../user-guides/AUTOMATION_AND_WORLD_GUIDE.md)
