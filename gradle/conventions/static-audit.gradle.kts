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
 *   7. Korean glossary terms the screen spec bans, in ko_kr.json
 *   8. Tracked files without a description, descriptions that only repeat the name, 600+ line Java files without
 *      a Parts: list, packages without package-info.java (AGENT.md "Docs")
 *   9. docs/files/ out of date with the descriptions (regenerate with ./gradlew fileMap)
 *  10. Class names in docs/ and package-info.java that are not in the repo nor in docs/external-names.txt
 * Judgement calls (do the docs describe what the code does, are the expected values right) stay in docs/AUDITS.md.
 */

// ── file descriptions (AGENT.md "Docs") ──────────────────────────────────────────────────────────────────────────

/** Paths (from the repo root) left out of descriptions and the file map. */
val describeSkip = listOf("graphify-out/", "docs/files/", "libs/", "datasets/", "scratch/", "mcp_servers/", "ml/.venv/")

fun trackedFiles(root: File): List<String> {
    // tracked files and new ones git does not ignore (a file added in this change is checked before it is committed)
    val p = ProcessBuilder("git", "-c", "core.quotepath=off", "ls-files", "-z", "--cached", "--others", "--exclude-standard")
        .directory(root).start()
    val out = p.inputStream.readBytes().toString(Charsets.UTF_8)
    p.waitFor()
    return out.split('\u0000').filter { it.isNotBlank() && describeSkip.none { s -> it.startsWith(s) } && File(root, it).isFile }
}

/** Javadoc / block-comment text without the comment marks, tags dropped, whitespace folded. */
fun cleanComment(raw: String): String = raw
    .lines().joinToString(" ") { it.trim().removePrefix("/**").removePrefix("/*").removeSuffix("*/").trimStart('*', ' ') }
    .substringBefore(" @param").substringBefore(" @return").substringBefore(" @author").substringBefore(" @since")
    .replace(Regex("""\{@(?:link|linkplain|code|value)\s+([^}]*)}"""), "$1")
    .replace(Regex("<[^>]+>"), " ")
    .replace(Regex("\\s+"), " ").trim()

fun firstSentence(text: String): String {
    val m = Regex("""^(.+?[.!?])(\s|$)""").find(text)
    val s = (m?.groupValues?.get(1) ?: text).trim()
    return if (s.length > 220) s.take(217).trimEnd() + "..." else s
}

class FileDesc(val text: String?, val full: String)

val typeDecl = Regex("""^(?:public |protected |private |final |abstract |sealed |non-sealed |strictfp |static )*(?:class|interface|enum|record|@interface) \w""")

fun javaDesc(lines: List<String>, packageInfo: Boolean): FileDesc {
    val at = if (packageInfo) lines.indexOfFirst { it.startsWith("package ") } else lines.indexOfFirst { typeDecl.containsMatchIn(it) }
    if (at < 0) return FileDesc(null, "")
    var i = at - 1
    while (i >= 0 && (lines[i].isBlank() || lines[i].trimStart().startsWith("@"))) i--
    if (i < 0 || !lines[i].trimEnd().endsWith("*/")) return FileDesc(null, "")
    var j = i
    while (j >= 0 && !lines[j].contains("/**")) j--
    if (j < 0) return FileDesc(null, "")
    val text = cleanComment(lines.subList(j, i + 1).joinToString("\n"))
    return FileDesc(text.ifBlank { null }?.let { firstSentence(it) }, text)
}

fun leadingComment(lines: List<String>, hash: Boolean): String? {
    var i = 0
    fun skippable(l: String) = l.isBlank() || l.startsWith("#!") || l.startsWith("import ") || l.startsWith("@file:") ||
        l.startsWith("# -*-") || l.startsWith("#requires", true)
    while (i < lines.size && i < 60 && skippable(lines[i].trim())) i++
    if (i >= lines.size) return null
    val l = lines[i].trim()
    val buf = mutableListOf<String>()
    when {
        l.startsWith("/*") -> { var k = i; while (k < lines.size) { buf += lines[k]; if (lines[k].contains("*/")) break; k++ } }
        l.startsWith("<#") -> { var k = i; while (k < lines.size) { buf += lines[k].replace("<#", "").replace("#>", ""); if (lines[k].contains("#>")) break; k++ } }
        l.startsWith("\"\"\"") || l.startsWith("'''") -> {
            val q = l.take(3); var k = i
            while (k < lines.size) { buf += lines[k].replace(q, ""); if (k > i && lines[k].contains(q) || (k == i && l.length > 3 && l.drop(3).contains(q))) break; k++ }
        }
        l.startsWith("//") -> { var k = i; while (k < lines.size && lines[k].trim().startsWith("//")) { buf += lines[k].trim().removePrefix("//"); k++ } }
        hash && l.startsWith("#") -> { var k = i; while (k < lines.size && lines[k].trim().startsWith("#")) { buf += lines[k].trim().trimStart('#'); k++ } }
    }
    val t = cleanComment(buf.joinToString("\n"))
    return t.ifBlank { null }?.let { firstSentence(it) }
}

