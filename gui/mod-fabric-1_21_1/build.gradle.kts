import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import java.util.zip.ZipEntry
import java.io.FileInputStream
import java.io.ByteArrayInputStream
import java.io.FileOutputStream

plugins {
    id("fabric-loom")
    `java-library`
    id("maven-publish")
}

val mcVersion = rootProject.property("mc_1_21_1_version").toString()
val yarnMappings = rootProject.property("mc_1_21_1_fabric_yarn").toString()
val loaderVersion = rootProject.property("mc_1_21_1_fabric_loader").toString()
val fabricApiVersion = rootProject.property("mc_1_21_1_fabric_api").toString()
val javaVersion = rootProject.property("mc_1_21_1_java").toString().toInt()

group   = project.group
version = project.version

base {
    archivesName.set("buildpali-gui-fabric-1_21_1")
}

loom {
    splitEnvironmentSourceSets()
    mods {
        val mod = create("buildpali-gui")
        mod.sourceSet(sourceSets.main.get())
        mod.sourceSet(sourceSets.getByName("client"))
    }

    // Minecraft 게임 실행 디렉토리 (공유 설정)
    val relativeGameDir = "../../../.gradle/mc-run"
    runConfigs.configureEach {
        ideConfigGenerated(true)
        runDir = relativeGameDir
        vmArg("-Dfile.encoding=UTF-8")
        vmArg("-Dstdout.encoding=UTF-8")
        mainClass.set("dev.buildpali.core.platform.fabric.LauncherWrapper")
        // -PbpLog=history:trace,edit:debug sets BuildPali's log levels by area (LogLevels)
        if (project.hasProperty("bpLog")) vmArg("-Dbuildpali.log=" + project.property("bpLog"))
        // -PbpJvm="-XX:..." adds JVM options to the run (a profiler recording, a heap setting)
        if (project.hasProperty("bpJvm")) project.property("bpJvm").toString().split(" ").filter { it.isNotBlank() }.forEach { vmArg(it) }
        // 에디터 인터랙션 회귀 하네스: -PeditorTest 로 활성화, 지정 월드 자동 로드
        if (System.getProperty("buildpali.editorTest") == "true" || project.hasProperty("editorTest")) {
            vmArg("-Dbuildpali.editorTest=true")
            // -PeditorTestOnly=case.a,case.b runs just those cases (no command audit)
            if (project.hasProperty("editorTestOnly")) {
                vmArg("-Dbuildpali.editorTest.only=" + project.property("editorTestOnly"))
            }
            // -PeditorTestLevel=contract,integration,e2e runs only those test levels (see EditorInteractionTestHarness.Level)
            if (project.hasProperty("editorTestLevel")) {
                vmArg("-Dbuildpali.editorTest.level=" + project.property("editorTestLevel"))
            }
            // -PeditorTestSuite=contract,ai-mcp runs logical domain suites (see EditorTestPlan.Suite)
            if (project.hasProperty("editorTestSuite")) {
                vmArg("-Dbuildpali.editorTest.suite=" + project.property("editorTestSuite"))
            }
            // -PeditorTestShard=k/N runs a deterministic contiguous shard in a fresh client session
            if (project.hasProperty("editorTestShard")) {
                vmArg("-Dbuildpali.editorTest.shard=" + project.property("editorTestShard"))
            }
            // -PeditorTestLane=N runs on that lane of the case grid instead of one picked by the clock (0-7)
            if (project.hasProperty("editorTestLane")) {
                vmArg("-Dbuildpali.editorTest.lane=" + project.property("editorTestLane"))
            }
            // -PeditorTestReport=name.txt overrides the output report file name
            if (project.hasProperty("editorTestReport")) {
                vmArg("-Dbuildpali.editorTest.report=" + project.property("editorTestReport"))
            }
            // -PeditorTestAudit=true|false overrides whether the command audit runs after the cases
            if (project.hasProperty("editorTestAudit")) {
                vmArg("-Dbuildpali.editorTest.audit=" + project.property("editorTestAudit"))
            }
            // -PeditorTestFlag=name sets -Dbuildpali.editorTest.name=true (a case's negative control)
            if (project.hasProperty("editorTestFlag")) {
                vmArg("-Dbuildpali.editorTest." + project.property("editorTestFlag") + "=true")
                // the speed bench: the heap at its full size from the start, as servers run. Grown on the way, the
                // first 4M edit paid for it (set 4M 1,142 ms against 933/897 after; 840 against 806/745 pre-sized).
                if (project.property("editorTestFlag") == "bench" || project.property("editorTestFlag") == "bench_fresh") {
                    vmArg("-Xms8g")
                    vmArg("-Xmx8g")
                    // -PbenchEngines=BuildPali / -PbenchRepeats=1: a shorter run while working on one engine
                    project.findProperty("benchEngines")?.let { vmArg("-Dbuildpali.bench.engines=$it") }
                    project.findProperty("benchRepeats")?.let { vmArg("-Dbuildpali.bench.repeats=$it") }
                    // -PbenchGcLog: every GC pause in the run's log (a long tick gap may be one)
                    if (project.hasProperty("benchGcLog")) vmArg("-Xlog:gc")
                    // -PbenchD=name=value: one more system property for the game (e.g. buildpali.edit.loadAhead=false)
                    project.findProperty("benchD")?.let { vmArg("-D$it") }
                }
            }
            // one player for every run (the dev default is a random name, a new UUID each launch: every run left its own
            // saved selection and player data behind)
            programArg("--username")
            programArg("BuildPaliTest")
            programArg("--quickPlaySingleplayer")
            programArg("새로운 세계")
        }
     }
}


