# BuildPali 모드 호환성

> 최종 업데이트: 2026-10-06 · 대상: Minecraft 1.21.1, Fabric

BuildPali가 함께 쓰는 모드와 어디서 부딪히는지, 어떻게 처리했는지를 정리합니다. 서버 관리자는 1절의 표만 봐도 됩니다. 2절부터는 개발자가 새 호환 문제를 다룰 때 참고할 내용입니다.

---

## 1. 요약

| 모드 | 버전 | 상태 | 부딪히는 곳 | 처리 |
|---|---|---|---|---|
| Fabric API | 0.115.6+1.21.1 (개발 고정) | 필수 | Moonrise가 요구하는 범위 | 0.110~0.115.x 사용 |
| owo-lib | 0.12.15 이상 | GUI 필수 | — | `buildpali-gui`가 의존 |
| Fabric Permissions API | 0.3.1 | jar 안에 포함 | 0.3.2 이상은 1.21.2 이상용 메서드를 부름 | 0.3.1 고정 |
| LuckPerms 등 권한 모드 | — | 지원 | — | Permissions API로 답을 받음 |
| Sodium | 0.8.13 | 지원 | `WorldRenderer.setupTerrain`을 통째로 바꿈 | GUI 믹스인 하나를 뺌 |
| ScalableLux | 0.1.0.1 | 지원 | 하늘빛 표면 데이터가 없음 | null 처리 |
| Moonrise | 0.1.0-beta.15 | 기본 동작 확인 | 빛 엔진과 플레이어 청크 로더를 바꿈 | 대체 경로와 전용 믹스인 |
| Litematica | 0.19.61 | 파일 호환 | 비트 배열이 바닐라와 다름 | 3D I/O가 Litematica 방식(값이 long 두 개에 걸칠 수 있음)으로 읽음 |
| WorldEdit | 7.3.8 | 함께 설치 가능 | 명령 이름, `//` 루트 | `//` 루트를 만들지 않음 |

"지원"은 인게임 하네스로 확인했다는 뜻입니다. 개발 실행은 늘 Sodium과 ScalableLux를 함께 돌립니다.

---

## 2. BuildPali가 다른 모드에 닿는 곳

다른 모드와 부딪힐 수 있는 지점은 다음 네 군데뿐입니다. 새 모드와 문제가 생기면 여기부터 봅니다.

1. **믹스인:** `buildpali-core.mixins.json`(서버·공용), `buildpali-gui.client.mixins.json`(클라이언트)
   - core 믹스인은 `required: false`, `defaultRequire: 0`입니다. 대상이 없으면 조용히 빠집니다.
   - gui 믹스인은 `defaultRequire: 1`입니다. 대상이 없으면 게임이 시작되지 않습니다.
   - 다른 모드가 메서드를 통째로 바꾸면(overwrite), 그 안으로 들어가는 `@Redirect`는 optional이어도 오류로 멈춥니다. 이런 믹스인은 플러그인에서 미리 뺍니다(아래 3절).
2. **빛 엔진:** `FabricBulkPlacementHelper`(빠른 편집의 빛 검사), `LightEdits`(`setblocklight`, `setskylight`, `removelighting`)
3. **청크 로딩:** 자유 카메라 주변 청크(`ServerChunkLoadingManagerCameraMixin`/`MoonriseCameraMixin`), 편집용 청크 티켓(`FabricChunkAccessHelper`)
4. **명령 트리:** 별칭 루트 명령(`DynamicRootCommandManager`)

---

## 3. 믹스인 플러그인: 함께 깔린 모드에 따라 믹스인 고르기

| 플러그인 | 조건 | 빼는 믹스인 | 이유 |
|---|---|---|---|
| `BuildPaliMixinPlugin` (core) | `moonrise`가 있으면 | `ServerChunkLoadingManagerCameraMixin` | Moonrise가 `sendWatchPackets`를 자기 코드로 합쳐서 대상이 없음 |
| | `moonrise`가 없으면 | `MoonriseCameraMixin` | 대상 클래스가 없음 |
| `GuiMixinPlugin` (gui) | `sodium`이 있으면 | `WorldRendererCameraCentreMixin` | Sodium이 `setupTerrain`을 바꿈. Sodium 렌더러는 카메라 주변을 스스로 그림 |

