// Root build.gradle.kts

plugins {
    base
    jacoco
    // Loom on the root classloader: mod-fabric modules pull other projects' source sets into their mods (Loom 1.19 applies its companion plugin there)
    id("fabric-loom") apply false
    id("com.modrinth.minotaur") version "2.10.0"
    id("org.openrewrite.rewrite") version "6.26.0" apply false
}

// Fix for Windows ReadOnly directory issue during clean task
tasks.register("fixBuildReadOnly") {
    doFirst {
        if (!System.getProperty("os.name").lowercase().contains("win")) return@doFirst
        rootProject.allprojects.mapNotNull { it.layout.buildDirectory.asFile.orNull }
            .filter { it.exists() }
            .forEach { buildDir ->
                buildDir.walkBottomUp().forEach { f ->
                    if (!f.canWrite()) f.setWritable(true)
                }
            }
    }
}

// Hook into all clean tasks to ensure ReadOnly is cleared first
allprojects {
    tasks.withType(Delete::class.java).configureEach {
        if (name == "clean") {
            dependsOn(rootProject.tasks.named("fixBuildReadOnly"))
        }
    }
}

allprojects {
    // SSOT values from root gradle.properties
    group = findProperty("project_group")?.toString() ?: "dev.buildpali"
    version = findProperty("project_version")?.toString() ?: "0.1.0-SNAPSHOT"

    repositories {
        // Enable only when explicitly requested:
        //   ./gradlew build -PuseMavenLocal=true
        if (providers.gradleProperty("useMavenLocal").orNull == "true") {
            mavenLocal()
        }

        mavenCentral()
        maven("https://libraries.minecraft.net/") // For Brigadier
        maven("https://maven.fabricmc.net/")      // FabricMC Maven
        maven("https://maven.terraformersmc.com/releases/") // ModMenu
        maven("https://jitpack.io")               // JitPack
    }
}

