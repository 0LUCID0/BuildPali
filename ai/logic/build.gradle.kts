// ai/logic - AI 편집 로직 (Java 8)

plugins {
    `java-library`
}

// Give this module a unique published name to avoid clashes
base {
    archivesName.set("ai-logic")
}

group = "dev.buildpali.ai.logic"

// Java 8 toolchain 강제 — 마인크래프트 전 버전 호환 대상
java {
    toolchain.languageVersion.set(JavaLanguageVersion.of(8))
    withSourcesJar()
}

repositories {
    mavenCentral()
}

dependencies {
    // the fixed block rules (what a block is made of, what a circuit holds) are core's; core never depends on ai
    implementation(project(":api"))
    implementation(project(":core:logic"))
    // logging: the game's SLF4J at run time (not bundled); tests get its no-op default
    compileOnly("org.slf4j:slf4j-api:${rootProject.property("slf4j_version")}")
    testImplementation("org.slf4j:slf4j-api:${rootProject.property("slf4j_version")}")
    implementation("com.google.code.gson:gson:${rootProject.property("gson_version")}")

    // Test dependencies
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
