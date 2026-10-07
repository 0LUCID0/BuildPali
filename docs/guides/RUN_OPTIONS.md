# BuildPali 실행 옵션

> 최종 업데이트: 2026-10-07

개발 실행, 하네스, 서버에서 쓰는 옵션을 한곳에 모았습니다.
- **`-P...`:** Gradle 실행에 붙이는 옵션입니다.
- **`-D...`:** 게임 JVM에 넘기는 시스템 속성입니다. 개발 실행에서는 `-PbpJvm="-D이름=값"`으로, 실제 서버에서는 시작 스크립트의 `java` 명령에 넘깁니다.

옵션 목록은 빌드 파일(`*/build.gradle.kts`)과 코드가 실제로 읽는 이름에서 모았습니다.

---

## 1. 기본 실행 명령

| 명령 | 하는 일 |
|---|---|
| `./gradlew :gui:mod-fabric-1_21_1:runClient` | 개발 클라이언트. core와 gui, 3D I/O 모듈, `libs/`의 함께 쓰는 모드(Sodium, ScalableLux, WorldEdit, Axiom)가 들어감. 하네스도 이 명령으로 돌림 |
| `./gradlew :core:mod-fabric-1_21_1:runAllModsClient` | 모든 BuildPali 모듈(core, 3dio, terrain, ai, gui)을 함께 실행 |
| `./gradlew unitTest` | 모든 모듈의 단위 테스트(JUnit) |
| `./gradlew checkLogging` | `System.out/err`, `printStackTrace`, `java.util.logging` 사용을 막는 검사 (`check`에 포함) |
| `./gradlew :<모듈>:test` | 한 모듈의 단위 테스트. 예: `:core:logic:test` |

하네스를 돌릴 때는 보통 `-x :core:mod-fabric-1_21_1:test`를 붙입니다. `runClient`가 이 테스트를 끌어오는데, 그 결과 폴더가 잠겨 있으면 게임이 뜨기 전에 실패합니다.

---

## 2. 개발 실행 구성 (`-P`)

### 함께 넣는 모드

외부 jar는 저장소 루트의 `libs/`에 두며 git에 올리지 않습니다. 실행할 때 mods 폴더로 복사됩니다.

| 옵션 | 하는 일 |
|---|---|
| (없음) | ScalableLux를 함께 넣음 (빛 엔진) |
| `-PnoScalableLux` | 게임 기본 빛 엔진으로 실행 |
| `-Pmoonrise` | ScalableLux 대신 Moonrise로 실행 (둘은 함께 쓸 수 없음) |
| `-PnoIo3d` | 3D I/O 모듈 없이 실행. core만 있는 서버와 같아서, 설계도는 `.nbt`만 쓸 수 있음 |
| `-Plitematica` | Litematica와 MaLiLib을 함께 넣음. 하네스 케이스 `schem.reads_real_litematic`이 이때만 정의됨 |

### 화면 크기 (core의 `runClient`, `runAllModsClient`)

| 옵션 | 하는 일 |
|---|---|
| `-PlargeScreen` | 창 크기 1920×1080 |
| `-PmcWidth=<폭> -PmcHeight=<높이>` | 창 크기 지정 (둘 다 줘야 적용) |

### 로그와 JVM (gui의 `runClient`)

| 옵션 | 하는 일 |
|---|---|
| `-PbpLog=history:trace,edit:debug` | BuildPali 로그 수준을 영역별로 정함(`*:debug`는 전체). 아래 `-Dbuildpali.log`와 같음 |
| `-PbpJvm="..."` | JVM 옵션을 추가함. 공백으로 나눔. 예: `-PbpJvm="-XX:StartFlightRecording=filename=x.jfr,settings=profile -Dbp.nav.debug=true"` |

---

## 3. 하네스 (`-P`)

### 편집기 하네스