subprojects {
    // Exclude mixinextras-fabric from runtimeClasspath to avoid ClassCastException with IMixinConfigPlugin (loaded by two classloaders)
    configurations.configureEach {
        if (name == "runtimeClasspath") {
            exclude(group = "io.github.llamalad7", module = "mixinextras-fabric")
        }
        // CVE-2025-12183 + CVE-2025-66566: lz4-java <= 1.8.1 OOB memory + info leak → patched fork
        // CVE-2026-106449/106450/106451/106452/106453: DoS (heap/CPU/stack exhaustion) + native lib
        // extraction race (HIGH) in at.yawk.lz4 <= 1.11.3 → patched in 1.11.4
        resolutionStrategy.dependencySubstitution {
            substitute(module("org.lz4:lz4-java"))
                .using(module("at.yawk.lz4:lz4-java:1.11.4"))
                .because("CVE-2025-12183 + CVE-2025-66566 + CVE-2026-106449/106450/106451/106452/106453: security fixes in at.yawk.lz4 >= 1.11.4")
        }
        // CVE-2025-67030: plexus-utils Directory Traversal vulnerability in extractFile method → force patched version >= 3.6.1
        // CVE-2026-42583 + CVE-2026-44249: Netty resource exhaustion + IPv6 bypass
        // CVE-2026-75595 (CRITICAL): SNI routing bypass via fragmented TLS ClientHello → mTLS bypass
        // CVE-2026-75596 (MEDIUM): Quadratic CPU amplification in SniHandler/SslClientHelloHandler
        // → force latest secure release 4.1.137.Final
        resolutionStrategy.eachDependency {
            if (requested.group == "org.codehaus.plexus" && requested.name == "plexus-utils") {
                useVersion("3.6.1")
                because("CVE-2025-67030: Directory Traversal vulnerability in extractFile method patched in 3.6.1")
            }
            if (requested.group == "io.netty" && requested.version?.startsWith("4.1.") == true) {
                useVersion("4.1.137.Final")
                because("CVE-2026-75595 (CRITICAL) + CVE-2026-75596 (MEDIUM): SNI bypass and quadratic CPU DoS fixed in 4.1.137.Final")
            }
        }
    }


    // Only treat the core logic project as the protected logic module.
    // NOTE: `:api` must not be considered a logic module here to avoid circular dependencies.
    // ALL *:logic modules are protected — they must remain pure Java (no MC/Fabric).
    val isLogicModule = project.path.endsWith(":logic") && project.path != ":api"

    // Apply toolchains + common Java task config to any project that applies Java plugin
    plugins.withType(JavaPlugin::class.java) {
        // Default toolchain: Java 21.
        // :api 및 *:logic 모듈은 Java 8 호환을 위해 각 모듈에서 직접 선언하므로 전역 설정을 건너뜁니다.
        val isJava8Module = project.path == ":api" || project.path.endsWith(":logic")

        // UTF-8 인코딩은 모든 모듈에 적용 (Windows CP949 환경 대응)
        tasks.withType(JavaCompile::class.java).configureEach {
            options.encoding = "UTF-8"
        }

        // Gradle 9 no longer puts the JUnit Platform launcher on the test runtime itself: every module gets it here,
        // its version from the JUnit BOM of junit_version (gradle.properties)
        dependencies {
            "testRuntimeOnly"(platform("org.junit:junit-bom:${rootProject.property("junit_version")}"))
            "testRuntimeOnly"("org.junit.platform:junit-platform-launcher")
        }

        // JaCoCo coverage per Java module
        apply(plugin = "jacoco")
        tasks.withType(org.gradle.testing.jacoco.tasks.JacocoReport::class.java).configureEach {
            dependsOn(tasks.matching { it.name == "test" })
            reports {
                xml.required.set(true)
                html.required.set(true)
            }
        }

        // OpenRewrite: 컴파일러 AST 기반 안전한 FQDN 자동 축약 및 정적 분석
        apply(plugin = "org.openrewrite.rewrite")
        dependencies {
            add("rewrite", "org.openrewrite.recipe:rewrite-static-analysis:1.16.0")
        }
        extensions.configure(org.openrewrite.gradle.RewriteExtension::class.java) {
            activeRecipe("org.openrewrite.java.ShortenFullyQualifiedTypeReferences")
            exclusion("**/build/**")
            exclusion("**/.gradle/**")
        }

        val winNonAsciiPath = System.getProperty("os.name").lowercase().contains("win") &&
            rootDir.absolutePath.any { it.code > 127 }
        val java8ModuleTestJvmVersion = if (winNonAsciiPath) 21 else 8
        val projectToolchainService = project.extensions.findByType(JavaToolchainService::class.java)

        if (isJava8Module) {
            logger.lifecycle("Skipping global Java 21 toolchain for project ${project.path} (module targets Java 8 for cross-version MC compatibility)")
            tasks.withType(Test::class.java).configureEach {
                if (projectToolchainService != null) {
                    javaLauncher.set(
                        projectToolchainService.launcherFor {
                            languageVersion.set(JavaLanguageVersion.of(java8ModuleTestJvmVersion))
                        }
                    )
                }
                systemProperty("file.encoding", "UTF-8")
            }
        } else {
            extensions.configure(JavaPluginExtension::class.java) {
                toolchain.languageVersion.set(JavaLanguageVersion.of(21))
            }

            // Default Test launcher for Java projects -> 21
            tasks.withType(Test::class.java).configureEach {
                if (projectToolchainService != null) {
                    javaLauncher.set(
                        projectToolchainService.launcherFor {
                            languageVersion.set(JavaLanguageVersion.of(21))
                        }
                    )
                } else {
                    logger.debug("JavaToolchainService not available in project ${project.path}; skipping javaLauncher set for default 21")
                }
                systemProperty("file.encoding", "UTF-8")
            }

            // Enable verbose linting for Java compilation to surface all warnings
            tasks.withType(JavaCompile::class.java).configureEach {
                options.compilerArgs.addAll(listOf("-Xlint:all"))
            }
        }
    }

    if (isLogicModule) {
        apply(from = rootProject.file("gradle/conventions/logic-guard.gradle.kts"))

        dependencies {
            add("implementation", "it.unimi.dsi:fastutil:${rootProject.property("fastutil_version")}")
            add("implementation", "org.jctools:jctools-core:${rootProject.property("jctools_version")}")

            // Brigadier only in logic
            add("implementation", "com.mojang:brigadier:${rootProject.property("brigadier_version")}")
        }

        // Override java toolchain for logic modules to Java 8
        plugins.withType(JavaPlugin::class.java) {
            extensions.configure(JavaPluginExtension::class.java) {
                toolchain.languageVersion.set(JavaLanguageVersion.of(8))
            }

            // Tests for logic modules run under Java 8 on ASCII/Linux paths and Java 21 on Windows non-ASCII paths (JDK 8 -javaagent limitation)
            val logicTestJvmVersion = if (System.getProperty("os.name").lowercase().contains("win") &&
                rootDir.absolutePath.any { it.code > 127 }) 21 else 8
            val logicToolchainService = project.extensions.findByType(JavaToolchainService::class.java)
            tasks.withType(Test::class.java).configureEach {
                if (logicToolchainService != null) {
                    javaLauncher.set(
                        logicToolchainService.launcherFor {
                            languageVersion.set(JavaLanguageVersion.of(logicTestJvmVersion))
                        }
                    )
                } else {
                    logger.debug("JavaToolchainService not available in project ${project.path}; skipping javaLauncher set for logic module")
                }
                systemProperty("file.encoding", "UTF-8")
            }
        }
    }
}

