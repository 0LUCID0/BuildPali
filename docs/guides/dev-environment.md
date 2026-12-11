# 빌드빨리 (BuildPali) 개발 환경 설정 가이드

## 환경 요구사항

- JDK 8, 21, 25 (Eclipse Adoptium 권장). Gradle 자체는 25로 돕니다(`gradle/gradle-daemon-jvm.properties`, Fabric Loom 1.19+ 요구). 모드는 21(Minecraft 1.21.1), `:api`와 `*:logic`은 8로 컴파일합니다(툴체인).
- IntelliJ IDEA
- Gradle은 wrapper가 정합니다(`gradle/wrapper/gradle-wrapper.properties`). 플러그인과 라이브러리 버전은 `gradle.properties`가 원본입니다.
- **`.gradle`·`build`가 junction이면**(예: ASCII 경로의 `dev-out`으로 연결): Gradle 버전을 올린 첫 실행이 `buildOutputCleanup.lock`을 지우지 못하고 실패합니다. 한 번만 `./gradlew help --project-cache-dir <junction의 실제 경로>`로 실행하면 그 뒤로는 junction으로도 됩니다.
- Windows: 시스템 로케일 무관 (UTF-8 설정 자동 처리)

---

## 1. 인코딩 설정 (필수 — 한글 경로 대응)

`gradle.properties`에 Gradle 데몬 인코딩을 UTF-8로 고정해야 합니다.
한글 경로가 포함된 환경에서 CP949 기본값이면 Loom이 `launch.cfg`를 깨진 경로로 생성합니다.

```properties
# gradle.properties
org.gradle.jvmargs=-Xmx2048m -XX:MaxMetaspaceSize=512m \
  -Dfile.encoding=UTF-8 \
  -Dstdout.encoding=UTF-8 \
  -Dstderr.encoding=UTF-8
```

IntelliJ 런 설정 VM 파라미터에도 추가합니다:

```
-Dfile.encoding=UTF-8 -Dstdout.encoding=UTF-8
```

Loom `runConfigs.configureEach` 블록에도 추가:

```kotlin
runConfigs.configureEach {
    ideConfigGenerated(true)
    runDir = gameDir
    vmArg("-Dfile.encoding=UTF-8")
    vmArg("-Dstdout.encoding=UTF-8")
}
```

---

## 2. 개별 모듈 실행

각 모듈(core, gui, terrain, 3dio, ai)은 **IntelliJ 런 설정**으로 독립 실행합니다.

### 핵심 패턴 (`*/mod-fabric-1_21_1/build.gradle.kts`)

```kotlin
tasks.withType<JavaExec>().configureEach {
    val isRunTask = name == "runClient" || name == "runServer" ||
        "devlaunchinjector" in name.lowercase()
    if (isRunTask) {
        jvmArgs("-Dfile.encoding=UTF-8")
        javaLauncher.set(javaToolchains.launcherFor {
            languageVersion.set(JavaLanguageVersion.of(javaVersion))
        })
        // 실행 전 공유 mods 폴더 초기화
        dependsOn(rootProject.tasks.named("cleanSharedMods"))
        dependsOn("generateDLIConfig")
        dependsOn("generateRemapClasspath")
    }
}
```

### mods 폴더 준비 (`prepareModsFolder`)

각 모듈의 solo 실행 시 **의존 모드만** mods 폴더에 복사합니다:

```kotlin
tasks.register("prepareModsFolder") {
    dependsOn(":core:mod-fabric-1_21_1:build")
    doLast {
        val modsDir = rootProject.file("../.gradle/mc-run/mods")
        modsDir.mkdirs()
        // core jar, modmenu, owo-lib-patched 등 복사
    }
}

tasks.named("prepareModsFolder") {
    mustRunAfter(rootProject.tasks.named("cleanSharedMods"))
}
```

---

## 3. 공유 mods 폴더 관리 (`build.gradle.kts` root)

모든 런 설정이 `.gradle/mc-run/mods`를 공유하므로 **실행 전 반드시 초기화**해야 합니다.

