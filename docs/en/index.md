---
hide:
  - navigation
  - toc
---

<div class="bp-hero" markdown>

<span class="bp-hero-eyebrow">:material-cube-scan: Fabric Minecraft Building · Sculpting · Objects · AI Suite</span>

# BuildPali

<p class="bp-hero-lead">
Replace hundreds of scattered shorthand commands with one clean grammar: <code>/bp &lt;category&gt; &lt;action&gt;</code>.
Every button, 3D gizmo drag, and brush stroke in the <code>Right Shift</code> Editor GUI executes the exact same server-authoritative command.
</p>

<div class="bp-hero-actions" markdown>
[:material-rocket-launch: 5-Minute Quickstart](guides/GETTING_STARTED.md){ .md-button .md-button--primary }
[:material-monitor-dashboard: Explore Editor GUI](guides/EDITOR_GUI_GUIDE.md){ .md-button }
[:fontawesome-brands-github: GitHub](https://github.com/0LUCID0/BuildPali){ .md-button }
</div>

<figure class="bp-shot" markdown>
![BuildPali Editor GUI — left tools workspace, 3D viewport with selection box and gizmo, right world dock, and bottom status bar](../assets/images/shot-editor-hero.png)
<figcaption>BuildPali's integrated in-game Editor GUI — live selection box, 3-axis move/rotate gizmo, viewport selection bar, and Command Palette (Ctrl+P)</figcaption>
</figure>

</div>

<div class="bp-stats">
  <div class="bp-stat"><strong>18</strong><span>Organized /bp Categories</span></div>
  <div class="bp-stat"><strong>1 : 1</strong><span>GUI ↔ CLI Parity</span></div>
  <div class="bp-stat"><strong>40+</strong><span>Brushes, Wands &amp; Sculpt Tools</span></div>
  <div class="bp-stat"><strong>5</strong><span>Formats (.nbt · .schem · .litematic · .schematic · .bpobj)</span></div>
</div>

---

## Choose Your Starting Point

<div class="grid cards" markdown>

-   :material-rocket-launch:{ .lg .middle } **New to BuildPali?**

    ---

    Install the modular Fabric jars and complete your first selection, patterned edit, undo, and editor launch in 5 minutes.

    [:octicons-arrow-right-24: Installation & Quickstart](guides/GETTING_STARTED.md)

-   :material-monitor-dashboard:{ .lg .middle } **Prefer Visual 3D Editing?**

    ---

    Master the 5-zone dockable workspace, 3D gizmos, slice view, Command Palette, themes, and keybindings.

    [:octicons-arrow-right-24: Editor GUI Guide](guides/EDITOR_GUI_GUIDE.md)

-   :material-swap-horizontal:{ .lg .middle } **Coming from WorldEdit / FAWE or Axiom?**

    ---

    Keep using `//set`, `//copy`, and `/br` on day one via the built-in `we_compat` preset, or map every Axiom screen to BuildPali.

    [:octicons-arrow-right-24: Migration Guide](guides/MIGRATION_GUIDE.md)

-   :material-robot-outline:{ .lg .middle } **AI Agent, Local LLM & MCP**

    ---

    Plan and approve builds with Ollama, LM Studio, or OpenAI, or connect Claude Desktop and Cursor through the built-in MCP server.

    [:octicons-arrow-right-24: AI & MCP Guide](guides/AI_AND_MCP_GUIDE.md)

-   :material-server-security:{ .lg .middle } **Running a Multiplayer Server?**

    ---

    Configure LuckPerms permission nodes, survival safety locks, land protection hooks, volume limits, and async queue tuning.

    [:octicons-arrow-right-24: Server Admin Guide](guides/SERVER_ADMIN_GUIDE.md)

-   :material-translate:{ .lg .middle } **한국어 공식 문서**

    ---

    한국어 버전 가이드, 전체 명령 트리, 기능 비교표와 벤치마크 기록으로 바로 이동합니다.

    [:octicons-arrow-right-24: 한국어 문서 보기](https://0lucid0.github.io/BuildPali/)

</div>

---

## BuildPali's Identity: Category-First Architecture

Instead of memorizing hundreds of unrelated command names, **one leading category word** tells you the exact scope and target. `selection sphere` selects a sphere; `generate sphere` builds one. `edit rotate` rotates in place; `clipboard rotate` rotates your clipboard.

<figure class="bp-shot" markdown>
![BuildPali unified command grammar diagram](../assets/images/en/command-anatomy.svg)
<figcaption>Every command shares the same grammar and option flags, and every GUI interaction emits the identical canonical command</figcaption>
</figure>

---

## In-Game Showcase

Every scene below was built directly in Minecraft using a handful of BuildPali category commands.

<div class="bp-gallery" markdown>

<figure markdown>
![Perlin noise wall and blue-dither gradient towers](../assets/images/shot-edit-patterns.png)
<figcaption><strong>edit · mask</strong> — Perlin-noise weathered wall and vertical blue-dither gradient towers (<a href="guides/EDIT_GUIDE/">Edit Guide</a>)</figcaption>
</figure>

<figure markdown>
![Circular maze, quartz torus, pyramid, copper cone, and glass dome](../assets/images/shot-generate-shapes.png)
<figcaption><strong>generate</strong> — Circular maze with solution path, standing torus, pyramid, cone, and hollow dome (<a href="guides/GENERATE_GUIDE/">Generate Guide</a>)</figcaption>
</figure>

<figure markdown>
![Terrain sculpted with near sculpt, layer, and dress](../assets/images/shot-near-sculpt.png)
<figcaption><strong>near</strong> — Rolling hills built without a selection via <code>near sculpt</code>, <code>layer</code>, and <code>dress</code> (<a href="guides/NEAR_GUIDE/">Near Guide</a>)</figcaption>
</figure>

<figure markdown>
![Non-destructive rotated cylinder, block displays, and posed armor stands](../assets/images/shot-object-entity.png)
<figcaption><strong>object · entity</strong> — Non-destructive tilted cylinder, scaled block displays, and posed armor stands (<a href="guides/OBJECT_AND_ENTITY_GUIDE/">Object &amp; Entity Guide</a>)</figcaption>
</figure>

</div>

---

## Complete 18-Category Map

Select any category card below for syntax tables, CLI ↔ GUI tabs, and practical building recipes.

### 1. Regions & Editing

<div class="grid cards" markdown>

-   :material-selection-drag:{ .lg .middle } <span class="bp-cat">selection</span> **Selections**

    ---

    Cuboid, sphere, cylinder, ellipsoid, 2D/3D lasso, and magic-wand selections, boolean union/intersect/subtract, saved regions, and walk/water/gravity checks.

    [:octicons-arrow-right-24: Selection Guide](guides/SELECTION_GUIDE.md)

-   :material-wall:{ .lg .middle } <span class="bp-cat">edit</span> <span class="bp-cat">mask</span> **Editing, Patterns & Masks**

    ---

    Fill, material/form-preserving remap, sculpting, minimal auto-lighting, math expressions, ores/caves, pattern/mask functions, and global filters.

    [:octicons-arrow-right-24: Edit & Mask Guide](guides/EDIT_GUIDE.md)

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

### 4. Automation, World, AI & System

<div class="grid cards" markdown>

-   :material-script-text-outline:{ .lg .middle } <span class="bp-cat">custom</span> <span class="bp-cat">run</span> **Aliases, Macros & Vanilla Bridge**

    ---

    Typed argument aliases, `$variables`, recorded macros, shareable preset packs, and `/bp run` for undoable vanilla or third-party mod commands.

    [:octicons-arrow-right-24: Automation & World Guide](guides/AUTOMATION_AND_WORLD_GUIDE.md)

-   :material-earth:{ .lg .middle } <span class="bp-cat">world</span> <span class="bp-cat">navigate</span> <span class="bp-cat">system</span> **World, Navigation & Jobs**

    ---

    Chunk relighting and pregeneration, compass jump/through/ascend navigation, async job pause/stop/cancel controls, speed multiplier, and output settings.

    [:octicons-arrow-right-24: World & System Guide](guides/AUTOMATION_AND_WORLD_GUIDE.md#world-management-bp-world)

-   :material-creation:{ .lg .middle } <span class="bp-cat">ai</span> **AI Agent & MCP Server**

    ---

    Natural-language build planning with approval gates, multi-step modules/pipelines, local Ollama/LM Studio models, and scoped MCP access for external AI tools.

    [:octicons-arrow-right-24: AI & MCP Guide](guides/AI_AND_MCP_GUIDE.md)

-   :material-help-circle-outline:{ .lg .middle } <span class="bp-cat">help</span> **In-Game Help & Specs**

    ---

    Interactive `/bp help <category> [command]` with typo suggestions right in chat, plus auto-generated command reference tables on GitHub.

    [:octicons-arrow-right-24: Repository Docs Index](https://github.com/0LUCID0/BuildPali/blob/develop/docs/README.md)

</div>
