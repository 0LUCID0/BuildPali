# Brushes & Tools Guide (`tool`)

The `/bp tool` category turns any held item into a long-range brush, utility wand, or custom command trigger—with independent **primary (right-click)** and **secondary (left-click)** bindings, scroll-wheel actions, source masks, transforms, and axis symmetry.

---

## 1. Quick Start with Brushes

```bash
# Hold any item (e.g. blaze rod or arrow) and bind a brush
/bp tool brush sphere stone,andesite 5

# Right-click blocks or distant air (default range 256 blocks) to paint
# Or apply once at your crosshair via command:
/bp tool apply

# Inspect or remove bindings
/bp tool info
/bp tool list
/bp tool unbind
```

---

## 2. Core Brush Catalog (40+ Brushes)

### Shape & Painting Brushes

| Brush | Command | Use Case |
|---|---|---|
| Sphere / Cylinder / Circle | `/bp tool brush sphere <pattern> <r> [-h]`<br>`/bp tool brush cylinder <pattern> <r> <h>`<br>`/bp tool brush circle <pattern> <r>` | Blocking out organic forms, pillars, and rings |
| Paint / Surface / Recursive | `/bp tool brush paint <pattern> <r>`<br>`/bp tool brush surface <pattern> <r>`<br>`/bp tool brush recursive <pattern> <r>` | Repaint exposed surfaces or flood-paint connected blocks |
| Gradient / Texture / Layer | `/bp tool brush gradient <inner> <outer> <r>`<br>`/bp tool brush texture <flat> <steep> <r> <slope>`<br>`/bp tool brush layer <pattern> <r>` | Smooth falloff blends, cliff-vs-flat shading, and soil strata |
| Scatter / Snow | `/bp tool brush scatter <pattern> <r> [density] [cells=ground\|all] [edge=]`<br>`/bp tool brush snow <r>` | Flowers on the ground: `scatter poppy 5 0.3`. Weathering a wall or floor: `scatter stone 5 0.5 cells=all edge=5`. Snowfall |

### Sculpting & Terrain Brushes

| Brush | Command | Use Case |
|---|---|---|
| Raise / Lower / Pull | `/bp tool brush raise <r>` · `lower` · `pull` | Sculpt hills, valleys, and pull faces toward you |
| Smooth / Flatten / Cliff | `/bp tool brush smooth <r>` · `flatten <r> <d>` · `cliff <r> <d>` | Blend rough voxels, level plateaus, and carve sheer cliffs |
| Erode / Fill gaps / Morph | `/bp tool brush erode <r>` · `fillgaps` · `morph` | Natural weathering and cavity filling |
| Noise / Deform / Shatter / Gravity | `/bp tool brush noise <type> <r> <scale>`<br>`/bp tool brush deform <expr> <r>`<br>`/bp tool brush gravity <r>` | Procedural roughness, custom math sculpting, and falling blocks |
| Heightmap / Image / Stencil | `/bp tool brush heightmap <img > <r> <strength>`<br>`/bp tool brush image <file> <r>`<br>`/bp tool brush stencil <pattern> <img > <r>` | Stamp greyscale mountains, decals, or stenciled materials |

### Curves, Clipboard & Automation Brushes

| Brush | Command | Use Case |
|---|---|---|
| Line / Catenary / Spline | `/bp tool brush line <pattern>`<br>`/bp tool brush catenary <pattern> <slack> <r>`<br>`/bp tool brush spline <pattern> <size>`<br>`/bp tool brush surfacespline <pattern> <r> <tension>` | Bridges, hanging ropes, arched ribs, and terrain roads |
| Clipboard / Sweep / Scatter clipboard | `/bp tool brush clipboard`<br>`/bp tool brush sweep <count>`<br>`/bp tool brush scatterclipboard <r> <points> <spacing>` | Stamp copied builds, sweep along paths, or scatter forests |
| Feature / Structure / Item | `/bp tool brush feature <id> <r> <density>`<br>`/bp tool brush structure <id>`<br>`/bp tool brush item <item> <r> <density>` | Paint vanilla trees/features, structures, or bone-meal/hoe effects |
| Command / ScatterCommand | `/bp tool brush command <r> <cmds>`<br>`/bp tool brush scattercommand <r> <pts> <spacing> <cmds>` | Execute arbitrary commands on click or across scattered points |

