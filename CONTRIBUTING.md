# Contributing to BuildPali (빌드빨리)

Thank you for your interest in contributing to **BuildPali**! Whether you are fixing a bug, adding a command or GUI tool, translating strings, or improving documentation, please follow the standards below so your pull request passes automated verification smoothly.

- **Full Korean Contributor Guide**: [`docs/guides/reference/CONTRIBUTING_GUIDE.md`](docs/guides/reference/CONTRIBUTING_GUIDE.md)
- **Full English Contributor Guide**: [`docs/en/reference/CONTRIBUTING_GUIDE.md`](docs/en/reference/CONTRIBUTING_GUIDE.md)
- **Architecture & Module Boundaries**: [`docs/STRUCTURE.md`](docs/STRUCTURE.md)
- **Developer & Addon API (`:api`, MIT)**: [`docs/en/reference/DEVELOPER_API_GUIDE.md`](docs/en/reference/DEVELOPER_API_GUIDE.md)

---

## Quick Development Commands

```powershell
# Launch all modules in the integrated Fabric dev client (sound muted automatically)
.\gradlew.bat :core:mod-fabric-1_21_1:runAllModsClient

# Run static audit and unit tests
.\gradlew.bat fileMap staticAudit :core:logic:test :core:mod-fabric-1_21_1:test --no-build-cache

# Regenerate generated command reference (KO + EN) and file map
.\gradlew.bat commandRef fileMap
```

Preview the docs site (Python):

```powershell
pip install mkdocs-material
mkdocs serve
```

---

## Non-Negotiable Repository Rules

1. **Module Boundaries (`docs/STRUCTURE.md`)**:
   - `:api` (MIT) and all `*:logic` modules must have **zero** Minecraft, Fabric, or Netty dependencies and remain Java 8 compatible.
   - No cross-module reflection (`staticAudit` check 23).
2. **Clean-Room & License Compliance (LGPL-3.0 / MIT)**:
   - Never decompile, inspect bytecode (`javap`), or copy code from closed-source, paid, or non-LGPL-compatible mods (e.g., Axiom, FAWE, Paper internals, GPL-only mods).
   - Third-party runtime integration must use public entry points only—never `setAccessible(true)` or mixins into other mods' classes.
3. **Safety & Determinism**:
   - Register client-to-server packets through `ClientPackets.register` (enforces permissions & rate limits).
   - Write files atomically via `SafeFiles.write`.
   - Use position/seed-deterministic `PositionRandom` inside patterns and masks (never `Math.random()` or `ThreadLocalRandom`).
4. **Localization Parity (`en_us.json` & `ko_kr.json`)**:
   - Keep keys and `%s` placeholders in sync across both languages (never `%d` in Minecraft `Text.translatable`).
5. **Documentation & File Map**:
   - Every tracked file needs a 1-sentence purpose description (top-level Javadoc, first `# Heading`, or `FILES.md`).
   - Run `./gradlew fileMap staticAudit --no-build-cache` before opening a PR—CI enforces exit code 0.
