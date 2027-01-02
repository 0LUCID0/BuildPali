# Schematics & History Guide (`schematic` · `history`)

`/bp schematic` manages persistent blueprint files, multi-format interoperability, one-line share codes, and build verification, while `/bp history` delivers typed, branching, multiplayer-safe undo/redo, region snapshots, and player edit rollbacks.

---

## 1. Schematics (`/bp schematic`)

<div class="bp-symmetry" markdown>
<div class="bp-sym-col" markdown>
<span class="bp-sym-badge bp-sym-badge--cli">:material-console: CLI · Commands (/bp)</span>

```bash
/bp schematic save watchtower
/bp schematic load watchtower
/bp schematic paste watchtower -a
/bp schematic export watchtower overwrite=true
/bp schematic code watchtower
```
</div>
<div class="bp-sym-col" markdown>
<span class="bp-sym-badge bp-sym-badge--gui">:material-monitor-dashboard: GUI · Right Dock Library</span>

Manage Schematics, Clipboard slots, History, blueprint search, and 3D/schematic exports in one panel—with automatic OS clipboard detection for `bpstruct1:...` share codes.

<div class="bp-sym-scroll" markdown>
![BuildPali Editor Right Dock Library / Schematics panel](../../assets/images/shot-editor-blueprints.png#only-dark)
![BuildPali Editor Right Dock Library / Schematics panel](../../assets/images/shot-editor-blueprints-light.png#only-light)
</div>
</div>
</div>

### 1.1 Supported Formats & Modules

| Format | Origin / Compatibility | Read | Write | Module | Notes |
|---|---|---|---|---|---|
| `.nbt` | Vanilla Structure Block & `/place template` | Yes | Yes (`/bp schematic save`) | Core | **Default save format**; preserves non-cuboid selection shapes cleanly |
| `.bpobj` | BuildPali Object | Yes | Yes (`save <name> from=object`) | Core | Preserves non-destructive object baseline & transform |
| `.schem` | WorldEdit / FAWE / Axiom (Sponge v1–v3) | Yes | Yes (v3 via `/bp schematic export`) | 3DIO | Cuboid format; WorldEdit folder files also appear read-only in `/bp schematic list` |
| `.litematic` | Litematica | Yes | No | 3DIO | Reads all regions while skipping air |
| `.schematic` | Legacy MCEdit | Yes | No | 3DIO | Automatically maps legacy numeric block IDs to modern block states |

Run `/bp schematic formats` in-game to inspect the exact formats active on your server.

### 1.2 Save, load, export and organise

Save the active clipboard in `config/buildpali/schematics/`. Add `from=object` to save an object instead. Loading a schematic updates the clipboard and its preview. Use `schematic paste` to load and place it in one step. The placement options match `/bp clipboard paste`.

| Example | What it does |
|---|---|
| `/bp schematic save watchtower` | Save the copy |
| `/bp schematic load watchtower` | Load it without placing it |
| `/bp schematic paste watchtower -a` | Skip air. Use `corner=true` to align the lowest north-west corner or `-o` for the original location. |
| `/bp schematic list` | List saved files |
| `/bp schematic info watchtower` | Check size and block count |
| `/bp schematic materials watchtower` | List materials. Omit the name to inspect the clipboard. |
| `/bp schematic move watchtower medieval/towers` | Move the file into a subfolder |
| `/bp schematic export watchtower overwrite=true` | Replace the existing .schem file in the WorldEdit folder. Requires 3D I/O. |
| `/bp schematic delete watchtower` | Delete the saved file |

### 1.3 Random variants from a folder

Load a folder of trees, then stamp with `/bp tool brush clipboard` or use `/bp clipboard paste -a`. Each placement picks a variant. Unload one entry or clear the pool when done.

```bash
# Random variant pool — paste or brush a folder of trees/houses with random variety
/bp schematic loadall pine_trees
/bp schematic unload pine_trees/tree_01
/bp schematic clear

```

### 1.4 Share codes

Click the chat link to copy the code. The recipient can copy it and open the editor to import it into the library and clipboard.

```bash
# One-line clipboard share code (bpstruct1:...) — paste into Discord or chat
# Opening BuildPali's Editor auto-detects codes on your OS clipboard for one-click import
/bp schematic code watchtower

```

### 1.5 Check a build against a schematic

Use 3D I/O and a modded client to see missing and misplaced blocks in colour.

```bash
# Live build verification against a schematic (3DIO; your own game needs the mod to show it)
/bp schematic verify start watchtower at=100,64,200
/bp schematic verify status
/bp schematic verify stop
```

---

## 2. Typed Branching History, Snapshots & Rollback (`/bp history`)

### 2.1 Four Independent History Tracks

BuildPali separates **block edits (`block`)**, **selection changes (`selection`)**, **clipboard changes (`clipboard`)**, and **tool/brush changes (`tool`)**:

```bash
/bp history undo                     # Auto-detect latest track
/bp history redo
/bp history undo block 3             # Undo last 3 block edits only (1..1000)
/bp history undo selection           # Revert an accidental selection click
/bp history undo clipboard           # Restore overwritten clipboard
/bp history undo tool                # Revert brush tweak
/bp history undo all 5               # Undo 5 entries across all tracks
/bp history list
/bp history info
/bp history distribution             # Block diff breakdown of the last edit
/bp history clear block              # Clear track (all|block|selection|clipboard|tool)
```

### 2.2 Multiplayer-Safe Undo

- `/bp history undo` reverses your edit. It skips and counts blocks another player changed later. If that player also undoes their edit, the blocks return to their state before both edits.
- `/bp history redo` acts like a new edit. It reports how many of another player’s blocks it overwrites. Undo again to restore those blocks.
- This protection applies to recorded edits. Blocks placed or mined by hand may be overwritten.

Large overlapping edits take time to check. The server keeps running, but other edits wait for the undo to finish. Until then the history list shows the state before the undo.

### 2.3 Branching history

If you undo three steps and try a different design, those steps stay on a separate branch. List the branches and choose one by number.

```bash
/bp history branch list
/bp history branch use 2
```

### 2.4 Compound edits and clipboard slots

Run `/bp history clipboard list` before `/bp history clipboard use 2`. Slot 0 is the oldest.

```bash
# Bundle multiple commands into one undo entry
/bp history compound start gate_frame
/bp edit walls stone_bricks
/bp edit overlay mossy_stone_bricks
/bp history compound end

```

### 2.5 Region snapshots

Before changing the roof, save the selection. The name defaults to `default`. Select a snapshot with `use`, then apply it with `restore` in the original dimension. If the current selection overlaps the snapshot in that dimension, only the overlap is restored. Set the time zone before choosing a snapshot by time.

```bash
# Save and restore named or timestamped region snapshots (same dimension only)
/bp history snapshot save before_roof
/bp history snapshot list
/bp history snapshot use before_roof
/bp history snapshot restore before_roof
/bp history timezone Asia/Seoul
/bp history snapshot before 2026-12-01T18:00
/bp history snapshot after 2026-12-01T12:00
/bp history snapshot delete before_roof
```

### 2.6 Investigating & Rolling Back Edits (`find` · `rollback` · `rerun`)

Moderators and leads (OP level 3 or `buildpali.history.*.others` for other players) can inspect nearby edits and roll them back cleanly:

```bash
/bp history find 30 20               # Edits within last 30 min & 20-block radius (clickable rollback)
/bp history rollback Steve 15 30     # Roll back Steve's last 15 min within radius 30 (or inselection=true)
/bp history rollback job 12          # Roll back a specific async job ID
/bp history rerun Steve 15 30        # Reapply edits reversed by a rollback
```

---

Use `/bp system job cancel` to interrupt a large rollback. If the area is too large, reduce the radius or time window. You can undo a rollback or rerun with `/bp history undo`.

## 3. Troubleshooting

??? warning "`.schem` or `.litematic` files do not appear or fail to load"
    Install the optional **`buildpali-3dio`** module on the server (and client for local singleplayer), then verify with `/bp schematic formats`.

??? warning "Command blocks or TNT minecarts were stripped when pasting a schematic"
    For server security, privileged block-entity and entity payloads from schematic files require `buildpali.blockentity.privileged`.

??? warning "Snapshot restore says I am in the wrong dimension"
    Snapshots record their dimension ID to prevent accidentally overwriting Overworld coordinates inside the Nether or End. Return to the original dimension before restoring.

---

## Related Guides

- [Clipboard Copy, Paste & Sharing Guide](CLIPBOARD_GUIDE.md)
- [Object & Entity Guide](OBJECT_AND_ENTITY_GUIDE.md)
- [Server Admin Guide](SERVER_ADMIN_GUIDE.md)
