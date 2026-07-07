// Root build.gradle.kts

plugins {
    base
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

        if (isJava8Module) {
            logger.lifecycle("Skipping global Java 21 toolchain for project ${project.path} (module targets Java 8 for cross-version MC compatibility)")
        } else {
            extensions.configure(JavaPluginExtension::class.java) {
                toolchain.languageVersion.set(JavaLanguageVersion.of(21))
            }

            // Default Test launcher for Java projects -> 21
            tasks.withType(Test::class.java).configureEach {
                val toolchainService = extensions.findByType(JavaToolchainService::class.java)
                if (toolchainService != null) {
                    javaLauncher.set(
                        toolchainService.launcherFor {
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

            // Terrain Noise library — only add to non-terrain logic modules
            // (terrain:logic must not depend on itself)
            if (project.path != ":terrain:logic") {
                add("implementation", project(":terrain:logic"))
            }
        }

        // Override java toolchain for logic modules to Java 8
        plugins.withType(JavaPlugin::class.java) {
            extensions.configure(JavaPluginExtension::class.java) {
                toolchain.languageVersion.set(JavaLanguageVersion.of(8))
            }

            // Tests for logic modules should run under Java 8 launcher
            tasks.withType(Test::class.java).configureEach {
                val toolchainService = extensions.findByType(JavaToolchainService::class.java)
                if (toolchainService != null) {
                    javaLauncher.set(
                        toolchainService.launcherFor {
                            languageVersion.set(JavaLanguageVersion.of(8))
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

val allFabricModules: List<String> = rootProject.subprojects
    .map { it.path }
    .filter { it.endsWith(":mod-fabric-1_21_1") }
    .sorted()
    .also { if (it.isEmpty()) throw GradleException("No Fabric modules found (*:mod-fabric-1_21_1)") }

// ─── 공유 mods 폴더 초기화 (단독 실행/all-mods 실행 공통) ───────────────────
// Solo run: cleanSharedMods만 실행 → mods 폴더 비어있음
// All-mods run: cleanSharedMods → prepareAllMods* (jar 복사) → launcher:run
tasks.register("cleanSharedMods") {
    group = "application"
    description = "Clears all BuildPali/owo-lib jars from the shared mods folder"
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

            // gui needs patched owo-lib (DataResultMixin/NbtCompoundMixin removed)
            val patchedOwoLib = File(gradle.gradleUserHomeDir, "caches/buildpali-patched/owo-lib-patched.jar")
            if (patchedOwoLib.exists()) {
                patchedOwoLib.copyTo(modsDir.resolve("owo-lib-patched.jar"), overwrite = true)
                println("  Copied owo-lib-patched.jar")
            } else {
                println("  [WARN] Patched owo-lib not found — run gui:runClient once first to generate it.")
            }

            val endecJar = File(gradle.gradleUserHomeDir, "caches/modules-2/files-2.1/io.wispforest/endec")
                .takeIf { it.exists() }
                ?.walkTopDown()?.maxDepth(4)
                ?.firstOrNull { f -> f.isFile && f.name.startsWith("endec-") && f.name.endsWith(".jar") && !f.name.contains("sources") }
            endecJar?.copyTo(modsDir.resolve(endecJar.name), overwrite = true)
                ?.also { println("  Copied ${endecJar.name}") }
                ?: println("  [WARN] endec jar not found in Gradle cache")

            File(gradle.gradleUserHomeDir, "caches/modules-2/files-2.1/com.terraformersmc/modmenu")
                .takeIf { it.exists() }
                ?.walkTopDown()?.maxDepth(5)
                ?.firstOrNull { f ->
                    f.isFile && f.name.startsWith("modmenu-") &&
                        f.name.endsWith(".jar") && !f.name.endsWith("-sources.jar")
                }
                ?.also { it.copyTo(modsDir.resolve(it.name), overwrite = true); println("  Copied ${it.name}") }
                ?: println("  [WARN] modmenu jar not found in Gradle cache")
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
// allModsClient (Loom run config)용: Loom이 buildpali 모듈을 직접 관리하므로
// 외부 모드(owo-lib-patched, modmenu, endec)만 mods 폴더에 준비.
tasks.register("prepareExternalModsForClient") {
    group = "application"
    description = "Copies only external mods (owo-lib, modmenu, endec) to shared mods folder"
    dependsOn("cleanSharedMods")

    doLast {
        val modsDir = rootProject.file("../.gradle/mc-run/mods")
        modsDir.mkdirs()

        val patchedOwoLib = File(gradle.gradleUserHomeDir, "caches/buildpali-patched/owo-lib-patched.jar")
        if (patchedOwoLib.exists()) {
            patchedOwoLib.copyTo(modsDir.resolve("owo-lib-patched.jar"), overwrite = true)
            println("  Copied owo-lib-patched.jar")
        } else {
            println("  [WARN] Patched owo-lib not found — run gui:runClient once first")
        }

        val endecJar = File(gradle.gradleUserHomeDir, "caches/modules-2/files-2.1/io.wispforest/endec")
            .takeIf { it.exists() }
            ?.walkTopDown()?.maxDepth(4)
            ?.firstOrNull { f -> f.isFile && f.name.startsWith("endec-") && f.name.endsWith(".jar") && !f.name.contains("sources") }
        endecJar?.copyTo(modsDir.resolve(endecJar.name), overwrite = true)
            ?.also { println("  Copied ${endecJar.name}") }
            ?: println("  [WARN] endec jar not found in Gradle cache")

        File(gradle.gradleUserHomeDir, "caches/modules-2/files-2.1/com.terraformersmc/modmenu")
            .takeIf { it.exists() }
            ?.walkTopDown()?.maxDepth(5)
            ?.firstOrNull { f -> f.isFile && f.name.startsWith("modmenu-") && f.name.endsWith(".jar") && !f.name.endsWith("-sources.jar") }
            ?.also { it.copyTo(modsDir.resolve(it.name), overwrite = true); println("  Copied ${it.name}") }
            ?: println("  [WARN] modmenu jar not found in Gradle cache")
    }
}

// ─── runAllModsClient ─────────────────────────────────────────────────────────
// Loom이 allModsClient run config에서 runAllModsClient 태스크를 자동 생성함.
// 다른 buildpali 모듈은 Loom source set으로 관리 → classloader 충돌 없음.
// 외부 모드(owo-lib-patched 등)만 mods 폴더에 준비.
project(":core:mod-fabric-1_21_1").tasks.matching { it.name == "runAllModsClient" }.configureEach {
    dependsOn(tasks.named("prepareExternalModsForClient"))   // root 태스크 참조
    // 다른 모듈들이 컴파일돼야 Loom source set이 정상 로드됨
    listOf(":3dio", ":ai", ":terrain", ":gui").forEach { mod ->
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
