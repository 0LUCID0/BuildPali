# BuildPali vs 기존 월드에딧 비교

> 최종 업데이트: 2025-12-27

BuildPali가 WorldEdit, FAWE(FastAsyncWorldEdit), Axiom 계열 개선형 기능을 커맨드 기반으로 제공합니다.

---

## 핵심 WorldEdit/FAWE 커버리지

### 현재 진행률 **약 50-55%**

| 카테고리 | 진행률 | 비고 |
|----------|:------:|------|
| **기본 선택 (sel wand/pos1/2)** | 95% | 좌클릭(+@ 셀렉터) |
| **도형 생성 (gen sphere/cyl 등)** | 90% | 좌표/축방향 |
| **영역 조작 (sel expand/shift)** | 85% | 대부분 구현 |
| **클립보드 (clip copy/paste/rotate/flip)** | 80% | 대부분 구현 |
| **에디트 (edit set/replace/move/stack)** | 90% | 대부분 구현 |
| **Undo/Redo (history)** | 70% | 기본 구현 |
| **마스크/필터 (sys mask/gmask)** | 60% | 기본 구현 |
| **미로 생성 (gen maze)** | 90% | 정상 동작 (축/카테고리별) |
| **브러시/토글 (brush)** | 10% | 파서 골격만 |
| **스키마틱 (.schem)** | 0% | 미구현 |
| **함수형 생성 (/gen)** | 0% | 미구현 |
| **스크립트 (CraftScript)** | 0% | 미구현 |
| **GUI** | 0% | 미구현 |

### 기능별 체크리스트

#### 완료 (WorldEdit 수준 이상)
- [x] Selection (pos1, pos2, hpos1, hpos2, wand) → `bp sel ...`
- [x] set/replace 등 영역 편집 → `bp edit set/replace/...`
- [x] sphere/cyl/pyramid/cone → `bp gen ...`
- [x] copy/paste/rotate/flip → `bp clip ...`
- [x] expand/contract/shift → `bp sel expand/contract/shift`
- [x] undo/redo → `bp history ...`
- [x] 랜덤 분포(50%stone,50%dirt) → `bp edit set "50%stone,50%dirt"`
- [x] 헬프 → `bp help ...`

#### 일부 부족 구현
- [ ] stack → `bp edit stack` (기본형만)
- [ ] move → `bp edit move` (추가 옵션 부족)
- [ ] walls/faces/outline → `bp edit walls/outline` (faces 미구현)
- [ ] mask → `bp sys mask/gmask` (세부 옵션 미비)
- [ ] brush → `bp brush ...` (파서만, 동작 미흡)
- [ ] count → `bp edit count` (표시 품질 개선 필요)
- [ ] distr → `bp edit distr` (세부 통계 부족)

#### 미구현/추가 예정
- [ ] schem save/load
- [ ] brush sphere/cyl/smooth
- [ ] mask 복합 조건
- [ ] 함수형 gen
- [ ] naturalize, overlay, smooth(곡면)
- [ ] forest, flora
- [ ] drain, fixwater, snow, thaw
- [ ] 바이옴 배치
- [ ] WorldEdit GUI (CUI)

---

## 주요 개선 하이라이트

### 1. @ 셀렉터 좌표/영역 지시어 (명시적 좌표 불필요)

WorldEdit/FAWE는 전통적인 숫자 좌표에 의존합니다. BuildPali는 **셀렉터 기반 대상 지정**으로 즉시 편집 가능:

#### 위치 지시어 예시
```bash
# BuildPali - 위치 셀렉터
/bp gen sphere stone 10 @me           # 내 위치
/bp gen sphere stone 10 @eye          # 내 눈높이
/bp gen sphere stone 10 @look         # 바라보는 블록
/bp gen sphere stone 10 @center       # 선택 영역 중심
/bp gen sphere stone 10 @pos1         # pos1 기준
```

#### 영역 지시어 예시
```bash
/bp edit set stone @here[r=10]         # 반경 10 영역 (pos1/2 불필요)
/bp edit set stone @chunk              # 현재 청크 전체
/bp edit set stone @look[dist=50,r=3]  # 바라보는 곳 + 반경 3
```

**장점**: pos1/pos2 수동 지정 없이 빠른 작업 가능.

---

