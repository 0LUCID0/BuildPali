# Selecting a region and checking its physics

Choose the blocks you want to work on.

## What is a selection?

A selection marks the area for editing, copying or taking a snapshot.

## Make a selection

### Use a wand

Left-click with the wooden axe for pos1 and right-click for pos2. Sneak and click the air to reach a distant block. Reach defaults to 256 blocks. Set it with `/bp tool range 128` (1–1024). Survival requires `buildpali.survival`.

Pause and resume selection clicks with `/bp selection wand off` and `/bp selection wand on`. Use `/bp tool unbind` to remove the tool and both brushes from the held item type. Inspect the mode or choose a sphere. You can also bind a selection wand or a face selection command.

```text
/bp tool give selection
/bp selection wand mode
/bp selection wand mode sphere
/bp tool bind selection
/bp tool bind command bp selection face
```

### Set corners by command

Use your position, coordinates or the block you aim at.

```text
/bp selection pos1
/bp selection pos2
/bp selection pos1 100 64 200
/bp selection pos2 ~5 ~ ~5
/bp selection pos1 aim
/bp selection pos2 aim
```

### Select a chunk

Select the chunk you stand in.

```text
/bp selection chunk
```

### Selection commands and the editor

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

## Adjust the selection

### Expand

Choose up, down, north, south, east or west. With `me` or no direction, looking at least 45° up or down picks that vertical direction. Use `forward`, `back`, `left` or `right` for horizontal directions.

```text
/bp selection expand 10 up
/bp selection expand 5 down
/bp selection expand north=10 south=3
/bp selection expand 20 north
/bp selection expand 10
```

### Contract

Pull the named face inward. At least one layer remains.

```text
/bp selection contract up=2 east=1
/bp selection contract 5 up
/bp selection contract 3
```

### Shift

Move only the selection. Blocks stay put.

```text
/bp selection shift 10 north
/bp selection shift 5 up
```

### Inset and outset

Shrink or expand on every side. Spheres, cylinders and polygons keep their shape when resized or shifted.

```text
/bp selection inset 3
/bp selection outset 5
```

## Selection details

### Inspect the selection

Read both corners, dimensions and block count, or a message if nothing is selected.

```text
/bp selection info
```

### Clear the selection

Clear the active selection with the first command. The second forgets every region stored with `/bp selection region save`.

```text
/bp selection clear
/bp selection region clear
```

## Edit the selected area

See the [command guide](COMMAND_GUIDE.md) for more editing examples.

### Fill

Fill with stone, clear with air or mix stone and dirt.

```text
/bp edit set stone
/bp edit set air
/bp edit set stone,dirt
```

### Replace

The first argument is a mask. Stone alone does not match stone bricks.

```text
/bp edit replace dirt stone
/bp edit replace oak_log birch_log
```

### Walls

Build the four vertical walls.

```text
/bp edit walls stone_bricks
```

### Faces

Cover all six faces.

```text
/bp edit faces glass
```

### Hollow

Empty the inside and leave a shell 1–10 blocks thick.

```text
/bp edit hollow 1
/bp edit hollow
/bp edit hollow 2
```

## Advanced selections

### Polygon and 3D lassos

Aim at a different vertex and repeat add for each point. Finish a 2D polygon between two heights. For a 3D convex hull, add at least four vertices. The enclosing box cannot exceed four million blocks. Clear discards unfinished points. You can also draw a lasso in the editor.

```text
/bp selection lasso add aim
/bp selection lasso finish 60 80
/bp selection lasso clear
/bp selection lasso3d add aim
/bp selection lasso3d finish
/bp selection lasso3d clear
```

### Ellipsoid

Give three radii from 1 to the workload limit (default 256, maximum 512). The centre defaults to your position.

```text
/bp selection ellipsoid 10 5 10 at=100,64,200
```

### Connected blocks, growth and saved regions

Connected starts from the targeted block. Choose `connect=face` (default), `edge` or `corner`. Match by `block` (default), `state`, `solid` or `any` for any non-air block. Grow takes in touching blocks. Expand max reaches both world limits by default, or specify up or down.

Save a courtyard, select another area and choose union, intersect or subtract to add the saved area, keep the overlap or remove it. Delete only when finished.

```text
/bp selection connected 4096
/bp selection connected connect=corner
/bp selection connected match=any
/bp selection grow 1
/bp selection expand max
/bp selection expand max vertical
/bp selection region save courtyard
/bp selection region list
/bp selection union
/bp selection intersect
/bp selection subtract
/bp selection region delete courtyard
```

### Refine and inspect the shape

