# 빌드빨리 (BuildPali) 3DIO Module (`:3dio`)

core가 읽고 쓰는 바닐라 구조물 `.nbt` 말고 다른 설계도 형식을 맡는 모듈입니다. 각 형식을 api의 `ClipboardFormats`에 등록하면, core의 설계도 목록, 브라우저, `/bp schem`이 그 형식을 씁니다. 이 모듈이 없으면 `.nbt`만 쓸 수 있습니다.

| 형식 | 읽기 | 쓰기 |
|---|---|---|
| WorldEdit/FAWE/Axiom `.schem` (Sponge v1~v3) | O | O (v3, `/bp schematic export`) |
| MCEdit `.schematic` | O | X |
| Litematica `.litematic` | O (모든 영역, 공기 칸 제외) | X |

`/bp schematic verify`도 이 모듈이 등록합니다. 형식은 모두 Minecraft의 `NbtIo`로 읽습니다.

---

## 3단계 정보 탐색 (Progressive Navigation)
- **1단계 (현재 마크다운)**: 3DIO 입출력 포맷 개요, 모듈 구성 및 패키지 맵
- **2단계 (하위 `package-info.java`)**: 패키지의 책임·경계·진입점. 파일 목록은 [생성된 파일 지도](../docs/files/3dio.md)를 참조
- **3단계 (클래스/메서드 Javadoc)**: NBT 파싱 스트림, 바이너리 직렬화, 좌표계 변환 구현

---

## 2단계 핵심 패키지 네비게이션 맵

| 도메인 영역 | 2단계 `package-info.java` | 담당 기능 |
| :--- | :--- | :--- |
| **I/O 로직 코어** | [`io.logic`](logic/src/main/java/dev/buildpali/io/logic/package-info.java) | 확장 모듈 등록 |
| **옛 형식 변환** | [`io.logic.schematic`](logic/src/main/java/dev/buildpali/io/logic/schematic/package-info.java) | MCEdit 숫자 id → 지금 블록 |
| **Fabric 모드**| [`io.platform.fabric.v1_21_1`](mod-fabric-1_21_1/src/main/java/dev/buildpali/io/platform/fabric/v1_21_1/package-info.java) | 형식 등록, `/bp schematic verify` |