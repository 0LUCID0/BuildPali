# Automation, World, Navigation & System Guide (`custom` · `run` · `world` · `navigate` · `system`)

Automate repetitive workflows with typed aliases, variables, macros, and preset packs (`custom`), bridge vanilla or modded commands into BuildPali's undo stack (`run`), maintain chunks and lighting (`world`), move rapidly across builds (`navigate`), and manage async jobs (`system`).

---

## 1. Customization & Automation (`/bp custom`)

### Typed Aliases (`/bp custom alias`)

```bash
# Simple alias
/bp custom alias add wall bp edit walls stone_bricks

# Typed parameters with bounds & default values
/bp custom alias add glassball "bp generate sphere glass $radius -h" radius=integer(default=8)
/bp custom alias explain glassball 12     # Preview expanded command without running

# Root commands (/wall, //wall), global publishing & sharing
/bp custom alias root add wall
/bp custom alias root list
/bp custom alias global add wall
/bp custom alias share wall Alex
/bp custom alias list all
/bp custom alias delete glassball
```

Supported parameter types: `integer`, `number`, `boolean`, `word`, `string`, `pattern`, `mask`, `player`, `direction`, plus built-ins `$pos`, `$pos1`, `$pos2`, `$facing`, `$hand`, `$player`, and `$calc(...)`.

### Named Variables (`/bp custom arguments`)

```bash
/bp custom arguments add roof weight(3,deepslate_tiles),deepslate_tile_slab
/bp custom arguments add r 8
/bp edit set $roof
/bp generate sphere stone $r*2+1 at=100+$r,64,0
/bp custom arguments list
```

### Recorded Macros (`/bp custom macro`)

Record multi-step sequences—including vanilla commands—and replay the entire macro as **one undo step**:

```bash
/bp custom macro record tower
/bp edit walls stone_bricks
/bp edit overlay mossy_stone_bricks
/bp custom macro stop                  # Or /bp custom macro cancel

/bp custom macro play tower            # Replay all enabled steps (or a single step number)
/bp custom macro info tower
/bp custom macro step add tower edit smooth 2
/bp custom macro step insert tower 2 edit hollow 1
/bp custom macro step move tower 3 1
/bp custom macro step off tower 2      # Skip step 2 (re-enable with on)
/bp custom macro step delete tower 2
```

### Custom Flags, Saved Brushes & Preset Packs

```bash
/bp custom flag set k mask=!air
/bp custom brush save cliff_tool
/bp custom brush load cliff_tool

# Share aliases, macros, patterns, masks, deform presets, poses & tools as one JSON pack
/bp custom preset list
/bp custom preset info we_compat
/bp custom preset on we_compat
/bp custom preset off we_compat
/bp custom preset export my_pack all
/bp custom preset import my_pack
```

---

## 2. Undoable Vanilla & Modded Commands (`/bp run`)

Wrap any vanilla or third-party mod command with `/bp run` so it executes after queued BuildPali edits and captures all block, container, and entity changes into `/bp history undo`:

```bash
/bp run fill $pos1 $pos2 dirt replace stone
/bp run summon armor_stand ~ ~ ~ {ShowArms:1b}
/bp run kill @e[type=item,distance=..20]
```

---

## 3. World Management (`/bp world`)

```bash
/bp world relight                      # Recompute lighting across all loaded chunks
/bp world chunk info                   # Inspect current chunk coordinates & region file
/bp world chunk pregenerate 16         # Pregenerate chunks in selection or radius
/bp world chunk pregenerate status
/bp world chunk pregenerate stop
/bp world biome info
/bp world biome list 1
```

---

## 4. Rapid Navigation (`/bp navigate`)

| Command | Action |
|---|---|
| `/bp navigate jumpto` | Teleport atop aimed block (Compass left-click) |
| `/bp navigate through` | Pass through aimed wall (Compass right-click) |
| `/bp navigate ascend [levels]` / `descend [levels]` | Move up or down floors |
| `/bp navigate ceil [clearance]` | Ascend beneath the ceiling and place glass underfoot |
| `/bp navigate up <distance>` | Move upward and place a glass platform |
| `/bp navigate unstuck` | Escape to the nearest open space above |

---

## 5. Async Jobs & System Controls (`/bp system`)

```bash
# Control background edit jobs without freezing the server
/bp system job status
/bp system job list
/bp system job pause all
/bp system job resume all
/bp system job stop all                # Stop and keep blocks placed so far
/bp system job cancel all              # Stop and roll back placed blocks
/bp system job confirm                 # Confirm an edit exceeding the confirmation threshold

# Flight/walk speed (0.1x–10x), fast mode & output preferences
/bp system speed 3
/bp system speed reset
/bp system configuration fast on
/bp system configuration output.alias_expand always
/bp system configuration output.progress actionbar

# Utilities & diagnostics
/bp system calculate "sin(deg(30)) * 20"
/bp system searchitem deepslate 1
/bp system info
/bp system threads
/bp system reload
/bp system report
```

---

## Related Guides

- [Migration Guide](MIGRATION_GUIDE.md) — `we_compat` built-in preset & aliases
- [Server Admin Guide](SERVER_ADMIN_GUIDE.md)
