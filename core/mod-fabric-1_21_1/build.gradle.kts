// Builds the core Fabric 1.21.1 mod (commands, editing engine, networking) and the run tasks that start every module together.
plugins {
    id("fabric-loom")
    id("maven-publish")
}

// Before the other modules are evaluated: for a module that compiles against this one and is read after it by name (terrain),
// Loom asks for these two there and then, and they cannot be set afterwards.
loom {
    splitEnvironmentSourceSets()
    accessWidenerPath = file("src/main/resources/buildpali-core.accesswidener")
}

// The other mod modules in the modules' order (root build.gradle.kts: moduleOrder → gui, terrain, 3dio, ai).
@Suppress("UNCHECKED_CAST")
val otherMods: List<String> = (rootProject.extra["moduleOrder"] as List<String>)
    .filter { it != "api" && it != "core" }
    .map { ":$it" }

// allModsClient run config이 다른 모듈의 source set을 참조하므로 먼저 evaluate 필요
otherMods.forEach { evaluationDependsOn("$it:mod-fabric-1_21_1") }

// Collect internal project dependencies (e.g. :gui:common, *:logic, :api) without resolving foreign configurations
val otherModDepProjects: Set<String> = otherMods.flatMap { modName ->
    project("$modName:mod-fabric-1_21_1")
        .configurations.getByName("runtimeClasspath")
        .allDependencies
        .withType<ProjectDependency>()
        .map { it.path }
}.toCollection(LinkedHashSet())
otherModDepProjects.forEach { evaluationDependsOn(it) }

// ===== SSOT: Version-specific properties for 1.21.1 =====
val mcVersion = rootProject.property("mc_1_21_1_version").toString()
val yarnMappings = rootProject.property("mc_1_21_1_fabric_yarn").toString()
val loaderVersion = rootProject.property("mc_1_21_1_fabric_loader").toString()
val fabricApiVersion = rootProject.property("mc_1_21_1_fabric_api").toString()
val modMenuVersion = rootProject.property("modmenu_1_21_1_version").toString()
val javaVersion = rootProject.property("mc_1_21_1_java").toString().toInt()

// Use group/version from root gradle.properties (SSOT)
group = project.group
version = project.version

base {
    // Artifact base name, from gradle.properties or fallback
    archivesName.set(
        project.findProperty("core_fabric_archives_base_name")?.toString()
            ?: "buildpali-core-fabric-1_21_1"
    )
}

