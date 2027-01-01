# Instant Radius Editing Guide (`near`)

`/bp near` applies cleanup, terrain sculpting, vegetation dressing, and quick block-state tweaks **around your position (or `at=aim` / `at=x,y,z`) without requiring a selection**.

<figure class="bp-shot" markdown>
![Rolling hills sculpted with near sculpt, layer, and dress](../../assets/images/shot-near-sculpt.png)
<figcaption>In-game result — sculpted rolling hills created without a selection using <code>near sculpt raise</code>, <code>smooth</code>, <code>near layer</code>, and <code>near dress decorations</code></figcaption>
</figure>

---

## 1. When to Use `near`

<figure class="bp-shot" markdown>
![Comparison of edit, near, and tool brush](../../assets/images/en/edit-near-brush.svg)
<figcaption>Selection-scoped edits belong in edit; one-shot radius edits belong in near; continuous click painting belongs in tool brush</figcaption>
</figure>

Every `/bp near` command is undoable with `/bp history undo`, and almost all accept `at=<x,y,z|aim>` and `mask=<mask>`.

---

## 2. Cleanup, Liquids & Removal

```bash
# Drain or restore flowing liquids to source blocks
/bp near drain 16
/bp near fix water 16
/bp near fix lava 16
/bp near fix liquid 16

# Extinguish fires (default radius 40)
/bp near extinguish 30

# Fill holes (recursive=true fills all the way down)
/bp near fill stone 12 6
/bp near fill water 16 recursive=true

# Replace or remove blocks around you
/bp near replace dirt grass_block 15
/bp near replace existing() stone 8 at=aim
/bp near remove block torch|lantern 20
/bp near remove above 12 20
/bp near remove below 12 20

# Remove mobs or specific entity types (-r includes armor stands)
/bp near remove mobs 32
/bp near remove entity item 40
```

---

## 3. One-Shot Sculpting (`/bp near sculpt`) & Terrain Ops

=== "Commands (/bp)"

    ```bash
    /bp near sculpt raise 16 9.0 cosine stone at=aim  # (1)!
    /bp near sculpt smooth 18 1.5 at=aim
    /bp near layer grass_block 22 mid=dirt base=stone at=aim  # (2)!
    /bp near dress decorations 22 at=aim
    ```

    1. `cosine` falloff smoothly blends sculpted hills into the surrounding ground.
    2. `mid=` and `base=` apply top soil, subsoil, and bedrock layers in a single pass.

=== "Editor GUI"

    - Open the **Sculpt** tool in the Left Dock and pick Raise, Lower, Smooth, Flatten, or Erode.
    - Use **Biome / Dress** in the Left Dock to paint biomes or dress terrain with flora and crops.

### 10 Sculpt Modes

Syntax: `/bp near sculpt <mode> [radius] [strength] [falloff] [pattern] [at=] [mask=]`

| Mode | Effect | Example |
|---|---|---|
| `raise` / `lower` | Raise or lower ground | `/bp near sculpt raise 8 5.0 cosine stone at=aim` |
| `smooth` / `flatten` | Smooth contours or flatten to target Y | `/bp near sculpt smooth 10 1.0 at=aim` |
| `carve` / `inflate` | Carve cavities or puff outward | `/bp near sculpt carve 6 3.0 at=aim` |
| `pinch` / `spike` | Pinch ridges inward or raise sharp peaks | `/bp near sculpt spike 8 4.0 at=aim` |
| `rock` / `slopepaint` | Rough rock formations or slope-based material painting | `/bp near sculpt rock 10 3.0 stone,andesite at=aim` |

### Direct Terrain Commands

```bash
/bp near raise 6 2
/bp near lower 6 2
/bp near flatten 8
/bp near erode 6
/bp near dilate 6
/bp near morph 6 3 1 3 1
/bp near pull 6
/bp near gravity 8
/bp near layer grass_block 10 mid=dirt base=stone at=aim
/bp near scatter moss_block 8 0.25 at=aim
/bp near splatter cobblestone 8 0.2 at=aim
```

---

## 4. Vegetation, Biomes & Instant Block Tweaks

```bash
# Terrain dressing (/bp near dress)
/bp near dress terrain 12
/bp near dress decorations 12
/bp near dress crops wheat 10
/bp near dress clear 15

# Flora, forests, pumpkins, and circular biome painting (radius 0–64)
/bp near flora 12 0.2
/bp near forest oak 16 0.08
/bp near pumpkins 12 0.05
/bp near biome cherry_grove 20 at=aim

# Tweak the aimed block's state or sign text directly
/bp near state facing
/bp near sign "Central Plaza" "North Gate"
```

---

## Related Guides

- [Edit & Mask Guide](EDIT_GUIDE.md)
- [Brush & Tool Guide](BRUSH_GUIDE.md)
- [Generate Guide](GENERATE_GUIDE.md)
