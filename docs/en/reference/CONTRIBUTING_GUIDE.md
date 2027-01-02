# Contributing Guidelines

Thank you for contributing to **BuildPali**! This guide covers local environment setup, architecture boundaries, clean-room license rules, automated checks, localization parity, and the pull request checklist.

---

## 1. Local Development Setup

| Requirement | Details |
|---|---|
| **JDK** | JDK 25 for Gradle daemon (Loom), **JDK 21** for Fabric mods, **Java 8** compatibility for `:api` & `*/logic` |
| **Encoding** | UTF-8 (`-Dfile.encoding=UTF-8`) |
| **Live Hotswap** | IntelliJ + **SulfurFrame (`sf`)** lets you hotswap changes and inspect in-game (`sf wait`, `sf cmd`, `sf shot`) without restarting Minecraft |

### Common Commands

```powershell
# Launch the integrated multi-module dev client (sound auto-muted)
.\gradlew.bat :core:mod-fabric-1_21_1:runAllModsClient

# Run static audit and unit tests
.\gradlew.bat staticAudit :core:logic:test :core:mod-fabric-1_21_1:test --no-build-cache

# Regenerate file map (docs/files/) and bilingual command reference (COMMANDS.md)
.\gradlew.bat fileMap commandRef
```

!!! warning "Never run Gradle builds while a SulfurFrame client is running"
    Gradle overwrites class output directories that the running JVM loads from. Use `sf wait` / `sf swap` while the game is running, and stop the game (`sf quit`) before running Gradle builds or unit tests.

---

## 2. Architecture & Safety Rules

1. **Pure Logic Isolation**: `:api` and all `*:logic` modules must never import Minecraft, Fabric, or Netty classes.
2. **Single Source of Truth (SSOT) & SRP**: Every rule or limit has one owner (e.g. `EditTickBudget`, `ClientUpdateBudget`). Merge pass-through wrappers into their caller or owner.
3. **No Cross-Module Reflection**: `gui`, `3dio`, and `ai` compile directly against `core`; core-to-GUI callbacks use `EditorView`; platform-neutral contracts live in `:api` (`staticAudit` check 23).
4. **Packet, File & Randomness Safety**:
   - Register C2S packets via `ClientPackets.register` (`staticAudit` check 24).
   - Write files atomically via `SafeFiles.write` (`staticAudit` check 25).
   - Use position/seed-deterministic `PositionRandom` inside patterns and masks—never `Math.random()` or `ThreadLocalRandom` (`staticAudit` check 18).

---

## 3. Clean-Room & License Rules (Mandatory)

BuildPali is licensed under **LGPL-3.0** (`:api` is **MIT**):

- **Closed-source, paid, or unknown-license mods** (e.g., Axiom): Never decompile, run `javap`, inspect bytecode, or read source.
- **Benchmark targets** (FAWE, Paper): Clean-room only—never read or copy internal source; reference only public commands and public APIs.
- **GPL-only code** (e.g., Moonrise): May be read to understand behavior, never copied into this repository.
- **Third-party runtime coupling**: Use public entry points only—never `setAccessible(true)` on private members or mixins into other mods' classes.

---

## 4. Testing, Localization & Documentation

### 4.1 Writing tests

- **Regression Tests**: Every bug fix must include a test (JUnit or GUI harness case) that fails on the old code and passes with the fix.

### 4.2 Translation

- **Localization (`en_us.json` & `ko_kr.json`)**: Add matching keys and `%s` placeholders to both language files (Minecraft `Text.translatable` does not support `%d`). Korean strings must follow the official glossary enforced by `staticAudit` check 7.

### 4.3 Documentation and file descriptions

- **File Descriptions & Docs**: Every tracked file requires a 1-sentence description (Java top-level Javadoc, Markdown `# Heading`, or `FILES.md`). Update `docs/README.md` when adding docs and run `./gradlew fileMap commandRef staticAudit`.

---

## 5. Pull Request Checklist

- [ ] Relevant JUnit tests pass (`:core:logic:test`, `:core:mod-fabric-1_21_1:test`, etc.)
- [ ] `./gradlew fileMap staticAudit --no-build-cache` exits 0 with zero errors
- [ ] `en_us.json` and `ko_kr.json` keys and placeholders match
- [ ] User-visible changes are summarized in `docs/CHANGELOG.md`
- [ ] Architecture boundaries and clean-room license rules are respected

---

## Related Docs

- [Developer & Addon API Guide](DEVELOPER_API_GUIDE.md)
- [Frequently Asked Questions (FAQ)](FAQ.md)
- [GitHub Issues](https://github.com/0LUCID0/BuildPali/issues)
