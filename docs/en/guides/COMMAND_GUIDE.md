# Command Guide (Usage and Examples)

---

## How commands are arranged

- Every command has the form `/bp <category> <subcommand>`.
- Use `selection`, `edit`, `clipboard`, `generate`, `tool`, `object`, `entity`, `schematic`, `near`, `world`, `mask`, `navigate`, `history`, `query`, `custom`, `run`, `system`. Manage aliases, variables and macros with `custom`. The optional `ai` module is in preparation.

## Permissions

- Each category has a permission node (`buildpali.edit`, `buildpali.selection` and so on).
- If a permission mod such as LuckPerms allows or denies it, that answer is followed. Otherwise operator level 2 is needed (3 for some).
- Which comes first, and how to rename nodes: [Server Admin Guide](SERVER_ADMIN_GUIDE.md)

---

## Commands

Every command path with a one-line description is in the [Full Command Reference](../reference/COMMANDS.md), which is made from the server's real command tree and the in-game help. This page shows how to use them, by category.

### Help
```bash
/bp help                     # list of categories
/bp help <category>          # one category
/bp help <category> <cmd>    # one command
/bp system info              # version, memory, edits in progress
```

Click a category in `/bp help` to look around, or type `/bp help edit set` to open the help for filling. With a typo, as in `/bp help edit sett`, you get the entries `edit` has; click `set` there to open it.

---

### Selection

Click two corners with the selection wand (`/bp tool give selection`) or set them with `/bp selection pos1` and `pos2`, then adjust with `expand`, `contract` and `shift`. Wand shortcuts, other shapes, lassos, saved selections and combining are in the [Selection Guide](SELECTION_GUIDE.md).

```bash
/bp tool give selection            # get the wand
/bp selection expand 10 up         # 10 blocks up
/bp selection shift 5              # 5 blocks the way you are looking
```

---

### Filling an area

```bash
/bp edit set <pattern>

# Examples
/bp edit set stone
/bp edit set oak_log,stone                          # half and half
/bp edit set weight(3,stone),weight(3,dirt),weight(4,grass_block) # by weight
/bp edit set stone,dirt,gold_block seed=42           # the same seed gives the same result
```

Patterns that pick at random, such as lists, `weight`, `scatter` and `spread`, pick by the block's position and the command's seed. With `seed=<integer>` the same area gets the same result again. Without it every command uses a new seed, so two commands in a row differ. The seed that was used is at the end of the result message as `seed=…`; add it to make a result you liked again. Edit commands (those that take `mask=`) and shape commands take `seed=`.

---

### Editing (`/bp edit`)

Fill, replace, move and reshape the blocks in your selection.

> **Another box for one command:** most `/bp edit` commands (`set`, `replace`, `walls`, `faces`, `center`, `line`, `hollow`, `smooth`, `naturalize`, `overlay`, `flora`, `green`, `snow`, `thaw`, `fall`, `swap`, `move`, `stack`, `clone`, `rotate`, `flip`, `forest`, `snowsmooth`, `update`, `light relight`, `regenerate`, `remap`, `deform` and others) take `box=x1,y1,z1..x2,y2,z2` and work on that box without changing your selection. This is handy in command blocks and macros.

#### 1. Filling and replacing
```bash
/bp edit set <pattern> [mask=...] [box=x1,y1,z1..x2,y2,z2 or at=x,y,z]   # at= is that one block
/bp edit replace <from> <to> [mask=...] [box=...]
/bp edit set stone box=pos1..10,70,20            # from the first corner to a position
/bp edit replace <to>                            # every block that is not air
/bp edit biome set <biome>                       # the selection's biome
/bp edit overlay <pattern> [mask=...] [box=...]  # one layer on top of the exposed surface
/bp edit naturalize [mask=...] [box=...]         # grass on top, two blocks of dirt below, the rest unchanged
/bp edit surface <pattern> [depth=<n>] [mask=...] [box=...]  # repaint the top n blocks of each column (default 1)
/bp edit raise <height> [edge=<n>] [mask=...] [box=...]   # raise the ground in every column (lower does the opposite). edge=4 fades over 4 blocks at the border
/bp edit flatten <y> [edge=<n>] [mask=...] [box=...]      # level every column at y: cut above, fill below with the top block
/bp edit erode [times] [edge=<n>] [mask=...] [box=...]    # wear down exposed ground (1 to 5 times, default 1)
/bp edit scatter <pattern> [density] [cells=ground|all] [edge=<n>] ...   # scatter on the ground (density 0.3 by default). cells=all uses every block
/bp edit morph <erode faces> <erode times> <fill faces> <fill times>     # erode, then fill. fillgaps fills hollows once
/bp edit set air [mask=...] [box=...]            # empty the selection
```

These are the same operations as the brushes. The gravity brush is `/bp edit fall` here. The pull brush works from where you stand, so it has no form for selections; use `/bp edit move`.

#### Repeating with a changing value: `for=`

Works on any command. Each number goes into `$i`, and one undo takes everything back.

```bash
/bp generate sphere stone 3 at=$i*10,64,0 for=(i=1..5)             # five spheres at x=10, 20, 30, 40, 50
/bp edit set stone at=$i,63+$i,0 for=(i=1..10)                     # stairs, one block up each time
/bp edit set sign(oak_sign,'Floor $f, room $r') at=100+$r,63+$f,0 for=(f=1..4,r=1..$f)
                                                                   # several ranges give every combination; r goes up to $f, so 1, 2, 3, 4
/bp generate cylinder stone 1 8 at=$i*6,64,0 for=(i=1..9,where=$i!=5)   # a row of pillars without the middle one
```

- Where a number goes you can calculate directly, as in `100+$r` or `$i*10`. Positions must come out whole. If one value is wrong nothing is placed, and you are told which line it was.
- Up to 4096 repeats in total.

**Values from a file.** Put a text file in the server's `config/buildpali/lists` folder and write `list(name)` in place of the range. Each line is one value. Lines count from 0, so the same `$i` fits `$wall[$i]` and `list(names,$i)`.

```bash
# config/buildpali/lists/names.txt        Kim,101
#                                         Lee,102
/bp edit set cycle(sign(oak_sign,'$name[0]','Room $name[1]',name=list(names)))       # signs in the order of the list. $name[0] is before the comma, $name[1] after it
/bp edit set sign(oak_sign,'$name[0]') at=100+$i,64,0 for=(i=0..49,name=list(names,$i))   # the line number in the position too; stops when the lines run out
```

- Save the file as UTF-8. Names use only letters, digits, `_` and `-`. A changed file is used from the next command on.

#### 2. Outlines and hollows
```bash
/bp edit walls <pattern> [mask=...] [box=...]  # the four upright sides
/bp edit faces <pattern> [mask=...] [box=...]  # all six sides
/bp edit center <pattern> [mask=...] [box=...] # the middle of the selection
/bp edit line <pattern> [mask=...] [box=...]   # a straight line from pos1 to pos2
/bp edit hollow [thickness] [mask=...] [box=...] # empty the inside (thickness 1 to 10, default 1)
```