| 옵션 | 하는 일 |
|---|---|
| `-PeditorTest` | 편집기 회귀 하네스를 실행함. 테스트 월드 `새로운 세계`를 자동으로 열고, 플레이어 이름은 `BuildPaliTest`로 고정 |
| `-PeditorTestOnly=a.b,c.*` | 그 케이스만 돌림. `*`로 끝나면 그 이름으로 시작하는 케이스 전부. 명령 점검(command audit)은 건너뜀 |
| `-PeditorTestLevel=contract,integration,e2e` | 그 단계의 케이스만 돌림 |
| `-PeditorTestLane=<0~7>` | 케이스 격자를 그 줄에서 돌림. 기본은 시각으로 고름. 빛처럼 기록이 남는 문제는 같은 줄에서 두 번 돌려 확인 |
| `-PeditorTestFlag=<이름>` | `-Dbuildpali.editorTest.<이름>=true`를 켬. 케이스를 일부러 예전 동작으로 돌리는 음성 대조와 특수 실행에 씀(아래 표) |

결과는 `../.gradle/mc-run/editor-test-report.txt`(저장소 바깥의 실행 폴더)에 남습니다.

**`-PeditorTestFlag` 값**

| 값 | 하는 일 |
|---|---|
| `bench` | 케이스 대신 편집 속도 벤치마크 (힙 8GB 고정) |
| `bench_fresh` | 벤치마크를 아직 생성되지 않은 지형에서 |
| `layout` | 케이스 대신 모든 패널·모달을 여러 화면 크기에서 측정 |
| `chunkRef` | 청크 참조 추적 기록을 켬 (`-Dbuildpali.debug.chunkRef`와 같음) |
| `lightUndoVanilla` | 빛 케이스의 되돌리기를 빠른 편집 없이 실행 (대조) |
| `sweepStall` | 브러시 케이스 직전에 게임을 1.5초 멈춰, 밀린 틱을 연달아 돌게 함 |
| `strokeControl`, `ghostControl`, `bulldozerControl`, `capsControl`, `noteControl`, `rulesControl`, `builderControl` | 해당 케이스의 음성 대조. 예전 동작으로 돌려 케이스가 실패하는지 확인 |
| `ghostShots`, `builderShots`, `gizmoShot` | 미리보기·기즈모 화면을 PNG로 저장 |
| `rayNoZoom`, `rayInterfere` | 커서 광선 케이스의 조건 변경 (확대 없이 / 실제 커서 이벤트 끼워 넣기) |
| `clentTicks`, `clentTicksFloating` | 무작위 틱을 1000배로 올려 드물게 생기던 문제를 재현 (`Floating`은 예전 떠 있는 판 배치) |

**벤치마크 보조 옵션** (`-PeditorTestFlag=bench` 또는 `bench_fresh`일 때)

| 옵션 | 하는 일 |
|---|---|
| `-PbenchEngines=BuildPali` | 그 엔진만 측정 |
| `-PbenchRepeats=<1~10>` | 단계마다 반복 횟수 (기본 3, 중앙값을 보고) |
| `-PbenchGcLog` | GC 멈춤을 모두 로그에 남김 |
| `-PbenchD=이름=값` | 시스템 속성을 하나 더 넘김. 예: `-PbenchD=buildpali.edit.loadAhead=false` |

### 화면 비교 하네스 (core의 `runClient`)

| 옵션 | 하는 일 |
|---|---|
| `-PtestHarness` | 스크린샷·벤치마크 비교 하네스(`MinecraftTestHarnessRunner`) |

---

## 4. 게임·서버 시스템 속성 (`-D`)

### 운영에 쓰는 것

| 속성 | 기본 | 하는 일 |
|---|---|---|
| `buildpali.log=<영역>:<수준>,...` | 없음 | 영역별 로그 수준. 예: `edit:debug,history:trace`, `*:debug` |
| `bp.perm.cache.ttl_ms=<밀리초>` | 2000 | 권한 판정 캐시 시간. 권한 모드에서 바꾼 값이 늦어도 이 시간 안에 적용됨 |
| `buildpali.edit.loadAhead=false` | 켜짐 | 편집할 청크를 미리 불러오는 것을 끔 (비교용) |
| `bp.legacy.mappings.dir=<폴더>` | 없음 | 옛 숫자 블록 id를 바꾸는 표를 이 폴더에서 읽음 |

