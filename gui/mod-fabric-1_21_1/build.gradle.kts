plugins {
    id("fabric-loom") version "1.6.12"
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

    // 통합 Minecraft 게임 디렉토리 설정 (상대 경로 사용)
    val relativeGameDir = "../../../.gradle/mc-run"
    runConfigs.configureEach {
        ideConfigGenerated(true)
        runDir = relativeGameDir
    }
}

configurations {
    // Only exclude mixinextras from specific classpaths to avoid classloader conflicts
    named("runtimeClasspath") {
        exclude(group = "io.github.llamalad7", module = "mixinextras-fabric")
    }
}

repositories {
    mavenCentral()
    maven("https://maven.fabricmc.net/")
    maven("https://maven.wispforest.io")
}

dependencies {
    // 1. 로직 모듈들
    implementation(project(":api")) {
        exclude(group = "net.fabricmc")
        exclude(group = "org.spongepowered")
    }
    implementation(project(":core:logic")) {
        exclude(group = "net.fabricmc")
        exclude(group = "org.spongepowered")
    }

    // 2. Core 모드를 '문자열 경로'로 직접 지정
    val coreBuildDir = rootProject.projectDir.resolve("core/mod-fabric-1_21_1/build/libs")
    val jarName = "buildpali-core-fabric-1_21_1-${project.version}"
    val coreDevJar = coreBuildDir.resolve("$jarName-dev.jar")
    val coreRemapJar = coreBuildDir.resolve("$jarName.jar")

    if (coreDevJar.exists()) {
        compileOnly(files(coreDevJar))
    }
    if (coreRemapJar.exists()) {
        modLocalRuntime(files(coreRemapJar))
    }

    // 3. Fabric + Minecraft
    minecraft("com.mojang:minecraft:$mcVersion")
    mappings("net.fabricmc:yarn:$yarnMappings:v2")
    // Fabric Loader - compileOnly and modRuntimeOnly (not modImplementation)
    compileOnly("net.fabricmc:fabric-loader:$loaderVersion")
    modRuntimeOnly("net.fabricmc:fabric-loader:$loaderVersion")
    // Provide the Mixin API for compilation only
    compileOnly("net.fabricmc:sponge-mixin:0.15.1+mixin.0.8.7")
    // Ensure the Mixin implementation is available in the dev mod/classpath
    modRuntimeOnly("net.fabricmc:sponge-mixin:0.15.1+mixin.0.8.7")
    // Fabric API
    modImplementation("net.fabricmc.fabric-api:fabric-api:$fabricApiVersion")
    // External GUI framework (non-vanilla): Owo UI
    modImplementation("io.wispforest:owo-lib:0.12.15+1.21")

    // 4. 기타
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
    inputs.property("version", project.version)
    filesMatching("fabric.mod.json") {
        expand("version" to project.version)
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