#### 3. Move, stack, clone, extrude
```bash
/bp edit move <distance> [direction] [-s] [-a] [-e]    # move the blocks (1 to 1000, default direction: me)
/bp edit stack <times> [direction] [-s] [-e]           # repeat in a row (1 to 100, default direction: me)
/bp edit clone <distance> [direction] [-s] [-e]        # copy to a distance, keeping the original
/bp edit extrude <distance> [direction]                # push a face out or in (-64 to 64)

# Directions: north, south, east, west, up, down, me (where you look), forward, back, left, right (the way you face, ignoring up and down)
# -s: the selection moves too
# -e: entities in the selection too (paintings, armor stands, displays); one undo brings them back with the blocks
# -a (move only): air in the selection is not moved, so blocks at the destination stay
```

#### 4. Rotate and flip in place
```bash
/bp edit rotate <degrees> [x|y|z] [box=...]      # around the middle of the selection (-360 to 360, default y)
/bp edit flip [direction|me] [box=...]           # mirror around the middle (default me: where you look; or x/y/z, north...)
```

#### 5. Nature
```bash
/bp edit green                                   # dirt on the surface becomes grass
/bp edit snow                                    # one layer of snow on the surface
/bp edit thaw                                    # remove snow layers and ice
/bp edit flora [density]                         # grass and flowers (0 to 1, default 0.1)
/bp edit forest [kind] [density] [box=...]       # plant trees (kind: tree/oak/spruce/birch..., density 0 to 1, default 0.05)
/bp edit smooth [times] [box=...]                # smooth the height of the ground (1 to 10, default 1)
/bp edit snowsmooth [times] [layers] [box=...]   # smooth with snow layers (1 to 10 times, 0 to 8 layers)
```

#### 6. World state and updates
```bash
/bp edit fall [box=...]                          # let floating sand and gravel fall
/bp edit update [shapes|physics] [box=...]       # refresh connections (fences, panes) or physics
/bp edit light relight [box=...]                 # calculate the light again
/bp edit light block <0-15> [box=...]            # set block light
/bp edit light sky <0-15> [box=...]              # set sky light
/bp edit light clear [box=...]                   # set light to 0
/bp edit regenerate [box=...]                    # bring back the land as the world seed made it
```

#### 7. Deform, swap, remap
```bash
/bp edit swap <block1> <block2>                  # exchange two kinds of block
/bp edit remap material oak spruce [box=...]     # everything oak becomes spruce
/bp edit remap material cobblestone stone_bricks # cobblestone, its stairs and walls become the same shapes in stone bricks
/bp edit remap form slab full [box=...]          # each slab becomes the full block of its material
/bp edit remap form slab stairs [box=...]        # each slab becomes the stairs of its material
/bp edit deform <formula> [raw=true] [origin=true|-o] [mask=...] [box=...] # bend or cut by a formula
# /bp edit deform "y+=sin(x/5)*3"            # a wave
# /bp edit deform "x**2+y**2+z**2 < 200"     # keep a ball
# /bp edit deform "y-=2" raw=true            # in blocks, not scaled to the selection (origin=true or -o: from the world's origin)
```

#### Filling by height: the `height()` pattern
```bash
# A range (fromY..toY), then the pattern for it, separated by commas. Both ends count; heights in no range stay as they are.
/bp edit set height(-64..-1,deepslate,0..10,stone)
/bp edit set height(0..10,stone,11..20,dirt,21..50,grass_block)
/bp edit set height(0..5,bedrock,6..30,(stone,andesite)) mask=solid()   # brackets around a list
```

#### Noise terrain (needs a selection)
```bash
/bp edit noise <type> [scale] [seed=<integer>] [rng=java|splitmix64] [at=x,y,z]

# Types: perlin, simplex, value, ridged, billow, voronoi
# scale: 0.01 to 100 (higher is rougher, default 1.0)
# rng: how the seed is turned into the noise field (default java). Without seed=, the one used is shown in chat
# at=: the X/Z origin of the noise. The same ground, selection and settings give the same result
/bp edit noise perlin 1.0                # soft hills
/bp edit noise ridged 2.0                # ridges
/bp edit noise voronoi 0.5               # cells and cracks
/bp edit noise billow 1.5                # cloud shapes
/bp edit noise simplex 0.75 seed=-42 rng=splitmix64
```

#### Building by formula (needs a selection)
```bash
/bp edit generate <pattern> <formula> [mask=...] [box=...]

# x, y and z count from the middle of the selection. A block goes where the formula is true. Put it in quotes if it has spaces
/bp edit generate stone x**2+y**2+z**2<100       # ball
/bp edit generate glass x**2+y**2<50             # lying cylinder
/bp edit generate dirt sqrt(x**2+z**2)<20        # standing cylinder
/bp edit generate stone abs(x)+abs(z)<10         # diamond
/bp edit generate stone "y < sin(x/5)*5"         # a wave
/bp system calculate approx(1,0.999999999)       # 1 when nearly equal
# sin, cos, tan and their inverses use radians. For degrees write deg(30); rad(0.5) says radians
/bp edit generate stone "y < tan(deg(30))*x"     # a 30 degree slope
```

#### Noise and world functions in formulas
```bash
# Noise, wherever a formula goes: simplex(x,y,z) perlin(x,y,z) ridged(x,y,z) voronoi(x,y,z)
#   0 to 1, the same for the same point. Divide to set the size (x/12: shapes about 12 blocks wide)
/bp edit generate stone "simplex(x/12,y/12,z/12) > 0.5"

# Reading the world: is('mask', dx, dy, dz)
#   1 if the block (dx, dy, dz) away from the one being decided matches the mask, otherwise 0. Without the offset: that block itself
#   Any mask goes in the quotes (blocks, states [age=7], tags, notair(), surface()...)
#   Works in formula masks, the editor's script brush and edit generate; edit deform and system calculate refuse it
/bp mask set =is('grass_block',0,-1,0) && is('air')                        # only the space right above grass
/bp edit generate oak_leaves "is('air') && is('notair()',0,-1,0) && simplex(x/4,y/4,z/4) > 0.6"
```

The script brush decides every block of a stroke first and places them afterward, so `is()` reads the world as it was before the stroke, not blocks the same stroke has just placed.

#### Ores (needs a selection)
```bash
/bp edit ore <pattern> <size> [count] [mask=...] [box=...]

# size: diameter of a vein (1 to 64). count: number of veins (1 to 256, default 1)
# Only inside solid blocks. The pattern can be a mix
/bp edit ore diamond_ore 6 10                  # ten diamond veins, 6 wide
/bp edit ore weight(3,iron_ore),copper_ore 8 20

/bp edit ores [ground=<mask>] [mask=...] [box=...]
# The eight overworld ores, each at its usual heights
# ground=: blocks veins grow in (default stone|deepslate|tuff|granite|diorite|andesite)
# mask=: where blocks may change, as in every edit command
/bp edit ores
/bp edit ores ground=stone|dirt
```

