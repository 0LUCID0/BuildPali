// Root build.gradle.kts

plugins {
    base
    id("com.modrinth.minotaur") version "2.10.0"
    id("org.openrewrite.rewrite") version "6.26.0" apply false
}

// Fix for Windows ReadOnly directory issue during clean task
// Windows sometimes marks build directories as ReadOnly, causing clean to fail with AccessDeniedException
tasks.register("fixBuildReadOnly") {
    doFirst {
        val buildDirs = rootProject.allprojects.mapNotNull { it.layout.buildDirectory.asFile.orNull }
        buildDirs.forEach { buildDir ->
            if (buildDir.exists()) {
                try {
                    buildDir.walkTopDown().forEach { file ->
                        if (file.path.contains("\\")) { // Windows paths
                            try {
                                val path = java.nio.file.Paths.get(file.absolutePath)
                                val attrs = java.nio.file.Files.readAttributes(path, java.nio.file.attribute.DosFileAttributes::class.java)
                                if (attrs.isReadOnly) {
                                    java.nio.file.Files.setAttribute(path, "dos:readonly", false)
                                }
                            } catch (e: Exception) {
                                // Silently continue on error
                            }
                        }
                    }
                } catch (e: Exception) {
                    logger.debug("Error clearing ReadOnly attributes from $buildDir: ${e.message}")
                }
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
            val patchedOwoLib = File(gradle.gradleUserHomeDir, "caches/buildpali-patched/owo-lib-patched.jar")
            if (patchedOwoLib.exists()) {
                patchedOwoLib.copyTo(modsDir.resolve("owo-lib-patched.jar"), overwrite = true)
                println("  Copied owo-lib-patched.jar")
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
    description = "Copies only external mods (owo-lib, modmenu, axiom) to shared mods folder"
    dependsOn("cleanSharedMods")

    doLast {
        val modsDir = rootProject.file("../.gradle/mc-run/mods")
        modsDir.mkdirs()

        val patchedOwoLib = File(gradle.gradleUserHomeDir, "caches/buildpali-patched/owo-lib-patched.jar")
        if (patchedOwoLib.exists()) {
            patchedOwoLib.copyTo(modsDir.resolve("owo-lib-patched.jar"), overwrite = true)
            println("  Copied owo-lib-patched.jar")
        }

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

// Test levels. unitTest: every module's JUnit suite, run without the game. The in-game harness has the levels above
// it (EditorInteractionTestHarness.Level): :gui:mod-fabric-1_21_1:runClient -PeditorTest -PeditorTestLevel=contract,
// integration or e2e (comma-separated; none given runs all three, level by level).
tasks.register("unitTest") {
    group = "verification"
    description = "Runs every module's JUnit tests: the unit level, no game"
    dependsOn(provider {
        rootProject.subprojects.sortedWith(compareBy({ moduleRank(it.path) }, { it.path })).mapNotNull { it.tasks.findByName("test") }
    })
}

// Gradle runs tasks that don't depend on each other in path order (3dio, ai, core...): the test tasks are put in the
// modules' order instead (only an order, no dependency).
gradle.projectsEvaluated {
    rootProject.subprojects.sortedWith(compareBy({ moduleRank(it.path) }, { it.path }))
        .mapNotNull { it.tasks.findByName("test") }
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
        val allowed = allowedFile.readText().trim().codePoints().toArray().toSet()
        // OmniChatManager's regexes match servers' chat formats; the harness (client/util/testing, nothing but harness
        // code since the util split) draws these glyphs on purpose to measure them
        val exempt = setOf("OmniChatManager.java")
        fun harness(f: File) = f.parentFile.name == "testing" && f.parentFile.parentFile.name == "util"
        fun hangul(c: Int) = c in 0xAC00..0xD7A3 || c in 0x3130..0x318F || c in 0x1100..0x11FF
        fun bad(s: String) = s.codePoints().toArray().filter { it >= 0x250 && !hangul(it) && it !in allowed && it != 0xFEFF }
            .joinToString("") { String(Character.toChars(it)) }
        val hits = mutableListOf<String>()
        val literal = Regex("\"((?:[^\"\\\\]|\\\\.)*)\"")
        javaRoots.forEach { root ->
            root.walkTopDown().filter { it.isFile && it.name.endsWith(".java") && it.name !in exempt && !harness(it) }.forEach { f ->
                f.readLines().forEachIndexed { i, line ->
                    val code = line.trim()
                    if (code.startsWith("*") || code.startsWith("//") || code.startsWith("/*")) return@forEachIndexed
                    literal.findAll(line).forEach { m ->
                        val b = bad(m.groupValues[1])
                        if (b.isNotEmpty()) hits += "${f.relativeTo(rootDir)}:${i + 1}: $b"
                    }
                }
            }
        }
        val entry = Regex("^\\s*\"([^\"]+)\"\\s*:\\s*\"((?:[^\"\\\\]|\\\\.)*)\"")
        langs.forEach { f ->
            f.readLines().forEach { line ->
                val m = entry.find(line) ?: return@forEach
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
