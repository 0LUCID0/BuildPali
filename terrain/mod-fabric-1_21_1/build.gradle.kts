// terrain 전체 빌드 파일 - 3dio 기반 (Loom 1.8+)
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

group = "dev.buildpali.terrain"   // own coordinates: every mod-fabric project has the same name, and Gradle would take this one for the core
version = project.version

base {
    archivesName.set("buildpali-terrain-fabric-1_21_1")
}

loom {
    splitEnvironmentSourceSets()

    mods {
        val mod = create("buildpali-terrain")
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
    // API 및 terrain 로직
    implementation(project(":api")) {
        exclude(group = "net.fabricmc")
        exclude(group = "org.spongepowered")
    }
    include(project(":terrain:logic"))   // nested in the release jar; api and core's logic come with core
    implementation(project(":terrain:logic")) {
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


    // Fabric + Minecraft
    minecraft("com.mojang:minecraft:$mcVersion")
    // yarn with BakedQuad.getColorIndex() named getTintIndex, as in every module: the dev runs share one mods folder
    // with Sodium in it, and under the plain yarn name Sodium's mixin refuses to load (see the gui module's build file)
    mappings(loom.layered {
        mappings("net.fabricmc:yarn:$yarnMappings:v2")
        mappings(rootProject.file("sodium-dev-mappings.tiny"))
    })
    modImplementation("net.fabricmc:fabric-loader:$loaderVersion")
    modImplementation("net.fabricmc.fabric-api:fabric-api:$fabricApiVersion")

    testImplementation("org.junit.jupiter:junit-jupiter:${rootProject.property("junit_version")}")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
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
        "com/llamalad7/mixinextras/**"
    )
}
subprojects {
    repositories {
        maven("https://maven.fabricmc.net/")
        mavenCentral()
        mavenLocal()
    }
}

// terrain 개별 실행: 공유 mods 폴더 정리 및 buildpali-core + modmenu 복사
tasks.register("prepareModsFolder") {
    dependsOn(":core:mod-fabric-1_21_1:build")

    doLast {
        val modsDir = rootProject.file("../.gradle/mc-run/mods")
        modsDir.mkdirs()

        modsDir.listFiles()
            ?.filter { it.isFile && it.name.startsWith("buildpali-") }
            ?.forEach { it.delete() }

        fun latestJarIn(dir: File): File? {
            if (!dir.exists()) return null
            return dir.listFiles()
                ?.filter { f -> f.isFile && f.name.endsWith(".jar") && !f.name.endsWith("-sources.jar") && !f.name.endsWith("-javadoc.jar") }
                ?.maxByOrNull { it.lastModified() }
        }

        val coreJar = latestJarIn(rootProject.file("core/mod-fabric-1_21_1/build/libs"))
            ?: latestJarIn(rootProject.file("core/mod-fabric-1_21_1/build/devlibs"))
        if (coreJar?.exists() == true) {
            coreJar.copyTo(modsDir.resolve("buildpali-core.jar"), overwrite = true)
            println("[terrain] Copied ${coreJar.name} -> buildpali-core.jar (terrain individual run)")
        }

        val modMenuJar = configurations.detachedConfiguration(
            dependencies.create("com.terraformersmc:modmenu:${rootProject.property("modmenu_1_21_1_version")}")
        ).apply { isTransitive = false }.singleFile
        if (modMenuJar.exists()) {
            modMenuJar.copyTo(modsDir.resolve(modMenuJar.name), overwrite = true)
            println("[terrain] Copied modmenu")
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