#### Caves (needs a selection)
```bash
/bp edit caves [density] [seed=<integer>] [mask=...] [box=...]

# density: 0 to 1 (higher is more), default 0.5
# seed=: the same seed and density give the same caves. Without it one is picked and shown in the result
/bp edit caves
/bp edit caves 0.3                      # fewer
/bp edit caves 0.8 seed=42              # many, and repeatable
```

#### Masks: limiting where edits go
```bash
/bp mask set <mask>                   # only matching blocks change, in all your edits
/bp mask set none                     # remove the mask
/bp mask source <mask|none>           # which blocks brushes see and copy and cut take
/bp mask transform <transform|none>   # move where every edit is written
/bp mask texture <mask|none>          # limit the blocks color patterns choose from

# Minecraft's notation, logic and functions
# stone                    -> stone (minecraft:stone and tags like #logs work too)
# oak_stairs[facing=north] -> a block in that state; [facing=north] alone is any block facing north
# [waterlogged]            -> blocks that have the property
# stone|dirt               -> either (| and not a comma)
# stone&!air               -> both (& and not a space); ! is not
# stone^dirt               -> exactly one of them
# (stone|dirt)&y(65..)     -> brackets group
# y(65..), y(..127), y(64..128) -> height, both ends included
# expr(y>64 && x<10)       -> where a formula is true
# true, false              -> everything, nothing
# Functions are name(arguments), with () even without arguments; ranges are a..b:
#   notair() solid() fullcube() air() surface() wall() underground() region() natural()
#   ores() logs() leaves() liquid() hotbar() clipboard()
#   above(stone) below(stone) offset(0,-1,0,stone) axis(y)
#   touching(stone) touching(stone,1..3) beside(stone,1..4)
#   around(stone,14..26) counts all 26 neighbors, corners included; near(water,3) is within 3 blocks of water
#   chance(0.5) biome(desert) angle(40..50) bend(0.5..2) peaks(1..) pits(1..) surfaceangle(..)
#   noise(simplex,0.3..0.7,size=16) noise(perlin,0.5..) brightness(0..7) brightness(15..15,sky) radius(2..3)
# Units: shares are 0 to 1, angles are degrees. Others: percent(50) deg(30) rad(0.5) slope(1)
# Named arguments (size=16) go last
```

WorldEdit and FAWE notation (`>stone`, `#solid`, `%50`, `~stone`, `stone,dirt`, `^[facing=north]` and so on) is not taken by `/bp`; you are shown the corrected form (`>stone` → `above(stone)`). The `//` commands of the `we_compat` preset convert it for you.

`/bp mask set regex('minecraft:(oak|birch)_stairs')` matches oak and birch stairs. For stairs from every mod use `regex('.*:.*_stairs')`. Backslashes go to the regular expression as they are; write a single quote inside it as `''`.

#### Counting blocks
```bash
/bp selection count <block>               # how many of a block or pattern
/bp selection distribution from=clipboard   # Count the clipboard. Add -d for states.
/bp system searchitem <text> [page]       # search blocks and items by ID or name

/bp selection count stone
/bp selection distribution
/bp selection distribution -d
/bp system searchitem stone
/bp system searchitem stone 2             # page 2
```

Use these read-only commands to inspect a build. Check stone blocks and biome distribution in the selection, then review scanned objects and edit history.

```text
/bp query blocks where stone
/bp query biomes
/bp query objects
/bp query history
```

#### Physics check

Only reads the box around the selection and changes nothing.

```bash
/bp selection check                          # walking, water and falling blocks in one summary
/bp selection check walk                     # can you walk on top: share of steps (0.6 or less), jumps (one block) and dead ends
/bp selection check water [at=<point>] [level=<y>]  # does the shell hold water (at: a point inside, default the middle)
/bp selection check gravity                  # sand, gravel and concrete powder with nothing below

/bp selection check water                    # a hollow ball: closed, or where it leaks
/bp selection check water level=70           # an open tank: does it leak when filled to y 70
```

---

### Shapes

- The first argument is the pattern for the shape's blocks: `stone` fills it with one block, `stone,dirt` picks one of two for each.
- A shape goes where you stand by default; `/bp system configuration placement` changes that.
- `-h` or `hollow=true` at the end makes it hollow.
- `at=x,y,z` puts any shape at a position.
- `dir=` chooses where the top points: `up` (default), `down`, `north`, `south`, `east`, `west`, `me` (where you look). Cylinders, cones, pyramids and domes grow that way; circles and rings face it. It turns around the `at=` point.
- `scale=` stretches any shape: one number (`scale=2`) for all three axes, or `scale=x,y,z` (0.1 to 8 each). The axes are the shape's own, so `y` is always its height, and `dir=` turns it afterward. Stretching a hollow shape leaves no holes.
- Round shapes (sphere, cylinder, cone, torus, dome, ellipsoid, circle) take `object=true`, which keeps the result as a selected shape object. `/bp object rotate` and `/bp object scale` then draw the shape again instead of moving blocks, so it stays smooth at any angle. It takes a single block (`stone`) and cannot be combined with `mask=`, `dir=` or `scale=`. Example: `/bp generate cylinder stone 4 12 object=true`

| Shape | Command | Range | Hollow |
|---|---|---|---|
| Sphere | `/bp generate sphere <pattern> <radius>` | radius 0.1 to 1000 | Empty inside |
| Cylinder | `/bp generate cylinder <pattern> <radius> <height>` | radius 0.1 to 1000, height 1 to world height | Empty inside |
| Cone | `/bp generate cone <pattern> <radius> <height>` | radius 0.1 to 1000, height 1 to world height | Empty inside |
| Pyramid | `/bp generate pyramid <pattern> <base> [height=<height>]` | 1 to 500 (height is the same as the base if left out) | Empty inside |
| Torus | `/bp generate torus <pattern> <major radius> <minor radius>` | 1 to 500, 0.1 to 100 | Empty inside |
| Dome | `/bp generate dome <pattern> <radius>` | 0.1 to 1000 | Empty inside |
| Circle | `/bp generate circle <pattern> <radius> [axis]` | 0.1 to 1000 | Outline |
| Ellipsoid | `/bp generate ellipsoid <pattern> <rx> <ry> <rz>` | 0.1 to 500 each | Empty inside |
| Cuboid | `/bp generate cuboid <pattern> <width> <height> <depth>` | width and depth 1–256, height 1 to world height | Empty inside |

```bash
/bp generate sphere stone 10
/bp generate sphere stone,dirt 10             # stone or dirt at each place
/bp generate sphere glass 15 -h               # hollow glass ball (= hollow=true)
/bp generate sphere stone 10 at=100,64,200
/bp generate sphere stone 10 at=pos2          # around the second corner
/bp generate cylinder oak_log 5 20
/bp generate cone dirt 10 20 -h
/bp generate torus stone 20 5
/bp generate circle stone 10 dir=north        # a circle standing up, facing north (or by axis: circle stone 10 z)
/bp generate cuboid stone 10 20 15 hollow=true
/bp generate cylinder oak_log 2 12 dir=east   # a log lying east
/bp generate cone stone 6 10 dir=down         # point down
/bp generate dome glass 8 dir=me -h           # a glass dome bulging the way you look
/bp generate pyramid sandstone 21 height=6    # a flat pyramid
/bp generate sphere stone 6 scale=1,2,1       # twice as tall
/bp generate torus stone 10 2 dir=south scale=1,1,0.5   # a flattened ring facing south
```

