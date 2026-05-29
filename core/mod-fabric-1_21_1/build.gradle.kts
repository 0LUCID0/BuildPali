plugins {
    // Pin fabric-loom to a specific minor version for reproducible builds
    id("fabric-loom") version "1.6.12"
    id("maven-publish")
}

// ===== SSOT: Version-specific properties for 1.21.1 =====
val mcVersion = rootProject.property("mc_1_21_1_version").toString()
val yarnMappings = rootProject.property("mc_1_21_1_fabric_yarn").toString()
val loaderVersion = rootProject.property("mc_1_21_1_fabric_loader").toString()
val fabricApiVersion = rootProject.property("mc_1_21_1_fabric_api").toString()
val javaVersion = rootProject.property("mc_1_21_1_java").toString().toInt()

// Use group/version from root gradle.properties (SSOT)
group = project.group
version = project.version

base {
    // Artifact base name, from gradle.properties or fallback
    archivesName.set(
        project.findProperty("core_fabric_archives_base_name")?.toString()
            ?: "buildpali-core-fabric-1_21_1"
    )
}

loom {
    splitEnvironmentSourceSets()

    mods {
        val mod = create("buildpali-core")
        // Configure source sets explicitly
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

fabricApi {
    configureDataGeneration()
}

repositories {
    mavenCentral()
    // Additional repos can be added here
}
// Commented out global excludes that remove Fabric/Mixin artifacts from all configurations
// (They caused compile-time classes like net.fabricmc.api.* to be missing)
// configurations.all {
//     exclude(group = "net.fabricmc", module = "sponge-mixin")
//     exclude(group = "net.fabricmc", module = "fabric-loader")
// }

configurations {
    // Keep original intent to avoid bundling runtime impls, but do not globally exclude them from compile classpath
    // Only exclude mixinextras from specific classpaths to avoid classloader conflicts
    named("runtimeClasspath") {
        exclude(group = "io.github.llamalad7", module = "mixinextras-fabric")
    }
}

dependencies {
    // Core logic module
    implementation(project(":core:logic")) {
        exclude(group = "net.fabricmc")
        exclude(group = "org.spongepowered")
    }
    // Ensure non-mod project jars are available to Fabric runtime classloading in dev/prod jars.
    include(project(":core:logic"))
    implementation(project(":api")) {
        exclude(group = "net.fabricmc")
        exclude(group = "org.spongepowered")
    }
    include(project(":api"))

    // Fabric + Minecraft dependencies (using version-specific SSOT)
    minecraft("com.mojang:minecraft:$mcVersion")
    mappings("net.fabricmc:yarn:$yarnMappings:v2")
    // Fabric loader should only be present at compile time; do NOT add it as a modImplementation that ends up on the 'app' classpath
    compileOnly("net.fabricmc:fabric-loader:$loaderVersion")
    // Ensure the Fabric Loader implementation is available at dev runtime so KnotClient and the loader's launch classes are present
    runtimeOnly("net.fabricmc:fabric-loader:$loaderVersion")
    // Provide the Mixin API for compilation only (do not put implementation on the app classpath)
    compileOnly("net.fabricmc:sponge-mixin:0.15.1+mixin.0.8.7")
    // Ensure the Mixin implementation is available in the dev mod/classpath so MixinBootstrap and
    // the mixin runtime classes are present when Fabric Loader initializes in dev.
    // Use modRuntimeOnly so the implementation is added as a mod at dev runtime but is not bundled into the remapped jar.
    modRuntimeOnly("net.fabricmc:sponge-mixin:0.15.1+mixin.0.8.7")
    // NOTE: Do NOT put the mixin implementation into configurations that will be packaged into the remapped jar — the Mixin implementation should be
    // provided by the Fabric Loader at runtime. Having the mixin implementation on the app runtime classpath
    // causes ClassCastException between classes loaded by different classloaders (loader vs app).
    // runtimeOnly("net.fabricmc:sponge-mixin:0.15.1+mixin.0.8.7")
    // Fabric API should be available in the mod/runtime classpath during dev runs so mapped Minecraft
    // types and Fabric entry points are present for compilation. Use modImplementation to have Loom
    // supply the remapped dev-time artifact (it will not bundle Fabric Loader implementation classes).
    modImplementation("net.fabricmc.fabric-api:fabric-api:$fabricApiVersion")

    // Rely on Loom / Fabric Loader to provide remapped ASM at runtime; do not add explicit ASM runtime deps to avoid classloader conflicts
    // However add runtimeOnly ASM artifacts to ensure ClassVisitor etc. are available in the dev JVM classpath when needed
    runtimeOnly("org.ow2.asm:asm:9.6")
    runtimeOnly("org.ow2.asm:asm-tree:9.6")
    runtimeOnly("org.ow2.asm:asm-analysis:9.6")
    runtimeOnly("org.ow2.asm:asm-commons:9.6")
    runtimeOnly("org.ow2.asm:asm-util:9.6")

    // Testing (JUnit 5)
    testImplementation("org.junit.jupiter:junit-jupiter-api:${rootProject.property("junit_version")}")
    testRuntimeOnly("org.junit.jupiter:junit-jupiter-engine:${rootProject.property("junit_version")}")
    // Minimal compile-only Brigadier for test sources that register command trees without MC runtime
    testImplementation("com.mojang:brigadier:${rootProject.property("brigadier_version")}")
}

// Process resources (fabric.mod.json variable expansion)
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

// Java settings for this module (version-specific)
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

tasks.jar {
    from("LICENSE") {
        rename { "${it}_${archiveBaseName.get()}" }
    }
}

tasks.withType<Jar> {
    duplicatesStrategy = DuplicatesStrategy.EXCLUDE
}

// Remove custom remapJar filtering and instead exclude problematic packages from the
// normal jar output so Loom's remapJar will not include them.
// This avoids classloader/casting issues caused by bundling Mixin/Fabric implementation classes.
tasks.named<Jar>("jar") {
    val coreLogicMainOutput = project(":core:logic")
        .extensions
        .getByType(org.gradle.api.tasks.SourceSetContainer::class.java)
        .named("main")

    // Include core-logic classes directly so Fabric classloading can resolve core types at startup.
    from(coreLogicMainOutput.map { it.output })

    exclude(
        "org/spongepowered/**",
        "org/spongepowered/asm/**",
        "net/fabricmc/loader/**",
        "org/objectweb/asm/**",
        "com/llamalad7/mixinextras/**"
    )
}

// Also ensure the remapped jar produced by Loom excludes the same packages to avoid bundling runtime mixin/loader impls
tasks.matching { it.name == "remapJar" || it.name == "remapArchives" }.configureEach {
    if (this is Jar) {
        exclude(
            "org/spongepowered/**",
            "org/spongepowered/asm/**",
            "net/fabricmc/loader/**",
            "org/objectweb/asm/**",
            "com/llamalad7/mixinextras/**"
        )
    }
}

// Expose a consumable configuration for other modules (e.g., AI) to depend on
// the remapped jar without relying on deprecated default configurations.
val jarTask = tasks.named<Jar>("jar")
val remapJar by tasks.existing

// Dev (named) elements for in-dev multi-mod runs
configurations.maybeCreate("namedElements").apply {
    isCanBeConsumed = true
    isCanBeResolved = false
}
artifacts {
    add("namedElements", jarTask)
}

// Remapped artifact for distribution/runtime on the client
configurations.named("runtimeElements") {
    outgoing.artifact(remapJar) {
        builtBy(remapJar)
    }
}

// Default points to dev jar to make simple project() dependencies work in dev
configurations.named("default") {
    isCanBeConsumed = true
    isCanBeResolved = false
    extendsFrom(configurations.getByName("namedElements"))
}

// Maven publishing
publishing {
    publications {
        register<MavenPublication>("mavenJava") {
            artifactId = base.archivesName.get()
            artifact(remapJar) {
                builtBy(remapJar)
            }
            artifact(tasks.named("sourcesJar"))
        }
    }

    repositories {
        // Add target maven repos if you want publishing
    }
}
subprojects {
    repositories {
        maven("https://maven.fabricmc.net/")
        mavenCentral()
        mavenLocal()
    }
}