### 개발·진단에 쓰는 것

| 속성 | 하는 일 |
|---|---|
| `buildpali.gui.debugConsole=true` | 편집기에 개발용 모니터링 탭과 메뉴 항목을 보여 줌 |
| `buildpali.history.debug=true` | 되돌리기 기록의 상세 로그 |
| `buildpali.debug.chunkRef=true` | 청크 홀더의 불러오기·해제 기록 (종료 중 멈춤을 조사할 때) |
| `buildpali.launcher.debug=true` | 개발 실행기(`LauncherWrapper`)의 클래스패스 정보를 출력 |
| `buildpali.examples=false` | 예제 로그를 끔 (기본 켜짐) |
| `buildpali.bridge.enabled=true`, `buildpali.bridgeUrl=ws://...` | 외부 브리지(WebSocket) 연결. 주소를 주면 켜짐. 기본 주소 `ws://localhost:3000` |
| `bp.nav.step`, `bp.nav.maxdist`, `bp.nav.preferDown`, `bp.nav.async`, `bp.nav.debug`, `bp.nav.benchmark`, `bp.nav.cooldown_ms` | 이동 명령(`/bp nav`)의 탐색 간격, 최대 거리(기본 256), 아래 우선 여부, 비동기, 디버그, 측정, 연속 메시지 간격(기본 1초) |

하네스가 내부에서 쓰는 속성(`buildpali.editorTest.*`, `buildpali.testHarness`, `buildpali.bench.*`)은 위 `-P` 옵션이 대신 설정하므로 직접 줄 필요가 없습니다.

---

## 5. 자주 쓰는 조합

```bash
# 바뀐 부분의 하네스 케이스만
./gradlew :gui:mod-fabric-1_21_1:runClient --console=plain -PeditorTest "-PeditorTestOnly=schem.*,help.covers_every_command" -x :core:mod-fabric-1_21_1:test
```
```bash
# 3D I/O 모듈 없이 같은 케이스 (core만 있는 서버)
./gradlew :gui:mod-fabric-1_21_1:runClient --console=plain -PeditorTest -PnoIo3d "-PeditorTestOnly=schem.*" -x :core:mod-fabric-1_21_1:test
```
```bash
# Moonrise에서 빛 케이스를 같은 줄에서
./gradlew :gui:mod-fabric-1_21_1:runClient --console=plain -PeditorTest -Pmoonrise -PeditorTestLane=3 "-PeditorTestOnly=light.*" -x :core:mod-fabric-1_21_1:test
```
```bash
# 편집 속도 벤치마크, BuildPali만 한 번씩
./gradlew :gui:mod-fabric-1_21_1:runClient --console=plain -PeditorTest -PeditorTestFlag=bench -PbenchEngines=BuildPali -PbenchRepeats=1 -x :core:mod-fabric-1_21_1:test
```
```bash
# 편집 로그를 자세히 보며 개발 실행
./gradlew :gui:mod-fabric-1_21_1:runClient --console=plain -PbpLog=edit:debug,history:debug
```

---

## 6. 주의할 점

- **하네스가 도는 동안 컴파일하지 않습니다.** GUI 모드는 build 폴더의 클래스로 돌아가서, 도중에 컴파일하면 결과가 섞입니다.
- **전체 하네스는 2시간 넘게 걸립니다.** 바꾼 부분의 케이스만 `-PeditorTestOnly`로 돌리고, 전체 실행은 넓은 변경에만 합니다.
- **창이 포커스를 잃어도 하네스는 계속 돕니다.** 하네스가 `pauseOnLostFocus`를 끄고, 실행 중의 사용자 입력은 무시합니다.
- **"Unable to delete directory":** 모듈의 build 폴더에 읽기 전용 속성이 붙었거나, 동기화 폴더 밖으로 연결(junction)되지 않은 경우입니다.

## 관련 문서

- [개발 환경 가이드](dev-environment.md)
- [개발자 함정 모음](DEVELOPER_PITFALLS.md)
- [서버 관리 가이드](user-guides/SERVER_ADMIN_GUIDE.md)