### Giving positions and areas

| To do this | Type |
|---|---|
| Set the first corner | `/bp selection pos1 100 64 200` |
| Build a sphere somewhere else | `/bp generate sphere stone 10 at=100,64,200` |
| Fill a box and keep your selection | `/bp edit set stone box=100,64,200..105,70,205` |
| Fill only within 5 blocks of a point | `/bp edit set if(within(position(100,64,200),5),stone)` |

Without `at=`, shapes go to the default place. Without `box=`, edits use your selection. Get a wand with `/bp tool give selection`, then left-click and right-click opposite corners. From the console or a command block, give the position with these options.

---

### Clipboard (`/bp clipboard`)

Copy the selection (`copy`, `cut`), paste it (`paste`), rotate, flip and scale it, and recall copies by history number. Save to a file with `/bp schematic save tower`. Where a paste lands, flags, transforms and slots are in the [Clipboard Guide](CLIPBOARD_GUIDE.md).

```bash
/bp clipboard copy -e                   # with entities
/bp clipboard paste -as                 # without air, and select the result
/bp clipboard rotate 90                 # 90 degrees around y
```

---

### More to generate

#### Mazes
```bash
/bp edit maze <wall pattern> [room size] [wall thickness] [options...]
/bp generate maze <wall pattern> <width> <depth> [room size] [wall thickness] [options...]
# /bp edit maze fills the selection, also a cylinder or polygon selection;
# /bp generate maze builds width x depth at a point (at=, or the default place) without a selection
# Room size 1 to 50 (default 5), wall thickness 1 to 10 (default 1). Write the sizes before any options
# Wall pattern: one block (stone) or a mix (stone,andesite / weight(3,stone),andesite), states too (oak_stairs[facing=east])
# More for generate maze: at=x,y,z (middle of the floor), dir=north|south|east|west|me (half and quarter), mask=<mask>, height=<per floor, default 4>

# Options, in any order
# algo=<algorithm>   dfs (default), prim, kruskal, grow, division, eller, bsp
#                    Round mazes, shaped selections and several floors: dfs, prim, kruskal or grow (the others become dfs)
# shape=<shape>      rect (default, the shape of the selection), circle, half, quarter
# entrances=<where>  a number (3; 0 is closed) or places: n ne e se s sw w nw, 45d (degrees clockwise from north),
#                    X/Z (at that block), in (half and quarter: into the middle room from the flat side or corner)
#                    With several floors, the floor first: 3:n (1 is the lowest), top:n. Default: one at random on floor 1
# levels=<floors>    floors stacked in the selection's height (at least 3 high each)
# up=<0..1>          share of rooms with a way up (default 0.02; more makes the maze easier)
# climb=<how>        between floors: scaffolding (default) or ladder (round mazes use scaffolding)
# width=<blocks>     width of doors and ways (default 2; no wider than a room, at least 2 on curves)
# seed=<seed>        the same seed gives the same maze (shown in the result)
# loops=<0..1>       open this share of dead ends so ways go round (default 0: exactly one way)
# goal=<block>       put this block in the room farthest from the entrance
# path=<block>       lay the solution from that room to the nearest exit. A thin block such as carpet can be walked on
#                    (a warning for blocks higher than 0.2). Not laid without entrances. path=<block>,first: to the first entrance
# materials=<a/b/c>  walls for each floor from the bottom, starting over when they run out. Each can be a pattern
# difficulty=<level> easy, normal or hard. Options you write yourself win
# x y z              the point a half or quarter faces

/bp edit maze stone 3 1                                     # fills the box, one entrance at random
/bp edit maze stone 5 1 algo=prim
/bp edit maze stone_bricks 2 1 shape=circle entrances=n,s   # round, entrances north and south
/bp edit maze oak_leaves 2 1 shape=quarter entrances=ne,in  # quarter, with an exit at the corner
/bp edit maze stone 3 1 entrances=120/-45                   # entrance at that block
/bp edit maze stone_bricks 2 1 levels=3 up=0.2 entrances=s  # three floors, a way up in 20% of the rooms
/bp edit maze stone 3 1 width=3 seed=42
/bp edit maze stone 3 1 loops=0.3                           # 30% of dead ends opened
/bp edit maze stone_bricks 2 1 levels=3 difficulty=hard climb=ladder goal=gold_block entrances=s,top:n
/bp edit maze stone 3 1 goal=gold_block path=red_carpet     # a goal, and a carpet from it to the exit
/bp edit maze stone 3 1 entrances=n,s goal=gold_block path=red_carpet,first
/bp edit maze stone 3 1 algo=prim shape=circle
/bp edit maze stone_bricks 2 1 levels=3 materials=stone_bricks/mossy_stone_bricks/cracked_stone_bricks
/bp generate maze stone_bricks 31 31 3 1 shape=circle entrances=n,s    # 31x31, no selection needed
/bp generate maze stone 25 25 3 1 shape=half dir=east at=100,64,100    # half circle facing east
```

- `edit maze` needs a selection. With a cylinder, ellipsoid or polygon selection the maze follows its shape, using only places where a whole room and its walls fit. Walls are as high as the selection.
- With a mask on, the maze fits itself to what the mask allows, with no gaps in the walls. If fewer than two rooms are left, or none at the outer edge, it is refused.
- `division` and `eller` work only in a full box; otherwise `dfs` is used and the result says so.
- Every room is connected by exactly one way, across floors too, unless you open `loops`.
- In the editor, use the **Maze** tool. It shows a preview over the selection, and clicking the world builds it. The preview uses the same calculation and a fixed seed, so you get the maze you see. It follows the selection's shape, but not masks.

#### Heightmaps
```bash
/bp generate heightmap <file> <pattern> [max height] [at=x,y,z]

# file: an image in buildpali/heightmaps/ in the game folder (PNG, JPG, BMP, GIF; the extension may be left out)
# max height: 1 to 256 (default 255)
# With a selection and no position, the image is stretched over the selection's floor; otherwise it keeps its size around the position
/bp generate heightmap mountain.png stone 100
/bp generate heightmap terrain.jpg dirt,grass_block 200
```

#### Images
```bash
/bp generate image <file> [width] [wall=true] [dither=none|blue|bayer|diffuse] [palette=<mask>] [map=flat|steps] [at=x,y,z]

# file: an image in buildpali/heightmaps/ in the game folder
# width: 1 to 256 blocks (one block per pixel if left out). wall=true stands it up; otherwise it lies at your feet
# dither: how colors no block has are mixed. diffuse for photos and skies, none or bayer for pixel art
# palette: which blocks to use. Concrete, wool and terracotta if left out
# map: to be seen on a map. Uses map colors, with the top to the north. flat is level; steps uses height for shades too
#      To fill one map exactly, use width 128 and give the map's northwest corner with at=
/bp generate image sunset 128 wall=true dither=diffuse
/bp generate image portrait 64 palette=#wool|#planks dither=diffuse
/bp generate image sunset 128 map=steps dither=diffuse at=-64,70,-64
/bp tool brush image logo 10 dither=blue
```

