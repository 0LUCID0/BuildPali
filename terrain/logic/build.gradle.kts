// terrain/logic - 지형 생성 로직 (Java 8)

plugins {
    `java-library`
}

// Unique archive name prevents coordinate clashes with other modules also named 'logic'
base {
    archivesName.set("terrain-logic")
}

// Distinct group keeps this artifact from colliding with other logic modules
group = "dev.buildpali.terrain.logic"

// Java 8 toolchain 강제
java {
    toolchain.languageVersion.set(JavaLanguageVersion.of(8))
}

dependencies {
    // API 모듈 의존
    api(project(":api"))
    // logging: the game's SLF4J at run time (not bundled); tests get its no-op default
    compileOnly("org.slf4j:slf4j-api:${rootProject.property("slf4j_version")}")
    testImplementation("org.slf4j:slf4j-api:${rootProject.property("slf4j_version")}")

    // Testing dependencies (using SSOT versions)
    testImplementation("org.junit.jupiter:junit-jupiter-api:${rootProject.property("junit_version")}")
    testRuntimeOnly("org.junit.jupiter:junit-jupiter-engine:${rootProject.property("junit_version")}")
}

tasks.test {
    useJUnitPlatform()
}

subprojects {
    repositories {
        maven("https://maven.fabricmc.net/")
        mavenCentral()
        mavenLocal()
    }
}
