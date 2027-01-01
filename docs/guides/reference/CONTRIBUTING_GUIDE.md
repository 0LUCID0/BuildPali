# 기여자 가이드라인 (Contributing Guide)

빌드빨리(BuildPali)에 버그 수정, 기능 추가, 번역, 문서를 기여해 주셔서 감사합니다. 이 문서는 처음 기여하는 분이 개발 환경을 세팅하고, 아키텍처·라이선스·테스트·번역·문서 규칙을 지켜 PR을 통과시키는 전체 절차를 안내합니다.

---

## 1. 개발 환경 준비

| 항목 | 요구 사항 |
|---|---|
| **JDK** | Gradle 데몬용 JDK 25(Loom 요구), Fabric 모드 컴파일용 **JDK 21**, `:api`·`*/logic`은 **Java 8** 호환 유지 |
| **OS / 인코딩** | UTF-8 (`-Dfile.encoding=UTF-8`) |
| **빠른 라이브 검증** | Fabric 클라이언트 핫스왑은 IntelliJ + **SulfurFrame(`sf`)** 사용 권장 (코드 수정 후 재시작 없이 `sf wait` / `sf cmd` / `sf shot`으로 검증) |

### 자주 쓰는 실행 명령

```powershell
# 전체 모듈 통합 클라이언트 실행 (클라이언트 사운드는 muteClientSound로 자동 음소거)
.\gradlew.bat :core:mod-fabric-1_21_1:runAllModsClient

# 정적 감사 + 단위 테스트 전체 실행
.\gradlew.bat staticAudit :core:logic:test :core:mod-fabric-1_21_1:test --no-build-cache

# 파일 지도(docs/files/)와 명령 참조(COMMANDS.md) 재생성
.\gradlew.bat fileMap commandRef
```

!!! warning "SulfurFrame 실행 중 Gradle 빌드 금지"
    게임 클라이언트가 실행 중일 때 `.\gradlew.bat build`·`compileJava`·`test`를 동시에 돌리면 실행 중인 JVM이 읽는 클래스 출력 폴더가 덮어써져 오류가 납니다. 실행 중에는 `sf wait` / `sf swap`만 사용하고, Gradle 검증은 게임을 종료한 뒤 실행하세요.

---

## 2. 아키텍처 및 모듈 경계 핵심 규칙

자세한 원본 규칙은 저장소의 `docs/STRUCTURE.md`와 `AGENTS.md`에 있습니다.

1. **플랫폼 독립 경계**: `:api`와 모든 `*:logic` 모듈은 Minecraft, Fabric, Netty 타입을 절대 import하지 않습니다.
2. **단일 원본(SSOT)과 단일 책임(SRP)**:
   - 같은 규칙이나 설정값을 두 곳에 따로 두지 않습니다(예: 틱 예산은 `EditTickBudget`, 클라이언트 패킷 예산은 `ClientUpdateBudget`).
   - 단순히 호출만 넘기는 래퍼 클래스는 만들지 않고 소유자나 호출자에 합칩니다.
3. **모듈 간 리플렉션 금지**: `gui`, `3dio`, `ai`는 `core`에 직접 컴파일 의존하며, 코어→GUI 통신은 `EditorView` 인터페이스로, 플랫폼 독립 계약은 `:api`로 전달합니다(`staticAudit` check 23으로 자동 검증).
4. **패킷과 파일 쓰기 안전성**:
   - 모든 C2S 패킷은 권한·속도 제한이 내장된 `ClientPackets.register`로 등록합니다(`staticAudit` check 24).
   - 파일 저장은 원자적 쓰기를 보장하는 `SafeFiles.write`를 사용합니다(`staticAudit` check 25).
   - 패턴·마스크의 난수는 `ThreadLocalRandom`/`Math.random()` 대신 위치·시드 결정적 `PositionRandom`을 사용합니다(`staticAudit` check 18).

---

## 3. 라이선스 및 클린룸 원칙 (필수 준수)

