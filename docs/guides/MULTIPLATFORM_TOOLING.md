# 멀티버전·멀티로더 개발 도구 선택 가이드

BuildPali의 주력 구현은 Fabric이고, Forge 모듈은 포팅을 위한 골격이다. 현재 우선순위는 공개 API에 플랫폼 의존성이 들어오는지 검사하고, PR에서 실제 Fabric 배포 JAR을 만드는 것이다. 두 번째 대상이 정해지면 대표 편집 기능을 먼저 포팅한다. 그 과정에서 반복된 소스 변경과 빌드 설정을 근거로 전처리기와 빌드 플러그인을 선택한다. 지원 계획은 [로드맵](../ROADMAP.md), 대상 버전과 고정 이유는 [Gradle 속성](../../gradle.properties)을 따른다.

## 적용 순서

| 시점 | 권장 작업 | 확인할 결과 |
|---|---|---|
| 현재 PR | 기존 Logic 검사에 더해 공개 API의 의존성과 공개 타입을 검사한다. | API가 Minecraft·로더 클래스를 참조하는 변경을 CI에서 발견한다. [현재 경계 검사](../../gradle/conventions/logic-guard.gradle.kts) |
| 현재 PR | 배포 워크플로에서 만드는 Fabric 모듈 다섯 개의 JAR을 PR에서도 빌드한다. | 병합 전에 리매핑·패키징 실패를 발견한다. 다음 단계로 생성한 JAR을 전용 서버에서 함께 로드한다. [PR 검사](../../.github/workflows/ci.yml) · [배포 JAR 목록](../../.github/workflows/modrinth.yml) |
| API 호환성을 약속할 때 | 첫 공개 API JAR을 비교 기준으로 보관하고 이후 PR에서 japicmp를 실행한다. | 기존 호출자가 사용하는 공개 메서드의 삭제나 서명 변경을 검출한다. [API 빌드 설정](../../api/build.gradle.kts) |
| 두 번째 대상 포팅 시 | 같은 월드에서 영역을 편집한 뒤 실행 취소한다. 클라이언트와 서버의 블록 상태를 확인한다. | 두 대상의 동작이 일치하는지 확인하고 반복된 코드·설정의 위치를 기록한다. 통과한 조합부터 CI에 추가한다. |

공개 API는 기존 Java 최소 버전을 유지하고, Logic은 편집 알고리즘을 담당한다. 게임 클래스·매핑·로더 진입점과 버전 차이는 Platform에 둔다. 각 산출물에는 해당 대상에 필요한 코드와 리소스만 포함한다. 지원을 종료한 대상은 기본 빌드에서 제외한다. [모듈 경계](../STRUCTURE.md) · [프로젝트 구성](../../settings.gradle.kts)

## 버전별 소스 관리

