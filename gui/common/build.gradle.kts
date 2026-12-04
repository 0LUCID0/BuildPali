// Builds gui/common: editor helpers with no Minecraft or loader types (layout math, colour math, search), unit tested headless.
plugins {
    `java-library`
}

dependencies {
    api(project(":api"))

    implementation("it.unimi.dsi:fastutil:${rootProject.property("fastutil_version")}")

    testImplementation("org.junit.jupiter:junit-jupiter-api:${rootProject.property("junit_version")}")
    testRuntimeOnly("org.junit.jupiter:junit-jupiter-engine:${rootProject.property("junit_version")}")
}

tasks.test {
    useJUnitPlatform()
}
