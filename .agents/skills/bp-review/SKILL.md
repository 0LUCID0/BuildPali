---
name: bp-review
description: >-
  Review a BuildPali change (working diff, branch, or PR) for what generic code review misses: who
  else the change reaches, module and :api contract boundaries, whether docs/spec/FEATURES.md and the user
  guides still describe the code, and BuildPali's own rules (language keys, logging, GUI packets,
  MaskBinding, job footprint, versions). Use before committing or merging, or when asked whether a
  change is safe or matches the spec.
---

# BuildPali Change Review

Review the **change**, not the whole repository. Get it with `git diff` (working tree), `git diff <base>...HEAD` (branch) or `gh pr diff <n>`.
In Claude Code, `/code-review` hunts for general bugs; this skill adds the BuildPali-specific passes. Run both for anything non-trivial.

## 1. Reach: who else does this change touch

- For each changed public method or type, find its callers: `graphify explain "<name>"`, `graphify path "<changed>" "<suspected caller>"`, then confirm with `rg` (the graph can be one edit behind).
- A change in `:api` reaches every module. Check each implementer and caller, not just the one that prompted the change ([STRUCTURE](../../../docs/STRUCTURE.md), architecture rules).
- Changed packet payloads: both sides and the size limits in [PACKET_SPECIFICATION](../../../docs/guides/networking/PACKET_SPECIFICATION.md) must agree.

## 2. Module boundaries

- Order is `api → core → gui → terrain → 3dio → ai` (`moduleOrder` in the root `build.gradle.kts`). A module may depend only on modules to its left.
- A new project dependency: run `.agents/skills/mc-build-and-test/scripts/detect_gradle_cycles.py`.
- `api` and `*/logic` use no Minecraft, Fabric or Forge classes and target **Java 8** (no `var`, records, `List.of`, switch expressions); platform code goes in `mod-fabric-*`.
- A package's responsibility is in its `package-info.java`. A class added against it is either misplaced or the file needs updating.

## 3. Spec and docs still match

- If the diff touches a feature listed in [FEATURES](../../../docs/spec/FEATURES.md), is its implementation/verification state and evidence still true?
- User-visible behaviour changed → the guide that covers it (`docs/guides/user-guides/*`, `COMMAND_GUIDE` for `/bp` words) and an entry in `docs/CHANGELOG.md` Unreleased.
- Versions are written only in `gradle.properties` (with the reason), never in docs or build files.

## 4. BuildPali rules (each has broken things before)

Details and history in [DEVELOPER_PITFALLS](../../../docs/guides/DEVELOPER_PITFALLS.md).

- [ ] Player-visible text goes through language keys in both `en_us.json` and `ko_kr.json`; no unicode-font symbols or emoji in GUI text.
- [ ] Logging is SLF4J with a `buildpali-<area>` logger; no `System.out`, `printStackTrace`, `java.util.logging`.
- [ ] The GUI sends `/bp` lines by packet, never through chat.
- [ ] Any place that tests a mask against the world calls `MaskBinding.bind` first; a pattern that reads the current block turns on `readsCurrentBlock()`.
- [ ] A new command that writes outside the selection box stays `JobFootprint.UNKNOWN` (not `IN_SELECTION`).
- [ ] World reads for an edit happen inside the queued task, not when the packet arrives; no `join()` on chunk futures on the server thread.
- [ ] No reflection `Proxy` implementing a game interface (breaks in the release jar).
- [ ] New tests can fail (see `bp-testing`).

Mechanical checks (Gradle; not while a SulfurFrame or harness client runs):
`.\gradlew.bat staticAudit checkLogging checkUiSymbols`

## 5. Easy to misuse

For a new or changed public API, ask what a caller will get wrong: inclusive or exclusive bounds, block vs chunk vs section coordinates, nullable returns, which thread may call it, whether it copies or shares mutable state. If misuse compiles and fails silently, prefer a type or a check that makes it fail loudly.

## 6. Same mistake elsewhere

A finding that comes from a pattern (not a one-off) gets a search for its other instances, as in `bp-debugging` step 6.

## 7. Report

List findings most severe first, each with `file:line`, what goes wrong, and when. Say what you did not check.
A review that judges whether docs match code, whether tests mean anything, or progress against goals is recorded in [AUDITS](../../../docs/AUDITS.md) (scope, method, findings, **what was not checked**), per `AGENT.md`.

## Origin

Approach adapted for BuildPali from `differential-review`, `spec-to-code-compliance`, `sharp-edges` and `variant-analysis` in
[trailofbits/skills](https://github.com/trailofbits/skills) (CC-BY-SA-4.0, commit `149d7b21`) and `requesting-code-review` in
[obra/superpowers](https://github.com/obra/superpowers) (MIT, commit `22f0b463`). No text is copied from either.
