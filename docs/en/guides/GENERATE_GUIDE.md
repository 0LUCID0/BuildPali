# Generation Guide (`generate`)

`/bp generate` creates 3D primitives, multi-level and circular mazes, spline curves and loft surfaces, dithered image/map art, heightmaps, trees, vanilla features/structures, 3D block text, and procedural terrain at any anchor point (`at=`).

<figure class="bp-shot" markdown>
![Circular maze, quartz torus, sandstone pyramid, copper cone, and hollow glass dome](../../assets/images/shot-generate-shapes.png)
<figcaption>In-game result — circular stone-brick maze with red-carpet solution path, standing quartz torus, sandstone pyramid, copper cone, and hollow glass dome</figcaption>
</figure>

---

## 1. 3D Primitives (9 Shapes + Noise Blob)

Every shape accepts full patterns (`weight(3,stone),andesite`), `$variables`, and shared modifiers:

- **`-h` / `hollow=true`**: Hollow shell
- **`at=x,y,z` / `at=aim` / `at=pos1` / `at=pos2`**: Center anchor
- **`dir=<direction>`**: Orientation (`up`, `down`, `north`, `south`, `east`, `west`, `me`)
- **`scale=<factor>`**: Uniform (`scale=2`) or per-axis (`scale=1,2,1`, 0.1–8)
- **`seed=<int>`**: Deterministic pattern seed
- **`object=true`**: Create a non-destructive shape object (see Section 2)

| Shape | Command | Example |
|---|---|---|
| Sphere | `/bp generate sphere <pattern> <radius>` | `/bp generate sphere glass 12 -h` |
| Cylinder | `/bp generate cylinder <pattern> <radius> <height>` | `/bp generate cylinder oak_log 3 16 dir=east` |
| Cone | `/bp generate cone <pattern> <radius> <height>` | `/bp generate cone stone_bricks 8 14 -h` |
| Pyramid | `/bp generate pyramid <pattern> <size> [height=<h>]` | `/bp generate pyramid sandstone 21 height=8` |
| Torus | `/bp generate torus <pattern> <major> <minor>` | `/bp generate torus quartz_block 16 3 dir=north` |
| Dome | `/bp generate dome <pattern> <radius>` | `/bp generate dome glass 10 -h` |
| Circle | `/bp generate circle <pattern> <radius> [axis]` | `/bp generate circle stone 10 -h` |
| Ellipsoid | `/bp generate ellipsoid <pattern> <rx> <ry> <rz>` | `/bp generate ellipsoid calcite 12 6 8 -h` |
| Cuboid | `/bp generate cuboid <pattern> <w> <h> <d>` | `/bp generate cuboid oak_planks 10 8 12 -h` |
| Blob | `/bp generate blob <pattern> <radius> [freq] [amp]` | `/bp generate blob stone,andesite 8 0.25 0.4` |

---

## 2. Non-Destructive Shape Objects (`object=true`)

Append `object=true` to curved shapes (sphere, cylinder, cone, torus, dome, ellipsoid, circle) to keep the mathematical shape editable as an object:

```bash
/bp generate cylinder stone_bricks 4 14 object=true  # (1)!
/bp object rotate 25 x
/bp object scale 1.2 1 1.2
```

1. Instead of resampling voxel blocks repeatedly, rotating or scaling re-evaluates the clean geometry with zero cumulative distortion. Lock the final blocks with `/bp object bake`.

---

## 3. Mazes (`generate maze` · `edit maze`)

=== "Commands (/bp)"

    ```bash
    # Circular maze with north/south entrances, gold goal, and red-carpet solution path
    /bp generate maze stone_bricks,mossy_stone_bricks 25 25 3 1 shape=circle entrances=n,s goal=gold_block path=red_carpet seed=42

    # Semicircle maze facing east
    /bp generate maze stone 25 25 3 1 shape=half dir=east at=100,64,100

    # 3-level maze inside a selection with ladders and per-floor wall materials
    /bp edit maze stone_bricks 2 1 levels=3 difficulty=hard climb=ladder goal=gold_block path=red_carpet entrances=s,top:n materials=stone_bricks/mossy_stone_bricks/cracked_stone_bricks
    ```

=== "Editor GUI"

    - Select the **Maze** tool in the Left Dock for a live, server-matched 3D ghost preview.
    - Configure shape (`rect`, `circle`, `half`, `quarter`), floors, algorithm (`dfs`, `prim`, `kruskal`, `grow`, `division`, `eller`, `bsp`), entrances, loops, goal, solution path, and seed before clicking to place.

---

## 4. Paths, Curves & Loft Surfaces (`generate path`)

```bash
/bp generate path point
/bp generate path point 100 70 200
/bp generate path list
/bp generate path line stone_bricks 0.5 2
/bp generate path surface loft oak_planks 1
/bp generate path clear
```

---

## 5. Image Art, Map Art & Heightmaps

Place PNG, JPG, BMP, or GIF files inside `buildpali/heightmaps/` (file extensions may be omitted):

```bash
# Vertical mural with error-diffusion dithering
/bp generate image sunset 128 wall=true dither=diffuse

# Custom block palette
/bp generate image portrait 64 palette=#wool,#planks dither=bayer

# 128x128 staircase-shaded map art
/bp generate image sunset 128 map=steps dither=diffuse at=-64,70,-64

# Heightmap terrain (fits selection floor if selected, or image dimensions at anchor)
/bp generate heightmap mountain.png stone,andesite 100
```

---

## 6. Trees, Vanilla Features, Structures, Text & Terrain

```bash
/bp generate tree cherry at=aim seed=42
/bp generate feature minecraft:fancy_oak at=aim
/bp generate structure minecraft:village_plains at=aim
/bp generate text gold_block "BUILDPALI"
/bp generate terrain perlin 48 12345    # Requires Terrain module (perlin|simplex|flat)
```

---

## Related Guides

- [Object & Entity Guide](OBJECT_AND_ENTITY_GUIDE.md)
- [Edit & Mask Guide](EDIT_GUIDE.md)
- [Brush & Tool Guide](BRUSH_GUIDE.md)
