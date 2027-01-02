# Installation & 5-Minute Quickstart

Install BuildPali's modular Fabric jars and run your first selection, patterned edit, undo, and 3D Editor GUI session in five minutes.

---

## 1. Installation & Module Architecture

BuildPali runs on Fabric Loader with Fabric API. Install only the modules you need, or drop all five into your `mods/` folder together.

| Module | Side | Responsibility | Requirement |
|---|---|---|---|
| **Core** (`buildpali-core`) | Server & Client | Selections, edits, shapes, brushes, clipboard, history, objects, entities, `/bp` command engine | Required |
| **GUI** (`buildpali-gui`) | Client | `Right Shift` Editor UI, 3D gizmos, dockable panels, ghost block previews, slice view | Recommended |
| **3DIO** (`buildpali-3dio`) | Server & Client | `.schem` (WorldEdit/FAWE/Axiom), `.schematic`, `.litematic` I/O and schematic build verification | Optional |
| **Terrain** (`buildpali-terrain`) | Server & Client | Procedural terrain generation (`/bp generate terrain`) and advanced terrain brushes | Optional |
| **AI** (`buildpali-ai`, in preparation) | Server & Client | `/bp ai` natural-language build agent, multi-step planner, local LLM (Ollama) & MCP server | Optional |

!!! tip "Multiplayer Setup"
    With only `buildpali-core` on the server, players without the mod can use `/bp` commands and brushes. The editor, selection outlines, gizmos and paste previews need both `buildpali-core` and `buildpali-gui` in the player's own game.

!!! warning "Creative Mode by Default"
    BuildPali tools and commands are restricted to Creative and Spectator mode by default so wooden axes and compasses behave normally in Survival. To allow Survival editing on a server, grant `buildpali.survival` through a permissions mod such as LuckPerms. See the [Server Admin Guide](SERVER_ADMIN_GUIDE.md).

---

## 2. Your First 5 Minutes (1:1 CLI ↔ GUI Symmetry)

BuildPali runs **commands and the Editor GUI on the exact same server engine**. Follow along side by side using whichever side feels natural:

<div class="bp-symmetry" markdown>
<div class="bp-sym-col" markdown>
<span class="bp-sym-badge bp-sym-badge--cli">:material-console: CLI · Commands (/bp)</span>

```bash
# 1. Get the selection wand (wooden axe) — Left-click pos1, Right-click pos2
/bp tool give selection

# 2. Build weathered walls using a weighted pattern and deterministic seed
/bp edit walls weight(3,stone_bricks),mossy_stone_bricks,cracked_stone_bricks seed=42  # (1)!

# 3. Made a mistake? Undo immediately
/bp history undo  # (2)!

# 4. Open the 3D Editor GUI
/bp system gui open
```

1. `weight(3,stone_bricks)` makes stone bricks 3× as frequent as each variant, and `seed=42` guarantees the exact same layout every time.
2. Undo only selection changes with `/bp history undo selection` or only block edits with `/bp history undo block`.
</div>
<div class="bp-sym-col" markdown>
<span class="bp-sym-badge bp-sym-badge--gui">:material-monitor-dashboard: GUI · Editor (Right Shift)</span>

1. Press ++rshift++ to open the Editor GUI (++b++ alongside Axiom).
2. Choose **Select** in the Left Dock and drag a box in the 3D viewport.
3. Pick a block or pattern in **Material**, then click **Walls** on the Selection Bar.
4. Press ++ctrl+z++ to undo, or click the last `/bp` command in the bottom status bar to copy it.