```kotlin
tasks.register("cleanSharedMods") {
    group = "application"
    description = "Clears all BuildPali/owo-lib jars from the shared mods folder"
    doLast {
        val modsDir = rootProject.file("../.gradle/mc-run/mods")
        if (modsDir.exists()) {
            modsDir.listFiles()
                ?.filter { f -> f.isFile && (f.name.startsWith("buildpali-") || f.name.startsWith("owo-lib-")) }
                ?.onEach { it.delete() }
        }
    }
}
```

---

## 4. All-Mods 클라이언트 실행

### 방법 A: Loom run config (권장 — Gradle 태스크)

`core/mod-fabric-1_21_1/build.gradle.kts`에 `allModsClient` run config를 정의합니다.
다른 모듈의 **소스셋을 Loom이 직접 관리**하므로 classloader 충돌이 없습니다.

```kotlin
// 다른 모드 모듈: 루트 build.gradle.kts의 moduleOrder 순서(gui, terrain, 3dio, ai)
@Suppress("UNCHECKED_CAST")
val otherMods: List<String> = (rootProject.extra["moduleOrder"] as List<String>)
    .filter { it != "api" && it != "core" }
    .map { ":$it" }

// 다른 모듈이 먼저 evaluate돼야 source set 접근 가능
otherMods.forEach { evaluationDependsOn("$it:mod-fabric-1_21_1") }

loom {
    // ... 기존 설정 ...

    runConfigs.create("allModsClient") {
        inherit(runConfigs.getByName("client"))
        name("All BuildPali Mods Client")
        ideConfigGenerated(true)

        otherMods.forEach { modName ->
            val modProject = project("$modName:mod-fabric-1_21_1")
            val ssc = modProject.extensions.getByType<SourceSetContainer>()
            val modId = "buildpali-${modName.removePrefix(":")}"
            mods.create(modId) {
                sourceSet(ssc.getByName("main"), modProject)
                ssc.findByName("client")?.let { sourceSet(it, modProject) }
            }
        }
    }
}
```

Loom이 `runAllModsClient` Gradle 태스크와 IntelliJ 런 설정을 자동 생성합니다.

외부 모드(owo-lib-patched, modmenu, endec)만 mods 폴더에 준비:

```kotlin
tasks.register("prepareExternalModsForClient") {
    dependsOn("cleanSharedMods")
    doLast { /* owo-lib-patched, modmenu, endec 복사 */ }
}
```

### 방법 B: IntelliJ 런 설정 (`Minecraft Client (:core:mod-fabric-1_21_1)`)

IntelliJ 런 설정에 `prepareAllModsForClient` Gradle before-launch 태스크를 추가합니다:

```xml
<method v="2">
  <option enabled="false" name="Make"/>
  <option enabled="true" name="Gradle.BeforeRunTask">
    <option name="tasks" value=":prepareAllModsForClient" />
    <option name="externalProjectPath" value="$PROJECT_DIR$" />
  </option>
</method>
```

IntelliJ의 ARGS_FILE classpath 방식이 classloader를 올바르게 설정합니다.

### All-Mods 서버

```kotlin
tasks.register("runAllModsServer") {
    dependsOn(prepareAllModsForServer)
    dependsOn(":core:mod-fabric-1_21_1:runServer")
}
```

---

## 5. 알려진 이슈 및 해결책

### `verifyNotInTargetCl` / `ClassCastException: IMixinConfigPlugin` (Windows 클래스패스 길이 한계 및 Pathing JAR 이슈)

