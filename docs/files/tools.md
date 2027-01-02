# 파일 지도: tools

> `./gradlew fileMap`이 만든 파일입니다. 손으로 고치지 마세요. 설명의 원본은 각 파일의 머리 설명, package-info.java, FILES.md입니다(AGENTS.md "Docs").

## tools

- `reach.py` — Classes in the GUI module that nothing reaches from the mod's entry points.

## tools/audit

- `bp_audit.py` — CLI runner, incremental reverse-dependency discovery, baseline diffing, and reporting for BuildPali static audit.
- `bp_audit_rules.py` — Tree-Sitter Java AST and cross-file dependency rule implementations for bp_audit.
- `test_bp_audit.py` — Regression tests (positive violations and Minecraft-exempt clean fixtures) for tools/audit/bp_audit.py.

## tools/bench

- `dedicated_ab_bench.py` — Dedicated-server A/B benchmark runner for native BuildPali (Fabric: Vanilla/Moonrise/ScalableLux) vs FAWE (Paper) under identical JVM, world, and client packet accounting.
- `fawe_bench.py` — FastAsyncWorldEdit side of the edit speed benchmark (the other side: -PeditorTest -PeditorTestFlag=bench).
- `mc1211_bot.py` — Minimal headless Minecraft 1.21.1 (protocol 767) client bot for dedicated-server edit benchmarks.
- `score_vs_fawe.py` — Counts the tasks BuildPali wins or ties against FAWE from result files; a tie has to be measured, not assumed.
- `world_view.py` — What a Minecraft 1.21.1 client knows of the world, so a benchmark can tell a packet that changed something from a resend.

## tools/bench/paper_probe

Paper Bukkit plugin probe for the dedicated-server A/B benchmark harness, compiled into an external run directory against Paper's runtime libraries to time FAWE edits identically to Fabric.

- `BpBenchProbe.java` — Paper counterpart to DedicatedBenchProbe exposing `/bpbench` for identical-clock A/B benchmarks against FAWE.

## tools/checks

- `claim_mods.py` — Checks with the real permission and claim mods on a dedicated server of our own: LuckPerms, Flan, Open Parties and Claims.
- `edit_wait.py` — How long a large path, slope or surface holds a dedicated server: the longest wait of another command, and how long it takes to refuse one that is too large.
- `light_portions.py` — Whether the light of a wide edit, handed to the game's light engine in portions, is cell for cell the light of one single pass, and whether a wide floor fits in memory.
- `load_and_soak.py` — Multi-player packet load (5/20 bots watching a 4M edit) and bounded soak check against a local Fabric server.
- `long_run.py` — Hours of players who join, edit, take it back and leave: does a server with BuildPali keep its memory, threads, files and world?
- `released_jar.py` — Runs the built release jars without the dev environment: a clean server and a real game client in folders of their own, a first edit and its undo typed in the chat.
- `server_safety.py` — Real dedicated-server checks no JUnit test can make: two players at once, a player without permission or of another version, a flood, a server killed during an edit, and undo after a restart.
- `two_editors.py` — Two real game clients with the editor open on one local server: what one does, seen from the other's world and the server's.
- `we_compat_parity.py` — Compares common we_compat WorldEdit/FAWE command lines cell-by-cell between BuildPali (Fabric) and FAWE (Paper).
- `wire_tap.py` — Passes a real game client's connection to a local server through and notes what the server sent it: command lists, completions, mod messages.

## tools/docs

- `command_search.py` — MkDocs hook: writes the command search's data from the command tree, its examples, the in-game help and the guides, and gives every command a link target.
- `lazy_images.py` — MkDocs hook: pictures load when they come into view, so the one hidden in the current light or dark mode never loads.
- `repo_links.py` — MkDocs hook: links from a site page to a repository file the site leaves out open that file on GitHub instead of a 404.
- `table_pipes.py` — Shows `a\\|b` in a table cell as a|b: GitHub drops that backslash, the site's Markdown keeps it in code.

## tools/mcp-bridge

- `README.md` — BuildPali MCP stdio-to-HTTP Bridge
- `buildpali-mcp-stdio.ps1` — Bridges an MCP client speaking stdio to the BuildPali MCP HTTP server, adding the program's key.

## tools/scripts

- `README.md` — BuildPali 스크립트 인덱스
- `audit_all_typecasts.py` — BuildPali 프로젝트 내 모든 형변환(Typecast) 구문 분류 및 안전성 분석 스크립트
- `build_balanced_dataset.py` — Build a balanced dataset manifest from external Minecraft structure samples.
- `clean_redundant_casts.py` — BuildPali 불필요한 형변환 제거 스크립트 (Clean Redundant Casts Script) 자바 코드 내 (int)(int) 및 (double)(double) 등의 중복/불필요한 형변환 패턴을 정제한다.
- `cleanup_codebase.py` — One-off cleanup: updates legacy source comments and cleans up Java imports.
- `cleanup_docs_archive.ps1` — Deletes archived docs older than a retention period, keeping README files.
- `cleanup_java_imports.py` — Enhanced Java Import Cleanup & Package Wildcard Consolidation Tool =================================================================== 1.
- `commit_docs_changes.ps1` — Commit and push docs/code sync changes for BuildPali Usage (PowerShell): cd .\tools\scripts\commit_docs_changes.ps1
- `generate_full_cast_inventory.py` — BuildPali 프로젝트 내 모든 캐스팅(Type Cast) 구문 전수 추출 및 전수 목록 생성기
- `install_mod.bat` — Copies the built BuildPali jars into the local Minecraft mods folder.
- `refactor_slider_rows.py` — Refactor BPViewBuilder slider rows for consistent alignment + scaled display.
- `register_docs_cleanup_task.ps1` — Registers a Windows scheduled task that runs the docs archive cleanup periodically.
- `remove_redundant_typecasts.py` — BuildPali 프로젝트 내 모든 불필요/중복 형변환(Redundant Casts) 전수 제거 및 정제 스크립트
- `run-editor-tests-sharded.ps1` — .SYNOPSIS Runs BuildPali's in-game Editor Interaction Regression Harness across N fresh Minecraft client shards and merges the resulting shard reports.
- `run_tests.bat` — Runs the core logic unit tests from a Windows prompt.
- `safe_git_revert.py` — Safe Git Revert Script ====================== Safely revert workspace changes to a target commit or HEAD without risking loss of uncommitted changes or untracked files.
- `setup_ml_env.ps1` — Creates the repo .venv and installs the offline ML workspace and its requirements.
- `strip_broken_emoji.py` — Remove Minecraft-unrenderable glyphs from GUI Java source.
- `test_minecraft.bat` — Builds BuildPali and starts the dev client for a manual check.

## tools/templates

- `fabric-mod-build.graddle.kts` — ============================================================ BuildPali Fabric Mod — 참조 빌드 스크립트 NOTE: 이 파일은 파일명 오타(graddle)가 있습니다.

## tools/templates/3dio/module

- `build.gradle.kts.template` — Template build script `tools/scripts` copies when scaffolding a new module of that kind.

## tools/templates/ai/module

- `build.gradle.kts.template` — Template build script `tools/scripts` copies when scaffolding a new module of that kind.

## tools/templates/core/fabric-module

- `build.gradle.kts.template` — Template build script `tools/scripts` copies when scaffolding a new module of that kind.

## tools/templates/core/forge-module

- `build.gradle.kts.template` — Template build script `tools/scripts` copies when scaffolding a new module of that kind.

## tools/templates/gui/module

- `build.gradle.kts.template` — Template build script `tools/scripts` copies when scaffolding a new module of that kind.