Use `/bp selection face 1024` to select a connected face under the crosshair. Tighten the box around non-air blocks with `/bp selection trim !air`. Use the following examples separately. Refinement changes the selection only. Checks leave blocks untouched.

| Example | What it does |
|---|---|
| `/bp selection refine grow 2` | Grow outwards by 1–8 blocks |
| `/bp selection refine shrink 2` | Shrink inwards by 1–8 blocks |
| `/bp selection refine smooth 2 0.5` | Smooth with radius 2 and inclusion threshold 0.5 |
| `/bp selection refine distort 8 2` | Distort with bump size 8 and strength 2 |
| `/bp selection refine convex` | Fill dents with a convex hull |
| `/bp selection refine box` | Return to the bounding box |
| `/bp selection count stone_bricks` | Count stone bricks |
| `/bp selection distribution from=clipboard` | Inspect clipboard distribution |
| `/bp selection distribution -d` | Inspect distribution by block state |
| `/bp selection chunks` | List intersecting chunks |
| `/bp selection check walk` | Check walkable, jumpable and blocked steps |
| `/bp selection check water level=70` | Find leaks up to water level 70 |
| `/bp selection check gravity` | Locate unsupported sand, gravel and concrete powder |

## Building examples

### Walls and a floor

Select one floor layer with the wand. Extend it upwards, build walls, then bring the top back down to fill the floor.

```text
/bp tool give selection
/bp selection expand 10 up
/bp edit walls stone_bricks
/bp selection contract 10 up
/bp edit set stone
```

### An exact box

Both endpoints count. These corners make a 51 × 11 × 51 box.

```text
/bp selection pos1 0 60 0
/bp selection pos2 50 70 50
/bp selection info
/bp edit set quartz_block
```

### Level a plot

Set the two corners below, or start with the bottom layer and run `/bp selection expand 4 up`. Fill five layers with dirt. Raise the bottom four blocks so only the top layer becomes grass.

```text
/bp tool give selection
/bp selection pos1 100 60 200
/bp selection pos2 120 64 220
/bp edit set dirt
/bp selection contract 4 down
/bp edit set grass_block
```

### Carve a cave

Move between corners. Clear the inside, then smooth once.

```text
/bp selection pos1
/bp selection pos2
/bp edit set air
/bp edit smooth 1
```

## Patterns

Mix materials by weight. See [patterns](COMMAND_GUIDE.md#patterns).

```text
/bp edit set weight(6,stone),weight(3,cobblestone),andesite
```

## Coordinates

Omit the point or use `me` for your position. Use absolute coordinates, relative `~` coordinates, local `^` coordinates, existing corners (`pos1` or `pos2`), or `aim` for a visible block within 256 blocks.

```text
/bp selection pos1
/bp selection pos2
/bp selection pos1 100 64 200
/bp selection pos2 120 80 220
/bp selection pos2 ^ ^ ^2
/bp selection pos1 aim
/bp selection pos2 aim
```

## Tips

### Check corners

Check dimensions before editing.

```text
/bp selection info
```

### An exact cube

A span of 0 through 9 gives ten blocks.

```text
/bp selection pos1 0 64 0
/bp selection pos2 9 73 9
```

### A vertical column

Set both corners at your feet and expand up.

```text
/bp selection pos1
/bp selection pos2
/bp selection expand 256 up
```

### A thin wall

Keep X fixed for a wall 1 × 11 × 21.

```text
/bp selection pos1 0 64 0
/bp selection pos2 0 74 20
```

## Cautions

Selections are personal and restored on rejoin or restart. Either corner can come first. Split large areas or shrink them before editing.

```text
/bp selection info
/bp selection inset 10
```

## Checklist

- [ ] Right tool in hand and both corners set with `/bp tool give selection`?
- [ ] Correct area and size in `/bp selection info`?
- [ ] Checked the command, backup and undo options?

## Shape selections

The corners enclose the shape. Edits stay inside the shape.

### Sphere

Radius runs from 1 to the workload limit (default 256, maximum 512). The centre defaults to your position. Use `at=100,64,200` or `at=aim` to move it.

```text
/bp selection sphere 20 at=100,64,200
/bp selection sphere 10
```

### Cylinder

Radius runs from 1 to the workload limit (default 256, maximum 512). Height runs from 1 to the world height. The base centre defaults to your position. Use `at=` for a different base.

```text
/bp selection cylinder 15 30 at=100,60,200
/bp selection cylinder 10 20
```

## Related guides

[Commands](COMMAND_GUIDE.md) · [Clipboard](CLIPBOARD_GUIDE.md) · [Brushes](BRUSH_GUIDE.md)
