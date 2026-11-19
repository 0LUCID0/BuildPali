import org.gradle.api.plugins.JavaPluginExtension
import org.gradle.jvm.toolchain.JavaLanguageVersion

// Root subprojects block already applies `java-library` and configures Java/toolchain.

plugins {
    `java-library`
}

// Give this module a unique published name to avoid clashes with other ':*:logic' projects
base {
    archivesName.set("core-logic")
}

// Distinct group prevents dependency resolution from collapsing other '*:logic' projects into this one
group = "dev.buildpali.core.logic"

// Force Java 8 toolchain and compatibility for this module to satisfy project policy
java {
    toolchain.languageVersion.set(JavaLanguageVersion.of(8))
    sourceCompatibility = JavaVersion.VERSION_1_8
    targetCompatibility = JavaVersion.VERSION_1_8
}

dependencies {
    // Core logic depends on the API module
    api(project(":api"))
    // logging: the game's SLF4J at run time (not bundled); tests get its no-op default
    compileOnly("org.slf4j:slf4j-api:${rootProject.property("slf4j_version")}")
    testImplementation("org.slf4j:slf4j-api:${rootProject.property("slf4j_version")}")

    // Use SSOT version from root gradle.properties
    implementation("com.google.code.gson:gson:${rootProject.property("gson_version")}")
    implementation("org.java-websocket:Java-WebSocket:1.5.4")


    // High-performance primitive collections for BlockStateRegistry
    implementation("it.unimi.dsi:fastutil:${rootProject.property("fastutil_version")}")


    // Testing dependencies (using SSOT versions)
    testImplementation("org.junit.jupiter:junit-jupiter-api:${rootProject.property("junit_version")}")
    // The test engine must be on the runtime classpath (testRuntimeOnly) to avoid Gradle auto-loading deprecation
    testRuntimeOnly("org.junit.jupiter:junit-jupiter-engine:${rootProject.property("junit_version")}")
    testImplementation("org.junit.jupiter:junit-jupiter-params:${rootProject.property("junit_version")}")


    // Tests should not depend on 3dio; core provides local test helpers

    // Add other shared libraries here if needed
    // implementation("org.slf4j:slf4j-api:2.0.5")
}

// Create or fetch packedTest source set, then configure sources (separate steps improve Kotlin DSL type inference)
val packedTestSourceSet = sourceSets.findByName("packedTest") ?: sourceSets.create("packedTest")
// Configure source directories explicitly
packedTestSourceSet.java.srcDir("src/packedTest/java")
packedTestSourceSet.resources.srcDir("src/packedTest/resources")

// Ensure packedTest can see main output (so tests can reference main classes like BatchQueueImpl)
packedTestSourceSet.compileClasspath += sourceSets["main"].output
packedTestSourceSet.runtimeClasspath += sourceSets["main"].output

// Add JUnit dependencies for the packedTest source set (configurations are created by sourceSet)
dependencies {
    add("packedTestImplementation", "org.junit.jupiter:junit-jupiter-api:${rootProject.property("junit_version")}")
    add("packedTestRuntimeOnly", "org.junit.jupiter:junit-jupiter-engine:${rootProject.property("junit_version")}")
    add("packedTestRuntimeOnly", platform("org.junit:junit-bom:${rootProject.property("junit_version")}"))
    add("packedTestRuntimeOnly", "org.junit.platform:junit-platform-launcher")
    add("packedTestImplementation", "org.junit.jupiter:junit-jupiter-params:${rootProject.property("junit_version")}")


    // Allow packed tests to use Gson for JSON parsing
    add("packedTestImplementation", "com.google.code.gson:gson:${rootProject.property("gson_version")}")


    // Ensure packed tests can compile against the project's API module
    add("packedTestImplementation", project(":api"))
    add("packedTestImplementation", "org.slf4j:slf4j-api:${rootProject.property("slf4j_version")}")
}

// Register a test task that runs the packedTest source set using JUnit Platform
tasks.register<Test>("packedTest") {
    description = "Runs packed-path focused unit tests"
    group = "verification"
    testClassesDirs = packedTestSourceSet.output.classesDirs
    classpath = classpath + packedTestSourceSet.runtimeClasspath

    useJUnitPlatform()
    systemProperty("file.encoding", "UTF-8")
}

// Ensure JUnit 5 engine runs for all Test tasks
(tasks.withType<Test>()).configureEach {
    useJUnitPlatform()
    // InputExceptionKeysTest reads core's lang files: a lang change reruns it
    inputs.dir("../mod-fabric-1_21_1/src/main/resources/assets/buildpali-core/lang")
}

// Benchmarks (@Tag("benchmark")) only print measurements: kept out of the unit suite, run on their own
tasks.named<Test>("test") {
    useJUnitPlatform { excludeTags("benchmark") }
}
tasks.register<Test>("benchmarkTest") {
    description = "Runs the benchmarks (@Tag(\"benchmark\")): measurements, not pass/fail checks"
    group = "verification"
    testClassesDirs = sourceSets["test"].output.classesDirs
    classpath = sourceSets["test"].runtimeClasspath
    useJUnitPlatform { includeTags("benchmark") }
    testLogging { showStandardStreams = true }
}

// Make sure the created packedTest task runs as part of 'check'
// Disabled to avoid potential circular task dependency during multi-project builds
//tasks.named("check").configure {
//    dependsOn(tasks.named("packedTest"))
//}

// Run the manual schematic transform test via Gradle
tasks.register<JavaExec>("runSchematicTransformTest") {
    group = "verification"
    description = "Run the SchematicTransformTest main class"
    mainClass.set("dev.buildpali.core.logic.clipboard.schematic.test.SchematicTransformTest")
    classpath = classpath + sourceSets["main"].runtimeClasspath
    // Use toolchain's Java launcher
    javaLauncher.set(javaToolchains.launcherFor {
        languageVersion.set(JavaLanguageVersion.of(8))
    })
}
subprojects {
    repositories {
        maven("https://maven.fabricmc.net/")
        mavenCentral()
        mavenLocal()
    }
}
