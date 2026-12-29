# BuildPali agent rules

The one rules file for every coding agent (Claude Code reads it through `CLAUDE.md`). Write rules here, not in new files.

## Where things are
- Doc index (one source per topic): `docs/README.md`. Read it before looking for or changing docs.
- Versions and why they are pinned: `gradle.properties` (with comments).
- Task procedures loaded on demand: `.agents/skills/` (testing, review, debugging, builds, i18n, GUI audit, SulfurFrame).

## Process & Environment Rules
- **NEVER kill `language_server.exe` or IDE Language Server processes.**
  - IDE language servers and background indexing processes must remain running at all times.
  - To work around Windows file locks on `build/` directories without killing `language_server.exe`:
    1. Stop stale Gradle daemons via `java -cp gradle/wrapper/gradle-wrapper.jar org.gradle.wrapper.GradleWrapperMain --stop`.
    2. Use PowerShell force-removal on build outputs if necessary: `powershell -Command "Get-ChildItem -Recurse -Filter build -Directory | ForEach-Object { Remove-Item -Recurse -Force $_.FullName -ErrorAction SilentlyContinue }"`.
    3. Run Gradle builds with `--no-build-cache` to avoid cache extraction lock collisions.
- **Third-party code: respect licenses, couple only through public entry points.** BuildPali is LGPL-3.0.
  - Closed, paid or unknown-license code (Axiom and other jars): never decompile, run `javap` or inspect bytecode on it, and never read its source.
  - FAWE and Paper are the benchmark comparison targets: never read their source or internals (clean room), only their public commands and APIs.
  - Open-source code with an LGPL-3.0-compatible license (LGPL, MIT, Apache, BSD; e.g. Starlight and ScalableLux, LGPL-3.0) may be read, and its code reused with attribution and its license kept. Check the project's `LICENSE` file first.
  - GPL-only code (e.g. Moonrise, GPL-3.0) may be read to understand its behaviour; never copy it into the repository.
  - MIT-style licenses that exclude a party or add a condition (MITNC-1.0, NC-MIT and other noncommercial variants) are not LGPL-3.0-compatible: never copy such code into the repository; couple to it only through its public API. Claude-based agents do not read MITNC-1.0 code: it names Claude and Claude Code as excluded, and whether work for a user is allowed is unclear.
  - Runtime coupling: what decides is who keeps the other mod's state safe, not whether its API is documented (many mods document none).
    - Allowed: public methods that hand the other mod a request ("relight these chunks") and leave locking, threading and saving to it; detecting a mod and stepping aside (skipping our own mixin, a null check, a vanilla path).
    - Allowed with conditions: public methods whose caller must keep rules (thread, locked area, chunk tickets). Read those rules in the source or its comments, write them in a comment at our call, and keep them for every input size.
    - Not allowed: `setAccessible(true)` on its private members, mixins into its classes, driving its scheduler or locks directly, or reading or writing its internal data. A speed gain is no reason for an exception.
    - For every undocumented call: name the mod version it was checked against, look the method up so that a missing one falls back to the vanilla path (or refuses with a message) instead of crashing, and cover it with a test or harness run with that mod installed.
    - A mod whose source may not be read (closed, unknown license, or excluded above): documented API only, since its calling rules cannot be checked.
    - Only exception: `StarlightLightWriter` writes light arrays (`SWMRNibbleArray`) for the commands that set light values by hand, because no request-style call exists. Do not use it for bulk edits. A new exception needs the user's approval and a line here.
    - When no allowed call exists, ask the mod's authors for one (issue or PR) before working around it.
  - Reflection: a way to call a mod that may not be installed, not a way past access limits. Use it only for calls that would compile as plain code if that mod were a dependency; the runtime coupling rules above still apply.
    - Keep the lookups for one purpose in one class, resolve each method once and cache it, and match parameter types (and the return type when it is used). No reflective calls in per-block loops of bulk edits.
    - Mod absent: stay silent. Mod present but the method missing: log one warning, then take the fallback. Never swallow that case.
    - Minecraft internals: a mixin accessor or invoker, not reflection by name (names differ in a released jar).
    - Between BuildPali modules: none (staticAudit check 21). `gui`, `3dio` and `ai` need the core mod, so they compile against it and call it directly; the core hands the GUI what it received through its own interface `EditorView`; contracts without Minecraft types go in `:api`.
  - Minecraft itself is not third-party code here: its Yarn-named sources from Loom `genSources` may be read locally, and its internals reached through mixins and accessors (the usual Fabric practice; Yarn is CC0). Decompiled code is never committed.

