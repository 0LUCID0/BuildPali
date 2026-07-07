plugins {
    id("fabric-loom") version "1.8.+"
    id("maven-publish")
}

// ===== SSOT: Version-specific properties for 1.21.1 =====
val mcVersion = rootProject.property("mc_1_21_1_version").toString()
val yarnMappings = rootProject.property("mc_1_21_1_fabric_yarn").toString()
val loaderVersion = rootProject.property("mc_1_21_1_fabric_loader").toString()
val fabricApiVersion = rootProject.property("mc_1_21_1_fabric_api").toString()
val javaVersion = rootProject.property("mc_1_21_1_java").toString().toInt()

group = project.group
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

    // ���� Minecraft ���� ���͸� (��� ��� ����)
    val relativeGameDir = "../../../.gradle/mc-run"
    runConfigs.configureEach {
        ideConfigGenerated(true)
        runDir = relativeGameDir
        vmArg("-Dfile.encoding=UTF-8")
        vmArg("-Dstdout.encoding=UTF-8")
    }
}

repositories {
    mavenCentral()
}

dependencies {
    // API �� 3dio ����
    implementation(project(":api")) {
        exclude(group = "net.fabricmc")
        exclude(group = "org.spongepowered")
    }
    implementation(project(":3dio:logic")) {
        exclude(group = "net.fabricmc")
        exclude(group = "org.spongepowered")
    }

    // Core logic ���� (API ���ٿ�)
    implementation(project(":core:logic")) {
        exclude(group = "net.fabricmc")
        exclude(group = "org.spongepowered")
    }

    // Fabric + Minecraft dependencies (using version-specific SSOT)
    minecraft("com.mojang:minecraft:$mcVersion")
    mappings("net.fabricmc:yarn:$yarnMappings:v2")
    modImplementation("net.fabricmc:fabric-loader:$loaderVersion")
    modImplementation("net.fabricmc.fabric-api:fabric-api:$fabricApiVersion")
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
            println("✅ Copied buildpali-core JAR to mods folder")
        } else {
            println("⚠️ buildpali-core JAR not found - build may fail")
        }
    }
}

// remapClasspath.txt 패치 (3dio solo 실행용)
tasks.named("generateRemapClasspath") {
    doLast {
        val remapClasspathFile = project.file(".gradle/loom-cache/remapClasspath.txt")
        if (!remapClasspathFile.exists()) return@doLast

        val spongeMixinJar = configurations.findByName("runtimeClasspath")
            ?.resolvedConfiguration?.resolvedArtifacts
            ?.firstOrNull { it.moduleVersion.id.module.group == "net.fabricmc" && it.moduleVersion.id.module.name == "sponge-mixin" }
            ?.file

        val content = remapClasspathFile.readText()
        var entries = content.split(";").filter { it.isNotBlank() }
        entries = entries.filter { !it.contains("fabric-loader") }
        if (spongeMixinJar != null && entries.none { it.contains("sponge-mixin") }) {
            entries = entries + spongeMixinJar.absolutePath
        }
        remapClasspathFile.writeText(entries.joinToString(";"))
        logger.lifecycle("✅ 3dio: patched remapClasspath.txt")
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

