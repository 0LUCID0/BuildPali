# World Objects & Entities Guide (`object` · `entity`)

BuildPali goes beyond raw box selection with two dedicated categories: **`/bp object`** for separating trees, buildings, and props off terrain for non-destructive transforms, and **`/bp entity`** for precise block/item/text display and armor stand control.

<figure class="bp-shot" markdown>
![Non-destructive tilted quartz cylinder object, gold and diamond block displays, floating sword item display, text display, and posed armor stands](../../assets/images/shot-object-entity.png)
<figcaption>In-game result — non-destructive tilted quartz cylinder (<code>object=true</code>), scaled/rotated block &amp; item displays, floating text display, and posed armor stands</figcaption>
</figure>

---

## 1. World Objectification (`/bp object`)

In traditional editors, moving a single tree out of a forest or rotating a building by 22.5° rips holes into the ground and degrades block geometry with every rotation. `/bp object` solves both problems:

1. **Automatic Ground Separation & Tree Splitting**: `/bp object scan` strips away terrain automatically and traces trunks and canopies so even interlocking forest trees separate cleanly—moving or deleting a tree never leaves a crater in the ground.
2. **Non-Destructive Original Preservation**: Every object remembers its original scanned voxels. Rotating or scaling repeatedly always recomputes from the original blocks, and `/bp object reset` restores the exact starting state anytime.

<figure class="bp-shot" markdown>
![World objectification non-destructive workflow](../../assets/images/en/object-entity-flow.svg)
<figcaption>Auto-scan (terrain excluded) → pick by crosshair or species group → rotate/scale/re-species non-destructively → reset, bake, or save as .bpobj</figcaption>
</figure>

### 1.1 Scanning & Selection Commands

| Command | Arguments | Behavior |
|---|---|---|
| `/bp object scan` | `[radius] [at=x,y,z]` | Scan active selection (or 15-block radius) and separate trees/structures from ground |
| `/bp object list` | — | List detected object IDs, types, and dimensions |
| `/bp object target` | — | Select the object directly under your crosshair |
| `/bp object use` | `<id\|type> [kind=<subkind>]` | Pick one object by ID or select all matching objects (e.g. `tree kind=oak`) |
| `/bp object next` / `prev` | — | Cycle forward or backward through scanned objects |
| `/bp object info` / `analyze` | — | Inspect bounding box, voxel count, and structural connectivity |
| `/bp object clear` | — | Clear active object selection |

### 1.2 Non-Destructive Transforms & Bulk Management

```bash
# Relative move (-c or copy=true duplicates while keeping original)
/bp object move 10 0 -5
/bp object move 8 0 0 -c

# Arbitrary-angle rotation (-360..360°; axis x|y|z default y; mode=shear|smooth)
/bp object rotate 22.5 y                # 3-pass shear rotation preserves volume cleanly
/bp object rotate 15 x mode=smooth     # Smooth interpolated rotation

# Scale (0.25x..4x; uniform or per-axis x y z)
/bp object scale 1.5
/bp object scale 1.2 1.8 1.2

# Flip, clone, repeat pattern (1..100x), replace blocks, or swap tree species
/bp object flip me
/bp object clone 6 0 0
/bp object repeat 4
/bp object replace oak_planks spruce_planks
/bp object species cherry

# Bulk filter scanned objects (terrain stays untouched)
/bp object delete tree                  # Delete natural trees only
/bp object delete tree made=all         # Delete natural and player-built trees
/bp object keep tree                    # Keep trees & terrain; remove buildings/props

# Restore original, permanently bake transform, or save as .bpobj
/bp object reset
/bp object bake
/bp schematic save giant_cherry from=object
```

---

## 2. Entities: Displays & Armor Stands (`/bp entity`)

Place and transform **block displays, item displays, text displays, and posed armor stands** with zero raw SNBT. Every command records as one undoable `/bp history undo` step.

### 2.1 Placement Commands (`/bp entity place`)

| Command | Key Options | Example |
|---|---|---|
| `/bp entity place block <block>` | `at=`, `scale=`, `yaw=`, `billboard=`, `brightness=`, `seed=` | `/bp entity place block oak_stairs[facing=east] scale=0.5 yaw=45` |
| `/bp entity place item <item>` | `at=`, `scale=`, `yaw=`, `billboard=`, `brightness=` | `/bp entity place item diamond_sword scale=1.6 yaw=25` |
| `/bp entity place text "<1>" ...` | Up to 4 lines, `alignment=`, `background=`, `brightness=`, `shadow=`, `see_through=` | `/bp entity place text "Royal Library" "Reading Room" alignment=center` |
| `/bp entity place armorstand` | `at=`, `arms=true`, `head=x,y,z`, `body=`, `left_arm=`, `right_arm=`, `left_leg=`, `right_leg=` | `/bp entity place armorstand arms=true head=0,30,0` |

Choose scale and yaw with `pick()`. Reuse the same position and seed to repeat the result.

