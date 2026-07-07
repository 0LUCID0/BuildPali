// ============================================================
// BuildPali Fabric Mod — 참조 빌드 스크립트
// NOTE: 이 파일은 파일명 오타(graddle)가 있습니다.
//       올바른 참조 파일: tools/templates/*/build.gradle.kts.template
// ============================================================
// 새 MC 버전 모듈 추가 시 scaffold-version.ps1 사용.
// 이 파일은 각 mod-fabric-X_Y_Z/build.gradle.kts 의 공통 패턴을 문서화합니다.

plugins {
    id("fabric-loom") version "1.8.+"   // 1.8.x 고정
    id("maven-publish")
}

// ===== SSOT: rootProject gradle.properties 키 패턴 =====
val mcVersion        = rootProject.property("mc_1_21_1_version").toString()
val yarnMappings     = rootProject.property("mc_1_21_1_fabric_yarn").toString()
val loaderVersion    = rootProject.property("mc_1_21_1_fabric_loader").toString()
val fabricApiVersion = rootProject.property("mc_1_21_1_fabric_api").toString()
val javaVersion      = rootProject.property("mc_1_21_1_java").toString().toInt()

group   = project.group
version = project.version

// ===== Loom 설정 =====
loom {
    splitEnvironmentSourceSets()    // main + client sourceset 분리

    mods {
        val mod = create("buildpali-<module>")
        mod.sourceSet(sourceSets.main.get())
        mod.sourceSet(sourceSets.getByName("client"))
    }

    val gameDir = "../../../.gradle/mc-run"
    runConfigs.configureEach {
        ideConfigGenerated(true)
        runDir = gameDir
        vmArg("-Dfile.encoding=UTF-8")    // 한글 경로 인코딩 필수
        vmArg("-Dstdout.encoding=UTF-8")
        mainClass.set("dev.buildpali.core.platform.fabric.LauncherWrapper")
    }
}

// ===== 컴파일 설정 =====
tasks.withType<JavaCompile>().configureEach {
    options.encoding = "UTF-8"
    options.compilerArgs.add("-Xlint:-processing")
    if (javaVersion >= 10 || JavaVersion.current().isJava10Compatible) {
        options.release.set(javaVersion)
    }
}

// ===== Java toolchain =====
java {
    val javaVer = JavaVersion.toVersion(javaVersion)
    if (JavaVersion.current() < javaVer) {
        toolchain.languageVersion.set(JavaLanguageVersion.of(javaVersion))
    }
    withSourcesJar()
}

// ===== Jar 설정: Fabric/Mixin impl 클래스 번들 방지 =====
// 이 클래스들이 mod jar에 포함되면 classloader 충돌(ClassCastException) 발생.
tasks.withType<Jar> { duplicatesStrategy = DuplicatesStrategy.EXCLUDE }
tasks.named<Jar>("jar") {
    exclude(
        "org/spongepowered/**",
        "org/spongepowered/asm/**",
        "net/fabricmc/loader/**",
        "org/objectweb/asm/**",
        "com/llamalad7/mixinextras/**"
    )
}

// ===== 런 태스크 설정 =====
// 실행 전 cleanSharedMods → prepareModsFolder 순서 보장
tasks.named("prepareModsFolder") {
    mustRunAfter(rootProject.tasks.named("cleanSharedMods"))
}

tasks.withType<JavaExec>().configureEach {
    val isRunTask = name == "runClient" || name == "runServer" ||
        "devlaunchinjector" in name.lowercase()
    if (isRunTask) {
        jvmArgs("-Dfile.encoding=UTF-8")
        javaLauncher.set(javaToolchains.launcherFor {
            languageVersion.set(JavaLanguageVersion.of(javaVersion))
        })
        dependsOn(rootProject.tasks.named("cleanSharedMods"))
        dependsOn("prepareModsFolder")
        dependsOn("generateDLIConfig")
        dependsOn("generateRemapClasspath")
    }
}

// ===== processResources =====
tasks.processResources {
    val props = mapOf(
        "version" to project.version,
        "minecraft_version" to mcVersion,
        "loader_version" to loaderVersion
    )
    inputs.properties(props)
    filteringCharset = "UTF-8"
    filesMatching("fabric.mod.json") { expand(props) }
}


// ===== SSOT: rootProject gradle.properties 키 패턴 =====
// mc_<version>_version       → Minecraft 버전 (예: 1.21.1)
// mc_<version>_fabric_yarn   → Yarn 매핑
// mc_<version>_fabric_loader → Fabric Loader 버전
// mc_<version>_fabric_api    → Fabric API 버전
// mc_<version>_java          → 대상 Java 버전 (예: 21)

val mcVersion      = rootProject.property("mc_1_21_1_version").toString()
val yarnMappings   = rootProject.property("mc_1_21_1_fabric_yarn").toString()
val loaderVersion  = rootProject.property("mc_1_21_1_fabric_loader").toString()
val fabricApiVersion = rootProject.property("mc_1_21_1_fabric_api").toString()
val javaVersion    = rootProject.property("mc_1_21_1_java").toString().toInt()

group   = project.group
version = project.version

// ===== 필수 컴파일 설정 =====
tasks.withType<JavaCompile>().configureEach {
    options.encoding = "UTF-8"
    options.compilerArgs.add("-Xlint:-processing")   // annotation processor 경고 억제
    if (javaVersion >= 10 || JavaVersion.current().isJava10Compatible) {
        options.release.set(javaVersion)
    }
}

// ===== 필수 Jar 설정 =====
// Fabric/Mixin 구현 클래스가 mod jar에 번들되면 classloader 충돌 발생
tasks.withType<Jar> { duplicatesStrategy = DuplicatesStrategy.EXCLUDE }
tasks.named<Jar>("jar") {
    exclude(
        "org/spongepowered/**",
        "net/fabricmc/loader/**",
        "org/objectweb/asm/**",
        "com/llamalad7/mixinextras/**"
    )
}