/** The FILES.md lines `- `glob` — description`, per folder (repo-relative, "" for the root). */
fun filesMdEntries(root: File, tracked: List<String>): Map<String, List<Pair<java.nio.file.PathMatcher, String>>> {
    val entry = Regex("""^\s*[-*]\s+`([^`]+)`\s*(?:—|–|-|:)\s*(.+)$""")
    return tracked.filter { it == "FILES.md" || it.endsWith("/FILES.md") }.associate { md ->
        val dir = md.substringBeforeLast("/", "")
        dir to File(root, md).readLines().mapNotNull { entry.find(it) }.map { m ->
            java.nio.file.FileSystems.getDefault().getPathMatcher("glob:" + m.groupValues[1]) to m.groupValues[2].trim()
        }
    }
}

/** What a tracked file says it is for, or null when it says nothing. */
fun describe(root: File, path: String, filesMd: Map<String, List<Pair<java.nio.file.PathMatcher, String>>>): FileDesc {
    val name = path.substringAfterLast("/")
    val ext = name.substringAfterLast(".", "").lowercase()
    val f = File(root, path)
    fun lines() = try { f.readLines() } catch (e: Exception) { emptyList() }
    val own: FileDesc? = when {
        ext == "java" -> javaDesc(lines(), name == "package-info.java")
        ext in setOf("kts", "gradle") -> FileDesc(leadingComment(lines(), false), "")
        ext in setOf("py", "ps1", "sh", "properties", "toml", "yml", "yaml", "cfg") -> FileDesc(leadingComment(lines(), true), "")
        ext == "md" -> FileDesc(lines().firstOrNull { it.startsWith("#") }?.trimStart('#')?.trim(), "")
        else -> null
    }
    if (own?.text != null) return own
    var dir = path.substringBeforeLast("/", "")
    while (true) {
        val rel = if (dir.isEmpty()) path else path.removePrefix("$dir/")
        filesMd[dir]?.firstOrNull { it.first.matches(java.nio.file.Paths.get(rel)) }?.let { return FileDesc(it.second, "") }
        if (dir.isEmpty()) break
        dir = dir.substringBeforeLast("/", "")
    }
    return own ?: FileDesc(null, "")
}

/** The generated file map: one Markdown file per top-level folder, plus an index. */
fun buildFileMap(root: File): Map<String, String> {
    val tracked = trackedFiles(root)
    val filesMd = filesMdEntries(root, tracked)
    val byTop = tracked.groupBy { if (it.contains("/")) it.substringBefore("/") else "root" }.toSortedMap()
    val out = linkedMapOf<String, String>()
    val header = "> `./gradlew fileMap`이 만든 파일입니다. 손으로 고치지 마세요. 설명의 원본은 각 파일의 머리 설명, package-info.java, FILES.md입니다(AGENT.md \"Docs\").\n"
    val index = StringBuilder("# 파일 지도\n\n").append(header).append("\n| 영역 | 파일 수 |\n|---|---|\n")
    byTop.forEach { (top, paths) ->
        val sb = StringBuilder("# 파일 지도: $top\n\n").append(header)
        paths.groupBy { it.substringBeforeLast("/", "") }.toSortedMap().forEach { (dir, files) ->
            val pkg = files.firstOrNull { it.endsWith("/package-info.java") }?.let { describe(root, it, filesMd).text }
            sb.append("\n## ").append(if (dir.isEmpty()) "(루트)" else dir).append('\n')
            if (pkg != null) sb.append('\n').append(pkg).append('\n')
            sb.append('\n')
            files.sorted().filter { !it.endsWith("/package-info.java") }.forEach { p ->
                val d = describe(root, p, filesMd).text ?: "(설명 없음)"
                sb.append("- `").append(p.substringAfterLast("/")).append("` — ").append(d.replace("\n", " ")).append('\n')
            }
        }
        out["$top.md"] = sb.toString()
        index.append("| [").append(top).append("](").append(top).append(".md) | ").append(paths.size).append(" |\n")
    }
    out["README.md"] = index.toString()
    return out
}

