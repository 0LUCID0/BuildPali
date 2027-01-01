# Integrated 3D Editor GUI Guide

BuildPali's integrated Dear ImGui Editor lets you sculpt, select, inspect, and transform worlds with 3D gizmos while staying 100% synchronized with the server-authoritative `/bp` command engine.

<figure class="bp-shot" markdown>
![BuildPali Editor GUI in action](../../assets/images/shot-editor-hero.png)
<figcaption>BuildPali Editor GUI — Left Tools Dock, 3D Viewport with Selection Box and 3-Axis Gizmo, Selection Bar, Right World &amp; Jobs Dock, and Status Bar</figcaption>
</figure>

---

## 1. Opening, Closing & Core Controls

| Action | Default Key | Notes |
|---|---|---|
| Toggle Editor GUI | ++rshift++ | Automatically switches to ++b++ when Axiom is installed. ++esc++ also closes |
| Open via command | `/bp system gui open` | Can optionally open a specific editor screen |
| Interactive tutorial | `/bp system gui tutorial` | Step-by-step guided tour inside the game |
| Command Palette | ++ctrl+p++ | Search tools, panels, actions, custom aliases, or execute `/bp` directly |
| Orbit / Apply Tool | Left drag / Right click | Switch control schemes or swap mouse buttons under Settings › Camera |
| Free Camera Move | ++w++ ++a++ ++s++ ++d++ · ++space++ · ++shift++ | Streams chunks around the editor camera automatically |
| Undo / Redo | ++ctrl+z++ / ++ctrl+y++ | Shares the exact same `/bp history` timeline as chat commands |
| Copy / Cut / Paste | ++ctrl+c++ / ++ctrl+x++ / ++ctrl+v++ | Shows a live ghost-block preview before committing |
| Rotate / Flip Clipboard | ++ctrl+r++ / ++ctrl+f++ | All shortcuts are customizable across six categories |

!!! note "Permissions & Game Mode"
    Multiplayer servers check `buildpali.editor` (default OP level 2) and require Creative or Spectator mode. Restricted buttons display a lock icon automatically.

---

## 2. The Five-Zone Workspace Architecture

Every action belongs to one clear home so controls never duplicate across panels.

<figure class="bp-shot" markdown>
![BuildPali Editor 5-zone layout diagram](../../assets/images/en/gui-5zone-map.svg)
<figcaption>1 Top Bar · 2 Left Dock · 3 Viewport &amp; Selection Bar · 4 Right Dock · 5 Status Bar — all panels support docking, 3-way splits, tabs, and floating windows</figcaption>
</figure>

| Zone | Core Question | Contents |
|---|---|---|
| **1. Top Bar** | Where do I go? | Dock toggles, Main Menu, Undo/Redo, Command Palette (++ctrl+p++), Saved Views, Pattern Editor, Help, Settings |
| **2. Left Dock** | What tool & material next? | Active Material (`$pattern` presets), Tool Selector, Tool Options (3 core + Advanced fold), Symmetry, Global Mask, Entity Transform inputs |
| **3. Viewport & Selection Bar** | Where in the world? | Direct 3D manipulation (box drag, gizmos, brushes) plus the Selection Bar (Fill, Clear, Replace, Hollow, Walls, Cut, Copy, Paste) |
| **4. Right Dock** | What exists & what's running? | Read/manage panels: History, Clipboard, Blueprint Browser, Objects, Entities, NBT, Active Jobs, World, Macros, Annotations |
| **5. Bottom Status Bar** | What is my current state? | Left: active tool path & last `/bp` command (click to copy). Center: mouse hints. Right: interactive Symmetry, Mask, Jobs, Material, Coordinates, FPS, Alerts widgets |

!!! tip "Interactive Status Bar Widgets"
    Click any widget on the right side of the Status Bar to open its quick control (Symmetry popup, Mask builder, Jobs monitor, Pattern window, or Recent Alerts). Right-click the bar to customize visible widgets.

---

## 3. Progressive Disclosure: Core vs. Advanced

New builders see a clean interface without wall-to-wall sliders:

- **3 Core Options per Tool**: Every tool shows only its Mode, Size, and primary parameter by default.
- **Per-Panel Advanced Fold**: Expand **Advanced** for expressions, noise tuning, or mask grammar—each panel remembers its expanded state.
- **Always Show All**: Toggle in Settings to unlock every advanced option and expert panel immediately.
- **Visual Mask Chips**: By default, masks use clickable block chips (`Include / Exclude`). Switch to the Advanced field to type full mask expressions like `!air&surface()`.

---

## 4. Toolsets & CLI Parity