- **현상**: Windows 환경에서 모드 실행 (`runClient`, `runAllModsClient`) 시 `ClassCastException` 또는 `java.lang.IllegalStateException: trying to load net.fabricmc.loader.impl.FabricLoaderImpl from target class loader` 예외가 발생하며 마인크래프트가 즉시 크래시됨.
- **원인**:
  1. Windows의 명령줄 길이 제한(8191자)을 우회하기 위해 Gradle이 클래스패스에 임시 **Pathing JAR**(`gradle-javaexec-classpath*.jar`)을 자동으로 생성합니다.
  2. 패브릭 로더의 `LibClassifier`는 `java.class.path`의 경로를 검사하여 `fabric-loader` 및 `sponge-mixin`을 시스템 라이브러리로 검색/격리해야 합니다. 하지만 클래스패스에 Pathing JAR 하나만 있으므로 분류기가 작동하지 않아 시스템 라이브러리 격리에 실패합니다.
  3. 격리에 실패한 Pathing JAR가 `KnotClassLoader`에 통째로 주입되고, Pathing JAR 내부의 `Class-Path` 선언을 통해 패브릭 로더 및 믹스인 구현체들이 `KnotClassLoader` 내부에서 이중 로드되어 형변환 에러가 발생합니다.
  4. 이를 수정하기 위해 `mainClass`를 커스텀 Wrapper 클래스로 지정하면, 패브릭의 Dev Launch Injector(DLI)가 타겟 클래스로 실행을 위임(delegation)하는 과정에서 `fabric.dli.main` 시스템 프로퍼티를 비워버리므로 `missing fabric.dli.main property` 에러로 다시 실행 실패합니다.

- **해결 및 적용 템플릿**:
  이 문제를 해결하기 위해 다음 **클래스패스 확장 Wrapper 패턴**과 **Gradle 태스크 클래스패스 주입 설정**을 템플릿으로 적용합니다.

#### 1 단계: 모드 프로젝트에 `LauncherWrapper.java` 생성
각 실행 프로젝트의 메인 소스 폴더(예: `dev.buildpali.core.platform.fabric.LauncherWrapper`)에 아래의 래퍼 코드를 위치시킵니다:

```java
package dev.buildpali.core.platform.fabric; // 적절한 패키지로 설정

import java.io.File;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;
import java.util.jar.Attributes;
import java.util.jar.JarFile;
import java.util.jar.Manifest;

public class LauncherWrapper {
    public static void main(String[] args) throws Throwable {
        String classpath = System.getProperty("java.class.path");
        if (classpath != null) {
            String[] entries = classpath.split(File.pathSeparator);
            List<String> expandedEntries = new ArrayList<>();
            for (String entry : entries) {
                File file = new File(entry);
                // Gradle 임시 Pathing JAR 발견 시 내부 실제 경로 추출
                if (file.isFile() && file.getName().endsWith(".jar") && file.getName().startsWith("gradle-javaexec-classpath")) {
                    try (JarFile jar = new JarFile(file)) {
                        Manifest manifest = jar.getManifest();
                        if (manifest != null) {
                            String classPathAttr = manifest.getMainAttributes().getValue(Attributes.Name.CLASS_PATH);
                            if (classPathAttr != null) {
                                String[] urlEntries = classPathAttr.split(" ");
                                for (String urlEntry : urlEntries) {
                                    if (urlEntry.startsWith("file:/")) {
                                        URL url = java.net.URI.create(urlEntry).toURL();
                                        expandedEntries.add(new File(url.toURI()).getAbsolutePath());
                                    } else {
                                        File parentDir = file.getParentFile();
                                        File absoluteFile = new File(parentDir, urlEntry);
                                        expandedEntries.add(absoluteFile.getAbsolutePath());
                                    }
                                }
                            }
                        }
                    } catch (Exception e) {
                        System.err.println("[LauncherWrapper] Failed to parse pathing JAR manifest Class-Path: " + entry);
                        e.printStackTrace();
                    }
                } else {
                    expandedEntries.add(entry);
                }
            }
            // Pathing JAR 자체는 완벽하게 제외하고 확장된 클래스패스로 교체
            String newClasspath = String.join(File.pathSeparator, expandedEntries);
            System.setProperty("java.class.path", newClasspath);
        }

        // DLI 프로퍼티 비워짐 및 무한 루프 우회를 위해 KnotClient / KnotServer로 직접 위임
        String env = System.getProperty("fabric.dli.env");
        String targetClass = "net.fabricmc.loader.impl.launch.knot.KnotClient";
        if ("server".equals(env)) {
            targetClass = "net.fabricmc.loader.impl.launch.knot.KnotServer";
        }

        try {
            Class<?> mainClass = Class.forName(targetClass);
            java.lang.reflect.Method mainMethod = mainClass.getMethod("main", String[].class);
            mainMethod.invoke(null, (Object) args);
        } catch (Exception e) {
            System.err.println("[LauncherWrapper] Failed to delegate to target class " + targetClass);
            throw e;
        }
    }
}
```

