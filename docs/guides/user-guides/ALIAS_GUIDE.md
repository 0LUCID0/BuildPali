# BuildPali 별칭(Alias) 시스템 가이드

> 최종 업데이트: 2025-12-25

---

## 별칭이란?

자주 쓰는 긴 명령어를 짧은 이름으로 저장해 빠르게 실행하는 기능

```bash
# 긴 명령어
/bp gen sphere stone 10

# 별칭으로 등록
/bp alias add stone10 "sphere stone 10"

# 사용
/bp stone10
```

---

## 명령어

### 별칭 등록
```bash
/bp alias add <이름> "<명령어>"

# 예시
/bp alias add stone10 "sphere stone 10"
/bp alias add wall "set stone_bricks"
/bp alias add dome "hsphere glass 20"
```

### 매개변수 별칭
```bash
/bp alias add mysphere "sphere {block} {radius}"
/bp alias add pillar "cylinder {block} {radius} {height}"

# 사용
/bp mysphere glass 15       # → /bp gen sphere glass 15
/bp pillar oak_log 3 20     # → /bp gen cylinder oak_log 3 20
```

### 별칭 관리
```bash
/bp alias list             # 내 별칭 목록
/bp alias remove <이름>    # 별칭 삭제
/bp alias clear            # 모든 별칭 삭제
/bp alias reload           # 파일에서 다시 로드
```

---

## 소유자 시스템

### 닉네임 기반 소유
- 각 별칭은 마인크래프트 닉네임으로 소유자 식별
- 닉네임이 변경되어도 90일간 캐시에서 인식

### 고유 이름 별칭
```bash
# 이름이 유일하면 그냥 사용
/bp stone10

# 같은 이름의 별칭이 여러 플레이어에게 있으면
/bp stone10:PlayerName
```

### 관리자 권한 (OP)
```bash
# 다른 플레이어 별칭 삭제
/bp alias remove stone10:OtherPlayer

# 다른 플레이어 별칭 덮어쓰기
/bp alias add existingAlias "new command"
```

---

## 제한사항

### 예약어 (사용 불가)
다음 기본 명령어 이름은 별칭으로 사용할 수 없습니다:
- set, sphere, cylinder, pyramid, cone, torus, dome, ellipsoid
- pos1, pos2, hpos1, hpos2, wand, sel, selection
- undo, redo, cancel, stop, pause, resume
- speed, config, reload, help, queue, perf
- alias, job, jobs
- expand, contract, shift, inset, outset
- copy, cut, paste, rotate, flip
- maze, remap

---

## 저장 위치

별칭은 서버 재시작 시에도 유지됩니다:
```
<server>/config/buildpali_aliases.json
```

---

## 실용 예제

### 빠른 건축용
```bash
/bp alias add w "set stone_bricks"           # 벽
/bp alias add f "set oak_planks"             # 바닥
/bp alias add g "set glass"                  # 유리
```

### 도형 템플릿
```bash
/bp alias add ball "sphere {block} {r}"
/bp alias add tower "cylinder {block} 3 {h}"
/bp alias add roof "cone {block} {r} {h}"
```

### 혼합 패턴
```bash
/bp alias add ruins "set 60%stone_bricks,25%cracked_stone_bricks,15%mossy_stone_bricks"
/bp alias add grass "set 70%grass_block,30%dirt"
```

---

*별칭 시스템은 빌딩 효율을 크게 높여줍니다. 자주 쓰는 명령어를 등록해보세요!*

