# 🧠 엔지니어링 지식 베이스 (Knowledge Base)

> **목적:** 소프트웨어 엔지니어링 전반에서 반복적으로 마주치는 구조적(Structural) 문제와 함수적(Functional) 문제를 해결하기 위한 핵심 지식과 설계 패턴을 체계적으로 정리합니다.

---

## 🗺️ 지식 맵 (Knowledge Map)

### 1. 구조적 지식 (Structural Knowledge / 시스템 설계 & 아키텍처)
시스템의 뼈대와 경계, 모듈 간의 결합도/응집도를 다루는 핵심 개념:

- [x] [01. Functional Core, Imperative Shell (FCIS)](01-functional-core-imperative-shell.md) - 순수 연산 코어와 부수효과 껍데기 분리
- [x] [02. 클린 / 헥사고날 아키텍처와 의존성 역전 (DIP)](02-clean-and-hexagonal-architecture.md) - 프레임워크로부터 도메인 격리
- [x] [03. 패키지 응집도 & 결합도 원칙 (REP, CCP, CRP, ADP)](03-package-coupling-and-cohesion.md) - 모듈 경계 설정 기준
- [x] [04. 단방향 데이터 흐름과 상태 머신 (FSM)](04-unidirectional-flow-and-fsm.md) - 복잡한 상태 전이의 예측 가능성 확보
- [x] [05. 파이프라인 & 미들웨어 패턴](05-pipeline-and-middleware-pattern.md) - 횡단 관심사의 유연한 결합

---

### 2. 함수적 지식 (Functional Knowledge / 계산 & 패러다임)
데이터의 흐름, 불변성, 타입 안전성 및 계산을 우아하게 다루는 핵심 개념:

- [x] [11. 순수 함수와 참조 투명성 (Pure Functions & Referential Transparency)](11-pure-functions-and-immutability.md) - 부수효과 없는 안전한 계산
- [x] [12. 대수적 데이터 타입 (ADT)과 불가능한 상태 방지](12-algebraic-data-types.md) - 컴파일 타임 무결성 확보
- [x] [13. 에러를 값으로 다루기 (Result / Either 패턴)](13-result-either-pattern.md) - 철도 지향 프로그래밍과 안전한 실패 처리
- [x] [14. 고차 함수와 함수 합성 파이프라인 (map, filter, fold, pipe)](14-higher-order-functions-and-composition.md) - 루프 제어에서 선언적 데이터 변환으로
- [x] [15. 게으른 평가(Lazy Evaluation)와 무한 스트림 처리](15-lazy-evaluation-and-streams.md) - 온디맨드 계산과 무한 데이터 모델링

---

## 📐 문서 작성 표준 템플릿 (5단계 구조)

모든 지식 문서는 일관성을 위해 다음 5단계 표준 규격을 따릅니다:
1. **해결하려는 문제 (Problem & Motivation):** 어떤 고통/비용을 해결하기 위한 것인가?
2. **핵심 원리 및 멘탈 모델 (Mental Model & Architecture):** 다이어그램과 핵심 규칙
3. **Before & After 코드 예시 (Practical Code Example):** 나쁜 예시와 개선된 예시 비교
4. **트레이드오프 및 안티패턴 (Trade-offs & Traps):** 오용 시 부작용과 주의점
5. **관련 개념 및 실무 적용 (Connections & Practical Takeaways):** 타 설계 원칙과의 연계
