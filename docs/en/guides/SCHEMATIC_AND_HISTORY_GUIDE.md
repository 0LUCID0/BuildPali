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

### 1.2 Save, Load, Export, Pools & Verification

```bash
# Core file management (saved under config/buildpali/schematics/)
/bp schematic save watchtower
/bp schematic load watchtower
/bp schematic paste watchtower -a
/bp schematic list
/bp schematic info watchtower
/bp schematic materials watchtower
/bp schematic move watchtower medieval/towers
/bp schematic export watchtower overwrite=true    # .schem v3 to WorldEdit folder (3DIO)
/bp schematic delete watchtower

# Random variant pool — paste or brush a folder of trees/houses with random variety
/bp schematic loadall pine_trees
/bp schematic unload pine_trees/tree_01
/bp schematic clear

# One-line clipboard share code (bpstruct1:...) — paste into Discord or chat
# Opening BuildPali's Editor auto-detects codes on your OS clipboard for one-click import
/bp schematic code watchtower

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

### 2.2 Multiplayer-Safe Undo & Preserved Branches

- **Ownership-Aware Undo**: When multiple builders edit overlapping areas, `/bp history undo` reverts **only your blocks** and skips blocks modified more recently by another player (reporting how many blocks were preserved). When that other player later undoes their edit, the original pre-both-edits block returns cleanly.
- **Branching Timeline**: Undoing several steps and making a new edit never erases your undone work—previous branches remain accessible:

```bash
/bp history branch list
/bp history branch use 2
```

### 2.3 Compound Edits & Region Snapshots

```bash
# Bundle multiple commands into one undo entry
/bp history compound start gate_frame
/bp edit walls stone_bricks
/bp edit overlay mossy_stone_bricks
/bp history compound end

# Save and restore named or timestamped region snapshots (same dimension only)
/bp history snapshot save before_roof
/bp history snapshot list
/bp history snapshot use before_roof
/bp history snapshot restore before_roof
/bp history timezone UTC
/bp history snapshot before 2026-12-01T18:00
/bp history snapshot delete before_roof
```

### 2.4 Investigating & Rolling Back Edits (`find` · `rollback` · `rerun`)

Moderators and leads (OP level 3 or `buildpali.history.*.others` for other players) can inspect nearby edits and roll them back cleanly:

```bash
/bp history find 30 20               # Edits within last 30 min & 20-block radius (clickable rollback)
/bp history rollback Steve 15 30     # Roll back Steve's last 15 min within radius 30 (or inselection=true)
/bp history rollback job 12          # Roll back a specific async job ID
/bp history rerun Steve 15 30        # Reapply edits reversed by a rollback
```

---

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
