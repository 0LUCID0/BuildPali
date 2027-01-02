---
title: BuildPali documentation
hide:
  - navigation
  - toc
---

<div class="bp-hero" markdown>

<p class="bp-hero-meta"><span class="bp-hero-meta-dot" aria-hidden="true"></span>Fabric Minecraft Building · Sculpting · Objects · AI Engine</p>

# BuildPali

<p class="bp-hero-lead">
Replace hundreds of scattered shorthand commands with one grammar: <code>/bp &lt;category&gt; &lt;action&gt;</code>.
Every button, 3D gizmo drag, and brush stroke in the <kbd>Right Shift</kbd> Editor GUI runs the exact same server-authoritative command.
</p>

<div class="bp-hero-actions" markdown>
[5-Minute Quickstart](guides/GETTING_STARTED.md){ .md-button .md-button--primary }
[Explore Editor GUI](guides/EDITOR_GUI_GUIDE.md){ .md-button }
<span class="bp-hero-links" markdown>[Command Reference](reference/COMMANDS.md) · [GitHub](https://github.com/0LUCID0/BuildPali)</span>
</div>

<div class="bp-commands"></div>

<figure class="bp-shot" markdown>
![BuildPali Editor GUI — left tools workspace, 3D viewport with selection box and gizmo, right world dock, and bottom status bar](../assets/images/shot-editor-hero.png#only-dark)
![BuildPali Editor GUI — left tools workspace, 3D viewport with selection box and gizmo, right world dock, and bottom status bar](../assets/images/shot-editor-hero-light.png#only-light)
<figcaption>BuildPali's integrated in-game 3D Editor GUI — click to inspect at full resolution</figcaption>
</figure>

</div>

<div class="bp-stats">
  <div class="bp-stat"><strong>18</strong><span>Organized command categories</span></div>
  <div class="bp-stat"><strong>1:1</strong><span>CLI ↔ GUI mirror symmetry</span></div>
  <div class="bp-stat"><strong>40+</strong><span>Brushes, wands &amp; sculpt tools</span></div>
  <div class="bp-stat"><strong>5</strong><span>Formats (.nbt · .schem · .litematic · .schematic · .bpobj)</span></div>
</div>

---

## Commands & Editor GUI: Exact 1:1 Symmetry

WorldEdit is built around commands, with a small on-screen part that shows the selection (CUI); Axiom is built around a visual editor. BuildPali mirrors **every command (`/bp`) and every Editor GUI panel (`Right Shift`) 1:1 on a single server-authoritative engine**:

- Every button, gizmo drag, and tool click displays its canonical `/bp` command in the bottom status bar—click once to copy it into aliases, macros, or `for=` loops.
- Every `$variable`, alias, and preset pack created via CLI appears live in the **Pattern Editor** and **`Ctrl+P` Command Palette**.

<figure class="bp-shot" markdown>
![1:1 symmetry diagram between CLI commands and Editor GUI](../assets/images/en/cli-gui-symmetry.svg)
<figcaption>Click to zoom — CLI commands (left) and Editor GUI panels (right) share the exact same permissions, $presets, masks, async queue, and branching history</figcaption>
</figure>

### Interactive CLI ↔ GUI 1:1 Mirror (Animated Left Dock)

Fold/unfold the Left Dock (`«` / `»`), switch tools (`Maze`, `Sculpt`, `Select`, `Entities`), expand `▸ More`, and drag sliders to watch the exact canonical `/bp` command assemble in real time.

<div class="bp-playground" data-lang="en" data-default-tool="maze"></div>

### Live CLI ↔ GUI Mirror Examples

<div class="bp-symmetry" markdown>
<div class="bp-sym-col" markdown>
<span class="bp-sym-badge bp-sym-badge--cli">:material-console: CLI · Command</span>

**Weighted Patterns & `$Variable` Presets**

```bash
# Save a reusable weighted pattern as $wall
/bp custom arguments add wall weight(3,stone_bricks),mossy_stone_bricks,cracked_stone_bricks

# Call $wall from any command
/bp edit walls $wall seed=42
```

[Pattern Grammar Reference →](reference/PATTERNS_REFERENCE.md)
</div>
<div class="bp-sym-col" markdown>
<span class="bp-sym-badge bp-sym-badge--gui">:material-monitor-dashboard: GUI · Pattern Editor</span>

**Click the Top Bar Palette Icon or Material Bar**

<div class="bp-sym-scroll" markdown>
![BuildPali Pattern Editor window](../assets/images/shot-editor-pattern-panel.png#only-dark)
![BuildPali Pattern Editor window](../assets/images/shot-editor-pattern-panel-light.png#only-light)
</div>

Filter by category, shape, or color swatch, store slots 1–6, and click `Save $` to sync immediately with chat `$variables` (click image to zoom).
</div>
</div>

<div class="bp-symmetry bp-symmetry--panel" markdown>
<div class="bp-sym-col" markdown>
<span class="bp-sym-badge bp-sym-badge--cli">:material-console: CLI · Command</span>

**Deterministic Maze Generation (1:1 Parameters)**

```bash
# 25×25 circular maze · corridor 3 · wall 1 · height 4 · loops 0.15 · locked seed
/bp generate maze stone_bricks,mossy_stone_bricks 25 25 3 1 shape=circle height=4 width=2 loops=0.15 levels=1 up=0.02 entrances=n,s goal=gold_block path=red_carpet seed=42
```

| GUI Panel Control (`v More` Full) | Matching `/bp` Parameter |
|---|---|
| `Square / Round / Half / Quarter` | `shape=` |
| `Size (W x D)` · `Levels` | `<width> <depth>` · `levels=` |
| `Corridor Width` · `Wall thickness` · `Wall height` | `<corridor>` · `<wall>` · `height=` |
| `Doorway width` · `Loops` · `Upward from below` | `width=` · `loops=` · `up=` |
| `New seed` · `Symmetry` · `Material` | `seed=` · `/bp tool symmetry` · `<pattern>` |

[Generation Guide (`generate`) →](guides/GENERATE_GUIDE.md)
</div>
<div class="bp-sym-col" markdown>
<span class="bp-sym-badge bp-sym-badge--gui">:material-monitor-dashboard: GUI · Maze Tool (All Parameters)</span>

<div class="bp-panel-pair" markdown>
<div class="bp-panel-dock" markdown>
<div class="bp-panel-dock-bar"><span>Maze · v More Full</span><span>Scroll ↕</span></div>
<div class="bp-panel-scroll" markdown>
![Maze tool full-height scrollable parameter panel](../assets/images/panel-maze-full.png#only-dark)
![Maze tool full-height scrollable parameter panel](../assets/images/panel-maze-full-light.png#only-light)
</div>
</div>
<div markdown>
![BuildPali Maze tool options and circular maze](../assets/images/shot-maze-tool.png#only-dark)
![BuildPali Maze tool options and circular maze](../assets/images/shot-maze-tool-light.png#only-light)

Scroll the docked panel vertically to inspect **every single `v More` maze parameter**, or click either image to zoom full-resolution.
</div>
</div>
</div>
</div>

<div class="bp-symmetry bp-symmetry--panel" markdown>
<div class="bp-sym-col" markdown>
<span class="bp-sym-badge bp-sym-badge--cli">:material-console: CLI · Command</span>

**Displays & Armor Stands (1:1 Parameters)**

```bash
# Place block/item/text displays and posed armor stands
/bp entity place block gold_block scale=1.5 yaw=35
/bp entity place armorstand arms=true head=0,-25,0 left_arm=-10,0,-10 right_arm=-15,0,10 left_leg=-1,0,-1 right_leg=1,0,1

# Fractional move, center-pivot rotate, nearby list & dropped-item cleanup
/bp entity move @e[type=armor_stand,distance=..5] 0 0.25 0
/bp entity rotate @e[type=armor_stand,distance=..5] 22.5 y
/bp entity list 16
/bp near remove entity item 40
```

| GUI Panel Control (`Entities` Full) | Matching `/bp` Parameter |
|---|---|
| `Make` (`Block / Item / Text / Armor stand`) | `/bp entity place` (`block` · `item` · `text` · `armorstand`) |
| `Duplicate` · `Delete` · `Position` · `Turn` | `clone` · `delete` · `move` · `rotate` |
| `Show Arms` · `Head / Body / Arm / Leg` | `arms=true` · `head=` `body=` `left_arm=` etc. |
| `Reset pose` · `Nearby entities` · `Clear Dropped Items` | `reset` · `list` · `/bp near remove entity item` |

[Object & Entity Guide (`object` · `entity`) →](guides/OBJECT_AND_ENTITY_GUIDE.md)
</div>
<div class="bp-sym-col" markdown>
<span class="bp-sym-badge bp-sym-badge--gui">:material-monitor-dashboard: GUI · Entities Workspace (All Parameters)</span>

<div class="bp-panel-pair" markdown>
<div class="bp-panel-dock" markdown>
<div class="bp-panel-dock-bar"><span>Entities · Full Panel</span><span>Scroll ↕</span></div>
<div class="bp-panel-scroll" markdown>
![Entities workspace full-height scrollable parameter panel](../assets/images/panel-entity-full.png#only-dark)
![Entities workspace full-height scrollable parameter panel](../assets/images/panel-entity-full-light.png#only-light)
</div>
</div>
<div markdown>
![BuildPali Entities workspace with 3D gizmo and Right Dock inspector](../assets/images/shot-entity-gizmo.png#only-dark)
![BuildPali Entities workspace with 3D gizmo and Right Dock inspector](../assets/images/shot-entity-gizmo-light.png#only-light)

Scroll vertically through spawn buttons, coordinates, turn, all 5 toggles, all 6 joint XYZ fields, pose slots, NBT editor, and nearby entities.
</div>
</div>
</div>
</div>

---

## In-Game Showcase Carousel (Horizontal Scroll · Click to Zoom)

<div class="bp-carousel-wrap" markdown>
<div class="bp-carousel-header">
  <span class="bp-carousel-hint">Scroll sideways or use arrows to browse. Click any screenshot to inspect full resolution.</span>
  <div class="bp-carousel-nav">
    <button type="button" class="bp-carousel-prev" aria-label="Previous">‹</button>
    <button type="button" class="bp-carousel-next" aria-label="Next">›</button>
  </div>
</div>
<div class="bp-carousel" markdown>

<figure markdown>
![Editor Command Palette (Ctrl+P)](../assets/images/shot-editor-palette.png#only-dark)
![Editor Command Palette (Ctrl+P)](../assets/images/shot-editor-palette-light.png#only-light)
<figcaption><strong>Command Palette (Ctrl+P)</strong> — search tools, panels, aliases, or execute <code>/bp</code> inline</figcaption>
</figure>

<figure markdown>
![Select tool (Box) with expanded advanced controls](../assets/images/shot-select-tool.png#only-dark)
![Select tool (Box) with expanded advanced controls](../assets/images/shot-select-tool-light.png#only-light)
<figcaption><strong>selection</strong> — Left Dock <code>Box</code> tool with <code>v More</code> expanded and live 3D outline</figcaption>
</figure>

<figure markdown>
![Sculpt tool (Raise) with live brush ring preview](../assets/images/shot-sculpt-tool.png#only-dark)
![Sculpt tool (Raise) with live brush ring preview](../assets/images/shot-sculpt-tool-light.png#only-light)
<figcaption><strong>near · tool</strong> — Left Dock <code>Sculpt › Raise</code> full parameters and live terrain brush ring</figcaption>
</figure>

<figure markdown>
![Medieval gatehouse with Perlin noise wall and gradient towers](../assets/images/shot-edit-patterns.png)
<figcaption><strong>edit · mask</strong> — Perlin-noise weathered wall &amp; vertical blue-dither gradient twin towers</figcaption>
</figure>

<figure markdown>
![Circular maze, torus, pyramid, copper cone, and glass dome](../assets/images/shot-generate-shapes.png)
<figcaption><strong>generate</strong> — circular maze with solution path, quartz torus, pyramid, cone &amp; hollow dome</figcaption>
</figure>

<figure markdown>
![Rolling hills sculpted with near sculpt, layer, and dress](../assets/images/shot-near-sculpt.png)
<figcaption><strong>near</strong> — rolling hills shaped without a selection via <code>near sculpt</code>, <code>layer</code>, and <code>dress</code></figcaption>
</figure>

<figure markdown>
![Original pavilion and 90-degree rotated clipboard paste](../assets/images/shot-clipboard-paste.png)
<figcaption><strong>clipboard</strong> — copy selection, <code>rotate 90</code>, and <code>paste -a</code> side by side</figcaption>
</figure>

<figure markdown>
![Editor Right Dock Library / Schematics panel](../assets/images/shot-editor-blueprints.png#only-dark)
![Editor Right Dock Library / Schematics panel](../assets/images/shot-editor-blueprints-light.png#only-light)
<figcaption><strong>schematic · history</strong> — Right Dock Library for Schematics, Clipboard, History &amp; exports</figcaption>
</figure>

<figure markdown>
![Non-destructive tilted cylinder, displays, and armor stands](../assets/images/shot-object-entity.png)
<figcaption><strong>object · entity</strong> — non-destructive tilted pillar, block/item/text displays &amp; posed armor stands</figcaption>
</figure>

</div>
</div>

---

## BuildPali's Identity: `/bp <category> <action>`

<figure class="bp-shot" markdown>
![BuildPali unified command grammar diagram](../assets/images/en/command-anatomy.svg)
<figcaption>Click to zoom — one leading category word immediately separates selection, radius, generation, clipboard, and object operations</figcaption>
</figure>

---

## Choose Your Starting Point

<div class="grid cards" markdown>

-   :material-rocket-launch:{ .lg .middle } **New to BuildPali?**

    ---

    Install the modular Fabric jars and complete your first selection, patterned edit, undo, and editor launch in 5 minutes.

    [:octicons-arrow-right-24: Installation & Quickstart](guides/GETTING_STARTED.md)

-   :material-monitor-dashboard:{ .lg .middle } **Prefer Visual 3D Editing?**

    ---

    Master the 5-zone dockable workspace, complete CLI↔GUI symmetry matrix, 3D gizmos, Command Palette, and themes.

    [:octicons-arrow-right-24: Editor GUI Guide](guides/EDITOR_GUI_GUIDE.md)

-   :material-swap-horizontal:{ .lg .middle } **Coming from WorldEdit / FAWE or Axiom?**

    ---

    Keep using `//set`, `//copy`, and `/br` on day one via `we_compat`, or map every Axiom screen to BuildPali.

    [:octicons-arrow-right-24: WorldEdit](guides/FROM_WORLDEDIT.md) · [Axiom](guides/FROM_AXIOM.md)

-   :material-robot-outline:{ .lg .middle } **AI Agent, Local LLM & MCP** <small>In preparation</small>

    ---

    Plan and approve builds with Ollama, LM Studio, or OpenAI, or connect Claude Desktop and Cursor through MCP.

    [:octicons-arrow-right-24: AI Guide](guides/AI_AGENT_GUIDE.md)

-   :material-server-security:{ .lg .middle } **Server Administration**

    ---

    Configure LuckPerms nodes, `config/buildpali-core.json` keys, survival safeguards, claims, and async queue tuning.

    [:octicons-arrow-right-24: Admin Guide](guides/SERVER_ADMIN_GUIDE.md) · [Config Reference](reference/SERVER_CONFIG_REFERENCE.md)

-   :material-code-braces:{ .lg .middle } **Developer API & Contributing**

    ---

    Extend BuildPali through the MIT-licensed `:api` SPI or follow our clean-room PR & static-audit guidelines.

    [:octicons-arrow-right-24: Developer API](reference/DEVELOPER_API_GUIDE.md) · [Contributing](reference/CONTRIBUTING_GUIDE.md)

</div>

---

## Complete 18-Category Map

### 1. Regions & Editing

<div class="grid cards" markdown>

-   :material-selection-drag:{ .lg .middle } <span class="bp-cat">selection</span> **Selections**

    ---

    Cuboid, sphere, cylinder, ellipsoid, 2D/3D lasso, and magic-wand selections, boolean union/intersect/subtract, saved regions, and walk/water/gravity checks.

    [:octicons-arrow-right-24: Selection Guide](guides/SELECTION_GUIDE.md)

-   :material-wall:{ .lg .middle } <span class="bp-cat">edit</span> <span class="bp-cat">mask</span> **Editing, Patterns & Masks**

    ---

    Fill, material/form-preserving remap, sculpting, minimal auto-lighting, math expressions, ores/caves, pattern/mask functions, and global filters.

    [:octicons-arrow-right-24: Edit Guide](guides/EDIT_GUIDE.md) · [Patterns](reference/PATTERNS_REFERENCE.md) · [Masks](reference/MASKS_REFERENCE.md)

-   :material-radar:{ .lg .middle } <span class="bp-cat">near</span> **Instant Radius Editing**

    ---

    Selection-free radius operations around you or `at=aim`: drain/fix liquids, 10 sculpt modes, layering, vegetation dressing, block state & sign editing.

    [:octicons-arrow-right-24: Near Guide](guides/NEAR_GUIDE.md)

</div>

### 2. Generation & Tools

<div class="grid cards" markdown>

-   :material-shape-plus:{ .lg .middle } <span class="bp-cat">generate</span> **Shapes, Mazes, Images & Paths**

    ---

    9 primitives with non-destructive `object=true`, multi-level/circular mazes, curves & loft surfaces, dithered image/map art, heightmaps, trees, and structures.

    [:octicons-arrow-right-24: Generate Guide](guides/GENERATE_GUIDE.md)

-   :material-brush:{ .lg .middle } <span class="bp-cat">tool</span> **Brushes, Wands & Symmetry**

    ---

    Bind 40+ brushes, wands, and custom commands to held items with separate left/right clicks, scroll wheel actions, source masks, and axis symmetry.

    [:octicons-arrow-right-24: Brush & Tool Guide](guides/BRUSH_GUIDE.md)

</div>

### 3. Copy, Schematics, Objects & Entities

<div class="grid cards" markdown>

-   :material-content-copy:{ .lg .middle } <span class="bp-cat">clipboard</span> **Clipboard**

    ---

    Copy, cut, entity capture (`-e`), lazy reference copy, ghost-block paste preview, rotate/flip/scale, and direct player-to-player sharing.

    [:octicons-arrow-right-24: Clipboard Guide](guides/CLIPBOARD_GUIDE.md)

-   :material-file-cad:{ .lg .middle } <span class="bp-cat">schematic</span> <span class="bp-cat">history</span> **Schematics & History**

    ---

    `.nbt`, `.bpobj`, `.schem`, `.litematic`, and `.schematic` I/O, share codes, build verification, branching multiplayer-safe undo, snapshots, and rollback.

    [:octicons-arrow-right-24: Schematic & History Guide](guides/SCHEMATIC_AND_HISTORY_GUIDE.md)

-   :material-pine-tree:{ .lg .middle } <span class="bp-cat">object</span> <span class="bp-cat">entity</span> **World Objects & Displays**

    ---

    Automatically separate trees and buildings from terrain for arbitrary-angle rotation and species swaps, plus full block/item/text display and armor stand control.

    [:octicons-arrow-right-24: Object & Entity Guide](guides/OBJECT_AND_ENTITY_GUIDE.md)

</div>

### 4. Automation, World, AI & Reference

<div class="grid cards" markdown>

-   :material-script-text-outline:{ .lg .middle } <span class="bp-cat">custom</span> <span class="bp-cat">run</span> **Aliases, Macros & Vanilla Bridge**

    ---

    Typed argument aliases, `$variables`, recorded macros, shareable preset packs, and `/bp run` for undoable vanilla or third-party mod commands.

    [:octicons-arrow-right-24: Automation Guide](guides/AUTOMATION_AND_WORLD_GUIDE.md) · [Expressions](reference/EXPRESSIONS_REFERENCE.md)

-   :material-earth:{ .lg .middle } <span class="bp-cat">world</span> <span class="bp-cat">navigate</span> <span class="bp-cat">system</span> **World, Navigation & Jobs**

    ---

    Chunk relighting and pregeneration, compass jump/through/ascend navigation, async job pause/stop/cancel controls, speed multiplier, and output settings.

    [:octicons-arrow-right-24: World & System Guide](guides/AUTOMATION_AND_WORLD_GUIDE.md#3-world-management-bp-world-rapid-navigation-bp-navigate)

-   :material-console:{ .lg .middle } <span class="bp-cat">ai</span> **AI Agent & MCP Server** <small>In preparation</small>

    ---

    Natural-language build planning with approval gates, multi-step modules/pipelines, local Ollama/LM Studio models, and scoped MCP access for external AI tools.

    [:octicons-arrow-right-24: AI Guide](guides/AI_AGENT_GUIDE.md)

-   :material-help-circle-outline:{ .lg .middle } <span class="bp-cat">help</span> **Command Reference & FAQ**

    ---

    Auto-generated complete `/bp` command table from live code plus installation, compatibility, and troubleshooting FAQ.

    [:octicons-arrow-right-24: Full Command Table](reference/COMMANDS.md) · [FAQ](reference/FAQ.md)

</div>
