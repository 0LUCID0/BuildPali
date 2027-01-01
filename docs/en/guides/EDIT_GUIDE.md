# Editing, Patterns & Masks Guide (`edit` · `mask`)

`/bp edit` modifies blocks inside your active selection (or an inline `box=` / `at=` target). This guide covers all five families of `edit` commands alongside BuildPali's **pattern grammar** and **mask grammar (`/bp mask`)**.

<figure class="bp-shot" markdown>
![Perlin noise wall and vertical blue-dither gradient towers](../../assets/images/shot-edit-patterns.png)
<figcaption>In-game result — Perlin-noise weathered stone wall flanked by twin towers painted with <code>gradient(y,deepslate_bricks,stone_bricks,andesite,calcite,dither=blue)</code></figcaption>
</figure>

<figure class="bp-shot" markdown>
![BuildPali edit pipeline: scope, mask, pattern and seed, async commit](../../assets/images/en/mask-pattern-pipeline.svg)
<figcaption>Masks decide where edits apply, patterns compute which block to place, and every edit records cleanly into branching history</figcaption>
</figure>

---

## 1. Five Families of `/bp edit`

### 1.1 Fill, Replace & Outlines

| Command | Purpose | Example |
|---|---|---|
| `/bp edit set <pattern>` | Fill selection (`air` to clear) | `/bp edit set stone_bricks` |
| `/bp edit replace <from> <to>` | Replace blocks matching a mask | `/bp edit replace dirt,cobblestone stone` |
| `/bp edit replace pairs <pairs...>` | Run multiple replacements in one pass | `/bp edit replace pairs oak_planks spruce_planks oak_log spruce_log` |
| `/bp edit swap <first> <second>` | Swap two block types | `/bp edit swap oak_planks birch_planks` |
| `/bp edit remap material <from> <to>` | Change material family while keeping stairs/slabs/walls | `/bp edit remap material oak spruce` |
| `/bp edit remap form <from> <to>` | Change block form while keeping material | `/bp edit remap form slab stairs` |
| `/bp edit walls <pattern>` | Build the four vertical walls | `/bp edit walls deepslate_bricks` |
| `/bp edit faces <pattern>` | Enclose all six outer faces | `/bp edit faces glass` |
| `/bp edit hollow [thickness]` | Hollow out interior (thickness 1–10, default 1) | `/bp edit hollow 2` |
| `/bp edit center <pattern>` | Place block(s) at the geometric center | `/bp edit center glowstone` |
| `/bp edit line <pattern>` | Draw a straight line from `pos1` to `pos2` | `/bp edit line oak_fence` |

### 1.2 Terrain & Surface Dressing

| Command | Purpose | Example |
|---|---|---|
| `/bp edit smooth [iterations]` | Smooth terrain contours | `/bp edit smooth 3` |
| `/bp edit naturalize` | Top 1 block grass, next 2 blocks dirt | `/bp edit naturalize` |
| `/bp edit overlay <pattern>` | Place a single layer directly above exposed surfaces | `/bp edit overlay moss_carpet` |
| `/bp edit surface <pattern> [depth=<n>]` | Repaint the top `n` blocks of terrain | `/bp edit surface sandstone depth=3` |
| `/bp edit raise <amount>` / `lower <amount>` | Raise or lower ground columns (`edge=` feathers borders) | `/bp edit raise 4 edge=3` |
| `/bp edit flatten <y>` | Level terrain columns to height `y` | `/bp edit flatten 64 edge=4` |
| `/bp edit erode [iterations]` / `dilate` / `morph` | Erode exposed terrain, fill cavities, or erode-then-dilate | `/bp edit erode 2 edge=2` |
| `/bp edit scatter <pattern> <density>` / `splatter` | Scatter onto surfaces or randomly into blocks | `/bp edit scatter poppy,dandelion 0.15` |
| `/bp edit green` / `flora` / `forest` | Turn dirt to grass, plant flora, or plant trees | `/bp edit forest oak 0.08` |
| `/bp edit snow` / `snowsmooth` / `thaw` | Cover with snow, smooth snow layers, or melt snow/ice | `/bp edit snowsmooth 2` |
| `/bp edit fall` / `noise` / `biome set` | Drop floating blocks, apply noise height, set biome | `/bp edit biome set cherry_grove` |
| `/bp edit autoshade <palette> <light>` | Shade surfaces from dark to light based on a light vector | `/bp edit autoshade blackstone,deepslate,stone,calcite 1,2,1` |

### 1.3 Move, Stack, Clone & In-Place Transforms

| Command | Purpose | Example |
|---|---|---|
| `/bp edit move <amount> [dir]` | Move blocks in direction (leaves air behind) | `/bp edit move 5 up` |
| `/bp edit stack <count> [dir]` | Repeat selection along direction | `/bp edit stack 4 north` |
| `/bp edit clone <count> [dir]` | Copy selection along direction while keeping original | `/bp edit clone 3 east` |
| `/bp edit extrude <amount> [dir]` | Extrude a face outward (negative carves inward) | `/bp edit extrude 3 up` |
| `/bp edit rotate <angle> [axis]` | Rotate selection in place (`displays` for arbitrary angles) | `/bp edit rotate 90 y` |
| `/bp edit flip [axis]` | Mirror selection in place | `/bp edit flip x` |
| `/bp edit deform <expression>` | Deform coordinates via math expression (`raw=true`, `origin=true`) | `/bp edit deform "y -= 0.2*sin(x*3)"` |
| `/bp edit distort <size> <amount>` / `shatter` | Organic noise distortion / crack into fragments | `/bp edit shatter 8 2` |
| `/bp edit update [shapes\|physics]` | Refresh connected block shapes or trigger physics | `/bp edit update shapes` |
| `/bp edit regenerate` | Restore original worldgen terrain in selection | `/bp edit regenerate` |