#### 2 단계: `build.gradle.kts` 설정 적용
해당 서브모듈의 `build.gradle.kts` 내 `runConfigs` 설정에서 `mainClass`를 `LauncherWrapper`로 변경합니다:

```kotlin
loom {
    runConfigs.configureEach {
        ideConfigGenerated(true)
        runDir = gameDir
        vmArg("-Dfile.encoding=UTF-8")
        vmArg("-Dstdout.encoding=UTF-8")
        // 커스텀 클래스패스 래퍼 지정
        mainClass.set("dev.buildpali.core.platform.fabric.LauncherWrapper")
    }
}
```

#### 3 단계: All-Mods 개발 구동 시 추가 서브모듈 클래스패스 명시
다중 모듈 프로젝트를 하나의 클라이언트로 동시에 실행(예: `runAllModsClient`)하려는 경우, 서브모듈들의 클래스파일 및 리소스와 그 의존성이 정상적으로 런타임 클래스패스에 포함될 수 있도록 Gradle 구동 태스크에 다음과 같이 명시합니다:

```kotlin
tasks.named<JavaExec>("runAllModsClient") {
    otherMods.forEach { modName ->
        val modProject = project("$modName:mod-fabric-1_21_1")
        // 각 모듈의 라이브러리 및 의존성 주입
        classpath(modProject.configurations.named("runtimeClasspath"))
        // 각 모듈의 컴파일 출력 및 리소스 주입
        val ssc = modProject.extensions.getByType<SourceSetContainer>()
        classpath(ssc.getByName("main").output)
        ssc.findByName("client")?.let { classpath(it.output) }
    }
}
```


### `Class path entries reference missing files` (한글 경로)

- **원인**: Gradle 데몬이 CP949로 실행되어 `launch.cfg` 경로 손상
- **해결**: `gradle.properties`에 `-Dfile.encoding=UTF-8` 추가

### `FabricLoaderImpl classloader` 충돌 (`verifyNotInTargetCl`)

- **원인**: `generateRemapClasspath`가 UP-TO-DATE로 구버전(CP949 인코딩) 파일 재사용
- **해결**: `.gradle/loom-cache/remapClasspath.txt`, `launch.cfg` 삭제 후 재실행

### LabelComponent ArrayIndexOutOfBoundsException

- **원인**: `Components.label(Text.empty())` — owo-lib이 빈 텍스트 tooltip 렌더링 시 index -1 접근
- **해결**: `Components.label(Text.literal(" "))` (공백 한 칸) 사용

### `sponge-mixin` exclude 제거 (AI 모듈)

AI 모듈의 `runtimeClasspath` 에서 sponge-mixin을 exclude하면 solo 실행 시 `NoClassDefFoundError: MixinBootstrap`가 발생합니다.

```kotlin
//  잘못된 설정
configurations.named("runtimeClasspath") {
    exclude(group = "net.fabricmc", module = "sponge-mixin") // 제거할 것
}

//  올바른 설정
configurations.named("runtimeClasspath") {
    exclude(group = "io.github.llamalad7", module = "mixinextras-fabric") // 이것만
}
```

---

## 6. 실행 요약표

| 목적 | 방법 |
|------|------|
| core 단독 | IntelliJ `Minecraft Client (:core:mod-fabric-1_21_1)` |
| gui/terrain/3dio/ai 단독 | 각 모듈의 IntelliJ 런 설정 |
| **All-mods 클라이언트** | `runAllModsClient` Gradle 태스크 또는 IntelliJ `Minecraft Client (:core:mod-fabric-1_21_1)` (before-launch 포함) |
| All-mods 서버 | `runAllModsServer` Gradle 태스크 |

---

## 7. IntelliJ 런 설정 공통 VM 파라미터