BuildPali는 **LGPL-3.0**(`:api`는 **MIT**)입니다. 아래 규칙을 어기는 코드는 병합할 수 없습니다.

- **폐쇄 소스·유료·라이선스 불명 모드**(예: Axiom 등): 역컴파일, `javap`, 바이트코드 분석, 소스 열람을 금지합니다.
- **벤치마크 비교 대상**(FAWE, Paper): 공개 명령어와 공개 API만 참고하는 **클린룸(Clean-Room)** 원칙을 지킵니다. 내부 소스를 읽거나 복사하지 않습니다.
- **GPL 전용 코드**(예: Moonrise): 동작 이해를 위한 참고만 허용하며 저장소에 코드를 복사할 수 없습니다.
- **LGPL-3.0 호환 오픈소스**(MIT, Apache-2.0, BSD, LGPL): 라이선스 확인 후 출처와 라이선스를 명시해 재사용할 수 있습니다.
- **외부 모드 런타임 연동**: `setAccessible(true)`로 비공개 멤버에 접근하거나 타 모드 클래스에 Mixin을 주입하지 않습니다.

---

## 4. 테스트 · 번역(i18n) · 문서 규칙

### 4.1 테스트 작성 기준

- **버그 수정**: 수정 전 코드에서는 실패하고 수정 후 통과하는 **재현 테스트**(JUnit 또는 GUI 인게임 하네스 케이스)를 반드시 함께 추가합니다.
- **기능 추가**: 순수 로직은 `*:logic` JUnit 테스트로, 월드·GUI 상호작용은 인게임 하네스(`:gui:mod-fabric-1_21_1:runEditorTest`)로 검증합니다.

### 4.2 다국어 번역 (`en_us.json` / `ko_kr.json`)

- 모든 새 UI·명령 문자열은 `en_us.json`과 `ko_kr.json`에 **키와 포맷 인자(`%s`)를 동일하게** 추가합니다.
- 바닐라 `Text.translatable`은 `%d`를 지원하지 않으므로 정수도 `%s`를 사용합니다.
- 한국어 공식 용어 통일을 지킵니다(`히스토리` → `기록`, `회로도` → `설계도`, `홀로그램` → `미리보기`, `물체` → `오브젝트`, `그러데이션` → `그라디언트`). `staticAudit` check 7이 금지 용어를 자동 검사합니다.

### 4.3 문서 및 파일 설명 규칙

- 모든 추적 파일은 역할을 1문장으로 설명해야 합니다(Java는 최상위 타입 Javadoc 첫 문장, Markdown은 첫 `# 제목`, 그 외 파일은 `FILES.md`).
- 새 문서를 추가하면 `docs/README.md`에 등록하고 `./gradlew fileMap`으로 `docs/files/`를 갱신합니다.
- 새 명령을 추가했다면 `docs/spec/command-tree.txt`와 `./gradlew commandRef`를 갱신하고, 사용자 가이드는 현재 버전 기준으로만 작성합니다(버전 라벨·구버전 마이그레이션 메모 금지, `staticAudit` check 15).

---

## 5. PR 제출 전 체크리스트

- [ ] 관련 단위 테스트(`:core:logic:test`, `:core:mod-fabric-1_21_1:test` 등)가 모두 통과함
- [ ] `./gradlew fileMap staticAudit --no-build-cache`가 경고·오류 없이 종료 코드 0으로 통과함
- [ ] 새 명령·UI 문구의 `en_us.json` / `ko_kr.json` 키가 일치하고 금지 용어가 없음
- [ ] 사용자에게 보이는 변경 사항을 `docs/CHANGELOG.md`에 1~2줄로 기록함
- [ ] 라이선스·클린룸 규칙과 모듈 경계를 위반하지 않음

---

## 관련 문서

- [개발자 · 애드온 API 가이드](DEVELOPER_API_GUIDE.md)
- [자주 묻는 질문 (FAQ)](FAQ.md)
- [GitHub Issues](https://github.com/0LUCID0/BuildPali/issues)
