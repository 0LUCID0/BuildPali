# Brushes and tools

## Getting started

Hold a stick and enter `/bp tool brush sphere stone 3`. Right-click a block to build a stone sphere there. Right-click in the air to reach a distant block in sight. You need an item in hand to bind a brush.

| Example | What it does |
|---|---|
| `/bp tool apply` | Apply once at the crosshair |
| `/bp tool info` | Inspect the held tool |
| `/bp tool list` | List bound items |
| `/bp tool unbind` | Restore normal item use |

## Shapes and materials

Stay within the server's radius limit, normally 64. For cylinders, put height after radius. Height runs from 1 to the world height. Add `-h` to a sphere or cylinder for a shell.

| Example | What it does |
|---|---|
| `/bp tool brush sphere glass 5 -h` | Hollow glass sphere |
| `/bp tool brush cylinder stone_bricks 2 20` | Pillar 20 blocks tall |
| `/bp tool brush circle quartz_block 4` | Draw a ring facing you |
| `/bp tool brush set stone 3` | Place stone in the brush area |
| `/bp tool brush paint moss_block 4` | Cover the exposed skin with moss |
| `/bp tool brush surface grass_block 4` | Paint exposed blocks only |
| `/bp tool brush recursive bricks 4` | Repaint connected blocks of the same kind |
| `/bp tool brush gradient stone dirt 6` | Blend from stone at the centre to dirt at the rim |
| `/bp tool brush texture grass_block stone 6 0.5` | Grass on flats and stone on steep slopes |
| `/bp tool brush layer grass_block 5 mid=dirt base=stone` | Layer dirt and stone under grass |
| `/bp tool brush scatter poppy 5 0.3` | Scatter flowers in air above the ground |
| `/bp tool brush scatter stone 5 0.5 cells=all edge=5` | Weather walls or floors through their depth and fade the rim |

Scatter density ranges from 0 to 1 and defaults to 0.3. The default `cells=ground` targets the space above each column's top block.

`cells=all` paints air cells too: add `/bp tool mask notair()` to change only blocks that are there. `edge=5` fades over the outer 5 blocks.

## Terrain and cleanup

| Example | What it does |
|---|---|
| `/bp tool brush raise 5` | Raise a hill |
| `/bp tool brush lower 5` | Lower a valley |
| `/bp tool brush pull 4` | Pull a block towards you |
| `/bp tool brush smooth 5` | Soften spikes and dents |
| `/bp tool brush flatten 5 3` | Level to the clicked height |
| `/bp tool brush cliff 5 3` | Leave a steep edge |
| `/bp tool brush erode 3` | Wear down exposed ground |
| `/bp tool brush fillgaps 4` | Fill gaps and inside corners |
| `/bp tool brush morph 5 3 1 4 1` | Erode then grow, giving face count and passes for each |
| `/bp tool brush fill water 5 1` | Fill holes one block deep under the surface |
| `/bp tool brush noise perlin 5 2` | Roughen the surface |
| `/bp tool brush deform "y-=0.2" 5` | Reshape terrain with a formula |
| `/bp tool brush shatter stone 5 6` | Crack the ground into pieces |
| `/bp tool brush gravity 5` | Drop floating blocks |
| `/bp tool brush snow 5` | Add snow |
| `/bp tool brush snowsmooth 5 2` | Smooth snow layers twice |
| `/bp tool brush removemobs 5` | Clear hostile mobs only |
| `/bp tool brush extinguish 5` | Put out fire and soul fire |

The default radius is 3 for `erode` and 5 for `gravity`, `snow`, `removemobs` and `extinguish`. Mob removal uses the search limit (normally 128). Fill depth ranges from 1 to 256 and defaults to 1.

## Images, curves and stamps

Substitute an image available on the server. For stamps, select a build and run `/bp clipboard copy` first.

| Example | What it does |
|---|---|
| `/bp tool brush heightmap hills 8 4` | Shape hills by brightness |
| `/bp tool brush image logo 8` | Paint an image on the ground |
| `/bp tool brush stencil sand logo 8` | Stencil sand using brightness |
| `/bp tool brush line oak_log` | Join two clicks with a line |
| `/bp tool brush catenary chain 1.2 0` | Hang a chain between two points |
| `/bp tool brush spline stone 1` | Click the last point again to join the curve |
| `/bp tool brush surfacespline gravel 2 0.5` | Trace a curved path over the ground |
| `/bp tool brush clipboard` | Centre the copy on the clicked block |
| `/bp tool brush clipboard ground=true fillgap=true` | Drop each stamp to the ground and fill the gap under it |
| `/bp tool brush clipboard randomrotate=true randomflip=true` | Turn and flip each stamp at random |
| `/bp tool brush sweep 6` | Place six copies along a curve |
| `/bp tool brush scatterclipboard 12 4 3` | Scatter stamps at four points within radius 12 with spacing 3 |
| `/bp tool brush feature minecraft:oak 8 0.1` | Scatter oaks |
| `/bp tool brush structure minecraft:igloo` | Place an igloo |
| `/bp tool brush item bone_meal 4 0.5` | Apply bone meal |
| `/bp tool brush command 3 setblock ~ ~ ~ stone` | Run a command as yourself at the click |
| `/bp tool brush scattercommand 8 3 2 setblock ~ ~ ~ stone` | Run a command at scattered points |

