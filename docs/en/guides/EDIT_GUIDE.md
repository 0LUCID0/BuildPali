# Editing, Patterns & Masks Guide (`edit` · `mask`)

`/bp edit` modifies blocks inside your active selection (or an inline `box=` / `at=` target). This guide covers how BuildPali's edit pipeline works under the hood, every `edit` command family, the complete **pattern grammar**, **mask grammar (`/bp mask`)**, multi-step building workflows, and troubleshooting.

<figure class="bp-shot" markdown>
![Medieval stone gatehouse with Perlin noise wall, blue-dither gradient towers, lanterns, and flower meadow](../../assets/images/shot-edit-patterns.png)
<figcaption>In-game result — Perlin-noise weathered wall, twin towers painted with <code>gradient(y,deepslate_bricks,stone_bricks,andesite,calcite,dither=blue)</code>, parapet lanterns, and a <code>spaced2d</code> wildflower meadow</figcaption>
</figure>

---

## 1. How the Edit Pipeline Works

Every edit runs through four deterministic, server-authoritative stages:

<figure class="bp-shot" markdown>
![BuildPali edit pipeline: scope, mask, pattern and seed, async commit](../../assets/images/en/mask-pattern-pipeline.svg)
<figcaption>Scope resolution → global &amp; local mask filtering → deterministic position-hashed pattern evaluation → MSPT-budgeted async commit &amp; branching history</figcaption>
</figure>

1. **Scope Resolution**: Defaults to your active selection. Pass `box=x1,y1,z1..x2,y2,z2` to target an inline cuboid without altering your selection, or `at=x,y,z` to target a single block.
2. **Mask Filtering (Where)**: Only blocks that satisfy **both** your global mask (`/bp mask set`) and the command's `mask=` option are modified.
3. **Deterministic Pattern & Seed (What)**: Every randomized pattern (`stone,dirt`, `weight`, `scatter`, `noise`) hashes the exact block position `(x, y, z)` together with `seed=`. Regardless of chunk order or worker threads, the same coordinates and `seed=` always produce the exact same blocks.
4. **Async Commit & Multiplayer-Safe History**: Large jobs stream safely within the server's per-tick MSPT budget and record into per-player branching history (`/bp history`).

---

## 2. Complete `/bp edit` Command Reference

### 2.1 Fill, Replace, Material/Form Remapping & Outlines

| Command | Arguments & Options | Behavior | Example |
|---|---|---|---|
| `/bp edit set` | `<pattern> [mask=] [box=\|at=] [seed=]` | Fill target scope (`air` clears) | `/bp edit set stone_bricks` |
| `/bp edit replace` | `<fromMask> <toPattern> [mask=] [box=]` | Replace matching blocks (omit `<fromMask>` to replace all non-air) | `/bp edit replace dirt\|gravel stone` |
| `/bp edit replace pairs` | `<from1> <to1> <from2> <to2> ...` | Apply multiple replacements as one undoable edit | `/bp edit replace pairs oak_planks spruce_planks oak_log spruce_log` |
| `/bp edit swap` | `<first> <second> [mask=] [box=]` | Exchange two block types in place | `/bp edit swap oak_planks birch_planks` |
| `/bp edit remap material` | `<from> <to> [mask=] [box=]` | **Preserve every form & orientation** (stairs, slabs, walls, doors, fences) while swapping material family | `/bp edit remap material oak spruce` |
| `/bp edit remap form` | `<from> <to> [mask=] [box=]` | **Preserve material** while changing block form (e.g., slabs → stairs) | `/bp edit remap form slab stairs` |
| `/bp edit walls` | `<pattern> [mask=] [box=]` | Fill the four vertical perimeter walls only | `/bp edit walls deepslate_bricks` |
| `/bp edit faces` | `<pattern> [mask=] [box=]` | Enclose all six outer faces (walls + floor + roof) | `/bp edit faces glass` |
| `/bp edit hollow` | `[thickness 1..10] [mask=] [box=]` | Hollow out interior leaving a shell (default thickness `1`) | `/bp edit hollow 2` |
| `/bp edit center` | `<pattern> [mask=] [box=]` | Place at geometric center (2 blocks wide on even dimensions) | `/bp edit center sea_lantern` |
| `/bp edit line` | `<pattern> [mask=] [box=]` | Draw a 3D Bresenham line from `pos1` to `pos2` | `/bp edit line oak_fence` |

