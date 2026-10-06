# 📜 API Module (`:api`)

BuildPali 전체 모듈이 공유하는 계약(인터페이스/DTO/SPI 추상화) 모듈입니다.

---

## 🧭 3단계 정보 탐색 (Progressive Navigation)
- **1단계 (현재 마크다운)**: API 모듈 개요 및 도메인별 계약 패키지 맵
- **2단계 (하위 `package-info.java`)**: 각 패키지의 책임, 인터페이스 목록, 핵심 상태 및 진입 메서드
- **3단계 (인터페이스/클래스 Javadoc)**: 개별 API 계약의 `@param`, `@return`, 계약 불변식(Invariants)

---

## 🏛️ 역할 및 기술 표준

- **역할**: 플랫폼 독립 API 제공, `core`, `3dio`, `terrain`, `ai`, `gui`의 공통 타입 기준점
- **타겟**: Java 8 Toolchain (구버전 환경 호환)
- **의존성**: 순수 Java SE만 사용 (Minecraft/Fabric/Forge/LWJGL 의존 절대 없음)

---

## 🗺️ 2단계 핵심 패키지 네비게이션 맵

| 도메인 영역 | 2단계 `package-info.java` | 주요 역할 및 제공 계약 |
| :--- | :--- | :--- |
| **최상위 API** | [`dev.buildpali.api`](src/main/java/dev/buildpali/api/package-info.java) | BuildPali API 진입점 및 코어 서비스 팩토리 계약 |
| **월드 조작** | [`api.world`](src/main/java/dev/buildpali/api/world/package-info.java) | 월드 블록 읽기/쓰기, 좌표 변환, 청크 추상화 |
| **영역/선택** | [`api.region`](src/main/java/dev/buildpali/api/region/package-info.java) | 직육면체, 다면체, 복셀 선택 영역 인터페이스 |
| **편집/작업** | [`api.edit.operation`](src/main/java/dev/buildpali/api/edit/operation/package-info.java) | 블록 변환 작업, 비동기 배치 연산 계약 |
| **브러시/도구**| [`api.edit.brush`](src/main/java/dev/buildpali/api/edit/brush/package-info.java) | 브러시 파라미터 및 구/원통/스무스 조작 인터페이스 |
| **마스크/패턴**| [`api.edit.mask`](src/main/java/dev/buildpali/api/edit/mask/package-info.java)<br>[`api.edit.pattern`](src/main/java/dev/buildpali/api/edit/pattern/package-info.java) | 조건부 블록 필터링 및 블록 배치 패턴 계약 |
| **클립보드** | [`api.clipboard`](src/main/java/dev/buildpali/api/clipboard/package-info.java) | 복사, 잘라내기, 붙여넣기, 회전/대칭 변환 |
| **히스토리** | [`api.history`](src/main/java/dev/buildpali/api/history/package-info.java) | Undo / Redo 세션 및 변경사항 추적 인터페이스 |
| **설계도 형식** | [`api.clipboard`](src/main/java/dev/buildpali/api/clipboard/package-info.java) | `ClipboardIO`(형식 하나), `ClipboardFormats`(확장자별 등록소: core의 `.nbt`, 3D I/O 모듈의 나머지) |
| **동시성/스레드**| [`api.concurrency`](src/main/java/dev/buildpali/api/concurrency/package-info.java) | 비동기 티킹, 스케줄러, 작업 락 계약 |
| **네트워크** | [`api.network`](src/main/java/dev/buildpali/api/network/package-info.java) | 클라이언트-서버 간 패킷 페이로드 계약 |