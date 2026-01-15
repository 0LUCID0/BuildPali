import org.gradle.api.GradleException
import org.gradle.api.plugins.JavaPluginExtension
import org.gradle.api.tasks.compile.JavaCompile
import org.gradle.jvm.toolchain.JavaLanguageVersion
import org.gradle.kotlin.dsl.findByType
import org.gradle.kotlin.dsl.withType

/*
 * BuildPali Logic Guard Convention (Perfectionist + Brigadier-only + No-doc-string false positives)
 * - Java 8 강제
 * - 금지 의존성 검사(선언된 deps만, resolving 없음)
 * - 금지 소스 패턴 검사(main+test)
 *   - 주석/문자열/문자 리터럴 내부는 검사 제외(문서/테스트용 문자열 오탐 방지)
 * - 파일 I/O 1회 + fast-pass 최적화
 */

// 1) Ensure Java plugin
if (extensions.findByType<JavaPluginExtension>() == null) {
    apply(plugin = "java-library")
}

// 2) Enforce Java 8 toolchain and compatibility
extensions.findByType<JavaPluginExtension>()!!.apply {
    toolchain.languageVersion.set(JavaLanguageVersion.of(8))
    sourceCompatibility = org.gradle.api.JavaVersion.VERSION_1_8
    targetCompatibility = org.gradle.api.JavaVersion.VERSION_1_8
}

// 3) Enforce encoding
tasks.withType<JavaCompile>().configureEach {
    options.encoding = "UTF-8"
}