!!! tip "Why `remap material` beats chained `replace` commands"
    Converting an oak cottage to spruce normally takes 6+ separate replacements (planks, logs, stairs, slabs, fences, doors). `/bp edit remap material oak spruce` converts the entire material family in one pass while keeping every `facing`, `half`, `shape`, and `waterlogged` property intact.

### 2.2 Terrain Shaping, Surfaces & Auto-Shading

| Command | Key Arguments | Behavior |
|---|---|---|
| `/bp edit smooth` | `[iterations] [mask=] [box=]` | Smooth terrain height & surface irregularities |
| `/bp edit naturalize` | `[mask=] [box=]` | Top 1 block grass, next 2 blocks dirt |
| `/bp edit overlay` | `<pattern> [mask=] [box=]` | Place one layer directly **above** every exposed surface |
| `/bp edit surface` | `<pattern> [depth=<n>] [mask=] [box=]` | Repaint the top `n` blocks (default `1`) of each ground column |
| `/bp edit raise` / `lower` | `<amount> [edge=<n>] [mask=] [box=]` | Raise or lower terrain columns (`edge=4` feathers borders over 4 blocks) |
| `/bp edit flatten` | `<y> [edge=<n>] [mask=] [box=]` | Level all columns to height `y` (carves above, fills below with top block) |
| `/bp edit erode` / `fillgaps` / `morph` | `[iterations 1..5] [edge=<n>]` / — / `<erode faces> <passes> <grow faces> <passes>` | Erode exposed terrain, fill cavities, or combine eroding and growing |
| `/bp edit scatter` | `<pattern> [density 0..1, 0.3 by default] [cells=ground\|all] [edge=<n>]` | Scatter on top of the ground; `cells=all` mixes it into every cell of the selection (weathered walls and floors) |
| `/bp edit green` / `flora` / `forest` | `— / [density] / [type] [density]` | Convert dirt to grass / plant flora / plant trees |
| `/bp edit snow` / `snowsmooth` / `thaw` | `[iterations]` | Cover with snow / smooth 8-level snow layers / melt snow & ice |
| `/bp edit fall` / `noise` / `biome set` | — / `<type> [scale]` / `<biome>` | Drop floating blocks / apply noise height / set selection biome |
| `/bp edit autoshade` | `<dark..light palette> [light direction]` | Automatically shade surfaces based on surface normal vs. light vector |

Choose one example at a time. For morph, give the face count and passes for erosion, then for growth. For shading, start with the darkest material.

```text
/bp edit smooth 2
/bp edit naturalize
/bp edit overlay moss_carpet
/bp edit surface dirt depth=2
/bp edit raise 3 edge=4
/bp edit lower 2
/bp edit flatten 64
/bp edit erode 2
/bp edit fillgaps
/bp edit morph 3 1 4 1
/bp edit scatter poppy 0.3
/bp edit green
/bp edit flora 0.1
/bp edit forest oak 0.05
/bp edit snow
/bp edit snowsmooth 2
/bp edit thaw
/bp edit fall
/bp edit noise perlin 1
/bp edit biome set forest
/bp edit autoshade black_concrete,gray_concrete,white_concrete up
```

### 2.3 Move, Stack, Clone & In-Place Transforms