// ====== owo-lib 패치 ======
// Korean 문자 경로 문제를 피하기 위해 Gradle user home에 저장
val patchedOwoLibOutputFile = File(gradle.gradleUserHomeDir, "caches/buildpali-patched/owo-lib-patched.jar")
run {
    if (!patchedOwoLibOutputFile.exists()) {
        // modCompileOnly는 이미 wispforest 저장소를 사용하므로 여기서 owo-lib를 찾음
        // 또는 Gradle 캐시에서 직접 찾기
        val owoLibJar = File(gradle.gradleUserHomeDir, "caches/modules-2/files-2.1/io.wispforest/owo-lib/0.12.15.4+1.21")
            .walkTopDown().maxDepth(3)
            .firstOrNull { it.name.endsWith(".jar") && !it.name.contains("sources") }
        try {
            val originalJar = owoLibJar
            if (originalJar != null) {
                patchedOwoLibOutputFile.parentFile.mkdirs()
                val zipIn = ZipInputStream(FileInputStream(originalJar))
                val zipOut = ZipOutputStream(FileOutputStream(patchedOwoLibOutputFile))
                try {
                    var entry = zipIn.nextEntry
                    var endecJiJBytes: ByteArray? = null
                    while (entry != null) {
                        val bytes = zipIn.readBytes()
                        val newEntry = ZipEntry(entry.name)
                        zipOut.putNextEntry(newEntry)
                        if (entry.name == "owo.mixins.json") {
                            val original = String(bytes, Charsets.UTF_8)
                            var patched = original
                            for (mixin in listOf(
                                "DataResultMixin\$DataResultErrorMixin",
                                "DataResultMixin",
                                "NbtCompoundMixin",
                                "ClientConfigurationNetworkHandlerMixin",
                                "ClientConnectionMixin",
                                "ServerCommonNetworkHandlerAccessor",
                                "recipe_remainders.CraftingResultSlotMixin",
                                "recipe_remainders.RecipeManagerMixin"
                            )) {
                                patched = patched.replace(",\n    \"$mixin\"", "").replace("\"$mixin\",\n    ", "").replace("\"$mixin\"", "")
                            }
                            zipOut.write(patched.toByteArray(Charsets.UTF_8))
                            logger.lifecycle("[gui] owo-lib patched")
                        } else {
                            // endec JiJ는 인라인하지 않음 (FabricLoaderImpl classloader 오류 방지)
                            zipOut.write(bytes)
                        }
                        zipOut.closeEntry()
                        entry = zipIn.nextEntry
                    }
                    if (endecJiJBytes != null) {
                        val endecZipIn = ZipInputStream(ByteArrayInputStream(endecJiJBytes))
                        var endecEntry = endecZipIn.nextEntry
                        while (endecEntry != null) {
                            if (endecEntry.name.endsWith(".class") && !endecEntry.isDirectory) {
                                try { zipOut.putNextEntry(ZipEntry(endecEntry.name)); zipOut.write(endecZipIn.readBytes()); zipOut.closeEntry() } catch (e: Exception) { }
                            }
                            endecEntry = endecZipIn.nextEntry
                        }
                        endecZipIn.close()
                    }
                } finally { zipIn.close(); zipOut.finish(); zipOut.close() }
            }
        } catch (e: Exception) { logger.warn("[gui] patch failed: ${e.message}") }
    }
}

repositories {
    mavenCentral()
    maven("https://maven.fabricmc.net/")
    maven("https://maven.wispforest.io")
}

