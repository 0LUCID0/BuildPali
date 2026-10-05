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
    // Core logic should NOT be a dependency of ai:logic to avoid circular coupling.
    // If ai:logic needs shared types, depend on :api instead.
    implementation(project(":api"))
    // logging: the game's SLF4J at run time (not bundled); tests get its no-op default
    compileOnly("org.slf4j:slf4j-api:${rootProject.property("slf4j_version")}")
    testImplementation("org.slf4j:slf4j-api:${rootProject.property("slf4j_version")}")
    implementation("com.google.code.gson:gson:${rootProject.property("gson_version")}")

    // Remove direct core dependency if present in templates
    // implementation(project(":core:logic"))

    // Test dependencies
    testImplementation("org.junit.jupiter:junit-jupiter-api:5.10.0")
    testRuntimeOnly("org.junit.jupiter:junit-jupiter-engine:5.10.0")
    // Required by Gradle 8.3+ for JUnit Platform test execution
    testRuntimeOnly("org.junit.platform:junit-platform-launcher:1.10.0")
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