### 2. 콘솔/커맨드블록에서도 동일 명령

`@selector:PlayerName` 문법으로 커맨드 실행 주체를 고정/위임 가능:
```bash
/bp gen sphere stone 10 @me:Steve
/bp edit set stone @here:Alex[r=10]
/bp edit set stone @selection:PlayerName
```

**장점**: 서버 자동화·커맨드블록 스크립트 작성이 단순.

---

### 3. 축방향 지시어 일관 지원

모든 주요 도형이 축/방향 인자를 공통 포맷으로 사용:
```bash
/bp gen cyl stone 5 20 x
/bp gen cone stone 5 15 z
/bp gen dome stone 10 down
/bp gen circle stone 10 z
```

| 도형 | 축/방향 옵션 |
|------|-------------|
| `cylinder` | `x`, `y`, `z` |
| `cone` | `x`, `y`, `z` |
| `dome` | `up`, `down`, `north`, `south`, `east`, `west` |
| `circle` | `x`, `y`, `z` |

---

### 4. 통합 Circle 명령

WorldEdit의 ring/disc 분리를 하나의 명령으로 통합:
```bash
/bp gen circle stone 10        # 채워진 원
/bp gen circle stone 10 h      # 속 빈 원
/bp gen circle stone 10 z      # XY 평면
/bp gen circle stone 10 x h    # YZ 평면 속 빈 원
```

---

### 5. 별명(Alias) 시스템 내장

별명 저장/호출이 `/bp alias`로 통합:
```bash
/bp alias add myhouse "gen sphere stone_bricks 20"
/bp myhouse:Steve               # Steve 기준 실행
/bp alias admin add serveralias "edit set bedrock"
```

**장점**: 서버·개인별 단축키를 JSON으로 지속 관리.

---

### 6. 비동기 블록 처리 + 예산 기반 제어

FAWE와 유사하게 비동기 파이프라인을 지원하며, 예산 기반 제어 제공:
```bash
/bp config set tickTimeBudget 20   # 틱당 20ms 예산
```

예산에 맞춰 자동으로 작업량을 분배해 서버 TPS를 보호.

---

### 7. 한국어 기본 내장(i18n)

기본 메시지·헬프가 한국어로 제공되며 별도 설정 없이 사용 가능.

```text
[BuildPali] 선택 영역 1 지정: (100, 64, 200)
[BuildPali] 작업 진행 중... 50.0% (5000/10000 블록) | 예상 완료: 2.5초
```

---

### 8. 인게임 헬프 체계

```bash
/bp help sphere      # 명령별 상세
/bp help region      # 셀렉션 카테고리
/bp help 1           # 페이지 네비게이션
/bp help myalias     # 별명 내용 확인
```

---

## 선택 도구(Wand) 비교

| 기능 | WorldEdit | BuildPali |
|------|-----------|-----------|
| 기본 클릭 | pos1/pos2 | pos1/pos2 |
| 원거리 선택 | `//hpos1` | Shift+좌클릭 (512블록) |
| 공기 클릭 허용 | 제한 | 카테고리 옵션 기반 |

---

## Flip/Rotate 방향

| 방향 | WorldEdit | BuildPali |
|------|-----------|-----------|
| X축 | `//flip e` | `/bp clip flip east` |
| Y축 | `//flip u` | `/bp clip flip up` |
| Z축 | `//flip n` | `/bp clip flip north` |
| 자신 기준 | - | `/bp clip flip me` 지원 |

---

## 관련 문서

- `docs/COMMAND_GUIDE.md` - 전체 명령 레퍼런스
- `docs/guides/SHAPE_GUIDE.md` - 도형 생성 가이드
- `docs/guides/ALIAS_GUIDE.md` - 별명 시스템 안내
- `docs/implementation/COMMAND_UTILS_IMPL.md` - 구현 메모

---

## 향후 계획

- [ ] 브러시 실행부 강화 (`/bp brush sphere stone 5`)
- [ ] 스키마틱 로드/세이브 (`.schem` 포맷)
- [ ] GUI 제공(Axiom 스타일)
- [ ] AI 어시스트(자동 명령 추천)

*BuildPali는 WorldEdit 계열과 호환성을 유지하면서, 더 직관적인 셀렉터/카테고리 구조로 발전하고 있습니다.*
