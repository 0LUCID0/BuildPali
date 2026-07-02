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

// Aggregate Fabric dev-run: build/copy all Fabric mod jars into a shared run mods folder.
val prepareAllModsClient = tasks.register("prepareAllModsClient") {
    group = "application"
    description = "Builds all Fabric modules and copies latest jars to .gradle/mc-run/mods"

    // Discover all Fabric runtime modules from settings/includes to avoid manual drift.
    val fabricModules = rootProject.subprojects
        .map { it.path }
        .filter { it.endsWith(":mod-fabric-1_21_1") }
        .sorted()

    if (fabricModules.isEmpty()) {
        throw GradleException("No Fabric modules found (*:mod-fabric-1_21_1)")
    }

    dependsOn(fabricModules.map { "$it:build" })

    doLast {
        // Loom runDir is configured as "../../../.gradle/mc-run" in subprojects,
        // which resolves to <workspace>/projects/.gradle/mc-run for this repo layout.
        val modsDir = rootProject.file("../.gradle/mc-run/mods")
        modsDir.mkdirs()

        // Remove stale jars from prior runs (especially manually copied external mods).
        modsDir.listFiles()
            ?.filter { it.isFile && (it.name.startsWith("buildpali-") || it.name.startsWith("owo-lib-")) }
            ?.forEach { it.delete() }

        fun latestJarIn(dir: File): File? {
            return dir.listFiles()
                ?.filter { file ->
                    file.isFile &&
                        file.name.endsWith(".jar") &&
                        !file.name.endsWith("-sources.jar") &&
                        !file.name.endsWith("-javadoc.jar")
                }
                ?.maxByOrNull { it.lastModified() }
        }

        fun latestModuleJar(modulePath: String): File? {
            val moduleDir = project(modulePath).projectDir
            // Prefer remapped runtime jars first; dev jars can cause namespace mismatch at runtime.
            val runtimeJar = latestJarIn(File(moduleDir, "build/libs"))
            if (runtimeJar != null) return runtimeJar
            return latestJarIn(File(moduleDir, "build/devlibs"))
        }

        fun accessWidenerNamespace(jarFile: File): String? {
            return runCatching {
                java.util.zip.ZipFile(jarFile).use zipUse@{ zip ->
                    val awEntry = zip.entries().asSequence().firstOrNull { entry ->
                        !entry.isDirectory && entry.name.endsWith(".accesswidener")
                    } ?: return@zipUse null
                    zip.getInputStream(awEntry).bufferedReader().use readerUse@{ reader ->
                        val header = reader.readLine() ?: return@readerUse null
                        when {
                            header.contains("intermediary") -> "intermediary"
                            header.contains("named") -> "named"
                            else -> null
                        }
                    }
                }
            }.getOrNull()
        }

        println("Preparing shared Fabric mods from: ${fabricModules.joinToString(", ")}")

        fabricModules.forEach { modulePath ->
            val segments = modulePath.split(':').filter { it.isNotBlank() }
            val moduleKey = segments.dropLast(1).joinToString("-").ifBlank { segments.first() }
            val moduleJar = latestModuleJar(modulePath)
            if (moduleJar?.exists() == true) {
                val target = modsDir.resolve("buildpali-$moduleKey.jar")
                moduleJar.copyTo(target, overwrite = true)
                println("Copied ${moduleJar.name} -> ${target.name}")
            } else {
                println("[WARN] Could not find built jar for $modulePath")
            }
        }

        // gui 모듈은 owo-lib가 필요하므로 패치된 버전을 mods 폴더에 복사.
        // (DataResultMixin/NbtCompoundMixin 제거된 patched jar → Fabric Loader 0.16.x 호환)
        val patchedOwoLib = File(gradle.gradleUserHomeDir, "caches/buildpali-patched/owo-lib-patched.jar")
        if (patchedOwoLib.exists()) {
            patchedOwoLib.copyTo(modsDir.resolve("owo-lib-patched.jar"), overwrite = true)
            println("Copied owo-lib-patched.jar (for gui)")
        } else {
            println("[WARN] Patched owo-lib not found at ${patchedOwoLib.absolutePath} — gui 모듈이 제대로 작동하지 않을 수 있습니다. gui:runClient를 먼저 한 번 실행하세요.")
        }

        // endec (owo-lib 의존성, MapCarrier 클래스 제공)
        val endecRepoDir = File(gradle.gradleUserHomeDir, "caches/modules-2/files-2.1/io.wispforest/endec")
        val endecJar = if (endecRepoDir.exists()) {
            endecRepoDir.walkTopDown().maxDepth(4)
                .firstOrNull { f -> f.isFile && f.name.startsWith("endec-") && f.name.endsWith(".jar") && !f.name.contains("sources") }
        } else null
        if (endecJar != null) {
            endecJar.copyTo(modsDir.resolve(endecJar.name), overwrite = true)
            println("Copied ${endecJar.name}")
        } else {
            println("[WARN] endec jar not found in Gradle cache")
        }

        // Optional dev helper mod: Mod Menu
        val modMenuRepoDir = File(gradle.gradleUserHomeDir, "caches/modules-2/files-2.1/com.terraformersmc/modmenu")
        val modMenuJar = if (modMenuRepoDir.exists()) {
            modMenuRepoDir.walkTopDown()
                .maxDepth(5)
                .firstOrNull { candidate ->
                    candidate.isFile &&
                            candidate.name.startsWith("modmenu-") &&
                        candidate.name.endsWith(".jar") &&
                        !candidate.name.endsWith("-sources.jar") &&
                        !candidate.name.endsWith("-javadoc.jar")
                }
        } else {
            null
        }

        if (modMenuJar != null) {
            val target = modsDir.resolve(modMenuJar.name)
            modMenuJar.copyTo(target, overwrite = true)
            println("Copied ${modMenuJar.name} -> ${target.name}")
        } else {
            println("[WARN] Could not find modmenu jar in Gradle cache")
        }

    }
}

