# Mask Grammar Reference

A **Mask** is a boolean filter that controls *which blocks may be modified* across edit options (`mask=`), brushes (`/bp tool mask`), and session-wide filters (`/bp mask set`).

<div class="bp-preview" data-grammar="mask"></div>

---

## 1. Operators & Precedence

BuildPali enforces **one symbol per operator**, evaluated in precedence order **`!` (highest) → `&` → `^` → `|` (lowest)**. Use parentheses `( )` to group sub-expressions.

| Symbol | Operation | Precedence | Example | Meaning |
|---|---|---|---|---|
| `!` | NOT | 1 (highest) | `!air` | Any non-air block |
| `&` | AND | 2 | `solid()&y(64..)` | Solid block at Y ≥ 64 |
| `^` | XOR | 3 | `stone^y(..60)` | Exactly one condition true |
| `\|` | OR | 4 (lowest) | `stone\|dirt\|gravel` | Matches any listed block |

- `true` matches everything; `false` matches nothing.
- Function calls always require parentheses even with zero arguments (`surface()`, `notair()`).
- Ranges are inclusive (`a..b`, `65..`, `..127`), and named arguments (`size=16`) go last.
- Default units are ratios `0..1` and degrees; explicit unit helpers are `percent(50)`, `deg(30)`, `rad(0.5)`, and `slope(1)`.

---

## 2. Blocks, States, Tags & Regex Matchers

| Form | Example | Description |
|---|---|---|
| Block ID | `stone`, `minecraft:oak_log` | Matches exact block type |
| Block tag | `#logs`, `#wool`, `#planks` | Matches any block in the tag |
| Block + state | `oak_stairs[facing=north,half=top]` | Matches block with all listed properties |
| State only | `[facing=north]`, `[waterlogged]` | Matches any block carrying that property/value |
| Regex | `regex('minecraft:(oak\|birch)_stairs')`<br>`regex('.*:.*_stairs')` | Full namespaced ID regex (escape single quotes as `''`) |

---

## 3. Built-in Mask Functions

### 3.1 Block Categories

| Function | Matches |
|---|---|
| `notair()` | Any non-air block (`air`, `cave_air`, `void_air` excluded) |
| `air()` | Air blocks only |
| `solid()` | Solid blocks |
| `fullcube()` | Full 1×1×1 solid cubes (excludes slabs, stairs, fences) |
| `liquid()` | Water, lava, and fluids |
| `natural()` | Natural terrain blocks (stone, dirt, grass, sand, gravel, etc.; not logs or leaves) |
| `ores()` | Ore blocks |
| `logs()` / `leaves()` | Log / leaf blocks |
| `hotbar()` | Any block type currently on your hotbar |
| `clipboard()` | Cells that still hold what your clipboard copied there |
| `region()` | Positions inside your active selection (without one the edit is refused) |

### 3.2 Position, Surface & Biome

| Function | Example | Matches |
|---|---|---|
| `surface()` | `surface()` | Exposed blocks touching air on at least one face; below the lowest layer of the world does not count as air |
| `wall()` | `wall()` | Blocks with at least one side touching air (the top may be open too) |
| `underground()` | `underground()` | Blocks, not air, with no face touching air (cave walls are left out) |
| `y(range)` | `y(64..128)`, `y(65..)`, `y(..0)` | Inclusive Y-height interval |
| `axis(a)` | `axis(y)` | The one layer through the edit's starting point, across that axis |
| `biome(id)` | `biome(desert)`, `biome(cherry_grove)` | Biome at the block column |
| `radius(range)` | `radius(2..5)` | Distance range from anchor |

### 3.3 Neighbor Predicates

| Function | Example | Matches |
|---|---|---|
| `above(mask)` | `above(grass_block)` | Cells sitting **above** a matching block (`y - 1`) |
| `below(mask)` | `below(stone)` | Cells sitting **below** a matching block (`y + 1`) |
| `offset(dx,dy,dz,mask)` | `offset(0,-2,0,bedrock)` | Relative offset `(dx, dy, dz)` matches `mask` |
| `touching(mask[,count])` | `touching(water,1..3)` | 6-face neighbor count matching `mask` |
| `beside(mask[,count])` | `beside(stone,1..4)` | 4-horizontal neighbor count matching `mask` |
| `around(mask[,count])` | `around(stone,14..26)` | Full 26-neighbor cube (including corners/edges) count |
| `near(mask,radius)` | `near(water,3)` | Any matching block within Euclidean radius `r` |

### 3.4 Slope, Lighting, Probability, Noise & Expressions

| Function | Example | Matches |
|---|---|---|
| `angle(range)` / `surfaceangle(range)` | `angle(40..90)` | Terrain slope / surface normal angle in degrees |
| `bend(range)` | `bend(0.5..2)`, `bend(-2..-0.5)` | How sharply the slope bends: above 0 where a rise begins, below 0 where the ground turns down |
| `peaks(range)` | `peaks(1..)` | Peaks and ridges, lower on both sides. The number is how many blocks the neighbours are lower on average (larger is sharper) |
| `pits(range)` | `pits(1..)` | Pits and gullies, higher on both sides. The number is how many blocks the neighbours are higher on average (larger is deeper) |
| `brightness(range[,sky])` | `brightness(0..7)`, `brightness(15..15,sky)` | Block light or sky light (`0..15`), as it was before the edit |
| `chance(p)` | `chance(0.5)`, `chance(percent(25))` | Position/seed-deterministic probability |
| `noise(type,range,size=n)` | `noise(simplex,0.3..0.7,size=16)` | 3D noise (`simplex`, `perlin`, `ridged`, `voronoi`) in range |
| `expr(expression)` | `expr(y>64 && x<10)` | Math expression evaluates to true (non-zero) |

---

## 4. Global Session Masks (`/bp mask`)

| Command | Role | Clear |
|---|---|---|
| `/bp mask set <mask>` | Global target filter for all edits & brushes | `/bp mask set none` |
| `/bp mask source <mask>` | Global source filter for brushes & copies (non-matching reads as air) | `/bp mask source none` |
| `/bp mask transform <transform>` | Global write coordinate transform | `/bp mask transform none` |
| `/bp mask texture <mask>` | Restrict block pool used by color patterns | `/bp mask texture none` |

---

## 5. WorldEdit / FAWE → BuildPali Mask Translation

| WorldEdit / FAWE | BuildPali Canonical |
|---|---|
| `stone,dirt` | `stone\|dirt` |
| `stone !air` | `stone&!air` |
| `>stone` / `<stone` | `above(stone)` / `below(stone)` |
| `#solid` / `#existing` / `#surface` | `solid()` / `notair()` / `surface()` |
| `%50` | `chance(0.5)` or `chance(percent(50))` |
| `~stone` | `touching(stone)` |
| `^[facing=north]` | `[facing=north]` |
| `=y>64` | `expr(y>64)` |

---

## Related Docs

- [Pattern Grammar Reference](PATTERNS_REFERENCE.md)
- [Expressions & Custom Functions Reference](EXPRESSIONS_REFERENCE.md)
- [Coming from WorldEdit, FAWE & Axiom](../guides/MIGRATION_GUIDE.md)