```
-Dfile.encoding=UTF-8
-Dstdout.encoding=UTF-8
-Dfabric.dli.config=<path>/launch.cfg
-Dfabric.dli.env=client
-Dfabric.dli.main=net.fabricmc.loader.launch.knot.KnotClient
```

`shortenClasspath = ARGS_FILE`, `Make` 비활성화 필수.

---

## 8. 실행 옵션 및 GUI 하네스 플래그 (`-P`, `-D`)

### Gradle 태스크

| 태스크 | 용도 |
|--------|------|
| `:core:mod-fabric-1_21_1:runAllModsClient` | 모든 모듈을 로드한 통합 클라이언트 |
| `:core:mod-fabric-1_21_1:runAllModsServer` | 모든 모듈을 로드한 통합 서버 |
| `:<module>:mod-fabric-1_21_1:runClient` | 단일 모듈 클라이언트 (`core`, `gui`, `terrain`, `3dio`, `ai`) |
| `:<module>:mod-fabric-1_21_1:runServer` | 단일 모듈 서버 (`core`, `terrain`, `3dio`, `ai`) |
| `check` (`checkLogging`, `checkUiSymbols` 포함) | 정적 검증 및 전체 유닛 테스트 |

### Gradle 프로퍼티 (`-P`) 및 JVM 프로퍼티 (`-D`)

| 플래그 | 기본값 | 설명 |
|--------|--------|------|
| `-PmcOffline=true` | `true` | 오프라인 실행 |
| `-PmcUsername=<이름>` | `BuildPaliDev` | 오프라인 플레이어 이름 |
| `-PmcSkipQuickPlay=true` | `false` | 타이틀 화면으로 진입 (자동 월드 진입 생략) |
| `-PmcAutoWorld=<폴더명>` | `BuildPaliDev` | Quick Play 자동 진입 싱글플레이 월드 폴더 |
| `-Dbuildpali.dev.autoCreateWorld=false` | `true` | 지정 월드가 없을 때 평지 크리에이티브 월드 자동 생성 여부 |
| `-PguiTest=true` / `-Dbuildpali.gui.test=true` | `false` | 월드 진입 후 GUI 인게임 통합 테스트 하네스 자동 실행 |
| `-PguiTestFilter=<부분문자열>` | (전체) | 시나리오 이름 부분 일치 필터 (쉼표 구분) |
| `-PguiTestDump=true` | `false` | 각 시나리오 직후 컴포넌트 트리 로그 덤프 |
| `-PguiTestScreenshots=true` | `false` | 시나리오별 PNG 스크린샷 저장 (`.gradle/mc-run/screenshots/gui_tests/`) |
| `-PguiTestKeepOpen=true` | `false` | 하네스 완료 후 클라이언트를 종료하지 않고 유지 |

### 인게임 에디터 회귀 하네스 (`-PeditorTest`, `runAllModsClient` / `runClient` 공통)

