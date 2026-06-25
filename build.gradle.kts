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
    val isLogicModule = (path == ":core:logic")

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

            // Terrain Noise library (custom)
            // Use local terrain logic project instead of unresolved external artifact
            add("implementation", project(":terrain:logic"))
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
            // gui 는 owo-lib 의존성으로 인해 allMods run에서 제외
            // (owo-lib 0.12.15.4+1.21의 DataResultMixin/NbtCompoundMixin이 Fabric Loader 0.16.x와 호환 불가)
            // gui 는 gui:runClient 개별 런으로 테스트합니다.
            if (modulePath == ":gui:mod-fabric-1_21_1") return@forEach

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

        // owo-lib 는 core 의 modLocalRuntime 으로 Loom dev 클래스패스에서 처리
        // (mods 폴더에 production jar 를 두면 intermediary 네임스페이스로 DataResultMixin 실패)
        println("[INFO] owo-lib: handled via core modLocalRuntime (not copied to mods folder)")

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
prepareAllModsClient.configure {
    mustRunAfter(":3dio:mod-fabric-1_21_1:prepareModsFolder")
}

project(":3dio:mod-fabric-1_21_1").tasks.matching { it.name == "runClient" }.configureEach {
    dependsOn(prepareAllModsClient)
}

tasks.register("runAllModsClient") {
    group = "application"
    description = "Runs Fabric client with all BuildPali modules (via 3dio:runClient)"
    dependsOn(":3dio:mod-fabric-1_21_1:runClient")
}

project(":core:mod-fabric-1_21_1").tasks.matching { it.name == "runServer" }.configureEach {
    dependsOn(prepareAllModsClient)
}

tasks.register("runAllModsServer") {
    group = "application"
    description = "Runs Fabric server with all BuildPali modules (via core:runServer)"
    dependsOn(":core:mod-fabric-1_21_1:runServer")
}
