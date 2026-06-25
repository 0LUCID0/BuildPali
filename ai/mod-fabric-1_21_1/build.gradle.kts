plugins {
    id("fabric-loom") version "1.7.4"
    id("maven-publish")
}

// SSOT
val mcVersion = rootProject.property("mc_1_21_1_version").toString()
val yarnMappings = rootProject.property("mc_1_21_1_fabric_yarn").toString()
val loaderVersion = rootProject.property("mc_1_21_1_fabric_loader").toString()
val fabricApiVersion = rootProject.property("mc_1_21_1_fabric_api").toString()
val javaVersion = rootProject.property("mc_1_21_1_java").toString().toInt()

group = project.group
version = project.version

base {
    archivesName.set(
        project.findProperty("ai_fabric_archives_base_name")?.toString()
            ?: "buildpali-ai-fabric-1_21_1"
    )
}

loom {
    splitEnvironmentSourceSets()
    mods {
        val mod = create("buildpali-ai")
        mod.sourceSet(sourceSets.main.get())

        // Ensure ai:logic classes are visible in Loom dev runtime (not only in packaged jars)
        val aiLogicMain = project(":ai:logic")
            .extensions
            .getByType(org.gradle.api.tasks.SourceSetContainer::class.java)
            .named("main")
            .get()
        mod.sourceSet(aiLogicMain)
    }
    val relativeGameDir = "../../../.gradle/mc-run"
    runConfigs.configureEach {
        ideConfigGenerated(true)
        runDir = relativeGameDir
    }
}

repositories {
    mavenCentral()
}

configurations {
    named("runtimeClasspath") {
        exclude(group = "io.github.llamalad7", module = "mixinextras-fabric")
    }
}