#### Trees
```bash
/bp generate tree <kind> [at=x,y,z] [seed=<seed>]

# Kinds: oak, birch, spruce, jungle, acacia, dark_oak, cherry, mangrove, bamboo, azalea, big_oak, mega_spruce, mega_jungle
/bp generate tree oak
/bp generate tree mega_spruce at=100,64,200
```

#### Painting biomes
```bash
/bp near biome <biome> <radius 0 to brush limit (default 64)> [at=x,y,z]   # in a circle around you, or around at=
/bp near biome forest 16
/bp near biome desert 8 at=aim
/bp edit biome set swamp                          # the whole selection
```

#### Curves and paths
```bash
/bp generate path point [x y z]                   # add a point
/bp generate path line <pattern> [t] [thick]      # draw a curve through the points
/bp generate path line <pattern> width=5 ground=true  # a flat path along the ground (width=7..3 gets narrower)
/bp generate slope <width> [pattern] [sides=]     # a ramp between two points: fills below, cuts above
/bp edit maze stone 3 1 algo=prim shape=circle    # Circular maze inside the selection
```

---

WorldEdit compatibility names (`//set`, `//copy`, `/brush`) are taken by the built-in `we_compat` preset. It is off when WorldEdit is installed; change it with `/bp custom preset on we_compat` and `off` (see [Coming from WorldEdit](FROM_WORLDEDIT.md)). For example stone patterns, put a JSON file from the [optional packs](../../../examples/presets) in the server's `config/buildpali/presets/` and start the server. `/bp custom preset list` shows the presets.

### Aliases

Save a command you use often under a short name.

```bash
/bp custom alias add <name> <command>
/bp custom alias info <name>
/bp custom alias explain <name> [arguments]   # show what goes where without running it
/bp custom alias list
/bp custom alias delete <name>
/bp custom alias clear confirm                # clear alone only asks

/bp custom alias add stone10 bp generate sphere stone 10
/bp custom alias add wall bp edit set stone_bricks

# With arguments
/bp custom alias add glassball "bp generate sphere glass $radius -h" radius=integer(default=8)
/bp glassball               # → /bp generate sphere glass 8 -h
/bp glassball 20            # → /bp generate sphere glass 20 -h
/bp glassball radius=20     # → the same, by name
```

Write a place for an argument as `$name`. Put the command in quotes to declare types after it as `name=type`.

| Write | Meaning |
|---|---|
| `$b` | One word. Any word if not declared |
| `b=pattern(default=stone)` | A type and a default. Types: `integer` `number` `boolean` `word` `string` `pattern` `mask` `player` `direction` |
| `n=integer(1..64)` | The range it takes |
| `$seed?` | `seed=value` if given, nothing if not |
| `b=list(pattern)` | Several words joined with commas: `stone dirt` → `stone,dirt` |
| `$...` | All the words that are left |
| `$d.opposite` `$d.axis` | For a direction (`d=direction`): the opposite way, the axis. Also for `$facing` |
| `$calc($n*2)` | Calculate with a number you were given |
| `$pos` `$pos1` `$pos2` `$facing` `$hand` `$player` | The caller's position, corners, direction, held block and name |
| `$$wall` | The caller's command variable `$wall` |

Give arguments in order or as `name=value`. The order is how they appear in the command, or the order of declaration if there are several. With two or more of the same kind (`$w $h`), names are safer.

An alias can call another, up to five deep. One that leads back to itself is refused when you save it. Names of built-in commands (set, sphere, undo and so on) cannot be used.

#### Macros

Record what you do and play it again. One undo takes back the whole playback.

```bash
/bp custom macro record tower           # start recording
/bp selection pos1                      # commands are added as you run them
/bp edit walls stone_bricks
/setblock ~ ~3 ~ lantern                # vanilla commands too (saved as run setblock ...)
/bp custom macro stop                   # save (cancel throws it away)

/bp custom macro play tower             # play the steps that are on, in order
/bp custom macro play tower 2           # step 2 only
/bp custom macro list
/bp custom macro info tower             # the steps and their numbers
/bp custom macro rename tower keep
/bp custom macro delete keep
```

Change steps by number. In the editor's Macros window you can drag steps to move them and click one to edit its command.

```bash
/bp custom macro step move tower 3 1            # step 3 to the front
/bp custom macro step insert tower 2 edit smooth 2
/bp custom macro step set tower 2 edit smooth 4
/bp custom macro step add tower edit set stone  # at the end; makes a new macro if there is none
/bp custom macro step off tower 2               # skip when playing (on turns it back on)
/bp custom macro step delete tower 2
```

- `$name` variables and `for=(...)` are saved as written and filled in when played.
- Commands that only show something or handle the history (lists, info, help, undo) are not recorded. Selecting and painting with the mouse are not commands, so they are not recorded either.
- Use quotes for names with spaces: `/bp custom macro play "stone tower"`.
- Up to 256 steps per macro and 256 macros per player.

#### Vanilla commands you can undo

```bash
/bp run fill $pos1 $pos2 dirt replace stone
/bp run summon armor_stand ~ ~ ~ {ShowArms:1b}
/bp run kill @e[type=item,distance=..20]
```

Write a command from the game or another mod after `/bp run`. It runs once earlier edits are done, and one undo brings back the blocks, the contents of containers and the entities it changed. You still need permission for that command. `$pos1` `$pos2` `$pos` `$facing` `$hand` `$player` work here.

Not undone: weather, time, scoreboards, players' state and items, items put in containers by `/item` and `/loot`, water, fire and plants that spread afterward, and changes in other dimensions. Who rides what after `/ride` stays too.

---

#### In command blocks and data packs

```mcfunction
bp selection pos1 100 64 100
bp selection pos2 120 70 120
execute store result score #changed build run bp edit replace dirt stone
```

- Commands run without a player (command blocks, functions, the console) all share one selection, clipboard and history. When several run at once their selections mix, so set the selection at the start of each function.
- `~ ~ ~` is the command block's place, or the one set by `execute positioned`.
- The number of changed blocks reaches the score when the edit is done. The next line still sees the old value; if you need the result, check it a little later with `schedule function`.
- Land protection mods look at a player's permissions, so they do not stop edits from command blocks, just as with vanilla `/fill`.
- Entity commands and `/bp run` cannot be run as an entity that is not a player (`/execute as <mob> run bp entity …`).

### Undo and redo

```bash
/bp history undo                     # the last thing you did, an edit or a selection change
/bp history undo selection           # the last selection change
/bp history redo selection
/bp history undo <kind> [times]      # kinds: auto, block, selection, clipboard, tool, all / 1 to 1000 times (undo block 3)
/bp history redo
/bp history redo <kind> [times]
/bp history clear <kind>             # empty it (all, block, selection, clipboard, tool)
```