// allMods 런: 3dio:runClient를 런처로 사용 (core:runClient는 FabricLoaderImpl classloader 문제)
// 실행 순서:
// 1. 3dio:prepareModsFolder → core + modmenu 복사 (buildpali-* 정리 포함)
// 2. prepareAllModsClient → 모든 모듈 jar 추가 (mustRunAfter로 1 이후 실행 보장)
// 3. 3dio:runClient → 모든 모듈이 mods 폴더에 있는 상태로 실행
//
// ※ 개별 모듈 runClient/runServer 실행 시에는 prepareAllModsClient를 강제하지 않음.
//   각 모듈의 prepareModsFolder만 실행되므로 해당 모듈만 빠르게 실행 가능.
prepareAllModsClient.configure {
    mustRunAfter(":3dio:mod-fabric-1_21_1:prepareModsFolder")
}

// mustRunAfter: runAllModsClient/runAllModsServer 실행 시에는 prepareAllModsClient 이후에 실행.
// 개별 실행(예: :3dio:mod-fabric-1_21_1:runClient)에서는 prepareAllModsClient가 태스크 그래프에
// 없으므로 mustRunAfter 효과가 없어 자체 prepareModsFolder만 실행됨.
project(":3dio:mod-fabric-1_21_1").tasks.matching { it.name == "runClient" }.configureEach {
    mustRunAfter(prepareAllModsClient)
}

tasks.register("runAllModsClient") {
    group = "application"
    description = "Runs Fabric client with all BuildPali modules (via 3dio:runClient)"
    dependsOn(prepareAllModsClient)
    dependsOn(":3dio:mod-fabric-1_21_1:runClient")
}

project(":core:mod-fabric-1_21_1").tasks.matching { it.name == "runServer" }.configureEach {
    mustRunAfter(prepareAllModsClient)
}

tasks.register("runAllModsServer") {
    group = "application"
    description = "Runs Fabric server with all BuildPali modules (via core:runServer)"
    dependsOn(prepareAllModsClient)
    dependsOn(":core:mod-fabric-1_21_1:runServer")
}
