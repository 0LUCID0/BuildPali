# Feature Comparison of Building Tools

This page compares BuildPali feature by feature with WorldEdit, FastAsyncWorldEdit (FAWE), Axiom, Litematica, Effortless Building and Structure, WorldPainter, FastAsyncVoxelSniper and vanilla. Anything we say about other tools is based only on the rows here.

## 1. How to read it

| Mark | Meaning |
|---|---|
| Yes | The source describes the feature |
| Partly | The same can be done another way, or only in some cases |
| No | Other tools: not in the tool's full list (commands, tools, menus), or its documentation says it is missing. BuildPali: our specification says it is missing, or it is not in the command list or the code |
| Not known | The documentation alone does not tell. This does not mean "missing" |
| In progress | BuildPali is building it now |

- The first letter of a link shows what a row is based on. The list is in section 9.

| Link | Kind of source |
|---|---|
| `W1` `F1` `A1` | Official documentation of WorldEdit, FAWE, Axiom |
| `W@` `F@` `A@` `E@` and a version | Release notes of that version (`E@` is Effortless Structure) |
| `IW` `IF` and a number | Public issues of WorldEdit and FAWE: an answer by a developer, or a fixed bug |
| `S1` | Commands, patterns, masks and settings registered in public source code. Read only for WorldEdit, Litematica, Effortless, WorldPainter and FastAsyncVoxelSniper. The sources of FAWE and Axiom were not read |
| `G-` | Seen on screen in the game with Axiom 6.0.5. Section 9 lists what was looked at and tried |
| `L` `E` `P` `V` `M` and a number | Documentation of Litematica, Effortless, WorldPainter, FastAsyncVoxelSniper and vanilla |

- BuildPali's source is a specification ID ([features](../spec/FEATURES.md), [commands and settings](../spec/USER_OPERATIONS.md), [screens](../spec/GUI_SCREEN_SPEC.md), all in Korean) or a command from the [command list](reference/COMMANDS.md). "Code only" means it is in the code but we found no specification or in-game test for it. "Not found in the code" means a search of the repository for related names found nothing.
- WorldEdit's pattern documentation says its list may be incomplete. So "No" was checked against the patterns registered in the source, or against FAWE's documentation, which lists only what FAWE adds.
- A "No" for Axiom with a `G-` link means it is missing from the official documentation and also from the menus, tools, masks and commands on screen. Things users could write themselves in Lua are not counted.
- Only Axiom was looked at in the game; the others were compared by documentation and source. None was run side by side with BuildPali. What is left to check is in section 8.
- Speed is not compared here. Numbers are only in the [benchmark](BENCHMARK.md).

### Versions checked (2026-12-29)

