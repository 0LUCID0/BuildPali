# Integrated 3D Editor GUI Guide (1:1 CLI ↔ GUI Symmetry)

BuildPali's integrated Dear ImGui Editor lets you sculpt, select, inspect, and transform worlds with 3D gizmos while staying **1:1 symmetrical with the server-authoritative `/bp` command engine**.

<figure class="bp-shot" markdown>
![BuildPali Editor GUI in action](../../assets/images/shot-editor-hero.png#only-dark)
![BuildPali Editor GUI in action](../../assets/images/shot-editor-hero-light.png#only-light)
<figcaption>Click to zoom — Left Tools Dock, 3D Viewport with Selection Box &amp; 3-Axis Gizmo, Selection Bar, Right World &amp; Jobs Dock, and Status Bar</figcaption>
</figure>

---

## 1. Complete 1:1 GUI ↔ CLI Symmetry Matrix

### Interactive Animated Left Dock + Live `/bp` Mirror

Fold or unfold the Left Dock (`«` / `»`), switch tools (`Maze`, `Sculpt`, `Select`, `Entities`), expand `▸ More`, and adjust sliders to see every GUI control map 1:1 to its canonical `/bp` command token.

<div class="bp-playground" data-lang="en" data-default-tool="maze"></div>

<figure class="bp-shot" markdown>
![1:1 symmetry diagram between CLI commands and Editor GUI](../../assets/images/en/cli-gui-symmetry.svg)
<figcaption>Click to zoom — every button, slider, and gizmo drag emits a canonical <code>/bp</code> command shown in the status bar for instant copying into aliases or macros</figcaption>
</figure>

| Action in Editor GUI | Canonical `/bp` Command Sent to Server | Reverse Sync (CLI → GUI) |
|---|---|---|
| Drag selection box / pull face | `/bp selection pos1` · `pos2` · `expand` | `/bp selection sphere` & `connected` render live wireframes in viewport |
| Selection Bar **Fill / Walls / Replace / Hollow** | `/bp edit set` · `walls` · `replace` · `hollow` | `/bp mask set` syncs live to the bottom status bar Mask widget |
| **Gizmo Move / Rotate / Flip** | `/bp edit move` · `rotate` · `flip` | `/bp object scan` populates the Right Dock Objects list immediately |
| **Pattern Editor** `Save $` | `/bp custom arguments add <name> <pattern>` | CLI `$variables` work directly inside the Material bar |
| **Maze Tool** `Generate maze` | `/bp edit maze` / `/bp generate maze` | Preview locks `seed=` so the server generates the exact maze previewed |
| **Entities Workspace** place & sliders | `/bp entity place` · `move` · `rotate` · `scale` | CLI `/bp entity place` entries appear immediately under `Nearby entities` |
| **Library Dock** Save / Load / Export | `/bp schematic save` · `load` · `export` | `/bp clipboard copy` & `/bp schematic load` update the live ghost preview |
| **Top Bar Undo / Redo** (++ctrl+z++ / ++ctrl+y++) | `/bp history undo` · `redo` | Chat commands undo cleanly with ++ctrl+z++ inside the editor |
| **Command Palette** (++ctrl+p++) | Leading `/` runs any `/bp` command inline | `/bp custom alias add` aliases become searchable in Command Palette |

---

## 2. Opening, Closing & Core Controls

| Action | Default Key | Notes |
|---|---|---|
| Toggle Editor GUI | ++rshift++ | Automatically switches to ++b++ when Axiom is installed. ++esc++ also closes |
| Open via command | `/bp system gui open` | Can optionally open a specific editor screen |
| Interactive tutorial | `/bp system gui tutorial` | Step-by-step guided tour inside the game |
| Command Palette | ++ctrl+p++ | Search tools, panels, actions, custom aliases, or execute `/bp` directly |
| Orbit / Apply Tool | Left drag / Right click | Switch control schemes or swap mouse buttons under Settings › Camera |
| Free Camera Move | ++w++ ++a++ ++s++ ++d++ · ++space++ · ++shift++ | Streams chunks around the editor camera automatically |
| Undo / Redo | ++ctrl+z++ / ++ctrl+y++ | Shares the exact same `/bp history` timeline as chat commands |
| Copy / Cut / Paste | ++ctrl+c++ / ++ctrl+x++ / ++ctrl+v++ | Paste shows a ghost-block preview; click to place it |
| Rotate / Flip Clipboard | ++ctrl+r++ / ++ctrl+f++ | All shortcuts are customizable across six categories |

!!! note "Permissions & Game Mode"
    Multiplayer servers check `buildpali.editor` (default OP level 2) and require Creative or Spectator mode. Restricted buttons display a lock icon automatically.

---

## 3. Five-Zone Workspace & Scrollable Panel Tour

<figure class="bp-scroll-frame" markdown>
<div class="bp-scroll-frame-bar">
  <span>Five-Zone Workspace Map (Top Bar · Left Dock · Viewport/Selection Bar · Right Dock · Status Bar)</span>
  <span class="bp-scroll-frame-hint">Scroll · Click to zoom</span>
</div>
<div class="bp-scroll-viewport" markdown>
![BuildPali Editor 5-zone layout diagram](../../assets/images/en/gui-5zone-map.svg)
</div>
<figcaption>All panels support 3-way dock splits, tabbing, and floating windows persisted across restarts</figcaption>
</figure>

### Key Editor Panels (Horizontal Scroll · Click to Zoom)

<div class="bp-carousel-wrap" markdown>
<div class="bp-carousel-header">
  <span class="bp-carousel-hint">Scroll horizontally or use arrows. Click any panel to zoom full-screen.</span>
  <div class="bp-carousel-nav">
    <button type="button" class="bp-carousel-prev" aria-label="Previous">‹</button>
    <button type="button" class="bp-carousel-next" aria-label="Next">›</button>
  </div>
</div>
<div class="bp-carousel" markdown>

<figure markdown>
![Command Palette (Ctrl+P)](../../assets/images/shot-editor-palette.png#only-dark)
![Command Palette (Ctrl+P)](../../assets/images/shot-editor-palette-light.png#only-light)
<figcaption><strong>1. Command Palette (Ctrl+P)</strong> — search tools, panels, aliases, or execute <code>/bp</code> inline</figcaption>
</figure>

<figure markdown>
![Pattern Editor window](../../assets/images/shot-editor-pattern-panel.png#only-dark)
![Pattern Editor window](../../assets/images/shot-editor-pattern-panel-light.png#only-light)
<figcaption><strong>2. Pattern Editor</strong> — category/shape/color filters, <code>Keep/Hand/Clip</code>, slots 1–6 &amp; <code>$preset</code> saving</figcaption>
</figure>

<figure markdown>
![Right Dock Library / Schematics panel](../../assets/images/shot-editor-blueprints.png#only-dark)
![Right Dock Library / Schematics panel](../../assets/images/shot-editor-blueprints-light.png#only-light)
<figcaption><strong>3. Right Dock Library</strong> — Schematics, Clipboard &amp; History tabs with exports and search</figcaption>
</figure>

<figure markdown>
![Left Dock Select (Box) tool options](../../assets/images/shot-select-tool.png#only-dark)
![Left Dock Select (Box) tool options](../../assets/images/shot-select-tool-light.png#only-light)
<figcaption><strong>4. Left Dock Select (Box) Tool</strong> — <code>v More</code> expanded with selection action, drag shape, region combine &amp; material</figcaption>
</figure>

<figure markdown>
![Left Dock Sculpt (Raise) tool options](../../assets/images/shot-sculpt-tool.png#only-dark)
![Left Dock Sculpt (Raise) tool options](../../assets/images/shot-sculpt-tool-light.png#only-light)
<figcaption><strong>5. Left Dock Sculpt (Raise) Tool</strong> — radius, strength, mask, symmetry &amp; live 3D brush ring</figcaption>
</figure>

<figure markdown>
![Left Dock Maze tool options](../../assets/images/shot-maze-tool.png#only-dark)
![Left Dock Maze tool options](../../assets/images/shot-maze-tool-light.png#only-light)
<figcaption><strong>6. Left Dock Maze Tool</strong> — shape, dimensions, levels &amp; expanded <code>v More</code> maze controls</figcaption>
</figure>

<figure markdown>
![Left Dock Entities workspace](../../assets/images/shot-entity-gizmo.png#only-dark)
![Left Dock Entities workspace](../../assets/images/shot-entity-gizmo-light.png#only-light)
<figcaption><strong>7. Left Dock Entities Workspace</strong> — 3D rotation gizmo, armor stand joints &amp; Right Dock <code>Inspector / Entities</code></figcaption>
</figure>

</div>
</div>

---

## 4. Progressive Disclosure: Core vs. Advanced (`v More` Full Scrollable Panels)

- **3 Core Options per Tool**: Every tool shows only Mode, Size, and its primary option by default.
- **Per-Panel Advanced Fold (`> More` → `v More`)**: Expand for expressions, noise tuning, mask grammar, symmetry, and seeds—each panel remembers its expanded state.
- **Always Show All**: Toggle in Settings to reveal every advanced control immediately.
- **Visual Mask Chips**: Basic mode uses clickable Include/Exclude block chips; Advanced mode accepts full mask expressions like `!air&surface()`.

Each docked panel below is a **full-height, top-to-bottom capture** with `v More` expanded. **Scroll vertically inside any panel** or **click to zoom** to inspect 100% of its parameters alongside its matching `/bp` command category:

<div class="bp-panel-shelf" markdown>

<figure markdown>
<div class="bp-panel-dock" markdown>
<div class="bp-panel-dock-bar"><span>Select · v More</span><span>Scroll ↕</span></div>
<div class="bp-panel-scroll" markdown>
![Select tool full-height scrollable parameter panel](../../assets/images/panel-select-full.png#only-dark)
![Select tool full-height scrollable parameter panel](../../assets/images/panel-select-full-light.png#only-light)
</div>
</div>
<figcaption><strong>Select (Box)</strong> — mirrors <code>/bp selection</code> &amp; <code>/bp edit</code></figcaption>
</figure>

<figure markdown>
<div class="bp-panel-dock" markdown>
<div class="bp-panel-dock-bar"><span>Sculpt · v More</span><span>Scroll ↕</span></div>
<div class="bp-panel-scroll" markdown>
![Sculpt tool full-height scrollable parameter panel](../../assets/images/panel-sculpt-full.png#only-dark)
![Sculpt tool full-height scrollable parameter panel](../../assets/images/panel-sculpt-full-light.png#only-light)
</div>
</div>
<figcaption><strong>Sculpt (Raise)</strong> — mirrors <code>/bp near sculpt</code> &amp; <code>/bp tool</code></figcaption>
</figure>

<figure markdown>
<div class="bp-panel-dock" markdown>
<div class="bp-panel-dock-bar"><span>Maze · v More</span><span>Scroll ↕</span></div>
<div class="bp-panel-scroll" markdown>
![Maze tool full-height scrollable parameter panel](../../assets/images/panel-maze-full.png#only-dark)
![Maze tool full-height scrollable parameter panel](../../assets/images/panel-maze-full-light.png#only-light)
</div>
</div>
<figcaption><strong>Maze</strong> — mirrors <code>/bp generate maze</code> &amp; <code>/bp edit maze</code></figcaption>
</figure>

<figure markdown>
<div class="bp-panel-dock" markdown>
<div class="bp-panel-dock-bar"><span>Entities · Full</span><span>Scroll ↕</span></div>
<div class="bp-panel-scroll" markdown>
![Entities workspace full-height scrollable parameter panel](../../assets/images/panel-entity-full.png#only-dark)
![Entities workspace full-height scrollable parameter panel](../../assets/images/panel-entity-full-light.png#only-light)
</div>
</div>
<figcaption><strong>Entities</strong> — mirrors <code>/bp entity</code> &amp; <code>/bp near remove</code></figcaption>
</figure>

</div>

---

## 5. 3D Gizmos, Slice View & Themes

<div class="grid cards" markdown>

-   :material-axis-arrow:{ .lg .middle } **Axis Move Gizmo**

    ---

    Drag Red (X), Green (Y), or Blue (Z) handles to translate cleanly along a single axis (`/bp edit move` / `/bp entity move`).

-   :material-rotate-3d-variant:{ .lg .middle } **Center-Pivot Rotation**

    ---

    Rotates around object center with active-axis highlighting and angle snapping (`/bp edit rotate` / `/bp entity rotate`).

-   :material-resize:{ .lg .middle } **Directional Scale & 8-Corner AABB**

    ---

    Resize per direction or from all 8 bounding-box corners with one-sided and incremental controls (`/bp entity scale` / `/bp object scale`).

-   :material-cube-outline:{ .lg .middle } **Slice View · Ghost Preview · Themes**

    ---

    Cut away X/Y/Z cross-sections for interior building, inspect ghost previews before commit, and switch between `dark`, `cyber`, `minimal`, and `light` themes.

</div>

---

## 6. Troubleshooting

??? warning "Pressing `Right Shift` does not open the Editor GUI"
    1. **Game mode**: BuildPali tools require Creative or Spectator mode by default (`buildpali.survival` is required for Survival).
    2. **Axiom installed alongside BuildPali**: BuildPali automatically rebinds the editor toggle to `B` so it does not conflict with Axiom's `Right Shift`.
    3. **Multiplayer permission**: Verify you have `buildpali.editor` (default OP level 2).

??? warning "Where are the mask expression field and advanced sliders?"
    Basic view intentionally shows only 3 core options per tool. Click **Advanced (`> More`)** under a tool's options—or enable **Always Show All** in Settings—to reveal every parameter and mask expression input.

??? warning "I accidentally closed or moved a dock panel"
    Use the dock collapse toggles at both ends of the Top Bar, the Main Menu panel list, or press ++ctrl+p++ and type the panel name to reopen it immediately.

---

## Related Guides

- [Installation & 5-Minute Quickstart](GETTING_STARTED.md)
- [Coming from WorldEdit & FAWE](FROM_WORLDEDIT.md) · [Coming from Axiom](FROM_AXIOM.md)
- [Object & Entity Guide](OBJECT_AND_ENTITY_GUIDE.md)
- [Pattern Grammar Reference](../reference/PATTERNS_REFERENCE.md)
