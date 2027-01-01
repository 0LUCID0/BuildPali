# Schematics & History Guide (`schematic` · `history`)

`/bp schematic` saves, loads, exports, shares, and verifies builds across standard Minecraft formats, while `/bp history` provides typed, branching, multiplayer-safe undo/redo, snapshots, and player rollbacks.

---

## 1. Schematics (`/bp schematic`)

### 1.1 Supported Formats

Core supports vanilla `.nbt` structures and `.bpobj` objects out of the box. Installing the optional **3DIO module (`buildpali-3dio`)** adds WorldEdit, FAWE, Axiom, Litematica, and MCEdit compatibility:

| Format | Origin / Purpose | Read | Write | Module |
|---|---|---|---|---|
| `.nbt` | Vanilla Structure Block & `/place template` (default save format) | Yes | Yes (`/bp schematic save`) | Core |
| `.bpobj` | BuildPali Object (preserves original blocks & transform) | Yes | Yes (`/bp schematic save <name> from=object`) | Core |
| `.schem` | WorldEdit / FAWE / Axiom (Sponge v1–v3) | Yes | Yes (v3 via `/bp schematic export`) | 3DIO |
| `.litematic` | Litematica (reads all regions, excludes air) | Yes | No | 3DIO |
| `.schematic` | Legacy MCEdit schematics (auto-mapped to modern block states) | Yes | No | 3DIO |

### 1.2 Save, Load, Export & Organize

```bash
/bp schematic save watchtower                 # Save clipboard to config/buildpali/schematics/watchtower.nbt
/bp schematic load watchtower                 # Load into clipboard + refresh GUI preview
/bp schematic paste watchtower -a             # Load and paste directly (skip air)
/bp schematic list                            # List saved schematics (also reads WorldEdit folder)
/bp schematic info watchtower                 # Dimensions & block count
/bp schematic materials watchtower            # Full bill of materials
/bp schematic move watchtower medieval/towers # Move into subfolder
/bp schematic export watchtower overwrite=true # Export .schem v3 to WorldEdit folder (3DIO)
/bp schematic formats                         # List formats supported by this server
/bp schematic delete watchtower
```

### 1.3 Folder Random Pools (`loadall`), Share Codes & Build Verification

```bash
# Load an entire folder so each paste or clipboard brush picks a random variant
/bp schematic loadall pine_trees
/bp schematic unload pine_trees/tree_01
/bp schematic clear

# Generate a one-line share code (bpstruct1:...) — paste into Discord/chat
# Opening BuildPali's Editor detects codes on your OS clipboard for one-click import
/bp schematic code watchtower

# Verify manual Survival/team construction against a blueprint (3DIO)
/bp schematic verify start watchtower at=100,64,200
/bp schematic verify status
/bp schematic verify stop
```

---

## 2. History, Branching Undo & Rollback (`/bp history`)

### 2.1 Typed & Branching Undo/Redo

```bash
# Undo or redo the latest action (auto-detects block, selection, clipboard, or tool)
/bp history undo
/bp history redo

# Filter by history type and count (1–1000)
/bp history undo block 3
/bp history undo selection
/bp history undo clipboard
/bp history undo tool
/bp history undo all 5

# Inspect history or switch preserved undo branches (never lose undone work)
/bp history list
/bp history info
/bp history distribution
/bp history branch list
/bp history branch use 2
/bp history clear block
```

!!! tip "Multiplayer-Safe Undo"
    If another player modifies blocks inside an area you previously edited, `/bp history undo` restores **only your blocks** and leaves the other player's newer edits untouched (reporting the count of protected blocks).

### 2.2 Compound Edits & Region Snapshots

```bash
# Group multiple commands into one undo entry
/bp history compound start gate_frame
/bp edit walls stone_bricks
/bp edit overlay mossy_stone_bricks
/bp history compound end

# Capture and restore named or timestamped snapshots of your selection
/bp history snapshot save before_roof
/bp history snapshot list
/bp history snapshot use before_roof
/bp history snapshot restore before_roof
/bp history timezone UTC
/bp history snapshot before 2026-12-01T18:00
/bp history snapshot delete before_roof
```

### 2.3 Investigating & Rolling Back Edits (`find` · `rollback` · `rerun`)

Moderators and builders (OP level 3 or `buildpali.history.*.others` for other players) can inspect nearby changes and cleanly roll them back or replay them:

```bash
# Find edits near you (last 30 minutes, radius 20)
/bp history find 30 20

# Roll back a player's edits from the last 15 minutes within radius 30 (or inselection=true)
/bp history rollback Steve 15 30

# Roll back a specific async job ID
/bp history rollback job 12

# Reapply rolled-back edits
/bp history rerun Steve 15 30
```

---

## Related Guides

- [Clipboard Guide](CLIPBOARD_GUIDE.md)
- [Object & Entity Guide](OBJECT_AND_ENTITY_GUIDE.md)
- [Server Admin Guide](SERVER_ADMIN_GUIDE.md)
