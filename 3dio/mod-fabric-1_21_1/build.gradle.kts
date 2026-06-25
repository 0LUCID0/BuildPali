plugins {
    id("fabric-loom") version "1.7.4"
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
    // Use Loom-standard loader wiring to avoid app classloader conflicts.
    modImplementation("net.fabricmc:fabric-loader:$loaderVersion")
    // Fabric API should be available in the mod/runtime classpath during dev runs so mapped Minecraft
    // types and Fabric entry points are present for compilation. Use modImplementation to have Loom
    // supply the remapped dev-time artifact (it will not bundle Fabric Loader implementation classes).
    modImplementation("net.fabricmc.fabric-api:fabric-api:$fabricApiVersion")

    // Dev runtime-only UI helper (not bundled into mod jars)
    // 진단: modmenu 제거
    // modLocalRuntime("com.terraformersmc:modmenu:${rootProject.property("modmenu_1_21_1_version")}")

    // Rely on Loom/Fabric Loader for ASM runtime wiring.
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

// 3dio ���� ����: ���� mods ���� ���� �� buildpali-core�� ����
// (fabric.mod.json���� buildpali-core ���� �����)
tasks.register("prepareModsFolder") {
    dependsOn(":core:mod-fabric-1_21_1:build")

    doLast {
        val modsDir = rootProject.file("../.gradle/mc-run/mods")
        modsDir.mkdirs()

        // ���� mods ������ buildpali-* jar ���� (�ٸ� ��� �ܿ� jar �浹 ����)
        modsDir.listFiles()
            ?.filter { it.isFile && it.name.startsWith("buildpali-") }
            ?.forEach { it.delete() }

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
            println("✅ Copied ${coreJar.name} -> buildpali-core.jar (3dio individual run)")
        } else {
            println("⚠️ buildpali-core.jar not found for 3dio individual run")
        }

        // modmenu: modLocalRuntime이 FabricLoaderImpl classloader 오류를 유발하므로
        // mods 폴더에서 로드 (prepareAllModsClient와 동일한 방식)
        val modMenuRepoDir = File(gradle.gradleUserHomeDir, "caches/modules-2/files-2.1/com.terraformersmc/modmenu")
        val modMenuJar = if (modMenuRepoDir.exists()) {
            modMenuRepoDir.walkTopDown().maxDepth(5).firstOrNull { f ->
                f.isFile && f.name.startsWith("modmenu-") && f.name.endsWith(".jar") &&
                    !f.name.endsWith("-sources.jar")
            }
        } else null
        if (modMenuJar != null) {
            modMenuJar.copyTo(modsDir.resolve(modMenuJar.name), overwrite = true)
            println("✅ Copied modmenu")
        }
    }
}

// 개별 runClient / runServer: Java 21 toolchain + mods 폴더 준비
tasks.withType<JavaExec>().configureEach {
    if (name == "runClient" || name == "runServer") {
        javaLauncher.set(
            javaToolchains.launcherFor {
                languageVersion.set(JavaLanguageVersion.of(rootProject.property("mc_1_21_1_java").toString()))
            }
        )
        dependsOn("prepareModsFolder")
    }
}
