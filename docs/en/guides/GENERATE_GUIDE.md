# Generation Guide (`generate`)

`/bp generate` builds 3D primitives, multi-level and circular mazes, spline paths and loft surfaces, dithered image/map art, heightmaps, trees, vanilla features/structures, 3D block text, and procedural terrain at any anchor point (`at=`) without needing a selection.

<figure class="bp-shot" markdown>
![Circular maze, quartz torus, sandstone pyramid, copper cone, and hollow glass dome](../../assets/images/shot-generate-shapes.png)
<figcaption>In-game result — circular stone-brick maze with red-carpet solution path &amp; gold goal, standing quartz torus, sandstone pyramid, copper cone, and hollow light-blue glass dome</figcaption>
</figure>

---

## 1. 3D Primitives (9 Shapes + Noise Blob)

### Shared Shape Options

| Option | Format | Default | Behavior |
|---|---|---|---|
| `-h` / `hollow=true` | Flag / Boolean | `false` | Hollow shell (scaling thickens the shell cleanly without holes) |
| `at=` | `x,y,z` \| `aim` \| `pos1` \| `pos2` | Placement pos | Anchor coordinates (configure default via `/bp system configuration placement`) |
| `dir=` | `up` `down` `north` `south` `east` `west` `me` | `up` | Growth or normal direction (cylinders/cones/domes grow along `dir=`; circles/tori face `dir=`) |
| `scale=` | `<n>` or `<x,y,z>` (`0.1..8`) | `1` | Per-axis scaling in the shape's local space before applying `dir=` |
| `seed=` | `<int>` | Random | Reproducible random patterns |
| `mask=` | `<mask>` | None | Place blocks only where mask matches |
| `object=true` | Boolean | `false` | Create curved shapes as non-destructive shape objects (single block; no `mask=`/`dir=`/`scale=`) |

### All Primitive Commands

| Shape | Command | Limits | Hollow | Example |
|---|---|---|---|---|
| **Sphere** | `/bp generate sphere <pattern> <r>` | `r: 0.1..1000` | Yes | `/bp generate sphere glass 12 -h` |
| **Cylinder** | `/bp generate cylinder <pattern> <r> <h>` | `r: 0.1..1000`, height 1 to world height | Yes | `/bp generate cylinder oak_log 3 16 dir=east` |
| **Cone** | `/bp generate cone <pattern> <r> <h>` | `r: 0.1..1000`, height 1 to world height | Yes | `/bp generate cone copper_block,exposed_copper 5 11` |
| **Pyramid** | `/bp generate pyramid <pattern> <size> [height=<h>]` | `1..500`, height defaults to base size | Yes | `/bp generate pyramid sandstone 21 height=8` |
| **Torus** | `/bp generate torus <pattern> <major> <minor>` | `1..500`, `0.1..100` | Yes | `/bp generate torus quartz_block 12 2 dir=south` |
| **Dome** | `/bp generate dome <pattern> <r>` | `r: 0.1..1000` | Yes | `/bp generate dome light_blue_stained_glass 10 -h` |
| **Circle** | `/bp generate circle <pattern> <r> [axis]` | `r: 0.1..1000` | Ring | `/bp generate circle stone 10 dir=north -h` |
| **Ellipsoid** | `/bp generate ellipsoid <pattern> <rx> <ry> <rz>` | `0.1..500` | Yes | `/bp generate ellipsoid calcite 12 6 8 -h` |
| **Cuboid** | `/bp generate cuboid <pattern> <w> <h> <d>` | width and depth 1–256, height 1 to world height | Yes | `/bp generate cuboid oak_planks 10 8 12 -h` |
| **Blob** | `/bp generate blob <pattern> <r> [freq] [amp]` | Noise rock/cloud | — | `/bp generate blob stone,andesite 8 0.25 0.4` |

---

## 2. Non-Destructive Shape Objects (`object=true`)

Attach `object=true` to curved shapes (sphere, cylinder, cone, torus, dome, ellipsoid, circle) to preserve their exact mathematical definition as an editable object:

```bash
/bp generate cylinder quartz_pillar 3 14 object=true  # (1)!
/bp object rotate 25 x
/bp object scale 1.2 1 1.2
/bp object bake
```

1. Instead of re-voxelizing rotated blocks repeatedly, every rotation or scale re-evaluates the clean analytical shape—eliminating gaps and cumulative distortion.

---

## 3. Mazes (`generate maze` · `edit maze`)

Every generated maze guarantees a valid connected path between every room (including across multi-level floors).

<div class="bp-symmetry bp-symmetry--panel" markdown>
<div class="bp-sym-col" markdown>
<span class="bp-sym-badge bp-sym-badge--cli">:material-console: CLI · Commands (/bp)</span>

