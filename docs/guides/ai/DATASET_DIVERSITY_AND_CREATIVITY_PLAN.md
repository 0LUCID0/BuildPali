# 데이터셋 확장 + 창의성 강화 플랜

## 목표
- 외부 샘플을 더 많이 확보한다.
- 특정 샘플(예: farm) 편향을 줄인다.
- 모델이 샘플 복붙이 아닌 창의적 건축을 생성하도록 학습 전략을 바꾼다.

---

## 현재 확보된 외부 세트

### 1) `datasets/external/scorpio_cc0`
- 라이선스: `CC0-1.0`
- 특성: 대규모 farm/기능 구조 중심
- 장점: 사용 자유도 높음, 구조적으로 안정적
- 리스크: 스타일 편향 (farm 비중 높음)

### 2) `datasets/external/lightly_mit`
- 라이선스: `MIT`
- 특성: `Builds`, `Minigames`, `Redstone`, `Mob Farms` 포함
- 장점: 스타일 다양성 증가
- 리스크: 여전히 farm 계열 비중이 큼

---

## 편향 완화 파이프라인

### 1) 균형 매니페스트 생성
`tools/scripts/build_balanced_dataset.py`를 사용해 source/category 기반으로 cap을 적용한다.

예시:

```powershell
python -u .\tools\scripts\build_balanced_dataset.py --external-root .\datasets\external --output-root .\datasets\curated\balanced --seed 42 --max-per-source 80 --max-per-super-category 80
```

출력:
- `datasets/curated/balanced/manifest_all.json`
- `datasets/curated/balanced/train.json`
- `datasets/curated/balanced/val.json`
- `datasets/curated/balanced/test.json`

### 2) 카테고리 목표 비율 운영
권장 목표(초기):
- architecture: 40%
- farm: 25%
- redstone: 15%
- decorative/minigame/misc: 20%

현재 비율이 목표에서 벗어나면 부족 카테고리 수집 또는 합성 데이터로 보충한다.

### 3) 증강 정책(창의성 확보)
같은 구조를 그대로 학습하지 않도록 아래를 조합한다.
- 회전: 0/90/180/270
- 미러: x/z
- 재질 치환: stone set, wood set, glass set
- 부분 변형: 지붕/창문/기둥 변형
- 스케일 변형: 0.8x~1.2x

---

## 창의성 강화 학습 전략

### 1) 계층형 생성 강제
`occupancy -> role -> family -> subtype -> blockId` 순서를 유지한다.
- 샘플 복제를 줄이고
- 레이아웃/재질 원리를 분리 학습한다.

### 2) novelty 보상 추가
학습/평가 시 아래 점수를 함께 사용한다.
- 샘플 최근접 거리(너무 유사하면 감점)
- 실루엣/평면 다양성 점수
- 재질 조합 다양성 점수
- 구조 유효성 점수(붕괴/막힘/접근성)

### 3) 혼합 목표 학습
손실에 "정확도"와 "창의성"을 같이 반영한다.
- `L_structure`: 구조 일관성
- `L_material`: 재질 일관성
- `L_novelty`: 기존 샘플과 거리 확보
- `L_constraint`: 현재 모드 블록/버전 제약 준수

---

## 다음 수집 우선순위
1. house/castle/town 중심 공개 샘플 (허용 라이선스)
2. 내부 플레이 기반 사용자 빌드 캡처
3. 합성 데이터로 부족 카테고리 보강

권장 기준:
- 라이선스 명시 없는 데이터는 제외
- 모든 외부 데이터에 `manifest.json` + upstream license/README 보관

---

## 운영 체크리스트
- [ ] 새 데이터 소스 추가 시 라이선스 확인
- [ ] `manifest.json` 작성
- [ ] 균형 매니페스트 재생성
- [ ] 카테고리 분포 점검
- [ ] 모델 학습 후 novelty/유효성 리포트 확인

