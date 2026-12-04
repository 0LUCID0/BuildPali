import org.gradle.api.GradleException

/*
 * Static audit: the repeatable checks from the 2026-11-17 review (docs/AUDITS.md), so nobody has to remember them.
 *   ./gradlew staticAudit      (CI runs it before the unit tests)
 * Checks
 *   1. Markdown links to files that do not exist
 *   2. *Test / *Tests classes JUnit never runs (no @Test: a main() that only prints)
 *   3. Tests that assert nothing (assertTrue(true))
 *   4. JUnit versions written in a build file instead of gradle.properties (junit_version)
 *   5. docs/FEATURES.md evidence that does not exist (a `...Test` class, or a harness case missing from RUN_ORDER)
 *   6. GUI dock sizing/clipping guard: wide horizontal Sizing.fixed(>120) or CENTER-aligned wide canvas in dock panels/ui
 * Judgement calls (do the docs describe what the code does, are the expected values right) stay in docs/AUDITS.md.
 */

val auditExcludes = listOf(
    "**/build/**", "**/.gradle/**", "**/.claude/**", "**/node_modules/**",
    "graphify-out/**", "scratch/**", "datasets/**", "libs/**", "mcp_servers/**", "ml/.venv/**"
)

tasks.register("staticAudit") {
    group = "verification"
    description = "Static checks: broken doc links, tests JUnit never runs, empty assertions, hard-coded JUnit versions, FEATURES.md evidence"
    val root = rootDir
    doLast {
        val problems = mutableListOf<String>()
        fun rel(f: File) = f.relativeTo(root).invariantSeparatorsPath

        // 1. broken markdown links
        val link = Regex("""\]\(([^)#\s]+)(#[^)]*)?\)""")
        fileTree(root) { include("**/*.md"); exclude(auditExcludes) }.forEach { md ->
            // links inside code (fenced blocks, `inline`) are examples such as "#perlin[0.05](stone,dirt)"
            var inFence = false
            val prose = md.readLines().filter { line ->
                if (line.trimStart().startsWith("```")) { inFence = !inFence; false } else !inFence
            }.joinToString("\n").replace(Regex("`[^`\n]*`"), "")
            link.findAll(prose).forEach { m ->
                val target = m.groupValues[1]
                if (target.contains("://") || target.startsWith("mailto:")) return@forEach
                if (!File(md.parentFile, target).exists()) problems += "${rel(md)}: broken link -> $target"
            }
        }

        // 2 and 3. test sources
        fileTree(root) { include("**/src/test/**/*.java"); exclude(auditExcludes) }.forEach { f ->
            val text = f.readText()
            val name = f.nameWithoutExtension
            val isTestClass = name.endsWith("Test") || name.endsWith("Tests")
            val hasTest = Regex("""@(Test|ParameterizedTest|RepeatedTest|TestFactory)\b""").containsMatchIn(text)
            if (isTestClass && !hasTest && !text.contains("abstract class"))
                problems += "${rel(f)}: named like a test but has no @Test (JUnit never runs it)"
            if (Regex("""assertTrue\(\s*true\s*\)""").containsMatchIn(text))
                problems += "${rel(f)}: assertTrue(true) checks nothing"
        }

        // 4. JUnit versions belong in gradle.properties
        val junitLiteral = Regex(""""org\.junit[.\w]*:[\w-]+:\d[^"]*"""")
        fileTree(root) { include("**/build.gradle.kts", "**/build.gradle"); exclude(auditExcludes) }.forEach { b ->
            junitLiteral.findAll(b.readText()).forEach { m ->
                problems += "${rel(b)}: hard-coded ${m.value} (use junit_version from gradle.properties)"
            }
        }

        // 5. docs/FEATURES.md evidence (last column of each feature row) must exist
        val features = File(root, "docs/FEATURES.md")
        if (features.exists()) {
            val testClasses = fileTree(root) { include("**/src/*est*/**/*.java"); exclude(auditExcludes) }
                .map { it.nameWithoutExtension }.toSet()
            val harness = File(root, "gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/util/testing/HarnessRegistry.java")
            val runOrder = Regex("""static final String\[] RUN_ORDER = \{(.*?)};""", RegexOption.DOT_MATCHES_ALL)
                .find(harness.readText())?.groupValues?.get(1).orEmpty()
            val cases = Regex(""""([a-z0-9_.]+)"""").findAll(runOrder).map { it.groupValues[1] }.toSet()
            val row = Regex("""^\| [A-Z]+-\d+ \|""")
            features.readLines().filter { row.containsMatchIn(it) }.forEach { line ->
                val id = line.split("|")[1].trim()
                val evidence = line.trimEnd().removeSuffix("|").substringAfterLast("|")
                Regex("`([^`]+)`").findAll(evidence).map { it.groupValues[1] }.forEach { e ->
                    when {
                        Regex("""\w+Tests?""").matches(e) && e !in testClasses ->
                            problems += "docs/FEATURES.md $id: test class $e not found"
                        Regex("""[a-z]+\.[a-z0-9_]+""").matches(e) && e !in cases ->
                            problems += "docs/FEATURES.md $id: harness case $e not in RUN_ORDER"
                    }
                }
            }
        }

        // 6. GUI dock sizing/clipping guard (MIN_DOCK_WIDTH=130 -> ~120px safe inner width)
        val dockMinInnerW = 120
        val wideFixedWidth = Regex("""(?:sizing|verticalFlow|horizontalFlow|stack|size|button|textBox)\s*\([^;\n]*?Sizing\.fixed\(\s*(\d+)\s*\)\s*,""")
        val wideNamedWidth = Regex("""Sizing\.fixed\(\s*(?:DetailScreen|WorldSlice)\.W\s*\)\s*,""")
        val centerFixedCanvas = Regex("""HorizontalAlignment\.CENTER\)\s*;\s*(?:\r?\n\s*){1,3}\w+\.child\(\s*canvas\s*\)""")
        fileTree(root) {
            include("gui/mod-fabric-1_21_1/src/client/java/**/client/view/panels/**/*.java")
            include("gui/mod-fabric-1_21_1/src/client/java/**/client/ui/**/*.java")
            exclude(auditExcludes)
        }.forEach { f ->
            val text = f.readText()
            wideFixedWidth.findAll(text).forEach { m ->
                val w = m.groupValues[1].toIntOrNull() ?: 0
                if (w > dockMinInnerW) {
                    problems += "${rel(f)}: horizontal Sizing.fixed($w) exceeds dock inner budget ($dockMinInnerW px); use Sizing.fill(100) or responsive scaling"
                }
            }
            if (wideNamedWidth.containsMatchIn(text)) {
                problems += "${rel(f)}: fixed canvas width (DetailScreen.W/WorldSlice.W) clips on 130px default docks; use Sizing.fill(100)"
            }
            if (centerFixedCanvas.containsMatchIn(text)) {
                problems += "${rel(f)}: HorizontalAlignment.CENTER with fixed canvas clips left edge on narrow docks; use HorizontalAlignment.LEFT or responsive scaling"
            }
        }

        // 7. §9.9 Korean glossary banned terms across all module ko_kr.json files
        val bannedGlossaryTerms = listOf(
            "히스토리", "회로도", "홀로그램", "물체", "그러데이션",
            "속성 검사기", "속성 편집기", "라이브러리 & 월드", "채팅+에이전트", "AI 코파일럿", "3D 입출력"
        )
        fileTree(root) {
            include("**/src/main/resources/assets/*/lang/ko_kr.json")
            exclude(auditExcludes)
        }.forEach { langFile ->
            langFile.readLines().forEachIndexed { idx, line ->
                if (line.contains("\"gui.palette.kw.")) return@forEachIndexed
                for (term in bannedGlossaryTerms) {
                    if (line.contains(term)) {
                        problems += "${rel(langFile)}:${idx + 1}: §9.9 banned glossary term '$term'"
                    }
                }
            }
        }

        if (problems.isNotEmpty()) {
            problems.sorted().forEach { logger.error(it) }
            throw GradleException("staticAudit: ${problems.size} problem(s)")
        }
        logger.lifecycle("staticAudit: no problems")
    }
}
