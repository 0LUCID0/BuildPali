import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import java.util.zip.ZipEntry
import java.io.FileInputStream
import java.io.ByteArrayInputStream
import java.io.FileOutputStream

plugins {
    id("fabric-loom") version "1.7.4"
    `java-library`
    id("maven-publish")
}

val mcVersion = rootProject.property("mc_1_21_1_version").toString()
val yarnMappings = rootProject.property("mc_1_21_1_fabric_yarn").toString()
val loaderVersion = rootProject.property("mc_1_21_1_fabric_loader").toString()
val fabricApiVersion = rootProject.property("mc_1_21_1_fabric_api").toString()
val javaVersion = rootProject.property("mc_1_21_1_java").toString().toInt()

group = project.group
version = project.version

loom {
    splitEnvironmentSourceSets()
    mods {
        val mod = create("buildpali-gui")
        mod.sourceSet(sourceSets.main.get())
        mod.sourceSet(sourceSets.getByName("client"))
    }

    // ���� Minecraft ���� ���͸� (���?���?����)
    val relativeGameDir = "../../../.gradle/mc-run"
    runConfigs.configureEach {
        ideConfigGenerated(true)
        runDir = relativeGameDir
    }
}


// ====== owo-lib 패치 ======
// Korean 문자 경로 문제를 피하기 위해 Gradle user home에 저장
val patchedOwoLibOutputFile = File(gradle.gradleUserHomeDir, "caches/buildpali-patched/owo-lib-patched.jar")
run {
    if (!patchedOwoLibOutputFile.exists()) {
        // modCompileOnly는 이미 wispforest 저장소를 사용하므로 여기서 owo-lib를 찾음
        // 또는 Gradle 캐시에서 직접 찾기
        val owoLibJar = File(gradle.gradleUserHomeDir, "caches/modules-2/files-2.1/io.wispforest/owo-lib/0.12.15.4+1.21")
            .walkTopDown().maxDepth(3)
            .firstOrNull { it.name.endsWith(".jar") && !it.name.contains("sources") }
        try {
            val originalJar = owoLibJar
            if (originalJar != null) {
                patchedOwoLibOutputFile.parentFile.mkdirs()
                val zipIn = ZipInputStream(FileInputStream(originalJar))
                val zipOut = ZipOutputStream(FileOutputStream(patchedOwoLibOutputFile))
                try {
                    var entry = zipIn.nextEntry
                    var endecJiJBytes: ByteArray? = null
                    while (entry != null) {
                        val bytes = zipIn.readBytes()
                        val newEntry = ZipEntry(entry.name)
                        zipOut.putNextEntry(newEntry)
                        if (entry.name == "owo.mixins.json") {
                            val original = String(bytes, Charsets.UTF_8)
                            var patched = original
                            for (mixin in listOf("DataResultMixin\$DataResultErrorMixin", "DataResultMixin", "NbtCompoundMixin")) {
                                patched = patched.replace(",\n    \"$mixin\"", "").replace("\"$mixin\",\n    ", "").replace("\"$mixin\"", "")
                            }
                            zipOut.write(patched.toByteArray(Charsets.UTF_8))
                            logger.lifecycle("✅ gui: owo-lib patched")
                        } else {
                            // endec JiJ는 인라인하지 않음 (FabricLoaderImpl classloader 오류 방지)
                            zipOut.write(bytes)
                        }
                        zipOut.closeEntry()
                        entry = zipIn.nextEntry
                    }
                    if (endecJiJBytes != null) {
                        val endecZipIn = ZipInputStream(ByteArrayInputStream(endecJiJBytes))
                        var endecEntry = endecZipIn.nextEntry
                        while (endecEntry != null) {
                            if (endecEntry.name.endsWith(".class") && !endecEntry.isDirectory) {
                                try { zipOut.putNextEntry(ZipEntry(endecEntry.name)); zipOut.write(endecZipIn.readBytes()); zipOut.closeEntry() } catch (e: Exception) { }
                            }
                            endecEntry = endecZipIn.nextEntry
                        }
                        endecZipIn.close()
                    }
                } finally { zipIn.close(); zipOut.finish(); zipOut.close() }
            }
        } catch (e: Exception) { logger.warn("⚠️ gui: patch failed: ${e.message}") }
    }
}

