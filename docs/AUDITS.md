# 빌드빨리 (BuildPali) 점검 기록

판단이 필요한 점검(문서가 코드와 맞는지, 테스트 기대값이 옳은지, 목표 대비 진행도)의 이력입니다. 기계적으로 되풀이할 수 있는 검사는 여기에 적지 않고 `./gradlew staticAudit`(`gradle/conventions/static-audit.gradle.kts`)에 넣습니다. 무엇을 고쳤는지는 git이, 앞으로 할 일은 [ROADMAP](ROADMAP.md)이 원본입니다.

점검을 했으면 최신 항목을 맨 위에 추가합니다. **보지 않은 것**을 꼭 적습니다. 다음 점검은 거기서 시작합니다.

---

## 2026-11-17: 문서·테스트 구조, 목표 대비 성숙도

**범위:** 추적되는 Markdown 39개(약 6천 줄), 테스트 190개 파일(약 2만 줄)과 11-13 실행 결과(807개 통과), 빌드와 CI 설정

**방법:** 문서의 링크·파일 경로·클래스 이름을 코드와 대조했습니다. 테스트 파일마다 `@Test` 수, 검사 수, sleep·리플렉션 사용을 셌고, 실행 시간을 봤습니다. 이 중 되풀이할 수 있는 것은 `staticAudit`으로 옮겼습니다.

**발견하고 고친 것**
- 11-13 정리 때 지운 문서를 가리키는 링크 7곳
- `api/README`·`terrain/README`에 코드에 없는 패키지와 클래스(`Selection`, `HydraulicErosion` 등)
- `AI_AGENT_GUIDE`의 "7계층 아키텍처": 클래스 14개가 코드에 존재한 적이 없음
- 이름만 테스트인 `main()` 파일 7개: 6개 삭제, 1개(`CommandRegistrationSmokeTest`) JUnit으로 전환
- `BenchmarkHarnessTest`(`assertTrue(true)`, 10.5초): `@Tag("benchmark")`로 분리(`:core:logic:benchmarkTest`)
- terrain 테스트 0개 → `TerrainBrushesTest` 추가
- `ai/logic`이 JUnit 버전을 직접 적음 → `junit_version` 사용
- CI가 테스트 없이 배포함 → 배포 전에 `staticAudit`과 `unitTest` 실행

**남은 위험(고치지 않음)**
- `BlockEntityTransformer`의 회전 메서드가 입력을 그대로 돌려주는 빈 구현입니다. 스키매틱을 회전하면 블록 엔티티 좌표가 그대로입니다.
- ai의 피드백·학습 계열(`FeedbackAnalyzer`, `RealtimeRetrainingEngine` 등)에는 테스트가 없습니다.
- `:api` 클래스 174개에 테스트가 1개입니다. 커버리지 측정(JaCoCo)도 없습니다.
- 정적 분석은 `-Xlint:all`과 OpenRewrite뿐입니다. 아키텍처 규칙 테스트도 없습니다.

**목표 대비 성숙도:** WorldEdit 대체는 약 70%(core/logic 테스트가 촘촘함), GUI는 약 30%(기능은 많지만 게임 안 하네스가 수동), AI 환경(MCP 같은 도구 인터페이스)은 설계 전입니다. 방향은 [ROADMAP](ROADMAP.md)에 있습니다.

**보지 않은 것**
- 사용자 가이드 5개(약 2,300줄)의 명령 설명이 실제 동작과 맞는지
- 각 테스트의 기대값이 옳은지(구조와 검사 개수만 봄)
- 게임 안 하네스(`client/util/testing`, 44개 파일)
- `BlockEntityTransformer` 말고 다른 빈 구현이 있는지(그대로 돌려주는 메서드를 찾는 스캔이 필요)
