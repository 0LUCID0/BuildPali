plugins {
    `java-library`
}

dependencies {
    api(project(":api"))

    implementation("it.unimi.dsi:fastutil:${rootProject.property("fastutil_version")}")

    testImplementation("org.junit.jupiter:junit-jupiter-api:${rootProject.property("junit_version")}")
    testRuntimeOnly("org.junit.jupiter:junit-jupiter-engine:${rootProject.property("junit_version")}")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

tasks.test {
    useJUnitPlatform()
}
