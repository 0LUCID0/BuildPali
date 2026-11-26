---
trigger: always_on
description: Prefer SulfurFrame (sf) over Gradle for Fabric 1.21.1 compile, hotswap, and live verification.
---

## SulfurFrame First (Prefer over Gradle)

For Fabric 1.21.1 code edits in this workspace, prefer SulfurFrame (`sf`) over running `.\gradlew.bat`:

- Invoke via PowerShell: `& "$HOME\.sulfurframe\bin\sf.cmd" <command>` (follow `.agents/skills/sulfurframe/SKILL.md`).
- After editing Fabric 1.21.1 code, check `& "$HOME\.sulfurframe\bin\sf.cmd" status` first and use `sf wait` / `sf swap` for compilation and hotswap verification, plus `sf cmd` / `sf log` / `sf shot` for in-game verification.
- Avoid invoking `.\gradlew.bat` for routine compile/run checks when SulfurFrame can verify the change (or can be started with `sf run --world SFAgent` if needed).
- Do not run Gradle builds, compiles, or tests (`.\gradlew.bat build`, `compileJava`, `test`) while a SulfurFrame game client is running: Gradle rewrites the class output folders the running JVM reads (`NoClassDefFoundError` risk); use `sf wait` / `sf swap` instead.
- Use Gradle only for tasks SulfurFrame does not cover: headless JUnit tests (`:core:logic:test`, `:core:mod-fabric-1_21_1:test`, `:gui:mod-fabric-1_21_1:runEditorTest`), static audits (`:checkUiSymbols`, `:checkLogging`, `staticAudit`), non-1.21.1 modules, or clean/dependency tooling in `mc-build-and-test`.
- If `sf status` reports that the IDE/client is not running, do not silently fall back to heavy Gradle builds without reason: either ask the user to start the client, use `sf run --world SFAgent` when live verification is needed, or note why Gradle was used.