| 플래그 | 시스템 프로퍼티 | 설명 |
|--------|----------------|------|
| `-PeditorTest` | `-Dbuildpali.editorTest=true` | 에디터 인터랙션 회귀 하네스 활성화 |
| `-PeditorTestOnly=a,b,mcp.*` | `-Dbuildpali.editorTest.only=...` | 지정 케이스/접두사 와일드카드만 실행 |
| `-PeditorTestLevel=contract,integration,e2e` | `-Dbuildpali.editorTest.level=...` | 테스트 레벨 필터링 (`CONTRACT`, `INTEGRATION`, `E2E`) |
| `-PeditorTestSuite=contract,ai-mcp` | `-Dbuildpali.editorTest.suite=...` | 논리적 도메인 스위트 필터링 (`EditorTestPlan.Suite`) |
| `-PeditorTestShard=k/N` | `-Dbuildpali.editorTest.shard=k/N` | 1-based 연속 샤드 슬라이스 실행 (접두사 경계 스냅 적용) |
| `-PeditorTestLane=0..7` | `-Dbuildpali.editorTest.lane=N` | 월드 테스트 격자 레인 고정 (샤드 간 영역 충돌 방지) |
| `-PeditorTestPerfScale=3` | `-Dbuildpali.editorTest.perfScale=3` | 기계 속도를 재는 시간 제한(렌더 호출 예산, 채팅 줄이 오는 시간)을 그 배수만큼 늘림. 소프트웨어 렌더링 CI 러너 전용이며 기본값 1 |
| `-PeditorTestWorld=이름` | `-Dbuildpali.editorTest.world=이름` | 그 이름의 월드에서 돌림. 없으면 하네스 시드로 새로 만든다. CI처럼 막 생성된 월드에서 확인할 때 쓰며, 개발 월드는 건드리지 않는다 |
| `-PeditorTestReport=name.txt` | `-Dbuildpali.editorTest.report=...` | 하네스와 명세 증거 수집기가 함께 사용하는 리포트 파일명 (샤드 기본값: `editor-test-report-shard-kofN.txt`) |
| `-PeditorTestAudit=true\|false` | `-Dbuildpali.editorTest.audit=...` | 케이스 종료 후 커맨드 감사(`Phase.AUDIT`) 실행 여부 강제 |
| `-PeditorTestFlag=bench\|layout\|layoutShots\|layoutTools` | `-Dbuildpali.editorTest.<flag>=true` | 벤치마크, 레이아웃 감사(`layoutShots`: 스크린샷, `layoutTools`: 왼쪽 독 도구마다 독 폭 최소·최대) 또는 케이스 음성 대조 플래그 |

도메인 스위트(`-PeditorTestSuite`):
- `contract`: `commands.*`, `help.*`, `ui.icons_load`, `ui.activities_cover_panels`
- `core-edit`: `edit.*`, `selection.*`, `sel.*`, `history.*`, `mask.*`, `pattern.*`, `state.*`, `blockentity.*`, `physics.*`, `light.*`, `sync.*`, `object.*`, `ghost.*`, `builder.*`
- `gen-brush`: `brush.*`, `shape.*`, `gen.*`, `tool.*`, `tools.*`, `fawe.*`, `biome.*`, `bench.*`
- `schem-clip`: `schem.*`, `clipboard.*`, `clip.*`, `format.*`, `nbt.*`, `entities.*`
- `world-util`: `util.*`, `world.*`, `chat.*`, `cmd.*`, `alias.*`, `perm.*`, `chunk.*`, `mods.*`, `pack.*`, `axiom.*`, `face.*`, `fps.*`, `jobs.*`, `doc.*`
- `ai-mcp`: `mcp.*`, `gen.ai_*`, `settings.ai_*`
- `ui-interaction`: `ui.*`, `gizmo.*`, `mouse.*`, `camera.*`, `keys.*`, `viewport.*`, `window.*`, `palette.*`, `annotations.*`, `settings.*`, `creative.*`
- `tool-sweep`: `row.*`

### 자주 쓰는 조합

```powershell
# 전체 GUI 하네스 헤드리스 실행 후 자동 종료
.\gradlew.bat :gui:mod-fabric-1_21_1:runClient -PguiTest=true

# 특정 시나리오만 필터링 + 트리 덤프 + 스크린샷
.\gradlew.bat :gui:mod-fabric-1_21_1:runClient -PguiTest=true -PguiTestFilter=Dock -PguiTestDump=true -PguiTestScreenshots=true

# 빠른 계약 + MCP 검증 (~2분)
.\gradlew.bat :core:mod-fabric-1_21_1:runAllModsClient -PeditorTest "-PeditorTestSuite=contract,ai-mcp" --console=plain

# 전체 392+ 케이스를 4개 샤드(새 JVM + 독립 레인)로 순차 실행 후 리포트 병합
.\tools\scripts\run-editor-tests-sharded.ps1 -Shards 4

# 특정 샤드 구간만 재개 (예: 3~4번 샤드)
.\tools\scripts\run-editor-tests-sharded.ps1 -Shards 4 -StartShard 3 -EndShard 4
```

로깅 규칙: main 코드는 SLF4J(`buildpali-<영역>` 로거)만 씁니다. `./gradlew checkLogging`(`check`에 포함)이 `System.out/err`, `printStackTrace`, `java.util.logging`을 막습니다.
