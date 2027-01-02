# Automation, World, Navigation & System Guide (`custom` · `run` · `world` · `navigate` · `system`)

Build reusable workflows with typed aliases, `$variables`, macros, and shareable preset packs (`custom`), integrate vanilla or third-party mod commands into BuildPali's undo stack (`run`), maintain chunks and lighting (`world`), move rapidly across builds (`navigate`), and supervise async edit jobs (`system`).

---

## 1. Customization & Automation (`/bp custom`)

### 1.1 Typed Aliases (`/bp custom alias`)

Declare parameter types, value bounds, default values, direction helpers, and inline math:

```bash
/bp custom alias add wall bp edit walls stone_bricks
/bp custom alias add glassball "bp generate sphere glass $radius -h" radius=integer(1..64,default=8)
/bp custom alias explain glassball 12     # Dry-run expansion preview

# Register as root /wall & //wall, publish globally, or share with teammates
/bp custom alias root add wall
/bp custom alias root list
/bp custom alias global add wall
/bp custom alias share wall Alex
/bp custom alias list all
/bp custom alias unshare wall Alex
/bp custom alias info glassball
/bp custom alias rename glassball gball
/bp custom alias delete gball
```

| Placeholder Syntax | Meaning |
|---|---|
| `n=integer(1..64,default=8)` | Typed parameter (`integer`, `number`, `boolean`, `word`, `string`, `pattern`, `mask`, `player`, `direction`) |
| `$seed?` | Emits `seed=<value>` only when provided |
| `b=list(pattern)` or `blocks=list(pattern)` | Joins multiple words with commas (`stone dirt` → `stone,dirt`) |
| `$d.opposite` / `$d.axis` | Opposite direction or axis of a `direction` arg or `$facing` |
| `$calc($n*2)` | Inline arithmetic evaluation |
| `$pos` `$pos1` `$pos2` `$facing` `$hand` `$player` | Built-in caller context variables |
| `$$var` | Expands the caller's `/bp custom arguments` variable |

### 1.2 Named Variables (`/bp custom arguments`)

```bash
/bp custom arguments add roof weight(3,deepslate_tiles),deepslate_tile_slab
/bp custom arguments add wood spruce
/bp custom arguments add r 8

/bp edit set $roof
/bp edit replace $block air for=(block=$roof)     # Once for each item, in order
/bp edit set $roof[0]                              # One item; items count from 0
/bp edit set $roof[$i] at=100+$i,64,0 for=(i=0..$roof.length-1)   # When the number itself is needed
/bp edit set "$(wood)_stairs"                     # Parentheses join suffix text cleanly
/bp generate sphere stone $r*2+1 at=100+$r,64,0
/bp custom arguments list
/bp custom arguments info roof
/bp custom arguments delete roof    # Remove only when done with $roof
```

### 1.3 Recorded Macros (`/bp custom macro`)

Record multi-step sequences—including vanilla commands—and replay the entire macro as one edit. Use `/bp history undo` once to undo the whole run. Each player can keep up to 256 macros with up to 256 steps each.

```bash
/bp custom macro record tower
/bp edit walls stone_bricks
/bp edit overlay mossy_stone_bricks
/setblock ~ ~3 ~ lantern                # Automatically stored as run setblock ...
/bp custom macro stop                   # Or /bp custom macro cancel

/bp custom macro play tower             # Replay all enabled steps (or a single step index)
/bp custom macro play tower 2          # Play only step 2
/bp custom macro info tower
/bp custom macro step add tower edit smooth 2
/bp custom macro step insert tower 2 edit hollow 1
/bp custom macro step set tower 2 edit smooth 4
/bp custom macro step move tower 3 1
/bp custom macro step off tower 2       # Skip step 2 without deleting (re-enable with on)
/bp custom macro step delete tower 2
/bp custom macro root add tower         # Register /tower and //tower
```

### 1.4 Custom Flags, Saved Brushes & Preset Packs

Preset packs live in `config/buildpali/presets/`. Check the source file name of an imported pack before turning the whole pack on or off.

