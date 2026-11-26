---
name: sulfurframe
description: >-
  Check code changes in the running Minecraft dev client without restarting it, through SulfurFrame's `sf` command:
  hotswap after an edit (`sf wait`), run commands in the world (`sf cmd`), read the game log (`sf log`), take a
  screenshot (`sf shot`), restart into the same world (`sf restart`), or start the client without IntelliJ (`sf run`).
  Use whenever a change should be seen working in the game (Fabric 1.21.1 modules), and report SulfurFrame problems
  with `sf feedback`.
---

# SulfurFrame: the running game for agents

SulfurFrame (an IntelliJ plugin) runs the mod's dev client and reloads changed code into it. The `sf` command lets
an agent in a terminal use that game. It lives in `~/.sulfurframe/bin`:

- POSIX shell / Git Bash: `sh ~/.sulfurframe/bin/sf <command>`
- PowerShell / cmd: `& "$HOME\.sulfurframe\bin\sf.cmd" <command>`

Run it from inside this repository (it finds the IDE session by the folder). `sf help` lists everything.

## Is a game running?

`sf status` first (needs SulfurFrame 0.3.0 or newer in IntelliJ; older ones have no `sf`). Exit code 3 means nobody
answered, and the message says why (no session for this folder, or none at all):
- the user has IntelliJ open with SulfurFrame: ask them to press Run client (or start it yourself as below), or
- start it without IntelliJ, in the background, and wait for it:
  `sf run --world SFAgent` (all mods: the default `:core:mod-fabric-1_21_1` runAllModsClient; one module:
  `sf run --target :gui:mod-fabric-1_21_1 --world SFAgent`). A missing world is created as a flat test world. The
  first start goes through Gradle (1-3 minutes); `sf status` shows "world 'SFAgent'" when it is in.

## The loop

1. Edit the source files as usual (save to disk; no IDE action needed).
2. `sf wait` — waits for the swap that edit starts and prints its log. Read it:
   - `redefined N` — applied; the new code runs from the next call.
   - `ran ... again`, `registered ...` — init code (`onInitialize*`) ran again, new registrations are in.
   - `restart needed: ...` — this change cannot go into a running JVM (see below): `sf restart`.
   - `compile failed` / errors — fix the code; nothing was sent.
3. Check the effect:
   - `sf log 40` or `sf log 100 <text>` — the game log (your mod's log lines, exceptions).
   - `sf cmd <command>` — e.g. `sf cmd give @p <modid>:<item>`, `sf cmd execute as @p at @s run setblock ~1 ~ ~ <block>`.
     Exit code 1 means the game refused it; the message says why.
   - `sf shot` — prints a PNG path; open it to see the screen (works while the window is covered).
   - `sf look` — the block or entity under the crosshair (class, state, NBT). `sf stats` — fps, tick time, memory.
4. Repeat. `sf swap` forces a compile + swap now if a save was not picked up.

Notes on reading the result:
- A change spread over several files: save them all, then `sf wait` once. A save in between may log `compile failed`
  (the other file is not there yet); nothing is sent then, and the next save compiles everything again.
- `not loaded N` is normal: those classes were never used yet in this game, so there is nothing to redefine; they load
  from the new class files the first time the game uses them. Exercise the feature (`sf cmd`, open the screen) to see it.
- A changed method or field that other files call: SulfurFrame compiles the callers too, and refuses the swap
  (`... no longer compile against it`) if they break. Fix the callers, save, `sf wait`.
- Avoid running Gradle builds of the mod (`gradlew build`, `compileJava`, tests) while the game runs: they rewrite the
  class folders the game reads. SulfurFrame 0.3.0 waits for a class file that is missing for a moment, but `sf wait`
  is the way to check a change.

## What needs a restart (`sf restart`, about 20-40 s, same world, no Gradle when build files are unchanged)

Removing a registered entry, removing an enum constant, removing a mixin or changing a `*.mixins.json` beyond adding,
removing an access widener entry that was there at startup, a JDK or Minecraft type added to or removed from a class's
hierarchy, `fabric.mod.json`, build files. Everything else (method bodies, new fields and methods, new classes, new
blocks/items/entities, changed `onInitialize`, new enum constants, new mixins, added access widener entries, assets
and data) applies live. Code in a method that is already running (a loop) keeps the old version until it returns.

## When SulfurFrame gets it wrong

Do not quietly work around it. Report it, then continue:

`sf feedback "<what you did, what you expected, what happened>"`

Be concrete: the file and change, the `sf` command and its output, what the game showed. The report is saved with the
current state (logs) for SulfurFrame's developers; nothing is sent over the network. Examples worth reporting: a swap
that says `redefined` but the game still runs the old code, `restart needed` for something the list above says is live,
a game that crashed right after a swap, `sf wait` returning before the swap, confusing messages.

## Do not

- Do not `sf quit` or `sf restart` a game the user started and is playing in without saying so.
- Do not edit files under `run/` or the IDE's settings to make SulfurFrame behave.
- `sf test` is for SulfurFrame's own demo mod, not this project.