<div class="bp-sym-scroll" markdown>
![BuildPali Editor GUI overview](../../assets/images/shot-editor-hero.png#only-dark)
![BuildPali Editor GUI overview](../../assets/images/shot-editor-hero-light.png#only-light)
</div>
</div>
</div>

<figure class="bp-shot" markdown>
![1:1 symmetry diagram between CLI commands and Editor GUI](../../assets/images/en/cli-gui-symmetry.svg)
<figcaption>Click to zoom — GUI <code>$presets</code> work directly in chat, and CLI aliases appear automatically in the <code>Ctrl+P</code> Command Palette</figcaption>
</figure>

---

## 3. BuildPali's Core Identity: `/bp <category> <action>`

Every BuildPali feature follows a single, predictable command grammar.

<figure class="bp-shot" markdown>
![BuildPali unified command anatomy](../../assets/images/en/command-anatomy.svg)
<figcaption>Category first, action verb second, pattern/arguments third, and consistent shared options at the end</figcaption>
</figure>

The leading category word immediately separates commands that act on a selection from commands that act around you or on your clipboard:

| Goal | With a Selection | Without a Selection |
|---|---|---|
| Sphere selection / build | `/bp selection sphere 10` | `/bp generate sphere stone 10` |
| In-place / clipboard rotate | `/bp edit rotate 90` | `/bp clipboard rotate 90` |
| Replace blocks | `/bp edit replace dirt stone` | `/bp near replace dirt stone 12` |
| Erode terrain | `/bp edit erode 2` | `/bp near erode 8` or `/bp tool brush erode 8` |
| Paint biome | `/bp edit biome set forest` | `/bp near biome forest 16` |
| Generate maze | `/bp edit maze stone 3 1` | `/bp generate maze stone 31 31 3 1` |

<figure class="bp-shot" markdown>
![Comparison of edit, near, and tool brush categories](../../assets/images/en/edit-near-brush.svg)
<figcaption>Use edit for exact selections, near for instant radius edits, and tool brush for continuous mouse painting</figcaption>
</figure>

!!! tip "Tab Completion & Interactive Help"
    Type `/bp ` and press ++tab++ to browse all categories. Run `/bp help <category>` or `/bp help edit set` for built-in usage guides—typos even suggest clickable fixes.

---

## 4. Shared Options & `$Variables`

Learn these seven options once and use them across nearly every category:

| Option | Purpose | Example |
|---|---|---|
| `mask=<mask>` | Restrict changes to matching blocks | `/bp edit set stone mask=!air&y(64..)` |
| `box=x1,y1,z1..x2,y2,z2` | Target an inline box without touching your active selection | `/bp edit set glass box=pos1..10,70,20` |
| `at=x,y,z` | Override center position (`aim`, `pos1`, `pos2` supported) | `/bp generate sphere oak_log 6 at=aim` |
| `dir=<direction>` | Orient shapes or mazes (`up`, `down`, `north`, `south`, `east`, `west`, `me`) | `/bp generate cylinder oak_log 2 12 dir=east` |
| `scale=<factor>` | Uniform (`scale=2`) or per-axis (`scale=1,2,1`) scaling | `/bp generate sphere stone 6 scale=1,2,1` |
| `seed=<int>` | Reproduce random patterns, caves, or mazes deterministically | `/bp edit set stone,andesite seed=42` |
| `for=(...)` | Loop variables across one command as a single undo step | `/bp generate sphere stone 3 at=$i*10,64,0 for=(i=1..5)` |

### Reuse Palettes Anywhere with `$Variables`

```bash
# Save a named pattern variable
/bp custom arguments add wall weight(3,stone_bricks),mossy_stone_bricks,cracked_stone_bricks

# Reference it in any command
/bp edit walls $wall
/bp generate cylinder $wall 5 12 -h
```

---

## 5. Next Steps

<div class="grid cards" markdown>

-   :material-monitor-dashboard:{ .lg .middle } **Editor GUI Guide**

    ---

    Learn the 5-zone dock layout, 3D gizmos, slice view, Command Palette, and keybindings.

    [:octicons-arrow-right-24: Open Guide](EDITOR_GUI_GUIDE.md)

-   :material-selection-drag:{ .lg .middle } **Selection Guide (`selection`)**

    ---

    Master wand shortcuts, shapes, lasso, magic select, boolean operations, and physics checks.

    [:octicons-arrow-right-24: Open Guide](SELECTION_GUIDE.md)

-   :material-wall:{ .lg .middle } **Edit & Mask Guide (`edit` · `mask`)**

    ---

    Explore weighted/noise/gradient patterns, mask functions, auto-lighting, and recipes.

    [:octicons-arrow-right-24: Open Guide](EDIT_GUIDE.md)

-   :material-swap-horizontal:{ .lg .middle } **WorldEdit & Axiom Migration**

    ---

    Use `//set` and `/br` immediately via `we_compat` or map Axiom panels to BuildPali.

    [:octicons-arrow-right-24: WorldEdit](FROM_WORLDEDIT.md) · [Axiom](FROM_AXIOM.md)

</div>
