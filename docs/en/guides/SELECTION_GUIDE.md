# Region Selection & Physics Check Guide (`selection`)

The `/bp selection` category defines the 3D region targeted by `/bp edit`, `/bp clipboard`, and `/bp history snapshot`. BuildPali supports cuboids, spheres, cylinders, ellipsoids, 2D/3D lassos, connected magic-wand selections, boolean combinations, named region saves, and build physics checks.

---

## 1. Selection Wand & Basic Corners

=== "Commands (/bp)"

    ```bash
    # Get the selection wand (wooden axe)
    /bp tool give selection

    # Or set corners directly (current position, aim, or coordinates)
    /bp selection pos1
    /bp selection pos2 aim
    /bp selection pos1 100 64 200
    /bp selection pos2 120 80 220

    # Inspect or clear
    /bp selection info
    /bp selection clear
    ```

=== "Wand Controls"

    | Input | Action |
    |---|---|
    | **Left Click** | Set `pos1` |
    | **Right Click** | Set `pos2` |
    | **Shift + Left/Right Click (air)** | Set `pos1` / `pos2` at targeted distant block (default 256 blocks, adjust via `/bp tool range`) |

Toggle wand clicks without unbinding using `/bp selection wand off` and `/bp selection wand on`, or switch wand shape mode with `/bp selection wand mode sphere`.

### CLI ↔ GUI Symmetry: Select Tool (`Box` · `v More` All Parameters)

<div class="bp-symmetry bp-symmetry--panel" markdown>
<div class="bp-sym-col" markdown>
<span class="bp-sym-badge bp-sym-badge--cli">:material-console: CLI · Commands (/bp)</span>

```bash
# Switch drag shape, set corners, clear selection
/bp selection wand mode sphere
/bp selection pos1 100 64 200
/bp selection pos2 ~20 ~18 ~20
/bp selection clear

# Act on the selection or save as a named region
/bp edit set stone_bricks
/bp edit walls oak_planks
/bp selection region save courtyard
```

| GUI Widget (`Select · v More`) | Matching `/bp` Command |
|---|---|
| `Box` / `Drag shape` | `/bp selection pos1` · `pos2` · `/bp selection wand mode` |
| `With the selection` | `/bp edit set` · `walls` · `replace` · `hollow` |
| `Deselect` | `/bp selection clear` |
| `Combine with the saved region` | `/bp selection region save` & boolean ops |
| `100% Material` | `<pattern>` argument on edit commands |
</div>
<div class="bp-sym-col" markdown>
<span class="bp-sym-badge bp-sym-badge--gui">:material-monitor-dashboard: GUI · Select Tool (All Parameters)</span>

<div class="bp-panel-pair" markdown>
<div class="bp-panel-dock" markdown>
<div class="bp-panel-dock-bar"><span>Select · v More</span><span>Scroll ↕</span></div>
<div class="bp-panel-scroll" markdown>
![Select tool full-height scrollable parameter panel](../../assets/images/panel-select-full.png#only-dark)
![Select tool full-height scrollable parameter panel](../../assets/images/panel-select-full-light.png#only-light)
</div>
</div>
<div markdown>
![BuildPali Editor Left Dock Select (Box) tool with live 3D selection box](../../assets/images/shot-select-tool.png#only-dark)
![BuildPali Editor Left Dock Select (Box) tool with live 3D selection box](../../assets/images/shot-select-tool-light.png#only-light)

Scroll the docked `Select (Box)` panel to inspect every `v More` option: post-selection action, drag shape, deselect, saved-region boolean combine, and material slot.
</div>
</div>
</div>
</div>

---

## 2. Selection Shapes & Smart Selectors

| Command | Description | Example |
|---|---|---|
| `/bp selection sphere <radius>` | Spherical selection around you or `at=x,y,z` | `/bp selection sphere 12 at=aim` |
| `/bp selection cylinder <radius> <height>` | Cylindrical selection | `/bp selection cylinder 8 20` |
| `/bp selection ellipsoid <rx> <ry> <rz>` | Ellipsoidal selection | `/bp selection ellipsoid 12 6 8` |
| `/bp selection chunk` | Select the current chunk | `/bp selection chunk` |
| `/bp selection connected [limit]` | Magic-wand flood selection of connected matching blocks | `/bp selection connected 4096` |
| `/bp selection face [limit]` | Select connected matching blocks on the aimed face | `/bp selection face 1024` |
| `/bp selection lasso add` / `finish <minY> <maxY>` | 2D polygon lasso extruded between two heights | `/bp selection lasso finish 60 80` |
| `/bp selection lasso3d add` / `finish` | Freeform 3D polygon selection | `/bp selection lasso3d finish` |

---

## 3. Adjusting, Refining & Boolean Operations

### Expand, Contract, Shift & Trim

```bash
/bp selection expand 10 up            # Expand 10 blocks upward
/bp selection expand max vertical     # Expand from world bottom to world top
/bp selection contract 3 north        # Shrink from the north face
/bp selection shift 5 east            # Move the selection box without moving blocks
/bp selection outset 4                # Expand all faces outward
/bp selection inset 2                 # Shrink all faces inward
/bp selection trim !air               # Shrink box tightly around matching blocks
```

### Shape Refinement (`/bp selection refine`)

Modify only the selection shape—world blocks stay untouched:

```bash
/bp selection refine grow 2           # Dilate selection outward (1–8 blocks)
/bp selection refine shrink 2         # Erode selection inward (1–8 blocks)
/bp selection refine smooth 2 0.5     # Smooth jagged selection edges
/bp selection refine distort 8 2      # Organic noise distortion
/bp selection refine convex           # Fill concavities into a convex hull
/bp selection refine box              # Convert back to its bounding cuboid
```

### Saved Regions & Boolean Logic

Save named selections (persisted across reconnects) and combine them with boolean set operations:

```bash
/bp selection region save courtyard
/bp selection region list
/bp selection region delete courtyard

# Combine active selection with a saved region
/bp selection union
/bp selection intersect
/bp selection subtract
```

---

## 4. Inspection & Build Physics Checks

Inspect block counts, distributions, and structural physics without modifying a single block:

```bash
# Block counts and detailed distribution (-d includes block states, -c inspects clipboard)
/bp selection count stone_bricks
/bp selection distribution -d
/bp selection chunks

# Read-only build physics diagnostics
/bp selection check walk              # Walkable / jumpable / blocked top-surface step ratio
/bp selection check water level=70    # Check whether a basin holds water up to Y=70 (reports leak coordinates)
/bp selection check gravity           # Find unsupported sand, gravel, or concrete powder
```

---

## Related Guides

- [Edit & Mask Guide](EDIT_GUIDE.md) — Fill, replace, sculpt, and light your selection
- [Clipboard Guide](CLIPBOARD_GUIDE.md) — Copy, cut, rotate, and paste selections
- [Editor GUI Guide](EDITOR_GUI_GUIDE.md) — Drag selection boxes and use Magic/Lasso tools visually