새 모드 때문에 믹스인을 빼야 할 때는 이 두 플러그인의 `shouldApplyMixin`에 조건을 더합니다. 모드 id는 `FabricLoader.isModLoaded`로 확인합니다.

---

## 4. 빛 엔진 대체 모드

### 바닐라, ScalableLux, Moonrise(Starlight 계열)의 차이

| 항목 | 바닐라 | ScalableLux | Moonrise |
|---|---|---|---|
| `WorldChunk.getChunkSkyLight()` | 있음 | **null** | **null** |
| `ServerLightingProvider.enqueue` | 동작 | 동작 | **UnsupportedOperationException** |
| `enqueueSectionData` | 동작 | 동작 | **아무것도 안 함** |
| 빛 데이터 위치 | 빛 엔진의 저장소(`LightStorage`) | 바닐라와 같음 | 청크 객체 안의 자체 니블 배열 |
| 빛 대기열 | 처리 후 제거 | — | **처리 전에 제거** (작업 중에도 비어 보임) |

### 처리한 것

- **하늘빛 표면이 null:** 대량 쓰기에서 NPE가 났습니다. `getChunkSkyLight()`를 쓰는 곳은 모두 null을 확인합니다. 하네스의 바닐라 하늘빛 비교도 null이면 건너뜁니다.
- **`enqueue`가 예외:** `FabricBulkPlacementHelper`가 빛 검사를 청크 작업으로 묶을 수 없으면, 블록마다 `checkBlock`을 바로 부르는 경로로 넘어갑니다(`enqueueWorks`).
- **빛 값을 직접 쓰기(`setblocklight` 등):** 바닐라 경로는 Moonrise에서 아무것도 안 합니다. `StarlightLightWriter`가 리플렉션으로 `getBlockNibbles`/`starlight$getBlockNibbles`를 찾아 니블에 쓰고, 클라이언트에 보이게 갱신한 뒤 저장 표시를 합니다. `LightEdits.hand`는 이것을 먼저 시도합니다.
- **빛이 다 계산됐는지 판단:** Moonrise는 작업을 꺼낸 뒤에 처리하므로 `hasUpdates()`가 처리 중에도 false입니다. 하네스는 빛 값을 10틱 간격으로 두 번 읽어 같을 때 비교합니다(`HarnessLight.lightStable`).

### ScalableLux의 효과

보기 거리 32청크, 같은 장면에서 JFR로 측정했습니다.

| 항목 | 바닐라 | ScalableLux |
|---|---|---|
| 총 메모리 할당 | 49.5GB | 24.7GB |
| 빛 데이터 복사 | 19.3GB | 0 |

---

## 5. Moonrise의 청크 로딩

Moonrise는 플레이어 주변 청크를 자기 로더(`RegionizedPlayerChunkLoader`)로 관리합니다. 바닐라의 "플레이어 위치 → 보이는 청크" 계산이 거기로 옮겨갑니다.
- **자유 카메라:** BuildPali 편집기의 자유 카메라는 플레이어 몸과 떨어져 움직입니다. 그래서 바닐라에서는 청크 기준 위치를 카메라 위치로 바꾸는 믹스인을 씁니다. Moonrise에서는 `MoonriseCameraMixin`(`@Pseudo`)이 `PlayerChunkLoaderData`의 add/update에서 `getChunkPos`를 카메라 위치로 바꿉니다.
- **Fabric API 범위:** Moonrise는 1.21.1에서 Fabric API 0.110~0.115.x가 필요합니다.
  - 더 낮은 버전에는 `CHUNK_GENERATE` 이벤트가 없습니다.
  - 0.116 이상은 `ChunkHolderMixin`이 Moonrise와 충돌합니다.
  - 그래서 `gradle.properties`의 `mc_1_21_1_fabric_api`를 0.115.6으로 고정했습니다.

