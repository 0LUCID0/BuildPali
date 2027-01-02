import org.gradle.api.GradleException

/*
 * Static audit: the repeatable checks from the 2026-11-17 review (docs/AUDITS.md), so nobody has to remember them.
 *   ./gradlew staticAudit      (CI runs it before the unit tests)
 * Checks
 *   1. Markdown links to files that do not exist
 *   2. *Test / *Tests classes JUnit never runs (no @Test: a main() that only prints)
 *   3. Tests that assert nothing (assertTrue(true))
 *   4. JUnit versions written in a build file instead of gradle.properties (junit_version)
 *   5. docs/spec/FEATURES.md evidence that does not exist (a `...Test` class, or a harness case missing from RUN_ORDER)
 *   6. GUI dock sizing/clipping guard: wide horizontal Sizing.fixed(>120) or CENTER-aligned wide canvas in dock panels/ui
 *   7. Korean glossary terms the screen spec bans, in ko_kr.json
 *   8. Tracked files without a description, descriptions that only repeat the name, 600+ line Java files without
 *      a Parts: list, packages without package-info.java (AGENTS.md "Docs")
 *   9. docs/files/ out of date with the descriptions (regenerate with ./gradlew fileMap)
 *  10. Class names in docs/ and package-info.java that are not in the repo nor in docs/external-names.txt
 *  11. Spec items: only in docs/spec/, unique ids, evidence that exists, related code that resolves
 *  12. docs/spec/COMMANDS.md out of date with the command tree and help text (./gradlew commandRef)
 *  13. /bp commands in docs that the tracked command tree (docs/spec/command-tree.txt) does not have
 *  14. Hand-written last-updated lines in docs
 *  15. Version labels and notes on older forms in the user guides (one version before release)
 *  24. Packets clients send are registered in ClientPackets only, which takes a permission and a rate limit for each
 *  25. Saved files are written through SafeFiles only (a crash or a full disk leaves the old file whole)
 *  26. Classes nobody names, language keys nobody uses, @Deprecated code (core, api, terrain, 3dio, ai)
 *  27. a packet name written out instead of WireFormat.id (the name carries the number of its format)
 *  28. Version-independent modules (api, core/logic, gui/common) must not import Minecraft, loader, ImGui, or LWJGL
 *  29. Messages to a client sent past ModClients, which asks whether the client takes them
 *  30. Text.translatable of our own keys on the server: a client without the mod shows the key
 *  31. Harness cases and HarnessRegistry.RUN_ORDER: each listed once, none missing, none nobody defines (also before a harness run starts)
 *  32. Markdown tables without a blank line before them: the site shows them as text
 *  33. AI model names in the public guides and language files: they go out of date; link to the official lists
 *  34. Every page in the site menus (mkdocs.yml, mkdocs.en.yml) has its page in the other language (PAGES in bp-docs.js)
 * Judgement calls (do the docs describe what the code does, are the expected values right) stay in docs/AUDITS.md.
 */

// ── file descriptions (AGENTS.md "Docs") ──────────────────────────────────────────────────────────────────────────

/** Paths (from the repo root) left out of descriptions and the file map. */
val describeSkip = listOf("graphify-out/", "docs/files/", "docs/spec/STATUS.md", "docs/spec/evidence.tsv", "docs/spec/confirmed.tsv", "libs/", "datasets/", "scratch/", "mcp_servers/", "ml/.venv/")

