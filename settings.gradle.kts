// Declares the Gradle projects (api, the logic and platform modules per Minecraft version and loader) and plugin repositories.
pluginManagement {
    repositories {
        // 플러그인(loom, forgegradle 등) 받아오는 리포지토리
        gradlePluginPortal()
        mavenCentral()
        maven("https://maven.fabricmc.net/")
        maven("https://maven.minecraftforge.net/")
    }
    // plugin versions live in gradle.properties: fabric_loom_version (mod-fabric), forge_gradle_version (mod-forge)
    val fabricLoomVersion = settings.providers.gradleProperty("fabric_loom_version").get()
    val forgeGradleVersion = settings.providers.gradleProperty("forge_gradle_version").get()
    plugins {
        id("fabric-loom") version fabricLoomVersion
        id("net.minecraftforge.gradle") version forgeGradleVersion
    }
}

// (선택) 라이브러리 의존성 공통 리포지토리
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.PREFER_PROJECT)
    repositories {
        maven("https://maven.fabricmc.net/")
        mavenCentral()
        maven("https://maven.minecraftforge.net/")
    }
}

rootProject.name = "buildpali"

// ===== 모듈 include =====
// 순서: api → core → gui → terrain → 3dio → ai (여러 모듈을 나열하는 곳은 모두 이 순서; build.gradle.kts의 moduleOrder)

// API (Java 8)
include("api")

// Core 모듈
include("core:logic")
include("core:mod-fabric-1_21_1")
include("core:mod-forge-1_21_1")

// GUI 모듈
include("gui:common")
include("gui:mod-fabric-1_21_1")
include("gui:mod-forge-1_21_1")

// Terrain 모듈
include("terrain:logic")
include("terrain:mod-fabric-1_21_1")
include("terrain:mod-forge-1_21_1")

// 3D I/O 모듈
include("3dio:logic")
include("3dio:mod-fabric-1_21_1")
include("3dio:mod-forge-1_21_1")

// AI 모듈
include("ai:logic")
include("ai:mod-fabric-1_21_1")
include("ai:mod-forge-1_21_1")