```text
/bp entity place block stone scale=pick(0.5,1,2) yaw=pick(0..359) seed=7
```

### 2.2 Inspection, Fractional Move, Group Rotation & Editing

Target selectors (`@e[...]`) or UUIDs safely filter to displays, armor stands, and markers—living mobs and players are always skipped.

<div class="bp-symmetry bp-symmetry--panel" markdown>
<div class="bp-sym-col" markdown>
<span class="bp-sym-badge bp-sym-badge--cli">:material-console: CLI · Commands (/bp)</span>

```bash
/bp entity list 16
/bp entity move @e[type=block_display,distance=..5] 0 0.25 0
/bp entity rotate @e[type=block_display,distance=..5] 22.5 y    # Rotates group around shared center
/bp entity scale @e[type=block_display,limit=1,sort=nearest] 1.5
/bp entity clone @e[type=armor_stand,limit=1,sort=nearest] 2 0 0
/bp entity set block @e[type=block_display,limit=1,sort=nearest] spruce_stairs[facing=east]
/bp entity set item @e[type=item_display,limit=1,sort=nearest] golden_sword
/bp entity set text @e[type=text_display,limit=1,sort=nearest] "Updated Sign"
/bp entity edit @e[type=text_display,limit=1,sort=nearest] background=none brightness=15
/bp entity reset @e[type=block_display,limit=1,sort=nearest]
/bp entity delete @e[type=text_display,distance=..5]
/bp near remove entity item 40
```
</div>
<div class="bp-sym-col" markdown>
<span class="bp-sym-badge bp-sym-badge--gui">:material-monitor-dashboard: GUI · Entities Workspace (All Parameters)</span>

<div class="bp-panel-pair" markdown>
<div class="bp-panel-dock" markdown>
<div class="bp-panel-dock-bar"><span>Entities · Full Panel</span><span>Scroll ↕</span></div>
<div class="bp-panel-scroll" markdown>
![Entities workspace full-height scrollable parameter panel](../../assets/images/panel-entity-full.png#only-dark)
![Entities workspace full-height scrollable parameter panel](../../assets/images/panel-entity-full-light.png#only-light)
</div>
</div>
<div markdown>
![BuildPali Editor Left Entities workspace with 3D rotation gizmo and Right Dock inspector](../../assets/images/shot-entity-gizmo.png#only-dark)
![BuildPali Editor Left Entities workspace with 3D rotation gizmo and Right Dock inspector](../../assets/images/shot-entity-gizmo-light.png#only-light)

- **Scrollable Left Entities Panel**: 4 spawn types, Duplicate/Delete/Copy `/summon`, Position/Turn/Relative, all 5 toggles (`Show Arms`–`Disable Gravity`), all 6 joint XYZ sliders (`Head`–`Right Leg`), saved pose slots, `Edit NBT`, nearby entity list, and `Clear Dropped Items`.
- **3D Gizmos & Right Inspector**: Center-pivot axis highlighting plus live read-only inspection.
- **The gizmo's axes**: One entity moves and turns along its own axes; **Transform space** in the panel switches to the world's. An armor stand follows only the way its body faces, and a size always changes along the entity's own axes. Several entities use the world's axes about their common middle. A block selection always uses the world's axes.
</div>
</div>
</div>
</div>

---

## 3. Building examples

### Change oaks to cherry trees

Scan nearby trees, select oaks and change their species while keeping their shapes.

```text
/bp object scan 32
/bp object use tree kind=oak
/bp object species cherry
```

### Turn a small display sign

Place a backing and lettering. Rotate each display group 15° around Y. Keep unrelated displays outside the four-block selectors.

```text
/bp entity place block dark_oak_planks scale=2.5,0.7,0.15
/bp entity place text "Workshop" "Open at 9 AM" alignment=center brightness=15
/bp entity rotate @e[type=block_display,distance=..4] 15 y
/bp entity rotate @e[type=text_display,distance=..4] 15 y
```

## 4. Troubleshooting

??? warning "`/bp object reset` did not revert to the original scan"
    Running `/bp object bake` commits the current transformed blocks as the new baseline and discards the previous original. Use `/bp history undo` instead to step back.

??? warning "Tiny block displays (`scale=0.2`) are hard to click in the 3D viewport"
    Select them from the Right Dock **Entity** list, then fine-tune their position, rotation, and scale with the Left Dock **relative increment** controls.

??? warning "`/bp entity` is rejected from command blocks or non-player `/execute`"
    Entity editing requires a player execution context. For datapacks or command blocks, use `/bp edit` or `/bp generate`.

---

## Related Guides

- [Integrated 3D Editor GUI Guide](EDITOR_GUI_GUIDE.md)
- [Generation Guide](GENERATE_GUIDE.md) — Create non-destructive primitive objects with `object=true`
- [Schematics & History Guide](SCHEMATIC_AND_HISTORY_GUIDE.md)
