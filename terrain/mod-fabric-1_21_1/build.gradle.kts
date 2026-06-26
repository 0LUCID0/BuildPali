// terrain 전체 빌드 파일 - 3dio 기반으로 재작성 (Loom 1.6.12→1.7.4 마이그레이션 완전 수행)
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
    archivesName.set("buildpali-terrain-fabric-1_21_1")
}

loom {
    splitEnvironmentSourceSets()

    mods {
        val mod = create("buildpali-terrain")
        mod.sourceSet(sourceSets.main.get())
        mod.sourceSet(sourceSets.getByName("client"))
    }

    // ?�합 Minecraft 게임 ?�렉?�리 ?�정 (?��? 경로 ?�용)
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
    // API �?terrain 로직
    implementation(project(":api")) {
        exclude(group = "net.fabricmc")
        exclude(group = "org.spongepowered")
    }
    implementation(project(":terrain:logic")) {
        exclude(group = "net.fabricmc")
        exclude(group = "org.spongepowered")
    }

    // Core logic ?�존 (API ?�근??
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

// terrain 개별 ?�행: 공유 mods ?�더 ?�리 ??buildpali-core + modmenu 복사
tasks.register("prepareModsFolder") {
    dependsOn(":core:mod-fabric-1_21_1:build")

    doLast {
        val modsDir = rootProject.file("../.gradle/mc-run/mods")
        modsDir.mkdirs()

        modsDir.listFiles()
            ?.filter { it.isFile && it.name.startsWith("buildpali-") }
            ?.forEach { it.delete() }

        fun latestJarIn(dir: File): File? {
            if (!dir.exists()) return null
            return dir.listFiles()
                ?.filter { f -> f.isFile && f.name.endsWith(".jar") && !f.name.endsWith("-sources.jar") && !f.name.endsWith("-javadoc.jar") }
                ?.maxByOrNull { it.lastModified() }
        }

        val coreJar = latestJarIn(rootProject.file("core/mod-fabric-1_21_1/build/libs"))
            ?: latestJarIn(rootProject.file("core/mod-fabric-1_21_1/build/devlibs"))
        if (coreJar?.exists() == true) {
            coreJar.copyTo(modsDir.resolve("buildpali-core.jar"), overwrite = true)
            println("??Copied ${coreJar.name} -> buildpali-core.jar (terrain individual run)")
        }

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
// 개별 runClient / runServer: Java 21 toolchain + mods 폴더 준비
// Loom 1.6.12→1.7.4 업그레이드 후 DLI가 fabric-loader를 JVM classpath에서 찾지 못하는 문제:
// DLI는 fabric-loader.jar에서 launch target 클래스를 찾음. 없으면 구버전 클래스 사용으로 실패.
// 해결: fabric-loader를 JavaExec classpath에 직접 추가.
// Loom 1.6.12→1.7.4 업그레이드 후 DLI 실행 환경 문제 수정:
// 1. DLI가 구버전 launch class를 사용하는 문제 → fabric.dli.main 시스템 프로퍼티로 수정
// 2. fabric-loader/sponge-mixin이 JVM classpath에 없는 문제 → 명시적 추가
// Fabric Loader 0.16.10은 sponge-mixin 0.15.4+mixin.0.8.7을 사용
val fabricLoaderBootJars = configurations.detachedConfiguration(
    dependencies.create("net.fabricmc:fabric-loader:${rootProject.property("mc_1_21_1_fabric_loader")}") {
        isTransitive = false
    },
    dependencies.create("net.fabricmc:sponge-mixin:0.15.4+mixin.0.8.7") {
        isTransitive = false
    },
    // fabric-loader는 ASM을 별도로 필요로 함 (sponge-mixin에 번들되지 않음)
    dependencies.create("org.ow2.asm:asm:9.7.1") { isTransitive = false },
    dependencies.create("org.ow2.asm:asm-commons:9.7.1") { isTransitive = false },
    dependencies.create("org.ow2.asm:asm-tree:9.7.1") { isTransitive = false },
    dependencies.create("org.ow2.asm:asm-util:9.7.1") { isTransitive = false },
    dependencies.create("org.ow2.asm:asm-analysis:9.7.1") { isTransitive = false }
).resolvedConfiguration.resolvedArtifacts.map { it.file }

// 개별 runClient / runServer: Java 21 toolchain + mods 폴더 준비
tasks.withType<JavaExec>().configureEach {
    if (name == "runClient" || name == "runServer") {
        jvmArgs("-Dfabric.dli.main=net.fabricmc.loader.impl.launch.knot.KnotClient")
        doFirst {
            classpath(*fabricLoaderBootJars.toTypedArray())
        }
        javaLauncher.set(
            javaToolchains.launcherFor {
                languageVersion.set(JavaLanguageVersion.of(rootProject.property("mc_1_21_1_java").toString()))
            }
        )
        dependsOn("prepareModsFolder")
    }
}

// Loom 1.6.12→1.7.4 마이그레이션 후 fabric-loader가 remapClasspath에서 누락되는 문제 수정.
// Loom이 remapClasspath.txt를 생성한 후 fabric-loader를 추가로 append.
// remapClasspath는 DLI가 JVM 시작 시 클래스패스를 구성하는데 사용됨.
tasks.named("generateRemapClasspath") {
    doLast {
        val remapClasspathFile = project.file(".gradle/loom-cache/remapClasspath.txt")
        if (remapClasspathFile.exists()) {
            val content = remapClasspathFile.readText()
            if (!content.contains("fabric-loader")) {
                val fabricLoaderConfig = configurations.detachedConfiguration(
                    dependencies.create("net.fabricmc:fabric-loader:${rootProject.property("mc_1_21_1_fabric_loader")}")
                )
                val fabricLoaderJar = fabricLoaderConfig.resolvedConfiguration.resolvedArtifacts
                    .firstOrNull { it.name == "fabric-loader" }?.file
                if (fabricLoaderJar != null) {
                    remapClasspathFile.appendText(";${fabricLoaderJar.absolutePath}")
                    logger.lifecycle("✅ Appended fabric-loader to terrain remapClasspath.txt")
                }
            }
        }
    }
}

