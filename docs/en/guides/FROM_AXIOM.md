# Coming from Axiom

This guide does not ask you to replace Axiom. It starts with what Axiom does not do (editing by asking, carrying on with commands and aliases, making the same result again), then covers moving over, matching features, and what is different or missing.

What is said about Axiom comes from reading its public documentation. "Does not do" means we did not find it there; it is not a side-by-side test in the game.

## 1. What Axiom does not do

### 1.1 Editing by asking

The AI module is in preparation. Use `/bp ai agent "Build a stone arch"` to request a plan. Check it before approving. You can undo the build and connect external tools over MCP. See the [AI guide](AI_AGENT_GUIDE.md).

### 1.2 Turning what you did on screen into commands and aliases

Every button, gizmo drag and brush click is sent to the server as one `/bp` command. So:

- You can see what you did as a command, copy it, and use it again in chat, an alias, a macro or a script.
- Presets made in the editor (patterns, tools) are called by name in commands, and aliases made with commands are in the editor's command palette.
- Options are recorded in full (`hollow=true`, `entities=true`), so a copied command gives the same result for someone else. When typing, one-letter flags (`-h`, `-e`) are enough.

Use `/bp <category> <action>`. Categories include `selection`, `edit`, `clipboard`, `generate`, `tool`, `object`, `entity`, `schematic`, `near`, `world`, `mask`, `navigate`, `history`, `query`, `custom`, `run`, `system`. See the [command guide](COMMAND_GUIDE.md) or use `/bp help`.

### 1.3 Making the same result again

- Add `seed=` to a random edit to get the same result again.
- Collect recorded commands into a macro and run it somewhere else.
- `for=(i=1..5)` repeats a line with a changing value, and one undo takes it all back.

### 1.4 And more

- Generation: mazes, procedural trees, vanilla features and structures, images and heightmaps, shapes and deformation by formula.
- Aliases, macros, your own flags and pattern presets, exported and imported as a pack.
- A job queue with a monitor, rollback by area, snapshots.
- WorldEdit's command names and notation also work. See [Coming from WorldEdit](FROM_WORLDEDIT.md).

## 2. Moving over

1. Nothing needs to be changed. Right Shift opens and closes the editor, left-drag turns the view, and the right button uses the tool. With both mods installed Axiom keeps Right Shift, so BuildPali opens with `B`. Every key and button can be changed in the settings.
2. Export your Axiom builds as `.schem` and put them in BuildPali's schematic folder, or open them with `/bp schematic load`.
3. Save block mixes you use often in the pattern editor's slots, or name them with `/bp custom arguments add` and call them as `$name` in commands.
4. WorldEdit names such as `//set` work right away. If WorldEdit is installed, WorldEdit runs them.

## 3. Matching features

### 3.1 Editor and controls

| Axiom | BuildPali | Notes |
|---|---|---|
| Open and close the editor | Editor | Opens with Right Shift; the same key or `Esc` closes it |
| Shortcuts | Key settings (six groups), control schemes | By default Ctrl+R rotates, Ctrl+F flips, Ctrl+C/X/V copies, cuts and pastes. The left and right mouse buttons can be swapped |
| Editor UI (docked windows and panels) | Docked windows and panels | Panels can be taken apart and grouped again |
| Editor Camera | Editing camera | Chunks are loaded along with the camera |
| Views | Saved views | |
| (not found in the public documentation) | Section view | |
| Annotations | Annotations | |

### 3.2 Selection

| Axiom | BuildPali | Notes |
|---|---|---|
| Box Select | Drag a box, drag its faces to resize | |
| Magic Select | Magic select | Same block, same state, solid blocks or any block; surface only, up only, down only; jump gaps (1 to 4). As a command: `/bp selection connected` |
| Lasso / Freehand | Lasso and freehand | `/bp selection lasso` |
| Add, subtract, intersect | New, union, intersect and subtract in every selection tool | `/bp selection union`, `intersect`, `subtract` |
| Expand, shrink, smooth, distort, bounding box, convex hull | The selection panel's shape refinement | `/bp selection refine grow|shrink|smooth|distort|box|convex`. Only the selection changes |
| Select › Filter | Selection filter (any mask) | To shrink the box to a mask: `/bp selection trim` |

Selections can be saved by name and are still there when you rejoin. Selection changes can be undone too (`history undo selection`).

### 3.3 Transforming and clipboard

| Axiom | BuildPali | Notes |
|---|---|---|
| Gizmo move | Gizmo move | Sent as `/bp edit move` |
| Gizmo rotate and flip | Gizmo rotate and flip | In place; block states (facing, slab half) turn with it |
| Extrude | Push and pull faces | |
| Clipboard History | Clipboard history | |
| Paste preview | Ghost block preview | |
| (not found in the public documentation) | Share codes | A code made by `/bp schematic code` is noticed on your system clipboard; the editor asks, then adds it to your library and clipboard |
| Blueprint Browser | Schematic browser | Thumbnails, folders, search |

