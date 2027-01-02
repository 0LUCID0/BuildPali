# Instant Radius Editing Guide (`near`)

`/bp near` runs cleanup, liquid fixes, one-shot terrain sculpting, vegetation dressing, biome painting, and direct block-state/sign tweaks **around your position (or `at=aim` / `at=x,y,z`) with no selection required**.

<figure class="bp-shot" markdown>
![Rolling hills sculpted with near sculpt, layer, and dress](../../assets/images/shot-near-sculpt.png)
<figcaption>In-game result — rolling hills shaped without a selection using <code>near sculpt raise</code>, <code>smooth</code>, <code>near layer</code>, and <code>near dress decorations</code></figcaption>
</figure>

---

## 1. Choosing Between `edit`, `near`, and `tool brush`

<figure class="bp-shot" markdown>
![Comparison of edit, near, and tool brush](../../assets/images/en/edit-near-brush.svg)
<figcaption>Exact region bounds → edit · Instant one-shot radius → near · Repeated click strokes → tool brush</figcaption>
</figure>

| Aspect | `edit` | `near` | `tool brush` |
|---|---|---|---|
| **Target** | Active selection (or `box=`) | Radius around you or `at=` | Aimed point per right-click |
| **Selection needed?** | Yes | **No** | No |
| **Best for** | Walls, bulk replace, auto-lighting, math gen | Draining floods, one-shot hills, quick cleanup, sign/state tweaks | Continuous mountain sculpting, cliff painting, symmetry |
| **Shared options** | `mask=` `box=` `seed=` `for=` | `at=` `mask=` `seed=` `for=` | `/bp tool size` `mask` `symmetry` |

Undo a `/bp near` edit with `/bp history undo`. Server radius limits and land protection apply. When removing mobs or entities, omitting the radius uses `maxSearchRadius`.

---

## 2. Cleanup, Liquids & Entity/Block Removal

### 2.1 Water, lava and fire

Use `/bp near fix lava 8` for lava or `/bp near fix liquid 8` for both water and lava.

| Command | Arguments & Options | Behavior |
|---|---|---|
| `/bp near drain` | `<radius> [at=] [mask=]` | Remove water & lava (including waterlogged states) |
| `/bp near fix water` / `lava` / `liquid` | `<radius> [at=] [mask=]` | Convert flowing liquids back into still source blocks |
| `/bp near extinguish` | `[radius] [at=] [mask=]` | Extinguish fires (default radius `40`) |

Choose one line to drain an area or still flowing liquids. The last puts out fires.

```text
/bp near drain 8
/bp near fix water 8
/bp near fix lava 8
/bp near fix liquid 8
/bp near extinguish 8
```

### 2.2 Fill, replace and remove blocks or entities

To clear below your feet, use `/bp near remove below 12 20`. Check the depth first.

| Command | Arguments & Options | Behavior |
|---|---|---|
| `/bp near fill` | `<pattern> <radius> [depth\|recursive=true]` | Fill depressions below feet (`recursive=true` fills to floor) |
| `/bp near replace` | `<fromMask> <toPattern> <radius> [at=] [mask=]` | Replace blocks within radius (`notair()` matches all non-air) |
| `/bp near remove block` | `<mask> <radius> [at=] [mask=]` | Remove matching blocks within radius |
| `/bp near remove above` / `below` | `<radius> [height] [at=] [mask=]` | Clear blocks above head or below feet (default height `256`) |
| `/bp near remove mobs` | `[radius] [-r] [at=]` | Remove hostile mobs (`-r` also removes armor stands) |
| `/bp near remove entity` | `<type> [radius] [at=]` | Remove specific entity types (`item`, `arrow`, `boat`, etc.) |

---

These are separate edits. Check the radius before removing blocks or entities.

```text
/bp near fill stone 12 6
/bp near fill water 16 recursive=true
/bp near replace dirt grass_block 15
/bp near replace notair() stone_bricks 8 at=aim
/bp near remove block torch|lantern 20
/bp near remove above 12 20
/bp near remove below 12 20
/bp near remove mobs 32
/bp near remove entity item 40
```

## 3. One-Shot Sculpting (`/bp near sculpt`) & Terrain Ops

Append `at=aim` to target the distant surface under your crosshair instead of standing inside the edit radius.

<div class="bp-symmetry bp-symmetry--panel" markdown>
<div class="bp-sym-col" markdown>
<span class="bp-sym-badge bp-sym-badge--cli">:material-console: CLI · Commands (/bp)</span>

```bash
# 1. Raise a smooth hill at your crosshair using cosine falloff
/bp near sculpt raise 16 9.0 cosine stone at=aim  # (1)!

# 2. Soften voxel steps across the ridge
/bp near sculpt smooth 18 1.5 at=aim

# 3. Drape grass/dirt/stone strata and dress the meadow
/bp near layer grass_block 22 mid=dirt base=stone at=aim  # (2)!
/bp near dress decorations 22 at=aim

# Matching continuous brush controls
/bp tool brush raise 8
/bp tool size 8
/bp tool mask !air
/bp tool symmetry x
```

1. Falloff options (`cosine`, `linear`, `gaussian`, `sharp`) shape how smoothly the raised mound blends into surrounding terrain.
2. `near layer` automatically assigns top, `mid=`, and `base=` materials by depth from the exposed surface.