When several people changed the same block:

- `undo` takes out only your edit. Blocks someone changed after you stay as they are, and you are told how many. If that person undoes later, the block from before both edits comes back.
- `redo` is like a new edit: it also overwrites what others changed meanwhile, and tells you how many. Undoing again brings their blocks back.
- `history rollback <player>` works the same way for all of that player's edits. The rollback is in your own history, so `undo` takes it back.
- Only BuildPali edits in the history count. Blocks placed or broken by hand are overwritten.

#### Snapshots
```bash
/bp history snapshot save [name]           # save the selection (name: default if left out)
/bp history snapshot restore [name]        # bring it back (only in the dimension it was taken in)
/bp history snapshot list
/bp history snapshot delete <name>
/bp history snapshot use <name|number>     # choose the one to restore, by name or number in the list
/bp history snapshot before|after <time>   # choose the one before or after a time
```

---

### Player speed

```bash
/bp system speed               # your speed now
/bp system speed 2             # twice as fast, walking and flying (0.1 to 10)
/bp system speed reset         # back to normal
```

---

### Jobs

```bash
/bp system job status             # the queue
/bp system job list               # active jobs
/bp system job pause [id|all]
/bp system job resume [id|all]
/bp system job stop [id|all]      # stop and keep what has changed
/bp system job cancel [id|all]    # stop and take it back
```

---

### Performance

```bash
/bp system info          # version, Java, memory, edits in progress
/bp system threads       # number of threads, threads for edits, your queue (only shown, not changed)
/bp system report        # save a diagnostic report to a file
```

---

### Around you, and the world (`/bp near`, `/bp world`)
```bash
/bp near drain <radius> [at=x,y,z] [mask=]             # remove water and lava
/bp near fix water <radius> [at=x,y,z] [mask=]         # make water still again
/bp near fix lava <radius> [at=x,y,z] [mask=]
/bp near fix liquid <radius> [at=x,y,z] [mask=]        # both
/bp near remove above <radius> [height] [at=] [mask=]  # blocks above (height up to the world's, default 256)
/bp near remove below <radius> [height] [at=] [mask=]
/bp near remove block <mask> <radius> [at=] [mask=]    # blocks that match a mask
/bp near replace <from> <to> <radius> [at=] [mask=]
/bp near replace notair() stone 5                      # everything but air within 5 blocks becomes stone
/bp near fill <pattern> <r> [depth] [at=] [mask=]      # fill a hole
/bp near fill <pattern> <r> recursive [at=] [mask=]    # fill it to the bottom

# The brushes' terrain operations once, around you or at=. All take [at=] [mask=]
/bp near raise 6 2                            # raise the ground by 2 within 6 blocks (lower does the opposite)
/bp near flatten 8                            # level it (8 deep by default)
/bp near erode 5                              # wear it down (also fillgaps, gravity, pull)
/bp near morph 5 3 1 3 1                      # erode, then fill (faces, times)
/bp near scatter stone 6 0.2                  # stone on 20% of the ground (cells=all: every block)
/bp near layer grass_block 8 mid=dirt base=stone at=aim # layers on the surface around where you look
/bp near sculpt raise 8 5.0 cosine stone at=aim mask=dirt # sculpt the terrain
/bp near extinguish [radius] [at=] [mask=]    # put out fire (default 40)
/bp near flora [radius] [density] [at=] [mask=]
/bp near forest <kind> <radius> [density] [at=] [mask=]
/bp near pumpkins [radius] [density] [at=] [mask=]
/bp near remove mobs [radius] [-r] [at=x,y,z]      # hostile mobs (-r: armor stands too)
/bp near remove entity <type> [radius] [at=x,y,z]  # entities of one type

/bp edit fall                         # Drop floating blocks in the selection
/bp selection distribution -d        # Count each block state separately

/bp world relight                             # calculate light again in the loaded chunks of this dimension
/bp world chunk info                          # the chunk you are in and its region file
/bp world chunk pregenerate [radius|status|stop]
/bp world biome info                          # the biome where you are
/bp world biome list [page]
```

---

### Schematics (`/bp schematic`)
```bash
/bp schematic save <name>                     # clipboard to config/buildpali/schematics/<name>.nbt
/bp schematic load <name>                     # .nbt; with the 3DIO module also .schem .schematic .litematic
/bp schematic list                            # files in WorldEdit's folder too, read-only
/bp schematic export <name> [overwrite=true]  # write a .schem to WorldEdit's folder (3DIO module)
/bp schematic code [name]                     # copy a share code (bpstruct1:...)
/bp schematic formats                         # formats this server reads and writes
/bp schematic materials                       # materials in the clipboard
/bp schematic verify start <file> [at=x,y,z]  # mark where a build differs from the schematic (3DIO module)
```

- Files are vanilla structure files (`.nbt`), which structure blocks and `/place template` also read.
- A copy made with a sphere, cylinder or lasso selection saves only the blocks inside that shape, so a paste leaves everything outside it alone. `.schem` always fills a box, so the empty part is saved as air.

---

### Terrain generation (terrain module)

```bash
/bp generate terrain <type> [radius] [seed] [at=x,y,z]
```

- **type**: `perlin`, `simplex`, `flat`
- **radius**: default 32, up to 128
- **seed**: the current time if left out
- **at=x,y,z**: the middle; where you stand if left out

---

### Getting around

#### Using a compass

With the compass in hand, left-click jumps to the block you look at (`/bp navigate jumpto`) and right-click goes through the wall in front of you (`/bp navigate through`). More are in the [Automation & World Guide](AUTOMATION_AND_WORLD_GUIDE.md).

---

### Working with arguments

#### Custom variables (`$name`)
```bash
/bp custom arguments add <name> <value>
/bp edit set $<name>          # inside a word too: weight(3,$<name>),dirt
/bp edit set $<name>[1]       # the second item of a list: counting starts at 0
/bp edit set pick($<name>)    # pick one by weight for the whole edit
/bp generate sphere stone $r*2+1 at=100+$r,64,0   # where a number goes (radius, position, count), calculate directly
/bp edit set sign(oak_sign,'No. $calc($r*2+1)')   # inside text, calculate with $calc( ). '$f-$r' stays text: 3-2

/bp custom arguments add blocks stone,dirt,grass_block
/bp edit set $blocks          # → stone,dirt,grass_block
```

- Variables work in any argument of a `/bp` command. Type `$` to see yours with their values.
- One value is one word. A value with spaces such as `stone mask=air` is refused; split it as `$block mask=$where`.
- `custom` commands that save aliases, variables and macros, and `tool bind command`, keep `$name` as written and fill it in when run.
- Names use lower-case letters, digits and `_`. To put letters right after one, write `$(name)`: `$(wood)_stairs`.
- Write `$$` for a plain `$`. With an unknown variable the command does not run, and you are shown the closest name.
- Variables are saved and are still there after a restart.

---

### Performance and side effects

#### Fast mode, side effects and messages

