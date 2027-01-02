# Frequently Asked Questions (FAQ)

Quick answers to the most common questions about installing BuildPali, game modes, mod compatibility, permissions, schematics, and AI/MCP integrations.

---

## Installation & Multiplayer

??? question "Do players need BuildPali installed on their client to use it on a multiplayer server?"
    **No.** With only `buildpali-core` (and Fabric API) on the server, players without the mod can join and use `/bp` commands, wands, brushes, clipboards and undo. Editing needs permission (operator level or a permission mod) and Creative mode; see the [Server Admin Guide](../guides/SERVER_ADMIN_GUIDE.md).

    The `Right Shift` editor, selection outlines, gizmos and paste previews need both `buildpali-core` and `buildpali-gui` in the player's own game. So do `/bp system gui`, which opens the editor, and `/bp schematic verify`, which draws its result over the world.

??? question "I joined without the mod and part of my `/bp` command is red"
    A game without the mod does not know the words used in place of a position, such as `/bp selection pos1 aim` or `pos1`, and paints them red. Press Enter anyway: the server runs the command. Numbers, `~` positions, `#logs` and quoted patterns with a space are not painted red.

??? question "Do I need all five modules?"
    Install only what you want:
    - **Core** (Required): All `/bp` categories and server engine
    - **GUI** (Recommended, client): Integrated 3D Editor & visual previews
    - **3DIO** (Optional): `.schem`, `.litematic`, `.schematic` I/O & `/bp schematic verify`
    - **Terrain** (Optional): `/bp generate terrain` and advanced terrain brushes
    - **AI** (optional, in preparation): `/bp ai` build agent & MCP server

---

## Game Modes & Permissions

??? question "I am OP, but my wooden axe wand and `/bp` commands do not work in Survival mode"
    This is intentional safety protection so creative tools never interfere with Survival gameplay. Grant `buildpali.survival` explicitly via a permissions mod such as LuckPerms (OP level alone does not unlock Survival mode).

??? question "Does BuildPali work in a singleplayer world with Cheats disabled?"
    Yes. The singleplayer world owner has full access in Creative mode regardless of the world's Cheats toggle. LAN guests follow standard server permission rules (default OP level 2).

---

## Mod Compatibility (WorldEdit · Axiom · Sodium · ScalableLux)

??? question "Can I run BuildPali alongside WorldEdit?"
    Yes. When WorldEdit is detected, BuildPali automatically disables its built-in `we_compat` alias pack so `//set` goes to WorldEdit and `/bp ...` goes to BuildPali. Undo histories remain independent.

??? question "Axiom is installed too, so `Right Shift` opens Axiom instead of BuildPali"
    When Axiom is present, BuildPali automatically rebinds its Editor toggle key to **`B`**. You can rebind any key in Editor Settings.

??? question "Is BuildPali compatible with Sodium and ScalableLux?"
    Yes. BuildPali integrates cleanly with Sodium chunk rebuilds and ScalableLux's public relighting entry points.

---

## Editing, Performance & AI

??? question "My edit command completed with 0 blocks changed"
    You likely have a global mask (`/bp mask set`) still active. Check the Mask widget on the bottom status bar or clear it with `/bp mask set none`.

??? question "Large edits apply gradually instead of freezing the server—is that normal?"
    Yes. BuildPali streams commits within `tickTimeBudgetMs` (default 40 ms) to keep TPS smooth. Monitor with `/bp system job status`, halt keeping progress with `/bp system job stop`, or cancel and roll back with `/bp system job cancel`.

??? question "Do I need a paid OpenAI key to use `/bp ai`?"
    The AI module is in preparation. You can use a local model without a paid API key. The built-in MCP server (`/bp ai mcp start`) binds strictly to localhost (`127.0.0.1`), runs only while its authorizing player is online, and can never execute server admin commands like `/op`.

---

## Reporting Bugs

Run `/bp system report` in-game to generate a diagnostics bundle (versions, loaded mods, config summary) and attach it when opening an issue on [GitHub Issues](https://github.com/0LUCID0/BuildPali/issues).