```bash
# Circular maze with north/south entrances, gold goal, and red-carpet solution path
/bp generate maze stone_bricks,mossy_stone_bricks 25 25 3 1 shape=circle height=4 width=2 loops=0.15 levels=1 up=0.02 entrances=n,s goal=gold_block path=red_carpet seed=42

# Semicircle maze facing east
/bp generate maze stone 25 25 3 1 shape=half dir=east at=100,64,100

# 3-level selection maze with ladders, hard difficulty, and per-floor wall materials
/bp edit maze stone_bricks 2 1 levels=3 difficulty=hard climb=ladder goal=gold_block path=red_carpet entrances=s,top:n materials=stone_bricks/mossy_stone_bricks/cracked_stone_bricks
```

| GUI Widget (`Maze · v More`) | Matching `/bp` Argument |
|---|---|
| `Square / Round / Half / Quarter` | `shape=` |
| `Size (W x D)` · `Levels` | `<width> <depth>` · `levels=` |
| `Corridor Width` · `Wall thickness` · `Wall height` | `<corridor>` · `<wall>` · `height=` |
| `Doorway width` · `Loops` · `Upward from below` | `width=` · `loops=` · `up=` |
| `New seed` · `Symmetry` · `Material` | `seed=` · `/bp tool symmetry` · `<pattern>` |
</div>
<div class="bp-sym-col" markdown>
<span class="bp-sym-badge bp-sym-badge--gui">:material-monitor-dashboard: GUI · Maze Tool (All Parameters)</span>