## Docs
One source per topic; the index is `docs/README.md` (read it before looking for or changing docs). Most used: `docs/spec/FEATURES.md` (feature state and evidence), `docs/AUDITS.md`, `docs/guides/DEVELOPER_PITFALLS.md`, `docs/STRUCTURE.md`, `docs/guides/dev-environment.md`.
- Every tracked file says what it is for, in one place, and `./gradlew staticAudit` fails when one does not:
  - Code and scripts (`.java`, `.kts`, `.gradle`, `.py`, `.ps1`, `.sh`, `.properties`): the file's own header. Java: the first sentence of the top-level type's Javadoc. Others: the leading comment.
  - Markdown: its first heading.
  - Files that cannot hold a comment (images, JSON, lang files, schematics, files without an extension): a line `` - `glob` — description `` in a `FILES.md` in their folder or a parent folder (globs relative to that folder).
  - Depth: one sentence, about 120 characters, saying what the file is responsible for and why (not how). Files of 300+ lines add a `Parts:` list of 2-5 items after it (required from 600 lines). A file that does not fit one sentence probably has more than one reason to change (`docs/STRUCTURE.md` rule 4).
  - Code comments and file descriptions are in English; `docs/` is in Korean.
- A package's responsibility, boundary and entry classes (3-6 lines): its `package-info.java`. No hand-written class lists there or in module READMEs (package map only): the file map lists them.
- The file map `docs/files/` is generated from those descriptions by `./gradlew fileMap`. Never edit it by hand; staticAudit fails when it is out of date.
- Behaviour a doc promises ("Esc reverts the field", "a theme survives a restart") is a spec item: a row in a Markdown table whose header has the columns `ID`, `증거` and `관련 코드`. Every spec source lives in `docs/spec/` (staticAudit fails on a spec row anywhere else): product scope in `FEATURES.md`, GUI behaviour in `GUI_SCREEN_SPEC.md`, commands, tools and server settings in `USER_OPERATIONS.md`. Design docs (`docs/guides/*_DESIGN.md`) keep the reasons and the open choices; a decided rule becomes a spec item there once it is built, and the design doc then points to it instead of repeating it. User guides contain instructions and examples.
  - `ID`: unique across all docs, like `GUI-EDIT-03`. Other docs and commits refer to it.
  - `증거`: backticked JUnit class (`FooTest`), harness case (`ui.text_tool`) or `staticAudit` (a static check), or `수동` when only a person can check it.
  - `관련 코드`: backticked class names or repo paths the behaviour depends on. The first one is the owner: the one place the rule or value is decided (change the behaviour there). The rest are the paths that reach it. A behaviour crossing layers (GUI → packet → server → logic) is fine; the same rule decided in two places is not.
  - When it was last confirmed is not written by hand: `./gradlew specVerify` records it from test results (it runs after every `test` task and harness run), `./gradlew specConfirm -Pid=ID` records a manual check. A confirmation keeps a fingerprint of the related code's content, so an item needs checking again only when that content changes (not when it is committed).
  - `docs/spec/STATUS.md` (generated by `./gradlew specStatus`, local and not in git like `evidence.tsv` and `confirmed.tsv`) lists failing items, items whose related code changed after their last confirmation, and manual items oldest first, plus which spec items each code file carries. Read it before changing behaviour, and look up the items of the files you edit there.
- Class names in `docs/` and `package-info.java` must exist in the repo; names from Minecraft or libraries go in `docs/external-names.txt`. `docs/CHANGELOG.md`, `docs/AUDITS.md` and `docs/BENCHMARK_ARCHIVE.md` are records and are not checked.
- Versions and why they are pinned: `gradle.properties` (with comments). Never repeat a version number in docs.
- Changes: the user-visible summary goes in `docs/CHANGELOG.md`, how it was fixed is in git. No "what changed this time" in other docs.
- Before release there is one version: user guides describe only the current form (no version labels, no "old spelling" or migration notes; staticAudit check 15), and code keeps no fallbacks for old file names or spellings. A migration of the developer's own local data is done locally, not shipped.
- Creating or deleting a doc: update `docs/README.md` in the same change.
- Roadmap items are numbered by their order. After removing or moving one, run `./gradlew roadmapRenumber`: it renumbers the items and rewrites references to them (`N번` in the roadmap; `ROADMAP N`, `ROADMAP N.M`, `[ROADMAP](...) N번` elsewhere). staticAudit fails on a gap or a reference to a missing item. Records (AUDITS, CHANGELOG) keep their numbers.

## Code structure
- Where code goes and when to split or merge: `docs/STRUCTURE.md` (architecture rules). Before adding a file, name the decision it owns; a file that only forwards calls is merged into its caller or the owner, and repeated same-shaped classes become one generic class plus data.

## Keep tool output small
Every line a command prints is re-read on every later turn. Across recent sessions (measured 2026-11-30), shell output and file reads took about three quarters of the tokens, mostly from searches, Gradle, `cat`/`sed`, and git.
- Search narrow first: `rg -l` / `rg -c` for which files, then the matches with little context. Leave out `build/`, `graphify-out/`, and lang JSON unless they are the target.
- Read only the lines you need (Read with offset/limit, `sed -n a,bp`), not whole large files such as harness case files or lang JSON.
- Gradle: `-q --console=plain`, and keep only the tail or the error lines. For harness reports and game logs, search for `FAIL`, `ERROR`, or `Exception` instead of reading the whole file.
- Take screenshots only when the check is visual, at reduced scale.
- Don't re-run `git status` / `git diff` / a search whose output you already have.

