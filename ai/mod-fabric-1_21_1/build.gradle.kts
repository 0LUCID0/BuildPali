plugins {
    id("fabric-loom") version "1.6.12"
    id("maven-publish")
}

// The AI mod depends on the core mod; make sure the core project is fully evaluated
// so Loom's custom configurations (like namedElements) are available.
evaluationDependsOn(":core:mod-fabric-1_21_1")

// ===== SSOT: Version-specific properties for 1.21.1 =====
val mcVersion = rootProject.property("mc_1_21_1_version").toString()
val yarnMappings = rootProject.property("mc_1_21_1_fabric_yarn").toString()
val loaderVersion = rootProject.property("mc_1_21_1_fabric_loader").toString()
val fabricApiVersion = rootProject.property("mc_1_21_1_fabric_api").toString()
val javaVersion = rootProject.property("mc_1_21_1_java").toString().toInt()

group = project.group
version = project.version

base {
    archivesName.set("buildpali-ai-fabric-1_21_1")
}

loom {
    splitEnvironmentSourceSets()

    mods {
        val mod = create("buildpali-ai")
        mod.sourceSet(sourceSets.main.get())
        mod.sourceSet(sourceSets.getByName("client"))
    }
}

repositories {
    maven("https://maven.fabricmc.net/")
    mavenLocal()
    mavenCentral()
}


// Avoid mixinextras duplicate plugin loading (IMixinConfigPlugin cast issues)
configurations.all {
    exclude(group = "io.github.llamalad7", module = "mixinextras-fabric")
    exclude(group = "io.github.llamalad7", module = "mixinextras-common")
    exclude(group = "io.github.llamalad7", module = "mixinextras")
}

// Toggle between project dependency (default) and locally published core jar
val usePublishedCore = providers.gradleProperty("usePublishedCore").orElse("false").get().toBoolean()
val coreRemapJarProvider = project(":core:mod-fabric-1_21_1")
    .tasks.named("remapJar")
    .map { it.outputs.files }

dependencies {
    implementation(project(":api"))
    implementation(project(":ai:logic"))
    implementation(project(":core:logic"))

    minecraft("com.mojang:minecraft:$mcVersion")
    mappings("net.fabricmc:yarn:$yarnMappings:v2")
    // Use Loom default: loader provided to compile + dev runtime via modImplementation
    modImplementation("net.fabricmc:fabric-loader:$loaderVersion")
    modImplementation("net.fabricmc.fabric-api:fabric-api:$fabricApiVersion") {
        exclude(group = "io.github.llamalad7", module = "mixinextras-fabric")
        exclude(group = "io.github.llamalad7", module = "mixinextras-common")
        exclude(group = "io.github.llamalad7", module = "mixinextras")
    }
    if (usePublishedCore) {
        modImplementation("dev.buildpali:buildpali-core-fabric-1_21_1:${project.version}")
    } else {
        // Use remapped jar from core project during development
        modImplementation(files(coreRemapJarProvider))
    }
}

tasks.processResources {
    val props = mapOf(
        "version" to project.version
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
configurations.named("runtimeClasspath") {
    exclude(group = "net.fabricmc", module = "sponge-mixin")
}

// NOTE: Previously we created a custom "launcher" configuration and manually added fabric-loader,
// sponge-mixin, and ASM jars to the dev JavaExec classpath. That led to classloader duplication and
// ClassCastException issues (IMixinConfigPlugin loaded by different classloaders). Loom provides the
// necessary launcher/loader wiring for dev runs; prefer Loom's default handling and avoid a custom
// launcher configuration unless you have a very specific need and know how to maintain classloader
// boundaries. Removing the custom launcher configuration to rely on Loom's built-in dev launcher.
subprojects {
    repositories {
        maven("https://maven.fabricmc.net/")
        mavenCentral()
        mavenLocal()
    }
}
tasks.named<JavaExec>("runClient") {
    doFirst {
        println("=== runClient classpath ===")
        println(classpath.asPath)
        println("===========================")
    }
}
