//plugins {
//    id("fabric-loom") version "1.6.12"
//    `java-library`
//    id("maven-publish")
//}
//
//val mcVersion = rootProject.property("mc_1_21_1_version").toString()
//val yarnMappings = rootProject.property("mc_1_21_1_fabric_yarn").toString()
//val loaderVersion = rootProject.property("mc_1_21_1_fabric_loader").toString()
//val fabricApiVersion = rootProject.property("mc_1_21_1_fabric_api").toString()
//val javaVersion = rootProject.property("mc_1_21_1_java").toString().toInt()
//
//group = project.group
//version = project.version
//
//loom {
//    splitEnvironmentSourceSets()
//    mods {
//        val mod = create("buildpali-ai")
//        mod.sourceSet(sourceSets.main.get())
//    }
//}
//
//repositories {
//    mavenCentral()
//    maven("https://maven.fabricmc.net/")
//}
//
//configurations {
//    // Only exclude mixinextras from specific classpaths to avoid classloader conflicts
//    named("runtimeClasspath") {
//        exclude(group = "io.github.llamalad7", module = "mixinextras-fabric")
//    }
//}
//dependencies {
//    // 1. 로직 모듈들
//    implementation(project(":api")) {
//        exclude(group = "net.fabricmc")
//        exclude(group = "org.spongepowered")
//    }
//    implementation(project(":ai:logic")) {
//        exclude(group = "net.fabricmc")
//        exclude(group = "org.spongepowered")
//    }
//    implementation(project(":core:logic")) {
//        exclude(group = "net.fabricmc")
//        exclude(group = "org.spongepowered")
//    }
//
//    // 2. [최후의 수단] Core 모드를 '문자열 경로'로 직접 지정 (순환 참조 원천 봉쇄)
//    // Core 프로젝트의 빌드 경로를 직접 계산합니다.
//    val coreBuildDir = rootProject.projectDir.resolve("core/mod-fabric-1_21_1/build/libs")
//
//    // Core 모드의 파일명 패턴 (gradle.properties나 archiveName에 따라 다를 수 있음)
//    // 보통: buildpali-core-fabric-1_21_1-0.1.0-SNAPSHOT.jar
//    // Dev Jar: buildpali-core-fabric-1_21_1-0.1.0-SNAPSHOT-dev.jar
//    // (만약 파일명이 다르면 폴더를 직접 확인해서 이름을 맞춰주세요)
//    val jarName = "buildpali-core-fabric-1_21_1-${project.version}"
//
//    val coreDevJar = coreBuildDir.resolve("$jarName-dev.jar")
//    val coreRemapJar = coreBuildDir.resolve("$jarName.jar")
//
//    // 파일이 실제로 디스크에 있을 때만 가져옴
//    if (coreDevJar.exists()) {
//        compileOnly(files(coreDevJar))
//    }
//    if (coreRemapJar.exists()) {
//        modLocalRuntime(files(coreRemapJar))
//    }
//
//    // 3. Fabric + Minecraft
//    minecraft("com.mojang:minecraft:$mcVersion")
//    mappings("net.fabricmc:yarn:$yarnMappings:v2")
//    modImplementation("net.fabricmc:fabric-loader:$loaderVersion")
//    modImplementation("net.fabricmc.fabric-api:fabric-api:$fabricApiVersion")
//
//    // 4. 기타
//    implementation("com.google.code.gson:gson:2.10.1")
//    implementation("org.slf4j:slf4j-api:1.7.36")
//    compileOnly("com.mojang:brigadier:${rootProject.property("brigadier_version")}")
//    testImplementation("com.mojang:brigadier:${rootProject.property("brigadier_version")}")
//}
//
//tasks.withType<JavaCompile>().configureEach {
//    options.encoding = "UTF-8"
//    if (javaVersion >= 10 || JavaVersion.current().isJava10Compatible) {
//        options.release.set(javaVersion)
//    }
//}
//
//java {
//    val javaVer = JavaVersion.toVersion(javaVersion)
//    if (JavaVersion.current() < javaVer) {
//        toolchain.languageVersion.set(JavaLanguageVersion.of(javaVersion))
//    }
//    withSourcesJar()
//}
//
//tasks.processResources {
//    inputs.property("version", project.version)
//    filesMatching("fabric.mod.json") {
//        expand("version" to project.version)
//    }
//}
//
//// 자동 빌드 트리거 및 의존성 설정
//tasks.named("runClient") {
//    dependsOn(rootProject.project(":core:mod-fabric-1_21_1").tasks.named("remapJar"))
//    dependsOn(rootProject.project(":core:mod-fabric-1_21_1").tasks.named("jar"))
//}