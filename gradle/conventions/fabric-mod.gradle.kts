import org.gradle.api.tasks.compile.JavaCompile
import org.gradle.jvm.toolchain.JavaLanguageVersion
import org.gradle.kotlin.dsl.withType

/*
 * BuildPali Fabric Mod Convention
 * - 공통 Java 설정 (Java 21, UTF-8)
 * - 공통 리포지토리
 * - 공통 태스크 설정
 * - 통합 Minecraft 게임 디렉토리 설정
 */

// 1) Apply java-library if not applied
if (extensions.findByType<org.gradle.api.plugins.JavaPluginExtension>() == null) {
    apply(plugin = "java-library")
}

// 2) Common Java settings for Fabric mods (Java 21)
extensions.findByType<org.gradle.api.plugins.JavaPluginExtension>()?.apply {
    toolchain.languageVersion.set(JavaLanguageVersion.of(21))
    withSourcesJar()
}

// 3) Common encoding
tasks.withType<JavaCompile>().configureEach {
    options.encoding = "UTF-8"
}

// 4) Common repositories
repositories {
    mavenCentral()
    maven("https://maven.fabricmc.net/")
}

// 5) Helper function to get SSOT property from root
fun ssot(key: String): String {
    return rootProject.property(key).toString()
}

// Expose SSOT helper as extra property
extra["ssot"] = { key: String -> ssot(key) }


