---
name: mc-build-and-test
description: >-
  Build, clean, verify, and scaffold multi-module/multi-version BuildPali Minecraft Gradle
  projects on Windows. Use when resolving Gradle file locks (`clean-build.ps1`), checking
  inter-module circular dependencies (`detect_gradle_cycles.py`), running `:core:logic:test`
  or `:gui:mod-fabric-1_21_1:runEditorTest`, normalizing `settings.gradle.kts`, or scaffolding
  new Minecraft version modules (`scaffold-version.ps1`).
---

# Minecraft Multi-Module Build, Clean & Test

> Note: For routine Fabric 1.21.1 compile/hotswap/in-game checks, prefer the `sulfurframe` skill (`& "$HOME\.sulfurframe\bin\sf.cmd"`) instead of Gradle. Use this skill for tasks SulfurFrame does not cover (Gradle lock cleanup, cycle checks, headless JUnit/E2E tests, static audits, version scaffolding).

Centralizes BuildPali's Windows-safe Gradle build, lock cleanup, circular dependency audit, headless test execution, and version scaffolding tools.

## Scripts (Single Source of Truth)

All automation scripts live in `./scripts/` relative to this skill (no longer duplicated in `tools/scripts/`):

1. **Windows Lock-Safe Gradle Clean** (`scripts/clean-build.ps1`):
   Stops the Gradle daemon, runs `gradlew clean` with relative classpath (safe under Korean/Unicode paths), and optionally terminates repo-scoped stray `java.exe`/`javaw.exe` processes (`-Force`) or cleans legacy `build_old_*` dirs (`-PurgeOldBackups`).
   ```powershell
   powershell -NoProfile -ExecutionPolicy Bypass -File .agents/skills/mc-build-and-test/scripts/clean-build.ps1
   powershell -NoProfile -ExecutionPolicy Bypass -File .agents/skills/mc-build-and-test/scripts/clean-build.ps1 -Force -PurgeOldBackups
   ```

2. **Gradle Circular Dependency Check** (`scripts/detect_gradle_cycles.py`):
   Parses `settings.gradle.kts` and all `build.gradle*` project dependencies to verify there are no dependency cycles across `api`, `core`, `gui`, `ai`, `3dio`, and `terrain`.
   ```powershell
   python .agents/skills/mc-build-and-test/scripts/detect_gradle_cycles.py
   ```
   *(If `python` is not on global PATH, run with `& "$env:USERPROFILE\.gemini\tools\graphify-venv\Scripts\python.exe"`.)*

3. **Scaffold New Minecraft Version** (`scripts/scaffold-version.ps1`):
   Generates `mod-fabric-<ver>` / `mod-forge-<ver>` module directories from `tools/templates/` and appends `include(...)` lines to `settings.gradle.kts`.
   ```powershell
   powershell -NoProfile -ExecutionPolicy Bypass -File .agents/skills/mc-build-and-test/scripts/scaffold-version.ps1 1.21.4 fabric
   ```

4. **Normalize `settings.gradle.kts`** (`scripts/normalize-settings.ps1`):
   Deduplicates and groups `include(...)` lines by module area (`core`, `gui`, `ai`, `3dio`), creating a timestamped backup first.
   ```powershell
   powershell -NoProfile -ExecutionPolicy Bypass -File .agents/skills/mc-build-and-test/scripts/normalize-settings.ps1
   ```

## Standard Test Commands (Agent Execution)

Run Gradle directly without interactive `pause` wrappers:
- Core logic unit tests: `.\gradlew.bat :core:logic:test`
- Core Fabric 1.21.1 unit tests: `.\gradlew.bat :core:mod-fabric-1_21_1:test` (note: do not call `Bootstrap.initialize()` or reference vanilla `Blocks`/`Items`/`BlockEntity` constructors in tests here — `Registries` is unbootstrapped in this shared JVM; use pure logic seams or interface/`Proxy` stubs instead).
- GUI headless E2E harness: `.\gradlew.bat :gui:mod-fabric-1_21_1:runEditorTest -PeditorTest=ui,tool_sweep,smoke`
- Full build/test check: `.\gradlew.bat test`
