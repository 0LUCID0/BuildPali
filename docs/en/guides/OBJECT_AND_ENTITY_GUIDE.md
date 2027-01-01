# World Objects & Entities Guide (`object` · `entity`)

BuildPali goes beyond raw cuboid editing with two specialized categories: **`/bp object`** for separating trees and buildings from terrain for non-destructive transforms, and **`/bp entity`** for precise block/item/text display and armor stand control.

<figure class="bp-shot" markdown>
![Non-destructive tilted quartz cylinder object, gold and diamond block displays, and posed armor stands](../../assets/images/shot-object-entity.png)
<figcaption>In-game result — non-destructive tilted quartz cylinder (<code>object=true</code>), scaled/rotated block displays, and posed armor stands</figcaption>
</figure>

---

## 1. World Objectification (`/bp object`)

Moving a single tree in a dense forest or rotating a house by 22.5° normally rips holes into the ground or corrupts blocks over repeated rotations. `/bp object` **automatically separates terrain from trees, buildings, and props** and keeps their original voxel state intact while you move, rotate, or scale them.

<figure class="bp-shot" markdown>
![World objectification non-destructive workflow](../../assets/images/en/object-entity-flow.svg)
<figcaption>Scan region → pick an object or species group → rotate, scale, or swap species non-destructively → reset, bake, or save as .bpobj</figcaption>
</figure>

### 1.1 Scanning & Selecting Objects

| Command | Purpose | Example |
|---|---|---|
| `/bp object scan [radius]` | Scan active selection (or 15-block radius) and separate trees/structures from terrain | `/bp object scan 24` |
| `/bp object list` | List detected objects with IDs, categories, and sizes | `/bp object list` |
| `/bp object target` | Select the object under your crosshair | `/bp object target` |
| `/bp object use <id\|type>` | Select by ID or group (e.g. `tree kind=oak`) | `/bp object use tree kind=oak` |
| `/bp object next` / `prev` | Cycle through scanned objects | `/bp object next` |
| `/bp object info` / `analyze` | Inspect dimensions, block counts, and connectivity | `/bp object info` |
| `/bp object clear` | Deselect current object | `/bp object clear` |

### 1.2 Non-Destructive Transforms & Bulk Actions

```bash
# Move relative (-c or copy=true duplicates instead of moving)
/bp object move 10 0 -5
/bp object move 8 0 0 -c

# Arbitrary-angle rotation (axis x|y|z, default y; optional mode=shear|smooth)
/bp object rotate 22.5 y
/bp object rotate 15 x mode=smooth

# Scale (0.25x to 4x; optional per-axis x y z)
/bp object scale 1.5
/bp object scale 1.2 1.8 1.2

# Flip, clone, repeat pattern, replace blocks, or swap tree species
/bp object flip me
/bp object clone 6 0 0
/bp object repeat 4
/bp object replace oak_planks spruce_planks
/bp object species birch

# Filter scanned objects by category (ground always remains intact)
/bp object delete tree               # Remove natural trees only
/bp object delete tree made=all      # Remove natural and player-built trees
/bp object keep tree                 # Keep trees & terrain; clear buildings/props

# Restore original blocks, bake transform permanently, or archive to .bpobj
/bp object reset
/bp object bake
/bp schematic save giant_oak from=object
```

---

## 2. Entities: Displays & Armor Stands (`/bp entity`)

Build detailed props, signage, tilted trim, and posed figures without writing raw SNBT. Every `/bp entity` action is undoable in one `/bp history undo`.

=== "Commands (/bp)"

    ```bash
    # Place block, item, text displays, and posed armor stands
    /bp entity place block oak_stairs[facing=east] scale=0.5 yaw=45
    /bp entity place block stone scale=pick(0.5,1,2) yaw=pick(0..359) seed=7
    /bp entity place item diamond_sword yaw=45
    /bp entity place text "Royal Library" "Reading Room" alignment=center
    /bp entity place armorstand arms=true head=0,30,0

    # List nearby entities (clickable rows pre-fill edit commands)
    /bp entity list 16

    # Fractional move, group center rotation, scaling, cloning, editing
    /bp entity move @e[type=block_display,distance=..5] 0 0.25 0
    /bp entity rotate @e[type=block_display,distance=..5] 22.5 y
    /bp entity scale @e[type=block_display,limit=1,sort=nearest] 1.5
    /bp entity clone @e[type=armor_stand,limit=1,sort=nearest] 2 0 0
    /bp entity set block @e[type=block_display,limit=1,sort=nearest] spruce_stairs[facing=east]
    /bp entity set item @e[type=item_display,limit=1,sort=nearest] golden_sword
    /bp entity set text @e[type=text_display,limit=1,sort=nearest] "Updated Sign"
    /bp entity edit @e[type=text_display,limit=1,sort=nearest] background=none brightness=15
    /bp entity reset @e[type=block_display,limit=1,sort=nearest]
    /bp entity delete @e[type=text_display,distance=..5]
    ```

=== "Editor GUI"

    - **Left Entity Panel**: Absolute & relative translate/rotate/scale controls, display properties, armor stand joint sliders, and saved pose presets.
    - **Right Object/Entity Panel**: Browse nearby displays and scanned objects with multi-select.
    - **3D Gizmos**: Center-pivot rotation axis highlighting, directional & 8-corner AABB scaling, one-sided and incremental adjustments, and visibility helpers for tiny block displays.

Target selectors (`@e[...]`) or UUIDs safely filter to displays, armor stands, and markers—mobs and players are never affected.

---

## Related Guides

- [Editor GUI Guide](EDITOR_GUI_GUIDE.md)
- [Generate Guide](GENERATE_GUIDE.md) — Create non-destructive primitive objects with `object=true`
- [Schematic & History Guide](SCHEMATIC_AND_HISTORY_GUIDE.md)