| Command | Key Arguments | Behavior |
|---|---|---|
| `/bp edit move` | `<amount> [dir] [-a] [-s] [-e] [mask=] [box=]` | Translate blocks along direction (defaults to facing direction; leaves air behind) |
| `/bp edit stack` | `<count> [dir] [-s] [-e] [mask=] [box=]` | Repeat selection adjacently `count` times (ideal for bridges, arches, walls) |
| `/bp edit clone` | `<distance> [dir] [-s] [-e] [mask=] [box=]` | Duplicate selection at the given distance while keeping original |
| `/bp edit extrude` | `<amount> [dir] [box=]` | Extrude a face outward (negative values carve inward) |
| `/bp edit rotate` | `<angle> [axis x\|y\|z] [displays=true]` | Rotate in place (`displays` converts arbitrary angles to block displays) |
| `/bp edit flip` | `[axis x\|y\|z]` | Mirror in place (auto-flips directional states) |
| `/bp edit deform` | `<expression> [raw=true] [origin=true]` | Deform via math formula (normalized `-1..1` by default, or world coords with `raw=true`) |
| `/bp edit distort` / `shatter` | `<size> <amount>` / `<pieces> <crack>` | Smooth 3D noise distortion / crack build into fractured pieces |
| `/bp edit update` | `[shapes\|physics]` | Reconnect fences/stairs/panes (`shapes`) or trigger water/sand physics (`physics`) |
| `/bp edit regenerate` | `[box=]` | Restore original worldgen terrain inside the selection |

For move, stack and clone, `-s` moves the selection and `-e` includes entities. Move also accepts `-a` to skip air. Try these separately.

```text
/bp edit move 5 east -a
/bp edit stack 3 up -s
/bp edit clone 12 north -e
/bp edit extrude 2 up
/bp edit rotate 90 y
/bp edit flip x
/bp edit deform "y-=0.2"
/bp edit distort 8 2
/bp edit shatter 6 1
/bp edit update shapes
/bp edit update physics
/bp edit regenerate
```

### 2.4 Automated Minimal Lighting (`/bp edit light`)

Instead of blindly placing torches on a grid, BuildPali simulates real Minecraft block-light attenuation (accounting for walls and occluders) and solves for the **minimum number of light sources** needed to reach your target brightness:

```bash
/bp edit light dark                  # Count and highlight blocks below target light level
/bp edit light place lantern         # Auto-place minimal light sources (fully undoable)
/bp edit light block 15              # Set block light directly
/bp edit light sky 15                # Set sky light directly
/bp edit light clear                 # Zero light levels
/bp edit light relight               # Recompute lighting across selection
```

### 2.5 Math Expressions, Ores & Noise Caves

```bash
# Relative coordinates x, y, z centered on selection (quote expressions containing spaces)
/bp edit generate stone "x**2 + y**2 + z**2 < 100"
/bp edit generate stone "y < sin(x/5)*5 + cos(z/5)*5"
/bp edit generate stone "y < tan(deg(30))*x"
/bp edit generate stone "simplex(x/12,y/12,z/12) > 0.5"

# Read live world state via is('mask', dx, dy, dz)
/bp edit generate oak_leaves "is('air') && is('notair()',0,-1,0) && simplex(x/4,y/4,z/4) > 0.6"

# Ore veins and full Overworld ore distribution
/bp edit ore diamond_ore 6 10
/bp edit ore weight(3,iron_ore),copper_ore 8 20
/bp edit ores
/bp edit ores ground=stone|deepslate

# Noise caves (density 0..1, default 0.5)
/bp edit caves 0.45 seed=42
```

---

## 3. Complete Pattern Grammar Reference

### 3.1 Core Pattern Syntax

| Syntax | Example | Behavior |
|---|---|---|
| Single block / state | `stone`, `oak_stairs[facing=north,half=top]` | Places exact block state |
| Block tag | `#planks`, `#wool` | Picks uniformly from blocks in the tag |
| Uniform mix (`,`) | `stone,andesite,cobblestone` | Equal probability per cell |
| Weighted mix | `weight(5,stone_bricks),weight(2,mossy_stone_bricks),cracked_stone_bricks` | Exact weight ratios (5:2:1) |
| Exact counts | `exact(stone,weight(3,dirt))` | Exact 25% / 75% cell counts randomly distributed (non-brush commands) |
| Partial random states | `anystate(oak_stairs[half=bottom])` | Keeps listed properties fixed, randomizes all others |
| Deterministic seed | `... seed=42` | Reproduces exact layout (omitting prints the used seed in chat) |