| GUI Widget (`Sculpt · v More`) | Matching `/bp` Parameter |
|---|---|
| `Raise` (sculpt mode) | `/bp near sculpt raise` · `/bp tool brush raise` |
| `Radius` · `Iterations / Strength` | `<radius>` (`/bp tool size`) · `<strength>` |
| `Mask` · `v Symmetry` · `100% Material` | `mask=` (`/bp tool mask`) · `/bp tool symmetry` · `<pattern>` |
</div>
<div class="bp-sym-col" markdown>
<span class="bp-sym-badge bp-sym-badge--gui">:material-monitor-dashboard: GUI · Sculpt Tool (All Parameters)</span>

<div class="bp-panel-pair" markdown>
<div class="bp-panel-dock" markdown>
<div class="bp-panel-dock-bar"><span>Sculpt · v More</span><span>Scroll ↕</span></div>
<div class="bp-panel-scroll" markdown>
![Sculpt tool full-height scrollable parameter panel](../../assets/images/panel-sculpt-full.png#only-dark)
![Sculpt tool full-height scrollable parameter panel](../../assets/images/panel-sculpt-full-light.png#only-light)
</div>
</div>
<div markdown>
![BuildPali Editor Left Dock Sculpt (Raise) tool with blue brush ring](../../assets/images/shot-sculpt-tool.png#only-dark)
![BuildPali Editor Left Dock Sculpt (Raise) tool with blue brush ring](../../assets/images/shot-sculpt-tool-light.png#only-light)

Scroll the docked **Sculpt** panel to view radius, iterations/strength, mask, `Open Deform Studio`, symmetry, and material alongside the live blue 3D brush ring.
</div>
</div>
</div>
</div>

### 3.1 All 10 Sculpt Modes

Syntax: `/bp near sculpt <mode> [radius] [strength] [falloff] [pattern] [at=] [mask=]`

| Mode | Effect | Recommended Use |
|---|---|---|
| `raise` / `lower` | Lift or depress terrain height | Hills, plateaus, valleys, lake basins |
| `smooth` / `flatten` | Blend harsh steps or level to target Y | Natural slopes, building pads, roadbeds |
| `carve` / `inflate` | Hollow 3D caves or expand along normals | Cave mouths, arches, organic boulders |
| `pinch` / `spike` | Sharpen ridges or lift dramatic peaks | Mountain spines, craggy spires |
| `rock` / `slopepaint` | Rough rocky formations / paint by slope angle | Cliffs, natural stone outcrops |

### 3.2 Direct Terrain Commands

```bash
/bp near raise 8 3 at=aim
/bp near lower 8 3 at=aim
/bp near flatten 10                            # Default depth 8
/bp near erode 6 at=aim
/bp near fillgaps 6 at=aim
/bp near morph 6 3 1 3 1                       # Erode faces/iters then grow faces/iters
/bp near pull 6 at=aim
/bp near gravity 8
/bp near layer grass_block 12 mid=dirt base=stone at=aim
/bp near scatter moss_block 8 0.25 at=aim
/bp near scatter cobblestone 8 0.2 cells=all edge=8 at=aim   # Every cell, thinning toward the rim
```

---

## 4. Vegetation Dressing, Biomes

```bash
# Terrain dressing (/bp near dress)
/bp near dress terrain 12                      # Naturalize exposed ground surface
/bp near dress decorations 12                  # Flowers & grass on grass/dirt (tall for tall grass)
/bp near dress crops wheat 10                  # Plant crops on hydrated farmland (grown for mature)
/bp near dress clear 15                        # Clear plants, flowers, and crops

# Flora, forests, pumpkins & circular biome painting (radius 0 to the server brush limit, normally 64)
/bp near flora 12 0.2
/bp near forest oak 16 0.08
/bp near pumpkins 12 0.05
/bp near biome cherry_grove 20 at=aim

```

Use `/bp edit biome set cherry_grove` for the full selection.

## 5. Change a block state or sign

Aim at a block and cycle a property it has. For signs, give up to four lines. Quote lines containing spaces.

```bash
/bp near state waterlogged
/bp near state facing
/bp near state half
/bp near sign "Central Plaza" "North Gate" "Library 50m"
```

---

## 6. Build a lakeside hill

Aim at the bank. Raise and smooth the ground, add soil layers and flowers, then colour the biome and plant a cherry tree.

```text
/bp near sculpt raise 16 9.0 cosine stone at=aim
/bp near sculpt smooth 18 1.5 at=aim
/bp near layer grass_block 22 mid=dirt base=stone at=aim
/bp near dress decorations 22 at=aim
/bp near biome cherry_grove 24 at=aim
/bp generate tree cherry at=aim seed=7
```

## 7. Troubleshooting

??? warning "`at=aim` did nothing"
    Your crosshair is pointing at open sky beyond the raycast distance. Aim directly at a block or increase reach with `/bp tool range 512`.

??? warning "Water keeps flowing back after `/bp near drain`"
    Source blocks just outside your drain radius are refilling the pocket. Increase the radius by 2–4 blocks or wall off the feeder stream first.

??? warning "`/bp near dress crops` planted zero crops"
    Crops only plant onto **hydrated farmland (`farmland`)** following vanilla rules. Prepare farmland blocks first, then run `near dress crops`.

---

## Related Guides

- [Edit & Mask Guide](EDIT_GUIDE.md)
- [Brush & Tool Guide](BRUSH_GUIDE.md)
- [Generate Guide](GENERATE_GUIDE.md)