| Tool | Version the sources describe |
|---|---|
| WorldEdit | Official documentation 7.4 and release notes up to 7.4.7. The latest for Minecraft 1.21.1 are 7.3.8 on Fabric and 7.3.10-beta-01 on Paper ([Modrinth](https://modrinth.com/plugin/worldedit/versions), 2027-01-02) |
| FAWE | Official documentation 2.16.3. Paper only |
| Axiom | Official documentation (as of 2025-07-31) and release notes up to 6.2.1. On screen: 6.0.5 (Minecraft 1.21.1, 2026-12-30) |
| Litematica | 0.30.3 description and wiki. The wiki is older |
| Effortless Building / Structure | 4.4.1 / 4.2.2 descriptions |
| FastAsyncVoxelSniper | 3.3.0 documentation |
| WorldPainter | Official wiki, which does not say for which version |
| Vanilla | Minecraft Wiki. Options newer than the game version BuildPali supports are marked in the notes |

## 2. Counts

Each row is one smallest feature. The 735 rows in section 3 compare four tools together; section 4 compares each tool with BuildPali separately. The counts depend on which features were chosen as rows, so they are not a score.

| Tool (section 3) | Yes | Partly | No | Not known | In progress | Total |
|---|---|---|---|---|---|---|
| WorldEdit | 271 | 66 | 393 | 5 | - | 735 |
| FastAsyncWorldEdit | 385 | 62 | 227 | 61 | - | 735 |
| Axiom | 420 | 54 | 179 | 82 | - | 735 |
| BuildPali | 538 | 46 | 134 | 17 | - | 735 |

| Tool (section 4) | Yes | Partly | No | Not known | In progress | Total |
|---|---|---|---|---|---|---|
| Litematica | 27 | 1 | 2 | 0 | - | 30 |
| └ BuildPali in the same rows | 10 | 9 | 10 | 1 | - | 30 |
| Effortless Building | 24 | 0 | 0 | 0 | - | 24 |
| └ BuildPali in the same rows | 9 | 10 | 3 | 2 | - | 24 |
| Effortless Structure | 14 | 0 | 0 | 0 | - | 14 |
| └ BuildPali in the same rows | 7 | 5 | 2 | 0 | - | 14 |
| WorldPainter | 28 | 0 | 1 | 0 | - | 29 |
| └ BuildPali in the same rows | 8 | 8 | 10 | 3 | - | 29 |
| FastAsyncVoxelSniper | 41 | 0 | 0 | 1 | - | 42 |
| └ BuildPali in the same rows | 14 | 12 | 8 | 8 | - | 42 |
| Vanilla commands and blocks | 21 | 1 | 1 | 3 | - | 26 |
| └ BuildPali in the same rows | 20 | 3 | 1 | 2 | - | 26 |

Nine of WorldEdit's "Yes" rows are features new in 7.4. The Fabric version for Minecraft 1.21.1 does not have them, and their notes say `W@7.4.0`. They were found through release notes, so differences the notes do not mention may be missing.

58 of BuildPali's "Yes" and "Partly" rows were checked only in the code ("code only").

## 3. WorldEdit, FAWE and Axiom

### 3.1 Selecting: making one

| Feature | WorldEdit | FAWE | Axiom | BuildPali | Notes |
|---|---|---|---|---|---|
| Set the first and second corner where you stand | Yes `//pos1` [W1] | Yes `//pos1` [F15] | Yes [A88] | Yes · SELG-POS-01 |  |
| Set the corners by coordinates | Yes [W1] | Yes `//pos1` [F15] | Yes [A88] | Yes · SELG-POS-02 |  |
| Set a corner at the block you look at | Yes `//hpos1` [W1] | Yes `//hpos1` [F15] | Yes [A88] | Yes · SELG-POS-03 |  |
| Set several corners with one command | Yes [W1] | No `//pos` [F15] | No [G-cmd] | No · not in the command list | BuildPali uses `selection pos1` and `pos2` separately |
| Selection wand (left and right click) | Yes `//wand` [W1] | Yes [F19] | Yes [A9] | Yes · SELG-WAND-01 | Axiom does the same in its builder tools |
| Use the wand from far away | Yes [W1] | Yes [F19] | Not known | Yes · SELG-WAND-02 |  |
| Turn the wand off | Yes [W1] | Yes [F15] | Not known | Yes · SELG-WAND-03 |  |
| Select the current chunk | Yes `//chunk` [W1] | Yes `//chunk` [F15] | No [G-menu] | Yes · SELG-CHUNK-01 |  |
| Extend to all chunks touched | Yes [W1] | Yes `//chunk` [F15] | No [G-menu] | No · not in the command list | `selection chunks` only lists them |
| Select chunks by chunk coordinates | Yes [W1] | Yes `//chunk` [F15] | No [G-menu] | No · not in the command list |  |
| Cuboid | Yes [W25] | Yes [F11] | Yes [A88] | Yes · SELG-POS-02 |  |
| Cuboid that grows with each click | Yes [W25] | Yes [F11] | Not known | No · not found in the code |  |
| Polygon prism | Yes [W25] | Yes [F11] | Partly [G-tools] | Yes · SELG-POLY-01 |  |
| Convex polyhedron | Yes [W25] | Yes [F11] | Yes [A32] | Yes · SELG-POLY-02 | Axiom turns an existing selection into its convex hull |
| Ellipsoid | Yes [W25] | Yes [F11] | Partly [G-tools] | Yes · SELG-ELLI-01 |  |
| Sphere | Yes [W25] | Yes [F11] | Yes [A89] | Yes · SELG-SHAPE-01 |  |
| Cylinder | Yes [W25] | Yes [F11] | Partly [G-tools] | Yes · SELG-SHAPE-02 |  |
| Select connected blocks (magic wand) | No [W25] | Yes `//sel fuzzy` [F15] | Yes [A92] | Yes · SEL-08, CMD-SELECTION-09 |  |
| Magic wand: same block / same state | No [W25] | Not known | Yes [A92] | Yes · CMD-SELECTION-09 |  |
| Magic wand: solid blocks / all that is not air | No [W25] | Not known | Yes [A92] | Yes · CMD-SELECTION-09 |  |
| Magic wand: limit on the number | No [W25] | Not known | Yes [A92] | Yes · CMD-SELECTION-09 |  |
| Magic wand: surface only | No [W25] | Not known | Yes [A92] | Yes · code only: `ConnectedSelector` |  |
| Magic wand: up only, down only | No [W25] | Not known | Yes [A92] | Yes · code only: `ConnectedSelector` |  |
| Magic wand: jump over gaps | No [W25] | Not known | Yes [A92] | Yes · code only: `ConnectedSelector` |  |
| Magic wand: sideways only, on and off | No [W25] | Not known | Yes [A92] | No · not in `ConnectedSelector` | Only limits for up and down |
| Magic wand: blocks touching at corners too | No [W25] | Not known | Yes [A92] | Yes · CMD-SELECTION-09 |  |
| Magic wand: drag to pick several kinds | No [W25] | Not known | Yes [A92] | No · not found in the code |  |
| Select only the face you look at | No [W25] | Not known | Yes [A15] | Yes · `/bp selection face` |  |
| Select by painting with a brush | No [W25] | No [F18] | Yes [A89] | Yes · SEL-09 |  |
| Draw a lasso on the screen | No [W25] | No [F18] | Yes [A91] | Yes · SEL-09 |  |
| Set the lasso's depth and height | No [W25] | No [F18] | Yes [A91] | Yes · `/bp selection lasso finish` | BuildPali sets a lower and an upper height |
| Drag a box with the mouse | No [W25] | No [F18] | Yes [A88] | Yes · GUI-04 |  |
| Drag a sphere, cylinder or ellipsoid | No [W25] | No [F18] | No [G-tools] | Yes · GS-TOOL-03 |  |

### 3.2 Selecting: changing it

| Feature | WorldEdit | FAWE | Axiom | BuildPali | Notes |
|---|---|---|---|---|---|
| Expand to one side | Yes `//expand` [W1] | Yes `//expand` [F15] | Yes [A88] | Yes · SELG-EXP-01 |  |
| Expand two sides by different amounts in one command | Yes [W1] | Yes `//expand` [F15] | No [G-sel] | Yes · code only: `DirectionalOffset` | `selection expand north=10 south=3` |
| Expand up and down to the world's limits | Yes `//expand vert` [W1] | Yes `//expand vert` [F15] | No [G-sel] | Yes · CMD-SELECTION-13 |  |
| To the limit only up / only down | No [S1] | Not known | No [G-sel] | Yes · CMD-SELECTION-13 |  |
| Contract one side | Yes `//contract` [W1] | Yes `//contract` [F15] | Yes [A88] | Yes · SELG-CON-01 |  |
| Move only the selection, not the blocks | Yes `//shift` [W1] | Yes `//shift` [F15] | Yes [A35] | Yes · SELG-SHIFT-01 |  |
| Grow and shrink on all sides | Yes `//outset` [W1] | Yes `//outset` [F15] | Yes [A32] | Yes · SELG-INSET-01 |  |
| Grow and shrink only sideways / only up and down | Yes [W1] | Yes `//outset` [F15] | No [G-sel] | Yes · code only: `DirectionalOffset` | `selection outset 5 horizontal` |
| Expand or move diagonally | No [S2] | Not known | Not known | No · CMD-DIR-02 | Directions are the six sides and `me` |
| Shrink the box to the blocks | Yes `//trim` [W1] | Yes `//trim` [F15] | Yes [G-sel] | Yes · `/bp selection trim` |  |
| Keep only the blocks matching a mask | No [W1] | Not known | Yes [A32] | Yes · code only: `SelMaskFilterHandler` |  |
| Grow and shrink a shape (not a box) | Partly `//outset` [W1] | Partly `//outset` [F15] | Yes [A32] | Yes · CMD-SELECTION-11, `/bp selection refine shrink` |  |
| Distort with noise | No [W1] | No [F15] | Yes [A32] | Yes · `/bp selection refine distort` |  |
| Smooth it | No [W1] | No [F15] | Yes [A32] | Yes · `/bp selection refine smooth` |  |
| Turn into the bounding box | Yes [S3] | Not known | Yes [A32] | Yes · `/bp selection refine box` | In WorldEdit, switching the selection type to `cuboid` gives the bounding box |
| Turn into the convex hull | No [W1] | No [F15] | Yes [A32] | Yes · `/bp selection refine convex` |  |
| Add selections | No [W1] | No [F15] | Yes [G-tools] | Yes · CMD-SELECTION-12 |  |
| Subtract selections | No [W1] | No [F15] | Yes [G-tools] | Yes · CMD-SELECTION-12 |  |
| Keep only the overlap | No [W1] | No [F15] | Yes [G-tools] | Yes · CMD-SELECTION-12 |  |
| Resize the selection with a gizmo | No [W1] | No [F15] | Yes [A35] | Yes · GUI-04 |  |
| Clear the selection | Yes `//desel` [W1] | Yes `//desel` [F15] | Yes [A32] | Yes · SELG-CLEAR-01 |  |
| Save and load selections by name | No [W1] | No [F15] | Yes [A@5.1.0] | Yes · CMD-SELECTION-12, `/bp selection region save` |  |
| Selection still there after rejoining | Partly [W17] | Yes [F@2.9.2] | Partly [A@5.1.0] | Yes · SELG-STORE-01 | WorldEdit: up to 10 minutes after leaving. Axiom: when you save and load it yourself |
| Undo selection changes | No [W14] | No [F15] | Partly [G-hist] | Yes · CMD-HISTORY-02 | In Axiom, clearing the selection also clears its history |

### 3.3 Selecting: finding out about it

| Feature | WorldEdit | FAWE | Axiom | BuildPali | Notes |
|---|---|---|---|---|---|
| Size, corners, number of blocks | Yes `//size` [W1] | Yes `//size` [F15] | Yes [A15] | Yes · SELG-INFO-01 |  |
| Count matching blocks | Yes `//count` [W1] | Yes `//count` [F15] | Yes [A31] | Yes · CMD-SELECTION-COUNT-01 |  |
| Share of each kind | Yes `//distr` [W1] | Yes `//distr` [F15] | Yes [A31] | Yes · CMD-SELECTION-COUNT-01 |  |
| Share of each state | Yes [W1] | Yes `//distr` [F15] | No [G-sel] | Yes · `/bp selection distribution` |  |
| Shares in the clipboard | Yes [W1] | Yes `//distr` [F15] | No [G-paste] | Yes · `/bp selection distribution` |  |
| Shares with a mask | Yes [W1] | No [F15] | No [G-sel] | No · not found in the code | New in WorldEdit 7.4, so not in the Fabric version for 1.21.1 [W@7.4.0] |
| List of chunks inside | Yes [W1] | Yes `/listchunks` [F15] | No [G-menu] | Yes · `/bp selection chunks` |  |
| See block data (NBT) | Yes [S4] | Yes `//nbtinfo` [F15] | Not known | Yes · GUI-16 |  |
| Measure between two points | No [W1] | No [F15] | Yes [A95] | Yes · code only: `RulerLabelRenderer` | Checked only in BuildPali's code |
| Manhattan distance, angle | No [W1] | No [F15] | Yes [A95] | No · not in `RulerLabelRenderer` | BuildPali's ruler shows only the difference on each axis and the number of blocks |
| Measure along several points, divide | No [W1] | No [F15] | Yes [A95] | No · not in `RulerLabelRenderer` |  |
| Measure by drawing a circle | No [W1] | No [F15] | Yes [A95] | No · not in `RulerLabelRenderer` |  |
| Check whether it can be walked on | No [W1] | No [F15] | No [G-menu] | Yes · CMD-SELECTION-CHECK-01 |  |
| Check whether water leaks | No [W1] | No [F15] | Yes [A@6.0.0] | Yes · CMD-SELECTION-CHECK-02 | In Axiom, an option of the fill tool |
| Check for blocks that will fall | No [W1] | No [F15] | No [G-menu] | Yes · CMD-SELECTION-CHECK-03 |  |

### 3.4 Editing: filling and replacing

| Feature | WorldEdit | FAWE | Axiom | BuildPali | Notes |
|---|---|---|---|---|---|
| Fill | Yes `//set` [W1] | Yes `//set` [F15] | Yes [A31] | Yes · CMD-EDIT-01 |  |
| Empty | Yes `//set` [W1] | Yes `//air` [F15] | Yes [A28] | Yes · CMD-EDIT-07 |  |
| The four sides only | Yes `//walls` [W1] | Yes `//walls` [F15] | Yes [A31] | Yes · CMD-EDIT-08 |  |
| All six sides | Yes `//faces` [W1] | Yes `//faces` [F15] | Yes [A31] | Yes · CMD-EDIT-08 |  |
| Only the top / only the bottom | No [W1] | No [F15] | Yes [A31] | No · not in the command list |  |
| The block in the middle | Yes `//center` [W1] | Yes `//center` [F15] | Not known | Yes · CMD-EDIT-09 |  |
| Fill with the nearest block | No [W1] | No [F15] | Yes [A31] | No · not in the command list |  |
| Fill by noise | Partly [W22] | Yes `#simplex` [F17] | Yes [A@6.0.0] | Yes · CMD-PAT-20 |  |
| Replace blocks | Yes `//replace` [W1] | Yes `//replace` [F15] | Yes [A31] | Yes · CMD-EDIT-03 |  |
| Change the kind and keep the state | Yes [W16] | Yes `#typeswap` [F17] | Yes [A31] | Yes · CMD-EDIT-27 |  |
| Change a whole material (stairs and slabs too) | No [S5] | Yes `#typeswap` [F17] | Yes [A31] | Yes · CMD-EDIT-27 |  |
| Change only the shape within a material | No [S5] | Not known | Not known | Yes · CMD-EDIT-29 |  |
| Exchange two blocks | No [W1] | No [F15] | No [G-win] | Yes · CMD-EDIT-26 |  |
| Replace several pairs at once | No [W1] | No [F15] | Yes [A@6.0.0] | Yes · `/bp edit replace pairs` |  |
| Put a layer on top | Yes `//overlay` [W1] | Yes `//overlay` [F15] | Not known | Yes · CMD-EDIT-04 |  |
| Replace the top block of each column | Partly [W15] | Yes `//lay` [F15] | Not known | Yes · CMD-EDIT-06 | WorldEdit takes blocks with air above, so cave floors change too |
| Replace several blocks deep from the top | Partly [W15] | Not known | Not known | Yes · CMD-EDIT-06 | With a formula in WorldEdit |
| Naturalize (grass, dirt, stone) | Yes `//naturalize` [W1] | Yes `//naturalize` [F15] | No [G-menu] | Partly · CMD-EDIT-05 | Results differ. WorldEdit turns what is below three blocks of dirt into stone; BuildPali changes only the grass and two blocks of dirt |
| Hollow out | Yes `//hollow` [W1] | Yes `//hollow` [F15] | Yes [A31] | Yes · CMD-EDIT-11 |  |
| Fill the hollow with another block | Yes [W1] | Yes `//hollow` [F15] | No [G-menu] | No · not in the command list | Fill it after hollowing |
| Fill empty space inside an object | No [W1] | No [F15] | Yes [A31] | No · not in the command list |  |
| Fill empty space that cannot be reached | No [W1] | No [F15] | Yes [A@5.1.0] | No · not in the command list |  |
| Straight lines through the corner points | Yes `//line` [W1] | Yes `//line` [F15] | Yes [A61] | Yes · CMD-EDIT-10 |  |
| Thickness of a line | Yes [W1] | Yes `//line` [F15] | Yes [A61] | Yes · CMD-GEN-CURVE-01 | The thickness of `generate path line` |
| A hollow tube as a line | Yes `//line` [W1] | Yes `//line` [F15] | No [G-tools] | Not known |  |

### 3.5 Editing: moving and shaping

| Feature | WorldEdit | FAWE | Axiom | BuildPali | Notes |
|---|---|---|---|---|---|
| Move | Yes `//move` [W1] | Yes `//move` [F15] | Yes [A9] | Yes · CMD-EDIT-12 |  |
| Choose the block left behind | Yes [W1] | Yes `//move` [F15] | No [G-paste] | No · CMD-EDIT-12 | The old place is always emptied |
| Repeat side by side | Yes `//stack` [W1] | Yes `//stack` [F15] | Yes [A12] | Yes · CMD-EDIT-13 |  |
| Repeat with a gap in blocks | Yes [W1] | Yes `//stack` [F15] | Not known | Partly · CMD-OPT-05 | Use `for=` with `edit clone` |
| Copy and keep the original | Partly `//stack` [W1] | Partly `//stack` [F15] | Yes [A35] | Yes · CMD-EDIT-14 |  |
| Move and stack diagonally or by any distance (x,y,z) | Yes [W1] | No [F15] | Yes [A12] | No · CMD-DIR-02 | With the gizmo you can move along the three axes one after another |
| Move without air | Yes [W1] | Yes `//move` [F15] | Yes [A34] | Yes · CMD-EDIT-15 |  |
| Move entities too | Yes [W1] | Yes `//move` [F15] | Yes [A9] | Yes · CMD-EDIT-ENT-01 |  |
| Move biomes too | Yes [W1] | Yes `//move` [F15] | No [G-paste] | No · not in the command list |  |
| Move only what a mask matches | Yes [W1] | Yes `//move` [F15] | Not known | Partly · CMD-EDIT-02 | `mask=` limits where blocks may change, which is not the same |
| Move the selection too | Yes [W1] | Yes `//move` [F15] | Yes [A34] | Yes · CMD-EDIT-15 |  |
| Smear (drag and fill between) | No [W1] | No [F15] | Yes [A11] | Partly · CMD-EDIT-16 | Only roughly, by extruding a face |
| Push a face out | No [W1] | No [F15] | Yes [A76] | Yes · CMD-EDIT-16, GUI-03 |  |
| Cut a face in | No [W1] | No [F15] | Yes [A7] | Yes · CMD-EDIT-16 |  |
| Push a one-block-thick face without copying it | No [W1] | No [F15] | Yes [A76] | Not known |  |
| Rotate in place (90 degrees) | Partly `//rotate` [W1] | Partly `//rotate` [F15] | Yes [A9] | Yes · CMD-EDIT-17 | In WorldEdit: cut, rotate, paste |
| Rotate in place (any angle) | Partly [W1] | Partly `//rotate` [F15] | Yes [A34] | Yes · CMD-EDIT-17 |  |
| Flip in place | Partly `//flip` [W1] | Partly `//flip` [F15] | Yes [A9] | Yes · CMD-EDIT-17 |  |
| Copies around a vertical axis (revolve) | Yes `//revolve` [W1] | No [F15] | Yes [A78] | Yes · code only: `RevolveMath` | `edit revolve 6` goes around where you stand. New in WorldEdit 7.4, so not in the Fabric version for 1.21.1 [W@7.4.0] |
| Sweep around an axis (solid of revolution) | No [W1] | No [F15] | Yes [A78] | Yes · code only: `RevolveMath` | `edit revolve full` |
| Twist | Partly `//deform` [W1] | Partly `//deform` [F15] | Yes [A78] | Partly · CMD-EDIT-28 | Possible with a deform formula |
| Several copies at an even distance | Yes `//stack` [W1] | Yes `//stack` [F15] | Yes [A78] | Yes · CMD-OPT-05 | `for=` sets the distance |
| Deform by formula | Yes `//deform` [W1] | Yes `//deform` [F15] | Partly [A87] | Yes · CMD-EDIT-28 |  |
| Deform formula that reads the clipboard | Yes [W1] | No [F15] | Not known | No · not in the command list | New in WorldEdit 7.4, so not in the Fabric version for 1.21.1 [W@7.4.0] |
| Choose the formula's origin (world, placement, middle) | Yes [W1] | Yes `//deform` [F15] | Not known | Partly · code only: `DeformSelectionCommand` | There are `origin=true` and `raw=true`. What each origin means was not compared |
| Shatter (gaps between pieces) | No [W1] | Yes `/brush shatter` [F15] | Yes [A80] | Yes · `/bp edit shatter` |  |
| Distort with noise | No [W1] | No [F15] | Yes [A75] | Yes · `/bp edit distort` |  |
| Rebuild as an animation | No [W1] | Partly [F12] | Yes [A@2.8.1] | Yes · GS-AREA-04 | In FAWE, a setting that slows down placing |

### 3.6 Editing: terrain and nature

| Feature | WorldEdit | FAWE | Axiom | BuildPali | Notes |
|---|---|---|---|---|---|
| Smooth | Yes `//smooth` [W1] | Yes `//smooth` [F15] | Yes [A81] | Yes · CMD-EDIT-20 |  |
| Choose the blocks smoothing uses | Yes [W1] | Yes `//smooth` [F15] | Yes [A47] | Partly · CMD-EDIT-02 | `mask=` only limits which blocks change |
| Keep the number of blocks when smoothing | No [W1] | Not known | Yes [A81] | Yes · BRG-SMOOTH-02 |  |
| Smooth caves and overhangs in 3D too | No [W24] | Not known | Not known | Yes · BRG-SMOOTH-04 | WorldEdit smooths by height |
| Smooth snow layers | Yes `//snowsmooth` [W1] | Yes `//snowsmooth` [F15] | Yes [A31] | Yes · CMD-EDIT-21 |  |
| Number of snow block layers under the snow | Yes [W1] | Yes `//snowsmooth` [F15] | Not known | Partly · CMD-EDIT-21 | Only the highest number of layers can be set |
| Raise and lower the whole ground | Partly `/brush raise` [W1] | Partly [F15] | Yes [A71] | Yes · CMD-EDIT-RAISE-01 |  |
| Slope the edge when raising | No [W1] | Not known | Yes [A71] | Yes · CMD-EDIT-RAISE-01 |  |
| Level the selection to one height | No [W1] | No [F15] | Yes [A71] | Yes · `/bp edit flatten` |  |
| Make a slope between two points | No [W1] | No [F15] | Yes [A73] | Yes · CMD-GEN-SLOPE-01 |  |
| Cone-shaped slope | No [W1] | No [F15] | Yes [A73] | No · not in the command list |  |
| Erode / dilate | Yes `/brush erode` [W1] | Yes `/brush erode` [F15] | Yes [A59] | Yes · CMD-EDIT-TERRAIN-01 |  |
| Raise and lower the ground by noise | Partly [W22] | Partly `//deform` [F15] | Partly [A75] | Yes · CMD-EDIT-NOISE-01 |  |
| Drop floating blocks | Partly `/brush gravity` [W1] | Yes `//fall` [F15] | Yes [A31] | Yes · CMD-EDIT-22 |  |
| Regenerate the original terrain | Yes `//regen` [W1] | Yes `//regen` [F15] | No [A31] | Yes · CMD-EDIT-25 |  |
| Regenerate with another seed | Yes [W1] | Yes `//regen` [F15] | No [A31] | No · CMD-EDIT-25 |  |
| Regenerate biomes too | Yes [W1] | Yes `//regen` [F15] | No [A31] | No · not found in the code |  |
| Regenerate with a chosen biome | No `//regen` [W1] | Yes [F15] | No [A31] | No · not in the command list |  |
| Regenerate into the clipboard | Yes [W1] | No [F15] | No [A31] | No · not in the command list | New in WorldEdit 7.4, so not in the Fabric version for 1.21.1 [W@7.4.0] |
| Make a forest | Yes `//forest` [W1] | Yes `//forest` [F15] | Partly [A65] | Yes · CMD-EDIT-19 |  |
| Plant flowers and grass | Yes `//flora` [W1] | Yes `//flora` [F15] | Partly [A87] | Yes · CMD-EDIT-19 |  |
| Cover with snow, thaw, turn to grass | Yes `/thaw` [W1] | Yes `/thaw` [F15] | Partly [A31] | Yes · CMD-EDIT-18 |  |
| Several layers of snow | Yes [W1] | Yes `/snow` [F15] | Yes [A31] | No · CMD-EDIT-18 | One layer only |
| Pumpkin patches | Yes `/pumpkins` [W1] | Yes `/pumpkins` [F15] | No [G-menu] | Yes · CMD-NEAR-07 |  |
| Veins of one ore | No [W1] | Yes `//ore` [F15] | No [G-menu] | Yes · CMD-EDIT-ORE-01 |  |
| All ores | No [W1] | Yes `//ores` [F15] | No [G-menu] | Yes · CMD-EDIT-ORES-01 |  |
| Set height and rarity for each ore | No [W1] | Yes [F15] | No [G-menu] | No · CMD-EDIT-ORE-01 |  |
| Caves | No [W1] | Yes `//caves` [F15] | Yes [A87] | Yes · CMD-EDIT-CAVES-01 |  |
| Set the caves' size, height and clusters | No [W1] | Yes [F15] | No [G-menu] | No · CMD-EDIT-CAVES-01 | Density and seed only |
| Repaint by shading | No [W1] | Partly `#anglecolor` [F17] | Yes [A31] | Partly · `/bp edit autoshade` | Axiom has sun angle, ambient occlusion, reflections and dithering. BuildPali has one light direction and a palette |
| Lay out blocks in a color space | No [W1] | No [F15] | Yes [A31] | No · not in the command list |  |

### 3.7 Water and updates

| Feature | WorldEdit | FAWE | Axiom | BuildPali | Notes |
|---|---|---|---|---|---|
| Remove water | Yes `//drain` [W1] | Yes `//drain` [F15] | Yes [A31] | Yes · CMD-NEAR-01 |  |
| Take the water out of waterlogged blocks | Yes [W1] | Yes `//drain` [F15] | Yes [A31] | Partly · code only: `FluidBrush` | Only with the liquid brush on screen |
| Remove water plants too | No `//drain` [W1] | Yes [F15] | Yes [G-run] | No · not found in the code |  |
| Fill an area with water and waterlog blocks | Partly [W16] | Partly `//set` [F15] | Yes [A31] | Partly · code only: `FluidBrush` | Only with a brush |
| Make flowing water and lava still | Yes `/fixwater` [W1] | Yes `/fixwater` [F15] | Not known | Yes · CMD-NEAR-01 |  |
| Water flow brush (length, quality) | No [W1] | No [F15] | Yes [A69] | Partly · code only: `FluidBrush` | Only fills and drains a ball |
| Fill by pouring water | Partly `//fillr` [W1] | Partly `//fillr` [F15] | Yes [A68] | Partly · CMD-NEAR-02 |  |
| Put out fire | Yes `/extinguish` [W1] | Yes `/extinguish` [F15] | No [G-tools] | Yes · CMD-NEAR-04 |  |
| Fill holes (downward) | Yes `//fill` [W1] | Yes `//fill` [F15] | Yes [A68] | Yes · CMD-NEAR-02 |  |
| Fill in other directions | No `//fill` [W1] | Yes [F15] | Yes [A68] | No · CMD-NEAR-02 |  |
| Fill connected holes | Yes `//fillr` [W1] | Yes `//fillr` [F15] | Yes [A68] | Yes · CMD-NEAR-02 |  |
| Fix connections between blocks | Yes `//update` [W1] | Yes `//fixblocks` [F15] | Yes [A31] | Yes · CMD-EDIT-23 |  |
| Apply only chosen updates | Yes `//update` [W1] | No [F15] | Partly [A@5.4.1] | Partly · CMD-EDIT-23 | Shapes and physics |
| Calculate light again | Yes `//update` [W1] | Yes `//fixlighting` [F15] | Yes [A@5.4.1] | Yes · CMD-EDIT-24 |  |
| Set light values directly (block, sky) | No [W1] | Yes `//setblocklight` [F15] | No [G-menu] | Yes · CMD-EDIT-24 |  |
| Clear light | No [W1] | Yes `//removelighting` [F15] | No [G-menu] | Yes · CMD-EDIT-24 |  |
| Place lights for a wanted brightness | No [W1] | No [F15] | No [G-menu] | Yes · CMD-EDIT-LIGHT-PLACE-01 |  |
| Find dark places | No [W1] | No [F15] | No [G-menu] | Yes · CMD-EDIT-LIGHT-DARK-01 |  |

### 3.8 Generating: shapes

| Feature | WorldEdit | FAWE | Axiom | BuildPali | Notes |
|---|---|---|---|---|---|
| Sphere | Yes [W1] | Yes [F15] | Yes [A64] | Yes · CMD-SHAPE-01 |  |
| A radius for each axis (ellipsoid) | Yes [W1] | Yes `//sphere` [F15] | Yes [A64] | Yes · CMD-SHAPE-01 |  |
| Raise so the bottom is where you place it | Yes [W1] | Yes `//sphere` [F15] | Yes [A64] | Partly · CMD-SHAPE-03 | Add the height yourself with `at=` |
| Cylinder | Yes [W1] | Yes [F15] | Yes [A64] | Yes · CMD-SHAPE-01 |  |
| Elliptic cylinder | Yes [W1] | Yes `//cyl` [F15] | Yes [A64] | Yes · CMD-SHAPE-06 |  |
| Tube (cylinder with a wall thickness) | No `//hcyl` [W1] | Yes [F15] | Yes [A64] | No · CMD-SHAPE-02 | A hollow cylinder is one block thick |
| Cone | Yes `//cone` [W1] | Yes `//cone` [F15] | Yes [A64] | Yes · CMD-SHAPE-01 |  |
| Thickness of a hollow cone | Yes [W1] | Yes `//cone` [F15] | Not known | No · CMD-SHAPE-02 |  |
| Pyramid | Yes `//pyramid` [W1] | Yes `//pyramid` [F15] | Yes [A64] | Yes · CMD-SHAPE-01 |  |
| Set a pyramid's height separately | No `//pyramid` [W1] | Not known | Yes [A64] | Yes · CMD-SHAPE-07 |  |
| Cuboid (by size) | Partly `//set` [W1] | Partly `//set` [F15] | Yes [A64] | Yes · CMD-SHAPE-01 |  |
| Torus | Partly `//generate` [W1] | Partly `//generate` [F15] | Yes [A64] | Yes · CMD-SHAPE-01 |  |
| Dome | Partly `//generate` [W1] | Partly `//generate` [F15] | Yes [A@5.1.0] | Yes · CMD-SHAPE-01 |  |
| Circle and disc | Yes `//cyl` [W1] | Yes `/brush circle` [F15] | Yes [A64] | Yes · CMD-SHAPE-01 |  |
| Blob (bumpy ball) | No [W1] | Yes `//blob` [F15] | Yes [A62] | Yes · `/bp generate blob` |  |
| Octahedron | Partly `//generate` [W1] | Partly `//generate` [F15] | Yes [A64] | No · not in the command list | Possible with a formula |
| Superellipsoid (box with round edges) | Partly `//generate` [W1] | Partly `//generate` [F15] | Yes [A64] | No · not in the command list | Possible with a formula |
| Dodecahedron, icosahedron | Partly `//generate` [W1] | Partly `//generate` [F15] | Yes [A64] | No · not in the command list |  |
| Regular polygon | Partly `//generate` [W1] | Partly `//generate` [F15] | Yes [A64] | No · not in the command list |  |
| Superellipse | Partly `//generate` [W1] | Partly `//generate` [F15] | Yes [A64] | No · not in the command list |  |
| Spiral | Partly `//generate` [W1] | Partly `//generate` [F15] | Yes [A64] | No · not in the command list |  |
| Cut shapes (half a ball and so on) | Partly `//generate` [W1] | Partly `//generate` [F15] | Yes [A@5.1.0] | Partly · CMD-SHAPE-01 | Only the dome is separate; cut the others with `mask=y(..)` |
| Shapes that melt together (metaballs) | No [W1] | No [F15] | Yes [A64] | No · not in the command list |  |
| Hollow shapes | Yes `//hsphere` [W1] | Yes `//hsphere` [F15] | Yes [A64] | Yes · CMD-SHAPE-02 |  |
| Place at coordinates | Partly `/placement` [W1] | No [F15] | Not known | Yes · CMD-SHAPE-03 |  |
| Lay shapes on their side (direction) | No `//cyl` [W1] | No `//cyl` [F15] | Yes [A64] | Yes · CMD-SHAPE-05 |  |
| Tilt shapes by any angle | No [W1] | No [F15] | Yes [A64] | Yes · CMD-OBJECT-19 |  |
| Size by diameter (even widths) | No [W1] | Not known | Yes [A64] | Yes · CMD-SHAPE-10 |  |
| Sizes with decimals | Yes [S6] | Not known | Yes [A@5.1.0] | Not known |  |
| Place without replacing existing blocks | Yes `/gmask` [W1] | Yes `//gmask` [F15] | Yes [A64] | Yes · `/bp mask set` |  |
| Shapes you can still change after placing | No [W1] | No [F15] | Not known | Yes · CMD-OBJECT-19 |  |
| Build by formula | Yes `//generate` [W1] | Yes `//generate` [F15] | Yes [A87] | Yes · CMD-EDIT-GENERATE-01 |  |
| Let the formula choose the block too | Yes [W18] | Yes `//generate` [F15] | Yes [A87] | No · CMD-EDIT-GENERATE-01 | The formula only decides whether a block is placed |
| Set biomes by formula | Yes `//generatebiome` [W1] | Yes `//generatebiome` [F15] | Not known | No · not in the command list | Only around a point or for the selection |

### 3.9 Generating: lines and surfaces

| Feature | WorldEdit | FAWE | Axiom | BuildPali | Notes |
|---|---|---|---|---|---|
| Smooth curve | Yes `//curve` [W1] | Yes `//curve` [F15] | Yes [A61] | Yes · CMD-GEN-CURVE-01 |  |
| Catenary (hanging line) | No [W1] | Yes `/brush catenary` [F15] | Yes [A61] | Yes · `/bp tool brush catenary` |  |
| Catenary curving upward | No [W1] | Not known | Yes [A61] | No · not in `CatenaryBrush` |  |
| Bézier curve | No [W1] | No [F15] | Yes [A61] | Partly · `/bp generate path surface` | Only for surfaces |
| Close into a ring | Partly `//curve` [W1] | Partly `//curve` [F15] | Yes [A61] | Partly · `/bp generate path point` | Add the first point again |
| A different thickness at each point | No [W1] | No [F15] | Yes [A61] | Partly · CMD-GEN-CURVE-02 | Width at the start and end (`width=7..3`). Not at points between |
| A different block at each point (mixed between) | No [W1] | No [F15] | Yes [A61] | Partly · CMD-GEN-CURVE-03 | `gradient(path,...)` mixes evenly along the path, not by point |
| Smooth with stairs and slabs | No [W1] | No [F15] | Yes [A61] | Yes · CMD-GEN-CURVE-02 |  |
| Flat path | No [W1] | Not known | Yes [A61] | Yes · CMD-GEN-CURVE-02 |  |
| Place the clipboard along a path | No [W1] | Yes `/brush sweep` [F15] | Yes [A61] | Yes · `/bp tool brush sweep` |  |
| Drop the path to the ground | No [W1] | No [F15] | Yes [A61] | Yes · CMD-GEN-CURVE-02 | `ground=true` |
| Move points with a gizmo | No [W1] | No [F15] | Yes [A61] | Not known |  |
| Line that follows the ground | No [W1] | Yes `/brush surfacespline` [F15] | Not known | Yes · `/bp tool brush surfacespline` |  |
| Surface from points: flat | No [W1] | No [F15] | Yes [A60] | Yes · `/bp generate path surface` |  |
| Surface from points: smooth | No [W1] | No [F15] | Yes [A60] | Yes · `/bp generate path surface` |  |
| Surface from points: Bézier | No [W1] | No [F15] | Yes [A60] | Yes · `/bp generate path surface` |  |
| Surface from points: points in no order | No [W1] | No [F15] | Yes [A60] | Yes · `/bp generate path surface` |  |
| Convex body around points | Partly [W25] | Partly `//sel` [F15] | Yes [A60] | Partly · SELG-POLY-02 | Make a convex selection, then fill it |
| Triangle strips and fans | No [W1] | No [F15] | Yes [A60] | No · not in the command list |  |
| Spikes along a path | No [W1] | No [F15] | Yes [A@5.0.0] | Partly · `/bp near sculpt spike` | In one place, not along a path |

### 3.10 Generating: nature and images

| Feature | WorldEdit | FAWE | Axiom | BuildPali | Notes |
|---|---|---|---|---|---|
| Vanilla features | Yes `//feature` [W1] | Yes `//feature` [F15] | No [G-menu] | Yes · GEN-09 |  |
| Vanilla structures | Yes `//structure` [W1] | Yes `//structure` [F15] | No [G-menu] | Yes · GEN-09 |  |
| Forest around you | Yes `/forestgen` [W1] | Yes `/forestgen` [F15] | No [G-menu] | Yes · CMD-NEAR-07 |  |
| Trees with a shape of your own | No [W1] | No [F15] | No [G-menu] | Yes · CMD-GEN-07 |  |
| New terrain by noise | Partly `//generate` [W1] | Partly `//generate` [F15] | Yes [A87] | Yes · CMD-TERRAIN-02 |  |
| Ground from a heightmap image | Partly `/brush heightmap` [W1] | Yes `/brush height` [F15] | Yes [A71] | Yes · CMD-GEN-03 | In WorldEdit only with a brush |
| Images as blocks | No [W1] | Yes `//image` [F15] | No [A29] | Yes · CMD-GEN-09 |  |
| Load an image from a URL | No [W1] | Yes [F15] | Yes [A93] | No · CMD-GEN-09 | In Axiom only for annotations |
| Dithering for images | No [W1] | Partly [F15] | No [A29] | Yes · CMD-GEN-10 |  |
| Choose the blocks for an image | No [W1] | Yes `//gtexture` [F15] | No [A29] | Yes · CMD-GEN-11 |  |
| Map art (flat and stepped) | No [W1] | No [F15] | No [A29] | Yes · CMD-GEN-12 |  |
| Text: built-in font | No [W1] | No [F15] | Yes [A66] | Yes · GUI-10, `/bp generate text` |  |
| Text: font file (TTF) | No [W1] | No [F15] | Yes [A66] | Partly · code only: `BlockTextPlacer` | In the code, but without a specification |
| Text: smooth with stairs and slabs | No [W1] | No [F15] | Yes [A66] | No · not in `BlockText` |  |
| Maze | No [W1] | No [F15] | No [G-menu] | Yes · CMD-GEN-MAZE-01 |  |
| Maze: several floors, exits, difficulty | No [W1] | No [F15] | No [G-menu] | Yes · CMD-GEN-MAZE-06, CMD-GEN-MAZE-11 |  |
| Decorate with crops and ornaments | No [W1] | No [F15] | Yes [A87] | Yes · `/bp near dress crops` |  |

### 3.11 Clipboard

| Feature | WorldEdit | FAWE | Axiom | BuildPali | Notes |
|---|---|---|---|---|---|
| Copy | Yes `//copy` [W1] | Yes `//copy` [F15] | Yes [A35] | Yes · CLG-COPY-01 |  |
| With entities | Yes [W1] | Yes `//copy` [F15] | Yes [A35] | Yes · CLG-COPY-04 |  |
| With biomes | Yes [W1] | Yes `//copy` [F15] | No [G-paste] | Yes · CMD-CLIP-12 |  |
| Copy only what a mask matches | Yes [W1] | Yes `//copy` [F15] | No [G-paste] | Yes · `/bp clipboard copy` | Add `mask=` |
| Set the copy's origin to the bottom middle | No `//copy` [W1] | Yes [F15] | Not known | No · CMD-CLIP-01 | Always the lowest corner |
| Set the origin to where you stand | Yes [W12] | Yes `//copy` [F15] | No [G-paste] | Yes · CLG-PASTE-07 |  |
| A copy that is read when pasted | No [W1] | Yes `//lazycopy` [F15] | No [G-paste] | Yes · CMD-CLIP-02 |  |
| Move and paste at once without copying | No [W1] | Yes `//place` [F15] | Yes [A35] | Yes · CMD-EDIT-14 |  |
| Cut | Yes `//cut` [W1] | Yes `//cut` [F15] | Yes [A35] | Yes · CLG-CUT-01 |  |
| Block left where it was cut | Yes [W1] | Yes `//cut` [F15] | No [G-paste] | Yes · `/bp clipboard cut` | Add `fill=` |
| Paste | Yes `//paste` [W1] | Yes `//paste` [F15] | Yes [A38] | Yes · CLG-PASTE-01 |  |
| Paste without air | Yes [W1] | Yes `//paste` [F15] | Yes [A34] | Yes · CLG-PASTE-02 |  |
| Include structure void blocks | Yes [W1] | Not known | No [G-paste] | No · not in the command list |  |
| Paste at the original place | Yes [W1] | Yes `//paste` [F15] | Not known | Yes · CMD-CLIP-05 |  |
| Select where it was pasted | Yes [W1] | Yes `//paste` [F15] | Yes [A34] | Yes · CMD-CLIP-05 |  |
| Only select, without pasting | Yes [W1] | Yes `//paste` [F15] | No [G-paste] | Yes · CMD-CLIP-12 |  |
| Paste entities | Yes [W1] | Yes `//paste` [F15] | Yes [A34] | Yes · CLG-COPY-04 |  |
| Paste biomes | Yes [W1] | Yes `//paste` [F15] | No [G-paste] | Yes · CMD-CLIP-12 |  |
| Mask on the source when pasting | Yes [W1] | Yes `//paste` [F15] | No [G-paste] | Yes · `/bp mask source` | Set separately with `mask source` |
| Remove entities where you paste | No `//paste` [W1] | Yes [F15] | No [G-paste] | No · not in the command list |  |
| Keep existing blocks | Yes `/gmask` [W1] | Yes `//gmask` [F15] | Yes [A34] | Yes · `/bp mask set` |  |
| Combine overlapping blocks (two slabs and so on) | No [W1] | No [F15] | Yes [A34] | No · not in the command list |  |
| Settle onto the ground | No [W1] | No [F15] | Yes [A34] | Yes · CMD-CLIP-13 | Optionally fill each gap with the material below it |
| Preview of the blocks before placing | No [W1] | No [F15] | Yes [A38] | Yes · CLIP-07 |  |
| Adjust the preview with a gizmo | No [W1] | No [F15] | Yes [A34] | Not known |  |
| Place and keep holding it | Yes `//paste` [W1] | Yes `//paste` [F15] | Yes [A34] | Yes · CLG-PASTE-01 |  |
| Rotate by 90 degrees (three axes) | Yes [W1] | Yes `//rotate` [F15] | Yes [A34] | Yes · CLG-ROT-01 |  |
| Rotate by any angle | Partly [W1] | Partly `//rotate` [F15] | Yes [A34] | Yes · CLG-ROT-02 |  |
| Rotation method: shear that keeps the number of blocks | No [W1] | No [F15] | No [A34] | Yes · CLG-ROT-02 |  |
| Rotation method: RotSprite | No [W1] | No [F15] | Yes [A34] | No · not in the command list |  |
| Flip | Yes `//flip` [W1] | Yes `//flip` [F15] | Yes [A34] | Yes · CLG-FLIP-01 |  |
| Resize (by a factor) | No [W1] | Partly `#scale` [F20] | Yes [A34] | Yes · CLG-SCALE-01 |  |
| Smooth 2x and 3x (Scale2x, 3x) | No [W1] | No [F15] | Yes [A34] | No · not in the command list |  |
| Empty the clipboard | Yes `/clearclipboard` [W1] | Yes `/clearclipboard` [F15] | Yes [A38] | Yes · CLG-CLEAR-01 |  |
| Clipboard history with several entries | No [W1] | Partly [F15] | No [G-paste] | Yes · CLG-HIST-02 |  |
| Undo clipboard transforms | No [W14] | Not known | Not known | Yes · CLG-HIST-01 |  |
| Hollow or fill the clipboard | No [W1] | No [F15] | No [G-paste] | Yes · CLG-APPLY-01, CLG-APPLY-02 |  |
| Give the clipboard to someone else | No [W1] | No [F15] | Partly [A4] | Yes · `/bp clipboard share` |  |
| Clipboard still there after a restart | No [W17] | Yes [F12] | No [G-paste] | No · CLG-OWN-01 |  |
| Take it to another world | Partly [W17] | Not known | Partly [G-paste] | Not known |  |

### 3.12 Schematic files

| Feature | WorldEdit | FAWE | Axiom | BuildPali | Notes |
|---|---|---|---|---|---|
| Read: Sponge .schem | Yes [W12] | Yes [F10] | Yes [A29] | Yes · CMD-SCHEM-02 |  |
| Write: Sponge .schem | Yes `/schematic save` [W1] | Yes `/schematic save` [F15] | Yes [A29] | Yes · CMD-SCHEM-04 |  |
| Read: older .schematic | Yes [S7] | Yes [IF109] | Yes [A29] | Yes · SCH-03 |  |
| Read: Litematica .litematic | No [IW1287] | No [F@2.11.1] | Yes [A@4.6.2] | Yes · ADM-MOD-02 |  |
| Write: Litematica .litematic | No [IW1287] | Not known | Not known | No · CMD-SCHEM-04 |  |
| Read: vanilla structure .nbt | No [S7] | Not known | Not known | Yes · CMD-SCHEM-01 |  |
| Write: vanilla structure .nbt | No [S7] | Yes [F@2.11.0] | Yes [A29] | Yes · CMD-SCHEM-01 |  |
| Axiom blueprint .bp | No [S7] | Not known | Yes [A4] | No · CMD-SCHEM-02 |  |
| Selection to CSV | No [W1] | No [F15] | Yes [A29] | No · not in the command list |  |
| 3D file to view on the web (.html) | No [W1] | No [F15] | No [A29] | Yes · code only: `Web3DViewerExporter` | Checked only in the code |
| Model file (JSON) | No [W1] | No [F15] | Partly [A@4.4.0] | No · not in the command list | Added in Axiom 3.0 and removed in 4.4 |
| Export for older game versions | No [S7] | Not known | Yes [A29] | No · not in the command list | Needs a commercial license |
| Save, list, delete | Yes `/schematic list` [W1] | Yes `/schematic list` [F15] | Yes [A4] | Yes · SCH-01 |  |
| Sort by date | Yes [W1] | Yes `/schematic list` [F15] | Not known | No · not found in the code |  |
| Filter and search by name | No [S8] | Yes [F15] | Yes [A4] | Yes · SCH-05 |  |
| Folders | Yes [W12] | Yes `/schematic move` [F15] | Yes [A4] | Yes · `/bp schematic move` |  |
| Tags and author | No [W1] | No [F15] | Yes [A4] | No · not found in the code |  |
| Thumbnails | No [W1] | No [F15] | Yes [A4] | Yes · SCH-05 |  |
| Load a whole folder and place at random | No [W1] | Yes `/schematic loadall` [F15] | Yes [A65] | Yes · `/bp schematic loadall` |  |
| Random rotation when loading | No [W1] | Yes [F15] | Yes [A65] | No · not found in the code |  |
| Share over the internet | Yes `/schematic share` [W1] | Yes [F15] | No [G-menu] | No · FEATURES |  |
| Load directly from a URL | No [W1] | Yes [F15] | No [G-menu] | No · FEATURES |  |
| Exchange as a text code | No [W1] | No [F15] | Not known | Yes · CMD-SCHEM-05 |  |
| Shared library on the server | Yes `/schematic list` [W1] | Yes [F15] | Yes [A4] | Yes · CMD-SCHEM-01 | Everyone uses one folder on the server |
| A folder for each player | No [S8] | Yes [F12] | Not known | No · not found in the code |  |
| List of materials needed | No [W1] | No [F15] | Partly [G-sel] | Yes · CMD-SCHEM-06 |  |
| Check a build against the schematic | No [W1] | No [F15] | No [G-menu] | Yes · CMD-SCHEM-07 |  |
| Keep container contents and sign text | Yes [W16] | Yes [F17] | Yes [A@1.5.0] | Yes · SCH-04 |  |

### 3.13 Undo and history

| Feature | WorldEdit | FAWE | Axiom | BuildPali | Notes |
|---|---|---|---|---|---|
| Undo and redo | Yes `/undo` [W1] | Yes `/undo` [F15] | Yes [A28] | Yes · CMD-HISTORY-01 |  |
| Several times at once | Yes [W1] | Yes `/undo` [F15] | Yes [A39] | Yes · CMD-HISTORY-02 |  |
| Undo someone else's edits | Yes [W1] | Yes `//history rollback` [F15] | No [G-hist] | Yes · CMD-HISTORY-04 |  |
| How many are remembered by default | Yes [W14] | Not known | Not known | Yes · CMD-HISTORY-15 | WorldEdit 15, BuildPali 20 |
| History kept after a restart | No [W17] | Yes [F12] | Partly [A39] | Yes · ADM-CFG-06 | In Axiom only with a commercial license |
| See the history list | No [W1] | Yes `//history list` [F15] | Yes [A39] | Yes · HIS-03 |  |
| Search by time and radius | No [W1] | Yes `//history find` [F15] | No [G-menu] | Yes · HIS-03 |  |
| Click in the history to go to that point | No [W1] | Not known | Yes [A39] | Yes · HIS-03 |  |
| Blocks changed by one edit | No [W1] | Yes `//history distr` [F15] | Partly [A39] | Partly · `/bp history distribution` |  |
| Roll back by player, time, radius | No [W1] | Yes `//history rollback` [F15] | No [G-menu] | Yes · HIS-04 |  |
| Apply again what was rolled back | No [W1] | Yes `//history restore` [F15] | No [G-menu] | Yes · `/bp history rerun` |  |
| Undo leaves blocks others changed later | No [S9] | Not known | No [G-hist] | Yes · CMD-HISTORY-03 | WorldEdit writes the old blocks without looking at what is there now |
| Click a block to see who changed it | No [W1] | Yes `/tool inspect` [F15] | No [G-menu] | No · not in the command list | `history find` searches around a place |
| Import history | No [W1] | Yes `//history import` [F15] | No [G-menu] | No · FEATURES |  |
| Branches (the old branch stays when you edit after undoing) | No [S10] | Not known | No [G-hist] | Yes · `/bp history branch list` |  |
| Group several edits into one | No [W1] | No [F15] | No [G-menu] | Yes · `/bp history compound start` |  |
| Restore only a chosen area from a world backup | Yes [W26] | Yes `/restore` [F15] | No [G-menu] | No · CMD-HISTORY-SNAPSHOT-01 | BuildPali's snapshots are areas saved earlier |
| Biomes and entities from the backup too | No `/restore` [W1] | Yes [F15] | No [G-menu] | No · not in the command list |  |
| Save an area as a snapshot | No [W26] | No [F15] | No [G-menu] | Yes · CMD-HISTORY-SNAPSHOT-01 |  |
| Undo an edit in progress | Not known | Not known | Not known | Yes · NF-03 |  |
| Undo selection, clipboard and tools separately | No [W14] | No [F15] | No [G-hist] | Yes · CMD-HISTORY-02 |  |

### 3.14 Patterns (what to place)

| Feature | WorldEdit | FAWE | Axiom | BuildPali | Notes |
|---|---|---|---|---|---|
| Block and state | Yes [W16] | Yes `//set` [F15] | Yes [A37] | Yes · CMD-PAT-01 |  |
| NBT on a block | Yes [W16] | Yes [F17] | Not known | Yes · CMD-PAT-16 |  |
| Numbering inside NBT values | No [S5] | No [F17] | Not known | Yes · CMD-PAT-16 |  |
| Random values inside NBT (fixed by a seed) | No [S5] | No [F17] | Not known | Yes · CMD-PAT-16 |  |
| Text on signs | Yes [W16] | Not known | Not known | Yes · CMD-PAT-18 |  |
| Head skin by name | Yes [W16] | Not known | Not known | Partly · CMD-PAT-16 | Write it as NBT. `//set` of `we_compat` takes `player_head\|name` |
| Mob in a spawner | Yes [W16] | Yes [F@2.12.3] | Not known | Partly · CMD-PAT-16 | Write it as NBT |
| Mix (commas) | Yes [W16] | Yes `//set` [F15] | Yes [A43] | Yes · CMD-PAT-01 |  |
| Mix by weight | Yes [W16] | Yes `//set` [F15] | Partly [G-tools] | Yes · CMD-SEED-01 |  |
| Mix with exact numbers | No [S5] | No [F17] | No [G-tools] | Yes · CMD-PAT-14 |  |
| Pick one for the whole edit | No [S5] | No [F17] | No [G-tools] | Yes · CMD-PAT-13 |  |
| Scatter with a minimum distance | No [S5] | Partly `/brush scatter` [F15] | Yes [A65] | Yes · CMD-PAT-19 | In Axiom, when stamping blueprints |
| Block in your hand | Yes [W16] | Yes [F17] | Yes [A37] | Yes · CMD-PAT-03 |  |
| Block in your offhand | Yes [W16] | Yes [F17] | No [G-tools] | Yes · CMD-PAT-03 | `offhand()` |
| Hotbar slot by number | No [F17] | Yes [F17] | No [G-tools] | Yes · CMD-PAT-27 | `slot(number)` |
| Random from the whole hotbar | No [F17] | Yes `#hotbar` [F17] | No [G-tools] | Yes · CMD-SEED-01 |  |
| Block at the first corner | Yes [W16] | Not known | No [G-tools] | Yes · CMD-PAT-03 | `pos1()` |
| Random from a tag | Yes [W16] | Yes `//set` [F15] | Partly [A43] | Yes · MP-02 |  |
| Random states | Yes [W16] | Yes `//set` [F15] | No [G-tools] | Yes · CMD-SEED-01 |  |
| Random from a tag, with random states | Yes [W16] | Not known | No [G-tools] | Yes · code only: `PatternFunctions` | `anystate(#tag)` |
| Change only states | Yes [W16] | Yes [IF501] | Not known | Yes · `/bp near state` |  |
| Change only the kind (keep the state) | Yes [W16] | Yes `#typeswap` [F17] | Yes [A86] | Yes · CMD-EDIT-27 |  |
| Change the kind by regular expression | No [F17] | Yes [F17] | No [G-tools] | No · not in the command list |  |
| Leave the block | Partly `#existing` [W15] | Yes `#existing` [F17] | Yes [A64] | Yes · CMD-PAT-03 |  |
| Clipboard as tiles | Yes [W16] | Yes `#clipboard` [F17] | Yes [A86] | Yes · CMD-PAT-03 |  |
| Shift the clipboard tiles | Yes [W16] | Yes `#offset` [F17] | Not known | Yes · CMD-PAT-03 |  |
| The whole clipboard at every block | No [F17] | Yes `#fullcopy` [F17] | Partly [A65] | No · FEATURES | For something similar, the scatter clipboard brush |
| Biome as a pattern | No [F17] | Yes `#biome` [F17] | No [G-menu] | Yes · CMD-PAT-03 |  |
| Different patterns by mask | No [F17] | Yes `#mask` [F17] | Yes [A87] | Yes · `/bp edit set`, code only: `PatternFunctions` |  |
| Change each block once per stroke | No [F17] | Yes `#buffer` [F17] | Not known | Yes · code only: `PatternFunctions` |  |
| Change one block per column | No [F17] | Yes `#buffer2d` [F17] | No [G-tools] | Yes · code only: `PatternFunctions` |  |
| Take the block from another place | No [F17] | Yes `#offset` [F17] | Partly [A87] | Yes · MP-04 |  |
| Take a random one from around | No [F17] | Yes `#spread` [F17] | Partly [G-tools] | Yes · MP-04 |  |
| Take only solid ones from around | No [F17] | Yes `#solidspread` [F17] | Not known | Yes · code only: `PatternFunctions` |  |
| Spread along the surface | No [F17] | Yes `#surfacespread` [F17] | Not known | Yes · code only: `PatternFunctions` |  |
| Anchor to the first click | No [F17] | Yes `#relative` [F17] | Yes [A86] | Yes · code only: `PatternFunctions` |  |
| Ignore an axis | No [F17] | Yes `#!x` [F17] | No [G-tools] | Yes · code only: `PatternFunctions` |  |
| Place in turn | No [F17] | Yes `#linear` [F17] | No [G-tools] | Yes · MP-04 |  |
| Repeat by position (2D, 3D) | No [F17] | Yes `#linear2d` [F17] | Partly [G-tools] | Yes · code only: `PatternFunctions` |  |
| Noise: simplex | No [F17] | Yes `#simplex` [F17] | Yes [A85] | Yes · CMD-PAT-20 |  |
| Noise: Perlin | No [F17] | Yes `#perlin` [F17] | No [G-tools] | Yes · CMD-PAT-20 |  |
| Noise: ridged | No [F17] | Yes `#rmf` [F17] | No [G-tools] | Yes · code only: `PatternFunctions` |  |
| Noise: Voronoi | No [F17] | Yes `#voronoi` [F17] | Yes [A85] | Yes · code only: `PatternFunctions` |  |
| Noise: Worley, metaballs, white noise | No [S5] | No [F17] | Yes [A85] | No · not in `PatternFunctions` |  |
| Noise: octaves, strength, warping | No [S5] | No [F17] | Yes [A85] | No · not in `NoiseFunctions` | Fixed at six octaves |
| Noise: a different size on each axis | No [S5] | No [F17] | Yes [A85] | No · not found in the code |  |
| Noise seed | No [S5] | No [F17] | Yes [A85] | Yes · CMD-PAT-20 |  |
| Block closest to a color | No [F17] | Yes `#color` [F17] | Yes [A13] | Yes · MP-05 |  |
| Mix by average color | No [F17] | Yes `#averagecolor` [F17] | Not known | Yes · code only: `PatternFunctions` |  |
| More or less saturated, lighter, darker | No [F17] | Yes `#lighten` [F17] | Not known | Yes · code only: `PatternFunctions` |  |
| Darker by slope | No [F17] | Yes `#anglecolor` [F17] | Partly [A31] | Yes · code only: `PatternFunctions` |  |
| Choose the blocks for color calculations | No [W1] | Yes `//gtexture` [F15] | Yes [A13] | Yes · `/bp mask texture` |  |
| Blend between two blocks by color | No [S5] | Partly `#linear` [F17] | Yes [A14] | Yes · code only: `GradientLadder` |  |
| Gradient: plane | No [S5] | Partly `#linear` [F17] | Yes [A83] | Yes · MP-05 |  |
| Gradient: sphere | No [S5] | No [F17] | Yes [A83] | Yes · code only: `GradientPattern` |  |
| Gradient: how it mixes (dithering) | No [S5] | No [F17] | Partly [A83] | Yes · CMD-PAT-21 |  |
| Gradient: interpolation (sharp, even, curved) | No [S5] | No [F17] | Yes [A83] | Yes · code only: `GradientPattern` |  |
| Gradient: fix both ends and paint several times | No [S5] | No [F17] | Yes [A83] | Not known |  |
| A different pattern by height | Partly [W15] | Partly `#mask` [F17] | Yes [A47] | Yes · CMD-PAT-09 |  |
| Paint naturally by slope and curvature | No [S5] | Partly `#angle` [F16] | Partly [A87] | Yes · CMD-PAT-10 |  |
| Avoid blocks that would not survive (sand over nothing and so on) | No [S5] | No [F17] | No [G-tools] | Yes · CMD-PAT-12 |  |
| Formula pattern | No [S5] | No [F17] | Yes [A87] | Yes · CMD-PAT-27 | The formula gives number IDs of 1.12 |
| Pattern functions of your own | No [S5] | No [F17] | Yes [A87] | Yes · CMD-PAT-04 |  |
| Save patterns by name | No [W1] | No [F15] | Yes [A43] | Yes · GS-PRESET-14 |  |

### 3.15 Masks (where to change)

| Feature | WorldEdit | FAWE | Axiom | BuildPali | Notes |
|---|---|---|---|---|---|
| Block and state | Yes [W15] | Yes `//gmask` [F15] | Yes [A47] | Yes · CMD-MASK-02 |  |
| Tag | Yes [W15] | Yes `//gmask` [F15] | Not known | Yes · CMD-MASK-02 |  |
| State only (any block) | Yes [W15] | Yes `//gmask` [F15] | Not known | Yes · CMD-MASK-02 |  |
| Or | Partly [W15] | Yes [F16] | Yes [A47] | Yes · CMD-MASK-02 | WorldEdit's comma only joins blocks |
| And | Yes [W15] | Yes [F16] | Yes [A47] | Yes · CMD-MASK-02 |  |
| Not | Yes [W15] | Yes [F16] | Yes [A47] | Yes · CMD-MASK-02 |  |
| Brackets | No [W15] | Partly [F16] | Yes [A47] | Yes · CMD-MASK-02 |  |
| Blocks that are not air | Yes `#existing` [W15] | Yes `#existing` [F17] | Partly [A47] | Yes · CMD-MASK-04 |  |
| Solid blocks | Yes `#solid` [W15] | Yes `//gmask` [F15] | Yes [A92] | Yes · CMD-MASK-04 |  |
| Full blocks | Yes `#fullcube` [W15] | No [F16] | No [G-mask] | Yes · code only: `MaskFunctions` | `fullcube()`. New in WorldEdit 7.4, so not in the Fabric version for 1.21.1 [W@7.4.0] |
| Air and liquids | Partly [W15] | Yes `#liquid` [F16] | Not known | Yes · CMD-MASK-04 |  |
| Groups: ores, logs, leaves, natural blocks | Partly `##<tag>` [W15] | Partly [F16] | No [G-mask] | Yes · CMD-MASK-04 |  |
| Blocks in the hotbar | No [W15] | Yes `#hotbar` [F16] | No [G-mask] | Yes · CMD-MASK-04 |  |
| Block names by regular expression | No [W15] | Yes [F16] | No [G-mask] | Yes · CMD-MASK-06 |  |
| The block above or below | Yes [W15] | Yes `//gmask` [F15] | Yes [A47] | Yes · CMD-MASK-04 |  |
| A block at any offset | Partly [W15] | Yes `#offset` [F16] | Yes [A47] | Yes · CMD-MASK-04 |  |
| Touching blocks (six sides) | Yes [W15] | Yes [F16] | Yes [A47] | Yes · CMD-MASK-07 | New in WorldEdit 7.4, so not in the Fabric version for 1.21.1 [W@7.4.0] |
| Only the four sides | No [W15] | Yes [F16] | Yes [A47] | Yes · CMD-MASK-07 |  |
| How many touch | No [W15] | Yes [F16] | Not known | Yes · CMD-MASK-07 |  |
| All around, corners included | No [W15] | Not known | Not known | Yes · CMD-MASK-07 |  |
| Blocks within a radius | No [W15] | No [F16] | Yes [A47] | Yes · CMD-MASK-04 |  |
| Wall (open to the side) | No [W15] | Yes `#wall` [F16] | Partly [A47] | Yes · CMD-MASK-04 |  |
| Exposed surface | Yes [W15] | Yes `//gmask` [F15] | Yes [A47] | Yes · CMD-MASK-04 |  |
| Underground | Partly [W15] | Partly [F16] | Partly [A47] | Yes · CMD-MASK-04 |  |
| Open to the sky | No [W15] | No [F16] | Yes [A47] | Yes · code only: `MaskFunctions` |  |
| Brightness | No [W15] | No [F16] | No [G-mask] | Yes · code only: `BrightnessMask` |  |
| Height | Yes [W15] | Yes `//gmask` [F15] | Yes [A47] | Yes · CMD-MASK-03 |  |
| Formula | Yes [W15] | Yes `//gmask` [F15] | Yes [A47] | Yes · CMD-MASK-03 |  |
| Inside the selection | Yes `#region` [W15] | Yes `#region` [F18] | Yes [A47] | Yes · CMD-MASK-04 |  |
| A condition that follows the current selection | Yes `#dregion` [W15] | Not known | Yes [A47] | Yes · code only: `WorldEditMasks` | `region()` |
| Same block as the clipboard | Yes [W15] | No [F16] | No [G-mask] | Yes · CMD-MASK-13 | New in WorldEdit 7.4, so not in the Fabric version for 1.21.1 [W@7.4.0] |
| Biome | Yes [W15] | Yes `$desert` [F16] | Yes [G-mask] | Yes · CMD-MASK-04 |  |
| Chance | Yes [W15] | Yes `//gmask` [F15] | Not known | Yes · CMD-SEED-04 |  |
| Noise | Partly [W22] | Yes `#simplex` [F16] | Not known | Yes · CMD-MASK-04 |  |
| Slope | No [W15] | Yes `#angle` [F16] | Yes [A47] | Yes · MP-03 |  |
| Angle the surface faces | No [W15] | Yes `#surfaceangle` [F16] | Yes [G-mask] | Yes · code only: `MaskFunctions` |  |
| How much the slope changes | No [W15] | Yes `#roc` [F16] | No [G-mask] | Yes · code only: `MaskFunctions` |  |
| Peaks and pits | No [W15] | Yes `#extrema` [F16] | No [G-mask] | Yes · code only: `MaskFunctions` |  |
| Same axis as the first block | No [W15] | Yes `#xaxis` [F16] | No [G-mask] | Yes · MP-03 |  |
| Range of distance from the first block | No [W15] | Yes [F16] | No [G-mask] | Yes · CMD-MASK-04 |  |
| Always true, always false | No [W15] | Yes `#true` [F16] | No [G-mask] | Yes · CMD-MASK-04 |  |
| Mask for every edit | Yes `/gmask` [W1] | Yes `//gmask` [F15] | Yes [A47] | Yes · CMD-MASK-01 |  |
| Mask that looks at the block to be placed | No [W1] | Yes [F16] | No [G-mask] | Yes · `/bp mask source` |  |
| A different mask for each brush | Yes [W1] | Yes `/mask` [F14] | Yes [A36] | Yes · `/bp tool mask` |  |
| Window to build conditions with buttons | No [W15] | No [F16] | Yes [A47] | Yes · GS-MASK-02 |  |
| Save masks by name | No [W15] | No [F16] | Yes [A36] | Yes · GS-PRESET-14 |  |
| Script masks (loops, variables) | No [W15] | No [F16] | Yes [A47] | No · CMD-TEMPLATE-04 |  |

### 3.16 Transforms (changing where blocks go)

| Feature | WorldEdit | FAWE | Axiom | BuildPali | Notes |
|---|---|---|---|---|---|
| Transform for every edit | No [W1] | Yes `//gtransform` [F20] | No [G-tools] | Yes · `/bp mask transform` |  |
| Transform for a brush | No [W1] | Yes `/transform` [F20] | No [G-tools] | Yes · `/bp tool transform` |  |
| Shift by a fixed amount | No [W1] | Yes `#offset` [F20] | No [G-tools] | Yes · code only: `BrushTransform` |  |
| Shift at random | No [W1] | Yes `#spread` [F20] | No [G-tools] | Yes · code only: `BrushTransform` |  |
| Rotate | No [W1] | Yes `#rotate` [F20] | No [G-tools] | Yes · code only: `BrushTransform` |  |
| Rotate: three axes | No [W1] | Yes `#rotate[x]` [F20] | No [G-tools] | No · not in `BrushTransform` | Only the vertical axis |
| Size | No `/size` [W1] | Yes `/size` [F20] | No [G-tools] | Yes · code only: `BrushTransform` |  |
| Replace with a pattern | No [W1] | Yes `#pattern` [F20] | No [G-tools] | No · not in `BrushTransform` |  |
| Random or in turn from several transforms | No [W1] | Yes `#linear` [F20] | No [G-tools] | No · not in `BrushTransform` |  |
| Chain several transforms | No [W1] | Yes [F20] | No [G-tools] | Yes · code only: `BrushTransform` |  |

### 3.17 Brushes: placing

| Feature | WorldEdit | FAWE | Axiom | BuildPali | Notes |
|---|---|---|---|---|---|
| Sphere | Yes [W1] | Yes [F15] | Yes [A57] | Yes · BRG-SPH-01 |  |
| Falling sphere | No `/brush sphere` [W1] | Yes [F15] | No [G-tools] | No · not in the command list |  |
| Cylinder | Yes [W1] | Yes [F15] | Yes [A@2.0.0] | Yes · BRG-CYL-01 |  |
| Circle | Partly `/brush cylinder` [W1] | Yes `/brush circle` [F15] | Partly [A57] | Yes · `/bp tool brush circle` |  |
| Fill a set shape | Yes `/brush set` [W1] | Yes `/brush sphere` [F15] | Yes [A57] | Yes · `/bp tool brush set` |  |
| Brush shape: box | Yes [W27] | Not known | Yes [A74] | Not known |  |
| Brush shape: octahedron | No [W1] | Not known | Yes [A74] | No · not in `BrushTool` |  |
| Brush shape: ellipsoid, capsule, double cone, cone | No [W1] | Not known | Yes [A@2.0.0] | No · not in `BrushTool` |  |
| Freehand drawing | No [W1] | No [F15] | Yes [A57] | Yes · BR-12 |  |
| Stamp the clipboard | Yes `/brush clipboard` [W1] | Yes `/brush clipboard` [F15] | Yes [A65] | Yes · BRG-CLIP-01 |  |
| Stamp the clipboard: random rotation | No `/brush clipboard` [W1] | Yes [F15] | Yes [A65] | Yes · CMD-CLIP-14 | Random flips also work in the editor, paste command and clipboard brush |
| Stamp the clipboard: air, entity and biome options | Yes `/brush clipboard` [W1] | Yes `/brush clipboard` [F15] | Partly [A65] | No · not in the command list | Takes no such arguments |
| Copy a connected object and stamp it | No [W1] | Yes `/brush copypaste` [F15] | No [G-tools] | No · not in the command list |  |
| Scatter several schematics | No [W1] | Yes `/brush populateschematic` [F15] | Yes [A65] | Yes · `/bp tool brush scatterclipboard` |  |
| Scatter: distance | No [W1] | Yes `/brush scatter` [F15] | Yes [A65] | Yes · `/bp tool brush scatterclipboard` |  |
| Scatter: random flipping | No [W1] | Not known | Yes [A65] | No · not found in the code |  |
| Scatter: extend the bottom to the ground | No [W1] | No [F15] | Yes [A65] | No · not in the command list |  |
| Scatter: adjust each one before placing | No [W1] | No [F15] | Yes [A65] | No · not in the command list |  |
| Scatter: on walls and ceilings | No [W1] | No [F15] | Yes [A65] | No · not in the command list |  |
| Scatter dots | Partly `/brush paint` [W1] | Yes `/brush scatter` [F15] | Partly [A85] | Yes · `/bp tool brush scatter` |  |
| Splatter | Yes `/brush splatter` [W1] | Yes `/brush splatter` [F15] | Yes [A85] | Yes · BRG-SPLAT-01 |  |
| Paint connected blocks | Partly `/tool floodfill` [W1] | Yes `/brush recursive` [F15] | Partly [A92] | Yes · `/bp tool brush recursive` |  |
| Straight line | Partly `//line` [W1] | Yes `/brush line` [F15] | Yes [A61] | Yes · BRG-LINE-01 |  |
| Spline connecting shapes | No [W1] | Yes `/brush spline` [F15] | Partly [A61] | Yes · BR-08 |  |
| Catenary | No [W1] | Yes `/brush catenary` [F15] | Yes [A61] | Yes · BR-08 |  |
| Spline on the ground | No [W1] | Yes `/brush surfacespline` [F15] | Not known | Yes · BR-08 |  |
| Clipboard along a path | No [W1] | Yes `/brush sweep` [F15] | Yes [A61] | Yes · `/bp tool brush sweep` |  |
| Fill pits | Partly `//fill` [W1] | Partly `//fill` [F15] | Yes [A67] | Yes · BRG-FILL-01 |  |
| Use an item (seeds, bone meal and so on) | Yes [W1] | Yes `/brush` [F15] | No [G-tools] | Yes · `/bp tool brush item` |  |
| Run a command | No [W1] | Yes `/brush command` [F15] | No [G-tools] | Yes · CMD-SYS-ARGS-06 |  |
| A command at each scattered place | No [W1] | Yes `/brush scattercommand` [F15] | No [G-tools] | Yes · `/bp tool brush scattercommand` |  |
| Place by formula | Partly `/brush deform` [W1] | Partly `//generate` [F15] | Yes [A87] | Yes · CMD-EXPR-03 |  |
| Place by program (loops, several blocks) | Partly [W21] | Partly `/cs` [F15] | Yes [A87] | No · CMD-TEMPLATE-04 |  |

### 3.18 Brushes: painting

| Feature | WorldEdit | FAWE | Axiom | BuildPali | Notes |
|---|---|---|---|---|---|
| Paint only the surface | Partly [W15] | Yes `/brush surface` [F15] | Yes [A86] | Yes · `/bp tool brush surface` |  |
| Paint only existing blocks | Partly `#existing` [W15] | Partly `#existing` [F17] | Yes [A86] | Yes · `/bp tool brush paint` |  |
| Keep the old facing when painting | Yes [W16] | Yes `#typeswap` [F17] | Yes [A86] | Yes · code only: `PatternFunctions` | `typeswap(...)` |
| A different layer by depth | No [W1] | Yes `/brush layer` [F15] | No [G-tools] | Yes · `/bp tool brush layer` |  |
| Paint by noise | No [W1] | Partly `#simplex` [F17] | Yes [A85] | Yes · CMD-PAT-20 | Use `noise(...)` as the brush's material. `tool brush noise` is another brush, which makes the ground uneven |
| Preview of the noise | No [W1] | No [F15] | Yes [G-tools] | No · not found in the code |  |
| Paint a gradient (two points) | No [W1] | No [F15] | Yes [A83] | Yes · code only: `GradientPattern` |  |
| Gradient from the middle outward | No [W1] | No [F15] | Yes [A86] | Yes · BRG-GRAD-01 |  |
| Two materials by slope | No [W1] | Partly `#angle` [F16] | Partly [A47] | Yes · `/bp tool brush texture` |  |
| Blend seams | No [W1] | Yes `/brush blendball` [F15] | Yes [A@5.4.1] | Yes · BR-12 | BuildPali: only on screen |
| Stamp the shape of an image | No [W1] | Yes `/brush stencil` [F15] | Partly [A71] | Yes · `/bp tool brush stencil` |  |
| Paint an image on a surface | No [W1] | Yes `/brush image` [F15] | No [A84] | Yes · BR-09 |  |
| Paint biomes | Yes `/brush biome` [W1] | Yes `/brush` [F15] | Yes [A82] | Yes · GUI-11 | BuildPali: a tool on screen |
| Paint biomes by the whole column | Yes [W1] | Not known | Yes [A82] | Not known |  |
| Paint by old block and new block | Yes `/mask` [W1] | Yes `/mask` [F14] | Yes [A47] | Yes · BR-05 |  |
| Paint a natural surface at once (grass, sand and so on) | No [W1] | No [F15] | No [G-tools] | Yes · CMD-PAT-10 | There is also a purify tool |

### 3.19 Brushes: shaping terrain

| Feature | WorldEdit | FAWE | Axiom | BuildPali | Notes |
|---|---|---|---|---|---|
| Smooth | Yes `//smooth` [W1] | Yes `//smooth` [F15] | Yes [A81] | Yes · BRG-SMOOTH-01 |  |
| Adjust smoothing strength and block share | Partly `/brush smooth` [W1] | Partly `/brush` [F15] | Yes [A81] | Partly · `/bp tool brush smooth` | Takes only a radius |
| Raise and lower | Yes `/brush raise` [W1] | Yes `/brush pull` [F15] | Yes [A71] | Yes · BRG-RAISE-01 |  |
| Flatten | Partly [W1] | Yes `/brush flatten` [F15] | Yes [A71] | Yes · `/bp tool brush flatten` |  |
| Make a slope | No [W1] | No [F15] | Yes [A73] | Yes · CMD-GEN-SLOPE-01 | Not a brush but a tool with two points |
| Stamp a heightmap image | Yes `/brush heightmap` [W1] | Yes `/brush height` [F15] | Yes [A71] | Yes · BR-09 |  |
| Rotate the heightmap | No `/brush heightmap` [W1] | Yes [F15] | Not known | Partly · code only: `BrushAdvancedCommands` | Only at random (`randomrotation=`) |
| Cliff | No [W1] | Yes `/brush cliff` [F15] | No [G-tools] | Yes · `/bp tool brush cliff` |  |
| Erode | Yes `/brush erode` [W1] | Yes `/brush erode` [F15] | Yes [A59] | Yes · BRG-ERO-01 |  |
| Erosion times and faces | Yes `/brush morph` [W1] | Yes [F15] | Yes [A59] | Yes · `/bp tool brush morph` |  |
| Dilate | Yes `/brush dilate` [W1] | Yes `/brush pull` [F15] | Yes [A67] | Yes · `/bp tool brush fillgaps` |  |
| Melt (wear round) | Partly `/brush erode` [W1] | Partly `/brush erode` [F15] | Yes [A59] | Yes · BR-10 |  |
| Weld (fill seams) | Partly `/brush dilate` [W1] | Partly `/brush pull` [F15] | Yes [A67] | Yes · BR-12 |  |
| Roughen | No [W1] | No [F15] | Yes [A79] | Yes · BR-10 |  |
| Roughen: exposed faces and share | No [W1] | No [F15] | Yes [A79] | Yes · BR-10 |  |
| Shatter | No [W1] | Yes `/brush shatter` [F15] | Yes [A80] | Yes · BR-10 |  |
| Shatter: gap width, one axis only | No [W1] | No [F15] | Yes [A80] | Partly · `/bp edit shatter` | Gap width only when editing a selection |
| Distort | Partly `/brush deform` [W1] | Partly `//deform` [F15] | Yes [A75] | Partly · `/bp edit distort` | Only for the selection |
| Rock | No [W1] | Yes `/brush rock` [F15] | Yes [A62] | Partly · `/bp near sculpt rock` | Makes the ground rough like rock. `generate blob` places a new lump |
| Rock: roughness, merging into the ground, seed | No [W1] | Yes [F15] | Yes [A62] | Partly · `/bp near sculpt rock` | Radius, strength, falloff |
| Raise along the surface's direction | No [W1] | No [F15] | Yes [A63] | Partly · `/bp near sculpt inflate` | The code's description does not tell whether results are the same |
| Pinch, spikes | No [W1] | No [F15] | Partly [A87] | Yes · `/bp near sculpt pinch`, `/bp near sculpt spike` |  |
| Gravity | Yes `/brush gravity` [W1] | Yes `/brush gravity` [F15] | Yes [A31] | Yes · BRG-GRAV-01 |  |
| Deform by formula | Yes `/brush deform` [W1] | Not known | Yes [A87] | Yes · `/bp tool brush deform` |  |
| Cover with snow | Yes `/brush snow` [W1] | Not known | Partly [A69] | Yes · BRG-SNOW-01 |  |
| Pile up snow (layers) | Yes [W1] | Not known | No [G-tools] | No · not found in the code |  |
| Smooth snow | Yes `/brush snowsmooth` [W1] | Yes `/brush snowsmooth` [F15] | Partly [G-menu] | Yes · `/bp tool brush snowsmooth` |  |
| Forest | Yes `/brush forest` [W1] | Yes `/brush forest` [F15] | Partly [A65] | Yes · BR-06 |  |
| Features | Yes `/brush feature` [W1] | Yes `/brush feature` [F15] | No [G-tools] | Yes · `/bp tool brush feature` |  |
| Structures | No [W1] | Yes `/brush structure` [F15] | No [G-tools] | Yes · `/bp tool brush structure` |  |
| Remove mobs | Yes `/brush butcher` [W1] | Yes `/brush butcher` [F15] | No [G-tools] | Yes · BRG-BUTCH-01 |  |
| Remove mobs: choose animals, pets, villagers and so on | Yes [W1] | Yes `/brush butcher` [F15] | No [G-tools] | No · BRG-BUTCH-01 |  |
| Put out fire | Yes `/extinguish` [W1] | Yes `/extinguish` [F15] | No [G-tools] | Yes · BRG-EXT-01 |  |

### 3.20 Brushes: settings

| Feature | WorldEdit | FAWE | Axiom | BuildPali | Notes |
|---|---|---|---|---|---|
| Size | Yes `/size` [W1] | Yes `/size` [F14] | Yes [A57] | Yes · BRG-SIZE-01 |  |
| Size limit | Yes [W2] | Yes [F12] | Partly [A74] | Yes · ADM-CFG-02 |  |
| Change the material | Yes `/material` [W1] | Yes `/mat` [F14] | Yes [A37] | Partly · `/bp tool brush paint` | With commands, bind the brush again. On screen it changes at once |
| Reach | Yes `/range` [W1] | Yes `/range` [F14] | Partly [A@1.5.0] | Yes · `/bp tool range` |  |
| What it stops at (trace mask) | Yes `/tracemask` [W1] | Yes `/targetmask` [F14] | Not known | Yes · `/bp tool tracemask` |  |
| Aim: block / face / point in the air | No [W1] | Yes [F14] | Not known | Yes · `/bp tool target` |  |
| Offset the aim | No [W1] | Yes `/targetoffset` [F15] | Partly [G-tools] | Yes · `/bp tool target offset` |  |
| Two brushes on one item (left, right) | No [W1] | Yes `/br secondary` [F14] | No [G-tools] | Yes · `/bp tool secondary` |  |
| A separate offhand brush | No [W1] | Yes [F14] | No [G-tools] | No · not in the command list |  |
| Size and distance with the wheel | No [W1] | Yes [F14] | Partly [A@2.0.0] | Yes · `/bp tool scroll` | In Axiom, drag with Ctrl and the middle button to change the size |
| Mask, pattern and clipboard with the wheel | No [W1] | Yes `/br scroll pattern` [F14] | Not known | No · `/bp tool scroll` |  |
| Preview of the result before placing | No [W1] | Not known | Not known | Yes · GS-GHOST-01 |  |
| Save and load brushes | No [W1] | Yes `/brush savebrush` [F15] | Yes [A36] | Yes · `/bp custom brush save` |  |
| Share brushes with everyone | No [W1] | Yes [F15] | No [G-tools] | Yes · GS-PRESET-07 |  |
| Symmetry | No [W1] | No [F15] | Yes [A10] | Yes · GUI-08 |  |
| Symmetry: four turned copies | No [W1] | No [F15] | Yes [A10] | Yes · GUI-08 |  |
| Symmetry: around block edges and corners | No [W1] | No [F15] | Yes [A10] | No · not in `SymmetryState` | Only the middle of a block |
| Symmetry: for blocks placed by hand too | No [W1] | No [F15] | Yes [A10] | No · not in `SymmetryState` | Only for editor brushes and shapes |
| Fix randomness with a seed | No [W1] | Not known | Yes [A62] | Yes · CMD-SEED-05 |  |
| Undo changes to brush settings | No [W14] | No [F15] | Not known | Yes · BRG-HIST-01 |  |

### 3.21 Tools in the hand

| Feature | WorldEdit | FAWE | Axiom | BuildPali | Notes |
|---|---|---|---|---|---|
| Plant trees | Yes `/tool tree` [W1] | Yes `/tool tree` [F15] | No [G-tools] | Yes · TL-01 |  |
| Remove floating trees | Yes `/tool deltree` [W1] | Yes `/tool deltree` [F15] | No [G-tools] | Yes · TL-01 |  |
| Change a block's state | Yes `/tool cycler` [W1] | Yes `/tool cycler` [F15] | Yes [A23] | Yes · TL-03 |  |
| See block info | Yes `/tool info` [W1] | Yes `/tool info` [F15] | Yes [A45] | Yes · TL-03 |  |
| Replace blocks | Yes `//replace` [W1] | Yes `//replace` [F15] | Yes [A22] | Yes · TL-03 |  |
| Replace connected blocks | Yes `/tool floodfill` [W1] | Yes `/tool floodfill` [F15] | Yes [A37] | Yes · TL-05 |  |
| Stack one block | Yes `/tool stacker` [W1] | Yes `/tool stacker` [F15] | Partly [A12] | Yes · TL-04 |  |
| Place and break from far away | Yes `/tool lrbuild` [W1] | Yes `/tool lrbuild` [F15] | Yes [A20] | Yes · TL-02 |  |
| Feature or structure where you click | No [W1] | Yes `/tool featureplacer` [F15] | No [G-tools] | Yes · `/bp tool bind feature`, `/bp tool bind structure` |  |
| Run a command on click | No [W1] | Partly `/brush command` [F15] | No [G-tools] | Yes · `/bp tool bind command` |  |
| Super pickaxe: single, area, recursive | Yes `/superpickaxe area` [W1] | Yes `/superpickaxe area` [F15] | Partly [A18] | Yes · TL-06 |  |
| Navigation wand (compass) | Yes `/tool navwand` [W1] | Yes [F19] | Not known | Yes · CMD-NAV-01 |  |
| To the floor above or below | Yes `/ascend` [W1] | Yes `/ascend` [F15] | No [G-cmd] | Yes · UT-01 |  |
| To the ceiling, up | Yes `/ceil` [W1] | Yes `/ceil` [F15] | No [G-cmd] | Yes · UT-01 |  |
| Go through walls | Yes `/thru` [W1] | Yes `/thru` [F15] | Yes [A20] | Yes · UT-01 |  |
| To where you look | Yes `/jumpto` [W1] | Yes `/jumpto` [F15] | Yes [A@3.2.1] | Yes · CMD-NAV-01 |  |
| Get out when stuck | Yes `/unstuck` [W1] | Yes `/unstuck` [F15] | No [G-cmd] | Yes · UT-01 |  |
| Teleport to coordinates and a world | No `/jumpto` [W1] | Yes [F15] | Yes [A49] | Partly · CMD-SELECTION-04 | Coordinates only |
| Teleport to another player (list on screen) | No [W1] | No [F15] | Yes [A@2.5.0] | No · not found in the code |  |

### 3.22 Entities and displays

| Feature | WorldEdit | FAWE | Axiom | BuildPali | Notes |
|---|---|---|---|---|---|
| Remove hostile mobs | Yes `/butcher` [W1] | Yes `/butcher` [F15] | No [G-menu] | Yes · CMD-NEAR-05 |  |
| Choose which mobs to remove | Yes [W1] | Yes `/butcher` [F15] | No [G-menu] | Partly · `/bp near remove entity` | Write one type at a time |
| Remove by type: items, paintings and so on | Yes `/remove` [W1] | Yes `/remove` [F15] | No [G-menu] | Yes · UT-06 |  |
| Undo removed entities | Yes [S11] | Yes [F@2.4.0] | Not known | Yes · UT-06 |  |
| Place block, item and text displays | No [W1] | No [F15] | Yes [A24] | Yes · CMD-ENTITY-01 |  |
| Move, rotate and scale displays with a gizmo | No [W1] | No [F15] | Yes [A24] | Yes · GUI-15 |  |
| Display details (light, view distance, shadow, billboard) | No [W1] | No [F15] | Yes [A24] | Yes · CMD-ENTITY-05 |  |
| Fine adjustment of displays (0.0001 blocks) | No [W1] | No [F15] | Yes [A24] | Not known |  |
| Group displays | No [W1] | No [F15] | Yes [A24] | No · not found in the code | Select several and move them together |
| Copy displays as a summon command | No [W1] | No [F15] | Partly [A@2.4.2] | Yes · code only: `EntityGizmoController` | Axiom copies a command that changes the transformation |
| Copy displays as an item | No [W1] | No [F15] | Yes [A24] | No · not in the command list |  |
| Edit armor stand poses | No [W1] | No [F15] | Not known | Yes · GUI-15 |  |
| Marker entities with a gizmo | No [W1] | No [F15] | Yes [A16] | Partly · CMD-ENTITY-02 | The command takes markers as targets |
| Move and rotate entities by command | No [W1] | No [F15] | No [G-cmd] | Yes · CMD-ENTITY-03 |  |
| Screen to edit block and entity NBT | No [W1] | No [F15] | Partly [A16] | Yes · GUI-16 | Axiom's documentation has only NBT of markers |
| Entities in brushes, schematics and the gizmo | Yes [W1] | Yes `/brush clipboard` [F15] | Yes [A@4.2.0] | Yes · CLG-PASTE-05 |  |

### 3.23 Biomes and world

| Feature | WorldEdit | FAWE | Axiom | BuildPali | Notes |
|---|---|---|---|---|---|
| List and check biomes | Yes `/biomelist` [W1] | Yes `/biomelist` [F15] | Yes [A45] | Yes · UT-08 |  |
| Set the selection's biome | Yes `//setbiome` [W1] | Yes `//setbiome` [F15] | Yes [A31] | Yes · UT-08 |  |
| Change only one biome | Yes `//replacebiome` [W1] | No [F15] | Partly [G-mask] | Partly · CMD-MASK-04 | `mask=biome(...)`. New in WorldEdit 7.4, so not in the Fabric version for 1.21.1 [W@7.4.0] |
| See biomes as colors | No [W1] | No [F15] | Yes [A33] | No · not in `CapabilityState` | Not found in the code or language files |
| Change time and weather | No [W1] | No [F15] | Yes [A50] | Yes · GUI-12 |  |
| Game rules screen | No [W1] | No [F15] | Partly [A50] | Yes · GUI-12 |  |
| Keep blocks from falling and farmland from being trampled | No [W1] | No [F15] | Yes [A50] | Yes · GUI-12 |  |
| Cannot die | No [W1] | No [F15] | Yes [A50] | Yes · GUI-12 |  |
| Pregenerate chunks | No [W1] | No [F15] | No [G-menu] | Yes · `/bp world chunk pregenerate` |  |
| Delete chunks | Yes `/delchunks` [W1] | Yes `/delchunks` [F15] | No [G-menu] | No · FEATURES |  |
| Edit another world | Yes `//world` [W1] | Not known | No [G-menu] | No · FEATURES |  |
| Search blocks and items | Yes `/searchitem` [W1] | Yes `/searchitem` [F15] | Yes [A15] | Yes · UT-10 |  |
| Search the game's registries | Yes `//registry` [W1] | Yes `//registry` [F15] | Not known | No · not in the command list | New in WorldEdit 7.4, so not in the Fabric version for 1.21.1 [W@7.4.0] |
| Calculator | Yes `//calculate` [W1] | Yes `//calc` [F15] | Not known | Yes · UT-07 |  |

### 3.24 Abilities (building aids)

| Feature | WorldEdit | FAWE | Axiom | BuildPali | Notes |
|---|---|---|---|---|---|
| Long reach | Partly `/tool lrbuild` [W1] | Partly `/tool lrbuild` [F15] | Yes [A20] | Yes · GUI-13 |  |
| Replace by placing | Partly `/tool repl` [W1] | Partly `/tool repl` [F15] | Yes [A22] | Yes · GUI-13 |  |
| Place where blocks cannot go | No [W1] | No [F15] | Yes [A19] | Yes · GUI-13 |  |
| Place in the air | Partly `/up` [W1] | Partly `/up` [F15] | Yes [A20] | Yes · GUI-13 |  |
| Place and break without updates | Partly `//perf` [W1] | Partly `//perf` [F15] | Yes [A21] | Yes · GUI-13 |  |
| Place and break fast | No [W1] | No [F15] | Yes [A18] | Yes · GUI-13 |  |
| Fly through walls | No [W1] | No [F15] | Yes [A20] | Yes · GUI-13 |  |
| Pressure plates and such do not react | No [W1] | No [F15] | Yes [A@5.0.0] | Yes · GUI-13 |  |
| Change states with an empty hand | Partly `/tool cycler` [W1] | Partly `/tool cycler` [F15] | Yes [A23] | Yes · GUI-13 |  |
| Empty hand: depends on the part you click | No [W1] | No [F15] | Yes [A23] | Not known |  |
| Empty hand: to stairs, slabs or mossy blocks | No [W1] | No [F15] | Yes [A23] | No · not in `Capabilities` | Only states such as direction and axis |
| Flying speed | No [W1] | No [F15] | Yes [A25] | Yes · CMD-SYS-SPEED-01 |  |
| No flying inertia | No [W1] | No [F15] | Yes [A25] | No · not in `CapabilityState` |  |
| Switch the game mode at once | No [W1] | No [F15] | Yes [A25] | Yes · code only: `BuilderContextMenuScreen` |  |
| See collision shapes | No [W1] | No [F15] | Yes [A17] | No · not in `CapabilityState` |  |
| See light blocks and structure voids | No [W1] | No [F15] | Yes [A17] | No · not in `CapabilityState` |  |
| Click small blocks as if they were full size | No [W1] | No [F15] | Yes [A17] | No · not in `CapabilityState` |  |
| Break water by hand | No [W1] | No [F15] | Yes [A17] | No · not in `CapabilityState` |  |
| Do not open chests while holding a block | No [W1] | No [F15] | Yes [A17] | No · not in `CapabilityState` |  |
| Several hotbars | No [W1] | No [F15] | Yes [A25] | Partly · GUI-19 | Hotbar history. The number of slots was not compared |
| Pick a block with its state | No [W1] | No [F15] | Yes [A15] | Yes · GS-TOOL-05 |  |

### 3.25 Screen (editor)

| Feature | WorldEdit | FAWE | Axiom | BuildPali | Notes |
|---|---|---|---|---|---|
| Editor screen | No [W4] | No [F24] | Yes [A27] | Yes · GUI-21 |  |
| Free camera | No [W1] | No [F15] | Yes [A27] | Yes · GUI-05 |  |
| Move gizmo: axis, plane, middle | No [W1] | No [F15] | Yes [A26] | Partly · GUI-01 | Moving along an axis is checked. The plane and middle handles are not |
| Rotation gizmo | No [W1] | No [F15] | Yes [A26] | Yes · GUI-02 |  |
| Align the gizmo with the object (local) | No [W1] | No [F15] | Yes [A26] | Not known |  |
| Snap to a grid | No [W1] | No [F15] | Yes [A26] | Yes · GS-KEYMAP-13 |  |
| Preview of what is placed (the real blocks) | No [W1] | No [F15] | Yes [A9] | Yes · GS-GHOST-01 |  |
| Colors for blocks replaced and blocks that cannot change | No [W1] | No [F15] | Not known | Yes · GS-GHOST-02 |  |
| Draw large previews in a simple way | No [W1] | No [F15] | Yes [A@6.2.0] | Yes · GS-GHOST-10 |  |
| Selection outline | Partly `//drawsel` [W1] | Partly `//drawsel` [F15] | Yes `//pos1` [A1] | Yes · GS-GHOST-03 | WorldEdit: with a separate mod, or a structure block |
| Saved views | No [W1] | No [F15] | Yes [A49] | Yes · GUI-06 |  |
| Views: other dimensions, locked position | No [W1] | No [F15] | Yes [A49] | Not known |  |
| Annotations: text | No [W1] | No [F15] | Yes [A93] | Yes · GUI-17 |  |
| Annotations: lines | No [W1] | No [F15] | Yes [A93] | Yes · GUI-17 |  |
| Annotations: outlines | No [W1] | No [F15] | Yes [A93] | No · not in `AnnotationStore` |  |
| Annotations: images | No [W1] | No [F15] | Yes [A93] | No · not in `AnnotationStore` |  |
| See annotations together with others | No [W1] | No [F15] | Yes [A93] | No · not in `AnnotationStore` |  |
| Window for a reference image | No [W1] | No [F15] | Yes [A29] | No · not in `AnnotationStore` |  |
| See dark places bright | No [W1] | No [F15] | Yes [A33] | No · not found in the code |  |
| Water transparency | No [W1] | No [F15] | Yes [A33] | No · not found in the code |  |
| Show pressed keys | No [W1] | No [F15] | Yes [A33] | No · not in `CapabilityState` |  |
| Mark blocks missing in other versions | No [W1] | No [F15] | Yes [A33] | No · not in `CapabilityState` |  |
| Scale of the interface | No [W1] | No [F15] | Yes [A33] | Yes · GUI-21 |  |
| Change the window layout | No [W1] | No [F15] | Yes [A40] | Yes · GS-LAYOUT-11 |  |
| Theme | No [W1] | No [F15] | Yes [A44] | Yes · GUI-22 |  |
| Export and import themes | No [W1] | No [F15] | Yes [A44] | Yes · code only: `EditorStyle` |  |
| Change shortcuts | No [W1] | No [F15] | Yes [A42] | Yes · GUI-20 |  |
| Save tool settings (presets) | No [W1] | Partly `/brush savebrush` [F15] | Yes [A36] | Yes · GS-KEYMAP-03 |  |
| Command palette (find and run) | No [W1] | No [F15] | No [G-menu] | Yes · GS-PAL-01 |  |
| See and copy screen actions as commands | No [W1] | No [F15] | No [G-menu] | Yes · CMD-FORM-02 |  |
| Builder tools used like a hotbar | No [W1] | No [F15] | Yes [A15] | Yes · code only: `FirstPersonToolMode` |  |
| Delete 128 connected blocks | Partly `/superpickaxe recursive` [W1] | Partly `/superpickaxe` [F15] | Yes [A6] | Yes · `/bp tool bind superpickaxe recursive` |  |
| Find blocks by color in the world | No [W1] | Partly `#color` [F17] | Yes [A13] | Yes · MP-05 |  |
| Languages | Yes [W6] | Yes [F21] | Yes [A@4.9.0] | Partly · NF-08 | BuildPali: Korean and English |

### 3.26 Commands and automation

| Feature | WorldEdit | FAWE | Axiom | BuildPali | Notes |
|---|---|---|---|---|---|
| Short names (aliases) | No [W1] | No [F15] | No [A1] | Yes · CMD-SYS-ALIAS-01 |  |
| Arguments in aliases | No [W1] | No [F15] | No [A1] | Yes · CMD-SYS-ALIAS-02 |  |
| Record commands and run them again (macros) | No [W1] | No [F15] | No [A1] | Yes · CMD-SYS-MACRO-01 |  |
| Reorder macro steps, join macros | No [W1] | No [F15] | No [A1] | Yes · CMD-SYS-MACRO-01 |  |
| Run commands from a file | Partly [W21] | Partly `/cs` [F15] | No [A1] | Yes · CMD-RUN-04 | With a data pack function |
| Run from command blocks and data packs | Partly [S12] | Partly [IF1786] | No [G-cmd] | Yes · CMD-RUN-04 | WorldEdit: with its command block setting on. Data packs could not be checked |
| Repeat a command with changing values by one option | No [W1] | No [F15] | No [A1] | Yes · CMD-OPT-05 |  |
| Saved variables that work in any command ($name) | No [W1] | No [F15] | No [A1] | Yes · CMD-SYS-ARGS-01 |  |
| Calculate inside commands | No [W1] | Partly [F15] | No [A1] | Yes · CMD-TEMPLATE-07 |  |
| Use a file's lines one by one in a command option | No [W1] | No [F15] | No [A1] | Yes · CMD-OPT-08 |  |
| Programs (scripts) | Yes [W21] | Yes `/cs` [F15] | Yes [A87] | No · FEATURES |  |
| Formulas: arithmetic, functions | Yes [W22] | Yes `//calc` [F15] | Yes [A87] | Yes · CMD-EXPR-05 |  |
| Formulas: loops, conditions | Yes [W22] | Yes `//generate` [F15] | Yes [A87] | No · CMD-TEMPLATE-04 |  |
| Formulas: noise | Yes [W22] | Yes `//generate` [F15] | Yes [A87] | Yes · CMD-EXPR-01 |  |
| Formulas: read other blocks | Yes [W22] | Yes `//generate` [F15] | Yes [A87] | Yes · CMD-EXPR-02 |  |
| Formulas: remember values between blocks (buffers) | Yes [W22] | Yes `//generate` [F15] | Not known | No · CMD-TEMPLATE-04 |  |
| Repeat a result with a seed | No `//set` [W1] | No `//set` [F15] | Partly [A62] | Yes · CMD-SEED-02 |  |
| Use WorldEdit's command names | Yes [W1] | Yes [F15] | No [A1] | Partly · CMD-SYS-PRESET-03 | Common names only, including `//sel`, `/tool` and `//curve` |
| Show a corrected example for a wrong command | Partly [S13] | Not known | No [G-cmd] | Yes · CMD-MASK-05 | WorldEdit shows the right usage |
| Tab completion | Yes [W16] | Yes [F@2.9.1] | Yes [G-cmd] | Yes · CMD-OPT-04 |  |
| Help | Yes `//help` [W1] | Yes `/worldedit help` [F15] | Yes `/axiomdocs` [A1] | Yes · CMD-HELP-01 |  |
| Export and import settings as a pack | No [W1] | No [F15] | Partly [A36] | Yes · GS-PRESET-07 |  |
| Editing by asking (AI) | No [W1] | No [F15] | No [A1] | Yes · CMD-AI-01 |  |
| Connect other AI tools (MCP) | No [W1] | No [F15] | No [A1] | Yes · CMD-AI-MCP-01 |  |
| Rate a building | No [W1] | No [F15] | No [A1] | Yes · CMD-AI-07 |  |

### 3.27 Objects (treating builds as things)

| Feature | WorldEdit | FAWE | Axiom | BuildPali | Notes |
|---|---|---|---|---|---|
| Find structures around you as objects | No [W1] | No [F15] | No [G-menu] | Yes · CMD-OBJECT-01 |  |
| Moving an object restores what it covered | No [W1] | No [F15] | No [G-menu] | Yes · CMD-OBJECT-14 |  |
| The original survives repeated rotation | Yes [W1] | Not known | Not known | Yes · CMD-OBJECT-11 | In WorldEdit only in the clipboard |
| Resize an object again | No [W1] | No [F15] | Not known | Yes · CMD-OBJECT-12 |  |

### 3.28 Server and permissions

| Feature | WorldEdit | FAWE | Axiom | BuildPali | Notes |
|---|---|---|---|---|---|
| Permission for each command | Yes [W7] | Yes [F15] | Partly [A@3.1.0] | Partly · CMD-PERM-01 | BuildPali: for each category |
| Different limits for groups of players | No [W2] | Yes [F13] | Not known | Yes · ADM-CFG-10 |  |
| Limit on blocks changed at once | Yes [W2] | Yes [F12] | Not known | Yes · NF-02 |  |
| Time limit for commands | Yes `//timeout` [W1] | Yes [F12] | No [G-menu] | Yes · NF-02 |  |
| Ask before large edits | No [W1] | Yes `//confirm` [F15] | No [G-run] | Yes · NF-02 |  |
| Cancel an edit in progress | No [W1] | Yes `//cancel` [F15] | No [G-run] | Yes · CMD-SYS-JOB-02 |  |
| Pause and resume edits | No [W1] | No [F15] | No [G-menu] | Yes · CMD-SYS-JOB-02 |  |
| Canceling takes back what had changed | No [W1] | Not known | No [G-run] | Yes · CMD-SYS-JOB-02 |  |
| Large edits without stopping the server | No [IW2505] | Yes [F12] | Not known | Yes · NF-05 | For speed see the [benchmark](BENCHMARK.md) |
| Queue several edits by one player | Not known | Partly [F12] | No [G-menu] | Yes · NF-04 |  |
| Land protection: WorldGuard | Not known | Yes [F13] | Not known | No · FEATURES | A Paper plugin |
| Land protection: PlotSquared, Towny, GriefPrevention | Not known | Yes [F13] | Not known | No · FEATURES | A Paper plugin |
| Land protection: Fabric protection mods | Not known | No [F22] | Not known | Yes · ADM-LAND-01 | Mods that use the Common Protection API, Flan, Open Parties and Claims (ADM-LAND-07) |
| Ban blocks | Yes [W2] | Yes [F12] | Not known | No · not found in the code |  |
| Block dangerous NBT | Yes [S10] | Yes [F12] | Not known | Yes · CMD-PERM-02 |  |
| Command log file | Yes [W2] | Not known | Not known | Partly · ADM-LOG-01 | Logged at a higher log level. There is no file with commands only |
| Use blocks from the inventory in survival | Yes [W2] | Yes [F12] | Not known | No · ADM-PERM-09 | It can be allowed in survival, but uses no materials |
| Block tools in survival | Partly [IW2804] | Not known | Not known | Yes · ADM-PERM-09 | WorldEdit: a setting that allows players without permission only in creative |
| Reload settings | Yes `/worldedit reload` [W1] | Yes `/worldedit reload` [F15] | Not known | Yes · `/bp system reload` |  |
| Turn side effects off one by one | Yes `//perf` [W1] | Yes `//perf` [F15] | Yes [A21] | Yes · CMD-SYS-PERF-02 |  |
| Change the placing order | Yes `//reorder` [W1] | Yes `//reorder` [F15] | No [G-menu] | No · FEATURES |  |
| Diagnostic report | Yes `/worldedit report` [W1] | Yes `/fawe debugpaste` [F15] | Yes `/whynoaxiom` [A1] | Yes · CMD-SYS-03 |  |
| Use on a server with several players | Yes [W5] | Yes [F22] | Partly [A56] | Yes · NF-01 | Axiom needs an allow list or a commercial license |
| Use without a mod in the client | Yes [W5] | Yes [F22] | No [A52] | Not known | Using only commands in BuildPali has not been checked |
| Bukkit and Paper servers | Yes [W5] | Yes [F22] | Yes [A@5.0.0] | No · FEATURES |  |
| Fabric | Yes [W5] | No [F22] | Yes [A@5.0.0] | Yes · FEATURES |  |
| NeoForge | Yes [W5] | No [F22] | No [A@Modrinth] | No · FEATURES |  |
| Open source | Yes [W4] | Yes [F13] | No [A@Modrinth] | Yes · code only: `Capabilities` | LGPL-3.0 |

### 3.29 More small differences

| Feature | WorldEdit | FAWE | Axiom | BuildPali | Notes |
|---|---|---|---|---|---|
| Flying: toward where you look | No [W1] | No [F15] | Yes [A25] | No · not found in the code |  |
| Move hotbar sets between worlds | No [W1] | No [F15] | Yes [A25] | Not known |  |
| Switching hotbars: to the one that has the item | No [W1] | No [F15] | Yes [A25] | No · not found in the code |  |
| Opening the editing menu in another game mode switches to creative | No [W1] | No [F15] | Yes [A25] | Not known |  |
| Turn abilities on and off by command | No [W1] | No [F15] | Yes `/axiomtogglecapability` [A1] | No · not in the command list |  |
| Scripts: height of the highest block | Yes [S14] | Not known | Yes [A87] | No · CMD-TEMPLATE-04 |  |
| Scripts: place with changed states | Yes [W21] | Not known | Yes [A87] | No · CMD-TEMPLATE-04 |  |
| See blocks of a Bedrock resource pack | No [W1] | No [F15] | Yes [A@2.7.0] | No · FEATURES |  |
| Choose when pasting whether the tool mask applies | Partly `/gmask` [W1] | Partly `//gmask` [F15] | Yes [A@5.1.0] | Partly · `/bp mask set` |  |
| Exchange window layouts as text | No [W1] | No [F15] | Yes [A@3.1.0] | Yes · code only: `EditorWorkspaceLayout` |  |
| Middle-click a display to pick it as an item | No [W1] | No [F15] | Yes [A@3.1.0] | Not known |  |
| Turn the area limit off for a while (admins) | No [W1] | Yes `/wea` [F15] | Not known | Partly · ADM-LAND-01 | Skipped by permission. There is no command to switch it |
| Choose land you may edit | No [W1] | Yes `/wer` [F15] | Not known | No · not in the command list |  |
| Turn hints on and off | No [W1] | Yes `/tips` [F15] | Yes [G-menu] | Yes · `/bp system tips` |  |
| See thread status | No [W1] | Yes [F15] | No [G-menu] | Yes · `/bp system threads` |  |
| Set the time zone | Yes `/worldedit tz` [W1] | Yes `/worldedit` [F15] | No [G-menu] | Yes · `/bp history timezone` |  |
| Messages that trace an edit | Yes `/worldedit trace` [W1] | Not known | No [G-menu] | Yes · `/bp system trace` |  |

## 4. Other tools

Each tool has a different purpose, so the rows are chosen for each.

### 4.1 Litematica

| Feature | Litematica | BuildPali | Notes |
|---|---|---|---|
| Keep a translucent schematic where you build | Yes [L1] | Partly · CLIP-07 | BuildPali shows it only before placing |
| Show several schematics together | Yes [L1] | No · not in the command list | No schematic placements that stay in the game |
| See one layer at a time | Yes [L3] | Partly · GUI-14 | There is a window that cuts through the world, but not by schematic layer |
| List of materials needed | Yes [L3] | Yes · CMD-SCHEM-06 |  |
| Find where a build differs from the schematic | Yes [L3] | Yes · CMD-SCHEM-07 |  |
| Pick the right block automatically | Yes [L2] | No · not in the command list |  |
| Use in survival | Yes [L2] | Partly · ADM-PERM-09 | Only commands, when the server allows it |
| Use without a mod on the server | Yes [L2] | No · FEATURES | BuildPali's editing has to be on the server |
| Paste at once in creative | Yes [L6] | Yes · CLG-PASTE-01 |  |
| Paste on a server with command permission only | Yes `/setblock` [L6] | No · FEATURES |  |
| Save container contents in singleplayer | Yes [L1] | Yes · SCH-04 |  |
| Save container contents on a server | Partly [L1] | Yes · SCH-04 | Litematica needs another mod on the server |
| Change blocks inside a loaded schematic | Yes [L5] | Partly · CMD-EDIT-03 | Paste, edit and save again |
| Replace one block throughout a schematic | Yes [L5] | Partly · CMD-EDIT-03 | After pasting |
| A selection of several named parts | Yes [L4] | Partly · CMD-SELECTION-12 | You can save several named selections, but not as parts of one schematic |
| Save a selection to a file | Yes [L4] | Yes · SELG-STORE-01 |  |
| Make a selection from a placement | Yes [L4] | Partly · CMD-CLIP-05 | Select where it was pasted |
| Rotate and move a schematic | Yes [L3] | Yes · CLG-ROT-01 |  |
| Nudge with the wheel | Yes [L7] | Partly · GUI-01 | With a gizmo |
| Shortcuts with several keys | Yes [L3] | Yes · GUI-20 |  |
| Build automatically (printer) | No [L7] | No · not in the command list | Litematica's description leaves this to another mod |
| Undo | No [S15] | Yes · CMD-HISTORY-01 |  |
| See schematics under water | Yes [L3] | Not known |  |
| Older game versions | Yes [L7] | No · FEATURES |  |
| Manage versions of a schematic | Yes [S16] | No · not found in the code |  |
| Paste repeatedly in a grid | Yes [S17] | Partly · CMD-EDIT-13 | Paste, then stack |
| Tools to fill, replace, move and delete | Yes [S17] | Yes · CMD-EDIT-02 |  |
| Prevent placing where it differs from the schematic | Yes [S16] | No · not found in the code |  |
| Export a paste as a function file | Yes [S16] | No · not found in the code |  |
| Highlight needed materials in storage | Yes [S16] | No · not found in the code |  |

### 4.2 Effortless Building

| Feature | Effortless Building | BuildPali | Notes |
|---|---|---|---|
| Place a block, line, wall, floor or box with two or three clicks | Yes [E1] | Partly · GS-TOOL-03 | With selections and the shape tool, not by placing the held block directly |
| Diagonal line | Yes [E1] | Yes · CMD-EDIT-10 |  |
| Diagonal wall | Yes [E1] | Partly · `/bp generate path surface` |  |
| Sloped floor | Yes [E1] | Partly · `/bp generate path surface` |  |
| Circle, cylinder, cone, sphere | Yes [E1] | Yes · CMD-SHAPE-01 |  |
| Hollow out | Yes [E1] | Yes · CMD-SHAPE-02 |  |
| Standing circle | Yes [E1] | Yes · CMD-SHAPE-05 |  |
| Lock the preview and look around | Yes [E1] | Yes · GS-GHOST-01 |  |
| Move the preview with arrow keys | Yes [E1] | Partly · GUI-01 | With a gizmo |
| Mirror | Yes [E1] | Yes · GUI-08 |  |
| Mirror for blocks placed by hand | Yes [E1] | Not known |  |
| Array (repeated placing) | Yes [E1] | Partly · CMD-EDIT-13 | Stacks what is already built |
| Radial symmetry with many parts | Yes [E1] | Partly · GUI-08 | Four parts only |
| Random mix of blocks | Yes [E1] | Yes · CMD-PAT-01 |  |
| Empty space in the mix | Yes [E1] | Yes · CMD-PAT-01 |  |
| Replace only air, only blocks, only the offhand block | Yes [E1] | Partly · CMD-MASK-01 | With masks. The offhand block is not read |
| Use a tool on the blocks of a shape (strip bark, make paths) | Yes [E1] | Partly · `/bp tool brush item` | With a brush |
| Use blocks from the inventory | Yes [E1] | No · ADM-PERM-09 |  |
| Survival limits on distance and number | Yes [E1] | Partly · ADM-CFG-02 | Size of brushes and shapes, number of blocks edited |
| Use up tool durability | Yes [E1] | No · ADM-PERM-09 |  |
| Undo and redo | Yes [E1] | Yes · CMD-HISTORY-01 |  |
| Take materials from storage mods | Yes [E1] | No · ADM-PERM-09 |  |
| Follow land protection mods | Yes [E1] | Partly · ADM-LAND-01 | Mods that use the Common Protection API, and Open Parties and Claims |
| Radial menu | Yes [E1] | Not known |  |

### 4.3 Effortless Structure

| Feature | Effortless Structure | BuildPali | Notes |
|---|---|---|---|
| Pyramid, dome | Yes [E2] | Yes · CMD-SHAPE-01 |  |
| Arc-shaped line and wall | Yes [E2] | Partly · CMD-GEN-CURVE-01 | Curve through three or more points |
| Floor that follows the ground | Yes [E2] | Partly · CMD-EDIT-04 | By placing on top. Paths follow the ground with `ground=true` |
| Fill a connected area | Yes [E2] | Yes · TL-05 |  |
| Repeat by rotating | Yes [E2] | Yes · code only: `RevolveMath` | `edit revolve` |
| Paste history | Yes [E2] | Yes · CLG-HIST-02 |  |
| Library of copies | Yes [E2] | Yes · SCH-05 |  |
| Copy with container contents | Yes [E2] | Yes · SCH-04 |  |
| Land protection: FTB Chunks | Yes [E2] | Partly · ADM-LAND-01 | Only through the Common Protection API. Not checked directly |
| 20 languages | Yes [E2] | Partly · NF-08 | 2 |
| Several loaders and game versions | Yes [E2] | No · FEATURES |  |
| Join a server that uses another loader | Yes [E2] | No · FEATURES |  |
| Load Litematica files | Yes [E@4.0.0] | Yes · CMD-SCHEM-02 |  |
| Replace or break only chosen blocks (list) | Yes [E@4.1.0] | Partly · CMD-MASK-01 | With masks |

### 4.4 WorldPainter

| Feature | WorldPainter | BuildPali | Notes |
|---|---|---|---|
| Draw from above like a map, outside the game | Yes [P8] | No · not in the command list | BuildPali works only in the game |
| Raise and lower height | Yes [P8] | Yes · CMD-EDIT-RAISE-01 |  |
| Flatten | Yes [P8] | Yes · `/bp tool brush flatten` |  |
| Smooth | Yes [P8] | Yes · CMD-EDIT-20 |  |
| Mountain tool | Yes [P8] | Partly · CMD-EDIT-RAISE-01 | By raising with sloped edges |
| Flood with water or lava | Yes [P8] | Partly · CMD-NEAR-02 |  |
| Make a world from a heightmap | Yes [P8] | Partly · CMD-GEN-03 | Makes ground in an existing world |
| Merge with an existing world | Yes [P8] | Not known |  |
| Grayscale image brushes | Yes [P5] | Yes · BR-09 |  |
| Sort brushes into folders | Yes [P5] | No · not found in the code |  |
| Rotate brushes in steps of 15 degrees | Yes [P3] | Partly · `/bp tool brush heightmap` |  |
| Brush strength with number keys | Yes [P8] | Not known |  |
| Pen pressure on a tablet | Yes [P3] | No · not found in the code |  |
| Apply to the whole terrain at once (global operations) | Yes [P8] | Partly · CMD-SELECTION-13 | Within the selection limit |
| Cave layers: floor and ceiling height separately | Yes [P2] | No · CMD-EDIT-CAVES-01 |  |
| Draw the cave floor separately | Yes [P2] | No · CMD-EDIT-CAVES-01 |  |
| Mark where the game adds trees and ores | Yes [P10] | Partly · GEN-09 | Features are placed one at a time |
| Forest layers from tree schematics | Yes [P6] | Yes · `/bp tool brush scatterclipboard` |  |
| Biome map from a seed | Yes [P1] | No · not in the command list |  |
| Scripts (JavaScript) | Yes [P11] | No · FEATURES |  |
| Scripts on a server without a screen | Yes [P11] | No · FEATURES |  |
| Plugins | Yes [P9] | Partly · NF-10 | Public API for other mods |
| Modded blocks | Yes [P4] | Not known |  |
| Change things while the game runs | No [P8] | Yes · CMD-EDIT-01 | A program that exports to files |
| Draw rivers | Yes [S18] | No · not found in the code | With the bed and banks |
| Underground canyons | Yes [S19] | No · not found in the code |  |
| Lumps of chosen blocks underground | Yes [S20] | Yes · CMD-EDIT-ORE-01 |  |
| Cover the ground with a layer | Yes [S21] | Yes · CMD-EDIT-04 |  |
| Cover with snow and freeze water | Yes [S22] | Partly · CMD-EDIT-18 | Snow only |

### 4.5 FastAsyncVoxelSniper

| Feature | FastAsyncVoxelSniper | BuildPali | Notes |
|---|---|---|---|
| Shoot directly with an arrow or gunpowder | Yes [V1] | Partly · BRG-USE-01 | Bind a brush to any item |
| A set of brushes for each item (toolkit) | Yes `/btool assign` [V1] | Yes · CMD-TOOL-GIVE-01 |  |
| Sizes 0 to 500 | Yes [V1] | Partly · ADM-CFG-02 | Up to 128 |
| Different size limits by permission | Yes [V1] | No · ADM-CFG-02 |  |
| Back to the previous brush | Yes [V1] | Yes · BRG-HIST-01 |  |
| In-game description for each brush | Yes [V1] | Yes · CMD-HELP-01 |  |
| Permission for each brush | Yes [V1] | Not known |  |
| Combining what to place and replace (performers) | Yes [V1] | Partly · CMD-MASK-01 | With patterns and masks |
| Only blocks on a list, or all but those | Yes [V1] | Yes · CMD-MASK-02 |  |
| Set the four erosion values directly | Yes [V1] | Yes · `/bp tool brush morph` |  |
| Presets such as melt | Yes [V1] | Not known |  |
| Cover with topsoil | Yes [V1] | Yes · `/bp tool brush layer` |  |
| Add to the underside | Yes [V1] | Not known |  |
| Blend (disc, ball and other shapes) | Yes [V1] | Partly · BR-12 | Ball only |
| Drain brush | Yes [V1] | Partly · code only: `FluidBrush` |  |
| Checkered disc | Yes [V1] | Not known |  |
| Ring | Yes [V1] | Partly · CMD-SHAPE-02 |  |
| Ellipse | Yes [V1] | Yes · CMD-SHAPE-06 |  |
| Dome | Yes [V1] | Yes · CMD-SHAPE-01 |  |
| Jagged line | Yes [V1] | Not known |  |
| Triangle from three points | Yes [V1] | Partly · `/bp generate path surface` |  |
| Circle from three points | Yes [V1] | No · not in the command list |  |
| Canyon | Yes [V1] | Not known |  |
| Turn into ocean | Yes [V1] | No · not in the command list |  |
| Regenerate a chunk | Yes [V1] | Yes · CMD-EDIT-25 |  |
| Spiral staircase | Yes [V1] | No · not in the command list |  |
| Rotate inside the brush in 2D and 3D | Yes [V1] | Partly · CMD-EDIT-17 | With a selection |
| Find ores (scanner) | Yes [V1] | Partly · CMD-SELECTION-COUNT-01 |  |
| Summon and remove entities | Yes [V1] | Partly · CMD-NEAR-05 |  |
| Lightning, meteors, heat ray | Yes [V1] | Partly · CMD-SYS-ARGS-06 | Lightning with a command brush |
| Overwrite sign text | Yes [V1] | Yes · `/bp near sign` |  |
| Clone stamp | Yes [V1] | Yes · BRG-CLIP-01 |  |
| Random from a list of stencils | Yes [V1] | Not known |  |
| Ruler | Yes [V1] | Yes · code only: `RulerLabelRenderer` |  |
| See redstone power | Yes [V1] | No · not in the command list |  |
| Make a shoreline (in development) | Yes [V1] | No · not in the command list |  |
| Teleport to the ground above coordinates | Yes `/goto` [V1] | Partly · CMD-NAV-01 |  |
| Client screen | Not known | Yes · GUI-21 |  |
| Plant trees | Yes [S23] | Yes · TL-01 |  |
| Rotate all redstone parts at once | Yes [S24] | No · not found in the code |  |
| Pile up a snow cone | Yes [S25] | No · not found in the code |  |
| Mount entities | Yes [S26] | Not known |  |

### 4.6 Vanilla commands and blocks

| Feature | Vanilla commands and blocks | BuildPali | Notes |
|---|---|---|---|
| Fill | Yes [M6] | Yes · CMD-EDIT-01 |  |
| Fill only empty space | Yes [M6] | Yes · CMD-MASK-04 |  |
| Only the outside, leaving the inside | Yes [M6] | Yes · CMD-EDIT-08 |  |
| Only the outside, emptying the inside | Yes [M6] | Partly · CMD-EDIT-11 | Fill, then hollow |
| Break and drop items | Yes [M6] | Not known |  |
| Place without updates | Yes [M6] | Yes · CMD-SYS-PERF-02 | An option of versions newer than 1.21.1 |
| Replace only one block | Yes [M6] | Yes · CMD-EDIT-03 |  |
| More than 32,768 blocks at once | Partly [M6] | Yes · NF-02 | Vanilla raises it with a game rule |
| Copy | Yes [M4] | Yes · CMD-EDIT-14 |  |
| Copy without air | Yes [M4] | Yes · CMD-EDIT-15 |  |
| Copy to an overlapping place | Yes [M4] | Yes · CMD-EDIT-14 |  |
| Copy to another dimension | Yes [M4] | Not known |  |
| Fill biomes | Yes [M7] | Yes · UT-08 |  |
| Change only one biome | Yes [M7] | Partly · CMD-MASK-04 |  |
| Place features and structures | Yes [M8] | Yes · GEN-09 |  |
| Build with jigsaws | Yes [M8] | No · not found in the code |  |
| Place a saved structure | Yes [M8] | Yes · CMD-SCHEM-01 |  |
| Save with a structure block (up to 48 blocks) | Yes [M3] | Yes · CMD-SCHEM-01 |  |
| Place a structure partly (integrity) | Yes [M3] | Partly · CMD-MASK-04 | With a chance mask |
| Change block states (debug stick) | Yes [M1] | Yes · TL-03 |  |
| Summon entities | Yes [M10] | Yes · CMD-ENTITY-01 |  |
| Change entity data | Yes [M5] | Yes · GUI-16 |  |
| Run from a command block | Not known | Yes · CMD-RUN-04 |  |
| Run many lines from a function file | Not known | Yes · CMD-RUN-04 |  |
| Undo | Not known | Yes · CMD-HISTORY-01 | No such command found in vanilla |
| Use with a selection instead of coordinates | No [M6] | Yes · SELG-WAND-01 |  |

## 5. What other tools have and BuildPali does not

Listed in the order we think builders will miss them. The order is the author's judgment, not a survey. "Build" is only a suggestion and is not on the roadmap.

### 5.1 Look at these first

| No. | Missing | Where it is | Suggestion | Why, and what to do now |
|---|---|---|---|---|
| 1 | Moving biomes with blocks (move, stack) | WorldEdit, FAWE | Build | Grass and water colors change when terrain is moved. Copy and paste carry biomes with `-b`; after a move or stack, set them again with `/bp edit biome set` |
| 2 | Path tool: width and block at each point | Axiom | Left out | We decided to stop at a width for the start and end (`width=7..3`) and a material mixed along the path (`gradient(path,...)`) |
| 3 | Placing options: combine overlapping blocks, settle onto the ground | Axiom | Build | Without them you adjust the height every time you place trees or houses on a slope, with the gizmo or `at=` |
| 4 | Viewing aids: biome colors, reference image, brightness, collision shapes and light blocks, water transparency | Axiom | Build | They only change the screen, so there is little risk. We suggest biome colors and the reference image first |
| 5 | Move and stack diagonally or by any distance | WorldEdit, Axiom | Build | Makes diagonal stairs and roofs in one line. Now you run `/bp edit move` twice or more, once per axis |
| 6 | Filling empty space in an object | Axiom | Build | Closes the holes left by rotating or enlarging in one go. Now you fix each with `/bp near fill` and the fill gaps brush |
| 7 | Scripts with loops | WorldEdit, FAWE, Axiom | Already there (partly) | We decided not to add a language (`CMD-TEMPLATE-04`). Repeat `/bp edit clone` with `for=(i=1..5)` or use a macro for several lines. Ask players whether they need a tool that places several blocks from one cell first |
| 8 | More shapes: polyhedra, regular polygons, spirals, superellipsoids, wall thickness | WorldEdit, FAWE, Axiom | Build | We suggest wall thickness and regular polygons first, then spirals. Now they need a formula in `/bp edit generate` |
| 9 | Clipboard stamp brush options: air, entities, biomes | WorldEdit, FAWE, Axiom | Build | Random rotation and flipping work in the editor and clipboard brush. Mix several shapes with `/bp schematic loadall` |
| 10 | Click a block to see who changed it | FAWE | Build | Admins of shared servers look for it. The history is already there; only a tool to show it is missing. Now use `/bp history find` |
| 11 | Annotations seen together, image and outline annotations | Axiom | Build | Teams use them to mark places and tasks. Now only you see yours |
| 12 | Restore only a chosen area from a world backup | WorldEdit, FAWE | Build (later) | Recovers from accidents that are not in the history (explosions, other mods). Areas saved earlier come back with `/bp history snapshot` |
| 13 | Use blocks from the inventory in survival | WorldEdit, FAWE | Left out | BuildPali is for building servers and creative mode. Counting materials would also change undo and the job queue |
| 14 | Paper and NeoForge servers | WorldEdit, FAWE, Axiom | Already planned | Other loaders and versions are in the [roadmap](../ROADMAP.md). This has the largest effect on how many people can use it |

### 5.2 The rest

| Suggestion | Missing | Why, and what to do now |
|---|---|---|
| Build | Fill the hollow with another block; regenerate with another seed; regenerate biomes too; remove water plants too; fill in other directions; several layers of snow; pile up snow (layers); shares with a mask; sort by date; only the top / only the bottom | Each needs only a small option |
| Build | Magic wand: sideways only, on and off; magic wand: drag to pick several kinds; manhattan distance, angle; measure along several points, divide; measure by drawing a circle; symmetry: around block edges and corners; symmetry: for blocks placed by hand too; brush shape: octahedron; brush shape: ellipsoid, capsule, double cone, cone; rotation method: RotSprite; Smooth 2x and 3x (Scale2x, 3x); text: smooth with stairs and slabs; tags and author; mask, pattern and clipboard with the wheel | Options of tools on screen |
| Build (later) | Cuboid that grows with each click; lay out blocks in a color space; shapes that melt together (metaballs); triangle strips and fans; scatter: extend the bottom to the ground; scatter: adjust each one before placing; scatter: on walls and ceilings; set height and rarity for each ore; set the caves' size, height and clusters; noise: Worley, metaballs, white noise; noise: octaves, strength, warping; noise: a different size on each axis; rotate: three axes; replace with a pattern; random or in turn from several transforms; catenary curving upward; clipboard still there after a restart; group displays; copy displays as an item; teleport to another player (list on screen); empty hand: to stairs, slabs or mossy blocks; no flying inertia; flying: toward where you look; switching hotbars: to the one that has the item; click small blocks as if they were full size; break water by hand; do not open chests while holding a block; show pressed keys; set biomes by formula; let the formula choose the block too; ban blocks; a folder for each player; turn abilities on and off by command | Few people need them, or something similar is possible now |
| Already there | Set several corners with one command | Use `/bp selection pos1` and then `/bp selection pos2` |
| Already there | Select chunks by chunk coordinates | Stand in the chunk and use `/bp selection chunk` |
| Already there | Remove mobs: choose animals, pets, villagers and so on | Remove animals by writing their type in `/bp near remove entity` |
| Already there | Share over the internet; load directly from a URL | Exchange a text code with `/bp schematic code`. We decided not to run a web service |
| Already there | Load an image from a URL | Put the image in the folder and use `/bp generate image`. Letting a server load any address is a security risk |
| Already there | The whole clipboard at every block | Use `/bp schematic loadall` with `/bp tool brush scatterclipboard` |
| Already there | Change the kind by regular expression | Choose them with the mask `regex('…')` and change them with `/bp edit remap material` |
| Already there | Copy a connected object and stamp it | Select the connected blocks with `/bp selection connected`, copy them and stamp with the clipboard brush |
| Left out | Import history; delete chunks; edit another world; change the placing order | The reason is under "out of scope" in FEATURES |
| Left out | Axiom blueprint .bp | The file format is not public. Export as `.schem` in Axiom and it can be read |
| Left out | Deform formula that reads the clipboard; regenerate with a chosen biome; regenerate into the clipboard; include structure void blocks; remove entities where you paste; selection to CSV; export for older game versions; falling sphere; a separate offhand brush; search the game's registries; mark blocks missing in other versions; see blocks of a Bedrock resource pack; choose land you may edit | Little use for building, or does not fit a mod for one game version |
| Build (later) | Preview of the noise | A small picture in the options window before you paint |

### 5.3 Only in the tools of section 4

Counted separately from 5.1. Here too the first row is missed most.

| No. | Missing | Where it is | Suggestion | Why, and what to do now |
|---|---|---|---|---|
| 1 | Keep schematics in the world and build layer by layer, several at once | Litematica | Build | This is why people who build by hand use Litematica. BuildPali's preview is shown only before placing. Checking afterward (CMD-SCHEM-07) is already there |
| 2 | Radial symmetry with many parts | Effortless Building | Build | For round buildings. Now up to four parts. Repeat what is built with `/bp edit revolve` |
| 3 | Place lines, walls and floors directly with the held block | Effortless Building | Build (later) | Now you select and fill |
| 4 | Spiral staircase | FastAsyncVoxelSniper | Build (later) | Now you make the shape with a formula |
| 5 | Different size limits by permission | FastAsyncVoxelSniper | Already there | Give each permission group its limits (ADM-CFG-10) |
| 6 | Pick the right block automatically | Litematica | Build (later) | Makes sense only with number 1 |
| 7 | Build with jigsaws | Vanilla | Left out | Use vanilla's `/place jigsaw` |
| 8 | Materials from the inventory, tool durability, storage mods | Effortless Building | Left out | BuildPali is for creative mode and building servers |
| 9 | Drawing a whole map outside the game, biome map from a seed, pen pressure | WorldPainter | Left out | A different kind of tool. Make the large forms with WorldPainter and refine them with BuildPali |
| 10 | Redstone power, lightning, meteors, heat ray, turning into ocean | FastAsyncVoxelSniper | Left out | Little use for building |
| 11 | Drawing rivers (with bed and banks) | WorldPainter | Build (later) | Now done in parts with `/bp near sculpt` and filling with water |
| 12 | Preventing wrong placement, highlighting materials in storage | Litematica | Build (later) | Makes sense only with number 1 |
| 13 | Versions of schematics, pastes as function files, rotating redstone, snow cones, underground canyons | Litematica, FastAsyncVoxelSniper, WorldPainter | Left out | Few people need them. Tell versions apart by schematic names and the edit history |

## 6. Where others are better, and where the same name gives another result

### 6.1 Both can do it, the other does it better

| Feature | Better | Difference |
|---|---|---|
| Auto shading | Axiom | Has sun angle, ambient occlusion, reflections and dithering. BuildPali has one light direction and a palette |
| Kinds of shapes | Axiom | More of them, such as polyhedra, spirals and regular polygons, adjusted with a gizmo before placing |
| Path tool | Axiom | Sets thickness and block at each point. BuildPali sets only the width at the start and end and mixes the material along the path |
| Noise painting | Axiom | Choose the kind of noise, octaves and a different size on each axis |
| Height and terrain tools | Axiom | Set block share and edges when smoothing, and make cone-shaped slopes |
| Ruler | Axiom | Angles, Manhattan distance, several points and circles |
| Water | Axiom | A brush with flow length and quality. BuildPali fills or drains a ball |
| Viewing options | Axiom | Biome colors, collision shapes, reference image, brightness, water transparency |
| Scripts | WorldEdit, FAWE, Axiom | Loops and variables. BuildPali has formulas and a repeat option |
| Ores and caves | FAWE | Set the height and rarity of each ore and the size and height of caves |
| Transforms | FAWE | Also rotation on three axes, replacing with a pattern, and transforms in turn or at random |
| Brush wheel | FAWE | Besides size and distance, the wheel changes mask, pattern and clipboard |
| Land protection | FAWE | Supports several protection plugins directly |
| Building from a schematic | Litematica | Shows it in the world layer by layer and picks the right block |
| Survival | Effortless Building | Uses materials from the inventory and tool durability |
| Large terrain from scratch | WorldPainter | Draws a whole map outside the game |
| Brush size | FastAsyncVoxelSniper | Up to 500. BuildPali goes up to 128 |
| Platforms and languages | WorldEdit, Effortless Structure | Several loaders and game versions, and more languages |

### 6.2 Same name, different result

These compare the rules written in the documentation.

| Feature | WorldEdit·FAWE | BuildPali |
|---|---|---|
| Where a paste goes | Keeps the relation to where you stood when copying | Puts the clipboard's lowest corner where you stand (CLG-PASTE-01) |
| Naturalize | Grass on top, three blocks of dirt, stone below | Grass on top, two blocks of dirt, the rest unchanged (CMD-EDIT-05) |
| Rotation other than 90 degrees | Recommends multiples of 90 degrees, as it does not interpolate | Rotates in a way that keeps the number of blocks (CLG-ROT-02) |
| Smooth | Smooths by height | Smooths in 3D when there are caves or overhangs (BRG-SMOOTH-04) |
| Restoring snapshots | Reads from world backups | Reads from areas saved earlier (CMD-HISTORY-SNAPSHOT-01) |
| Density of forests and flowers | 0~100 | 0 to 1. Converted for you when you use WorldEdit's names |
| Comma in masks | WorldEdit: "or" between blocks | Uses logic signs instead. Typed the WorldEdit way, the corrected form is shown (CMD-MASK-05) |
| Falling block brush | An option drops them from the highest point | Drops them only within the brush's radius (BRG-GRAV-01) |

For tools with the same name in Axiom (shatter, melt, roughen, distort), results cannot be compared from documentation, so they are in section 8.

## 7. Only in BuildPali

### 7.1 Checked and missing in WorldEdit, FAWE and Axiom

For WorldEdit and FAWE, missing in the full command list; for Axiom, in the lists of tools, menus and commands. Based on the official documentation on 2026-12-29 and the screens of Axiom 6.0.5 on 2026-12-30. Features not written in the documentation may still exist.

- Drag a sphere, cylinder or ellipsoid (GS-TOOL-03)
- Check whether it can be walked on (CMD-SELECTION-CHECK-01)
- Check for blocks that will fall (CMD-SELECTION-CHECK-03)
- Exchange two blocks (CMD-EDIT-26)
- Place lights for a wanted brightness (CMD-EDIT-LIGHT-PLACE-01)
- Find dark places (CMD-EDIT-LIGHT-DARK-01)
- Trees with a shape of your own (CMD-GEN-07)
- Map art (flat and stepped) (CMD-GEN-12)
- Maze (CMD-GEN-MAZE-01)
- Maze: several floors, exits, difficulty (CMD-GEN-MAZE-06, CMD-GEN-MAZE-11)
- Rotation method: shear that keeps the number of blocks (CLG-ROT-02)
- Hollow or fill the clipboard (CLG-APPLY-01, CLG-APPLY-02)
- 3D file to view on the web (.html) (code only: `Web3DViewerExporter`)
- Check a build against the schematic (CMD-SCHEM-07)
- Group several edits into one (`/bp history compound start`)
- Save an area as a snapshot (CMD-HISTORY-SNAPSHOT-01)
- Undo selection, clipboard and tools separately (CMD-HISTORY-02)
- Mix with exact numbers (CMD-PAT-14)
- Pick one for the whole edit (CMD-PAT-13)
- Avoid blocks that would not survive (sand over nothing and so on) (CMD-PAT-12)
- Brightness (code only: `BrightnessMask`)
- Paint a natural surface at once (grass, sand and so on) (CMD-PAT-10)
- Move and rotate entities by command (CMD-ENTITY-03)
- Pregenerate chunks (`/bp world chunk pregenerate`)
- Command palette (find and run) (GS-PAL-01)
- See and copy screen actions as commands (CMD-FORM-02)
- Short names (aliases) (CMD-SYS-ALIAS-01)
- Arguments in aliases (CMD-SYS-ALIAS-02)
- Record commands and run them again (macros) (CMD-SYS-MACRO-01)
- Repeat a command with changing values by one option (CMD-OPT-05)
- Saved variables that work in any command ($name) (CMD-SYS-ARGS-01)
- Use a file's lines one by one in a command option (CMD-OPT-08)
- Editing by asking (AI) (CMD-AI-01)
- Connect other AI tools (MCP) (CMD-AI-MCP-01)
- Rate a building (CMD-AI-07)
- Find structures around you as objects (CMD-OBJECT-01)
- Moving an object restores what it covered (CMD-OBJECT-14)
- Pause and resume edits (CMD-SYS-JOB-02)

### 7.2 Found in no tool, but not checked in at least one

Which tool was not checked is shown by "Not known" in section 3. We do not call these "only in BuildPali".

- To the limit only up / only down (CMD-SELECTION-13)
- Shapes you can still change after placing (CMD-OBJECT-19)
- Exchange as a text code (CMD-SCHEM-05)
- Undo leaves blocks others changed later (CMD-HISTORY-03)
- Branches (the old branch stays when you edit after undoing) (`/bp history branch list`)
- Numbering inside NBT values (CMD-PAT-16)
- Undo changes to brush settings (BRG-HIST-01)
- Edit armor stand poses (GUI-15)
- Colors for blocks replaced and blocks that cannot change (GS-GHOST-02)
- Resize an object again (CMD-OBJECT-12)
- Canceling takes back what had changed (CMD-SYS-JOB-02)

Material lists and checking against a schematic are in Litematica, and vanilla commands can move entities, so those are left out. The lists above were not checked one by one against the tools of section 4.

## 8. Still to check

A "Not known" that is not listed here would not change any decision, so it stays.

### 8.1 To collect from servers at once

Collected with the same script on two test servers (FAWE on Paper, WorldEdit on Fabric). This has not been run yet. The result will name the plugin and game versions.

**1. All commands.** From the console, every page from `//help -p 1`, then `//help <command>` for each, and `//help -s <command>` where there are subcommands. One line for each command: name, aliases, arguments, options, description. "No" in section 3 rests only on the official lists, so it is corrected if the command appears here.

**2. Tab completion.** As a player in the game, type the following and note the suggestions.

| Type | Rows it decides |
|---|---|
| `//set `, `//set #`, `//set ##`, `//set ^`, `//set *`, `//set p` | All patterns, block at the first corner, random from a tag with random states |
| `//gmask `, `//gmask #`, `//gmask ~`, `//gmask \|` | All masks, all around with corners |
| `//sel `, `//sel fuzzy ` | The 10 magic wand rows (FAWE) |
| `//expand 5 `, `//shift 5 ` | Diagonal directions, up only and down only |
| `//schem save -f `, `//schem load -f ` | File format rows |
| `/brush `, and `/brush <name> ` for each brush | All brushes and options, brush shapes, piling up snow |
| `//world `, `/worldedit ` | Editing another world, messages that trace an edit |

**3. Commands that answer in text.** Select a box 5 blocks wide on flat ground, run them, and keep the message and the result of `/data get block`.

| Run | Rows it decides |
|---|---|
| `//schem formats` | Reading `.nbt`, writing `.litematic` |
| `//set oak_sign\|a\|b`, `//set player_head\|<name>`, `//set pos1`, `//set ##*slabs` | Text on signs, head skin, block at the first corner, tag with states (FAWE) |
| `//sphere stone 2.5` | Sizes with decimals (FAWE) |
| `//copy`, then `//paste` in another world | Take it to another world |
| `//copy` `//rotate 90` `//undo` `//paste` | Undo clipboard transforms |
| Two players: A runs `//set stone`, B changes one of the blocks, A runs `//undo` | Undo leaves blocks others changed later (FAWE) |
| FAWE: `//rollback` A, then `//history restore` | How far a rollback is taken back. The text in section 3.4 of [Coming from WorldEdit](guides/FROM_WORLDEDIT.md) depends on this |

Also copy `worldedit-config.yml`, `config.yml` (FAWE) and `worldedit.properties` (Fabric) from the settings folder to check the default size of the history and the command log.

### 8.2 To look at in the game

Each is finished in one visit.

- [ ] **BuildPali alone, on screen.** "Yes" if it is there, otherwise moved to section 5: aligning the move gizmo with an object, moving path points and the paste preview with a gizmo, pushing a one-block-thick face, sizes with decimals, the box brush shape, painting biomes by the column, fixing both ends of a gradient, fine adjustment and middle-click of displays.
- [ ] **Joining a BuildPali server without the mod.** Select, edit and undo with commands only. If it works, "use without a mod in the client" can go in the description.
- [ ] **Axiom and BuildPali on the same hill at the same size.** Smooth, melt, weld, roughen and shatter side by side. Clear differences go in 6.2, and where ours is worse we fix it.
- [ ] **The same building turned by 22.5 and 45 degrees.** Count the missing blocks with Axiom's two rotation methods and with BuildPali. This decides whether "shear that keeps the number of blocks" in 7.1 can be claimed.
- [ ] **What is left in Axiom.** Whether sizes beyond the slider (such as a sphere 300 wide) are really built, and how permissions and limits work on a server with several players. Large edits, the clipboard after a restart and the expand window have been checked (section 9).
- [ ] **With FTB Chunks installed**, edit someone else's land. If it is not prevented, the land protection text is corrected.

## 9. What was read

All read on 2026-12-29.


### WorldEdit documentation (29 pages)

[W1] commands, [W2] config, [W3] faq, [W4] index, [W5] install, [W6] localisation, [W7] permissions, [W8] quickstart, [W9] source-code, [W10] support, [W11] usage, [W12] usage/clipboard, [W13] usage/general, [W14] usage/general/history, [W15] usage/general/masks, [W16] usage/general/patterns, [W17] usage/general/sessions, [W18] usage/generation, [W19] usage/navigation, [W20] usage/other, [W21] usage/other/craftscripts, [W22] usage/other/expressions, [W23] usage/regions, [W24] usage/regions/regionops, [W25] usage/regions/selections, [W26] usage/snapshots, [W27] usage/tools/brushes, [W28] usage/tools/tools, [W29] usage/utilities

### FAWE documentation (24 pages)

[F1] api/api-examples, [F2] commands-in-detail/administrative, [F3] commands-in-detail/analysis, [F4] commands-in-detail/basic-commands, [F5] commands-in-detail/biomes, [F6] commands-in-detail/commands, [F7] commands-in-detail/geometry, [F8] commands-in-detail/nature, [F9] commands-in-detail/navigation, [F10] commands-in-detail/schematic, [F11] commands-in-detail/selection, [F12] customization/configuration, [F13] customization/permissions, [F14] features/brushes, [F15] features/main-commands-and-permissions, [F16] features/masks, [F17] features/patterns, [F18] features/selection, [F19] features/tool-items, [F20] features/transforms, [F21] getting-started/faq, [F22] getting-started/installation, [F23] home, [F24] index

### Axiom documentation (95 pages)

[A1] advanced/commands, [A2] advanced/configuration, [A3] advanced/intro, [A4] editor/windows/blueprints, [A5] builder/buildertools/clone, [A6] builder/buildertools/erase, [A7] builder/buildertools/extrude, [A8] builder/buildertools/intro, [A9] builder/buildertools/move, [A10] builder/buildertools/setupsymmetry, [A11] builder/buildertools/smear, [A12] builder/buildertools/stack, [A13] builder/colourpicker, [A14] builder/gradienthelper, [A15] builder/intro, [A16] builder/marker, [A17] contextmenu/blockattributes, [A18] contextmenu/capabilities/bulldozer, [A19] contextmenu/capabilities/forceplace, [A20] contextmenu/capabilities/intro, [A21] contextmenu/capabilities/noupdates, [A22] contextmenu/capabilities/replacemode, [A23] contextmenu/capabilities/tinker, [A24] contextmenu/displayentities, [A25] contextmenu/intro, [A26] editor/gizmos, [A27] editor/intro, [A28] editor/mainmenubar/edit, [A29] editor/mainmenubar/file, [A30] editor/mainmenubar/intro, [A31] editor/mainmenubar/operations, [A32] editor/mainmenubar/select, [A33] editor/mainmenubar/view, [A34] editor/placement, [A35] editor/selections, [A36] editor/toolpresets, [A37] editor/windows/activeblock, [A38] editor/windows/clipboard, [A39] editor/windows/history, [A40] editor/windows/intro, [A41] editor/windows/inventory, [A42] editor/windows/keybinds, [A43] editor/windows/palette, [A44] editor/windows/styleeditor, [A45] editor/windows/targetinfo, [A46] editor/windows/textannotations, [A47] editor/windows/toolmasks, [A48] editor/windows/tooloptions, [A49] editor/windows/views, [A50] editor/windows/worldproperties, [A51] index, [A52] intro, [A53] other/commerciallicense, [A54] other/intro, [A55] other/resources, [A56] other/whitelist, [A57] tools/drawing/freehanddraw, [A58] tools/drawing/intro, [A59] tools/drawing/melt, [A60] tools/drawing/modelling, [A61] tools/drawing/path, [A62] tools/drawing/rock, [A63] tools/drawing/sculptdraw, [A64] tools/drawing/shape, [A65] tools/drawing/stamp, [A66] tools/drawing/text, [A67] tools/drawing/weld, [A68] tools/fluid/floodfill, [A69] tools/fluid/fluidball, [A70] tools/fluid/intro, [A71] tools/heightmap/elevation, [A72] tools/heightmap/intro, [A73] tools/heightmap/slope, [A74] tools/intro, [A75] tools/manipulation/distort, [A76] tools/manipulation/extrude, [A77] tools/manipulation/intro, [A78] tools/manipulation/modify, [A79] tools/manipulation/roughen, [A80] tools/manipulation/shatter, [A81] tools/manipulation/smooth, [A82] tools/painting/biomepainter, [A83] tools/painting/gradientpainter, [A84] tools/painting/intro, [A85] tools/painting/noisepainter, [A86] tools/painting/painter, [A87] tools/painting/scriptbrush, [A88] tools/selection/boxselect, [A89] tools/selection/freehandselect, [A90] tools/selection/intro, [A91] tools/selection/lasso, [A92] tools/selection/magicselect, [A93] tools/utility/annotation, [A94] tools/utility/intro, [A95] tools/utility/ruler

### Release notes (versions used in the tables)

[A@1.5.0] 1.5.0, [A@2.0.0] 2.0.0, [A@2.4.2] 2.4.2, [A@2.5.0] 2.5.0, [A@2.7.0] 2.7.0, [A@2.8.1] 2.8.1, [A@3.1.0] 3.1.0, [A@3.2.1] 3.2.1, [A@4.2.0] 4.2.0, [A@4.4.0] 4.4.0, [A@4.6.2] 4.6.2, [A@4.9.0] 4.9.0, [A@5.0.0] 5.0.0, [A@5.1.0] 5.1.0, [A@5.4.1] 5.4.1, [A@6.0.0] 6.0.0, [A@6.2.0] 6.2.0, [A@Modrinth] axiom, [W@7.4.0] 7.4.0, [F@2.4.0] 2.4.0, [F@2.9.1] 2.9.1, [F@2.9.2] 2.9.2, [F@2.11.0] 2.11.0, [F@2.11.1] 2.11.1, [F@2.12.3] 2.12.3

### Public source code

[S1] WorldEdit ExpandCommands, [S2] WorldEdit MultiDirection, [S3] WorldEdit CuboidRegionSelector, [S4] WorldEdit QueryTool, [S5] WorldEdit PatternFactory, [S6] WorldEdit GenerationCommands, [S7] WorldEdit BuiltInClipboardFormat, [S8] WorldEdit SchematicCommands, [S9] WorldEdit BlockChange, [S10] WorldEdit LocalSession, [S11] WorldEdit EntityRemove, [S12] WorldEdit LocalConfiguration, [S13] WorldEdit PlatformCommandManager, [S14] WorldEdit EditSession, [S15] Litematica Hotkeys, [S16] Litematica Configs, [S17] Litematica ToolMode, [S18] WorldPainter River, [S19] WorldPainter Chasms, [S20] WorldPainter UndergroundPocketsLayer, [S21] WorldPainter GroundCoverLayer, [S22] WorldPainter Frost, [S23] FastAsyncVoxelSniper TreeSnipeBrush, [S24] FastAsyncVoxelSniper SetRedstoneRotateBrush, [S25] FastAsyncVoxelSniper SnowConeBrush, [S26] FastAsyncVoxelSniper JockeyBrush

### Issues

[IF109] FAWE 109, [IW1287] WorldEdit 1287, [IF501] FAWE 501, [IF1786] FAWE 1786, [IW2505] WorldEdit 2505, [IW2804] WorldEdit 2804

### Litematica

[L1] Basic-Operations, [L2] Easy-Place, [L3] Frequently-Asked-Questions, [L4] wiki, [L5] Schematic-Editing, [L6] Schematic-Pasting, [L7] litematica

### Effortless Building, Effortless Structure

[E@4.0.0] CHANGELOG.md, [E@4.1.0] CHANGELOG.md, [E1] effortless-building, [E2] effortless

### WorldPainter

[P1] BiomesViewer, [P2] CavesAndTunnels, [P3] Controls, [P4] CustomBlocks, [P5] CustomBrushes, [P6] CustomObjects, [P7] FAQ, [P8] KeyboardShortcuts, [P9] Plugins, [P10] Populate, [P11] Scripting, [P12] TitleIndex

### FastAsyncVoxelSniper

[V1] fastasyncvoxelsniper

### Vanilla (Minecraft Wiki)

[M1] Debug_Stick, [M2] Jigsaw_Block, [M3] Structure_Block, [M4] clone, [M5] data, [M6] fill, [M7] fillbiome, [M8] place, [M9] setblock, [M10] summon

### Axiom on screen

Seen in a new singleplayer world (creative) with only Axiom added. Its code and jar were not looked into.

| Link | What was seen |
|---|---|
| `G-menu` | The whole top menu with submenus, and the list of windows |
| `G-tools` | The option windows of 32 tools, and the lists of brush shapes, painting modes, noises, shapes and kinds of lines |
| `G-mask` | The conditions in the tool mask window: block, above, below, near, neighbor, touching, biome, height, angle, inside the selection, open sky, surface. Joined with or, and, not, and offset |
| `G-paste` | Copy and place options and the clipboard window. 441 blocks copied in the overworld were pasted in the End. After a restart the clipboard is empty |
| `G-hist` | After hollowing, placing a gold block in one empty place by command and undoing, the gold block is covered with stone too. A new edit after undoing removes the undone history. Selections are in the history too and can be undone and redone, but clearing the selection removes that history |
| `G-sel` | The expand and contract windows take one number for all directions. The distribution window shows block, count and share. The box selection's shrink button shrinks to blocks that are not air |
| `G-run` | Filling 3,375,000 blocks started at once without asking, light progress was shown on screen, and there was no button or key to cancel. Draining removed water, water plants and the water in waterlogged slabs |
| `G-win` | The replace window (one old block, one new block), the auto shade window, the list of shortcuts, the block picker |
| `G-cmd` | The five commands after `/axiom` in chat (settings, documentation, enable cheats, about, abilities on and off) |

### Size limits of Axiom's tools

The values when sliders are dragged all the way to the right in Axiom 6.0.5. The last column is what happened when a larger number was typed with Ctrl+click. "Accepted" means the number stayed in the field. Whether edits work at that size was checked only for the Painter at radius 60 (23,170 blocks were painted).

| Tool | Item | Default | End of slider | Typing a larger number |
|---|---|---|---|---|
| Magic Select | Count limit / gap | 100,000 / 1 | 1,000,000 / 5 | 2,000,000 / 9 accepted |
| Freehand Select | Radius | 5 | 50 | 99,999 accepted |
| Lasso Select | Depth | 1 | 64 | 99,999 accepted |
| Painter | Radius | 5 | 50 | 99,999 accepted. Painted at 60 |
| Noise Painter | Radius | 5 | 50 | 100 accepted. The game froze while typing 99,999 |
| Noise Painter | Noise size / octaves | 8 / 1 | 64 / 8 | Not tried |
| Sculpt Draw | Radius / strength | 5 / 0.5 | 32 / 5 | Radius 300 accepted |
| Rock | Radius / noise radius | 5 / 5 | 50 / 30 | Radius 300 accepted |
| Rock | Smoothing standard deviation / weld strength | 2 / 2 | 5 / 3 | Not tried |
| Weld, Melt | Radius / strength / threshold | 5 / 2 / 0.1 | 50 / 10 / 1 | Radius 300 accepted |
| Text | Text size | 64 | 256 | 300 accepted |
| Shape | Diameter (sphere) | 5 | 64 | 300 accepted |
| Path | Radius | 0 | 32 | 300 accepted |
| Modelling | Thickness | 1 | 16 | 300 accepted |
| Floodfill | Count limit | 100,000 | 10,000,000 | Not tried |
| Fluid Ball | Radius / quality / flow length | 5 / 10 / 8 | 50 / 100 / 16 | Radius 300 accepted |
| Elevation | Radius / height limit / speed | 8 / 64 / 8 | 32 / 64 / 32 | Radius 300 accepted |
| Slope | Radius / height limit | 8 / 64 | 32 / 64 | Radius 300 accepted |
| Smooth | Radius / strength / block share | 5 / 2 / 100% | 50 / 10 / 200% | Radius 300 accepted |
| Distort | Radius / size / distance / repeats | 5 / 16 / 2 / 2 | 50 / 32 / 16 / 5 | Radius 300 accepted |
| Roughen | Radius / share / least faces | 5 / 0.2 / 1 | 50 / 1 / 4 | Radius 300 accepted |
| Blend | Radius / spread distance | 5 / 4 | 50 / 16 | Radius 300 accepted |
| Shatter | Radius / size / width | 5 / 8 / 1 | 50 / 50 / 8 | Radius 300 accepted |
| Extrude | Count limit / times | 100,000 / 1 | 10,000,000 / 32 | Not tried |

The limits of Biome Painter, Gradient, Script Brush, Freehand Draw and Stamp were not measured, nor whether server settings lower these values.

### Not read

- Release notes: we skimmed WorldEdit's full changelog, FAWE's 298 releases, Axiom's release notes on Modrinth and Effortless Structure's changelog.
- Issues: searched only in WorldEdit and FAWE, by the names of features marked "Not known"; not all were read. We found no public issue list for Axiom (it points to Discord).
- Not opened in Axiom 6.0.5: the builder mode menu, changing states in the block picker, settings files, a server with other players. Features added after 6.0.5 were checked only in release notes.
- We did not watch Axiom's videos.
- The developer pages of WorldEdit's documentation (under api) were not read. The permissions and quick start pages were only skimmed.
- The developer pages of FAWE's documentation (api usage) were not read.
- We read every public page of Axiom's documentation, but new features of 6.x were checked only in short release notes.
- Litematica: six wiki pages, the description, and the lists of settings, shortcuts and tools in the source. Display settings were not compared one by one. Links to the page on several regions go to the wiki's first page.
- FastAsyncVoxelSniper's brushes were compared by name and description in its documentation. Other branches of VoxelSniper were not read.
- Effortless Building: the description. Effortless Structure: the description and changelog.
- Not compared: Building Gadgets 2 (its page could not be opened), goPaint and goBrush (their documentation is gone) and Arceon (its page was not found).
- No tool's jar was opened. The sources of FAWE, Paper and Axiom were not read. No code was taken from the sources we read.

[A@1.5.0]: https://modrinth.com/mod/axiom/version/1.5.0
[A@2.0.0]: https://modrinth.com/mod/axiom/version/2.0.0
[A@2.4.2]: https://modrinth.com/mod/axiom/version/2.4.2
[A@2.5.0]: https://modrinth.com/mod/axiom/version/2.5.0
[A@2.7.0]: https://modrinth.com/mod/axiom/version/2.7.0
[A@2.8.1]: https://modrinth.com/mod/axiom/version/2.8.1
[A@3.1.0]: https://modrinth.com/mod/axiom/version/3.1.0
[A@3.2.1]: https://modrinth.com/mod/axiom/version/3.2.1
[A@4.2.0]: https://modrinth.com/mod/axiom/version/4.2.0
[A@4.4.0]: https://modrinth.com/mod/axiom/version/4.4.0
[A@4.6.2]: https://modrinth.com/mod/axiom/version/4.6.2
[A@4.9.0]: https://modrinth.com/mod/axiom/version/4.9.0
[A@5.0.0]: https://modrinth.com/mod/axiom/version/5.0.0
[A@5.1.0]: https://modrinth.com/mod/axiom/version/5.1.0
[A@5.4.1]: https://modrinth.com/mod/axiom/version/5.4.1
[A@6.0.0]: https://modrinth.com/mod/axiom/version/6.0.0
[A@6.2.0]: https://modrinth.com/mod/axiom/version/6.2.0
[A@Modrinth]: https://modrinth.com/mod/axiom
[A1]: https://axiomdocs.moulberry.com/advanced/commands.html
[A2]: https://axiomdocs.moulberry.com/advanced/configuration.html
[A3]: https://axiomdocs.moulberry.com/advanced/intro.html
[A4]: https://axiomdocs.moulberry.com/editor/windows/blueprints.html
[A5]: https://axiomdocs.moulberry.com/builder/buildertools/clone.html
[A6]: https://axiomdocs.moulberry.com/builder/buildertools/erase.html
[A7]: https://axiomdocs.moulberry.com/builder/buildertools/extrude.html
[A8]: https://axiomdocs.moulberry.com/builder/buildertools/intro.html
[A9]: https://axiomdocs.moulberry.com/builder/buildertools/move.html
[A10]: https://axiomdocs.moulberry.com/builder/buildertools/setupsymmetry.html
[A11]: https://axiomdocs.moulberry.com/builder/buildertools/smear.html
[A12]: https://axiomdocs.moulberry.com/builder/buildertools/stack.html
[A13]: https://axiomdocs.moulberry.com/builder/colourpicker.html
[A14]: https://axiomdocs.moulberry.com/builder/gradienthelper.html
[A15]: https://axiomdocs.moulberry.com/builder/intro.html
[A16]: https://axiomdocs.moulberry.com/builder/marker.html
[A17]: https://axiomdocs.moulberry.com/contextmenu/blockattributes.html
[A18]: https://axiomdocs.moulberry.com/contextmenu/capabilities/bulldozer.html
[A19]: https://axiomdocs.moulberry.com/contextmenu/capabilities/forceplace.html
[A20]: https://axiomdocs.moulberry.com/contextmenu/capabilities/intro.html
[A21]: https://axiomdocs.moulberry.com/contextmenu/capabilities/noupdates.html
[A22]: https://axiomdocs.moulberry.com/contextmenu/capabilities/replacemode.html
[A23]: https://axiomdocs.moulberry.com/contextmenu/capabilities/tinker.html
[A24]: https://axiomdocs.moulberry.com/contextmenu/displayentities.html
[A25]: https://axiomdocs.moulberry.com/contextmenu/intro.html
[A26]: https://axiomdocs.moulberry.com/editor/gizmos.html
[A27]: https://axiomdocs.moulberry.com/editor/intro.html
[A28]: https://axiomdocs.moulberry.com/editor/mainmenubar/edit.html
[A29]: https://axiomdocs.moulberry.com/editor/mainmenubar/file.html
[A30]: https://axiomdocs.moulberry.com/editor/mainmenubar/intro.html
[A31]: https://axiomdocs.moulberry.com/editor/mainmenubar/operations.html
[A32]: https://axiomdocs.moulberry.com/editor/mainmenubar/select.html
[A33]: https://axiomdocs.moulberry.com/editor/mainmenubar/view.html
[A34]: https://axiomdocs.moulberry.com/editor/placement.html
[A35]: https://axiomdocs.moulberry.com/editor/selections.html
[A36]: https://axiomdocs.moulberry.com/editor/toolpresets.html
[A37]: https://axiomdocs.moulberry.com/editor/windows/activeblock.html
[A38]: https://axiomdocs.moulberry.com/editor/windows/clipboard.html
[A39]: https://axiomdocs.moulberry.com/editor/windows/history.html
[A40]: https://axiomdocs.moulberry.com/editor/windows/intro.html
[A41]: https://axiomdocs.moulberry.com/editor/windows/inventory.html
[A42]: https://axiomdocs.moulberry.com/editor/windows/keybinds.html
[A43]: https://axiomdocs.moulberry.com/editor/windows/palette.html
[A44]: https://axiomdocs.moulberry.com/editor/windows/styleeditor.html
[A45]: https://axiomdocs.moulberry.com/editor/windows/targetinfo.html
[A46]: https://axiomdocs.moulberry.com/editor/windows/textannotations.html
[A47]: https://axiomdocs.moulberry.com/editor/windows/toolmasks.html
[A48]: https://axiomdocs.moulberry.com/editor/windows/tooloptions.html
[A49]: https://axiomdocs.moulberry.com/editor/windows/views.html
[A50]: https://axiomdocs.moulberry.com/editor/windows/worldproperties.html
[A51]: https://axiomdocs.moulberry.com/index.html
[A52]: https://axiomdocs.moulberry.com/intro.html
[A53]: https://axiomdocs.moulberry.com/other/commerciallicense.html
[A54]: https://axiomdocs.moulberry.com/other/intro.html
[A55]: https://axiomdocs.moulberry.com/other/resources.html
[A56]: https://axiomdocs.moulberry.com/other/whitelist.html
[A57]: https://axiomdocs.moulberry.com/tools/drawing/freehanddraw.html
[A58]: https://axiomdocs.moulberry.com/tools/drawing/intro.html
[A59]: https://axiomdocs.moulberry.com/tools/drawing/melt.html
[A60]: https://axiomdocs.moulberry.com/tools/drawing/modelling.html
[A61]: https://axiomdocs.moulberry.com/tools/drawing/path.html
[A62]: https://axiomdocs.moulberry.com/tools/drawing/rock.html
[A63]: https://axiomdocs.moulberry.com/tools/drawing/sculptdraw.html
[A64]: https://axiomdocs.moulberry.com/tools/drawing/shape.html
[A65]: https://axiomdocs.moulberry.com/tools/drawing/stamp.html
[A66]: https://axiomdocs.moulberry.com/tools/drawing/text.html
[A67]: https://axiomdocs.moulberry.com/tools/drawing/weld.html
[A68]: https://axiomdocs.moulberry.com/tools/fluid/floodfill.html
[A69]: https://axiomdocs.moulberry.com/tools/fluid/fluidball.html
[A70]: https://axiomdocs.moulberry.com/tools/fluid/intro.html
[A71]: https://axiomdocs.moulberry.com/tools/heightmap/elevation.html
[A72]: https://axiomdocs.moulberry.com/tools/heightmap/intro.html
[A73]: https://axiomdocs.moulberry.com/tools/heightmap/slope.html
[A74]: https://axiomdocs.moulberry.com/tools/intro.html
[A75]: https://axiomdocs.moulberry.com/tools/manipulation/distort.html
[A76]: https://axiomdocs.moulberry.com/tools/manipulation/extrude.html
[A77]: https://axiomdocs.moulberry.com/tools/manipulation/intro.html
[A78]: https://axiomdocs.moulberry.com/tools/manipulation/modify.html
[A79]: https://axiomdocs.moulberry.com/tools/manipulation/roughen.html
[A80]: https://axiomdocs.moulberry.com/tools/manipulation/shatter.html
[A81]: https://axiomdocs.moulberry.com/tools/manipulation/smooth.html
[A82]: https://axiomdocs.moulberry.com/tools/painting/biomepainter.html
[A83]: https://axiomdocs.moulberry.com/tools/painting/gradientpainter.html
[A84]: https://axiomdocs.moulberry.com/tools/painting/intro.html
[A85]: https://axiomdocs.moulberry.com/tools/painting/noisepainter.html
[A86]: https://axiomdocs.moulberry.com/tools/painting/painter.html
[A87]: https://axiomdocs.moulberry.com/tools/painting/scriptbrush.html
[A88]: https://axiomdocs.moulberry.com/tools/selection/boxselect.html
[A89]: https://axiomdocs.moulberry.com/tools/selection/freehandselect.html
[A90]: https://axiomdocs.moulberry.com/tools/selection/intro.html
[A91]: https://axiomdocs.moulberry.com/tools/selection/lasso.html
[A92]: https://axiomdocs.moulberry.com/tools/selection/magicselect.html
[A93]: https://axiomdocs.moulberry.com/tools/utility/annotation.html
[A94]: https://axiomdocs.moulberry.com/tools/utility/intro.html
[A95]: https://axiomdocs.moulberry.com/tools/utility/ruler.html
[E@4.0.0]: https://github.com/huskcasaca/effortless/blob/master/CHANGELOG.md
[E@4.1.0]: https://github.com/huskcasaca/effortless/blob/master/CHANGELOG.md
[E1]: https://modrinth.com/mod/effortless-building
[E2]: https://modrinth.com/mod/effortless
[W@7.4.0]: https://github.com/EngineHub/WorldEdit/blob/master/CHANGELOG.txt
[F@2.4.0]: https://github.com/IntellectualSites/FastAsyncWorldEdit/releases/tag/2.4.0
[F@2.9.1]: https://github.com/IntellectualSites/FastAsyncWorldEdit/releases/tag/2.9.1
[F@2.9.2]: https://github.com/IntellectualSites/FastAsyncWorldEdit/releases/tag/2.9.2
[F@2.11.0]: https://github.com/IntellectualSites/FastAsyncWorldEdit/releases/tag/2.11.0
[F@2.11.1]: https://github.com/IntellectualSites/FastAsyncWorldEdit/releases/tag/2.11.1
[F@2.12.3]: https://github.com/IntellectualSites/FastAsyncWorldEdit/releases/tag/2.12.3
[F1]: https://intellectualsites.gitbook.io/fastasyncworldedit/api/api-examples
[F2]: https://intellectualsites.gitbook.io/fastasyncworldedit/commands-in-detail/administrative
[F3]: https://intellectualsites.gitbook.io/fastasyncworldedit/commands-in-detail/analysis
[F4]: https://intellectualsites.gitbook.io/fastasyncworldedit/commands-in-detail/basic-commands
[F5]: https://intellectualsites.gitbook.io/fastasyncworldedit/commands-in-detail/biomes
[F6]: https://intellectualsites.gitbook.io/fastasyncworldedit/commands-in-detail/commands
[F7]: https://intellectualsites.gitbook.io/fastasyncworldedit/commands-in-detail/geometry
[F8]: https://intellectualsites.gitbook.io/fastasyncworldedit/commands-in-detail/nature
[F9]: https://intellectualsites.gitbook.io/fastasyncworldedit/commands-in-detail/navigation
[F10]: https://intellectualsites.gitbook.io/fastasyncworldedit/commands-in-detail/schematic
[F11]: https://intellectualsites.gitbook.io/fastasyncworldedit/commands-in-detail/selection
[F12]: https://intellectualsites.gitbook.io/fastasyncworldedit/customization/configuration
[F13]: https://intellectualsites.gitbook.io/fastasyncworldedit/customization/permissions
[F14]: https://intellectualsites.gitbook.io/fastasyncworldedit/features/brushes
[F15]: https://intellectualsites.gitbook.io/fastasyncworldedit/features/main-commands-and-permissions
[F16]: https://intellectualsites.gitbook.io/fastasyncworldedit/features/masks
[F17]: https://intellectualsites.gitbook.io/fastasyncworldedit/features/patterns
[F18]: https://intellectualsites.gitbook.io/fastasyncworldedit/features/selection
[F19]: https://intellectualsites.gitbook.io/fastasyncworldedit/features/tool-items
[F20]: https://intellectualsites.gitbook.io/fastasyncworldedit/features/transforms
[F21]: https://intellectualsites.gitbook.io/fastasyncworldedit/getting-started/faq
[F22]: https://intellectualsites.gitbook.io/fastasyncworldedit/getting-started/installation
[F23]: https://intellectualsites.gitbook.io/fastasyncworldedit/home
[F24]: https://intellectualsites.gitbook.io/fastasyncworldedit/
[G-cmd]: #axiom-on-screen
[G-hist]: #axiom-on-screen
[G-mask]: #axiom-on-screen
[G-menu]: #axiom-on-screen
[G-paste]: #axiom-on-screen
[G-run]: #axiom-on-screen
[G-sel]: #axiom-on-screen
[G-tools]: #axiom-on-screen
[G-win]: #axiom-on-screen
[IF109]: https://github.com/IntellectualSites/FastAsyncWorldEdit/issues/109
[IF501]: https://github.com/IntellectualSites/FastAsyncWorldEdit/issues/501
[IF1786]: https://github.com/IntellectualSites/FastAsyncWorldEdit/issues/1786
[IW1287]: https://github.com/EngineHub/WorldEdit/issues/1287
[IW2505]: https://github.com/EngineHub/WorldEdit/issues/2505
[IW2804]: https://github.com/EngineHub/WorldEdit/issues/2804
[L1]: https://github.com/maruohon/litematica/wiki/Basic-Operations
[L2]: https://github.com/maruohon/litematica/wiki/Easy-Place
[L3]: https://github.com/maruohon/litematica/wiki/Frequently-Asked-Questions
[L4]: https://github.com/maruohon/litematica/wiki
[L5]: https://github.com/maruohon/litematica/wiki/Schematic-Editing
[L6]: https://github.com/maruohon/litematica/wiki/Schematic-Pasting
[L7]: https://modrinth.com/mod/litematica
[M1]: https://minecraft.wiki/w/Debug_Stick
[M2]: https://minecraft.wiki/w/Jigsaw_Block
[M3]: https://minecraft.wiki/w/Structure_Block
[M4]: https://minecraft.wiki/w/Commands/clone
[M5]: https://minecraft.wiki/w/Commands/data
[M6]: https://minecraft.wiki/w/Commands/fill
[M7]: https://minecraft.wiki/w/Commands/fillbiome
[M8]: https://minecraft.wiki/w/Commands/place
[M9]: https://minecraft.wiki/w/Commands/setblock
[M10]: https://minecraft.wiki/w/Commands/summon
[P1]: https://www.worldpainter.net/trac/wiki/BiomesViewer
[P2]: https://www.worldpainter.net/trac/wiki/CavesAndTunnels
[P3]: https://www.worldpainter.net/trac/wiki/Controls
[P4]: https://www.worldpainter.net/trac/wiki/CustomBlocks
[P5]: https://www.worldpainter.net/trac/wiki/CustomBrushes
[P6]: https://www.worldpainter.net/trac/wiki/CustomObjects
[P7]: https://www.worldpainter.net/trac/wiki/FAQ
[P8]: https://www.worldpainter.net/trac/wiki/KeyboardShortcuts
[P9]: https://www.worldpainter.net/trac/wiki/Plugins
[P10]: https://www.worldpainter.net/trac/wiki/Populate
[P11]: https://www.worldpainter.net/trac/wiki/Scripting
[P12]: https://www.worldpainter.net/trac/wiki/TitleIndex
[S1]: https://github.com/EngineHub/WorldEdit/blob/ba2b907b11/worldedit-core/src/main/java/com/sk89q/worldedit/command/ExpandCommands.java
[S2]: https://github.com/EngineHub/WorldEdit/blob/ba2b907b11/worldedit-core/src/main/java/com/sk89q/worldedit/internal/annotation/MultiDirection.java
[S3]: https://github.com/EngineHub/WorldEdit/blob/ba2b907b11/worldedit-core/src/main/java/com/sk89q/worldedit/regions/selector/CuboidRegionSelector.java
[S4]: https://github.com/EngineHub/WorldEdit/blob/ba2b907b11/worldedit-core/src/main/java/com/sk89q/worldedit/command/tool/QueryTool.java
[S5]: https://github.com/EngineHub/WorldEdit/blob/ba2b907b11/worldedit-core/src/main/java/com/sk89q/worldedit/extension/factory/PatternFactory.java
[S6]: https://github.com/EngineHub/WorldEdit/blob/ba2b907b11/worldedit-core/src/main/java/com/sk89q/worldedit/command/GenerationCommands.java
[S7]: https://github.com/EngineHub/WorldEdit/blob/ba2b907b11/worldedit-core/src/main/java/com/sk89q/worldedit/extent/clipboard/io/BuiltInClipboardFormat.java
[S8]: https://github.com/EngineHub/WorldEdit/blob/ba2b907b11/worldedit-core/src/main/java/com/sk89q/worldedit/command/SchematicCommands.java
[S9]: https://github.com/EngineHub/WorldEdit/blob/ba2b907b11/worldedit-core/src/main/java/com/sk89q/worldedit/history/change/BlockChange.java
[S10]: https://github.com/EngineHub/WorldEdit/blob/ba2b907b11/worldedit-core/src/main/java/com/sk89q/worldedit/LocalSession.java
[S11]: https://github.com/EngineHub/WorldEdit/blob/ba2b907b11/worldedit-core/src/main/java/com/sk89q/worldedit/history/change/EntityRemove.java
[S12]: https://github.com/EngineHub/WorldEdit/blob/ba2b907b11/worldedit-core/src/main/java/com/sk89q/worldedit/LocalConfiguration.java
[S13]: https://github.com/EngineHub/WorldEdit/blob/ba2b907b11/worldedit-core/src/main/java/com/sk89q/worldedit/extension/platform/PlatformCommandManager.java
[S14]: https://github.com/EngineHub/WorldEdit/blob/ba2b907b11/worldedit-core/src/main/java/com/sk89q/worldedit/EditSession.java
[S15]: https://github.com/sakura-ryoko/litematica/blob/ad4936a5a4/src/main/java/fi/dy/masa/litematica/config/Hotkeys.java
[S16]: https://github.com/sakura-ryoko/litematica/blob/ad4936a5a4/src/main/java/fi/dy/masa/litematica/config/Configs.java
[S17]: https://github.com/sakura-ryoko/litematica/blob/ad4936a5a4/src/main/java/fi/dy/masa/litematica/tool/ToolMode.java
[S18]: https://github.com/Captain-Chaos/WorldPainter/blob/8e3329aa7e/WorldPainter/WPCore/src/main/java/org/pepsoft/worldpainter/layers/River.java
[S19]: https://github.com/Captain-Chaos/WorldPainter/blob/8e3329aa7e/WorldPainter/WPCore/src/main/java/org/pepsoft/worldpainter/layers/Chasms.java
[S20]: https://github.com/Captain-Chaos/WorldPainter/blob/8e3329aa7e/WorldPainter/WPCore/src/main/java/org/pepsoft/worldpainter/layers/pockets/UndergroundPocketsLayer.java
[S21]: https://github.com/Captain-Chaos/WorldPainter/blob/8e3329aa7e/WorldPainter/WPCore/src/main/java/org/pepsoft/worldpainter/layers/groundcover/GroundCoverLayer.java
[S22]: https://github.com/Captain-Chaos/WorldPainter/blob/8e3329aa7e/WorldPainter/WPCore/src/main/java/org/pepsoft/worldpainter/layers/Frost.java
[S23]: https://github.com/IntellectualSites/fastasyncvoxelsniper/blob/0d888eaef5/src/main/java/com/thevoxelbox/voxelsniper/brush/type/TreeSnipeBrush.java
[S24]: https://github.com/IntellectualSites/fastasyncvoxelsniper/blob/0d888eaef5/src/main/java/com/thevoxelbox/voxelsniper/brush/type/redstone/SetRedstoneRotateBrush.java
[S25]: https://github.com/IntellectualSites/fastasyncvoxelsniper/blob/0d888eaef5/src/main/java/com/thevoxelbox/voxelsniper/brush/type/SnowConeBrush.java
[S26]: https://github.com/IntellectualSites/fastasyncvoxelsniper/blob/0d888eaef5/src/main/java/com/thevoxelbox/voxelsniper/brush/type/JockeyBrush.java
[V1]: https://intellectualsites.gitbook.io/fastasyncvoxelsniper/
[W1]: https://worldedit.enginehub.org/en/latest/commands/
[W2]: https://worldedit.enginehub.org/en/latest/config/
[W3]: https://worldedit.enginehub.org/en/latest/faq/
[W4]: https://worldedit.enginehub.org/en/latest/
[W5]: https://worldedit.enginehub.org/en/latest/install/
[W6]: https://worldedit.enginehub.org/en/latest/localisation/
[W7]: https://worldedit.enginehub.org/en/latest/permissions/
[W8]: https://worldedit.enginehub.org/en/latest/quickstart/
[W9]: https://worldedit.enginehub.org/en/latest/source-code/
[W10]: https://worldedit.enginehub.org/en/latest/support/
[W11]: https://worldedit.enginehub.org/en/latest/usage/
[W12]: https://worldedit.enginehub.org/en/latest/usage/clipboard/
[W13]: https://worldedit.enginehub.org/en/latest/usage/general/
[W14]: https://worldedit.enginehub.org/en/latest/usage/general/history/
[W15]: https://worldedit.enginehub.org/en/latest/usage/general/masks/
[W16]: https://worldedit.enginehub.org/en/latest/usage/general/patterns/
[W17]: https://worldedit.enginehub.org/en/latest/usage/general/sessions/
[W18]: https://worldedit.enginehub.org/en/latest/usage/generation/
[W19]: https://worldedit.enginehub.org/en/latest/usage/navigation/
[W20]: https://worldedit.enginehub.org/en/latest/usage/other/
[W21]: https://worldedit.enginehub.org/en/latest/usage/other/craftscripts/
[W22]: https://worldedit.enginehub.org/en/latest/usage/other/expressions/
[W23]: https://worldedit.enginehub.org/en/latest/usage/regions/
[W24]: https://worldedit.enginehub.org/en/latest/usage/regions/regionops/
[W25]: https://worldedit.enginehub.org/en/latest/usage/regions/selections/
[W26]: https://worldedit.enginehub.org/en/latest/usage/snapshots/
[W27]: https://worldedit.enginehub.org/en/latest/usage/tools/brushes/
[W28]: https://worldedit.enginehub.org/en/latest/usage/tools/tools/
[W29]: https://worldedit.enginehub.org/en/latest/usage/utilities/
