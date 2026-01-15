# BuildPali 개발 To-Do

> 문서 최신 업데이트: 2026-01-07

---

## ✅ 최근 완료된 기능 (2025-12-27)

### 성능 최적화 (NEW!)
- [x] `ChunkParallelProcessor` - 청크 단위 병렬 처리
- [x] `ObjectPool` - 객체 재사용 풀링 (GC 압박 감소)
- [x] `PerformanceMonitor` - 실시간 성능 모니터링
- [x] `/bp perf` 명령어 개선 - 상세 성능 통계 표시
  - TPS, 메모리 사용량
  - 평균/최고 블록 처리 속도
  - 객체 풀 히트율

### 고급 브러시 (NEW!)
- [x] `/bp brush gradient <inner> <outer> <radius>` - 그래디언트 브러시
- [x] `/bp brush splatter <block> <radius> [intensity]` - 스플래터 브러시
- [x] `/bp brush erosion [radius] [iterations]` - 침식 브러시
- [x] GradientBrush, SplatterBrush, ErosionBrush 클래스 구현
- [x] i18n 지원 (영어/한국어)

### 스케매틱 회전/플립 개선 (NEW!)
- [x] `/bp layers <block1> <block2> ...` - 다중 레이어 블록 적용
- [x] 첫 블록 = 최상위, 다음 블록 = 더 깊은 층
- [x] 예: `grass_block dirt dirt dirt stone` → 잔디1, 흙3, 돌
- [x] Undo/Redo 히스토리 지원
- [x] i18n 지원 (영어/한국어)

### 하이트맵 엔진 (NEW!)
- [x] `/bp heightmap <file> [block] [maxHeight]` - 이미지 기반 지형 생성
- [x] PNG, JPG, BMP 이미지 지원
- [x] 회색조 기반 높이 매핑 (0-255 → 0-maxHeight)
- [x] `config/buildpali/heightmaps/` 디렉토리 자동 생성
- [x] Undo/Redo 히스토리 지원
- [x] i18n 지원 (영어/한국어)

### 인터랙티브 텍스트 GUI (NEW!)
- [x] `/bp gui` - 인터랙티브 텍스트 메뉴 열기
- [x] `/bp menu` - gui 명령어의 별칭
- [x] 클릭 가능한 도형, 도구, 클립보드, 지형 명령어
- [x] 현재 선택 영역 정보 표시
- [x] 호버 시 명령어 미리보기

### 클립보드 & 지형 브러시 (NEW!)
- [x] `/bp brush clipboard` - 클립보드를 브러시로 사용
- [x] `/bp brush paste` - 붙여넣기 브러시 (clipboard의 별칭)
- [x] `/bp brush smooth [radius]` - 지형 스무딩 브러시
- [x] `/bp brush raise [radius] [amount]` - 지형 높이기 브러시
- [x] `/bp brush lower [radius] [amount]` - 지형 낮추기 브러시
- [x] ClipboardBrush, SmoothBrush, RaiseBrush 클래스 구현
- [x] i18n 지원 (영어/한국어)

### 표현식 생성기 (NEW!)
- [x] `/bp gen "<expression>" <block>` - 수학 표현식으로 도형 생성
- [x] 변수: x, y, z (선택 영역 중심 기준)
- [x] 상수: pi, e, tau
- [x] 연산자: + - * / ^ % < > <= >= == != && ||
- [x] 단항 함수: sin, cos, tan, sqrt, abs, floor, ceil, round 등
- [x] 이항 함수: min, max, pow, atan2, mod
- [x] ExpressionParser 클래스 구현
- [x] i18n 지원 (영어/한국어)
- [x] Undo/Redo 히스토리 지원
- [x] 사용 예시:
  - `"x^2+z^2<100" stone` - 원기둥
  - `"x^2+y^2+z^2<25" glass` - 구
  - `"y<sin(x/5)*10" dirt` - 사인파 지형

### 생물군계 & 유체 도구 (NEW!)
- [x] `/bp setbiome <biome>` - 생물군계 변경
- [x] `/bp biomelist [page]` - 생물군계 목록 (페이지별 15개)
- [x] `/bp fixwater` - 물 흐름을 소스 블록으로 고침
- [x] `/bp fixlava` - 용암 흐름을 소스 블록으로 고침
- [x] 탭 자동완성 (생물군계 이름)
- [x] i18n 지원 (영어/한국어)
- [x] Undo/Redo 히스토리 지원

