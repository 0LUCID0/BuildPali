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
- 빌드 도구 최신화(Gradle 9.9.1, Loom 1.19.4, ForgeGradle 7) 뒤에 남은 일:
  - GitHub CI를 돌려 보지 못했습니다. `workflow_dispatch`는 기본 브랜치(main)에 워크플로가 있어야 수동 실행됩니다. main에 병합한 뒤 확인합니다.
  - `gradle/libs.versions.toml`은 아무 데서도 쓰지 않는데 loom 1.6.+를 적고 있습니다. 버전 원본이 두 곳이 되므로 지울지 원본으로 쓸지 정해야 합니다.
  - `core/mod-forge-1_21_1`에 ForgeGradle 6 잔재(`runClient.launch`, `runServer.launch`)가 남아 있습니다.
  - Loom 1.19의 다른 프로젝트 sourceSet 버그를 `core/mod-fabric-1_21_1/build.gradle.kts`에서 `modFiles.from(sourceSet.output)`로 우회했습니다. Loom이 고치면 되돌립니다.

**목표 대비 성숙도:** 처음엔 어림(WorldEdit 약 70%, GUI 약 30%)으로 적었고, 같은 날 [FEATURES](FEATURES.md)를 만들어 기능 단위로 다시 셌습니다. WorldEdit 대체 90개 중 79개 검증(JUnit 증거 41개), GUI 22개 중 22개 검증(JUnit 증거 2개, 나머지는 하네스), MCP 도구 8개 중 0개입니다. 전체 125개 중 105개(84%), CI가 지키는 것은 46개(37%)입니다. 방향은 [ROADMAP](ROADMAP.md)에 있습니다.

**보지 않은 것**
- Loom 1.19로 게임 실행(`runAllModsClient`). Forge는 `compileJava`까지만 확인
- minotaur 2.10.0, openrewrite 6.26.0이 최신인지
- 사용자 가이드 5개(약 2,300줄)의 명령 설명이 실제 동작과 맞는지
- 각 테스트의 기대값이 옳은지(구조와 검사 개수만 봄)
- 게임 안 하네스(`client/util/testing`, 44개 파일)
- `BlockEntityTransformer` 말고 다른 빈 구현이 있는지(그대로 돌려주는 메서드를 찾는 스캔이 필요)
- FEATURES.md를 만들 때: 구현 칸은 명령 단어가 코어 Fabric 모듈에 문자열로 있는지로, 검증 칸은 테스트 클래스와 하네스 케이스 *이름*으로 판단했습니다. 테스트가 그 기능을 실제로 끝까지 시험하는지, 하네스 케이스가 마지막 실행에서 통과했는지는 보지 않았습니다. WorldEdit 기준선은 공식 명령 목록을 기억으로 묶은 것이고 7.3의 명령 하나하나와 대조하지 않았습니다. Axiom 목록은 하네스 케이스가 있는 기능부터 적어서 케이스 없는 Axiom 기능이 빠졌을 수 있습니다. `floodfill`·`searchitem`·`clearclipboard`는 같은 단어를 찾지 못해 "미확인"입니다