## Audits
- After a review or assessment (do the docs match the code, are tests meaningful, progress against the goals), record it in `docs/AUDITS.md`: scope, method, findings, and **what was not checked**. Read its latest entry before starting a new review.
- A check that can be repeated mechanically goes into `./gradlew staticAudit` (`gradle/conventions/static-audit.gradle.kts`), not into the record.

## Benchmarks
- Dedicated-server benchmarks (`tools/bench/dedicated_ab_bench.py`) run with `--discard-first` enabled by default across all suites (`all`, `work`, `real`): every measured pair runs once unrecorded to warm up before recording, except `unloaded=True` pairs (`replace far 12M unloaded`) which are skipped so chunk-unload state is preserved. Use `--no-discard-first` (or `BENCH_DISCARD=0`) only when explicitly testing cold runs. See `docs/BENCHMARK.md`.

## SulfurFrame first (prefer it over Gradle)

For Fabric 1.21.1 code edits in this workspace, prefer SulfurFrame (`sf`) over running `.\gradlew.bat`. How to use `sf`
is in the `sulfurframe` skill, installed from the SulfurFrame repository (not written here):

- Claude Code: plugin `sulfurframe@sulfurframe` (project scope, `.claude/settings.json`). New machine:
  `claude plugin marketplace add 0LUCID0/SulfurFrame`, then `claude plugin install sulfurframe@sulfurframe --scope project`.
- Codex, Gemini CLI, Cursor, Antigravity: `.agents/skills/sulfurframe/` (local, not in git: install with `npx skills add 0LUCID0/SulfurFrame`), pinned in `skills-lock.json`. Update with
  `npx skills update`; do not edit the installed `SKILL.md` (an update overwrites it). Project rules go in this file.

This project:

- Invoke via PowerShell: `& "$HOME\.sulfurframe\bin\sf.cmd" <command>`.
- Start without IntelliJ: `sf run --world SFAgent` starts every mod (the default target, `:core:mod-fabric-1_21_1`
  `runAllModsClient`); one module only: `sf run --target :gui:mod-fabric-1_21_1 --world SFAgent`.
- After editing Fabric 1.21.1 code, check `& "$HOME\.sulfurframe\bin\sf.cmd" status` first and use `sf wait` / `sf swap` for compilation and hotswap verification, plus `sf cmd` / `sf log` / `sf shot` for in-game verification.
- Avoid invoking `.\gradlew.bat` for routine compile/run checks when SulfurFrame can verify the change (or can be started with `sf run --world SFAgent` if needed).
- Game sound stays off when an agent launches Minecraft. Every client launch runs `muteClientSound` (master volume 0 in the shared run folder's `options.txt`), so `sf run` and the Gradle run tasks start muted. For a client started any other way (another run folder, a released jar), set master volume to 0 in its `options.txt` before launching, or with Options → Music & Sounds when it is already open.
- Do not run Gradle builds, compiles, or tests (`.\gradlew.bat build`, `compileJava`, `test`) while a SulfurFrame game client is running: Gradle rewrites the class output folders the running JVM reads (`NoClassDefFoundError` risk); use `sf wait` / `sf swap` instead.
- Use Gradle only for tasks SulfurFrame does not cover: headless JUnit tests (`:core:logic:test`, `:core:mod-fabric-1_21_1:test`, `:gui:mod-fabric-1_21_1:runEditorTest`), static audits (`:checkUiSymbols`, `:checkLogging`, `staticAudit`), non-1.21.1 modules, or clean/dependency tooling in `bp-build`.
- If `sf status` reports that the IDE/client is not running, do not silently fall back to heavy Gradle builds without reason: either ask the user to start the client, use `sf run --world SFAgent` when live verification is needed, or note why Gradle was used.

## graphify: use the code knowledge graph before searching

This project has a graphify knowledge graph at graphify-out/.

Rules:
- For codebase or architecture questions, when `graphify-out/graph.json` exists, first run `graphify query "<question>"` (CLI) or `query_graph` (MCP). Use `graphify path "<A>" "<B>"` / `shortest_path` for relationships and `graphify explain "<concept>"` / `get_node` for focused concepts. These return a scoped subgraph, usually much smaller than `GRAPH_REPORT.md` or raw grep output.
- If graphify-out/wiki/index.md exists, navigate it instead of reading raw files
- Read graphify-out/GRAPH_REPORT.md only for broad architecture review or when query/path/explain do not surface enough context
- After modifying code files in this session, run `graphify update .` to keep the graph current (AST-only, no API cost)
- On this Windows machine, `graphify` lives in the dedicated venv rather than global `PATH`; invoke CLI commands with `$env:PYTHONUTF8="1"; & "$env:USERPROFILE\.gemini\tools\graphify-venv\Scripts\graphify.exe" ...` when MCP tools are unavailable