<div class="bp-panel-pair" markdown>
<div class="bp-panel-dock" markdown>
<div class="bp-panel-dock-bar"><span>Maze · v More Full</span><span>Scroll ↕</span></div>
<div class="bp-panel-scroll" markdown>
![Maze tool full-height scrollable parameter panel](../../assets/images/panel-maze-full.png#only-dark)
![Maze tool full-height scrollable parameter panel](../../assets/images/panel-maze-full-light.png#only-light)
</div>
</div>
<div markdown>
![BuildPali Editor Left Dock Maze tool options alongside a circular maze](../../assets/images/shot-maze-tool.png#only-dark)
![BuildPali Editor Left Dock Maze tool options alongside a circular maze](../../assets/images/shot-maze-tool-light.png#only-light)

- Scroll the Left Dock panel to view **every single maze parameter** (`Shape`, `Size`, `Levels`, `Corridor Width`, `Wall thickness`, `Wall height`, `Doorway width`, `Loops`, `Upward from below`, `New seed`, `Symmetry`, `Material`).
- Enabling preview locks the seed so clicking places the exact maze shown.
</div>
</div>
</div>
</div>

### Maze options

Door width (`width=`) defaults to 2. Curved mazes need at least 2. The defaults for `loops=` and `up=` are 0 and 0.02. Explicit values override difficulty presets. Set `height=` only with `generate maze`.

| Maze Option | Values | Description |
|---|---|---|
| `shape=` | `rect` (default), `circle`, `half`, `quarter` | Rectangular, circular, semicircular, or quarter-circle layout |
| `algo=` | `dfs` (default), `prim`, `kruskal`, `grow`, `division`, `eller`, `bsp` | Generation algorithm (`division`/`eller` require full cuboids; curved/multi-level fall back to `dfs`) |
| `difficulty=` | `easy`, `normal`, `hard` | Sets tuned defaults for algorithm, loops, and vertical links |
| `levels=` · `up=` · `climb=` | Floor count · `0..1` · `scaffolding` \| `ladder` | Multi-story 3D mazes (min height 3 per floor; circular mazes use scaffolding) |
| `entrances=` | Count (`3`, `0` closed) or positions (`n,s`, `45d`, `top:n`, `in`, `X/Z`) | Entrance count, compass angles, or floor-specific exits |
| `loops=` · `goal=` · `path=` | `0..1` · `<block>` · `<block>[,first]` | Loop ratio, farthest-room goal marker, and shortest solution path carpet |
| `materials=` · `height=` · `seed=` | `pat1/pat2/...` · wall height (default `4`) · `<int>` | Per-floor wall palettes, height, and reproducible seed |

---

## 4. Curves and surfaces

Mark points, inspect the list, then choose a line or surface. Clear points after building. Use `points=x,y,z;x,y,z;...` for up to 32 explicit points. Restrict changes with `mask=`.


```text
/bp generate path point
/bp generate path point 110 72 200
/bp generate path point 125 68 215
/bp generate path list
/bp generate path line stone_bricks 0.5 2
/bp generate path line stone_bricks width=5 ground=true smooth=true
/bp generate path line gradient(path,cobblestone,mossy_cobblestone,dither=blue) width=7..3 ground=true
/bp generate path surface smart oak_planks 1
/bp generate path clear
```

For a flat path use `width=` (1–128). A range such as `7..3` tapers the path. Thickness extends down from the surface. Use `ground=true` to follow terrain, ignoring plants, trees and water. Use `smooth=true` for matching stairs and slabs where available. Either option without a width gives three blocks. In the editor choose **Flat path**.

### 4.1 Slopes

Select two ground blocks at different heights or set `points=x,y,z;x,y,z`. Give the width first. Without a pattern the slope uses local materials. It fills below and cuts above. Disable either with `fill=false` or `cut=false`. Use `sides=` for horizontal run per block of rise (0–8, default 1). Zero gives vertical sides. Use `mask=` to limit changes and `smooth=true` for matching stairs and slabs.


```text
/bp generate slope 5
/bp generate slope 5 stone_bricks smooth=true
/bp generate slope 3 cut=false sides=0
```

In the editor choose **Slope** in the line tool. Click the first endpoint and aim at the second. Red marks blocks to remove.

## 5. Images, map art and heightmaps

Put PNG, JPG, BMP or GIF files in `buildpali/heightmaps/` under the game or server folder. You can omit the extension.

### 5.1 Images and map art

Give a width of 1–256 or omit it for one block per pixel. Use `wall=true` for a mural. Choose `dither=none` for the nearest colour, `bayer` for a regular pattern, `blue` for scattered colour or `diffuse` for photographs. The default palette uses concrete, wool and terracotta. Supply a block-only mask with `palette=` to choose materials.

Use `map=flat` for flat map colours or `map=steps` for three shades using height. Leave room for a reference row north of the north-west corner specified by `at=`. Omit `wall=true` for map art.


```text
/bp generate image sunset 128 wall=true dither=diffuse
/bp generate image portrait 64 palette=#wool|#planks dither=bayer
/bp generate image sunset 128 map=steps dither=diffuse at=-64,70,-64
```

### 5.2 Heightmaps

Brightness determines column height. This example caps it at 100. Without `at=` the image fits the selection floor. With no selection it uses its pixel dimensions around the placement point.


```text
/bp generate heightmap mountain.png stone,andesite 100
```

## 6. Trees, features, structures, text and terrain

Choose a tree such as `oak`, `birch`, `spruce`, `jungle`, `acacia`, `dark_oak`, `cherry`, `mangrove`, `bamboo`, `azalea`, `big_oak`, `mega_spruce` or `mega_jungle`. Press Tab for feature and structure IDs. Terrain requires the terrain module. Choose `perlin`, `simplex` or `flat` (default radius 32, maximum 128).


```text
/bp generate tree cherry at=aim seed=42
/bp generate feature minecraft:fancy_oak at=aim
/bp generate structure minecraft:village_plains at=aim
/bp generate text gold_block "BUILDPALI"
/bp generate terrain perlin 48 12345
```

## 7. End-to-End Workflow: Glass Conservatory & Garden Hedge Maze

```bash
# 1. Four quartz pillars + hollow glass dome + quartz ring
/bp generate cylinder quartz_pillar 1 8 at=100+$dx,64,100+$dz for=(dx=-8..8,dz=-8..8,where=abs($dx)==8&&abs($dz)==8)
/bp generate dome light_blue_stained_glass 10 -h at=100,72,100
/bp generate torus quartz_block 10 1 at=100,72,100

# 2. Semicircle hedge maze facing south directly in front
/bp generate maze oak_leaves 29 29 3 1 shape=half dir=south entrances=s,in goal=lantern at=100,64,122 seed=99
```

---

## 8. Troubleshooting

??? warning "My image file cannot be found"
    Place PNG, JPG, BMP, or GIF files inside `buildpali/heightmaps/` in your game (or server) root directory. File extensions are optional.

??? warning "`object=true` rejected `dir=` or `mask=`"
    Create the base analytical object first with a single block and `object=true`, then orient and scale it cleanly with `/bp object rotate` and `/bp object scale`.

??? warning "Circular maze switched `algo=division` or `climb=ladder` automatically"
    `division` and `eller` only apply to full cuboids, and ladders cannot mount onto curved walls—BuildPali automatically switches to `dfs` and `scaffolding` and notifies you in chat.

---

## Related Guides

- [Object & Entity Guide](OBJECT_AND_ENTITY_GUIDE.md)
- [Edit & Mask Guide](EDIT_GUIDE.md) — formula shapes with `/bp edit generate stone "x*x+y*y+z*z<100"`
- [Brush & Tool Guide](BRUSH_GUIDE.md)
