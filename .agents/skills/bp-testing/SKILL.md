---
name: bp-testing
description: >-
  Choose and write BuildPali tests that can fail: JUnit for logic, in-game harness cases for world and
  GUI behaviour, staticAudit for repeatable checks; run only the families a change touches; prove each
  new test fails on the old code; keep docs/spec/FEATURES.md evidence current. Use when adding or changing a
  feature, fixing a bug, judging whether existing tests mean anything, or deciding what to run.
---

# BuildPali Testing

A test that passes on broken code is worse than no test: it says "verified" when nothing was checked.
How to run things lives in `mc-build-and-test` (Gradle) and `sulfurframe` (live client); this skill decides **what** to test and **how to know the test is real**.

## 1. Pick the level

| What changed | Test with | Run |
|---|---|---|
| Pure logic: parsers, regions, transforms, `:api` types | JUnit in that `*/logic` module | `.\gradlew.bat :core:logic:test` (or the module's `test`) |
| Fabric-side code that needs no registries | JUnit in `:core:mod-fabric-1_21_1` through a seam or interface stub (no `Bootstrap.initialize()`, no vanilla `Blocks`) | `.\gradlew.bat :core:mod-fabric-1_21_1:test` |
| World state, tools, GUI, packets | Harness case | `-PeditorTestOnly=<family>.*` |
| A rule that can be checked by reading files | A check in `staticAudit` (`gradle/conventions/static-audit.gradle.kts`) | `.\gradlew.bat staticAudit` |
| Quick look while the client runs | Not a test: `sf cmd` / `sf shot` | `sulfurframe` skill |

All JUnit suites at once: `.\gradlew.bat unitTest` (what CI runs, after `staticAudit`).
Never run Gradle compiles or tests while a SulfurFrame or harness client is running.

## 2. Write a test that can fail

- **Check the result, not the absence of errors.** For world edits, read the blocks back. Several features once "succeeded" while doing nothing.
- **Use values that only the right code produces.** A distinctive block (gold, diamond), stateful blocks such as `oak_stairs[facing=east,half=top]`, and expected counts that differ between the right and the likely wrong behaviour.
- **Harness cases:** follow [pitfalls: harness](../../../docs/guides/DEVELOPER_PITFALLS.md) (define the case in the area's `*Cases.java`, add its name to `HarnessRegistry.RUN_ORDER`). Compare against the region's state before the case, not against zero: test regions overlap natural terrain.
- **No `assertTrue(true)`, no `main()` that prints.** `staticAudit` rejects both.

## 3. Prove it fails on the old code

Before calling a new test done, make it fail once on purpose:
- bug fix: run it with the fix reverted (or behind `-PeditorTestFlag=` as a negative control);
- new feature: break the feature in one obvious way (return early, drop the write).

Report both runs. This stands in for mutation testing: the Trail of Bits `mutation-testing` skill uses mewt, which supports neither Java nor Windows. PIT would be the Java tool; it is not set up here.

## 4. Run only what the change reaches

Pick harness families by what the code touches (undo → `history.*`; selection tools → `row.select.*,mouse.*`; a domain → `-PeditorTestSuite=`). Run the full harness only after a change across many areas, and then split it with `tools/scripts/run-editor-tests-sharded.ps1` (a single client over an hour can crash in font upload).

## 5. Property-based tests (where they fit)

Good candidates are code with a law that holds for every input:
- rotate a clipboard four times, or flip it twice → unchanged;
- parse → print → parse a mask or pattern → same result;
- region volume, `contains`, and iteration count agree;
- schematic write → read → same blocks and states.

jqwik is **not** a dependency yet. Adding it means a `jqwik_version` entry with its reason in `gradle.properties` and a test dependency in the logic modules; ask before adding it. Until then, a loop over a fixed-seed `Random` in plain JUnit covers the same laws.

## 6. Keep the evidence honest

When a test becomes the proof for a feature, put its name in the **증거** column of [FEATURES](../../../docs/spec/FEATURES.md). `staticAudit` checks that every named `...Test` class and harness case exists. For harness coverage, consult [the CI workflow](../../../.github/workflows/harness.yml) for its smoke and shard selections. Cite the report from the run that exercised the case.

## Origin

Approach adapted for BuildPali from `test-driven-development` and `verification-before-completion` in
[obra/superpowers](https://github.com/obra/superpowers) (MIT, commit `22f0b463`) and `property-based-testing` and
`mutation-testing` in [trailofbits/skills](https://github.com/trailofbits/skills) (CC-BY-SA-4.0, commit `149d7b21`). No text is copied from either.
