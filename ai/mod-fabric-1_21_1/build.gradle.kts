// Builds the AI Fabric 1.21.1 mod (/bp ai and the MCP tool server) on top of ai logic and the core mod.
plugins {
    id("fabric-loom")
    id("maven-publish")
}

// SSOT
val mcVersion = rootProject.property("mc_1_21_1_version").toString()
val yarnMappings = rootProject.property("mc_1_21_1_fabric_yarn").toString()
val loaderVersion = rootProject.property("mc_1_21_1_fabric_loader").toString()
val fabricApiVersion = rootProject.property("mc_1_21_1_fabric_api").toString()
val javaVersion = rootProject.property("mc_1_21_1_java").toString().toInt()

group = "dev.buildpali.ai"   // own coordinates: every mod-fabric project has the same name, and Gradle would take this one for the core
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
        vmArg("-Dfile.encoding=UTF-8")
        vmArg("-Dstdout.encoding=UTF-8")
        mainClass.set("dev.buildpali.core.platform.fabric.LauncherWrapper")
    }
}

repositories {
    mavenCentral()
}

configurations {
    // mixinextras-fabric만 제외. sponge-mixin은 Fabric Loader 부트스트랩에 필요하므로 유지.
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
    // the core mod, which this one requires (fabric.mod.json)
    compileOnly(project(":core:mod-fabric-1_21_1", "namedElements")) { isTransitive = false }


    // Fabric + Minecraft
    minecraft("com.mojang:minecraft:$mcVersion")
    // yarn with BakedQuad.getColorIndex() named getTintIndex, as in every module: the dev runs share one mods folder
    // with Sodium in it, and under the plain yarn name Sodium's mixin refuses to load (see the gui module's build file)
    mappings(loom.layered {
        mappings("net.fabricmc:yarn:$yarnMappings:v2")
        mappings(rootProject.file("sodium-dev-mappings.tiny"))
    })
    // modImplementation lets Loom manage fabric-loader's classloader isolation correctly.
    // Do NOT use runtimeOnly/compileOnly for fabric-loader — that puts it on the app classpath
    // and causes sponge-mixin ClassCastException (IMixinConfigPlugin loaded from two classloaders).
    // Do NOT add an explicit sponge-mixin dep — it is transitively provided by fabric-loader.
    modImplementation("net.fabricmc:fabric-loader:$loaderVersion")
    modImplementation("net.fabricmc.fabric-api:fabric-api:$fabricApiVersion")

    // Networking + JSON
    implementation("com.google.code.gson:gson:2.10.1")
    implementation("org.slf4j:slf4j-api:1.7.36")
    compileOnly("com.mojang:brigadier:${rootProject.property("brigadier_version")}")

    // Tests
    testRuntimeOnly(project(":core:mod-fabric-1_21_1", "namedElements")) { isTransitive = false }
    testImplementation("org.junit.jupiter:junit-jupiter-api:${rootProject.property("junit_version")}")
    testRuntimeOnly("org.junit.jupiter:junit-jupiter-engine:${rootProject.property("junit_version")}")
    testImplementation("com.mojang:brigadier:${rootProject.property("brigadier_version")}")
}

// JUnit 5: without this the tests here are never found ("No tests found"), so they never run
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
    // ai:logic's classes go into this jar; the api comes nested in core (its copy here would be a second one)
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

// ?넅 Ensure buildpali-core is copied to mods folder before running game
tasks.register("prepareModsFolder") {
    dependsOn(":core:mod-fabric-1_21_1:build", ":core:logic:build", "jar")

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
            println("?좑툘 buildpali-core.jar not found under core/mod-fabric-1_21_1/build/libs")
        }

        if (aiJar?.exists() == true) {
            aiJar.copyTo(modsDir.resolve("buildpali-ai.jar"), overwrite = true)
            println("??Copied buildpali-ai.jar")
        } else {
            println("?좑툘 buildpali-ai.jar not found under ai/mod-fabric-1_21_1/build/libs")
        }

        if (coreLogicJar?.exists() == true) {
            coreLogicJar.copyTo(modsDir.resolve("buildpali-core-logic.jar"), overwrite = true)
            println("??Copied buildpali-core-logic.jar")
        } else {
            println("?좑툘 buildpali-core-logic.jar not found under core/logic/build/libs")
        }

        // modmenu: modLocalRuntime 대신 mods 폴더 방식으로 로드 (FabricLoaderImpl classloader 충돌 방지)
        // resolved through Gradle (downloaded when missing): the Gradle cache search found nothing for a version
        // Gradle had never downloaded, and Mod Menu silently stayed out
        val modMenuJar: File? = configurations.detachedConfiguration(
            dependencies.create("com.terraformersmc:modmenu:${rootProject.property("modmenu_1_21_1_version")}")
        ).apply { isTransitive = false }.singleFile
        if (modMenuJar != null) {
            modMenuJar.copyTo(modsDir.resolve(modMenuJar.name), overwrite = true)
            println("??Copied modmenu")
        }
    }
}

// prepareModsFolder는 cleanSharedMods 이후에 실행되어야 함
tasks.named("prepareModsFolder") {
    mustRunAfter(rootProject.tasks.named("cleanSharedMods"))
}

// Ensure dev launch tasks use the Minecraft-required Java toolchain and pre-copy dependent jars.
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

// Golden-set baseline: first-try success of a local model on the "intent -> command" set.
// Needs Ollama on localhost; options pass through, e.g. -Pgolden="model=qwen3.5:9b limit=10".
tasks.register<JavaExec>("goldenBaseline") {
    group = "verification"
    description = "Measures a local model's first-try success on the AI golden set (no game needed)."
    dependsOn("testClasses")
    classpath = sourceSets["test"].runtimeClasspath
    mainClass.set("dev.buildpali.ai.platform.fabric.v1_21_1.ai.GoldenBaselineRunner")
    workingDir = rootProject.projectDir
    jvmArgs("-Dfile.encoding=UTF-8")
    javaLauncher.set(javaToolchains.launcherFor {
        languageVersion.set(JavaLanguageVersion.of(rootProject.property("mc_1_21_1_java").toString()))
    })
    args((project.findProperty("golden")?.toString() ?: "").split(" ").filter { it.isNotBlank() })
    outputs.upToDateWhen { false }
}