### 3.2 Pattern Functions

| Function | Example | Description |
|---|---|---|
| `noise` | `noise(perlin,stone,andesite,cobblestone,size=8)` | 3D procedural noise (`perlin`, `simplex`, `ridged`, `voronoi`) |
| `gradient` | `gradient(y,deepslate_bricks,stone_bricks,andesite,calcite,dither=blue)` | Axis gradient (`x`, `y`, `z`; `path` along the path in `generate path line`) with `dither=blue\|bayer` and `blend=0..1` |
| `height` | `height(-60..0,deepslate,1..64,stone,65..120,calcite)` | Height-band material switching |
| `if` | `if(surface(),grass_block,stone)` | Conditional branch using any mask |
| `keep` | `keep(#terracotta)` | Change block type while preserving existing block states |
| `spaced` / `spaced2d` | `spaced(8,glowstone)` / `spaced2d(4,poppy,dandelion)` | Enforce minimum 3D or horizontal spacing between placements |
| `surfacelayer` | `surfacelayer(2,grass_block)` | Apply only within `n` blocks of exposed surfaces |
| `biomesurface` / `clipboard` | `biomesurface()` / `clipboard()` | Biome surface block / tiled clipboard pattern |
| `same` / `hand` / `offhand` / `pos1` | `same()`, `hand()`, `offhand()`, `pos1([facing=east])` | Keep existing / main hand / off hand / copy `pos1` with state override |
| Signs & SNBT | `exact(sign(oak_sign,'No. $i',i=1..20))`, `nbt(chest,'{Lock:"$k"}',k=pick(red,blue))` | Sequential signs, nested ranges, and block-entity NBT |

---

### 3.3 Signs and block data

Use `exact` for one of each number. In `cycle` the last variable moves fastest. Use `where=` to skip room 3. The chest example picks a random lock per block.

```text
/bp edit set "exact(sign(oak_sign,'No. $i',i=1..20))"
/bp edit set "cycle(sign(oak_sign,'Floor $f Room $r',f=1..4,r=1..5))"
/bp edit set "cycle(sign(oak_sign,'$f-$r',f=1..4,r=1..$f,where=$r!=3))"
/bp edit set "nbt(chest,'{Lock:\"$k\"}',k=pick(red,blue,gold))"
```

## 4. Complete Mask Grammar & Global Masks (`/bp mask`)

### 4.1 Operators & Precedence

BuildPali uses **one symbol per operator** with precedence **`!` (highest) → `&` → `^` → `|` (lowest)**:

| Symbol | Operation | Example | Meaning |
|---|---|---|---|
| `!` | NOT | `!air` | Any non-air block |
| `&` | AND | `solid()&y(64..)` | Solid block at Y ≥ 64 |
| `^` | XOR | `stone^y(..60)` | Exactly one condition true |
| `\|` | OR | `stone\|cobblestone\|andesite` | Matches any listed block |

### 4.2 Mask Function Catalog

| Group | Functions | Examples |
|---|---|---|
| **Blocks & States** | `<block>`, `#<tag>`, `[<prop>]`, `regex('<re>')` | `oak_stairs[facing=north]`, `[waterlogged]`, `regex('.*:.*_stairs')` |
| **Built-in Sets** | `notair()` `air()` `solid()` `fullcube()` `liquid()` `natural()` `ores()` `logs()` `leaves()` `hotbar()` `region()` | Non-air, solid, full cube, ores, logs, leaves, hotbar blocks |
| **Position & Surface** | `surface()` `wall()` `underground()` `y(a..b)` `axis(x\|y\|z)` `biome(<id>)` | Air-exposed surfaces, walls with a side open, buried blocks, inclusive height ranges |
| **Neighbors** | `above(<m>)` `below(<m>)` `offset(dx,dy,dz,<m>)` `touching(<m>,a..b)` `beside(<m>,a..b)` `around(<m>,a..b)` `near(<m>,r)` | Direct neighbors, 6-face count, 4-horizontal count, 26-neighbor cube, radius search |
| **Terrain & Logic** | `angle(a..b)` `surfaceangle(a..b)` `brightness(a..b[,sky])` `chance(p)` `noise(type,a..b,size=n)` `expr(<e>)` | Slope degrees, light level 0–15, probability `0..1` or `percent(50)`, noise, math |

