// ai/logic - AI 편집 로직 (Java 8)

plugins {
    `java-library`
}

// Avoid artifact name collision with other logic modules
base {
    archivesName.set("ai-logic")
}

// Unique group keeps this module distinct from other '*:logic' artifacts
group = "dev.buildpali.ai.logic"

// Java 8 toolchain 강제
java {
    toolchain.languageVersion.set(JavaLanguageVersion.of(8))
}

dependencies {
    // API 모듈 의존
    api(project(":api"))
}
subprojects {
    repositories {
        maven("https://maven.fabricmc.net/")
        mavenCentral()
        mavenLocal()
    }
}
