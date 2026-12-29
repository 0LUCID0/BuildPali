// Builds the 3dio Fabric 1.21.1 mod (3D model import and export) on top of 3dio logic and the core mod.
plugins {
    id("fabric-loom")
    id("maven-publish")
}

// ===== SSOT: Version-specific properties for 1.21.1 =====
val mcVersion = rootProject.property("mc_1_21_1_version").toString()
val yarnMappings = rootProject.property("mc_1_21_1_fabric_yarn").toString()
val loaderVersion = rootProject.property("mc_1_21_1_fabric_loader").toString()
val fabricApiVersion = rootProject.property("mc_1_21_1_fabric_api").toString()
val javaVersion = rootProject.property("mc_1_21_1_java").toString().toInt()

group = "dev.buildpali.3dio"   // own coordinates: every mod-fabric project has the same name, and Gradle would take this one for the core
version = project.version

base {
    archivesName.set("buildpali-3dio-fabric-1_21_1")
}

loom {
    splitEnvironmentSourceSets()

    mods {
        val mod = create("buildpali-3dio")
        mod.sourceSet(sourceSets.main.get())
        mod.sourceSet(sourceSets.getByName("client"))
    }

    // 공유 Minecraft 게임 디렉토리
    val relativeGameDir = "../../../.gradle/mc-run"
    runConfigs.configureEach {
        ideConfigGenerated(true)
        runDir = relativeGameDir
        vmArg("-Dfile.encoding=UTF-8")
        vmArg("-Dstdout.encoding=UTF-8")
        mainClass.set("dev.buildpali.core.platform.fabric.LauncherWrapper")
    }
}

repositories {
    mavenCentral()
}

dependencies {
    // API 및 3dio 로직
    implementation(project(":api")) {
        exclude(group = "net.fabricmc")
        exclude(group = "org.spongepowered")
    }
    include(project(":3dio:logic"))   // nested in the release jar; api and core's logic come with core
    implementation(project(":3dio:logic")) {
        exclude(group = "net.fabricmc")
        exclude(group = "org.spongepowered")
    }

    // Core logic 의존성
    // the core mod, which this one requires (fabric.mod.json)
    compileOnly(project(":core:mod-fabric-1_21_1", "namedElements")) { isTransitive = false }
    implementation(project(":core:logic")) {
        exclude(group = "net.fabricmc")
        exclude(group = "org.spongepowered")
    }

    // 공유 Minecraft 게임 디렉토리
    minecraft("com.mojang:minecraft:$mcVersion")
    // yarn with BakedQuad.getColorIndex() named getTintIndex, as in every module: the dev runs share one mods folder
    // with Sodium in it, and under the plain yarn name Sodium's mixin refuses to load (see the gui module's build file)
    mappings(loom.layered {
        mappings("net.fabricmc:yarn:$yarnMappings:v2")
        mappings(rootProject.file("sodium-dev-mappings.tiny"))
    })
    modImplementation("net.fabricmc:fabric-loader:$loaderVersion")
    modImplementation("net.fabricmc.fabric-api:fabric-api:$fabricApiVersion")

    // runs the tests under Fabric's class loader, so a test can bootstrap Minecraft's registries
    // (the same three as in the core mod: with a launcher of our own the game's classes load outside it)
    testImplementation("net.fabricmc:fabric-loader-junit:$loaderVersion")
    testImplementation("org.junit.jupiter:junit-jupiter-api:${rootProject.property("junit_version")}")
    testRuntimeOnly("org.junit.jupiter:junit-jupiter-engine:${rootProject.property("junit_version")}")
    testImplementation(project(":core:mod-fabric-1_21_1", "namedElements")) { isTransitive = false }
}

tasks.test {
    useJUnitPlatform()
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

tasks.withType<JavaCompile>().configureEach {
    options.encoding = "UTF-8"
    if (javaVersion >= 10) {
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

// 3dio dev환경: buildpali-core를 mods 폴더에 로드 (프로젝트 의존성만으로는 부족)
tasks.register("prepareModsFolder") {
    dependsOn(":core:mod-fabric-1_21_1:build")

    doLast {
        val modsDir = rootProject.file("../.gradle/mc-run/mods")
        modsDir.mkdirs()

        // 기존 mods 폴더의 buildpali-* jar 제거 (다른 모듈의 jar 충돌 방지)
        modsDir.listFiles()
            ?.filter { it.isFile && it.name.startsWith("buildpali-") }
            ?.forEach { it.delete() }

        // buildpali-core JAR 찾기 및 복사
        fun latestJarIn(dir: File): File? {
            if (!dir.exists()) return null
            return dir.listFiles()
                ?.filter { f ->
                    f.isFile && f.name.endsWith(".jar") &&
                        !f.name.endsWith("-sources.jar") &&
                        !f.name.endsWith("-javadoc.jar")
                }
                ?.maxByOrNull { it.lastModified() }
        }

        val coreJar = latestJarIn(rootProject.file("core/mod-fabric-1_21_1/build/libs"))
            ?: latestJarIn(rootProject.file("core/mod-fabric-1_21_1/build/devlibs"))

        if (coreJar?.exists() == true) {
            coreJar.copyTo(modsDir.resolve("buildpali-core.jar"), overwrite = true)
            println("[3dio] Copied buildpali-core JAR to mods folder")
        } else {
            println("[3dio] WARN: buildpali-core JAR not found - build may fail")
        }
    }
}

// remapClasspath.txt 패치 (3dio solo 실행용)
tasks.named("generateRemapClasspath") {
    doLast {
        val remapClasspathFile = project.file(".gradle/loom-cache/remapClasspath.txt")
        if (!remapClasspathFile.exists()) return@doLast

        val content = remapClasspathFile.readText()
        var entries = content.split(";").filter { it.isNotBlank() }
        val before = entries.size
        entries = entries.filter { !it.contains("fabric-loader") }
        entries = entries.filter { !it.contains("sponge-mixin") }
        remapClasspathFile.writeText(entries.joinToString(";"))
        if (entries.size < before) {
            logger.lifecycle("[3dio] patched remapClasspath.txt (removed fabric-loader/sponge-mixin, ${before - entries.size} entries filtered)")
        }
    }
}

// prepareModsFolder는 cleanSharedMods 이후에 실행되어야 함
tasks.named("prepareModsFolder") {
    mustRunAfter(rootProject.tasks.named("cleanSharedMods"))
}

// 개별 runClient / runServer: Java 21 toolchain + mods 폴더 준비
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

