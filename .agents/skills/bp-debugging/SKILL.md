---
name: bp-debugging
description: >-
  Find the root cause of a BuildPali bug before changing code: reproduce it, locate it with graphify,
  match the symptom against the known pitfalls, prove the fix with a case that fails on the old code,
  and look for the same bug elsewhere. Use when something in BuildPali fails, hangs, crashes, does
  nothing, or a harness case or JUnit test turns red.
---

# BuildPali Debugging

No fix before the cause is known. A fix that makes the symptom go away without an explanation is a guess.

## 1. Reproduce first

Pick the cheapest way that shows the failure, and keep it: it becomes the regression check in step 5.

| Where the bug lives | How to reproduce |
|---|---|
| Pure logic (`*/logic`, `:api`) | A JUnit test in that module |
| Server-side behaviour in the game | `sf cmd` + `sf log` in the running client (`sulfurframe` skill) |
| GUI, tools, world state | The harness case for that area: `-PeditorTestOnly=<family>.*` ([dev-environment 8](../../../docs/guides/dev-environment.md)) |

If it does not reproduce, say so. Do not change code to fix a failure nobody has seen.

## 2. Locate

- Run `graphify query "<symptom or feature>"` first, then `graphify path "<A>" "<B>"` for how two parts connect ([graphify rule](../../rules/graphify.md)). Check what it returns against the source: the graph can be one edit behind.
- Turn on the area logger instead of adding prints: `-PbpLog=<area>:debug` (loggers are `buildpali-<area>`, see [pitfalls: logging](../../../docs/guides/DEVELOPER_PITFALLS.md)).
- Hangs: take a `jstack` of the client JVM and read the Server thread before guessing.

## 3. Match the symptom against known pitfalls

These have each broken BuildPali before. Read the matching section of [DEVELOPER_PITFALLS](../../../docs/guides/DEVELOPER_PITFALLS.md) before looking anywhere else.

| Symptom | Section |
|---|---|
| An edit reads old blocks; two edits undo each other | Threads: `server.execute(r)` inside a task |
| Server freezes; harness shows `TimeoutException` in a row | Threads: `join()` on a chunk future |
| A mask matches every block | Edit engine: `MaskBinding` |
| Block properties (stair facing) lost after a write | Edit engine: `FabricBlockImpl.equals`; harness: stateful blocks |
| Light left behind after an edit ("ghost light") | Light: "section empty" timing |
| Works in dev, breaks in the release jar | Vanilla code: reflection proxies |
| A GUI button sends a command that does nothing | Client and GUI: commands go by packet, not chat |
| Raw `buildpali.xxx` key shows in chat | Text and logs: language keys |
| The dock draws over a modal | Client and GUI: `ScreenDimRenderer` path |
| A harness case fails only in long runs or after another case | Harness: shards, lanes, order |

## 4. One hypothesis at a time

State the cause in one sentence, name the evidence that would prove it wrong, then look for that evidence. Change one thing per try. After three failed hypotheses, stop and re-read step 2's output: the bug is probably not where you are looking.

## 5. Fix the cause and prove it

- Fix where the wrong value is made, not where it is noticed.
- The regression check from step 1 must **fail on the old code** and pass on the new. Show both (revert the fix once, or use `-PeditorTestFlag=` for the negative control). A check that cannot fail proves nothing.
- Do not compile with Gradle while a SulfurFrame or harness client is running; use `sf wait` / `sf swap`.

## 6. Look for the same bug elsewhere

Write down the pattern behind the bug (for example "mask used without `MaskBinding.bind`"), then search for every other place with that pattern: `graphify query`, then `rg` over the source. Fix or list each hit.

## 7. Record what is new

A bug class that is not yet in DEVELOPER_PITFALLS goes there as rule, what happened, and what we do now. One-off typos do not.

## Origin

Approach adapted for BuildPali from `systematic-debugging` and `verification-before-completion` in
[obra/superpowers](https://github.com/obra/superpowers) (MIT, commit `22f0b463`) and `variant-analysis` in
[trailofbits/skills](https://github.com/trailofbits/skills) (CC-BY-SA-4.0, commit `149d7b21`). No text is copied from either; read the originals for the general method.
