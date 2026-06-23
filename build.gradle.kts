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

    val fabricModules = listOf(
        ":core:mod-fabric-1_21_1",
        ":ai:mod-fabric-1_21_1",
        ":gui:mod-fabric-1_21_1",
        ":terrain:mod-fabric-1_21_1",
        ":3dio:mod-fabric-1_21_1"
    )

    dependsOn(fabricModules.map { "$it:build" })

    doLast {
        val modsDir = rootProject.file(".gradle/mc-run/mods")
        modsDir.mkdirs()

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
            val devJar = latestJarIn(File(moduleDir, "build/devlibs"))
            if (devJar != null) return devJar
            return latestJarIn(File(moduleDir, "build/libs"))
        }

        fabricModules.forEach { modulePath ->
            val moduleKey = modulePath.split(':')[1]
            val moduleJar = latestModuleJar(modulePath)
            if (moduleJar?.exists() == true) {
                val target = modsDir.resolve("buildpali-$moduleKey.jar")
                moduleJar.copyTo(target, overwrite = true)
                println("Copied ${moduleJar.name} -> ${target.name}")
            } else {
                println("[WARN] Could not find built jar for $modulePath")
            }
        }
    }
}

project(":core:mod-fabric-1_21_1").tasks.matching { it.name == "runClient" }.configureEach {
    dependsOn(prepareAllModsClient)
}

tasks.register("runAllModsClient") {
    group = "application"
    description = "Runs Fabric client with all BuildPali Fabric module jars copied into shared mods dir"
    dependsOn(":core:mod-fabric-1_21_1:runClient")
}

project(":core:mod-fabric-1_21_1").tasks.matching { it.name == "runServer" }.configureEach {
    dependsOn(prepareAllModsClient)
}

tasks.register("runAllModsServer") {
    group = "application"
    description = "Runs Fabric server with all BuildPali Fabric module jars copied into shared mods dir"
    dependsOn(":core:mod-fabric-1_21_1:runServer")
}