| Left Dock Tool | Capabilities | Matching `/bp` Category |
|---|---|---|
| **Select** | Box, Sphere, Cylinder, Ellipsoid, Chunk, Magic Wand, Lasso, Ruler, Boolean ops, Refine | `/bp selection` |
| **Shape** | Sphere, Cylinder, Cone, Pyramid, Torus, Dome, Circle, Ellipsoid, Cuboid | `/bp generate` |
| **Line & Path** | Straight line, Catenary, Gradient, Sweep, Spline Curves & Surfaces | `/bp edit line`, `/bp generate path`, `/bp tool brush` |
| **Sculpt** | Smooth, Raise, Lower, Flatten, Erode, Inflate, Pinch, Rock | `/bp near sculpt`, `/bp tool brush` |
| **Terrain** | Noise, Heightmap, Surface, Snow, Image, Vanilla Terrain | `/bp generate`, `/bp edit` |
| **Paint & Scatter** | Surface paint, Replace, Scatter, Splatter | `/bp tool brush paint`, `/bp edit scatter` |
| **Biome & Dress** | Biome painting, Flora, Crops, Terrain dressing | `/bp near biome`, `/bp near dress` |
| **Text & Maze** | 3D Block Text, Single/Multi-level & Circular Mazes (live preview) | `/bp generate text`, `/bp edit maze` |
| **Features & Structures** | Stamp or paint vanilla features and structures | `/bp generate feature`, `/bp generate structure` |
| **Entities & Objects** | Display entities, Armor Stands, World Object scanning & transforms | `/bp entity`, `/bp object` |

---

## 5. 3D Gizmos & Physics-Accurate Ghost Previews

<div class="grid cards" markdown>

-   :material-axis-arrow:{ .lg .middle } **Axis Move Gizmo**

    ---

    Drag Red (X), Green (Y), or Blue (Z) handles to translate cleanly along a single axis.

-   :material-rotate-3d-variant:{ .lg .middle } **Center-Pivot Rotation**

    ---

    Rotates around object center with active-axis highlighting and angle snapping.

-   :material-resize:{ .lg .middle } **Directional Scale & 8-Corner AABB**

    ---

    Resize per direction or from all 8 bounding-box corners with one-sided and incremental controls.

-   :material-cube-transparent:{ .lg .middle } **Live Ghost Preview**

    ---

    Preview paste, shape, maze, and transform outcomes at their exact final world coordinates before committing.

</div>

---

## 6. Productivity Extras

### Command Palette (++ctrl+p++)

Open the Command Palette from the Top Bar search box or by pressing ++ctrl+p++. Search any tool, panel, operation, or custom alias, or start typing `/` to run any `/bp` command on the spot.

<figure class="bp-shot" markdown>
![BuildPali Editor Command Palette opened with Ctrl+P](../../assets/images/shot-editor-palette.png)
<figcaption>Command Palette (Ctrl+P) — search tools, panels, filters, and aliases or execute canonical <code>/bp</code> commands directly</figcaption>
</figure>

- **Slice View**: Cut away X/Y/Z cross-sections visually to edit building interiors without breaking roofs or walls.
- **Saved Views**: Bookmark camera angles in the Top Bar and jump back with one click.
- **Themes & Scale**: Choose between `dark`, `cyber`, `minimal`, and `light` themes plus custom UI scale.
- **Preset Packs (`$name`)**: Patterns, deform expressions, and armor stand poses saved in the GUI export to `config/buildpali/presets/` JSON packs and are callable from chat via `$name`.

---

## 7. Troubleshooting

??? warning "Pressing `Right Shift` does not open the Editor GUI"
    1. **Game mode**: BuildPali tools require Creative or Spectator mode by default (`buildpali.survival` is required for Survival).
    2. **Axiom installed alongside BuildPali**: BuildPali automatically rebinds the editor toggle to `B` so it does not conflict with Axiom's `Right Shift`.
    3. **Multiplayer permission**: Verify you have `buildpali.editor` (default OP level 2).

??? warning "Where are the mask expression field and advanced sliders?"
    Basic view intentionally shows only 3 core options per tool. Click **Advanced** under a tool's options—or enable **Always Show All** in Settings—to reveal every parameter and mask expression input.

??? warning "I accidentally closed or moved a dock panel"
    Use the dock collapse toggles at both ends of the Top Bar, the Main Menu panel list, or press ++ctrl+p++ and type the panel name to reopen it immediately.

---

## Related Guides

- [Installation & 5-Minute Quickstart](GETTING_STARTED.md)
- [Coming from WorldEdit & Axiom](MIGRATION_GUIDE.md)
- [Object & Entity Guide](OBJECT_AND_ENTITY_GUIDE.md)
- [Automation & World Guide](AUTOMATION_AND_WORLD_GUIDE.md)