| 도구 | 판단 | 선택 기준 |
|---|---|---|
| Stonecutter | 두 번째 MC 버전에서 우선 실험 | 같은 로더의 두 구현에서 메서드 이름·인자 등 작은 차이가 반복되는 클래스에 적용한다. 동작 전체가 달라지는 클래스는 버전별 파일로 유지한다. |
| ReplayMod Preprocessor | 대안 | 버전 사이의 매핑 변환이 주요 비용일 때 Stonecutter와 비교해 한 가지를 선택한다. [프로젝트 설명](https://github.com/ReplayMod/preprocessor) |
| Manifold | 보류 | Java 조건부 컴파일만 필요한 경우에 적합하다. 게임 매핑과 로더 실행은 별도로 구성해야 한다. |
| Essential Gradle Toolkit | 보류 | Essential Loom 기반으로 빌드를 이전할 이유가 생길 때 검토한다. [Essential 설명](https://essential.gg/wiki/open-source-libraries) |
| Stonecraft | 조건부 | Stonecutter 채택 후에도 로더별 Gradle 설정이 반복될 때 기존 공통 스크립트와 비교한다. [플러그인 설명](https://plugins.gradle.org/plugin/gg.meza.stonecraft) |
| Multicutter | 템플릿 참고 | 새 포트의 소스 배치와 대상 조합을 설계할 때 참고한다. |

## 로더와 개발 환경

| 도구 | 판단 | 선택 기준 |
|---|---|---|
| Fabric Loom | 유지 | Fabric 소스 세트, 매핑, 게임 실행과 배포 JAR 생성을 담당한다. |
| ForgeGradle | Forge 골격 유지 | 현행 Forge 포트의 출발점이다. 대표 기능과 서버 기동을 검증한 뒤 지원 대상으로 표시한다. |
| ModDevGradle | NeoForge 포트의 첫 후보 | NeoForge가 정식 대상이 될 때 해당 게임 버전의 지원 여부를 확인한다. |
| NeoGradle | 대안 | NeoForge에서 필요한 실행·변환 작업을 ModDevGradle로 충족하기 어려울 때 비교한다. |
| Architectury API | 보류 | 실제 두 구현에서 이벤트·네트워크·레지스트리 어댑터가 반복될 때 Platform 내부에서 검토한다. |
| Architectury Plugin | 보류 | 공통 모듈의 코드를 로더별로 변환할 필요가 생길 때 평가한다. 런타임 API 채택과는 별개다. |
| Unimined | 조건부 | 구버전 로더와 매핑 조합이 늘어 개별 빌드 관리 비용이 커질 때 대표 대상에서 실험한다. |
| Modstitch | 현행 Forge 대상은 보류 | 문서화된 Legacy Forge 백엔드의 지원 범위 밖이다. Fabric·NeoForge를 함께 지원할 때 다시 평가한다. [백엔드 구성](https://isxander.github.io/modstitch-docs/guide/getting-started/setup) · [Legacy Forge 지원 범위](https://github.com/neoforged/ModDevGradle/blob/main/LEGACY.md) |
| VanillaGradle | 보류 | 로더 없이 Minecraft 내부 코드를 사용하는 독립 분석 도구를 만들 때 검토한다. |
| paperweight-userdev | Paper 포트에 한정 | Paper 공개 API로 구현하기 어려워 서버 내부 코드(NMS)에 접근해야 할 때 사용한다. 클라이언트 편집 GUI는 별도의 클라이언트 구현이 필요하다. |

## 매핑과 리매핑

| 도구 | 판단 | 선택 기준 |
|---|---|---|
| Yarn | 현행 Fabric에서 유지 | 기존 소스·Mixin 타깃·Sodium 보조 매핑이 쓰는 이름 체계를 보존한다. |
| Mojang Mappings | 현행 Forge에서 유지 | 새 포트가 공식 이름을 쓸 때 공유하려는 플랫폼 코드의 이름 차이를 함께 평가한다. |
| Parchment | 선택 | 공식 매핑의 매개변수 이름과 Javadoc 보강이 포팅 작업에 도움이 될 때 추가한다. |
| Mapping-io | 직접 도입 보류 | BuildPali가 매핑 파일을 직접 읽고 생성하거나 형식을 검증할 때 필요하다. |
| Tiny Remapper | 직접 도입 보류 | 현행 Fabric JAR은 Loom으로 리매핑한다. 자체 바이트코드 변환 작업이 생길 때 직접 사용한다. |

비난독화 Minecraft를 새 대상으로 선택하면 공식 이름과 리매핑 없는 Loom 빌드를 검토한다. 현행 Fabric의 Yarn 설정과 배포 태스크를 새 대상에 그대로 복사하면 맞지 않을 수 있다. [Fabric 포팅 안내](https://www.fabricmc.net/2026/03/14/261.html)

## Minecraft 내부 접근과 Mixin

| 도구 | 판단 | 선택 기준 |
|---|---|---|
| Mixin | 유지 | 카메라·청크 추적 등 기존 주입 지점이 각 대상의 게임 기동과 편집 중에 실제 적용되는지 확인한다. |
| MixinExtras | 기능별 선택 | 연산을 감싸는 주입 등이 필요할 때 사용한다. 배포 시 기존 클래스 로더 충돌 방지 설정을 확인한다. [루트 빌드](../../build.gradle.kts) |
| MixinConstraints | 보류 | 현재 Moonrise 유무에 따른 선택은 자체 Mixin 플러그인이 담당한다. 조건이 여러 모듈에 반복될 때 선언형 등록을 검토한다. [MixinConstraints](https://github.com/Moulberry/MixinConstraints) |
| Access Widener | Fabric에서 선택 | 특정 클래스의 상속이나 멤버 접근을 열어야 할 때 대상 멤버만 선언한다. |
| Class Tweaker | 대상별 선택 | Fabric Loader·Loom이 지원하는 파일 형식과 필요한 변환을 기준으로 고른다. [Fabric 접근 완화 문서](https://docs.fabricmc.net/develop/class-tweakers/access-widening) |
| Access Transformer | Forge·NeoForge에서 선택 | 포트에서 실제로 열어야 하는 멤버의 이름과 서명을 해당 매핑으로 확인한다. |
| Fletching Table | 보류 | Fabric 진입점·Mixin 등록 누락이 반복될 때 검토한다. 자동 생성 후에도 공통·클라이언트 등록이 분리되어야 한다. [프로젝트 설명](https://github.com/SHsuperCM/FletchingTable) |

## 공개 API와 아키텍처 검증

| 도구 | 판단 | 선택 기준 |
|---|---|---|
| japicmp | 기준 JAR 확보 후 권장 | 이전 공개 JAR과 PR의 JAR을 비교한다. 바이너리 비호환을 먼저 차단하고 소스 호환성 정책은 별도로 정한다. [japicmp](https://github.com/siom79/japicmp) |
| Revapi | japicmp의 대안 | 예외 승인이나 세밀한 호환성 정책이 필요해질 때 비교한다. 같은 API 변경을 두 도구에서 중복 관리할 필요는 작다. |
| ArchUnit | 경계 검사 보강 후보 | 컴파일된 클래스의 패키지 의존이나 순환까지 검사하려 할 때 유용하다. 현재 Logic 규칙은 선언 의존성과 소스 패턴을 검사하며 공개 API에는 별도 적용이 필요하다. |
| Animal Sniffer | 보류 | API가 실제 최소 JDK 툴체인으로 컴파일되어 최신 표준 API 직접 호출은 컴파일 단계에서 잡힌다. 생성·변환된 클래스까지 API 서명을 확인해야 할 때 추가한다. |

## 데이터와 프로토콜 호환성

| 도구 | 판단 | 선택 기준 |
|---|---|---|
| DataFixerUpper | 저장 데이터 변환 시 검토 | 스키매틱 속 바닐라 블록·엔티티 데이터와 BuildPali 자체 포맷을 구분한다. 자체 포맷의 변경이 적으면 포맷 버전과 명시적 변환 함수로 시작한다. |
| ViaVersion | 서버 운영 시험용 | 다른 게임 버전의 클라이언트 접속을 지원할 때 시험한다. 접속 후 BuildPali 편집 요청과 상태 동기화도 확인한다. |
| ViaBackwards | 조건부 | 구형 클라이언트가 신형 서버에 접속해야 할 때 ViaVersion과 함께 평가한다. |
| ViaRewind | 조건부 | 더 오래된 클라이언트까지 지원할 구체적 요구가 있을 때 검토한다. |
| ProtocolLib | Paper/Bukkit 포트에 한정 | 서버 공개 API로 처리하기 어려운 패킷 감시·변경에 사용한다. |
| PacketEvents | 패킷 처리 대안 | 여러 프로토콜 버전에서 동일한 저수준 패킷 기능을 구현할 때 비교한다. |

## Gradle 빌드와 패키징

| 도구 | 판단 | 선택 기준 |
|---|---|---|
| Gradle Toolchains | 유지 | API·Logic 컴파일, 플랫폼 실행, Gradle 데몬이 요구하는 JDK를 구분한다. |
| Gradle Convention Plugins | 점진 적용 | 기존 공유 스크립트를 활용한다. 새 포트와 설정이 반복되고 독립 검증이 필요해질 때 공통 플러그인으로 추출한다. |
| Gradle Version Catalogs | 보류 | 버전과 고정 이유는 현재 Gradle 속성에서 관리한다. 카탈로그 채택 시 소비처도 함께 옮겨 원본을 하나로 유지한다. |
| Gradle Composite Builds | 보류 | 독립 빌드로 분리한 공통 빌드 로직이나 외부 소스 프로젝트를 연결할 때 사용한다. |
| Gradle Source Sets | 유지 | 플랫폼 모듈 안에서 공통·클라이언트 코드와 별도 테스트를 나눈다. |
| Gradle Conditional Include | 대상 증가 시 적용 | 대상별 프로젝트 선택은 settings의 구성 기법이다. 루트가 고정 Fabric 프로젝트를 직접 참조하므로 실행·배포 태스크 등록도 함께 조건화한다. |
| Shadow Gradle Plugin | 선택 | 현행 Fabric 패키징은 Loom의 `include`를 쓴다. 패키지 충돌로 의존성 재배치가 필요해질 때 해당 라이브러리에 한해 검토한다. |
| Gradle Build Cache | 유지 | 이미 빌드 결과 캐시가 켜져 있다. Windows 파일 잠금 복구 절차는 [저장소 규칙](../../AGENTS.md)을 따른다. |
| Gradle Configuration Cache | 측정 후 결정 | 단위 테스트, 배포 JAR 생성, 개발 실행을 각각 반복해 구성 캐시 재사용 여부와 시간 절감을 확인한다. |

## 테스트와 CI

| 도구 | 판단 | 선택 기준 |
|---|---|---|
| JUnit | 유지 | API 계약과 플랫폼 독립 편집 로직을 검증한다. 루트의 `unitTest`가 모듈별 테스트를 모은다. |
| Mockito | 선택 | 플랫폼 호출의 횟수·인자·실패 순서가 중요한 테스트에 사용한다. 월드 상태를 검증할 때는 메모리 구현을 활용하고, 테스트 모듈의 최소 JDK와 라이브러리 호환성을 확인한다. |
| GameTest | 서버 시나리오부터 적용 | 여러 포트에서 같은 월드 편집·실행 취소를 재현할 때 유용하다. GUI 입력과 렌더링은 기존 클라이언트 하네스에서 검증한다. |
| Gradle TestKit | 조건부 | 조건부 include나 공통 플러그인을 도입할 때 작은 예제 프로젝트로 일부 대상만 켜도 구성·태스크 등록·산출물 생성이 되는지 검사한다. |
| GitHub Actions | 유지·보강 | PR의 Fabric 배포 JAR 빌드부터 보강하고 실지원 대상이 늘면 검증할 버전·로더 조합을 명시한다. |

## 배포

| 도구 | 판단 | 선택 기준 |
|---|---|---|
| Minotaur | 기존 설정 유지 | 현재 Modrinth 워크플로는 Fabric 모듈 다섯 개를 한 릴리스에 올리도록 구성되어 있다. [배포 워크플로](../../.github/workflows/modrinth.yml) |
| Mod Publish Plugin | 배포처 증가 시 후보 | Modrinth·CurseForge·GitHub Releases를 함께 관리할 때 검토한다. 전환 전 주 파일과 추가 파일 구성이 보존되는지 확인한다. |
| CurseGradle | 조건부 | CurseForge 전용 게시 경로가 필요할 때 선택한다. 같은 릴리스 파일을 게시하는 경로는 하나로 유지한다. |
| Maven Publish | 외부 API 배포 시 | 일부 플랫폼에는 이미 적용되어 있다. 독립 API 배포를 시작할 때 Maven 좌표·버전 정책과 호환성 비교 기준 JAR을 함께 정한다. |