repositories {
    mavenCentral()
    maven("https://maven.fabricmc.net/")
    maven("https://maven.wispforest.io")
}

dependencies {
    // 1. ���� ����
    implementation(project(":api")) {
        exclude(group = "net.fabricmc")
        exclude(group = "org.spongepowered")
    }
    implementation(project(":core:logic")) {
        exclude(group = "net.fabricmc")
        exclude(group = "org.spongepowered")
    }

    // 2. Core ���?'���?Midlands'
    val coreBuildDir = rootProject.projectDir.resolve("core/mod-fabric-1_21_1/build/libs")
    val jarName = "buildpali-core-fabric-1_21_1-${project.version}"
    val coreDevJar = coreBuildDir.resolve("$jarName-dev.jar")

    if (coreDevJar.exists()) {
        compileOnly(files(coreDevJar))
    }
    // Do not add core remapped jar into modLocalRuntime; it can trigger remapJar metadata rewrite failures.

    // 3. Fabric + Minecraft
    minecraft("com.mojang:minecraft:$mcVersion")
    mappings("net.fabricmc:yarn:$yarnMappings:v2")
    // Use Loom-standard loader wiring to avoid app classloader conflicts.
    modImplementation("net.fabricmc:fabric-loader:$loaderVersion")
    // Fabric API
    modImplementation("net.fabricmc.fabric-api:fabric-api:$fabricApiVersion")
    // External GUI framework (non-vanilla): Owo UI
    // 컴파일용: modCompileOnlyApi는 main+client 양쪽 source set에 compile classpath 노출
    // 런타임용: 패치된 버전을 prepareModsFolder에서 mods 폴더로 복사
    modCompileOnlyApi("io.wispforest:owo-lib:0.12.15.4+1.21") {
        exclude(group = "net.fabricmc.fabric-api")
    }

    // Dev runtime-only UI helper (not bundled into mod jars)
    // modmenu�� mods ������ ���� �ε� (modLocalRuntime�� FabricLoaderImpl classloader ���� ����)

    // Rely on Loom/Fabric Loader for ASM runtime wiring.

    // 4. ��Ÿ
    implementation("com.google.code.gson:gson:2.10.1")
    implementation("org.slf4j:slf4j-api:1.7.36")
    compileOnly("com.mojang:brigadier:${rootProject.property("brigadier_version")}")
    testImplementation("com.mojang:brigadier:${rootProject.property("brigadier_version")}")
}

tasks.withType<JavaCompile>().configureEach {
    options.encoding = "UTF-8"
    if (javaVersion >= 10 || JavaVersion.current().isJava10Compatible) {
        options.release.set(javaVersion)
    }
}

java {
    val javaVer = JavaVersion.toVersion(javaVersion)
    if (JavaVersion.current() < javaVer) {
        toolchain.languageVersion.set(JavaLanguageVersion.of(javaVersion))
    }
    withSourcesJar()
}

tasks.processResources {
    val props = mapOf(
        "version" to project.version,
        "minecraft_version" to mcVersion,
        "loader_version" to loaderVersion
    )
    inputs.properties(props)
    filteringCharset = "UTF-8"
    filesMatching("fabric.mod.json") {
        expand(props)
    }
}

tasks.withType<Jar> {
    duplicatesStrategy = DuplicatesStrategy.EXCLUDE
}

// Prevent bundling Fabric/Mixin impl classes into the mod jar to avoid classloader duplication
tasks.named<Jar>("jar") {
    exclude(
        "org/spongepowered/**",
        "org/spongepowered/asm/**",
        "net/fabricmc/loader/**",
        "org/objectweb/asm/**",
        "com/llamalad7/mixinextras/**"
    )
}