```bash
/bp custom flag set k mask=!air
/bp custom flag list
/bp custom flag delete k
/bp custom brush save cliff_tool
/bp custom brush list
/bp custom brush load cliff_tool

# Export/import aliases, macros, patterns, masks, deform expressions, poses & tools as one JSON pack
/bp custom preset list
/bp custom preset info we_compat
/bp custom preset on we_compat
/bp custom preset off we_compat
/bp custom preset export my_pack all
/bp custom preset import my_pack
/bp custom preset import overwrite my_pack
/bp custom preset delete my_pack   # Only to remove the pack
```

---

## 2. Undoable Vanilla & Modded Commands (`/bp run`)

```bash
/bp run fill $pos1 $pos2 dirt replace stone
/bp run summon armor_stand ~ ~ ~ {ShowArms:1b}
/bp run kill @e[type=item,distance=..20]
```

`/bp run` waits for queued BuildPali edits to finish, runs the command with the caller's normal permissions, and captures changed blocks, container contents, and entities into `/bp history undo`. (Global state such as weather, time, scoreboards, player inventory, and cross-dimension changes are not undone.)

---

## 3. World Management (`/bp world`)

```bash
# World utilities
/bp world relight                       # Relight all currently loaded chunks in this dimension
/bp world chunk info                    # Current chunk coordinates & region file (.mca)
/bp world chunk pregenerate 16          # Pregenerate chunks in selection or radius
/bp world chunk pregenerate status
/bp world chunk pregenerate stop
/bp world biome info
/bp world biome list 1

```

## 4. Navigation (`/bp navigate`)

Bind a held item with `/bp tool bind navwand` or use a compass. Left-click to land on the block in sight. Right-click to pass through a wall, floor or ceiling.

```bash
# Up and ceil add a glass foothold if needed
/bp navigate jumpto
/bp navigate through
/bp navigate ascend 1    # Go up one floor
/bp navigate descend 1   # Go down one floor
/bp navigate ceil 2      # Leave two blocks of clearance under the ceiling
/bp navigate up 10       # Rise ten blocks
/bp navigate unstuck     # Find open space above you
```

---

## 5. System controls (`/bp system`)

### 5.1 Background jobs (`/bp system job`)

```bash
# Supervise background edits without freezing server TPS
/bp system job status
/bp system job list                    # IDs and progress for active and waiting jobs
/bp system job pause all
/bp system job resume all
/bp system job stop all                 # Halt & keep blocks placed so far
/bp system job cancel all               # Halt & roll back all placed blocks
/bp system job confirm                  # Confirm an edit exceeding the safety threshold

```

### 5.2 Speed, fast mode, messages and utilities

```bash
# Movement speed (0.1x..10x), fast mode & personal output preferences
/bp system speed 3
/bp system speed reset
/bp system configuration fast on
/bp system configuration output.alias_expand always
/bp system configuration output.result verbose
/bp system configuration output.progress actionbar
/bp system configuration output.coalesce on     # Group repeated completion messages
/bp system configuration output.error_hints on  # Show allowed options after errors

# Calculator, block/item lookup & diagnostics
/bp system calculate "sin(deg(30)) * 20"
/bp system searchitem deepslate 1
/bp system tips
/bp system info
/bp system threads
/bp system reload
/bp system report
```

---

## 6. Troubleshooting

??? warning "My root alias (`/wall`) ran a different mod's command instead"
    BuildPali never overwrites root `/name` commands already claimed by vanilla Minecraft or another mod. Check `/bp custom alias root list` for conflicts, or call your alias via `/bp <alias>`.

??? warning "Brush strokes did not appear in my recorded macro"
    Macros record commands (`/bp ...` and vanilla commands), not raw mouse brush strokes or drag selections. Use `/bp near` or `/bp edit` commands inside macros for repeatable terrain or building steps.

---

## Related Guides

- [Coming from WorldEdit & FAWE](FROM_WORLDEDIT.md) · [Coming from Axiom](FROM_AXIOM.md)
- [Server Admin Guide](SERVER_ADMIN_GUIDE.md)