### 4.3 Global Session Masks (`/bp mask`)

=== "Commands (/bp)"

    ```bash
    /bp mask set !air&surface()          # Global target mask for all edits & brushes
    /bp mask set none                    # Clear global target mask
    /bp mask source solid()              # Global source mask (non-matching reads as air)
    /bp mask transform none              # Global write coordinate transform
    /bp mask texture #wool|#terracotta   # Restrict color-based pattern choices
    ```

=== "Editor GUI"

    - Open **Global Mask** in the Left Dock or click the **Mask widget** on the Bottom Status Bar.
    - Basic mode uses visual Include/Exclude block chips; expand **Advanced** for full mask expressions.

---

## 5. Temporary boxes, points and loops

Keep your selection while filling a temporary `box=`. Use `at=` with `for=` to build ten steps in one undo, or skip the middle pillar for a gate. The limit is 4,096 repetitions. Invalid coordinates or values stop the loop before placement.

```text
/bp edit set stone_bricks box=pos1..10,70,20
/bp edit set stone_bricks at=$i,63+$i,0 for=(i=1..10)
/bp generate cylinder quartz_pillar 1 8 at=$i*6,64,0 for=(i=1..9,where=$i!=5)
```

## 6. End-to-End Workflow: Medieval Gatehouse & Weathered Courtyard

Recreate the gatehouse shown at the top of this page in six commands:

```bash
# 1. Weathered Perlin curtain wall with open archway
/bp edit set "noise(perlin,stone_bricks,mossy_stone_bricks,cracked_stone_bricks,cobblestone,size=5)" box=100,64,100..132,74,102 seed=108
/bp edit set air box=113,64,100..119,70,102

# 2. Twin blue-dither vertical gradient towers
/bp edit set "gradient(y,deepslate_bricks,stone_bricks,andesite,calcite,dither=blue)" box=98,64,98..104,82,104 seed=12
/bp edit set "gradient(y,deepslate_bricks,stone_bricks,andesite,calcite,dither=blue)" box=128,64,98..134,82,104 seed=12

# 3. Parapet lanterns every 6 blocks & evenly spaced wildflowers in front
/bp edit set lantern box=101,75,101..131,75,101 mask=expr(x%6==0)
/bp edit set "spaced2d(3,poppy,dandelion,cornflower,azure_bluet)" box=100,64,104..132,64,120 mask=air&above(grass_block) seed=7
```

---

## 7. Troubleshooting

??? warning "My `/bp edit` command succeeded with 0 blocks changed"
    Check whether an active global mask (`/bp mask set`) is filtering out your selection. Look at the Mask widget in the bottom status bar or run `/bp mask set none` to clear it.

??? warning "`mask=stone,dirt` is rejected as a syntax error"
    In BuildPali's canonical grammar, `,` mixes **patterns** while `|` combines **masks** (OR). Write `mask=stone|dirt`. For the compatibility forms `>stone`, `#solid` and `%50`, use `above(stone)`, `solid()` and `chance(0.5)` in `/bp`.

??? warning "My math expression or pattern function gets split into multiple arguments"
    Wrap any expression or function containing spaces in double quotes, e.g. `"y < sin(x/5)*5"`.

---

## Related Guides

- [Region Selection & Physics Check Guide](SELECTION_GUIDE.md)
- [Near Guide](NEAR_GUIDE.md)
- [Brush & Tool Guide](BRUSH_GUIDE.md)