fun trackedFiles(root: File): List<String> {
    // tracked files and new ones git does not ignore (a file added in this change is checked before it is committed)
    val p = ProcessBuilder("git", "-c", "core.quotepath=off", "ls-files", "-z", "--cached", "--others", "--exclude-standard")
        .directory(root).redirectError(ProcessBuilder.Redirect.INHERIT).start()
    val out = p.inputStream.readBytes().toString(Charsets.UTF_8)
    check(p.waitFor() == 0) { "Git could not enumerate repository files in $root" }
    val paths = out.split('\u0000').filter { it.isNotBlank() && describeSkip.none { s -> it.startsWith(s) } && File(root, it).isFile }
    check(paths.isNotEmpty()) { "Git returned no project files in $root" }
    return paths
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
    val header = "> `./gradlew fileMap`이 만든 파일입니다. 손으로 고치지 마세요. 설명의 원본은 각 파일의 머리 설명, package-info.java, FILES.md입니다(AGENTS.md \"Docs\").\n"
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

// ── spec items (AGENTS.md "Docs"): behaviour docs promise, its evidence, and when it was last confirmed ──────────────

class SpecItem(val id: String, val doc: String, val line: Int, val text: String, val evidence: List<String>, val code: List<String>)

val specIdPattern = Regex("""[A-Z]{2,}(?:-[A-Z0-9]+)*-\d+""")

/** Rows of every Markdown table whose header has ID, 증거 and 관련 코드. */
fun specItems(root: File, tracked: List<String>): List<SpecItem> {
    val out = mutableListOf<SpecItem>()
    fun ticks(s: String) = Regex("`([^`]+)`").findAll(s).map { it.groupValues[1].trim() }.toList()
    tracked.filter { it.endsWith(".md") && !it.startsWith("docs/files/") }.forEach { p ->
        var cols: List<String>? = null
        File(root, p).readLines().forEachIndexed { i, raw ->
            val l = raw.trim()
            if (!l.startsWith("|")) { cols = null; return@forEachIndexed }
            val cells = l.trim('|').split("|").map { it.trim() }
            val c = cols
            if (c == null) {
                if ("ID" in cells && "증거" in cells && "관련 코드" in cells) cols = cells
                return@forEachIndexed
            }
            if (cells.all { it.matches(Regex("[-: ]*")) }) return@forEachIndexed
            fun col(n: String) = cells.getOrElse(c.indexOf(n)) { "" }
            val id = col("ID")
            if (!specIdPattern.matches(id)) return@forEachIndexed
            // the column named 서술/기능, else the one after ID (tables name it 요구, 동작, ...)
            val text = c.firstOrNull { it == "서술" || it == "기능" }?.let { col(it) }
                ?: cells.getOrElse(c.indexOf("ID") + 1) { "" }
            val evCell = col("증거")
            val ev = ticks(evCell) + (if (evCell.contains("수동")) listOf("수동") else emptyList())
            out += SpecItem(id, p, i + 1, text, ev, ticks(col("관련 코드")))
        }
    }
    check(out.isNotEmpty()) { "No specification rows found in $root" }
    return out
}

/** One line per evidence (test class or harness case): last run, its result, last pass (UTC ISO). */
class EvidenceRecord(val lastRun: String, val result: String, val lastPass: String)

fun readTsv(f: File): List<List<String>> =
    if (!f.exists()) emptyList() else f.readLines().filter { it.isNotBlank() && !it.startsWith("#") }.map { it.split('\t') }

fun readEvidence(f: File): MutableMap<String, EvidenceRecord> =
    readTsv(f).filter { it.size >= 4 }.associate { it[0] to EvidenceRecord(it[1], it[2], it[3]) }.toMutableMap()

/** A generated file as it was written: git checks text out with CRLF on Windows, which is no difference. */
fun File.readLf() = readText().replace("\r\n", "\n")

/** Writes a generated file, waiting out short locks (Google Drive, the IDE) and leaving it alone when nothing changed. */
fun writeGenerated(f: File, text: String) {
    f.parentFile.mkdirs()
    if (f.exists() && f.readLf() == text) return
    var last: java.io.IOException? = null
    repeat(120) {  // up to a minute: Drive holds a file it is uploading for longer than 10 s
        try { f.writeText(text); return } catch (e: java.io.IOException) { last = e; Thread.sleep(500) }
    }
    throw last!!
}

// ── command tree (harness case docs.command_tree_dump) and the command reference generated from it ──
class TreeNode {
    val literals = sortedMapOf<String, TreeNode>()
    var hasArg = false
    var redirect = false
}

class CommandTree(val root: TreeNode) {
    /** The leading words that are not a command path, or null when the words fit the tree. */
    fun unknownPrefix(words: List<String>): String? {
        var node = root
        words.forEachIndexed { i, w ->
            if (node.redirect) return null
            val next = node.literals[w]
            if (next != null) { node = next; return@forEachIndexed }
            // an argument takes the word; a node with nothing below means the rest is values or prose
            if ((node.hasArg && node !== root) || (node.literals.isEmpty() && !node.hasArg)) return null
            return words.subList(0, i + 1).joinToString(" ")
        }
        return null
    }
}

fun commandTreeLines(root: File): List<String>? =
    File(root, "docs/spec/command-tree.txt").takeIf { it.isFile }?.readLines()?.filter { it.startsWith("bp") }

fun commandTree(root: File): CommandTree? {
    val lines = commandTreeLines(root) ?: return null
    val top = TreeNode()
    lines.forEach { raw ->
        val redirect = raw.endsWith("-> (redirect)")
        val tokens = raw.removeSuffix("-> (redirect)").trim().split(" ").drop(1)
        var node = top
        for (t in tokens) {
            if (t.startsWith("<")) { node.hasArg = true; break }
            node = node.literals.getOrPut(t) { TreeNode() }
        }
        if (redirect) node.redirect = true
    }
    return CommandTree(top)
}

/** Generates the Markdown command reference table from command-tree.txt and the chosen locale help strings. */
fun commandReference(root: File, english: Boolean = false): String? {
    val lines = commandTreeLines(root)?.filter { !it.endsWith("-> (redirect)") } ?: return null
    val langCode = if (english) "en_us" else "ko_kr"
    val langFile = File(root, "core/mod-fabric-1_21_1/src/main/resources/assets/buildpali-core/lang/$langCode.json")
    @Suppress("UNCHECKED_CAST")
    val lang = (groovy.json.JsonSlurper().parse(langFile) as Map<String, Any?>).mapValues { it.value?.toString().orEmpty() }
    fun literalPrefix(l: String) = l.split(" ").takeWhile { !it.startsWith("<") }.joinToString(" ")
    val all = lines.toSet()
    val maximal = lines.filter { l -> all.none { it.startsWith("$l ") } }
    val forms = maximal.groupBy { literalPrefix(it) }
    val paths = forms.keys.filter { it != "bp" && !it.startsWith("bp <") }.sorted()
    fun cell(s: String) = s.replace("|", "\\|")
    val sb = StringBuilder()
    if (english) {
        sb.append("# Command Reference\n\n")
        sb.append("<!-- Generated by ./gradlew commandRef from docs/spec/command-tree.txt and the in-game help texts (help.cmd.*). Do not edit. -->\n\n")
        sb.append("Every `/bp` command with its arguments and the description shown by the in-game help. Usage and examples are in the [Command Guide](../guides/COMMAND_GUIDE.md). ")
        sb.append("Commands of the optional `ai` and `terrain` modules are in the [AI guide](../guides/AI_AGENT_GUIDE.md) and the [Generation Guide](../guides/GENERATE_GUIDE.md).\n")
    } else {
        sb.append("# 명령 참조\n\n")
        sb.append("<!-- ./gradlew commandRef가 docs/spec/command-tree.txt와 게임 안 도움말(help.cmd.*)로 만든 파일입니다. 손으로 고치지 마세요. -->\n\n")
        sb.append("모든 `/bp` 명령과 인자, 게임 안 도움말의 설명입니다. 사용법과 예시는 [명령 안내](../guides/user-guides/COMMAND_GUIDE.md)에 있습니다. ")
        sb.append("선택 모듈인 `ai`와 `terrain`의 명령은 [AI 가이드](../guides/ai/AI_AGENT_GUIDE.md)와 [생성 가이드](../guides/user-guides/GENERATE_GUIDE.md)에 있습니다.\n")
    }
    val headerRow = if (english) "\n\n| Command | Arguments | Description |\n| --- | --- | --- |\n" else "\n\n| 명령 | 형태 | 설명 |\n| --- | --- | --- |\n"
    paths.groupBy { it.split(" ").getOrElse(1) { "" } }.toSortedMap().forEach { (category, group) ->
        sb.append("\n## ").append(category).append(headerRow)
        group.forEach { p ->
            val key = "help.cmd." + p.split(" ").drop(1).joinToString(".")
            val shapes = forms[p].orEmpty().map { it.removePrefix(p).trim() }.filter { it.isNotEmpty() }.distinct()
            val shapeCell = if (shapes.isEmpty()) "" else shapes.joinToString("<br>") { "`${cell(it)}`" }
            sb.append("| `/").append(cell(p)).append("` | ").append(shapeCell).append(" | ").append(cell(lang[key].orEmpty())).append(" |\n")
        }
    }
    return sb.toString()
}

/** Copies the harness's newer command-tree.txt into docs/spec and rewrites the Korean and English command references. */
fun syncCommandTree(root: File, runDir: File) {
    val src = runDir.resolve("command-tree.txt")
    val dst = File(root, "docs/spec/command-tree.txt")
    // a client with every module on (the sharded full run) also lists /bp ai, which the reference leaves out
    val full = src.isFile && src.useLines { lines -> lines.any { it.startsWith("bp ai ") } }
    if (src.isFile && !full && (!dst.isFile || src.lastModified() > dst.lastModified())) writeGenerated(dst, src.readText())
    commandReference(root, false)?.let { writeGenerated(File(root, "docs/spec/COMMANDS.md"), it) }
    commandReference(root, true)?.let { writeGenerated(File(root, "docs/en/reference/COMMANDS.md"), it) }
}

fun writeEvidence(f: File, m: Map<String, EvidenceRecord>) {
    writeGenerated(f, "# evidence\tlast run (UTC)\tresult\tlast pass (UTC) — written by ./gradlew specVerify, do not edit\n" +
        m.filterKeys { !it.contains(' ') }.toSortedMap().entries.joinToString("") { (k, v) -> "$k\t${v.lastRun}\t${v.result}\t${v.lastPass}\n" })
}

/** Where a related-code token points: files of that class name, or the path (a folder counts as its files). */
fun resolveCode(root: File, token: String, classFiles: Map<String, List<String>>, tracked: List<String>): List<String> {
    classFiles[token]?.let { return it }
    val t = token.trimEnd('/')
    if (t in tracked) return listOf(t)
    val under = tracked.filter { it.startsWith("$t/") }
    if (under.isNotEmpty()) return under
    if (t.contains('*')) {
        val m = java.nio.file.FileSystems.getDefault().getPathMatcher("glob:$t")
        return tracked.filter { m.matches(java.nio.file.Paths.get(it)) }
    }
    return emptyList()
}

fun classFileIndex(tracked: List<String>): Map<String, List<String>> =
    tracked.filter { it.endsWith(".java") }.groupBy { it.substringAfterLast("/").removeSuffix(".java") }

/** A spec item's confirmation: the content fingerprint of its related code then, when, and by what. */
class Confirmation(val fingerprint: String, val time: String, val source: String)

fun readConfirmed(root: File): MutableMap<String, Confirmation> =
    readTsv(File(root, "docs/spec/confirmed.tsv")).filter { it.size >= 3 }
        .associate { it[0] to Confirmation(it[1], it[2], it.getOrElse(3) { "" }) }.toMutableMap()

fun writeConfirmed(root: File, m: Map<String, Confirmation>) {
    val f = File(root, "docs/spec/confirmed.tsv")
    f.parentFile.mkdirs()
    writeGenerated(f, "# spec id\tfingerprint of its related code\tconfirmed (UTC)\tby — written by specVerify/specConfirm, do not edit\n" +
        m.toSortedMap().entries.joinToString("") { (k, v) -> "$k\t${v.fingerprint}\t${v.time}\t${v.source}\n" })
}

/** The content fingerprint of each item's related code (git blob hashes, so a commit alone changes nothing). */
fun specFingerprints(root: File, items: List<SpecItem>, tracked: List<String>): Map<String, String> {
    val classFiles = classFileIndex(tracked)
    val filesOf = items.associate { it.id to it.code.flatMap { c -> resolveCode(root, c, classFiles, tracked) }.distinct().sorted() }
    val all = filesOf.values.flatten().distinct()
    val hash = HashMap<String, String>()
    if (all.isNotEmpty()) {
        val p = ProcessBuilder("git", "hash-object", "--stdin-paths").directory(root).start()
        Thread { p.outputStream.bufferedWriter(Charsets.UTF_8).use { w -> all.forEach { w.write(it); w.write("\n") } } }.start()
        val out = p.inputStream.bufferedReader().readLines()
        check(p.waitFor() == 0 && out.size == all.size) { "Git did not return all specification fingerprints" }
        all.forEachIndexed { i, f -> hash[f] = out[i] }
    }
    val md = java.security.MessageDigest.getInstance("SHA-1")
    return filesOf.mapValues { (_, fs) ->
        md.reset()
        fs.forEach { md.update("$it:${hash[it]}\n".toByteArray(Charsets.UTF_8)) }
        md.digest().joinToString("") { "%02x".format(it) }.take(12)
    }
}

fun specStatusText(root: File): String {
    val tracked = trackedFiles(root)
    val items = specItems(root, tracked)
    val ev = readEvidence(File(root, "docs/spec/evidence.tsv"))
    val confirmed = readConfirmed(root)
    val current = specFingerprints(root, items, tracked)
    val classFiles = classFileIndex(tracked)
    // last commit time per file (newest first in the log), and files changed but not committed
    val lastChange = HashMap<String, String>()
    run {
        val p = ProcessBuilder("git", "-c", "core.quotepath=off", "log", "--format=@%cI", "--name-only").directory(root).start()
        var time = ""
        p.inputStream.bufferedReader(Charsets.UTF_8).forEachLine { l ->
            if (l.startsWith("@")) time = l.drop(1) else if (l.isNotBlank()) lastChange.putIfAbsent(l, time)
        }
        check(p.waitFor() == 0) { "Git history lookup failed" }
    }
    val dirty = run {
        val p = ProcessBuilder("git", "-c", "core.quotepath=off", "status", "--porcelain").directory(root).start()
        val s = p.inputStream.bufferedReader(Charsets.UTF_8).readLines().map { it.drop(3).substringAfter(" -> ").trim('"') }.toSet()
        check(p.waitFor() == 0) { "Git status lookup failed" }; s
    }
    val zone = java.time.ZoneId.of("Asia/Seoul")
    fun inst(s: String) = try { java.time.OffsetDateTime.parse(s).toInstant() } catch (e: Exception) { null }
    fun show(i: java.time.Instant?) = i?.let { java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm").withZone(zone).format(it) } ?: "-"
    val now = java.time.Instant.now()

    class Row(val item: SpecItem, val state: String, val verified: java.time.Instant?, val changed: java.time.Instant?, val files: List<String>)
    val rows = items.map { item ->
        val tokens = item.evidence.filter { it != "수동" }
        val files = item.code.flatMap { resolveCode(root, it, classFiles, tracked) }.distinct()
        val changed = files.mapNotNull { f -> if (f in dirty) now else lastChange[f]?.let { inst(it) } }.maxOrNull()
        val failed = tokens.any { ev[it]?.result == "FAIL" }
        val conf = confirmed[item.id]
        val verified = conf?.let { inst(it.time) }
        // "다시 확인" when the related code's content differs from what was confirmed (commit times do not matter)
        val state = when {
            failed -> "실패"
            conf == null -> "기록 없음"
            conf.fingerprint != current[item.id] -> "다시 확인"
            else -> "정상"
        }
        Row(item, state, verified, changed, files)
    }
    val sb = StringBuilder("# 명세 상태\n\n")
    sb.append("> `./gradlew specStatus`가 만든 파일입니다(테스트·하네스가 끝날 때마다 `specVerify`가 다시 만듭니다). 손으로 고치지 마세요. 규칙은 AGENTS.md \"Docs\".\n")
    sb.append("> 만든 시각: ${show(now)} (KST)\n\n")
    val order = listOf("실패", "다시 확인", "기록 없음", "정상")
    sb.append("| 상태 | 항목 수 | 뜻 |\n|---|---|---|\n")
    val meaning = mapOf("실패" to "증거(테스트·하네스·정적 검사)가 마지막 실행에서 실패", "다시 확인" to "확인한 뒤 관련 코드의 내용이 바뀜",
        "기록 없음" to "아직 확인 기록이 없음(증거가 확인 뒤 다시 통과하지 않았거나, 수동 항목은 specConfirm 전)", "정상" to "확인한 내용 그대로")
    order.forEach { s -> sb.append("| $s | ${rows.count { it.state == s }} | ${meaning[s]} |\n") }
    sb.append("\n## 명세 원본별 검증 상태\n\n")
    sb.append("원본 문서의 명세 표에서 동작과 증거를 수정합니다. 아래 수치는 각 명세의 최근 검증 기록을 집계한 값입니다.\n\n")
    sb.append("| 원본 문서 | 항목 수 | ").append(order.joinToString(" | ")).append(" |\n")
    sb.append("|---|---:|").append("---:|".repeat(order.size)).append('\n')
    rows.groupBy { it.item.doc }.toSortedMap().forEach { (doc, entries) ->
        sb.append("| [`$doc`](../../$doc) | ${entries.size} | ")
        sb.append(order.joinToString(" | ") { state -> entries.count { it.state == state }.toString() }).append(" |\n")
    }
    order.forEach { s ->
        val list = rows.filter { it.state == s }.sortedWith(compareBy<Row>({ it.verified ?: java.time.Instant.EPOCH }, { it.item.id }))
        if (list.isEmpty()) return@forEach
        sb.append("\n## $s\n\n| ID | 서술 | 증거 | 확인 | 코드 변경 | 문서 |\n|---|---|---|---|---|---|\n")
        list.forEach { r ->
            val text = r.item.text.replace("|", "\\|").let { if (it.length > 70) it.take(67) + "..." else it }
            sb.append("| ${r.item.id} | $text | ${r.item.evidence.joinToString(", ") { if (it == "수동") it else "`$it`" }} | ${show(r.verified)} | ${show(r.changed)} | [${r.item.doc}](../../${r.item.doc}#L${r.item.line}) |\n")
        }
    }
    // signals worth a look (reported, not failed): a rule decided in several places, a spec row bundling several
    // behaviours, a file owning many behaviours
    val signals = mutableListOf<String>()
    rows.forEach { r ->
        val byDir = r.files.groupBy { it.substringBeforeLast("/") }.filter { it.value.size >= 3 }
        byDir.forEach { (dir, fs) -> signals += "| ${r.item.id} | 같은 패키지에 관련 파일 ${fs.size}개 — 규칙이 겹쳤을 수 있음 | `$dir` |" }
        val modules = r.files.map { it.substringBefore("/") }.toSet()
        if (modules.size >= 3) signals += "| ${r.item.id} | 모듈 ${modules.size}개에 걸침 — 명세 줄을 나눌 후보 | ${modules.sorted().joinToString(", ")} |"
    }
    rows.filter { it.item.code.isNotEmpty() }
        .groupBy { r -> resolveCode(root, r.item.code.first(), classFiles, tracked).firstOrNull() ?: r.item.code.first() }
        .filter { it.value.size >= 6 }
        .forEach { (owner, rs) -> signals += "| ${rs.map { it.item.id }.sorted().joinToString(", ")} | 한 파일이 주인인 항목 ${rs.size}개 — 맡은 일이 많음 | `$owner` |" }
    if (signals.isNotEmpty()) {
        sb.append("\n## 의심 신호\n\n실패가 아니라 다시 볼 곳입니다. 관련 코드의 첫 번째가 주인(규칙이 정해지는 곳)입니다.\n\n| 항목 | 신호 | 위치 |\n|---|---|---|\n")
        signals.forEach { sb.append(it).append('\n') }
    }
    sb.append("\n## 파일별 명세\n\n코드 파일을 고치기 전에 그 파일이 지는 명세 항목을 봅니다.\n\n")
    rows.flatMap { r -> r.files.map { it to r.item.id } }.groupBy({ it.first }, { it.second }).toSortedMap().forEach { (f, ids) ->
        sb.append("- `").append(f).append("` — ").append(ids.distinct().sorted().joinToString(", ")).append('\n')
    }
    return sb.toString()
}

fun writeSpecStatus(root: File) {
    val f = File(root, "docs/spec/STATUS.md")
    f.parentFile.mkdirs()
    writeGenerated(f, specStatusText(root))
}

/**
 * Confirms, with the current content fingerprint, every spec item whose evidence all passed and all ran again since
 * its last confirmation, at least one of them in this run ([ranNow]). Items with 수동 are confirmed only by specConfirm.
 */
fun confirmFromEvidence(root: File, ranNow: Set<String>) {
    if (ranNow.isEmpty()) return
    val tracked = trackedFiles(root)
    val items = specItems(root, tracked)
    val ev = readEvidence(File(root, "docs/spec/evidence.tsv"))
    val confirmed = readConfirmed(root)
    val fp = specFingerprints(root, items, tracked)
    val now = java.time.Instant.now().toString()
    items.forEach { item ->
        val tokens = item.evidence.filter { it != "수동" }
        if (tokens.isEmpty() || "수동" in item.evidence) return@forEach
        if (tokens.any { ev[it]?.result != "PASS" } || tokens.none { it in ranNow }) return@forEach
        val prev = confirmed[item.id]
        if (prev != null && tokens.any { (ev[it]?.lastRun ?: "") < prev.time }) return@forEach
        confirmed[item.id] = Confirmation(fp[item.id] ?: "", now, "evidence")
    }
    writeConfirmed(root, confirmed)
}

fun Project.editorReportName(): String {
    val requested = providers.gradleProperty("editorTestReport").orNull?.trim().orEmpty()
    val shard = providers.gradleProperty("editorTestShard").orNull?.trim().orEmpty()
    return when {
        requested.isNotEmpty() -> requested
        shard.isEmpty() -> "editor-test-report.txt"
        else -> {
            val parts = shard.split('/').map { it.trim().toInt() }
            require(parts.size == 2 && parts[0] in 1..parts[1]) { "Invalid editorTestShard: $shard" }
            "editor-test-report-shard-${parts[0]}of${parts[1]}.txt"
        }
    }
}

/** What is wrong between the harness cases and RUN_ORDER. Families added to the sweep run after the list and are not in it. */
fun harnessOrderProblems(root: File): List<String> {
    val dir = File(root, "gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/util/testing")
    val registry = File(dir, "HarnessRegistry.java").readText()
    val list = Regex("""RUN_ORDER = \{(.*?)\n    };""", RegexOption.DOT_MATCHES_ALL).find(registry)?.groupValues?.get(1)
        ?: return listOf("HarnessRegistry.RUN_ORDER not found")
    val order = Regex(""""([^"]+)"""").findAll(list.replace(Regex("//.*"), "")).map { it.groupValues[1] }.toList()
    val sweep = Regex("""(\w+)\.add\(sweep\)""").findAll(registry).map { it.groupValues[1] }.toSet()
    val case = Regex("""(?:new Case\(|(?:keyCase|single|twin)\(CASES,)\s*(?:"([^"]+)"(?!\s*\+)|([A-Z_]+)\s*,)""")
    val joined = Regex("""new Case\(\s*"([^"]+)"\s*\+""")   // a family made in a loop: only the start of its names is readable
    val starts = mutableSetOf<String>()
    val listed = mutableSetOf<String>()
    val afterList = mutableSetOf<String>()
    dir.walkTopDown().filter { it.extension == "java" }.forEach { f ->
        val text = f.readText()
        if (f.nameWithoutExtension !in sweep) joined.findAll(text).forEach { starts += it.groupValues[1] }
        case.findAll(text).forEach { m ->
            val name = m.groupValues[1].ifEmpty { Regex("""String ${m.groupValues[2]} = "([^"]+)"""").find(text)?.groupValues?.get(1).orEmpty() }
            if (name.isNotEmpty()) (if (f.nameWithoutExtension in sweep) afterList else listed) += name
        }
    }
    return order.groupingBy { it }.eachCount().filter { it.value > 1 }.map { "RUN_ORDER lists ${it.key} ${it.value} times" } +
        (listed - order.toSet()).sorted().map { "harness case $it is not in RUN_ORDER" } +
        (order.toSet() - listed).filter { name -> starts.none { name.startsWith(it) } }.sorted().map {
            if (it in afterList) "RUN_ORDER lists $it, whose family runs after the list: take it out" else "RUN_ORDER names $it, which no case defines"
        }
}

/** Why a finished harness run did not do what was asked: its own error, or a case asked for by name that is not in the report. */
fun harnessNotRun(report: List<String>, asked: List<String>): List<String> {
    val ran = report.mapNotNull { Regex("""^\s+([a-z0-9_]+\.[a-z0-9_.]+)\s+apply=""").find(it)?.groupValues?.get(1) }
    return report.map { it.trim() }.filter { it.startsWith("HARNESS ERROR:") || it == "NO CASES RAN" } +
        asked.filter { a -> ran.none { if (a.endsWith("*")) it.startsWith(a.dropLast(1)) else it == a } }.map { "$it was asked for and did not run" }
}

val editorHarnessRunDir = File(rootDir.parentFile, ".gradle/mc-run")
rootProject.extra["editorHarnessRunDir"] = editorHarnessRunDir
var activeHarnessReport: File? = null
var previousReportTime: Long? = null

tasks.register("specVerify") {
    group = "verification"
    description = "Records the evidence results of the last JUnit and harness runs in docs/spec/evidence.tsv and rewrites docs/spec/STATUS.md"
    val root = rootDir
    doLast {
        val tracked = trackedFiles(root)
        specItems(root, tracked) // Validate the source before updating any evidence files.
        val file = File(root, "docs/spec/evidence.tsv")
        val m = readEvidence(file)
        val ranNow = mutableSetOf<String>()
        fun record(token: String, run: String, pass: Boolean) {
            val old = m[token]
            if (old != null && old.lastRun >= run) return
            m[token] = EvidenceRecord(run, if (pass) "PASS" else "FAIL", if (pass) run else old?.lastPass.orEmpty())
            ranNow += token
        }
        // JUnit: one suite per test class
        fileTree(root) { include("**/build/test-results/**/TEST-*.xml"); exclude("**/node_modules/**", "**/.gradle/**") }.forEach { x ->
            val head = x.useLines { s -> s.take(3).joinToString(" ") }
            fun attr(n: String) = Regex("""\b$n="([^"]*)"""").find(head)?.groupValues?.get(1)
            val className = x.name.removePrefix("TEST-").removeSuffix(".xml").substringAfterLast('.').substringBefore('$')
            if (className.isBlank()) return@forEach
            val ts = attr("timestamp") ?: return@forEach
            val run = (if (ts.endsWith("Z")) ts else ts + "Z").let { java.time.Instant.parse(it).toString() }
            val pass = (attr("failures") ?: "0") == "0" && (attr("errors") ?: "0") == "0"
            record(className, run, pass)
        }
        // the in-game harness report (the run dir is outside the repo, see dev-environment.md)
        val report = activeHarnessReport ?: editorHarnessRunDir.resolve(editorReportName())
        // a speed bench or layout run (-PeditorTestFlag=bench, layout) writes its own report, not the harness report
        if (activeHarnessReport != null || project.hasProperty("editorTestReport") || project.hasProperty("editorTestShard") || (project.hasProperty("editorTest") && listOf("bench", "layout").none { project.findProperty("editorTestFlag")?.toString()?.startsWith(it) == true })) {
            check(report.isFile) { "Missing harness report: $report" }
            check(previousReportTime == null || report.lastModified() != previousReportTime) {
                "The harness did not update its report: $report"
            }
        }
        if (report.exists()) {
            val run = java.time.Instant.ofEpochMilli(report.lastModified()).toString()
            val line = Regex("""^\s+([a-z0-9_]+\.[a-z0-9_.]+)\s+apply=""")
            report.readLines().forEach { l ->
                line.find(l)?.let { record(it.groupValues[1], run, Regex("""\sPASS\b""").containsMatchIn(l)) }
            }
        }
        writeEvidence(file, m)
        syncCommandTree(root, editorHarnessRunDir)
        confirmFromEvidence(root, ranNow)
        writeSpecStatus(root)
        logger.lifecycle("specVerify: ${ranNow.size} new evidence results, docs/spec/STATUS.md rewritten")
        // last, so that what did run is recorded
        if (activeHarnessReport != null || project.hasProperty("editorTestReport")) {
            val narrowed = listOf("editorTestShard", "editorTestLevel", "editorTestSuite").any { project.hasProperty(it) }   // takes some of the asked ones away
            val asked = if (narrowed) "" else project.findProperty("editorTestOnly")?.toString().orEmpty()
            val wrong = harnessNotRun(report.readLines(), asked.split(",").map { it.trim() }.filter { it.isNotEmpty() })
            if (wrong.isNotEmpty()) throw GradleException("The harness run is not complete ($report):\n  " + wrong.joinToString("\n  "))
        }
    }
}

tasks.register("specConfirm") {
    group = "verification"
    description = "Records a manual check of spec items: ./gradlew specConfirm -Pid=GUI-EDIT-03[,ID...] [-Pnote=...]"
    val root = rootDir
    val ids = (findProperty("id") as String?).orEmpty()
    val note = (findProperty("note") as String?).orEmpty()
    doLast {
        if (ids.isBlank()) throw GradleException("specConfirm: pass -Pid=ID[,ID...]")
        val tracked = trackedFiles(root)
        val items = specItems(root, tracked)
        val known = items.map { it.id }.toSet()
        val wanted = ids.split(',').map { it.trim() }.filter { it.isNotEmpty() }
        wanted.filter { it !in known }.takeIf { it.isNotEmpty() }?.let { throw GradleException("specConfirm: unknown spec ids $it") }
        val fp = specFingerprints(root, items, tracked)
        val confirmed = readConfirmed(root)
        val now = java.time.Instant.now().toString()
        val by = "manual" + if (note.isBlank()) "" else ": " + note.replace('\t', ' ')
        wanted.forEach { confirmed[it] = Confirmation(fp[it] ?: "", now, by) }
        writeConfirmed(root, confirmed)
        writeSpecStatus(root)
        logger.lifecycle("specConfirm: ${wanted.joinToString()} confirmed")
    }
}

tasks.register("specStatus") {
    group = "documentation"
    description = "Rewrites docs/spec/STATUS.md: failing, changed-since-confirmed and unconfirmed spec items, and spec items per file"
    val root = rootDir
    doLast { writeSpecStatus(root); logger.lifecycle("specStatus: docs/spec/STATUS.md rewritten") }
}

// every test run and harness run records its evidence
subprojects {
    tasks.matching { it.name == "test" }.configureEach { finalizedBy(rootProject.tasks.named("specVerify")) }
    if (hasProperty("editorTest") || System.getProperty("buildpali.editorTest") == "true") tasks.withType<JavaExec>().matching { it.name == "runClient" }.configureEach {
        doFirst {
            harnessOrderProblems(rootDir).takeIf { it.isNotEmpty() }?.let { throw GradleException("The harness would not run:\n  " + it.joinToString("\n  ")) }
            val report = editorHarnessRunDir.resolve(project.editorReportName()).absoluteFile
            activeHarnessReport = report
            previousReportTime = report.lastModified()
            systemProperty("buildpali.editorTest.report", report.path)
        }
        finalizedBy(rootProject.tasks.named("specVerify"))
    }
}

tasks.register("commandRef") {
    group = "documentation"
    description = "Copies the harness's command-tree.txt into docs/spec when newer and writes docs/spec/COMMANDS.md from it and the help text"
    val root = rootDir
    doLast {
        syncCommandTree(root, editorHarnessRunDir)
        logger.lifecycle("commandRef: docs/spec/COMMANDS.md written")
    }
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
        map.forEach { (name, text) -> writeGenerated(File(dir, name), text) }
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

        // 5. docs/spec/FEATURES.md evidence (last column of each feature row) must exist
        val features = File(root, "docs/spec/FEATURES.md")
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
                            problems += "docs/spec/FEATURES.md $id: test class $e not found"
                        Regex("""[a-z]+\.[a-z0-9_]+""").matches(e) && e !in cases ->
                            problems += "docs/spec/FEATURES.md $id: harness case $e not in RUN_ORDER"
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
            if (d.text == null) { problems += "$p: no description (AGENTS.md \"Docs\")"; return@forEach }
            if (p.endsWith("/package-info.java") && ("Components, Key State" in d.full || "Key Methods:" in d.full)) {
                problems += "$p: keep class and method inventories in the generated file map (AGENTS.md, Docs)"
            }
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
            if (!f.exists() || f.readLf() != text) problems += "docs/files/$name: out of date (run ./gradlew fileMap)"
        }

        // 10. class names in docs and package-info exist (or are known external names)
        val classes = tracked.filter { it.endsWith(".java") }.map { it.substringAfterLast("/").removeSuffix(".java") }.toMutableSet()
        tracked.filter { it.endsWith(".java") }.forEach { p ->
            Regex("""(?:class|interface|enum|record) (\w+)""").findAll(File(root, p).readText()).forEach { classes += it.groupValues[1] }
        }
        val external = File(root, "docs/external-names.txt").takeIf { it.exists() }?.readLines()
            ?.map { it.substringBefore("#").trim() }?.filter { it.isNotEmpty() }?.toSet() ?: emptySet()
        val camel = Regex("""^[A-Z][a-z0-9]+(?:[A-Z][A-Za-z0-9]*)+$""")
        val records = setOf("docs/CHANGELOG.md", "docs/AUDITS.md", "docs/BENCHMARK_ARCHIVE.md")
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

        // 11. spec items: unique ids, evidence that exists, related code that resolves
        run {
            val items = specItems(root, tracked)
            val testNames = tracked.filter { it.contains("/src/test/") && it.endsWith(".java") }
                .map { it.substringAfterLast("/").removeSuffix(".java") }.toSet()
            val harness = File(root, "gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/util/testing/HarnessRegistry.java")
            // harness cases: the names HarnessRegistry lists and every new Case("...") or keyCase|single|twin(CASES, "...") the case families define
            val caseNames = (Regex(""""([a-z0-9_]+\.[a-z0-9_.]+)"""").findAll(harness.takeIf { it.exists() }?.readText().orEmpty())
                .map { it.groupValues[1] } +
                tracked.filter { it.contains("/util/testing/") && it.endsWith(".java") }.flatMap { p ->
                    Regex("""(?:new Case\(|(?:keyCase|single|twin)\(CASES,)\s*"([a-z0-9_]+\.[a-z0-9_.]+)"""").findAll(File(root, p).readText()).map { it.groupValues[1] }.toList()
                }).toSet()
            val classFiles = classFileIndex(tracked)
            items.groupBy { it.id }.filter { it.value.size > 1 }.forEach { (id, dup) ->
                problems += "spec $id: defined ${dup.size} times (${dup.joinToString { "${it.doc}:${it.line}" }})"
            }
            items.forEach { s ->
                val at = "${s.doc}:${s.line} ${s.id}"
                // every spec source lives in docs/spec/; design docs keep reasons and open choices, guides keep instructions
                if (!s.doc.startsWith("docs/spec/")) problems += "$at: specification rows belong in docs/spec/ (commands, tools and settings: USER_OPERATIONS.md, GUI: GUI_SCREEN_SPEC.md, scope: FEATURES.md)"
                if (s.evidence.isEmpty()) problems += "$at: no 증거 (a test class, a harness case, or 수동)"
                s.evidence.filter { it != "수동" }.forEach { e ->
                    val known = e == "staticAudit" || if (Regex("""[a-z0-9_]+\.[a-z0-9_.]+""").matches(e)) e in caseNames else e in testNames
                    if (!known) problems += "$at: evidence $e is neither a test class nor a registered harness case"
                }
                if (s.code.isEmpty()) problems += "$at: no 관련 코드"
                s.code.filter { resolveCode(root, it, classFiles, tracked).isEmpty() }
                    .forEach { problems += "$at: related code $it matches no class or path" }
            }
        }

        // 12. the command references (Korean & English) match the tracked command tree and help text
        run {
            listOf("docs/spec/COMMANDS.md" to false, "docs/en/reference/COMMANDS.md" to true).forEach { (path, english) ->
                val f = File(root, path)
                val text = commandReference(root, english)
                if (text != null && (!f.exists() || f.readLf() != text)) problems += "$path: out of date (run ./gradlew commandRef)"
            }
        }

        // 13. /bp commands written in docs exist in the tracked command tree
        run {
            val tree = commandTree(root) ?: return@run
            val skip = setOf("docs/CHANGELOG.md", "docs/AUDITS.md", "docs/ROADMAP.md", "docs/spec/COMMANDS.md", "docs/en/reference/COMMANDS.md", "docs/spec/STATUS.md")
            val design = Regex("""_DESIGN\.md$""")  // design docs discuss old and proposed forms on purpose
            val cmd = Regex("""/bp((?:\s+[a-z][a-z0-9_]*)+)""")
            // the harness client loads core, gui and 3dio only: commands of the other modules are not in the dump
            // (ai has its own root; terrain adds generate terrain to the core category)
            val unloadedPaths = listOf(listOf("ai"), listOf("generate", "terrain"))
            // a first word a preset defines as an alias ("/bp set stone" with we_compat) is a command too
            val presetAliases = (fileTree(File(root, "examples/presets")) { include("*.json") } + fileTree(File(root, "core/logic/src/main/resources/presets")) { include("*.json") }).flatMap { f ->
                Regex(""""([a-z][a-z0-9_]*)"\s*:\s*"'?bp """).findAll(f.readText()).map { it.groupValues[1] }.toList()
            }.toSet()
            tracked.filter { it.endsWith(".md") && it.startsWith("docs/") && it !in skip && !it.startsWith("docs/files/") && !design.containsMatchIn(it) }
                .forEach { p ->
                    File(root, p).readLines().forEachIndexed { i, line ->
                        if (line.contains("→")) return@forEachIndexed  // an alias and what it expands to
                        cmd.findAll(line).forEach { m ->
                            val words = m.groupValues[1].trim().split(Regex("""\s+"""))
                            if (unloadedPaths.any { words.take(it.size) == it } || words[0] in presetAliases) return@forEach
                            val bad = tree.unknownPrefix(words)
                            if (bad != null) problems += "$p:${i + 1}: /bp $bad is not a command (docs/spec/command-tree.txt)"
                        }
                    }
                }
        }

        // 14. confirmation dates are recorded by specVerify/specConfirm, not written by hand
        tracked.filter { it.endsWith(".md") && it.startsWith("docs/") && it != "docs/CHANGELOG.md" && it != "docs/AUDITS.md" }.forEach { p ->
            File(root, p).readLines().forEachIndexed { i, line ->
                if (line.contains("최종 업데이트") || line.contains("Last updated", ignoreCase = true))
                    problems += "$p:${i + 1}: hand-written last-updated line (git and docs/spec/STATUS.md record this)"
            }
        }

        // 15. before release the user guides describe one version: no version labels or notes on older forms
        run {
            val older = Regex("""\(새\)|\(신규\)|\bv\d+\.\d+|예전 |구버전|이전 버전에서|더 이상 (열리|지원|쓰지|받지)""")
            tracked.filter { it.startsWith("docs/guides/user-guides/") && it.endsWith(".md") }.forEach { p ->
                File(root, p).readLines().forEachIndexed { i, line ->
                    older.find(line)?.let { problems += "$p:${i + 1}: version or migration note '${it.value}' (user guides describe the current version only)" }
                }
            }
        }


        // 16. one word per kind of action: stores use add/save, list/info, set/rename, delete, clear;
        //     picking by name or number is use, turning on and off is on/off
        run {
            val lines = commandTreeLines(root) ?: return@run
            val other = mapOf("del" to "delete", "rm" to "delete", "ls" to "list", "show" to "info", "get" to "info", "create" to "add", "new" to "add",
                "select" to "use", "slot" to "use", "switch" to "use", "enable" to "on", "disable" to "off", "clearall" to "clear all")
            lines.map { l -> l.split(Regex("""\s+""")).takeWhile { !it.startsWith("<") && it != "->" } }.distinct().forEach { w ->
                w.forEachIndexed { i, word ->
                    other[word]?.let { problems += "command-tree: /${w.take(i + 1).joinToString(" ")}: use '$it' for this action" }
                    // remove takes blocks or entities out of the world; a saved thing is deleted
                    if (word == "remove" && w.getOrNull(1) != "near") problems += "command-tree: /${w.take(i + 1).joinToString(" ")}: 'remove' is for blocks and entities in the world (near remove); use 'delete' for saved things"
                }
            }
        }


        // 17. every command COMMANDS.md lists (a path that ends a branch) has help text in English and Korean (help.cmd.<path>)
        run {
            val lines = commandTreeLines(root)?.filter { !it.endsWith("-> (redirect)") } ?: return@run
            val dir = "core/mod-fabric-1_21_1/src/main/resources/assets/buildpali-core/lang"
            @Suppress("UNCHECKED_CAST")
            val langs = listOf("en_us", "ko_kr").associateWith { groovy.json.JsonSlurper().parse(File(root, "$dir/$it.json")) as Map<String, Any?> }
            val all = lines.toSet()
            lines.filter { l -> all.none { it.startsWith("$l ") } }  // categories and groups have their own help keys
                .map { l -> l.split(" ").takeWhile { !it.startsWith("<") } }.filter { it.size > 1 && !it[1].startsWith("<") }.distinct().forEach { words ->
                val key = "help.cmd." + words.drop(1).joinToString(".")
                val missing = langs.filter { (_, m) -> m[key]?.toString().isNullOrBlank() }.keys
                if (missing.isNotEmpty()) problems += "command-tree: /${words.joinToString(" ")}: no help text $key in ${missing.joinToString(", ")}"
            }
        }

        // 18. patterns and masks pick from the cell's position and the command's seed (PositionRandom), never from shared or unseeded
        //     random state, so a result does not depend on threads or processing order
        run {
            val unseeded = Regex("""\bThreadLocalRandom\b|\bMath\.random\s*\(|\bnew\s+(java\.util\.)?Random\s*\(\s*\)""")
            listOf("pattern", "mask").flatMap { pkg -> fileTree(File(root, "core/logic/src/main/java/dev/buildpali/core/logic/edit/$pkg")) { include("**/*.java") } }.forEach { f ->
                f.readLines().forEachIndexed { i, line ->
                    if (unseeded.containsMatchIn(line))
                        problems += "${rel(f)}:${i + 1}: unseeded random in a pattern or mask (use PositionRandom with the context's seed)"
                }
            }
        }

        // 19. direction and axis words come from Direction and Axis: command arguments named
        //     dir/axis use the shared argument types, and no command, GUI, AI or terrain code lists direction words by hand
        run {
            val argName = Regex("""argument\("(dir|axis|direction|facing|face)",\s*([A-Za-z]+)""")
            val listed = Regex("""("(north|south|east|west|up|down)"[^"\n]*){3,}""")
            listOf("core/mod-fabric-1_21_1/src/main/java", "gui/mod-fabric-1_21_1/src", "ai", "terrain")
                .flatMap { d -> fileTree(File(root, d)) { include("**/*.java"); exclude("**/build/**", "**/test/**", "**/testing/**") } }
                .forEach { f ->
                    f.readLines().forEachIndexed { i, line ->
                        argName.find(line)?.let { m ->
                            val want = if (m.groupValues[1] == "axis") "AxisArgumentType" else "DirectionArgumentType"
                            if (m.groupValues[2] != want) problems += "${rel(f)}:${i + 1}: argument '${m.groupValues[1]}' must use $want"
                        }
                        if (listed.containsMatchIn(line)) problems += "${rel(f)}:${i + 1}: direction words listed by hand (read them from Direction)"
                    }
                }
        }

        // 20. StringArgumentType.greedyString() outside OptionsArgument must stay on the documented free-text allowlist.
        run {
            val greedyAllowed = setOf(
                "DynamicRootCommandManager.java",
                "AliasCommands.java", "ArgsCommands.java", "BrushAdvancedCommands.java",
                "EditCommands.java", "FlagCommands.java", "HelpCommands.java",
                "HistoryCommands.java", "MacroCommands.java", "PresetCommands.java", "SysCommands.java",
                "ToolCommands.java", "UtilCommands.java",
                "SchemIOCommandHandler.java", "SchemPoolCommandHandler.java",
                "VanillaRun.java",
                "AiCommands.java", "ModuleCommands.java", "PipelineSubCommandHandler.java"
            )
            listOf("core/mod-fabric-1_21_1/src/main/java", "ai/mod-fabric-1_21_1/src/main/java")
                .flatMap { d -> fileTree(File(root, d)) { include("**/*.java"); exclude("**/build/**", "**/test/**") } }
                .filter { f -> f.name != "OptionsArgument.java" }
                .forEach { f ->
                    val text = f.readText()
                    if (text.contains("StringArgumentType.greedyString()") && f.name !in greedyAllowed) {
                        problems += "${rel(f)}: uses StringArgumentType.greedyString() outside OptionsArgument allowlist (add option via OptionsArgument or update staticAudit allowlist if free-text)"
                    }
                }
        }

        // 21. every icon the GUI names in icon16("...") has its picture (a missing one draws the magenta square). Names that come
        //     from ToolIcons and PanelIcons are checked by ToolIconsTest.
        run {
            val asks = Regex("""icon16\(([^;{]*)""")
            val quoted = Regex(""""([a-z0-9_]+)"""")
            val icons = File(root, "gui/mod-fabric-1_21_1/src/main/resources/assets/buildpali/textures/gui/icons16")
            fileTree(File(root, "gui/mod-fabric-1_21_1/src/client/java")) { include("**/*.java"); exclude("**/testing/**") }.forEach { f ->
                f.readLines().forEachIndexed { i, line ->
                    asks.findAll(line).forEach { m ->
                        // the first argument only: up to the parenthesis that closes icon16(
                        var depth = 1
                        val arg = m.groupValues[1].takeWhile { c -> if (c == '(') depth++ else if (c == ')') depth--; depth > 0 }
                        if ("(" !in arg && "+" !in arg) quoted.findAll(arg.substringAfter("?")).forEach { q ->
                            if (!File(icons, q.groupValues[1] + ".png").isFile)
                                problems += "${rel(f)}:${i + 1}: icon16(\"${q.groupValues[1]}\") has no picture in icons16"
                        }
                    }
                }
            }
        }

        // 22. editor panels draw through the shared controls, which wrap in a narrow dock, and end their
        //     windows through ImGuiFit, which the layout audit listens to; text never goes through the calls that
        //     read it as a format, where "43%" loses its sign and "%s" takes a value from the stack
        run {
            val raw = Regex("""(?<![\w.])ImGui\.(end|endChild|endPopup|beginPopup|beginPopupContextItem|smallButton|checkbox|radioButton|textDisabled|text|textWrapped|textColored|bulletText)\(""")
            fileTree(File(root, "gui/mod-fabric-1_21_1/src/client/java")) {
                include("**/imgui/**/*.java", "**/screen/*.java"); exclude("**/ImGuiWidgets.java", "**/ImGuiFit.java")
            }.forEach { f ->
                f.readLines().forEachIndexed { i, line ->
                    raw.find(line)?.let { problems += "${rel(f)}:${i + 1}: ImGui.${it.groupValues[1]}( - use ImGuiWidgets (note, paragraph, colored), ImGuiFit or textUnformatted" }
                }
            }
        }

        // 23. classes and members looked up by name break only at run time (AGENTS.md, reflection): allowed for the claim and light
        //     engine mods, which may not be installed, and for the dev runs' launcher. The in-game harness may look up what it cannot compile against (the ai
        //     mod, Axiom, Minecraft's private members), not core: a renamed method answered "no job is running" for months.
        run {
            val allowed = setOf("StarlightLightWriter.java", "StarlightChunkRelighter.java", "LauncherWrapper.java", "OpacClaims.java")
            val lookup = Regex("""\bClass\.forName\(|\.getMethod\(|\.getDeclared(Method|Field|Constructor)\(|\bsetAccessible\(""")
            fileTree(root) {
                include("*/src/main/java/**/*.java", "*/*/src/main/java/**/*.java", "*/*/src/client/java/**/*.java")
                exclude("**/build/**", "**/util/testing/**")
            }.filter { it.name !in allowed }.forEach { f ->
                f.readLines().forEachIndexed { i, line ->
                    if (lookup.containsMatchIn(line))
                        problems += "${rel(f)}:${i + 1}: looks a class or member up by name (call it directly; core to GUI: EditorView; Minecraft internals: a mixin accessor)"
                }
            }
            fileTree(root) {
                include("*/*/src/client/java/**/util/testing/**/*.java")
                exclude("**/build/**")
            }.forEach { f ->
                f.readLines().forEachIndexed { i, line ->
                    if ("Class.forName(\"dev.buildpali.core" in line)
                        problems += "${rel(f)}:${i + 1}: looks a core class up by name (the harness compiles against core: call it directly)"
                }
            }
        }

        // 24. a packet registered past ClientPackets would have neither a permission check nor a rate limit
        // 25. a file written in place is lost when the server dies or the disk fills up half way
        run {
            val packet = Regex("""\bplayC2S\(\)|\bServerPlayNetworking\s*\.\s*registerGlobalReceiver\(""")
            val write = Regex("""\bFiles\.(write|writeString|newBufferedWriter|newOutputStream)\(|\bnew (FileOutputStream|FileWriter|RandomAccessFile)\(""")
            // each with what makes it safe
            val writes = mapOf(
                "SafeFiles.java" to "the safe writer itself",
                "LegacySchematicIO.java" to "a temporary file it reads back at once",
                "McpTraceRecorder.java" to "a log: only appends",
            )
            fileTree(root) {
                include("*/src/main/java/**/*.java", "*/*/src/main/java/**/*.java", "*/*/src/client/java/**/*.java")
                exclude("**/build/**", "**/util/testing/**")
            }.forEach { f ->
                val gui = rel(f).startsWith("gui/")   // its own files are not converted yet (docs/ROADMAP.md, checks before release)
                f.readLines().forEachIndexed { i, line ->
                    if (f.name != "ClientPackets.java" && packet.containsMatchIn(line))
                        problems += "${rel(f)}:${i + 1}: registers a packet from clients (use ClientPackets.register: a permission and a rate limit)"
                    // an edit without its world is undone in whatever world the player is in then
                    if (f.name != "ChangeSetImpl.java" && "new ChangeSetImpl(" in line && "madeIn(" !in line)
                        problems += "${rel(f)}:${i + 1}: an edit that does not say its world (add .madeIn(...) on this line)"
                    if (!gui && f.name !in writes && write.containsMatchIn(line))
                        problems += "${rel(f)}:${i + 1}: writes a file in place (use SafeFiles.write)"
                }
            }
        }

        // 27. a packet whose name does not carry the number of its format would be read by a version that writes it otherwise
        fileTree(root) { include("core/mod-fabric-1_21_1/src/main/java/**/network/*.java") }.filter { it.name !in setOf("WireFormat.java", "VersionPayload.java") }.forEach { f ->
            f.readLines().forEachIndexed { i, line ->
                if (Regex("""Identifier\.of\(\s*"buildpali"""").containsMatchIn(line)) problems += "${rel(f)}:${i + 1}: names a packet itself (use WireFormat.id)"
            }
        }

        // 26. code nobody calls: a class no other file names, a language key no string leads to, @Deprecated left behind.
        // Entry points are named in json, services, Gradle files or string literals, so what is called by name counts as
        // used; a class only tests name counts as used too (a judgement call: docs/AUDITS.md).
        run {
            val word = Regex("""[A-Za-z_]\w*""")
            val keyWord = Regex("""[A-Za-z_][\w.\-]*""")
            val comments = Regex("""/\*[\s\S]*?\*/|(?m)//[^\n"]*$|^import [^\n]*$""", RegexOption.MULTILINE)
            val sources = fileTree(root) {
                include("*/src/**/*.java", "*/*/src/**/*.java", "*/src/**/*.json", "*/*/src/**/*.json", "*/*/src/**/META-INF/**", "*/*/src/**/*.toml", "**/*.gradle.kts", "tools/**/*.py", "tools/**/*.ps1")
                exclude("**/build/**", "**/lang/*.json", "**/node_modules/**", "**/.claude/**")
            }.files.filter { it.length() < 3_000_000 }
            val usedBy = HashMap<String, MutableSet<String>>()   // a word to (at most two of) the files that hold it
            val keys = HashSet<String>()
            sources.forEach { f ->
                val text = f.readText()
                keyWord.findAll(text).forEach { keys += it.value }
                val code = if (f.name.endsWith(".java")) comments.replace(text, "") else text
                word.findAll(code).forEach { m -> usedBy.getOrPut(m.value) { HashSet() }.let { if (it.size < 2) it += f.path } }
            }
            val gui = { f: File -> rel(f).startsWith("gui/") }
            sources.filter { it.name.endsWith(".java") && "/src/main/java/" in rel(it) && !gui(it) }.forEach { f ->
                val name = f.name.removeSuffix(".java")
                if (name != "package-info" && usedBy[name].orEmpty().none { it != f.path })
                    problems += "${rel(f)}: no other file names this class (delete it, or name where it is called from)"
                f.readLines().forEachIndexed { i, line ->
                    if (line.trim().startsWith("@Deprecated")) problems += "${rel(f)}:${i + 1}: @Deprecated code (one version before release: delete it)"
                }
            }
            // "msg.tool." + name: a key under a literal that ends in a dot or underscore counts as used
            val literal = Regex(""""([\w.\-]{4,120}[._])"""")
            val prefixes = sources.filter { it.name.endsWith(".java") }.flatMapTo(HashSet()) { f -> literal.findAll(f.readText()).map { it.groupValues[1] } }
            fileTree(root) { include("*/*/src/main/resources/assets/*/lang/en_us.json"); exclude("**/build/**") }.filter { !gui(it) }.forEach { f ->
                Regex("""(?m)^\s*"([^"]+)"\s*:""").findAll(f.readText()).map { it.groupValues[1] }
                    .filter { k -> !k.startsWith("_") && k !in keys && prefixes.none { k.startsWith(it) } }
                    .forEach { problems += "${rel(f)}: nothing uses the key $it" }
            }
        }

        // 28. Version-independent modules must not import Minecraft, loader, ImGui, or LWJGL types.
        run {
            val bannedImport = Regex("""(?m)^\s*import\s+(?:static\s+)?(net\.minecraft|net\.fabricmc|com\.mojang|imgui|org\.lwjgl)\.""")
            val independentRoots = listOf("api/src/main/java", "core/logic/src/main/java", "gui/common/src/main/java")
            for (dir in independentRoots) {
                val base = File(root, dir)
                if (!base.isDirectory) continue
                fileTree(base) { include("**/*.java") }.forEach { f ->
                    val hit = bannedImport.find(f.readText())
                    if (hit != null) {
                        val relPath = f.relativeTo(root).path.replace('\\', '/')
                        problems += "$relPath: version-independent module imports ${hit.groupValues[1]}.*"
                    }
                }
            }
        }

        // 29. Our messages go out through ModClients, which asks whether the client takes them. Otherwise a game without
        // the mod is sent what it cannot read.
        fileTree(root) { include("*/mod-fabric-*/src/main/java/**/*.java") }.filter { it.name != "ModClients.java" }.forEach { f ->
            if (Regex("""\bServerPlayNetworking\.(send|canSend)\(""").containsMatchIn(f.readText()))
                problems += "${f.relativeTo(root).path.replace('\\', '/')}: sends to a client past ModClients"
        }

        // 30. A server's text goes out with its words (LocalizationService.translated or msg): a game without the mod has
        // none for our keys. The game's own keys are fine.
        fileTree(root) { include("*/mod-fabric-*/src/main/java/**/*.java") }.filter { it.name != "LocalizationService.java" }.forEach { f ->
            Regex("""Text\.translatable\((?!"commands\.|[\w.()]*getTranslationKey\()""").findAll(f.readText()).forEach { _ ->
                problems += "${f.relativeTo(root).path.replace('\\', '/')}: Text.translatable shows its key without the mod; use LocalizationService.translated"
            }
        }

        // 31. the harness order list matches the cases
        problems += harnessOrderProblems(root)

        // 32. a table right under a line of text is not a table on the site
        fileTree(File(root, "docs")) { include("**/*.md"); exclude("files/**") }.forEach { f ->
            val lines = f.readLines()
            var fenced = false
            lines.forEachIndexed { i, line ->
                if (line.trimStart().startsWith("```")) fenced = !fenced
                if (!fenced && i > 1 && line.contains("|") && Regex("""\s*\|?[\s:|-]*-{3}[\s:|-]*""").matches(line) && lines[i - 1].trimStart().startsWith("|")
                    && lines[i - 2].isNotBlank()) problems += "${f.relativeTo(root).path.replace('\\', '/')}:$i: a table needs a blank line before it"
            }
        }

        // 33. a model name in a guide or a game text is out of date within months; the guides link to the official lists instead
        val modelName = Regex("""(?i)\b(llama-?\d|mistral|mixtral|qwen|gemma-?\d|deepseek|phi-?\d|gpt-\d|o\d-mini)""")
        fileTree(root) { include("docs/index.md", "docs/en/**/*.md", "docs/guides/user-guides/*.md", "docs/guides/reference/*.md", "docs/guides/ai/LOCAL_LLM_GUIDE.md", "*/mod-fabric-*/src/main/resources/assets/*/lang/*.json") }.forEach { f ->
            f.readLines().forEachIndexed { i, line ->
                modelName.find(line)?.let { problems += "${f.relativeTo(root).path.replace('\\', '/')}:${i + 1}: AI model name '${it.value}' goes out of date; link to the official list" }
            }
        }

        // 34. the language button goes to the same page in the other language, so each menu page needs its pair
        val pairsFile = "docs/javascripts/bp-docs.js"
        val pairs = Regex("""\["([^"]+)", "([^"]+)"]""").findAll(File(root, pairsFile).readText().substringAfter("const PAGES = [").substringBefore("\n  ];")).map { it.groupValues }.toList()
        listOf(Triple("mkdocs.yml", "docs", 1), Triple("mkdocs.en.yml", "docs/en", 2)).forEach { (menu, folder, side) ->
            val listed = pairs.map { it[side] }
            val shown = Regex("""(?m)^\s+- .*?([\w/-]+)\.md\s*$""").findAll(File(root, menu).readText().substringAfter("\nnav:")).map { it.groupValues[1] }.filter { it != "index" }.toList()
            (shown - listed.toSet()).forEach { problems += "$menu: $it has no page in the other language in $pairsFile" }
            (listed - shown.toSet()).forEach { problems += "$pairsFile: $it is not in the menu of $menu" }
            listed.groupingBy { it }.eachCount().filterValues { it > 1 }.keys.forEach { problems += "$pairsFile: $it is listed twice" }
            listed.filterNot { File(root, "$folder/$it.md").isFile }.forEach { problems += "$pairsFile: $folder/$it.md does not exist" }
        }

        if (problems.isNotEmpty()) {
            problems.sorted().forEach { logger.error(it) }
            run {
                val evf = File(root, "docs/spec/evidence.tsv")
                val m = readEvidence(evf)
                m["staticAudit"] = EvidenceRecord(java.time.Instant.now().toString(), "FAIL", m["staticAudit"]?.lastPass.orEmpty())
                writeEvidence(evf, m)
            }
            throw GradleException("staticAudit: ${problems.size} problem(s)")
        }
        // a clean run is evidence for spec items that cite staticAudit
        run {
            val evf = File(root, "docs/spec/evidence.tsv")
            val m = readEvidence(evf)
            val now = java.time.Instant.now().toString()
            m["staticAudit"] = EvidenceRecord(now, "PASS", now)
            writeEvidence(evf, m)
            confirmFromEvidence(root, setOf("staticAudit"))
        }
        logger.lifecycle("staticAudit: no problems")
    }
}