**하네스로 확인한 것:**
- 빛, 편집, 자유 카메라 케이스
- 넓은 편집 케이스 116/117
- `setblocklight`/`setskylight`/`removelighting`

**아직 확인하지 않은 것:**
- 미리 생성
- 종료할 때의 저장
- 대규모 편집 중의 청크 로딩

---

## 6. 권한 모드

- BuildPali는 `me.lucko:fabric-permissions-api` **0.3.1**을 jar 안에 넣어 배포합니다(`include`). 권한 모드가 없어도 동작합니다.
- **0.3.2 이상을 쓰면 안 되는 이유:** 이 버전들은 1.21.2부터 있는 `getCommandSource`를 부릅니다. 1.21.1에서는 WorldEdit이 권한을 확인하는 순간 서버가 `NoSuchMethodError`로 멈춥니다. 모드 메타데이터에는 이 제한이 적혀 있지 않습니다.
- 개발 실행의 core jar에는 내장 jar가 들어가지 않습니다. 그래서 gui 모듈이 `modLocalRuntime`으로 API를 따로 넣습니다.
- 판정 규칙과 노드 표는 [서버 관리 가이드](user-guides/SERVER_ADMIN_GUIDE.md#권한)에 있습니다.

---

## 7. WorldEdit와 함께 쓰기

- 두 모드는 명령 공간이 다릅니다. BuildPali는 `/bp ...`, WorldEdit은 `//...`와 `/...`입니다.
- **별칭 루트:** 별칭은 `/bp <이름>`으로 늘 실행됩니다. 루트 명령 `/<이름>`은 그 이름이 비어 있을 때만 붙습니다. WorldEdit이 있으면 `//<이름>` 루트는 아예 만들지 않습니다(`mayRegisterDoubleSlash`).
- 어느 별칭이 왜 루트로 붙지 않았는지는 `/bp sys alias root list`가 보여 줍니다.
- **설계도:** WorldEdit 폴더(`config/worldedit/schematics`)의 `.schem`은 BuildPali 목록에도 보이고(읽기 전용), `/bp schem export`로 그 폴더에 `.schem`을 씁니다. 둘 다 3D I/O 모듈이 필요합니다. BuildPali 자체 저장은 바닐라 구조물 `.nbt`라서 구조물 블록과 Litematica 같은 도구도 열 수 있습니다.
- **선택 영역과 되돌리기 기록은 서로 따로입니다.** BuildPali로 한 편집은 `/bp history undo`로, WorldEdit으로 한 편집은 `//undo`로 되돌립니다.
- 개발 실행은 WorldEdit의 `allow-symbolic-links=true`가 필요합니다. 실행 폴더가 junction이기 때문입니다.

---

## 8. 새 모드 호환을 확인하는 순서

1. **jar를 받기 전에 사용자에게 묻습니다.** 파일 이름, 출처, 크기를 알립니다. jar는 `libs/`에 두고 git에 넣지 않습니다(`.gitignore`).
2. **개발 실행에 넣습니다.** 예: `-Pmoonrise`, `-PnoScalableLux`. 둘을 함께 켜지는 않습니다.
3. **시작 로그를 봅니다.** 믹스인 적용 실패, `NoSuchMethodError`, 의존성 범위 오류가 있는지 확인합니다.
4. **영향받는 하네스 묶음만 돌립니다.** 빛 쪽은 `light.*`, `edit.section_fill*`, 청크 쪽은 자유 카메라와 넓은 편집 케이스입니다.
5. **같은 레인에서 두 번 돌립니다.** 빛 문제는 빛 기록이 있는 청크에서만 드러납니다(`-PeditorTestLane=N`).
6. 결과를 이 문서의 표와 [CHANGELOG](../CHANGELOG.md)에 적습니다.