tasks.register("fileMap") {
    group = "documentation"
    description = "Writes docs/files/ (the file map) from each file's own description, package-info.java and FILES.md"
    val root = rootDir
    doLast {
        val dir = File(root, "docs/files")
        dir.mkdirs()
        val map = buildFileMap(root)
        dir.listFiles()?.filter { it.isFile && it.name.endsWith(".md") && it.name !in map }?.forEach { it.delete() }
        map.forEach { (name, text) -> File(dir, name).writeText(text) }
        logger.lifecycle("fileMap: ${map.size} files in docs/files")
    }
}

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

        // 8. every tracked file says what it is for; long Java files list their parts; packages have package-info
        val tracked = trackedFiles(root)
        val filesMd = filesMdEntries(root, tracked)
        val filler = setOf("the", "a", "an", "of", "for", "and", "class", "interface", "enum", "record", "file", "module",
            "helper", "helpers", "utility", "utilities", "util", "utils", "this", "main", "base", "impl", "implementation")
        fun words(s: String) = s.replace(Regex("([a-z0-9])([A-Z])"), "$1 $2").lowercase()
            .split(Regex("""[^\p{L}\p{N}]+""")).filter { it.isNotBlank() }
        tracked.forEach { p ->
            val d = describe(root, p, filesMd)
            val name = p.substringAfterLast("/").substringBeforeLast(".")
            if (d.text == null) { problems += "$p: no description (AGENT.md \"Docs\")"; return@forEach }
            if (!p.endsWith("package-info.java") && words(d.text).all { it in filler || it in words(name) })
                problems += "$p: description only repeats the name: \"${d.text}\""
            if (p.endsWith(".java") && !p.endsWith("package-info.java")) {
                val n = File(root, p).readLines().size
                if (n >= 600 && !d.full.contains("Parts:")) problems += "$p: $n lines without a Parts: list in its Javadoc"
            }
        }
        tracked.filter { it.endsWith(".java") && !it.contains("/src/test/") }
            .map { it.substringBeforeLast("/") }.toSet()
            .filter { "$it/package-info.java" !in tracked }
            .forEach { problems += "$it: package without package-info.java" }

        // 9. the file map matches the descriptions
        val mapDir = File(root, "docs/files")
        buildFileMap(root).forEach { (name, text) ->
            val f = File(mapDir, name)
            if (!f.exists() || f.readText() != text) problems += "docs/files/$name: out of date (run ./gradlew fileMap)"
        }

        // 10. class names in docs and package-info exist (or are known external names)
        val classes = tracked.filter { it.endsWith(".java") }.map { it.substringAfterLast("/").removeSuffix(".java") }.toMutableSet()
        tracked.filter { it.endsWith(".java") }.forEach { p ->
            Regex("""(?:class|interface|enum|record) (\w+)""").findAll(File(root, p).readText()).forEach { classes += it.groupValues[1] }
        }
        val external = File(root, "docs/external-names.txt").takeIf { it.exists() }?.readLines()
            ?.map { it.substringBefore("#").trim() }?.filter { it.isNotEmpty() }?.toSet() ?: emptySet()
        val camel = Regex("""^[A-Z][a-z0-9]+(?:[A-Z][A-Za-z0-9]*)+$""")
        val records = setOf("docs/CHANGELOG.md", "docs/AUDITS.md")
        tracked.filter { p ->
            (p.endsWith(".md") && p !in records && (p.startsWith("docs/") || p.matches(Regex("""[^/]+/README\.md|[^/]+/[^/]+/README\.md|AGENT\.md""")))) ||
                p.endsWith("package-info.java")
        }.forEach { p ->
            val text = File(root, p).readText()
            if (text.contains("<!-- names: record -->")) return@forEach
            val refs = Regex("""`([A-Z][A-Za-z0-9]+)`""").findAll(text).map { it.groupValues[1] } +
                Regex("""\{@link(?:plain)?\s+([A-Z][A-Za-z0-9]+)""").findAll(text).map { it.groupValues[1] }
            refs.filter { camel.matches(it) && it !in classes && it !in external }.toSet()
                .forEach { problems += "$p: names $it, which is not in the repo (or add it to docs/external-names.txt)" }
        }

        if (problems.isNotEmpty()) {
            problems.sorted().forEach { logger.error(it) }
            throw GradleException("staticAudit: ${problems.size} problem(s)")
        }
        logger.lifecycle("staticAudit: no problems")
    }
}