// 태스크가 이미 존재하면 건너뛰기
if (tasks.findByName("checkArchitecture") == null) {

val checkArchitecture = tasks.register("checkArchitecture") {
    group = "verification"
    description = "Enforces BuildPali Logic rules (forbidden deps + forbidden source patterns) for main/test."

    doLast {
        val errors = StringBuilder()
        var violationCount = 0

        // -------------------------
        // [A] Forbidden Dependencies (declared only)
        // -------------------------
        val forbiddenGroupPrefixes = listOf(
            "net.fabricmc",
            "net.minecraftforge",
            "net.neoforged",
            "net.minecraft",
            "com.mojang",
            "org.lwjgl"
        )

        fun isAllowedDependencyException(group: String, name: String): Boolean {
            // ✅ Brigadier만 허용
            return group == "com.mojang" && name == "brigadier"
        }

        val targetConfigNames = setOf(
            "api",
            "implementation",
            "compileOnly",
            "runtimeOnly",
            "testImplementation",
            "testCompileOnly",
            "testRuntimeOnly"
        )

        for (cfg in project.configurations) {
            if (cfg.name !in targetConfigNames) continue

            for (dep in cfg.dependencies) {
                val g = dep.group ?: ""
                val n = dep.name ?: ""
                if (isAllowedDependencyException(g, n)) continue

                if (forbiddenGroupPrefixes.any { g.startsWith(it) }) {
                    violationCount++
                    errors.appendLine("🔴 VIOLATION in dependencies (config='${cfg.name}')")
                    errors.appendLine("   Artifact: ${dep.group}:${dep.name}:${dep.version}")
                    errors.appendLine("   Rule: Logic modules cannot depend on Minecraft/Loader/Native artifacts (Brigadier only exception).")
                    errors.appendLine()
                }
            }
        }

        // -------------------------
        // [B] Forbidden Source Patterns (main + test)
        //     - 주석/문자열/문자 리터럴 내부는 검사 제외
        // -------------------------
        val javaExt = extensions.findByType<JavaPluginExtension>()
        if (javaExt == null) {
            // Skip source pattern check if java plugin is not applied
            // This can happen for some module types
            return@doLast
        }

        // "코드 영역"에서만 금지할 패턴들
        val forbiddenPatterns = listOf(
            "net.minecraft.",
            "net.fabricmc.",
            "net.minecraftforge.",
            "net.neoforged.",
            "org.lwjgl.",
            "com.mojang." // ✅ 기본 차단, brigadier만 예외
        )

        fun isAllowedSourceException(lineCodeOnly: String): Boolean {
            // ✅ com.mojang.brigadier.* 는 허용
            // (lineCodeOnly는 주석/문자열 제거된 코드만 포함)
            return lineCodeOnly.contains("com.mojang.brigadier.")
        }

        val mainFiles = javaExt.sourceSets.getByName("main").allSource.files
        val testFiles = javaExt.sourceSets.getByName("test").allSource.files

        val allJavaFiles = (mainFiles + testFiles)
            .asSequence()
            .filter { it.isFile && it.extension.equals("java", ignoreCase = true) }
            .distinct()
            .toList()

        for (file in allJavaFiles) {
            val relPath = file.relativeTo(project.projectDir)

            val text = try {
                file.readText(Charsets.UTF_8) // ✅ 1회 I/O
            } catch (e: Exception) {
                violationCount++
                errors.appendLine("🔴 VIOLATION: File encoding/read error in $relPath")
                errors.appendLine("   Reason: ${e.message}")
                errors.appendLine("   Rule: All source files must be readable as UTF-8.")
                errors.appendLine()
                continue
            }

            // Fast-pass: 원문에 패턴이 하나도 없으면 스킵 (문자열/주석 포함이라도 일단 비용 절감)
            if (forbiddenPatterns.none { text.contains(it) }) continue

            // 주석/문자열 제거 후 라인 단위로 검사 (block comment 상태는 라인 간 유지)
            var inBlockComment = false

            fun stripToCodeOnly(line: String): String {
                val sb = StringBuilder(line.length)
                var i = 0
                var inString = false
                var inChar = false
                var escape = false

                while (i < line.length) {
                    val c = line[i]
                    val next = if (i + 1 < line.length) line[i + 1] else '\u0000'

                    if (inBlockComment) {
                        if (c == '*' && next == '/') {
                            inBlockComment = false
                            sb.append("  ")
                            i += 2
                            continue
                        }
                        sb.append(' ')
                        i++
                        continue
                    }

                    if (inString) {
                        // 문자열 내부는 공백 처리
                        if (escape) {
                            escape = false
                            sb.append(' ')
                            i++
                            continue
                        }
                        if (c == '\\') {
                            escape = true
                            sb.append(' ')
                            i++
                            continue
                        }
                        if (c == '"') {
                            inString = false
                            sb.append(' ')
                            i++
                            continue
                        }
                        sb.append(' ')
                        i++
                        continue
                    }

                    if (inChar) {
                        // char 리터럴 내부는 공백 처리
                        if (escape) {
                            escape = false
                            sb.append(' ')
                            i++
                            continue
                        }
                        if (c == '\\') {
                            escape = true
                            sb.append(' ')
                            i++
                            continue
                        }
                        if (c == '\'') {
                            inChar = false
                            sb.append(' ')
                            i++
                            continue
                        }
                        sb.append(' ')
                        i++
                        continue
                    }

                    // line comment 시작
                    if (c == '/' && next == '/') {
                        // 나머지는 주석
                        sb.append(' ')
                        i++
                        while (i < line.length) {
                            sb.append(' ')
                            i++
                        }
                        break
                    }

                    // block comment 시작
                    if (c == '/' && next == '*') {
                        inBlockComment = true
                        sb.append("  ")
                        i += 2
                        continue
                    }

                    // 문자열/문자 리터럴 시작
                    if (c == '"') {
                        inString = true
                        sb.append(' ')
                        i++
                        continue
                    }
                    if (c == '\'') {
                        inChar = true
                        sb.append(' ')
                        i++
                        continue
                    }

                    // 일반 코드 문자
                    sb.append(c)
                    i++
                }

                return sb.toString()
            }

            val lines = text.lineSequence().toList()
            for (idx in lines.indices) {
                val rawLine = lines[idx]
                val lineNo = idx + 1

                val codeOnly = stripToCodeOnly(rawLine)

                // 패키지 선언부는 오탐/의미 없으므로 제외
                val trimmed = codeOnly.trim()
                if (trimmed.startsWith("package ")) continue
                if (trimmed.isEmpty()) continue

                // 패턴 검사
                var hit = false
                for (p in forbiddenPatterns) {
                    if (!codeOnly.contains(p)) continue

                    // com.mojang.* 인데 brigadier면 허용
                    if (p == "com.mojang." && isAllowedSourceException(codeOnly)) {
                        continue
                    }

                    // blaze3d는 com.mojang.blaze3d.로 직접 잡는 대신
                    // com.mojang. 전체 차단에 포함되지만, brigadier만 예외.
                    hit = true
                    violationCount++
                    errors.appendLine("🔴 VIOLATION in $relPath:$lineNo")
                    errors.appendLine("   Code: ${rawLine.trim()}")
                    errors.appendLine("   Rule: Logic modules must be platform-agnostic (No $p).")
                    errors.appendLine()
                }

                // hit 자체는 카운트/리포트에 반영되므로 별도 처리 없음
                if (hit) {
                    // 다음 라인 계속
                }
            }
        }

        if (violationCount > 0) {
            throw GradleException(
                """
                |
                |=============================================================
                |🚨 BUILDPALI ARCHITECTURE VIOLATION DETECTED 🚨
                |=============================================================
                |Found $violationCount violations in a Logic module.
                |Logic modules must remain Pure Java (Java 8) and platform-agnostic.
                |(Only exception: com.mojang:brigadier)
                |
                $errors
                |=============================================================
                """.trimMargin()
            )
        }
    }
}

// 5) checkArchitecture는 수동 실행만 (./gradlew checkArchitecture)
// 순환 의존성 방지를 위해 자동 와이어링 비활성화

} // end if (tasks.findByName("checkArchitecture") == null)
