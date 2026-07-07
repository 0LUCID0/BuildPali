# BuildPali 개발 환경 설정 가이드

## 환경 요구사항

- JDK 21 (Eclipse Adoptium 권장)
- IntelliJ IDEA
- Gradle 8.x (wrapper 사용)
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

각 모듈(core, 3dio, ai, gui, terrain)은 **IntelliJ 런 설정**으로 독립 실행합니다.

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
// 다른 모듈이 먼저 evaluate돼야 source set 접근 가능
evaluationDependsOn(":3dio:mod-fabric-1_21_1")
evaluationDependsOn(":ai:mod-fabric-1_21_1")
evaluationDependsOn(":terrain:mod-fabric-1_21_1")
evaluationDependsOn(":gui:mod-fabric-1_21_1")

loom {
    // ... 기존 설정 ...

    runConfigs.create("allModsClient") {
        inherit(runConfigs.getByName("client"))
        name("All BuildPali Mods Client")
        ideConfigGenerated(true)

        listOf(":3dio", ":ai", ":terrain", ":gui").forEach { modName ->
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

### `verifyNotInTargetCl` / `ClassCastException: IMixinConfigPlugin`

- **원인**: Gradle `runClient`에서 mods 폴더의 jar를 `RuntimeModRemapper`로 처리 시 sponge-mixin classloader 분리
- **해결**: Loom `runConfigs.create()` + `mods.create(sourceSet, project)` 사용 (방법 A)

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
// ❌ 잘못된 설정
configurations.named("runtimeClasspath") {
    exclude(group = "net.fabricmc", module = "sponge-mixin") // 제거할 것
}

// ✅ 올바른 설정
configurations.named("runtimeClasspath") {
    exclude(group = "io.github.llamalad7", module = "mixinextras-fabric") // 이것만
}
```

---

## 6. 실행 요약표

| 목적 | 방법 |
|------|------|
| core 단독 | IntelliJ `Minecraft Client (:core:mod-fabric-1_21_1)` |
| 3dio/ai/gui/terrain 단독 | 각 모듈의 IntelliJ 런 설정 |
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
