// Skeleton build of the terrain Forge 1.21.1 port; not a supported target yet.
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