loom {
    mods {
        val mod = create("buildpali-core")
        mod.sourceSet(sourceSets.main.get())
        mod.sourceSet(sourceSets.getByName("client"))
    }

    val gameDir = "../../../.gradle/mc-run"
    runConfigs.configureEach {
        ideConfigGenerated(true)
        runDir = gameDir
        vmArg("-Dfile.encoding=UTF-8")
        vmArg("-Dstdout.encoding=UTF-8")
        vmArg("-Djava.awt.headless=false")
        mainClass.set("dev.buildpali.core.platform.fabric.LauncherWrapper")
        if (System.getProperty("buildpali.testHarness") == "true" || project.hasProperty("testHarness")) {
            vmArg("-Dbuildpali.testHarness=true")
            programArg("--quickPlaySingleplayer")
            if (project.hasProperty("editorTestOnly")) {
                vmArg("-Dbuildpali.editorTest.only=" + project.property("editorTestOnly"))
            }
            programArg("새로운 세계")
        }
        if (System.getProperty("buildpali.editorTest") == "true" || project.hasProperty("editorTest")) {
            vmArg("-Dbuildpali.editorTest=true")
            if (project.hasProperty("editorTestOnly")) {
                vmArg("-Dbuildpali.editorTest.only=" + project.property("editorTestOnly"))
            }
            if (project.hasProperty("editorTestLevel")) {
                vmArg("-Dbuildpali.editorTest.level=" + project.property("editorTestLevel"))
            }
            if (project.hasProperty("editorTestSuite")) {
                vmArg("-Dbuildpali.editorTest.suite=" + project.property("editorTestSuite"))
            }
            if (project.hasProperty("editorTestShard")) {
                vmArg("-Dbuildpali.editorTest.shard=" + project.property("editorTestShard"))
            }
            if (project.hasProperty("editorTestLane")) {
                vmArg("-Dbuildpali.editorTest.lane=" + project.property("editorTestLane"))
            }
            if (project.hasProperty("editorTestReport")) {
                vmArg("-Dbuildpali.editorTest.report=" + project.property("editorTestReport"))
            }
            if (project.hasProperty("editorTestAudit")) {
                vmArg("-Dbuildpali.editorTest.audit=" + project.property("editorTestAudit"))
            }
            if (project.hasProperty("editorTestFlag")) {
                vmArg("-Dbuildpali.editorTest." + project.property("editorTestFlag") + "=true")
            }
            // -PgoldenReplies=<goldenBaseline jsonl>: ai.golden_runs runs those replies in the world and scores them
            if (project.hasProperty("goldenReplies")) {
                vmArg("-Dbuildpali.golden.replies=" + project.property("goldenReplies"))
            }
            programArg("--username")
            programArg("BuildPaliTest")
            programArg("--quickPlaySingleplayer")
            programArg("새로운 세계")
        }
        val w = if (project.hasProperty("mcWidth")) project.property("mcWidth").toString() else (if (project.hasProperty("largeScreen")) "1920" else null)
        val h = if (project.hasProperty("mcHeight")) project.property("mcHeight").toString() else (if (project.hasProperty("largeScreen")) "1080" else null)
        if (w != null && h != null) {
            programArg("--width")
            programArg(w)
            programArg("--height")
            programArg(h)
        }
    }

    // All-mods 전용 run config — Loom이 classpath를 직접 관리하므로 classloader 충돌 없음
    runConfigs.create("allModsClient") {
        inherit(runConfigs.getByName("client"))
        name("All BuildPali Mods Client")
        ideConfigGenerated(true)

        // 다른 buildpali 모듈의 소스셋을 Loom mod 그룹으로 추가
        otherMods.forEach { modName ->
            val modProject = project("$modName:mod-fabric-1_21_1")
            val ssc = modProject.extensions.getByType<SourceSetContainer>()
            val modId = "buildpali-${modName.removePrefix(":")}"
            mods.create(modId) {
                // the other modules' output folders directly: Loom 1.19's cross-project form (sourceSet(name, path))
                // loses some of the projects when it resolves their exported classpaths, and the tests then fail
                modFiles.from(ssc.getByName("main").output)
                ssc.findByName("client")?.let { modFiles.from(it.output) }
            }
        }
    }
}

tasks.named<JavaExec>("runAllModsClient") {
    otherMods.forEach { modName ->
        val modProject = project("$modName:mod-fabric-1_21_1")
        val ssc = modProject.extensions.getByType<SourceSetContainer>()
        classpath(ssc.getByName("main").output)
        ssc.findByName("client")?.let { classpath(it.output) }
    }
    otherModDepProjects.forEach { depPath ->
        project(depPath).extensions.findByType<SourceSetContainer>()
            ?.findByName("main")
            ?.let { classpath(it.output) }
    }
}


// fabricApi {
//     configureDataGeneration()  // 진단: FabricLoaderImpl classloader 오류 원인 파악
// }

repositories {
    mavenCentral()
    maven("https://maven.terraformersmc.com/releases/")
    maven("https://maven.wispforest.io")
    maven("https://maven.nucleoid.xyz/")
    // Additional repos can be added here
}

// Keep Loom's default runtime classpath resolution for dev runs.

