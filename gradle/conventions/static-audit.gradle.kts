import org.gradle.api.GradleException

/*
 * Static audit: the repeatable checks from the 2026-11-17 review (docs/AUDITS.md), so nobody has to remember them.
 *   ./gradlew staticAudit      (CI runs it before the unit tests)
 * Checks
 *   1. Markdown links to files that do not exist
 *   2. *Test / *Tests classes JUnit never runs (no @Test: a main() that only prints)
 *   3. Tests that assert nothing (assertTrue(true))
 *   4. JUnit versions written in a build file instead of gradle.properties (junit_version)
 * Judgement calls (do the docs describe what the code does, are the expected values right) stay in docs/AUDITS.md.
 */

val auditExcludes = listOf(
    "**/build/**", "**/.gradle/**", "**/.claude/**", "**/node_modules/**",
    "graphify-out/**", "scratch/**", "datasets/**", "libs/**", "mcp_servers/**", "ml/.venv/**"
)

tasks.register("staticAudit") {
    group = "verification"
    description = "Static checks: broken doc links, tests JUnit never runs, empty assertions, hard-coded JUnit versions"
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

        if (problems.isNotEmpty()) {
            problems.sorted().forEach { logger.error(it) }
            throw GradleException("staticAudit: ${problems.size} problem(s)")
        }
        logger.lifecycle("staticAudit: no problems")
    }
}