tasks.register("prepareModsFolder") {
    dependsOn(":core:mod-fabric-1_21_1:build")

    doLast {
        val modsDir = rootProject.file("../.gradle/mc-run/mods")
        modsDir.mkdirs()

        // ���� mods ������ buildpali-* jar ���� (�ٸ� ���?�ܿ� jar �浹 ����)
        modsDir.listFiles()
            ?.filter { it.isFile && it.name.startsWith("buildpali-") }
            ?.forEach { it.delete() }

        fun latestJarIn(dir: File): File? {
            if (!dir.exists()) return null
            return dir.listFiles()
                ?.filter { f ->
                    f.isFile && f.name.endsWith(".jar") &&
                        !f.name.endsWith("-sources.jar") &&
                        !f.name.endsWith("-javadoc.jar")
                }
                ?.maxByOrNull { it.lastModified() }
        }

        val coreJar = latestJarIn(rootProject.file("core/mod-fabric-1_21_1/build/libs"))
            ?: latestJarIn(rootProject.file("core/mod-fabric-1_21_1/build/devlibs"))

        if (coreJar?.exists() == true) {
            coreJar.copyTo(modsDir.resolve("buildpali-core.jar"), overwrite = true)
            println("??Copied ${coreJar.name} -> buildpali-core.jar (gui individual run)")
        } else {
            println("?�️ buildpali-core.jar not found for gui individual run")
        }

        val modMenuRepoDir = File(gradle.gradleUserHomeDir, "caches/modules-2/files-2.1/com.terraformersmc/modmenu")
        val modMenuJar = if (modMenuRepoDir.exists()) {
            modMenuRepoDir.walkTopDown().maxDepth(5).firstOrNull { f ->
                f.isFile && f.name.startsWith("modmenu-") && f.name.endsWith(".jar") && !f.name.endsWith("-sources.jar")
            }
        } else null
        if (modMenuJar != null) {
            modMenuJar.copyTo(modsDir.resolve(modMenuJar.name), overwrite = true)
            println("✅ Copied modmenu")
        }

        // 패치된 owo-lib (DataResultMixin/NbtCompoundMixin 제거)를 mods 폴더에 복사
        // modImplementation(files(...))은 FabricLoaderImpl classloader 오류 유발하므로 mods 폴더 방식 사용
        if (patchedOwoLibOutputFile.exists()) {
            patchedOwoLibOutputFile.copyTo(modsDir.resolve("owo-lib-patched.jar"), overwrite = true)
            println("✅ Copied patched owo-lib -> owo-lib-patched.jar")
        } else {
            println("⚠️ Patched owo-lib not found, run will fail with DataResultMixin")
        }

        // endec를 mods 폴더에 직접 복사 (MapCarrier 클래스 제공)
        // owo-lib의 JiJ endec 추출이 Korean 경로 문제로 실패할 수 있으므로 직접 제공
        val endecRepoDir = File(gradle.gradleUserHomeDir, "caches/modules-2/files-2.1/io.wispforest/endec")
        val endecJar = if (endecRepoDir.exists()) {
            endecRepoDir.walkTopDown().maxDepth(4)
                .firstOrNull { f -> f.isFile && f.name.startsWith("endec-") && f.name.endsWith(".jar") && !f.name.contains("sources") }
        } else null
        if (endecJar != null) {
            endecJar.copyTo(modsDir.resolve(endecJar.name), overwrite = true)
            println("✅ Copied ${endecJar.name}")
        } else {
            println("⚠️ endec jar not found in Gradle cache")
        }
    }
}

tasks.withType<JavaExec>().configureEach {
    if (name == "runClient" || name == "runServer") {
        javaLauncher.set(
            javaToolchains.launcherFor {
                languageVersion.set(JavaLanguageVersion.of(rootProject.property("mc_1_21_1_java").toString()))
            }
        )
        dependsOn("prepareModsFolder")
    }
}

// ====== owo-lib ?�치 (?�정 ?�계?�서 즉시 ?�행) ======
// dev ?�경?�서 DataResultMixin/NbtCompoundMixin??MixinExtras ClassCastException?�로 ?�래???�발.
// ?�당 mixin?�을 owo.mixins.json?�서 ?�거???�치 jar�??�성?�여 ?�용.
// Loom???�정 ?�계?�서 modImplementation??처리?��?�? ?�일??미리 ?�성?�야 ??