// 3dio/logic - 파일 I/O 로직 (Java 8)

plugins {
    `java-library`
}

// Ensure artifact coordinates don't collide with other '*:logic' projects
base {
    archivesName.set("3dio-logic")
}

// Separate group avoids clashes with other logic modules named 'logic'
group = "dev.buildpali.3dio.logic"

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


    // GSON for JSON-based formats
    implementation("com.google.code.gson:gson:${rootProject.property("gson_version")}")

    testImplementation("org.junit.jupiter:junit-jupiter-api:${rootProject.property("junit_version")}")
    testRuntimeOnly("org.junit.jupiter:junit-jupiter-engine:${rootProject.property("junit_version")}")
}

tasks.withType<Test>().configureEach {
    useJUnitPlatform()
}
subprojects {
    repositories {
        maven("https://maven.fabricmc.net/")
        mavenCentral()
        mavenLocal()
    }
}