dependencies {
    // 1. 내부 모듈 의존성
    implementation(project(":api")) {
        exclude(group = "net.fabricmc")
        exclude(group = "org.spongepowered")
    }
    implementation(project(":core:logic")) {
        exclude(group = "net.fabricmc")
        exclude(group = "org.spongepowered")
    }
    include(project(":gui:common"))   // nested in the release jar; api and core's logic come with core
    // the 3D I/O module in dev runs (its .schem, .schematic and .litematic formats): its logic here, its jar in mods by
    // prepareModsFolder. -PnoIo3d runs core alone, as a server without the module would.
    if (!project.hasProperty("noIo3d")) {
        runtimeOnly(project(":3dio:logic")) {
            exclude(group = "net.fabricmc")
            exclude(group = "org.spongepowered")
        }
    }
    implementation(project(":gui:common")) {
        exclude(group = "net.fabricmc")
        exclude(group = "org.spongepowered")
    }

    // 2. Core mod jar (dev 환경 compileOnly)
    val coreBuildDir = rootProject.projectDir.resolve("core/mod-fabric-1_21_1/build/libs")
    val jarName = "buildpali-core-fabric-1_21_1-${project.version}"
    val coreDevJar = coreBuildDir.resolve("$jarName-dev.jar")

    if (coreDevJar.exists()) {
        compileOnly(files(coreDevJar))
    }
    // Do not add core remapped jar into modLocalRuntime; it can trigger remapJar metadata rewrite failures.

    // 3. Fabric + Minecraft
    minecraft("com.mojang:minecraft:$mcVersion")
    // yarn, with BakedQuad.getColorIndex() (method_3359) named getTintIndex: Sodium adds its own getColorIndex() to
    // BakedQuad (same value), and under the yarn name its mixin met a method already there and refused to load, so the
    // dev runs could not have Sodium. Only the dev names change; the release jars are remapped to intermediary.
    mappings(loom.layered {
        mappings("net.fabricmc:yarn:$yarnMappings:v2")
        mappings(rootProject.file("sodium-dev-mappings.tiny"))
    })
    // Use Loom-standard loader wiring to avoid app classloader conflicts.
    modImplementation("net.fabricmc:fabric-loader:$loaderVersion")
    // Fabric API
    modImplementation("net.fabricmc.fabric-api:fabric-api:$fabricApiVersion")
    // the harness answers permission checks through it (core bundles it; the game has it at run time)
    modCompileOnly("me.lucko:fabric-permissions-api:0.3.1")
    // and in dev runs: the core jar copied there is the dev one, without the jars a release nests
    modLocalRuntime("me.lucko:fabric-permissions-api:0.3.1")
    // External GUI framework (non-vanilla): Owo UI
    // 컴파일용: modCompileOnlyApi는 main+client 양쪽 source set에 compile classpath 노출
    // 런타임용: 패치된 버전을 prepareModsFolder에서 mods 폴더로 복사
    modCompileOnlyApi("io.wispforest:owo-lib:0.12.15.4+1.21") {
        exclude(group = "net.fabricmc.fabric-api")
    }

    // Dev runtime-only UI helper (not bundled into mod jars)
    // modmenu는 mods 폴더 방식으로 로드 (modLocalRuntime 대신 FabricLoaderImpl classloader 충돌 방지)

    // Rely on Loom/Fabric Loader for ASM runtime wiring.

    // 4. 기타 라이브러리
    implementation("com.google.code.gson:gson:2.10.1")
    implementation("org.slf4j:slf4j-api:1.7.36")
    compileOnly("com.mojang:brigadier:${rootProject.property("brigadier_version")}")
    testImplementation("com.mojang:brigadier:${rootProject.property("brigadier_version")}")
    testImplementation("org.junit.jupiter:junit-jupiter-api:${rootProject.property("junit_version")}")
    testRuntimeOnly("org.junit.jupiter:junit-jupiter-engine:${rootProject.property("junit_version")}")
}

tasks.test {
    useJUnitPlatform()
    // Expose remapped client compile-only deps (e.g. owo-lib) to headless JUnit tests such as EditorStyleTest
    classpath += sourceSets.getByName("client").compileClasspath
}

tasks.withType<JavaCompile>().configureEach {
    options.encoding = "UTF-8"
    options.compilerArgs.add("-Xlint:-processing")
    if (javaVersion >= 10 || JavaVersion.current().isJava10Compatible) {
        options.release.set(javaVersion)
    }
}

