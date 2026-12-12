---
name: bp-build
description: >-
  Maintain BuildPali's multi-module Gradle setup on Windows: clear Gradle file locks (clean-build.ps1),
  check that modules have no dependency cycle (detect_gradle_cycles.py), tidy settings.gradle.kts, and
  scaffold a new Minecraft version module. Use for build problems and module structure changes, not for
  choosing or running tests (bp-testing) or live checks (sulfurframe).
---

# BuildPali build maintenance

Scripts for the build itself. Which tests to run and how lives in `bp-testing`; the running client in `sulfurframe`.

## Scripts (in `./scripts/`)

1. **Windows Lock-Safe Gradle Clean** (`scripts/clean-build.ps1`):
   Stops the Gradle daemon, runs `gradlew clean` with relative classpath (safe under Korean/Unicode paths), and optionally terminates repo-scoped stray `java.exe`/`javaw.exe` processes (`-Force`) or cleans legacy `build_old_*` dirs (`-PurgeOldBackups`).
   ```powershell
   powershell -NoProfile -ExecutionPolicy Bypass -File .agents/skills/bp-build/scripts/clean-build.ps1
   powershell -NoProfile -ExecutionPolicy Bypass -File .agents/skills/bp-build/scripts/clean-build.ps1 -Force -PurgeOldBackups
   ```

2. **Gradle Circular Dependency Check** (`scripts/detect_gradle_cycles.py`):
   Parses `settings.gradle.kts` and all `build.gradle*` project dependencies to verify there are no dependency cycles across `api`, `core`, `gui`, `ai`, `3dio`, and `terrain`.
   ```powershell
   python .agents/skills/bp-build/scripts/detect_gradle_cycles.py
   ```
   *(If `python` is not on global PATH, run with `& "$env:USERPROFILE\.gemini\tools\graphify-venv\Scripts\python.exe"`.)*

3. **Scaffold New Minecraft Version** (`scripts/scaffold-version.ps1`):
   Generates `mod-fabric-<ver>` / `mod-forge-<ver>` module directories from `tools/templates/` and appends `include(...)` lines to `settings.gradle.kts`.
   ```powershell
   powershell -NoProfile -ExecutionPolicy Bypass -File .agents/skills/bp-build/scripts/scaffold-version.ps1 1.21.4 fabric
   ```

4. **Normalize `settings.gradle.kts`** (`scripts/normalize-settings.ps1`):
   Deduplicates and groups `include(...)` lines by module area (`core`, `gui`, `ai`, `3dio`), creating a timestamped backup first.
   ```powershell
   powershell -NoProfile -ExecutionPolicy Bypass -File .agents/skills/bp-build/scripts/normalize-settings.ps1
   ```
