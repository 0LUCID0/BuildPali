// Builds the public API jar (Java 8, no Minecraft or loader types) that every BuildPali module and extension compiles against.
import org.gradle.jvm.toolchain.JavaLanguageVersion

plugins {
    `java-library`
}

// Ensure API artifact is compatible with Java 8 so logic modules can depend on it
java {
    toolchain.languageVersion.set(JavaLanguageVersion.of(8))
}

dependencies {
    // JSR-305 for @Nullable and other annotations (using SSOT version)
    compileOnly("com.google.code.findbugs:jsr305:${rootProject.property("jsr305_version")}")

    // Testing dependencies (using SSOT versions)
    testImplementation("org.junit.jupiter:junit-jupiter-api:${rootProject.property("junit_version")}")
    testRuntimeOnly("org.junit.jupiter:junit-jupiter-engine:${rootProject.property("junit_version")}")
}

tasks.test {
    useJUnitPlatform()
} // Optional: if you want to publish the API as its own artifact later
// (you can skip this for now)
/*
plugins {
    `maven-publish`
}

publishing {
    publications {
        register<MavenPublication>("mavenJava") {
            from(components["java"])
        }
    }
}
*/
subprojects {
    repositories {
        maven("https://maven.fabricmc.net/")
        mavenCentral()
        mavenLocal()
    }
}