### 지형 도구 (NEW!)
- [x] `/bp smooth [iterations]` - 지형 스무딩 (1-10회 반복)
- [x] `/bp drain [radius]` - 물/용암 제거
- [x] `/bp snow` - 선택 영역에 눈 덮기
- [x] `/bp thaw` - 눈/얼음 녹이기
- [x] `/bp overlay <block>` - 표면에 블록 덮기
- [x] `/bp naturalize` - 자연 지형화 (잔디/흙/돌 레이어)
- [x] i18n 지원 (영어/한국어)
- [x] Undo/Redo 히스토리 지원

### 브러시 시스템 (NEW!)
- [x] `/bp brush sphere <block> <radius> [h]` - 구 브러시
- [x] `/bp brush cyl <block> <radius> <height> [h]` - 원기둥 브러시
- [x] `/bp brush none` - 브러시 해제
- [x] `/bp brush info` - 현재 브러시 정보
- [x] 아이템 바인딩 시스템
- [x] 우클릭으로 브러시 적용
- [x] i18n 지원 (영어/한국어)

### 스케매틱 시스템 (NEW!)
- [x] `/bp schem save <name>` - 클립보드를 .schem 파일로 저장
- [x] `/bp schem load <name>` - .schem 파일을 클립보드로 불러오기
- [x] `/bp schem list [page]` - 저장된 스케매틱 목록
- [x] `/bp schem delete <name>` - 스케매틱 삭제
- [x] Sponge Schematic v2 포맷 지원 (WorldEdit/FAWE 호환)
- [x] 탭 자동완성 (스케매틱 이름)
- [x] i18n 지원 (영어/한국어)

### 임시 제거된 항목

- [ ] `/bp transforms to schematic <name>` - transform를 schematic 파일에 적용하여 저장하는 기능은 현재 schematic I/O API 불일치로 인해 임시로 제거되었습니다. 복원 작업은 `docs/implementation/CHANGELOG_2025-12-30.md`를 참조하세요.
  - **진행 상황**: 새로운 API 설계 완료, 구현 단계 진행 중 (예상 완료: 2026-02-15)

---

### AI 아키텍트
- [x] AI 아키텍트 전략 수립
- [ ] AI 아키텍트 구현 (NLP → BuildPali 스크립트)
  - **진행 상황**: GPT-4 기반 명령어 변환 프로토타입 테스트 완료
  - **다음 단계**: 사용자 정의 데이터셋 추가 학습 (예상 완료: 2026-03-01)

---

## 기술 품질 TODO

- [ ] 모든 비동기 작업에 `exceptionally()` 핸들러
  - **진행 상황**: 주요 명령어에 적용 완료, 나머지 작업 진행 중
- [ ] 리소스 정리 코드 모든 경로에 추가
  - **진행 상황**: 클립보드 및 히스토리 관련 리소스 정리 코드 추가 완료
- [ ] 동시성 변수는 Atomic/Concurrent 사용
  - **진행 상황**: `ClipboardService`에 적용 완료
- [ ] 에러 메시지 사용자 친화적으로
  - **진행 상황**: 주요 명령어에 대한 에러 메시지 개선 완료
- [ ] 로그 레벨 적절히 사용 (INFO, WARN, ERROR)
  - **진행 상황**: `PerformanceMonitor` 및 `UndoService`에 적용 완료

---

## 📈 목표 로드맵

| 마일스톤 | 목표 진행률 | 주요 기능 |
|----------|:-----------:|-----------|
| **v1.0** | 99% | ✅ 현재 상태 - WorldEdit 완벽 대체 🎉🎉🎉 |
| **v2.0** | 100%+ | AI 아키텍트 - FAWE 초과, GUI 실시간 렌더링 |

---

## 기술 품질 TODO

- [ ] 모든 비동기 작업에 `exceptionally()` 핸들러
- [ ] 리소스 정리 코드 모든 경로에 추가
- [ ] 동시성 변수는 Atomic/Concurrent 사용
- [ ] 에러 메시지 사용자 친화적으로
- [ ] 로그 레벨 적절히 사용 (INFO, WARN, ERROR)

---

## 삭제된 문서
다음 문서들은 COMMAND_GUIDE.md 또는 이 TODO.md로 통합되었습니다:
- (통합 완료, 별도 삭제 필요 없음)

---

*마지막 업데이트: 2026-01-07*
