# Phase 11 Kickoff Plan

**날짜**: 2026-05-26  
**상태**: 준비 완료 (순차 실행 대기)

## 목표

Phase 10에서 구축한 온라인 학습/전략 모니터링 기반 위에, 운영 최적화를 위한 Phase 11을 순차적으로 진행한다.

## 순차 실행 체크리스트

### Step 1. 관측 강화 (Observability)
- [x] `/bp ai strategy status` 출력 포맷 표준화 (전략별 정렬, 상위 전략 강조)
- [x] 주기적 스냅샷 로깅(전략별 시도/성공/평균보상)
- [x] 운영 점검용 메시지 레벨 정리 (info/warn)

### Step 2. 운영 데이터 수집
- [ ] 1주 데이터 수집 윈도우 정의
- [ ] 전략별 성공률/품질/지연시간 분포 기록
- [ ] 이상치(지연 급증/실패 급증) 탐지 규칙 확정

### Step 3. 가중치 튜닝 루프
- [ ] 초기 가중치 후보군 정의 (보수/균형/공격)
- [ ] 후보군 A/B 비교 기준 확정 (평균보상, 성공률, p95 지연)
- [ ] 최종 가중치 채택 및 롤백 기준 설정

### Step 4. 안정성 보강
- [ ] 전략 선택 실패시 fallback 정책 검증
- [ ] 명령 실행 실패 누적 시 보호장치(회로차단) 정책 초안
- [ ] 동기화/경합 구간 재점검

### Step 5. 문서/운영 가이드
- [ ] 운영자용 튜닝 가이드 작성
- [ ] 장애 대응 플레이북 초안 작성
- [ ] 릴리즈 노트 템플릿 추가

## 즉시 실행 권장 항목 (이번 세션 다음 단계)

1. A/B 가중치 프리셋 3종 추가 ✅
2. 스냅샷 로그를 파일/대시보드로 적재하는 후속 훅 추가 ✅
3. 운영 대시보드 지표(성공률/평균보상/p95 지연) 노출 경로 정의

## 스냅샷 파일 적재 경로

- JSONL: `config/buildpali/ai/logs/phase11-strategy-snapshots.jsonl`
- 기록 주기: 결과 이벤트 25건마다 1회

## 운영 대시보드 지표 노출 경로 (현재)

- 명령형 조회: `/bp ai strategy status`
  - 전략별 성과 순위
  - 전체 요약(총 시도/평균 성공률/평균 보상)
  - 최근 스냅샷 추세(최근 5개 평균)
  - 방향성 지표: 성공률/보상(↑↓→), p95 지연시간(낮아질수록 ↑)

## 적용된 운영 명령 (A/B 프리셋)

```text
/bp ai strategy preset conservative
/bp ai strategy preset balanced
/bp ai strategy preset aggressive
```

## 검증 명령

```powershell
cd "C:\Users\kjm28\아무거나\Workspace\projects\buildpali"
./gradlew :ai:mod-fabric-1_21_1:compileJava --no-daemon
./gradlew :ai:logic:test --no-daemon
```

