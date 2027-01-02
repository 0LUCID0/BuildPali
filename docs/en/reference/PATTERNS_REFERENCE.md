# Pattern Grammar Reference

A **Pattern** defines *what blocks to place* across every block-placing category (`edit`, `generate`, `near`, `tool brush`) and inside the Editor GUI **Material / Pattern Editor**.

<div class="bp-preview" data-grammar="pattern"></div>

<figure class="bp-scroll-frame" markdown>
<div class="bp-scroll-frame-bar">
  <span>Editor GUI Pattern Editor ↔ CLI Pattern Grammar (1:1 Sync)</span>
  <span class="bp-scroll-frame-hint">Scroll · Click to zoom</span>
</div>
<div class="bp-scroll-viewport" markdown>
![BuildPali Pattern Editor window with block filters, color swatches, slots 1 to 6, and preset saving](../../assets/images/shot-editor-pattern-panel.png#only-dark)
![BuildPali Pattern Editor window with block filters, color swatches, slots 1 to 6, and preset saving](../../assets/images/shot-editor-pattern-panel-light.png#only-light)
</div>
<figcaption>Category, shape, and color filters, Keep/Hand/Hotbar/Biome/Clip helpers, reusable slots, and <code>$preset</code> packs stay synced with chat <code>$variables</code></figcaption>
</figure>

---

## 1. Basic Blocks, States, Tags & Variables

| Form | Example | Description |
|---|---|---|
| Single block | `stone`, `minecraft:deepslate_bricks` | Exact block ID (`minecraft:` optional) |
| Modded block | `create:cogwheel` | Any registered third-party mod block ID |
| Block state | `oak_stairs[facing=north,half=top]` | Block with explicit properties |
| Block tag | `#planks`, `#wool`, `#terracotta` | Uniform random pick across all blocks in the tag |
| Variable / GUI Preset | `$wall`, `$roof.2`, `$(wood)_stairs` | Expands `/bp custom arguments` variables and saved GUI pattern presets |

---

## 2. Mixing, Weights, Exact Ratios & Deterministic Seeds

| Syntax | Example | Behavior |
|---|---|---|
| Uniform mix (`,`) | `stone,andesite,cobblestone` | Equal probability per cell |
| Weighted mix | `weight(5,stone_bricks),weight(2,mossy_stone_bricks),cracked_stone_bricks` | Weighted probability ratios (5:2:1) |
| Exact cell counts | `exact(stone,weight(3,dirt))` | Exact 25% / 75% counts distributed randomly with zero variance (non-brush commands) |
| Partial state randomization | `anystate(oak_stairs[half=bottom])` | Fixes listed properties, randomizes remaining properties (`facing`, `shape`, etc.) |
| Deterministic seed (`seed=`) | `/bp edit set stone,andesite seed=42` | Hashes `(x, y, z, seed)` deterministically so thread order never changes the result |

!!! tip "Reproducing a Great Random Roll"
    When you omit `seed=`, BuildPali generates a fresh seed and prints `seed=<number>` at the end of the result message. Pass that exact `seed=` to reproduce the identical pattern anywhere.

---

## 3. Built-in Pattern Functions

| Function | Signature & Example | Behavior |
|---|---|---|
| `noise` | `noise(perlin,stone,andesite,cobblestone,size=8)` | 3D procedural noise (`perlin`, `simplex`, `ridged`, `voronoi`) clusters |
| `gradient` | `gradient(y,deepslate_bricks,stone_bricks,andesite,calcite,dither=blue)` | Axis gradient (`x`, `y`, `z`; `path` along the path in `generate path line`) with `dither=blue` (organic blue noise), `dither=bayer` (ordered), and `blend=0..1` |
| `height` | `height(-60..0,deepslate,1..64,stone,65..120,calcite)` | World Y-coordinate bands |
| `if` | `if(surface(),grass_block,stone)` | Conditional branch evaluated against any [Mask](MASKS_REFERENCE.md) |
| `keep` | `keep(#terracotta)` | Swaps block type while preserving existing block-state properties |
| `spaced` | `spaced(8,glowstone)` | Enforces minimum 3D Euclidean spacing between placements |
| `spaced2d` | `spaced2d(4,poppy,dandelion)` | Enforces minimum horizontal (X/Z) spacing—ideal for flowers, lamps, and saplings |
| `surfacelayer` | `surfacelayer(2,grass_block)` | Applies only within `n` blocks below air-exposed surfaces |
| `biomesurface` | `biomesurface()` | Natural surface block for the local biome |
| `clipboard` | `clipboard()` | Tiles your active clipboard across 3D space |
| `existing` | `existing()` | Leaves the existing block unchanged (useful in `if` false branches) |
| `hand` / `offhand` | `hand()`, `offhand()` | Block held in main hand / off-hand |
| `pos1` | `pos1([facing=east])` | Copies the block (including block entity) at `pos1` with optional state overrides |

---

## 4. Signs, SNBT Block Entities, `pick()` & `linear()`

```bash
# Numbered signs (wrapping in exact() places each number once)
/bp edit set "exact(sign(oak_sign,'No. $i',i=1..20))"

# Two-level floor/room grid placed sequentially (inner variable r increments first)
/bp edit set "linear(sign(oak_sign,'Floor $f Room $r',f=1..4,r=1..5))"

# Filtered stepped combinations
/bp edit set "linear(sign(oak_sign,'$f-$r',f=1..4,r=1..$f,where=$r!=3))"

# Vanilla SNBT with per-cell random pick()
/bp edit set "nbt(chest,'{Lock:\"$k\"}',k=pick(red,blue,gold))"
```

- Escape single quotes inside `nbt(...)` by doubling them (`''`).
- `pick(1..9)` or `pick(a,b)` picks one random value per cell without multiplying the element list like a range (`i=1..9`).
- See [Expressions & Custom Functions Reference](EXPRESSIONS_REFERENCE.md) for reading rows from `config/buildpali/lists/<name>.txt` via `list(name)`.

---

## Related Docs

- [Mask Grammar Reference](MASKS_REFERENCE.md)
- [Expressions & Custom Functions Reference](EXPRESSIONS_REFERENCE.md)
- [Editing, Patterns & Masks Guide](../guides/EDIT_GUIDE.md)