// Debug task: show toolchain settings per subproject
tasks.register("showToolchains") {
    group = "help"
    description = "Prints Java toolchain language versions for all subprojects"
    doLast {
        println("=== Toolchain report ===")
        rootProject.subprojects.forEach { subproject ->
            println("Project: ${subproject.path}")
            val ext = subproject.extensions.findByType(JavaPluginExtension::class.java)
            if (ext != null) {
                val lv = try {
                    ext.toolchain.languageVersion.get().asInt()
                } catch (_: IllegalStateException) {
                    null
                } catch (_: NoSuchElementException) {
                    null
                }
                println("  Java plugin: present -> toolchain languageVersion = ${lv ?: "(not resolved)"}")
            } else {
                println("  Java plugin: not applied")
            }
        }
        println("=== End ===")
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Aggregate Fabric dev-run helpers
// ─────────────────────────────────────────────────────────────────────────────

// The modules' order wherever several are listed, built, copied or run together. Subproject scripts read it as
// rootProject.extra["moduleOrder"].
val moduleOrder = listOf("api", "core", "gui", "terrain", "3dio", "ai")
extra["moduleOrder"] = moduleOrder

/** A project path's place in [moduleOrder] (":gui:mod-fabric-1_21_1" → 2); unknown modules go last. */
fun moduleRank(path: String): Int =
    moduleOrder.indexOf(path.removePrefix(":").substringBefore(":")).let { if (it < 0) moduleOrder.size else it }

/** The mod modules besides core, in order, as ":gui", ":terrain"... */
val otherMods: List<String> = moduleOrder.filter { it != "api" && it != "core" }.map { ":$it" }

val allFabricModules: List<String> = rootProject.subprojects
    .map { it.path }
    .filter { it.endsWith(":mod-fabric-1_21_1") }
    .sortedWith(compareBy({ moduleRank(it) }, { it }))
    .also { if (it.isEmpty()) throw GradleException("No Fabric modules found (*:mod-fabric-1_21_1)") }

// ─── 공유 mods 폴더 초기화 (단독 실행/all-mods 실행 공통) ───────────────────
// Mod Menu for the dev runs' mods folder, resolved through Gradle (downloaded when missing). Searching the Gradle
// cache for the jar found nothing when Gradle had never downloaded that version, and Mod Menu silently stayed out.
fun modMenuJar(): File = configurations.detachedConfiguration(
    dependencies.create("com.terraformersmc:modmenu:${property("modmenu_1_21_1_version")}")
).apply { isTransitive = false }.singleFile

// Solo run: cleanSharedMods만 실행 → mods 폴더 비어있음
// All-mods run: cleanSharedMods → prepareAllMods* (jar 복사) → launcher:run
// Agents launch the dev client unattended: every launch starts with the game's master volume at 0 (AGENTS.md).
tasks.register("muteClientSound") {
    group = "application"
    description = "Sets the shared dev client's master volume to 0 in options.txt before a launch"
    doLast {
        val options = rootProject.file("../.gradle/mc-run/options.txt")
        val key = "soundCategory_master:"
        val lines = if (options.exists()) options.readLines().filterNot { it.startsWith(key) } else emptyList()
        options.parentFile.mkdirs()
        options.writeText((lines + (key + "0.0")).joinToString("\n", postfix = "\n"))
    }
}

// Every launch of the shared run folder picks its light engine here, whichever module starts it: a run that did not
// clear the folder kept the engine the run before it had left.
tasks.register("prepareEngineMods") {
    group = "application"
    description = "Puts the chosen light engine (and Litematica, when asked for) into the shared mods folder"
    doLast {
        val modsDir = rootProject.file("../.gradle/mc-run/mods")
        modsDir.mkdirs()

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
            println("[mods] Copied ${engineLib.name}")
        }

        // -Plitematica: Litematica and its MaLiLib, so the harness can have Litematica itself write a .litematic and
        // check BuildPali reads it (schem.reads_real_litematic). Kept out of git in libs/.
        modsDir.listFiles { f -> f.name.startsWith("litematica-") || f.name.startsWith("malilib-") }?.forEach { it.delete() }
        if (project.hasProperty("litematica")) {
            for (prefix in listOf("litematica-", "malilib-")) {
                val lib = libJar(prefix)
                if (lib != null) {
                    lib.copyTo(modsDir.resolve(lib.name), overwrite = true)
                    println("[mods] Copied ${lib.name}")
                } else {
                    println("[mods] WARN: ${prefix}*.jar not in libs/ (-Plitematica)")
                }
            }
        }
    }
}

tasks.register("cleanSharedMods") {
    group = "application"
    description = "Clears all BuildPali/owo-lib jars from the shared mods folder"
    dependsOn("muteClientSound", "prepareEngineMods")
    doLast {
        val modsDir = rootProject.file("../.gradle/mc-run/mods")
        if (modsDir.exists()) {
            val deleted = modsDir.listFiles()
                ?.filter { f -> f.isFile && (f.name.startsWith("buildpali-") || f.name.startsWith("owo-lib-")) }
                ?.onEach { it.delete() }
                ?.map { it.name }
                ?: emptyList()
            if (deleted.isNotEmpty()) println("  cleanSharedMods: removed $deleted")
        }
    }
}

// Shared helper: copies module jars + external mods to the shared mods folder.
// launcherModule is excluded (it's loaded directly by Loom, not from a jar).
fun registerPrepareModsTask(
    taskName: String,
    taskDesc: String,
    launcherModule: String
): TaskProvider<Task> {
    val modulesToBuild = allFabricModules.filter { it != launcherModule }
    return tasks.register(taskName) {
        group = "application"
        description = taskDesc
        dependsOn(modulesToBuild.map { "$it:build" })
        // cleanSharedMods가 먼저 실행되어 mods 폴더를 비운 후 이 태스크가 jar를 배치함
        dependsOn("cleanSharedMods")

        doLast {
            val modsDir = rootProject.file("../.gradle/mc-run/mods")
            modsDir.mkdirs()

            fun latestJarIn(dir: File): File? = dir.listFiles()
                ?.filter { f ->
                    f.isFile && f.name.endsWith(".jar") &&
                        !f.name.endsWith("-sources.jar") && !f.name.endsWith("-javadoc.jar")
                }
                ?.maxByOrNull { it.lastModified() }

            fun latestModuleJar(modulePath: String): File? {
                val moduleDir = project(modulePath).projectDir
                return latestJarIn(File(moduleDir, "build/libs"))
                    ?: latestJarIn(File(moduleDir, "build/devlibs"))
            }

            println("Preparing mods (launcher=$launcherModule excluded):")
            modulesToBuild.forEach { modulePath ->
                val segments = modulePath.split(':').filter { it.isNotBlank() }
                val moduleKey = segments.dropLast(1).joinToString("-").ifBlank { segments.first() }
                val moduleJar = latestModuleJar(modulePath)
                if (moduleJar?.exists() == true) {
                    val target = modsDir.resolve("buildpali-$moduleKey.jar")
                    moduleJar.copyTo(target, overwrite = true)
                    println("  Copied ${moduleJar.name} -> ${target.name}")
                } else {
                    println("  [WARN] jar not found for $modulePath")
                }
            }
            modMenuJar().let { it.copyTo(modsDir.resolve(it.name), overwrite = true); println("  Copied ${it.name}") }
            val axiomLib = project(":gui:mod-fabric-1_21_1").projectDir.resolve("libs/axiom-fabric-1.21.1.jar")
            if (axiomLib.exists()) {
                axiomLib.copyTo(modsDir.resolve("axiom-fabric-1.21.1.jar"), overwrite = true)
                println("  Copied axiom-fabric-1.21.1.jar")
            }
        }
    }
}

// client/server 모두 core를 launcher로 사용
val prepareAllModsForServer = registerPrepareModsTask(
    "prepareAllModsForServer",
    "Builds all Fabric modules (except core) and copies jars for allMods server run",
    ":core:mod-fabric-1_21_1"
)

// ─── prepareExternalModsForClient ─────────────────────────────────────────────
tasks.register("prepareExternalModsForClient") {
    group = "application"
    description = "Copies external mods (modmenu, axiom, worldedit) to shared mods folder"
    dependsOn("cleanSharedMods")

    doLast {
        val modsDir = rootProject.file("../.gradle/mc-run/mods")
        modsDir.mkdirs()

        modMenuJar().let { it.copyTo(modsDir.resolve(it.name), overwrite = true); println("  Copied ${it.name}") }

        val axiomLib = project(":gui:mod-fabric-1_21_1").projectDir.resolve("libs/axiom-fabric-1.21.1.jar")
        if (axiomLib.exists()) {
            axiomLib.copyTo(modsDir.resolve("axiom-fabric-1.21.1.jar"), overwrite = true)
            println("  Copied axiom-fabric-1.21.1.jar")
        }

        val weLib = rootProject.file("libs/FabricAsyncWorldEdit-1.21.1.jar")
        if (weLib.exists()) {
            weLib.copyTo(modsDir.resolve("FabricAsyncWorldEdit-1.21.1.jar"), overwrite = true)
            println("  Copied FabricAsyncWorldEdit-1.21.1.jar")
        }
    }
}

// ─── runAllModsClient ─────────────────────────────────────────────────────────
// Loom이 allModsClient run config에서 runAllModsClient 태스크를 자동 생성함.
// 다른 buildpali 모듈은 Loom source set으로 관리 → classloader 충돌 없음.
// 외부 모드(owo-lib-patched 등)만 mods 폴더에 준비.
project(":core:mod-fabric-1_21_1").tasks.matching { it.name == "runAllModsClient" }.configureEach {
    dependsOn(tasks.named("prepareExternalModsForClient"))   // root 태스크 참조
    // 다른 모듈들이 컴파일돼야 Loom source set이 정상 로드됨
    otherMods.forEach { mod ->
        dependsOn("$mod:mod-fabric-1_21_1:classes")
        dependsOn("$mod:mod-fabric-1_21_1:clientClasses")
    }
    mustRunAfter(tasks.named("prepareExternalModsForClient"))
}

// ─── runAllModsServer ────────────────────────────────────────────────────────
project(":core:mod-fabric-1_21_1").tasks.matching { it.name == "runServer" }.configureEach {
    mustRunAfter(prepareAllModsForServer)
}

tasks.register("runAllModsServer") {
    group = "application"
    description = "Runs Fabric server with all BuildPali modules (launcher: core:runServer)"
    dependsOn(prepareAllModsForServer)
    dependsOn(":core:mod-fabric-1_21_1:runServer")
}

// Every jar carries the license texts and the bundled-library notices (api's own jar: its MIT license).
subprojects {
    tasks.withType<Jar>().configureEach {
        if (project.path == ":api") {
            from(rootProject.file("api/LICENSE"))
        } else {
            from(rootProject.file("LICENSE"), rootProject.file("COPYING"), rootProject.file("THIRD_PARTY_NOTICES.md"))
        }
    }
}

// Disable ideaSyncTask to prevent Groovy 2 vs Groovy 3/4 class mismatch in IntelliJ Minecraft Development plugin
subprojects {
    tasks.matching { it.name == "ideaSyncTask" }.configureEach {
        enabled = false
    }
}

// Modrinth 업로드 (Minotaur) — 설정만 해 둔다. 아직 미완성이라 올리지 않는다.
// 토큰은 사용자 환경 변수 MODRINTH_TOKEN에서만 읽는다 (파일에 적지 않는다).
// 올릴 때: ./gradlew modrinth  (Modrinth에 프로젝트 "buildpali"가 먼저 있어야 한다)
// 한 버전에 Fabric 모듈 jar 다섯 개: core가 대표 파일, gui·terrain·3dio·ai가 추가 파일(moduleOrder 순서).
// Forge 모듈은 아직 비어 있어 넣지 않는다.
val modrinthFabricModules = otherMods.map { it.removePrefix(":") }

modrinth {
    token.set(System.getenv("MODRINTH_TOKEN"))
    projectId.set("buildpali")
    versionNumber.set(project.version.toString())
    versionName.set("BuildPali ${project.version} (Fabric 1.21.1)")
    versionType.set("alpha")
    gameVersions.set(listOf(providers.gradleProperty("mc_1_21_1_version").get()))
    loaders.set(listOf("fabric"))
    dependencies {
        required.project("fabric-api")
    }
}

gradle.projectsEvaluated {
    val coreJar = project(":core:mod-fabric-1_21_1").tasks.named("remapJar")
    val extraJars = modrinthFabricModules.map { project(":$it:mod-fabric-1_21_1").tasks.named("remapJar") }
    modrinth {
        uploadFile.set(coreJar)
        additionalFiles.set(extraJars)
    }
    tasks.named("modrinth") {
        dependsOn(coreJar)
        extraJars.forEach { dependsOn(it) }
    }
}

// Static checks (doc links, tests JUnit never runs, hard-coded JUnit versions): gradle/conventions/static-audit.gradle.kts
apply(from = rootProject.file("gradle/conventions/static-audit.gradle.kts"))
// Roadmap item numbers: ./gradlew roadmapRenumber after removing or moving an item; staticAudit checks them
apply(from = rootProject.file("gradle/conventions/roadmap-numbers.gradle.kts"))

// Test levels. unitTest: every module's JUnit suite, run without the game. The in-game harness has the levels above
// it (EditorInteractionTestHarness.Level): :gui:mod-fabric-1_21_1:runClient -PeditorTest -PeditorTestLevel=contract,
// integration or e2e (comma-separated; none given runs all three, level by level).
tasks.register("unitTest") {
    group = "verification"
    description = "Runs every module's JUnit tests: the unit level, no game"
    dependsOn(provider {
        rootProject.subprojects.sortedWith(compareBy({ moduleRank(it.path) }, { it.path }))
            .flatMap { listOfNotNull(it.tasks.findByName("test"), it.tasks.findByName("packedTest")) }
    })
}

tasks.register<org.gradle.testing.jacoco.tasks.JacocoReport>("jacocoRootReport") {
    group = "verification"
    description = "Generates aggregate JaCoCo XML and HTML coverage reports across all Java subprojects"
    dependsOn("unitTest")
    dependsOn(provider {
        rootProject.subprojects.mapNotNull { it.tasks.findByName("jacocoTestReport") }
    })
    additionalSourceDirs.from(provider {
        rootProject.subprojects
            .filter { it.plugins.hasPlugin(JavaPlugin::class.java) }
            .flatMap { it.extensions.getByType(org.gradle.api.tasks.SourceSetContainer::class.java).getByName("main").allSource.srcDirs }
    })
    sourceDirectories.from(provider {
        rootProject.subprojects
            .filter { it.plugins.hasPlugin(JavaPlugin::class.java) }
            .flatMap { it.extensions.getByType(org.gradle.api.tasks.SourceSetContainer::class.java).getByName("main").allSource.srcDirs }
    })
    classDirectories.from(provider {
        rootProject.subprojects
            .filter { it.plugins.hasPlugin(JavaPlugin::class.java) }
            .flatMap { sub ->
                sub.extensions.getByType(org.gradle.api.tasks.SourceSetContainer::class.java)
                    .getByName("main").output.classesDirs.files.map { dir ->
                        fileTree(dir) {
                            if (sub.path != ":ai:logic") {
                                exclude("dev/buildpali/ai/logic/**")
                            }
                            if (sub.path != ":core:mod-fabric-1_21_1") {
                                exclude("dev/buildpali/core/platform/fabric/LauncherWrapper*")
                            }
                        }
                    }
            }
    })
    executionData.from(provider {
        fileTree(layout.projectDirectory) {
            include("**/build/jacoco/*.exec")
        }
    })
    reports {
        xml.required.set(true)
        html.required.set(true)
    }
}

// Gradle runs tasks that don't depend on each other in path order (3dio, ai, core...): the test tasks are put in the
// modules' order instead (only an order, no dependency).
gradle.projectsEvaluated {
    rootProject.subprojects.sortedWith(compareBy({ moduleRank(it.path) }, { it.path }))
        .flatMap { listOfNotNull(it.tasks.findByName("test"), it.tasks.findByName("packedTest")) }
        .zipWithNext { before, after -> after.mustRunAfter(before) }
}

// Logging rule: main sources log through SLF4J (the game's log setup, levels by area: -Dbuildpali.log=area:level).
// System.out/err, printStackTrace and java.util.logging bypass it (no level, no source; JUL's FINE never showed).
// LauncherWrapper runs before the game's logging exists and keeps stdout.
tasks.register("checkLogging") {
    group = "verification"
    description = "Fails on System.out/err, printStackTrace or java.util.logging in main sources"
    val roots = rootProject.subprojects.flatMap { p ->
        listOf("src/main/java", "src/client/java").map { p.file(it) }
    }.filter { it.isDirectory }
    inputs.files(roots.map { fileTree(it) { include("**/*.java") } })
    doLast {
        val bad = Regex("""System\.(out|err)\.print|\.printStackTrace\(|java\.util\.logging""")
        val hits = mutableListOf<String>()
        roots.forEach { root ->
            root.walkTopDown().filter { it.isFile && it.name.endsWith(".java") && it.name != "LauncherWrapper.java" }.forEach { f ->
                f.readLines().forEachIndexed { i, line ->
                    val code = line.trim()
                    if (code.startsWith("*") || code.startsWith("//")) return@forEachIndexed
                    if (bad.containsMatchIn(line)) hits += "${f.relativeTo(rootDir)}:${i + 1}: ${code}"
                }
            }
        }
        if (hits.isNotEmpty()) throw GradleException("Log through SLF4J instead (${hits.size}):\n" + hits.joinToString("\n"))
    }
}
tasks.named("check") { dependsOn("checkLogging") }

// UI symbols: characters past the Latin bitmaps (U+0250 on) in the GUI's text come from the game's unicode font,
// 16px glyphs drawn at 8 that lose their strokes at GUI scale 1 (bench.text_lab / bench.symbol_lab). Hangul is
// allowed (the editor keeps it at even scales); other symbols only if bench.symbol_lab found them in the Latin
// bitmaps (bench/latin_font_symbols.txt). Checks the GUI's Java string literals and its en/ko lang values.
tasks.register("checkUiSymbols") {
    group = "verification"
    description = "Fails on unicode-font symbols in the GUI's text (they break at GUI scale 1)"
    val gui = project(":gui:mod-fabric-1_21_1").projectDir
    val javaRoots = listOf("src/main/java", "src/client/java").map { gui.resolve(it) }.filter { it.isDirectory }
    val langs = listOf("en_us", "ko_kr").map { gui.resolve("src/main/resources/assets/buildpali/lang/$it.json") }
    val allowedFile = gui.resolve("src/main/resources/assets/buildpali/bench/latin_font_symbols.txt")
    inputs.files(javaRoots.map { fileTree(it) { include("**/*.java") } }, langs, allowedFile)
    doLast {
        val allowedNonEmojiText = allowedFile.readText(Charsets.UTF_8).trim()
        val allowed = allowedNonEmojiText.codePoints().toArray().toSet()
        // OmniChatManager's regexes match servers' chat formats; LargeNumberFormatter holds an intentional
        // CJK Hanja large-number unit table (STYLE_KR_HANJA); the harness draws glyphs on purpose to measure them.
        val exempt = setOf("OmniChatManager.java", "LargeNumberFormatter.java")
        fun harness(f: File) = f.invariantSeparatorsPath.contains("/client/util/testing/")
        fun hangul(c: Int) = c in 0xAC00..0xD7A3 || c in 0x3130..0x318F || c in 0x1100..0x11FF
        val allowedBmpSymbols = setOf(0x2605, 0x2606, 0x270E)
        fun isEmoji(c: Int): Boolean =
            c in 0x1F000..0x1FAFF ||
            c == 0xFE0F || c == 0x20E3 || c == 0x200D ||
            c in 0x231A..0x231B || c == 0x2328 || c == 0x23CF || c in 0x23E9..0x23FA ||
            c in setOf(0x24C2, 0x2B50, 0x2B55, 0x3030, 0x303D, 0x3297, 0x3299, 0x2139) ||
            (c in 0x2600..0x27BF && c !in allowedBmpSymbols)
        val allowlistEmojis = allowedNonEmojiText.codePoints().toArray().filter { isEmoji(it) }
            .joinToString("") { String(Character.toChars(it)) }
        if (allowlistEmojis.isNotEmpty()) {
            throw GradleException("bench/latin_font_symbols.txt contains disallowed Unicode emojis: $allowlistEmojis")
        }
        fun bad(s: String) = s.codePoints().toArray().filter {
            isEmoji(it) || (it >= 0x250 && !hangul(it) && it !in allowed && it != 0xFEFF)
        }.joinToString("") { String(Character.toChars(it)) }
        val hits = mutableListOf<String>()
        val literal = Regex("\"((?:[^\"\\\\]|\\\\.)*)\"")
        for (root in javaRoots) {
            val files = root.walkTopDown().filter { it.isFile && it.name.endsWith(".java") && it.name !in exempt && !harness(it) }
            for (f in files) {
                for ((i, line) in f.readLines().withIndex()) {
                    val code = line.trim()
                    if (code.startsWith("*") || code.startsWith("//") || code.startsWith("/*")) continue
                    for (m in literal.findAll(line)) {
                        val b = bad(m.groupValues[1])
                        if (b.isNotEmpty()) hits += "${f.relativeTo(rootDir)}:${i + 1}: $b"
                    }
                }
            }
        }
        val entry = Regex("^\\s*\"([^\"]+)\"\\s*:\\s*\"((?:[^\"\\\\]|\\\\.)*)\"")
        for (f in langs) {
            for (line in f.readLines()) {
                val m = entry.find(line) ?: continue
                val b = bad(m.groupValues[2])
                if (b.isNotEmpty()) hits += "${f.name} ${m.groupValues[1]}: $b"
            }
        }
        if (hits.isNotEmpty()) throw GradleException("Unicode-font symbols in GUI text (${hits.size}); use a Latin-font glyph "
            + "(bench/latin_font_symbols.txt) or an icon texture:\n" + hits.joinToString("\n"))
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// FQDN Auto-Shortener & Cleaner Tasks (OpenRewrite LST-based)
// ─────────────────────────────────────────────────────────────────────────────
tasks.register("shortenFqdn") {
    group = "formatting"
    description = "Safely shortens fully-qualified class names to clean imports using compiler LST."
    dependsOn(subprojects.mapNotNull { it.tasks.findByName("rewriteRun") })
}

tasks.register("checkFqdn") {
    group = "verification"
    description = "Checks for redundant fully-qualified class names without modifying files."
    dependsOn(subprojects.mapNotNull { it.tasks.findByName("rewriteDryRun") })
}
tasks.named("check") { dependsOn("checkUiSymbols") }
