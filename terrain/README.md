# 🏔️ Terrain Module (`:terrain`)

절차적 노이즈(Simplex/Perlin/Worley) 및 바이옴 침식/지형 생성 모듈입니다.

---

## 🧭 3단계 정보 탐색 (Progressive Navigation)
- **1단계 (현재 마크다운)**: 지형 생성 알고리즘 개요, 노이즈 제너레이터 구성, 패키지 맵
- **2단계 (하위 `package-info.java`)**: 각 서브패키지 책임, 클래스 목록, 핵심 상태(`Key State`) 및 주요 메서드(`Key Methods`)
- **3단계 (클래스/메서드 Javadoc)**: 노이즈 옥타브 연산, 침식 시뮬레이션, 복셀 마스킹 알고리즘

---

## 🗺️ 2단계 핵심 패키지 네비게이션 맵

| 도메인 영역 | 2단계 `package-info.java` | 주요 역할 및 컴포넌트 |
| :--- | :--- | :--- |
| **지형 코어 로직** | [`terrain.logic`](logic/src/main/java/dev/buildpali/terrain/logic/package-info.java) | 지형 변형 엔진 및 높이맵 조작기 |
| **절차적 노이즈** | [`terrain.logic.noise`](logic/src/main/java/dev/buildpali/terrain/logic/noise/package-info.java) | `NoiseGenerator`, `PerlinNoise`, `SimplexNoise`, `VoronoiNoise` |
| **지형 브러시** | [`terrain.logic.brush`](logic/src/main/java/dev/buildpali/terrain/logic/brush/package-info.java) | 마운틴, 침식, 스무딩, 바이옴 리플레이스 브러시 |
| **Fabric 런타임** | [`terrain.platform.fabric.v1_21_1`](mod-fabric-1_21_1/src/main/java/dev/buildpali/terrain/platform/fabric/v1_21_1/package-info.java) | 인게임 `/bp terrain` 명령어 및 청크 제너레이터 연동 |