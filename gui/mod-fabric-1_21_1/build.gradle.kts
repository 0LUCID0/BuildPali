plugins {
    id("fabric-loom") version "1.7.4"
    `java-library`
    id("maven-publish")
}

val mcVersion = rootProject.property("mc_1_21_1_version").toString()
val yarnMappings = rootProject.property("mc_1_21_1_fabric_yarn").toString()
val loaderVersion = rootProject.property("mc_1_21_1_fabric_loader").toString()
val fabricApiVersion = rootProject.property("mc_1_21_1_fabric_api").toString()
val javaVersion = rootProject.property("mc_1_21_1_java").toString().toInt()

group = project.group
version = project.version

loom {
    splitEnvironmentSourceSets()
    mods {
        val mod = create("buildpali-gui")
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
    maven("https://maven.fabricmc.net/")
    maven("https://maven.wispforest.io")
}

dependencies {
    // 1. ���� ����
    implementation(project(":api")) {
        exclude(group = "net.fabricmc")
        exclude(group = "org.spongepowered")
    }
    implementation(project(":core:logic")) {
        exclude(group = "net.fabricmc")
        exclude(group = "org.spongepowered")
    }

    // 2. Core ��带 '���ڿ� ���'�� ���� ����
    val coreBuildDir = rootProject.projectDir.resolve("core/mod-fabric-1_21_1/build/libs")
    val jarName = "buildpali-core-fabric-1_21_1-${project.version}"
    val coreDevJar = coreBuildDir.resolve("$jarName-dev.jar")

    if (coreDevJar.exists()) {
        compileOnly(files(coreDevJar))
    }
    // Do not add core remapped jar into modLocalRuntime; it can trigger remapJar metadata rewrite failures.

    // 3. Fabric + Minecraft
    minecraft("com.mojang:minecraft:$mcVersion")
    mappings("net.fabricmc:yarn:$yarnMappings:v2")
    // Use Loom-standard loader wiring to avoid app classloader conflicts.
    modImplementation("net.fabricmc:fabric-loader:$loaderVersion")
    // Fabric API
    modImplementation("net.fabricmc.fabric-api:fabric-api:$fabricApiVersion")
    // External GUI framework (non-vanilla): Owo UI
    // fabric-api �� �ݵ�� exclude ? owo-lib �� MC 1.21�� ������ fabric-api �� transitive ����
    // ��ܿ� 1.21.1 ������ classloader �浹�� �߻��ϹǷ� ����.
    modImplementation("io.wispforest:owo-lib:0.12.15.4+1.21") {
        exclude(group = "net.fabricmc", module = "fabric-loader")
        exclude(group = "net.fabricmc", module = "sponge-mixin")
        exclude(group = "net.fabricmc.fabric-api")
    }

    // Dev runtime-only UI helper (not bundled into mod jars)
    // modmenu�� mods ������ ���� �ε� (modLocalRuntime�� FabricLoaderImpl classloader ���� ����)

    // Rely on Loom/Fabric Loader for ASM runtime wiring.

    // 4. ��Ÿ
    implementation("com.google.code.gson:gson:2.10.1")
    implementation("org.slf4j:slf4j-api:1.7.36")
    compileOnly("com.mojang:brigadier:${rootProject.property("brigadier_version")}")
    testImplementation("com.mojang:brigadier:${rootProject.property("brigadier_version")}")
}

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
            println("✅ Copied ${coreJar.name} -> buildpali-core.jar (gui individual run)")
        } else {
            println("⚠️ buildpali-core.jar not found for gui individual run")
        }

        val modMenuRepoDir = File(gradle.gradleUserHomeDir, "caches/modules-2/files-2.1/com.terraformersmc/modmenu")
        val modMenuJar = if (modMenuRepoDir.exists()) {
            modMenuRepoDir.walkTopDown().maxDepth(5).firstOrNull { f ->
                f.isFile && f.name.startsWith("modmenu-") && f.name.endsWith(".jar") && !f.name.endsWith("-sources.jar")
            }
        } else null
        if (modMenuJar != null) {
            modMenuJar.copyTo(modsDir.resolve(modMenuJar.name), overwrite = true)
            println("✅ Copied modmenu")
        }
    }
}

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

