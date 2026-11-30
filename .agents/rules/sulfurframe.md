---
trigger: always_on
description: Prefer SulfurFrame (sf) over Gradle for Fabric 1.21.1 compile, hotswap, and live verification.
---

## SulfurFrame First (Prefer over Gradle)

For Fabric 1.21.1 code edits in this workspace, prefer SulfurFrame (`sf`) over running `.\gradlew.bat`. How to use `sf`
is in the `sulfurframe` skill, installed from the SulfurFrame repository (not written here):

- Claude Code: plugin `sulfurframe@sulfurframe` (project scope, `.claude/settings.json`). New machine:
  `claude plugin marketplace add 0LUCID0/SulfurFrame`, then `claude plugin install sulfurframe@sulfurframe --scope project`.
- Codex, Gemini CLI, Cursor, Antigravity: `.agents/skills/sulfurframe/`, pinned in `skills-lock.json`. Update with
  `npx skills update`; do not edit the installed `SKILL.md` (an update overwrites it). Project rules go in this file.

This project:

- Invoke via PowerShell: `& "$HOME\.sulfurframe\bin\sf.cmd" <command>`.
- Start without IntelliJ: `sf run --world SFAgent` starts every mod (the default target, `:core:mod-fabric-1_21_1`
  `runAllModsClient`); one module only: `sf run --target :gui:mod-fabric-1_21_1 --world SFAgent`.
- After editing Fabric 1.21.1 code, check `& "$HOME\.sulfurframe\bin\sf.cmd" status` first and use `sf wait` / `sf swap` for compilation and hotswap verification, plus `sf cmd` / `sf log` / `sf shot` for in-game verification.
- Avoid invoking `.\gradlew.bat` for routine compile/run checks when SulfurFrame can verify the change (or can be started with `sf run --world SFAgent` if needed).
- Do not run Gradle builds, compiles, or tests (`.\gradlew.bat build`, `compileJava`, `test`) while a SulfurFrame game client is running: Gradle rewrites the class output folders the running JVM reads (`NoClassDefFoundError` risk); use `sf wait` / `sf swap` instead.
- Use Gradle only for tasks SulfurFrame does not cover: headless JUnit tests (`:core:logic:test`, `:core:mod-fabric-1_21_1:test`, `:gui:mod-fabric-1_21_1:runEditorTest`), static audits (`:checkUiSymbols`, `:checkLogging`, `staticAudit`), non-1.21.1 modules, or clean/dependency tooling in `mc-build-and-test`.
- If `sf status` reports that the IDE/client is not running, do not silently fall back to heavy Gradle builds without reason: either ask the user to start the client, use `sf run --world SFAgent` when live verification is needed, or note why Gradle was used.
