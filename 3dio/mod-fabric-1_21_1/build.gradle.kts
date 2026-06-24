plugins {
    id("fabric-loom") version "1.6.12"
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

    // 통합 Minecraft 게임 디렉토리 설정 (상대 경로 사용)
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
    // API 및 3dio 로직
    implementation(project(":api")) {
        exclude(group = "net.fabricmc")
        exclude(group = "org.spongepowered")
    }
    implementation(project(":3dio:logic")) {
        exclude(group = "net.fabricmc")
        exclude(group = "org.spongepowered")
    }

    // Core logic 의존 (API 접근용)
    implementation(project(":core:logic")) {
        exclude(group = "net.fabricmc")
        exclude(group = "org.spongepowered")
    }


    // Fabric + Minecraft
    minecraft("com.mojang:minecraft:$mcVersion")
    mappings("net.fabricmc:yarn:$yarnMappings:v2")
    // Provide loader on compile classpath only; runtime loader/mixin implementation is supplied by Loom/Fabric
    compileOnly("net.fabricmc:fabric-loader:$loaderVersion")
    // Do not declare an explicit sponge-mixin dependency here; rely on the mixin implementation provided by the loader at runtime
    // modImplementation("net.fabricmc:fabric-loader:$loaderVersion")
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
    val apiMainOutput = project(":api")
        .extensions
        .getByType(org.gradle.api.tasks.SourceSetContainer::class.java)
        .named("main")
    from(apiMainOutput.map { it.output })

    val ioLogicMainOutput = project(":3dio:logic")
        .extensions
        .getByType(org.gradle.api.tasks.SourceSetContainer::class.java)
        .named("main")
    from(ioLogicMainOutput.map { it.output })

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