dependencies {
    // BuildPali modules
    implementation(project(":api")) {
        exclude(group = "net.fabricmc")
        exclude(group = "org.spongepowered")
    }
    implementation(project(":ai:logic")) {
        exclude(group = "net.fabricmc")
        exclude(group = "org.spongepowered")
    }

    // Core (compileOnly to avoid bundling)
    compileOnly(project(":core:logic"))
    runtimeOnly(project(":core:logic"))


    // Fabric + Minecraft
    minecraft("com.mojang:minecraft:$mcVersion")
    mappings("net.fabricmc:yarn:$yarnMappings:v2")
    compileOnly("net.fabricmc:fabric-loader:$loaderVersion")
    runtimeOnly("net.fabricmc:fabric-loader:$loaderVersion")
    compileOnly("net.fabricmc:sponge-mixin:0.15.1+mixin.0.8.7")
    modRuntimeOnly("net.fabricmc:sponge-mixin:0.15.1+mixin.0.8.7")
    modImplementation("net.fabricmc.fabric-api:fabric-api:$fabricApiVersion")

    // Networking + JSON
    implementation("com.google.code.gson:gson:2.10.1")
    implementation("org.slf4j:slf4j-api:1.7.36")
    compileOnly("com.mojang:brigadier:${rootProject.property("brigadier_version")}")

    // Tests
    testImplementation("org.junit.jupiter:junit-jupiter-api:${rootProject.property("junit_version")}")
    testRuntimeOnly("org.junit.jupiter:junit-jupiter-engine:${rootProject.property("junit_version")}")
    testImplementation("com.mojang:brigadier:${rootProject.property("brigadier_version")}")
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

tasks.withType<Jar> {
    duplicatesStrategy = DuplicatesStrategy.EXCLUDE
}

tasks.named<Jar>("jar") {
    // Include api + ai:logic classes directly so Fabric classloading can resolve all types at startup
    val apiMainOutput = project(":api")
        .extensions
        .getByType(org.gradle.api.tasks.SourceSetContainer::class.java)
        .named("main")
    from(apiMainOutput.map { it.output })

    val aiLogicMainOutput = project(":ai:logic")
        .extensions
        .getByType(org.gradle.api.tasks.SourceSetContainer::class.java)
        .named("main")
    from(aiLogicMainOutput.map { it.output })

    exclude(
        "org/spongepowered/**",
        "net/fabricmc/loader/**",
        "org/objectweb/asm/**",
        "com/llamalad7/mixinextras/**"
    )
}

// ?†• Ensure buildpali-core is copied to mods folder before running game
tasks.register("prepareModsFolder") {
    dependsOn(":core:mod-fabric-1_21_1:build", ":core:logic:build")

    doLast {
        val modsDir = rootProject.file("../.gradle/mc-run/mods")
        modsDir.mkdirs()

        fun pickRuntimeJar(dir: File, prefix: String): File? {
            return dir.listFiles()
                ?.filter { file ->
                    file.isFile &&
                        file.name.startsWith(prefix) &&
                        file.name.endsWith(".jar") &&
                        !file.name.endsWith("-sources.jar") &&
                        !file.name.endsWith("-javadoc.jar")
                }
                ?.maxByOrNull { it.lastModified() }
        }

        fun pickDevJar(dir: File, prefix: String): File? {
            return dir.listFiles()
                ?.filter { file ->
                    file.isFile &&
                        file.name.startsWith(prefix) &&
                        file.name.endsWith("-dev.jar")
                }
                ?.maxByOrNull { it.lastModified() }
        }

        val coreJar = pickRuntimeJar(
            dir = rootProject.file("core/mod-fabric-1_21_1/build/libs"),
            prefix = "buildpali-core-fabric-1_21_1-"
        ) ?: pickDevJar(
            dir = rootProject.file("core/mod-fabric-1_21_1/build/devlibs"),
            prefix = "buildpali-core-fabric-1_21_1-"
        )
        val aiJar = pickRuntimeJar(
            dir = file("build/libs"),
            prefix = "buildpali-ai-fabric-1_21_1-"
        ) ?: pickDevJar(
            dir = file("build/devlibs"),
            prefix = "buildpali-ai-fabric-1_21_1-"
        )
        val coreLogicJar = rootProject.file("core/logic/build/libs")
            .listFiles()
            ?.firstOrNull {
                (it.name.startsWith("buildpali-core-logic-") || it.name.startsWith("core-logic-")) &&
                    it.name.endsWith(".jar")
            }

        if (coreJar?.exists() == true) {
            coreJar.copyTo(modsDir.resolve("buildpali-core.jar"), overwrite = true)
            println("??Copied buildpali-core.jar")
        } else {
            println("? ï¸ buildpali-core.jar not found under core/mod-fabric-1_21_1/build/libs")
        }

        if (aiJar?.exists() == true) {
            aiJar.copyTo(modsDir.resolve("buildpali-ai.jar"), overwrite = true)
            println("??Copied buildpali-ai.jar")
        } else {
            println("? ï¸ buildpali-ai.jar not found under ai/mod-fabric-1_21_1/build/libs")
        }

        if (coreLogicJar?.exists() == true) {
            coreLogicJar.copyTo(modsDir.resolve("buildpali-core-logic.jar"), overwrite = true)
            println("??Copied buildpali-core-logic.jar")
        } else {
            println("? ï¸ buildpali-core-logic.jar not found under core/logic/build/libs")
        }

        // modmenu: modLocalRuntime??FabricLoaderImpl classloader ?¤ë¥˜ë¥?? ë°œ?˜ë?ë¡?mods ?´ë”?ì„œ ë¡œë“œ
        val modMenuRepoDir = File(gradle.gradleUserHomeDir, "caches/modules-2/files-2.1/com.terraformersmc/modmenu")
        val modMenuJar = if (modMenuRepoDir.exists()) {
            modMenuRepoDir.walkTopDown().maxDepth(5).firstOrNull { f ->
                f.isFile && f.name.startsWith("modmenu-") && f.name.endsWith(".jar") && !f.name.endsWith("-sources.jar")
            }
        } else null
        if (modMenuJar != null) {
            modMenuJar.copyTo(modsDir.resolve(modMenuJar.name), overwrite = true)
            println("??Copied modmenu")
        }
    }
}

// Ensure dev launch tasks use the Minecraft-required Java toolchain and pre-copy dependent jars.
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