dependencies {
    // Core logic module
    implementation(project(":core:logic")) {
        exclude(group = "net.fabricmc")
        exclude(group = "org.spongepowered")
    }
    implementation(project(":api")) {
        exclude(group = "net.fabricmc")
        exclude(group = "org.spongepowered")
    }
    // nested in the release jar (a normal install has no project classpath): the api and core's logic, which every
    // BuildPali module uses through core (gson and fastutil come with the game)
    include(project(":api"))
    include(project(":core:logic"))
    // NOTE: core must NOT depend on 3dio, ai, terrain, or gui.
    // Those modules depend on core — not the other way around.

    // The all-mods run (runAllModsClient, and the IDE's "All BuildPali Mods Client") puts the other modules on the
    // classpath as output folders only, so the plain libraries they nest in their release jars (include(...), e.g.
    // gui's imgui-java) were missing there: opening the editor crashed with NoClassDefFoundError imgui/type/ImString.
    // Dev-run only (localRuntime: not published, not nested in core's jar). Non-transitive, as include nests them:
    // imgui-java-lwjgl3 would otherwise pull a newer LWJGL over Minecraft's 3.3.3.
    val devRuntimeConfig = if (configurations.findByName("localRuntime") != null) "localRuntime" else "runtimeOnly"
    otherMods.forEach { modName ->
        rootProject.project("$modName:mod-fabric-1_21_1").configurations.findByName("include")
            ?.dependencies
            ?.withType<ExternalModuleDependency>()
            ?.forEach { nested ->
                val coords = "${nested.group}:${nested.name}:${nested.version}"
                add(devRuntimeConfig, coords) { isTransitive = false }
            }
    }

    // Fabric + Minecraft dependencies (using version-specific SSOT)
    minecraft("com.mojang:minecraft:$mcVersion")
    // yarn with BakedQuad.getColorIndex() named getTintIndex, as in every module: the dev runs share one mods folder
    // with Sodium in it, and under the plain yarn name Sodium's mixin refuses to load (see the gui module's build file)
    mappings(loom.layered {
        mappings("net.fabricmc:yarn:$yarnMappings:v2")
        mappings(rootProject.file("sodium-dev-mappings.tiny"))
    })
    modImplementation("net.fabricmc:fabric-loader:$loaderVersion")
    modImplementation("net.fabricmc.fabric-api:fabric-api:$fabricApiVersion")
    // the permission API every Fabric permission mod answers (LuckPerms and others); bundled, as mods do, so the checks
    // work the same with no permission mod. 0.3.1 is the one built against 1.21.1: 0.3.2+ call a 1.21.2+
    // getCommandSource and crash on 1.21.1 (their metadata does not say so).
    modImplementation("me.lucko:fabric-permissions-api:0.3.1")
    include("me.lucko:fabric-permissions-api:0.3.1")
    modImplementation("eu.pb4:common-protection-api:${rootProject.property("common_protection_api_version")}")
    include("eu.pb4:common-protection-api:${rootProject.property("common_protection_api_version")}")
    // Dev runtime-only UI helper (not bundled into our mod jars)
    // modmenu�� mods ������ ���� �ε� (modLocalRuntime�� FabricLoaderImpl classloader ���� ����)

    // Rely on Loom/Fabric Loader for ASM runtime wiring.

    // Testing (JUnit 5)
    testImplementation("org.junit.jupiter:junit-jupiter-api:${rootProject.property("junit_version")}")
    testImplementation("org.junit.jupiter:junit-jupiter-params:${rootProject.property("junit_version")}")
    testRuntimeOnly("org.junit.jupiter:junit-jupiter-engine:${rootProject.property("junit_version")}")
    testImplementation(files(rootProject.project(":core:logic").extensions.getByType<SourceSetContainer>()["test"].output))   // the object classifier's scenes
    testImplementation("com.mojang:brigadier:${rootProject.property("brigadier_version")}")
    // runs the tests under Fabric's class loader, so a test can bootstrap Minecraft's registries
    testImplementation("net.fabricmc:fabric-loader-junit:$loaderVersion")
}

// JUnit 5: without this the tests here were never found ("No tests found"), so they never ran
tasks.test {
    useJUnitPlatform()
}

// Process resources (fabric.mod.json variable expansion)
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

