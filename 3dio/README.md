# 📦 3DIO Module (`:3dio`)

스키매틱 및 3D 복셀 구조 데이터 입출력(Sponge, Litematica, Structure NBT) 전담 모듈입니다.

---

## 🧭 3단계 정보 탐색 (Progressive Navigation)
- **1단계 (현재 마크다운)**: 3DIO 입출력 포맷 개요, 모듈 구성 및 패키지 맵
- **2단계 (하위 `package-info.java`)**: 각 서브패키지 책임, 클래스 목록, 핵심 상태(`Key State`) 및 주요 메서드(`Key Methods`)
- **3단계 (클래스/메서드 Javadoc)**: NBT 파싱 스트림, 바이너리 직렬화, 좌표계 변환 구현

---

## 🗺️ 2단계 핵심 패키지 네비게이션 맵

| 도메인 영역 | 2단계 `package-info.java` | 주요 역할 및 컴포넌트 |
| :--- | :--- | :--- |
| **I/O 로직 코어** | [`io.logic`](logic/src/main/java/dev/buildpali/io/logic/package-info.java) | 스키매틱 포맷 디코더/인코더 서비스 팩토리 |
| **스키매틱 포맷** | [`io.logic.schematic`](logic/src/main/java/dev/buildpali/io/logic/schematic/package-info.java) | Sponge v1/v2/v3, Litematica, Minecraft Structure NBT 파서 |
| **Fabric 월드 I/O**| [`io.platform.fabric.v1_21_1`](mod-fabric-1_21_1/src/main/java/dev/buildpali/io/platform/fabric/v1_21_1/package-info.java) | 파일시스템 비동기 I/O 및 게임 내 스키매틱 로드/저장 명령어 연동 |