---

## 3. Dual Bindings, Modifiers & Symmetry

Configure the brush currently held in your hand without retyping the brush command:

```bash
# Assign separate right-click (primary) and left-click (secondary) brushes
/bp tool primary sphere stone 5
/bp tool secondary smooth 6

# Adjust parameters on the fly
/bp tool size 8                        # Change radius
/bp tool mask !air&surface()           # Per-brush target mask
/bp tool source solid()                # Treat non-matching blocks as air
/bp tool range 512                     # Long-range raycast distance
/bp tool tracemask !water              # Stop raycast on matching blocks only
/bp tool target surface 0              # Aim mode (block / surface / point) & offset
/bp tool scroll size                   # Mouse wheel adjusts size/pattern/range
/bp tool seed 42                       # Deterministic brush seed (off to randomize)
/bp tool transform offset(0,2,0)       # Offset, spread, scale, or rotate output

# Mirror brush strokes across X/Y/Z axes (off to disable)
/bp tool symmetry x
/bp tool symmetry r6                   # Repeat in 6 slices around you (r2 to r64; xr6 mirrors each slice too)
/bp tool symmetry off

# Save and reload named brush presets
/bp custom brush save cliff_sculpt
/bp custom brush load cliff_sculpt
```

Blocks you specify for a brush or shape follow the same rules as `/bp clipboard flip`. X mirrors east-facing stairs to face west, and Z mirrors north-facing stairs to face south. Y turns bottom stairs and slabs into top ones. With several axes enabled, each image is mirrored across its axes before it turns with its slice. Blocks a pattern reads from the world stay as they are.

With slices, blocks that have a direction (stairs, logs, doors) turn with their place in every slice that is a whole number of quarter turns away: build a round tower in 4 slices and all its stairs face outwards. With 8 slices, straight stairs in the slices in between (45 degrees) become corner stairs that point along the diagonal, and corner stairs become straight ones. Whether it is an inner or an outer corner follows from the stairs beside it. A corner with no matching stair beside it goes back to straight when a block next to it changes later: the game does that. Standing signs, banners and heads have 16 directions and turn to the nearest one for every number of slices. All other blocks, and stairs at angles that are no multiple of 45 degrees (5 slices, 72 degrees), keep their direction after mirroring. The shape itself is not turned.

---

## 4. Utility Wands (`/bp tool bind`)

| Command | Tool |
|---|---|
| `/bp tool give selection` / `/bp tool bind selection` | Selection wand |
| `/bp tool bind navwand` | Compass navigation (jump / through) |
| `/bp tool bind replace <pattern>` | Click to replace individual blocks |
| `/bp tool bind flood <pattern> <radius>` | Flood-fill connected blocks |
| `/bp tool bind stacker <count> <mask>` | Extrude clicked blocks along face normal |
| `/bp tool bind longrangebuild <left> <right>` | Long-range break (left) and place (right) |
| `/bp tool bind superpickaxe single\|area\|recursive` | Instant block breaking |
| `/bp tool bind blockinfo` / `cycler` | Inspect or cycle block states |
| `/bp tool bind tree <type>` / `deletetree` | Stamp or remove trees on click |
| `/bp tool bind command <cmd>` | Run any command on right-click |

---

## Related Guides

- [Edit & Mask Guide](EDIT_GUIDE.md) — Pattern & mask expressions usable inside brushes
- [Near Guide](NEAR_GUIDE.md) — Run the same sculpting operations once without holding an item
- [Editor GUI Guide](EDITOR_GUI_GUIDE.md) — Configure brushes and symmetry visually
