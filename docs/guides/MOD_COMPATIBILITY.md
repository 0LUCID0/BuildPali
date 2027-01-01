# BuildPali 모드 호환성

> 대상: Fabric

BuildPali와 함께 쓸 수 있는 모드, 부딪히는 곳과 처리 방법입니다.

---

## 1. 요약

| 모드 | 버전 | 상태 | 부딪히는 곳 | 처리 |
|---|---|---|---|---|
| Fabric API | 0.115.6+1.21.1 (개발 고정) | 필수 | Moonrise가 요구하는 범위 | 0.110~0.115.x 사용 |
| Fabric Permissions API | 0.3.1 | jar 안에 포함 | 0.3.2 이상은 1.21.2 이상용 메서드를 부름 | 0.3.1 고정 |
| LuckPerms 등 권한 모드 | — | 지원 | — | Permissions API로 답을 받음 |
| Sodium | 0.8.13 | 지원 | `WorldRenderer.setupTerrain`을 통째로 바꿈 | GUI 믹스인 하나를 뺌 |
| ScalableLux | 0.1.0.1 | 지원 | 하늘빛 표면 데이터가 없음 | null 처리 |
| Moonrise | 0.1.0-beta.15 | 기본 동작 확인 | 빛 엔진과 플레이어 청크 로더를 바꿈 | 대체 경로와 전용 믹스인 |
| Litematica | 0.19.61 | 파일 호환 | 비트 배열이 바닐라와 다름 | 3D I/O가 Litematica 방식(값이 long 두 개에 걸칠 수 있음)으로 읽음 |
| WorldEdit | 7.3.8 | 함께 설치 가능 | 명령 이름, `//` 루트 | `//` 루트를 만들지 않음 |

"지원"은 그 모드를 함께 깔고 게임 안에서 확인했다는 뜻입니다.

- **Moonrise:** 편집기의 자유 카메라가 멀리 가도 플레이어 주변 청크만 불러옵니다. 청크 미리 생성과 서버를 끌 때의 저장은 아직 함께 확인하지 않았습니다.
- **ScalableLux:** 함께 쓰면 메모리 할당이 줄어듭니다(보기 거리 32청크에서 잰 값으로 약 절반).

---

## 2. 권한 모드

- BuildPali는 `me.lucko:fabric-permissions-api` **0.3.1**을 jar 안에 넣어 배포합니다(`include`). 권한 모드가 없어도 동작합니다.
- **0.3.2 이상을 쓰면 안 되는 이유:** 이 버전들은 1.21.2부터 있는 `getCommandSource`를 부릅니다. 1.21.1에서는 WorldEdit이 권한을 확인하는 순간 서버가 `NoSuchMethodError`로 멈춥니다. 모드 메타데이터에는 이 제한이 적혀 있지 않습니다.
- 판정 규칙과 노드 표는 [서버 관리 가이드](user-guides/SERVER_ADMIN_GUIDE.md#권한)에 있습니다.

---

## 3. WorldEdit와 함께 쓰기

- 두 모드는 명령 공간이 다릅니다. BuildPali는 `/bp ...`, WorldEdit은 `//...`와 `/...`입니다.
- **별칭 루트:** 별칭은 `/bp <이름>`으로 늘 실행됩니다. 루트 명령 `/<이름>`은 그 이름이 비어 있을 때만 붙습니다. WorldEdit이 있으면 `//<이름>` 루트는 아예 만들지 않습니다(`mayRegisterDoubleSlash`).
- 어느 별칭이 왜 루트로 붙지 않았는지는 `/bp custom alias root list`가 보여 줍니다.
- **설계도:** WorldEdit 폴더(`config/worldedit/schematics`)의 `.schem`은 BuildPali 목록에도 보이고(읽기 전용), `/bp schematic export`로 그 폴더에 `.schem`을 씁니다. 둘 다 3D I/O 모듈이 필요합니다. BuildPali 자체 저장은 바닐라 구조물 `.nbt`라서 구조물 블록과 Litematica 같은 도구도 열 수 있습니다.
- **선택 영역과 되돌리기 기록은 서로 따로입니다.** BuildPali로 한 편집은 `/bp history undo`로, WorldEdit으로 한 편집은 `//undo`로 되돌립니다.