With several schematics loaded by `/bp schematic loadall`, the clipboard brush picks one of them for every stamp.

## Mouse buttons and settings

| Example | What it does |
|---|---|
| `/bp tool primary sphere stone 5` | Bind a stone sphere to right-click |
| `/bp tool secondary smooth 6` | Bind smoothing to left-click |
| `/bp tool size 8` | Resize without changing material |
| `/bp tool mask !air` | Change only non-air blocks |
| `/bp tool source solid()` | Read unmatched source blocks as air |
| `/bp tool range 128` | Set click reach |
| `/bp tool tracemask !water` | Aim through water |
| `/bp tool target face 0` | Aim at a face, or choose block or point |
| `/bp tool scroll size` | Resize with the wheel |
| `/bp tool seed 42` | Choose a repeatable random seed |
| `/bp tool transform offset(0,2,0)` | Move output up two blocks |

Save with `/bp custom brush save cliff_sculpt` and recall it with `/bp custom brush load cliff_sculpt`.

## Symmetry

| Example | Result |
|---|---|
| `/bp tool symmetry x` | Mirror across a plane through where you stand |
| `/bp tool symmetry r6` | Repeat in 6 slices around where you stand (2 to 64) |
| `/bp tool symmetry xr6` | Mirror each slice too |
| `/bp tool symmetry off` | Turn symmetry off |

Blocks you specify for a brush or shape follow the same rules as `/bp clipboard flip`. X mirrors east-facing stairs to face west, and Z mirrors north-facing stairs to face south. Y turns bottom stairs and slabs into top ones. With several axes enabled, each image is mirrored across its axes before it turns with its slice. Blocks a pattern reads from the world stay as they are.

With slices, blocks that have a direction (stairs, logs, doors) turn with their place in every slice that is a whole number of quarter turns away: build a round tower in 4 slices and all its stairs face outwards. With 8 slices, straight stairs in the slices in between (45 degrees) become corner stairs that point along the diagonal, and corner stairs become straight ones. Whether it is an inner or an outer corner follows from the stairs beside it. A corner with no matching stair beside it goes back to straight when a block next to it changes later: the game does that. Standing signs, banners and heads have 16 directions and turn to the nearest one for every number of slices. All other blocks, and stairs at angles that are no multiple of 45 degrees (5 slices, 72 degrees), keep their direction after mirroring. The shape itself is not turned.

## Utility wands

Get a wand with `/bp tool give selection` or bind one of these actions to a held item.

| Example | What it does |
|---|---|
| `/bp tool bind selection` | Set selection corners |
| `/bp tool bind navwand` | Jump or pass through |
| `/bp tool bind replace glass` | Replace a block |
| `/bp tool bind flood stone 4` | Flood connected blocks |
| `/bp tool bind stacker 4 stone` | Repeat stone out from a face |
| `/bp tool bind longrangebuild air stone` | Break on left-click and place on right-click at range |
| `/bp tool bind superpickaxe single` | Break just the clicked block |
| `/bp tool bind superpickaxe area 2` | Break matching blocks nearby |
| `/bp tool bind superpickaxe recursive 5` | Break connected matching blocks |
| `/bp tool bind blockinfo` | Inspect block state |
| `/bp tool bind cycler` | Cycle block states |
| `/bp tool bind tree oak` | Plant a tree |
| `/bp tool bind deletetree` | Remove a tree |
| `/bp tool bind feature minecraft:oak` | Grow an oak by the clicked face |
| `/bp tool bind structure minecraft:igloo` | Place an igloo in the chunk |
| `/bp tool bind command say Ready` | Run a command on right-click |

## Settings history and undo

Check the setting count with `/bp history tool`. Use `/bp history undo tool` and `/bp history redo tool` for settings. Wheel adjustments are excluded. Clear this history with `/bp history clear tool`. It keeps the latest 20 settings of each player.

Use `/bp history undo` and `/bp history redo` for block edits.

## Building examples

- Build a hill with `/bp tool brush sphere stone 5`. Cover it with `/bp tool brush paint dirt 5`, smooth with `/bp tool brush smooth 5` and plant grass with `/bp tool brush scatter short_grass 5 0.5`.
- Copy one lamp and stamp it along a road with `/bp tool brush clipboard`. For pillars, click four corners with `/bp tool brush cylinder stone_bricks 2 20`.
- Dig with `/bp tool brush sphere air 8` and smooth the entrance. For a thick dome, hollow a stone sphere with a smaller air sphere at the same centre.

## Tips and cautions

Use a different item type for each brush. You can bind up to ten and rebind existing ones. To change material, bind the brush again with the new material.

## Checklist

- [ ] Checked the held item and target?
- [ ] Tested a small radius first? Large brushes add server load.
- [ ] If stamping fails, did you copy first?

## Related guides

[Editing and masks](EDIT_GUIDE.md) · [Nearby edits](NEAR_GUIDE.md) · [Editor](EDITOR_GUI_GUIDE.md) · [Clipboard](CLIPBOARD_GUIDE.md)