```bash
/bp system configuration fast [on|off|toggle]                # fast placing
/bp system configuration performance [effect] [state]        # side effects such as light and neighbor updates
/bp system configuration output [reset]                      # your message settings / back to the defaults
/bp system configuration output.alias_expand [first|always|off] # show the full command an alias ran (default: the first 3 times)
/bp system configuration output.result [summary|verbose|off] # how detailed results are
/bp system configuration output.coalesce [on|off|toggle]     # group repeated results in the action bar
/bp system configuration output.progress [actionbar|chat|off]# where progress is shown
/bp system configuration output.error_hints [on|off|toggle]  # show possible values with option errors
```

These cut needless updates and light calculation in large edits, and let each person choose how many messages they see.

---

### Objects in the world (`/bp object`)

Find a tree or a building as one **object**, then select, move, copy or turn it. Scanning leaves out the ground, and in a forest it tells trees apart even where their leaves touch. Moving or deleting a tree leaves the ground alone.

#### 1. Finding and selecting
```bash
/bp object scan                # scan the selection (or 15 blocks around you)
/bp object scan <radius> [at=x,y,z]
/bp object list                # what was found
/bp object use <id>            # select one
/bp object use tree kind=oak   # select every grown oak that was found
/bp object target              # the one you look at
/bp object next                # the next one
/bp object prev                # the one before
/bp object clear               # select none
/bp object info                # size, number of blocks, bounds
```

#### 2. Changing objects
```bash
/bp object move <dx> <dy> <dz> [copy=true|-c]   # -c copies instead
/bp object rotate <degrees> [x|y|z]             # -360 to 360, default y
/bp object flip [direction|me]                  # where you look if left out; or x/y/z, north...
/bp object clone [dx] [dy] [dz]                 # in place if left out
/bp object delete
/bp object delete tree                          # every grown tree found; trees people built stay
/bp object delete tree made=all                 # those too
/bp object keep tree                            # keep trees; remove buildings, paths, redstone and decorations (the ground stays)
/bp object species spruce                       # turn the selected tree into spruce, same shape
/bp object replace <from> <to>                  # replace blocks inside the object
/bp object repeat <count>                       # repeat the last placement (1 to 100)
/bp object analyze                              # its structure and how it is connected
```

---

### Entities (`/bp entity`)
```bash
/bp entity place block oak_stairs[facing=east] scale=0.5   # block display (the default place without at=)
/bp entity place item diamond_sword yaw=45                 # item display
/bp entity place block stone scale=pick(0.5,1,2) yaw=pick(0..359) seed=7 # random size and direction; the same place and seed give the same result
/bp entity place text "First line" "Second line" alignment=left   # text display (up to four lines)
/bp entity place armorstand arms=true head=0,30,0          # posed armor stand
/bp entity list 16                                         # nearest first; click a line to fill in an edit command
/bp entity move @e[type=block_display,distance=..5] 0 0.5 0 # parts of a block too
/bp entity rotate @e[type=block_display,distance=..5] 22.5 # several turn around their middle (axis x/y/z, default y)
/bp entity scale @e[type=block_display,limit=1,sort=nearest] 2 # twice its size (y and z can differ)
/bp entity clone @e[type=armor_stand,limit=1,sort=nearest] 2 0 0
/bp entity set text @e[type=text_display,limit=1,sort=nearest] "New text"
/bp entity edit @e[type=text_display,limit=1,sort=nearest] background=none brightness=15
/bp entity delete @e[type=text_display,distance=..5]
```

- Targets are vanilla selectors or UUIDs. Only displays, armor stands and markers change; other entities are skipped.
- One `/bp history undo` takes back one command.

---

### AI assistant and planner (`/bp ai`)

> AI features are in preparation. Commands and settings may change.

Needs the AI module and a model: see [Connecting an AI Model](LOCAL_LLM_GUIDE.md) and the [AI guide](AI_AGENT_GUIDE.md).

#### 1. Asking
```bash
/bp ai chat <message>          # talk, without building
/bp ai agent <prompt>          # make a building plan
/bp ai approve                 # approve it and build
/bp ai reject                  # throw it away
/bp ai status                  # connection and waiting work
/bp ai reload                  # read the settings and prompts again
/bp ai reset                   # start the conversation over
```

#### 2. Plans in steps
```bash
/bp ai plan start [force] <goal>       # make a plan (force for large work)
/bp ai plan large [force] <goal>       # a plan for very large builds
/bp ai plan refine <note>              # change it
/bp ai plan finalize                   # settle it
/bp ai plan status
/bp ai plan execute                    # build this step
/bp ai plan next
/bp ai plan auto <on|off>              # run the steps one after another
/bp ai plan feedback <message>         # comment on the result
```

#### 3. Modules and pipelines
```bash
/bp ai module list                     # building modules (foundation, walls, roof...)
/bp ai module info <id>
/bp ai module run <id> <goal>
/bp ai module rununtil <id> [max] <goal> # again until the result is good enough (max 1 to 20, default 5)

/bp ai pipeline list
/bp ai pipeline run <preset> <goal>
/bp ai pipeline rununtil <preset> [max] <goal>
/bp ai pipeline define <name> <csv>    # a preset from module ids (terrain,building,decoration)

/bp ai prompts list                    # prompt files you have replaced
/bp ai prompts reload
/bp ai prompts show <id>               # the prompt a module uses now
/bp ai prompts reset <id>              # forget the replacement held in memory
```

#### 4. AI history
```bash
/bp ai history list
/bp ai history undo [count]            # only AI work (1 to 50)
/bp ai history redo [count]
/bp ai history clear
```

#### 5. Settings
```bash
/bp ai configuration                          # all settings
/bp ai configuration uselocal <on|off>        # use a local model
/bp ai configuration model <model>            # cloud model (Tab lists them)
/bp ai configuration localmodel <name>        # local model (Tab lists the ones you have)
/bp ai configuration apikey <key>             # OpenAI API key
/bp ai configuration temperature <value>      # 0.0 to 1.0
/bp ai configuration autoexecute <on|off>     # build without asking
/bp ai configuration chainofthought <on|off>  # think step by step
/bp ai configuration fewshot <on|off>         # send examples along
/bp ai configuration maxtokens <count>        # longest answer
/bp ai configuration localcachettl <seconds>  # how long the list of local models is kept
```

#### 6. Looking at a build
```bash
/bp ai evaluate [scores]               # rate the building in the selection
/bp ai colorvariance                   # contrast and spread of its colors
/bp ai analyzetree                     # how a structure or tree branches
```

#### 7. Other programs (`/bp ai mcp`)