### 1.4 Automated Minimal Lighting (`/bp edit light`)

Uses real Minecraft light propagation to place the **fewest possible light sources** needed to eliminate dark spots:

```bash
/bp edit light dark                  # Count and highlight blocks below target light level
/bp edit light place lantern         # Auto-place minimal light sources (undoable)
/bp edit light block 15              # Directly set block light
/bp edit light sky 15                # Directly set sky light
/bp edit light clear                 # Zero light levels
/bp edit light relight               # Recompute lighting in selection
```

### 1.5 Math Expressions, Ores & Caves

```bash
# Relative coordinates x, y, z centered on selection
/bp edit generate stone "x**2 + y**2 + z**2 < 100"
/bp edit generate stone "simplex(x/12,y/12,z/12) > 0.5"
/bp edit generate oak_leaves "is('air') && is('existing()',0,-1,0) && simplex(x/4,y/4,z/4) > 0.6"

# Ore veins & overworld distribution
/bp edit ore diamond_ore 6 10
/bp edit ores

# Noise caves (density 0..1, reproducible with seed=)
/bp edit caves 0.5 seed=42
```

!!! tip "Inline `box=`, `at=`, and `for=` Loops"
    Most `/bp edit` commands accept `box=x1,y1,z1..x2,y2,z2` or `at=x,y,z` so you can edit without changing your active selection, and `for=(i=1..10)` to repeat cleanly as one undo step:
    ```bash
    /bp edit set stone box=pos1..10,70,20
    /bp edit set stone at=$i,63+$i,0 for=(i=1..10)
    ```

---

## 2. Pattern Grammar (What to Place)

| Syntax | Example | Meaning |
|---|---|---|
| Single / Tag | `stone`, `minecraft:oak_log`, `#planks` | Single block or tag |
| Uniform random | `stone,andesite,cobblestone` | Equal probability per cell |
| Weighted random | `weight(3,stone),weight(2,andesite),dirt` | Weighted ratios (3:2:1) |
| Exact counts | `exact(stone,weight(3,dirt))` | Exact block ratios randomly distributed |
| Randomize states | `anystate(oak_stairs[half=bottom])` | Fix listed states, randomize the rest |
| Pattern functions | `noise(perlin,stone,dirt,size=12)`, `gradient(y,deepslate,stone,calcite,dither=blue)`, `spaced2d(6,poppy)`, `keep(#terracotta)`, `if(surface(),grass_block,stone)`, `clipboard()`, `hand()`, `existing()`, `surfacelayer(2,grass_block)`, `height(0..10,deepslate,11..64,stone)` | Procedural, contextual, and conditional block generation |
| Signs & SNBT | `exact(sign(oak_sign,'No. $i',i=1..20))`, `nbt(chest,'{Lock:"$k"}',k=pick(red,blue))` | Sequential signs and block-entity NBT |

---

## 3. Mask Grammar & Global Masks (`/bp mask`)

Masks filter **which blocks may be modified**. BuildPali enforces one symbol per operator:

| Operator | Meaning | Example |
|---|---|---|
| `\|` | OR | `stone\|dirt` |
| `&` | AND | `existing()&y(64..)` |
| `!` | NOT | `!air` |
| `^` | XOR | `stone^y(..60)` |
| `( )` | Grouping | `(stone\|cobblestone)&surface()` |

Common mask functions: `existing()`, `air()`, `solid()`, `fullcube()`, `liquid()`, `natural()`, `surface()`, `wall()`, `underground()`, `y(64..128)`, `biome(desert)`, `above(stone)`, `below(air)`, `offset(0,-1,0,grass_block)`, `touching(water,1..3)`, `around(stone,14..26)`, `near(water,3)`, `angle(40..50)`, `brightness(0..7)`, `chance(0.5)`, `noise(simplex,0.3..0.7,size=16)`, `expr(y>64 && x<10)`, `regex('.*:.*_stairs')`.

=== "Commands (/bp)"

    ```bash
    /bp mask set !air&surface()       # Global target mask for all edits & brushes
    /bp mask set none                 # Clear global mask
    /bp mask source solid()           # Global source mask for brushes
    /bp mask transform none           # Global write transform
    /bp mask texture #wool|#terracotta # Restrict color-based patterns
    ```

=== "Editor GUI"

    - Click **Global Mask** in the Left Dock or the **Mask widget** on the Bottom Status Bar.
    - Use visual Include/Exclude block chips in Basic view, or enter full mask expressions in Advanced view.

---

## 4. Practical Recipes

```bash
# Weathered Perlin castle wall (from the header screenshot)
/bp edit set "noise(perlin,stone_bricks,mossy_stone_bricks,cracked_stone_bricks,cobblestone,size=5)" seed=108  # (1)!

# Vertical blue-dither gradient tower
/bp edit set "gradient(y,deepslate_bricks,stone_bricks,andesite,calcite,dither=blue)" seed=12  # (2)!

# Swap an entire oak build to spruce while preserving stairs, slabs, and doors
/bp edit remap material oak spruce

# Plant evenly spaced wildflowers on grass surfaces only
/bp edit set "spaced2d(4,poppy,dandelion,cornflower)" mask=air&above(grass_block) seed=7
```

1. `size=5` creates natural ~5-block clusters; `seed=108` reproduces the exact pattern.
2. `dither=blue` blends vertical bands smoothly without harsh grid lines.

---

## Related Guides

- [Selection Guide](SELECTION_GUIDE.md)
- [Near Guide](NEAR_GUIDE.md)
- [Brush & Tool Guide](BRUSH_GUIDE.md)