// Java settings for this module (version-specific)
tasks.withType<JavaCompile>().configureEach {
    options.encoding = "UTF-8"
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

// 모든 런 태스크에 Java toolchain 적용 + classloader 충돌 방지
val mcJavaVersion = javaVersion
tasks.withType<JavaExec>().configureEach {
    val isRunTask = name == "runClient" || name == "runServer" ||
        name == "runAllModsClient" ||
        "devlaunchinjector" in name.lowercase()
    if (isRunTask) {
        jvmArgs("-Dfile.encoding=UTF-8")
        val w = if (project.hasProperty("mcWidth")) project.property("mcWidth").toString() else (if (project.hasProperty("largeScreen")) "1920" else null)
        val h = if (project.hasProperty("mcHeight")) project.property("mcHeight").toString() else (if (project.hasProperty("largeScreen")) "1080" else null)
        if (w != null && h != null) {
            args("--width", w, "--height", h)
        }
        javaLauncher.set(
            javaToolchains.launcherFor {
                languageVersion.set(JavaLanguageVersion.of(mcJavaVersion))
            }
        )
        dependsOn(rootProject.tasks.named("cleanSharedMods"))
        dependsOn("prepareModsFolder")   // Mod Menu in the mods folder for a solo runClient too
        dependsOn("generateDLIConfig")
        dependsOn("generateRemapClasspath")
    }
}

// remapClasspath.txt 패치: fabric-loader 제거 → FabricLoaderImpl이 'app'에서만 로드 → verifyNotInTargetCl 통과
// sponge-mixin은 추가하지 않음 — app classpath에만 존재해야 parent delegation으로
// 모든 classloader가 동일한 IMixinConfigPlugin을 참조함 (ClassCastException 방지)
tasks.named("generateRemapClasspath") {
    doLast {
        val remapClasspathFile = project.file(".gradle/loom-cache/remapClasspath.txt")
        if (!remapClasspathFile.exists()) return@doLast

        val content = remapClasspathFile.readText()
        var entries = content.split(";").filter { it.isNotBlank() }

        // fabric-loader 제거 (FabricLoaderImpl이 Knot에 로드되지 않도록)
        val before = entries.size
        entries = entries.filter { !it.contains("fabric-loader") }

        // sponge-mixin도 제거 (app classpath에만 있어야 parent delegation이 정상 작동)
        entries = entries.filter { !it.contains("sponge-mixin") }

        remapClasspathFile.writeText(entries.joinToString(";"))
        if (entries.size < before) {
            logger.lifecycle("[core] patched remapClasspath.txt (removed fabric-loader/sponge-mixin, ${before - entries.size} entries filtered)")
        }
    }
}

// 개별 core 실행용 mods 폴더 준비 (modmenu 복사)
tasks.register("prepareModsFolder") {
    doLast {
        val modsDir = rootProject.file("../.gradle/mc-run/mods")
        modsDir.mkdirs()
        // resolved through Gradle (downloaded when missing): the Gradle cache search found nothing for a version
        // Gradle had never downloaded, and Mod Menu silently stayed out
        val modMenuJar: File? = configurations.detachedConfiguration(
            dependencies.create("com.terraformersmc:modmenu:${rootProject.property("modmenu_1_21_1_version")}")
        ).apply { isTransitive = false }.singleFile
        if (modMenuJar != null) {
            modMenuJar.copyTo(modsDir.resolve(modMenuJar.name), overwrite = true)
            println("[core] Copied modmenu")
        }
    }
}


tasks.withType<Jar> {
    duplicatesStrategy = DuplicatesStrategy.EXCLUDE
}



// Remove custom remapJar filtering and instead exclude problematic packages from the
// normal jar output so Loom's remapJar will not include them.
// This avoids classloader/casting issues caused by bundling Mixin/Fabric implementation classes.
tasks.named<Jar>("jar") {

    exclude(
        "org/spongepowered/**",
        "org/spongepowered/asm/**",
        "net/fabricmc/loader/**",
        "org/objectweb/asm/**",
        "com/llamalad7/mixinextras/**"
    )
}


// Expose a consumable configuration for other modules (e.g., AI) to depend on
// the remapped jar without relying on deprecated default configurations.
val jarTask = tasks.named<Jar>("jar")
val remapJar by tasks.existing

// Dev (named) elements for in-dev multi-mod runs
configurations.maybeCreate("namedElements").apply {
    isCanBeConsumed = true
    isCanBeResolved = false
}
artifacts {
    add("namedElements", jarTask)
}

// Remapped artifact for distribution/runtime on the client
configurations.named("runtimeElements") {
    outgoing.artifact(remapJar) {
        builtBy(remapJar)
    }
}

// Default points to dev jar to make simple project() dependencies work in dev
configurations.named("default") {
    isCanBeConsumed = true
    isCanBeResolved = false
    extendsFrom(configurations.getByName("namedElements"))
}

// Maven publishing
publishing {
    publications {
        register<MavenPublication>("mavenJava") {
            artifactId = base.archivesName.get()
            artifact(remapJar) {
                builtBy(remapJar)
            }
            artifact(tasks.named("sourcesJar"))
        }
    }

    repositories {
        // Add target maven repos if you want publishing
    }
}
subprojects {
    repositories {
        maven("https://maven.fabricmc.net/")
        mavenCentral()
        mavenLocal()
    }
}


