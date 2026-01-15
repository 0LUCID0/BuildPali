plugins {
    `java-library`
}

// Minimal module stub - Forge implementation pending
// group and version are inherited from root build.gradle.kts

repositories {
    mavenCentral()
}

dependencies {
    implementation(project(":api"))
    implementation(project(":terrain:logic"))
}

subprojects {
    repositories {
        maven("https://maven.fabricmc.net/")
        mavenCentral()
        mavenLocal()
    }
}