java {
    val javaVer = JavaVersion.toVersion(javaVersion)
    if (JavaVersion.current() < javaVer) {
        toolchain.languageVersion.set(JavaLanguageVersion.of(javaVersion))
    }
    withSourcesJar()
}

tasks.processResources {
    val props = mapOf(
        "version" to project.version,
        "minecraft_version" to mcVersion,
        "loader_version" to loaderVersion
    )
    inputs.properties(props)
    filteringCharset = "UTF-8"
    filesMatching("fabric.mod.json") {
        expand(props)
    }
}

tasks.withType<Jar> {
    duplicatesStrategy = DuplicatesStrategy.EXCLUDE
}

// Prevent bundling Fabric/Mixin impl classes into the mod jar to avoid classloader duplication
tasks.named<Jar>("jar") {
    exclude(
        "org/spongepowered/**",
        "org/spongepowered/asm/**",
        "net/fabricmc/loader/**",
        "org/objectweb/asm/**",
        "com/llamalad7/mixinextras/**"
    )
}

tasks.register("prepareModsFolder") {
    dependsOn(":core:mod-fabric-1_21_1:build")
    if (!project.hasProperty("noIo3d")) dependsOn(":3dio:mod-fabric-1_21_1:build")

    doLast {
        val modsDir = rootProject.file("../.gradle/mc-run/mods")
        modsDir.mkdirs()

        // 기존 mods 폴더에서 buildpali-* jar 제거 (다른 버전의 jar 충돌 방지)
        modsDir.listFiles()
            ?.filter { it.isFile && it.name.startsWith("buildpali-") }
            ?.forEach { it.delete() }

        fun latestJarIn(dir: File): File? {
            if (!dir.exists()) return null
            return dir.listFiles()
                ?.filter { f ->
                    f.isFile && f.name.endsWith(".jar") &&
                        !f.name.endsWith("-sources.jar") &&
                        !f.name.endsWith("-javadoc.jar") &&
                        f.length() > 4096   // build/libs 는 261 바이트 스텁 jar 를 남김 — 걸러낸다
                }
                ?.maxByOrNull { it.lastModified() }
        }

        // 개발 실행에는 dev(yarn) 네임스페이스 jar 가 필요하다. build/libs 는 스텁이므로 devlibs 우선.
        val coreJar = latestJarIn(rootProject.file("core/mod-fabric-1_21_1/build/devlibs"))
            ?: latestJarIn(rootProject.file("core/mod-fabric-1_21_1/build/libs"))

        if (coreJar?.exists() == true) {
            coreJar.copyTo(modsDir.resolve("buildpali-core.jar"), overwrite = true)
            println("[gui] Copied ${coreJar.name} -> buildpali-core.jar")
        } else {
            println("[gui] WARN: buildpali-core.jar not found for gui individual run")
        }

        if (!project.hasProperty("noIo3d")) {
            val ioJar = latestJarIn(rootProject.file("3dio/mod-fabric-1_21_1/build/devlibs"))
            if (ioJar?.exists() == true) {
                ioJar.copyTo(modsDir.resolve("buildpali-3dio.jar"), overwrite = true)
                println("[gui] Copied ${ioJar.name} -> buildpali-3dio.jar")
            } else {
                println("[gui] WARN: buildpali-3dio.jar not found (blueprint formats beyond .nbt missing)")
            }
        }

        val modMenuJar = configurations.detachedConfiguration(
            dependencies.create("com.terraformersmc:modmenu:${rootProject.property("modmenu_1_21_1_version")}")
        ).apply { isTransitive = false }.singleFile
        if (modMenuJar.exists()) {
            modMenuJar.copyTo(modsDir.resolve(modMenuJar.name), overwrite = true)
            println("[gui] Copied modmenu")
        }

        // 패치된 owo-lib (DataResultMixin/NbtCompoundMixin 제거)를 mods 폴더에 복사
        // modImplementation(files(...))은 FabricLoaderImpl classloader 오류 유발하므로 mods 폴더 방식 사용
        if (patchedOwoLibOutputFile.exists()) {
            patchedOwoLibOutputFile.copyTo(modsDir.resolve("owo-lib-patched.jar"), overwrite = true)
            println("[gui] Copied patched owo-lib -> owo-lib-patched.jar")
        } else {
            println("[gui] WARN: Patched owo-lib not found, run will fail with DataResultMixin")
        }

        // endec를 mods 폴더에 직접 복사 (MapCarrier 클래스 제공)
        // owo-lib의 JiJ endec 추출이 Korean 경로 문제로 실패할 수 있으므로 직접 제공
        // 현재 미사용 — 필요 시 아래 주석 해제
        /*
        val endecRepoDir = File(gradle.gradleUserHomeDir, "caches/modules-2/files-2.1/io.wispforest/endec")
        val endecJar = if (endecRepoDir.exists()) {
            endecRepoDir.walkTopDown().maxDepth(4)
                .firstOrNull { f -> f.isFile && f.name.startsWith("endec-") && f.name.endsWith(".jar") && !f.name.contains("sources") }
        } else null
        if (endecJar != null) {
            endecJar.copyTo(modsDir.resolve(endecJar.name), overwrite = true)
            println("[gui] Copied ${endecJar.name}")
        } else {
            println("[gui] WARN: endec jar not found in Gradle cache")
        }
        */

        fun copyIfPresent(source: File, destName: String = source.name) {
            if (source.exists()) {
                source.copyTo(modsDir.resolve(destName), overwrite = true)
                println("[gui] Copied $destName")
            }
        }

        // External dev-run dependencies from libs/
        copyIfPresent(projectDir.resolve("libs/axiom-fabric-1.21.1.jar"))
        copyIfPresent(rootProject.file("libs/worldedit-mod-7.3.8.jar"))
        copyIfPresent(rootProject.file("libs/sodium-fabric-0.8.13+mc1.21.1.jar"))

        // ScalableLux - a light engine many players run (the game's copies all its light data per light batch: tens of
        // GB while chunks load at long view distances). Dev runs and the harness run with it, so BuildPali's light work
        // (bulk light checks, deferred lighting, the light-settled checks) is tested on it; -PnoScalableLux runs the
        // game's own engine. Kept out of git in libs/.
        // -Pmoonrise runs Moonrise instead (its own chunk system and light engine; the two light engines do not go
        // together).
        modsDir.listFiles { f -> f.name.startsWith("ScalableLux-") || f.name.startsWith("Moonrise-") }?.forEach { it.delete() }
        fun libJar(prefix: String) = rootProject.file("libs").listFiles { f -> f.name.startsWith(prefix) && f.name.endsWith(".jar") }
            ?.maxByOrNull { it.name }
        val engineLib = if (project.hasProperty("moonrise")) libJar("Moonrise-")
            else if (project.hasProperty("noScalableLux")) null else libJar("ScalableLux-")
        if (engineLib != null) {
            engineLib.copyTo(modsDir.resolve(engineLib.name), overwrite = true)
            println("[gui] Copied ${engineLib.name}")
        }

        // -Plitematica: Litematica and its MaLiLib, so the harness can have Litematica itself write a .litematic and
        // check BuildPali reads it (schem.reads_real_litematic). Kept out of git in libs/.
        modsDir.listFiles { f -> f.name.startsWith("litematica-") || f.name.startsWith("malilib-") }?.forEach { it.delete() }
        if (project.hasProperty("litematica")) {
            for (prefix in listOf("litematica-", "malilib-")) {
                val lib = libJar(prefix)
                if (lib != null) {
                    lib.copyTo(modsDir.resolve(lib.name), overwrite = true)
                    println("[gui] Copied ${lib.name}")
                } else {
                    println("[gui] WARN: ${prefix}*.jar not in libs/ (-Plitematica)")
                }
            }
        }
    }
}

// prepareModsFolder는 cleanSharedMods 이후에 실행되어야 함
tasks.named("prepareModsFolder") {
    mustRunAfter(rootProject.tasks.named("cleanSharedMods"))
}

tasks.withType<JavaExec>().configureEach {
    val isRunTask = name == "runClient" || name == "runServer" ||
        "devlaunchinjector" in name.lowercase()
    if (isRunTask) {
        jvmArgs("-Dfile.encoding=UTF-8")
        javaLauncher.set(
            javaToolchains.launcherFor {
                languageVersion.set(JavaLanguageVersion.of(rootProject.property("mc_1_21_1_java").toString()))
            }
        )
        dependsOn(rootProject.tasks.named("cleanSharedMods"))
        dependsOn("prepareModsFolder")
        dependsOn("generateDLIConfig")
        dependsOn("generateRemapClasspath")
    }
}
// dev 환경에서 DataResultMixin/NbtCompoundMixin이 MixinExtras ClassCastException으로 인해 오류 발생.
// 해당 mixin들을 owo.mixins.json에서 제거한 패치 jar를 생성하여 적용.
// Loom의 설정 단계에서 modImplementation이 처리되기 전, 파일을 미리 생성해야 함.
