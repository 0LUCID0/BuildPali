plugins {
    // Pin fabric-loom to a specific minor version for reproducible builds
    id("fabric-loom") version "1.7.4"
    id("maven-publish")
}

// ===== SSOT: Version-specific properties for 1.21.1 =====
val mcVersion = rootProject.property("mc_1_21_1_version").toString()
val yarnMappings = rootProject.property("mc_1_21_1_fabric_yarn").toString()
val loaderVersion = rootProject.property("mc_1_21_1_fabric_loader").toString()
val fabricApiVersion = rootProject.property("mc_1_21_1_fabric_api").toString()
val modMenuVersion = rootProject.property("modmenu_1_21_1_version").toString()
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
        mod.sourceSet(sourceSets.main.get())
        mod.sourceSet(sourceSets.getByName("client"))
    }

    // ?��? Loom ???�정 ??remapClasspathFile ??모든 dev ?�경 ?�정???�바르게 ?�용??
    val gameDir = "../../../.gradle/mc-run"
    runConfigs.configureEach {
        ideConfigGenerated(true)
        runDir = gameDir
    }
}

// fabricApi {
//     configureDataGeneration()  // 진단: FabricLoaderImpl classloader 오류 원인 파악
// }

repositories {
    mavenCentral()
    maven("https://maven.terraformersmc.com/releases/")
    maven("https://maven.wispforest.io")
    // Additional repos can be added here
}
// Commented out global excludes that remove Fabric/Mixin artifacts from all configurations
// (They caused compile-time classes like net.fabricmc.api.* to be missing)
// configurations.all {
//     exclude(group = "net.fabricmc", module = "sponge-mixin")
//     exclude(group = "net.fabricmc", module = "fabric-loader")
// }

// Keep Loom's default runtime classpath resolution for dev runs.

dependencies {
    // Core logic module
    implementation(project(":core:logic")) {
        exclude(group = "net.fabricmc")
        exclude(group = "org.spongepowered")
    }
    implementation(project(":api")) {
        exclude(group = "net.fabricmc")
        exclude(group = "org.spongepowered")
    }
    implementation("org.java-websocket:Java-WebSocket:1.5.4")
    include("org.java-websocket:Java-WebSocket:1.5.4")
    // NOTE: core must NOT depend on 3dio, ai, terrain, or gui.
    // Those modules depend on core — not the other way around.

    // Fabric + Minecraft dependencies (using version-specific SSOT)
    minecraft("com.mojang:minecraft:$mcVersion")
    mappings("net.fabricmc:yarn:$yarnMappings:v2")
    modImplementation("net.fabricmc:fabric-loader:$loaderVersion")
    modImplementation("net.fabricmc.fabric-api:fabric-api:$fabricApiVersion")
    // Dev runtime-only UI helper (not bundled into our mod jars)
    // modmenu�� mods ������ ���� �ε� (modLocalRuntime�� FabricLoaderImpl classloader ���� ����)
    // owo-lib ?� allMods run???�함?��? ?�음:
    // owo-lib 0.12.15.4+1.21?� Fabric Loader 0.16.x ?�경?�서
    // DataResultMixin/NbtCompoundMixin ?�의 mixin??classloader ?�환??문제�??�래???�발.
    // gui 모듈?� gui:runClient 개별 ?�으�??�스?�합?�다.

    // Rely on Loom/Fabric Loader for ASM runtime wiring.

    // Testing (JUnit 5)
    testImplementation("org.junit.jupiter:junit-jupiter-api:${rootProject.property("junit_version")}")
    testRuntimeOnly("org.junit.jupiter:junit-jupiter-engine:${rootProject.property("junit_version")}")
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

// 모든 ???�스?�에 ?�바�?Java toolchain ?�용
val mcJavaVersion = javaVersion
tasks.withType<JavaExec>().configureEach {
    if (name.startsWith("run")) {
        javaLauncher.set(
            javaToolchains.launcherFor {
                languageVersion.set(JavaLanguageVersion.of(mcJavaVersion))
            }
        )
    }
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

    exclude(
        "org/spongepowered/**",
        "org/spongepowered/asm/**",
        "net/fabricmc/loader/**",
        "org/objectweb/asm/**",
        "com/llamalad7/mixinextras/**"
    )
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