External tools can act only while you are online and only within your permissions. See the [AI guide](AI_AGENT_GUIDE.md#mcp).

| Level | What the tool can do |
|---|---|
| `look` | Read blocks only |
| `propose` (default) | Wait for your approval before editing |
| `selection` | Edit inside your selection and request approval elsewhere |
| `owner` | Edit anywhere you can |

Undo any unwanted edits before removing the connection. Afterwards, you cannot look up the tool by name.

```bash
/bp ai mcp start [port]                # accept connections, from this computer only (default port 25580)
/bp ai mcp key add <name> [level]      # allow a program; the key is shown once
/bp ai mcp key list
/bp ai mcp key level <name> <level>
/bp ai mcp key remove <name>
/bp ai mcp undo <name> [times]         # undo that program's last edits
/bp ai mcp proposals                   # proposals waiting for you
/bp ai mcp apply <id>                  # approve and build
/bp ai mcp approve <id>                # only approve; the program builds
/bp ai mcp reject <id>
/bp ai mcp status
/bp ai mcp stop
/bp ai mcp trace [on|off]              # keep a log of requests on this computer (off by default)
```

---

## Patterns

| Kind | Example | Meaning |
|------|------|------|
| One block | `stone` | |
| Full ID | `minecraft:stone` | |
| From a mod | `create:cogwheel` | |
| Random | `stone,dirt,sand` | Equal shares |
| Weighted | `weight(3,stone),dirt` | Shares by weight (`weight(number,pattern)`) |
| Exact numbers | `exact(stone,weight(3,dirt))` | Exactly these shares, in random places (not for brushes) |
| Signs with text | `sign(oak_sign,'No. $i',i=1..20)` | One for each number. In `exact(...)`, each number exactly once |
| Two numbers | `sign(oak_sign,'Floor $f, room $r',f=1..4,r=1..5)` | All 20 combinations. In `cycle(...)`, the last number changes first |
| Some combinations | `sign(oak_sign,'$f-$r',f=1..4,r=1..$f)` | 1, 2, 3, then 4. Add conditions with `where=$r!=3` |
| Blocks with data | `nbt(chest,'{Lock:"key $i"}',i=1..3)` | Vanilla SNBT in quotes; write a quote inside it twice (`''`) |
| Different data for each block | `nbt(chest,'{Lock:"$k"}',k=pick(red,blue))` | `pick(1..9)`, `pick(a,b)`: one at random for each block. Unlike a range (`k=1..9`), it adds no entries to the list |
| Some states random | `anystate(oak_stairs[half=bottom])` | The states you write stay, the others are random for each block |

### Pattern functions
```bash
/bp edit set "clipboard()"                          # the clipboard as a repeating pattern
/bp edit set "same()"                               # leave the block
/bp edit set "hand()"                               # the block in your hand (offhand() for the other)
/bp edit set "pos1([facing=east])"                  # the block at the first corner with its state and data, facing east
/bp edit replace #wool "keep(#terracotta)"          # a block from the tag, keeping the old state
/bp edit set "biomesurface()"                       # the biome's own surface
/bp edit set "surfacelayer(2,grass_block)"          # only the top two layers
/bp edit set "noise(perlin,stone,dirt,grass_block,size=20)"  # by noise (seed=2 gives another one)
/bp edit set "gradient(y,stone,andesite,dirt,dither=blue)"   # gradient (dither=bayer is regular, blend=0.5 is how wide it mixes)
/bp edit set "spaced(8,glowstone)"                  # no two closer than 8 blocks
/bp edit set "spaced2d(6,poppy)" mask=air&above(grass_block)  # the same, measured only sideways
/bp edit set "height(0..10,stone,11..20,dirt)"      # a pattern for each range of heights
```

All of them are in [Patterns](../reference/PATTERNS_REFERENCE.md).

### Your own functions

Save a list of definitions in `config/buildpali/functions.json`. This one places a pattern where a mask is true and keeps the other blocks unless you give a third argument.

```json
[
  {
    "name": "paint_if",
    "type": "pattern",
    "parameters": [
      {"name": "where", "type": "mask"},
      {"name": "paint", "type": "pattern"},
      {"name": "otherwise", "type": "pattern", "fallback": "same()"}
    ],
    "body": "if($where,$paint,$otherwise)"
  }
]
```

After `/bp system reload`, run `/bp edit set paint_if(stone,dirt)`. With a third argument, `paint_if(stone,dirt,sand)`, the other blocks become sand. To return a mask set `type` to `mask` and write, for example, `$a|$b` as the body. Put required arguments first and give the others a `fallback`. A name can have only one definition.

Arguments and results use the same five types.

| Type | Examples | Where it goes |
|------|---------|-------------|
| `mask` | `stone\|dirt` | The condition of `if`, filters |
| `pattern` | `stone,dirt` | Blocks to place, brush patterns |
| `number` | `2.5`, `length(offset(3,4,0))` | Weights, radii, sizes |
| `position` | `position(10,64,20)` | A block position in the world |
| `offset` | `offset(0,1,0)` | A distance from a point |

Positions are whole numbers. `translate(position,offset)` is the moved position and `difference(end,start)` the offset from start to end. `distance(position,position)` and `length(offset)` are straight distances in blocks.

Numbers and offsets can be calculated. Multiplication and division come before addition and subtraction, then left to right; brackets change the order.

| Type | Example | Result |
|------|---------|------|
| Numbers | `($radius + 2) * 3 / 2`, `-$radius` | `number` |
| Two offsets | `$a + $b`, `$a - $b` | `offset` |
| An offset and a whole number | `-$step`, `$step * 3`, `3 * $step` | `offset` |
| A position or offset | `x($point)`, `y($step)`, `z($point)` | `number` |

For example, `y($top)-y($bottom)` is the height between two positions, and `translate($origin,$step*2)` moves a position. Offsets are whole, so results with fractions or out of range are refused. In masks `^` is still "exactly one", and in patterns `,` is still a mix.

With this definition added, `/bp edit set if(zone(position(10,64,20)),gold_block)` turns only the blocks within 5 of the center to gold.

```json
{
  "name": "zone",
  "type": "mask",
  "parameters": [
    {"name": "center", "type": "position"},
    {"name": "radius", "type": "number", "fallback": "length(offset(3,4,0))"}
  ],
  "body": "within($center,$radius)"
}
```

`offset(distance,pattern)` and `offset(distance,mask)` also take your own functions that return an offset, besides `offset(x,y,z,target)`.

In multiplayer the server's definitions are used. To use them in previews your own game calculates, put the same file in your game's settings folder and restart.

---

## Tips

### Tab completion

Try `/bp generate sphere` followed by Tab, or type `minecraft:oa` first to narrow the choices.

### Movement speed

Try `/bp system speed 0.5` for detail, 1 for normal movement, 2–3 for fast travel and 5–10 for very fast travel.

### Hollow shapes

Use `/bp generate sphere stone 10 -h` or `/bp generate sphere stone 10 hollow=true`.

## Before you start

1. Give `/bp edit set` a selection, `box=` or `at=`.
2. Shapes start at your position unless you supply `at=x,y,z`.
3. Large shapes can slow the server. Test a small radius first.

## Troubleshooting

| Problem | What to do |
|------|------|
| "No selection" | Get the wand with `/bp tool give selection` and click two corners |
| "Unknown block" | Type `/bp generate sphere ` and press Tab for block names. |
| An alias does not work | Check `/bp custom alias list` |
| Flying is slow | `/bp system speed 3` |