There is also rotation by any angle, scaling, and several named clipboard slots.

### 3.4 Tools and brushes

| Axiom | BuildPali | Notes |
|---|---|---|
| Sculpt / Replace | Sculpt mode, click to replace | |
| Sculpting brushes (melt, roughen, weld, blend, fill gaps) | Editor brushes of the same kind | Filling gaps is also `/bp tool brush fillgaps` |
| Freehand draw | Freehand draw | Draws only in empty space |
| Script brush | Formula brush | Places where a formula in x, y, z is true. Reads nearby blocks with `is('mask', dx, dy, dz)` and noise with `simplex(x,y,z)` and others. No loops, variables or several blocks per step |
| Symmetry | Symmetry | |
| Path Tool | Path tool | |
| Text Tool | Text tool | A built-in 5×7 font or a font file, standing or lying |
| Gradient Painter | Gradient pattern | `gradient(...)` in the pattern grammar |
| Modeling surface (control points) | Surface generation | Flat or smooth |
| Autoshade | Auto shading | Repaints the outside of the selection by the direction of light |
| Biome Painting | Biome painting | |
| Display Entity | Display entities | Rotated with the gizmo; can be undone |

Brushes used from commands are all under `/bp tool brush …` and bound to the held item. `/bp tool unbind` and `/bp tool list` handle brushes and tools together.

### 3.5 World and player

| Axiom | BuildPali | Notes |
|---|---|---|
| World Properties | World settings (time, game rules) | Includes a set of rules to keep on while building |
| Capabilities | Abilities | Reach, no-clip, forced placing, phantom, no updates, bulldozer and fast placing |
| NBT editing | NBT editor | |
| Block Palette | Block palette and picker | The same block list as the pattern editor |
| Hotbar History | Hotbar history | |

### 3.6 Masks

- The mask field shows its conditions as chips; click one to edit it as text. A mask the server cannot read is refused with the reason.
- The pencil button next to the field opens a mask builder with buttons for block, above, below, touching, beside, height, slope, surface, inside the selection, open sky, biome and random percent. The result is a text mask that also works in commands.
- Text masks use functions and logic: `above(stone)&!water`. See [Masks](../reference/MASKS_REFERENCE.md).

## 4. What works differently

### 4.1 Edits are server jobs

Large edits go into the server's job queue and are applied within a fixed time each tick; heavy calculation runs off the server thread. One person's large edit does not stop the server or other people, and every edit can be undone. Pause, resume, `stop` (keep what is done) or `cancel` (take it back) in the job monitor or with `/bp system job …`.

### 4.2 Server permissions

Each category has a permission node (`buildpali.edit`, `buildpali.selection` and so on). A permission mod's answer is followed; without one, the operator level decides. The editor locks what the server says you may not use. See the [Server Admin Guide](SERVER_ADMIN_GUIDE.md).

### 4.3 Schematic files

- BuildPali saves vanilla structure files (`.nbt`), which structure blocks and other tools can open.
- To exchange builds with Axiom use `.schem`, which BuildPali reads and writes with the 3DIO module.
- Axiom's own schematic format is not read.

### 4.4 At a glance

| | Axiom | BuildPali |
|---|---|---|
| Center | An editor in the client | The server's `/bp` commands, with an editor on top. Every edit also works with commands alone |
| What the editor does | Actions inside the editor | Edits are shared between the editor and commands; window layout and similar settings are kept on your computer |
| Running edits | — | Jobs in the server's queue: a fixed time each tick, with pause, resume and cancel in the job monitor |
| Undo | Timeline | Block edits and selection changes together. Search the history, go to a point in time, roll back an area, take snapshots |
| Permissions | `axiom.*` nodes | One server node per category (`buildpali.<category>`) |
| Masks and patterns | Rule window, scripts | Text grammar, a mask builder and a pattern editor |
| Aliases and presets | Tool and mask presets | Aliases with arguments, macros, your own flags, named pattern presets. Editor fields take these names too |

## 5. Missing or different

- **Mask scripts (Lua)**: none. Use the text grammar or the mask builder.
- **Magic Select sideways only, or dragging to pick several kinds**: none. The other options are there (see Magic Select in 3.2).
- **Axiom's own schematic format**: not read (4.3). Use `.schem`.
- **Number of tools**: we did not count every tool in Axiom, so this guide may leave some out.
- **Other loaders and versions**: only Fabric and one Minecraft version.
