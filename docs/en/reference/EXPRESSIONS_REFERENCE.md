# Expressions, Loops (`for=`) & Custom Functions Reference

BuildPali supports mathematical shape generation and deformation, live world queries (`is()`), one-line command loops (`for=`), external value lists (`list()`), and user-defined pattern/mask functions in `config/buildpali/functions.json`.

---

## 1. Math Expressions (`/bp edit generate` · `deform` · `system calculate`)

### Coordinates and operators

- `/bp edit generate <pattern> "<expr>"`: `x`, `y`, `z` are relative coordinates from the selection center; places blocks wherever the expression is non-zero.
- `/bp edit deform "<expr>"`: Normalized `-1..1` coordinates by default (`raw=true` uses world block coordinates; `origin=true` centers on the player).
- `/bp system calculate "<expr>"`: Evaluates a formula directly in chat.
- Operators: `+`, `-`, `*`, `/`, `%`, `**` (power), `<`, `<=`, `>`, `>=`, `==`, `!=`, `&&`, `||`, `!`.
- Trig functions (`sin`, `cos`, `tan`, inverse) use radians; convert degrees with `deg(30)` or mark radians with `rad(0.5)`. Approximate equality: `approx(a, b)`.

```bash
/bp edit generate stone "x**2 + y**2 + z**2 < 100"
/bp edit generate stone "y < tan(deg(30))*x"
/bp edit generate stone "abs(x) + abs(z) < 12"
/bp edit deform "y -= 0.25 * sin(x * 3.14159)"
/bp system calculate "approx(1, 0.999999999)"
```

### Noise and world queries

- **3D Noise (`0..1`)**: `simplex(x,y,z)`, `perlin(x,y,z)`, `ridged(x,y,z)`, `voronoi(x,y,z)`. The same coordinates give the same result. Divide coordinates by 12 for a pattern roughly 12 blocks across.
- **World Query `is('mask'[, dx, dy, dz])`**: Returns `1` if the block at offset `(dx, dy, dz)` matches `mask`, else `0` (available in `edit generate`, `mask set =...`, and GUI script brushes).

```bash
/bp edit generate stone "simplex(x/12,y/12,z/12) > 0.5"
/bp edit generate oak_leaves "is('air') && is('notair()',0,-1,0) && simplex(x/4,y/4,z/4) > 0.6"
```

---

Use `/bp mask set "=is('grass_block',0,-1,0) && is('air')"` to target empty cells above grass. Clear it with `/bp mask set none`. Neither `edit deform` nor `system calculate` accepts `is()`.

## 2. Command Loops (`for=`) & External File Lists (`list()`)

Append `for=(...)` to any `/bp` command to iterate up to **4,096** combinations as **one undo entry**. If any iteration has an invalid value, nothing is placed and the exact failing iteration is reported.

```bash
/bp generate sphere stone 3 at=$i*10,64,0 for=(i=1..5)
/bp edit set "sign(oak_sign,'Floor $f Room $r')" at=100+$r,63+$f,0 for=(f=1..4,r=1..$f)
/bp generate cylinder stone 1 8 at=$i*6,64,0 for=(i=1..9,where=$i!=5)

# Read rows from UTF-8 file config/buildpali/lists/names.txt (comma columns: $name[0], $name[1]; lines and columns count from 0)
/bp edit set "cycle(sign(oak_sign,'$name[0]','$name[1]',name=list(names)))"
/bp edit set "sign(oak_sign,'$name[0]')" at=100+$i,64,0 for=(i=0..49,name=list(names,$i))
```

---

## 3. Custom Pattern & Mask Functions (`config/buildpali/functions.json`)

Define reusable parameterized functions in `config/buildpali/functions.json` and activate them with `/bp system reload`:

### Function examples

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
  },
  {
    "name": "zone",
    "type": "mask",
    "parameters": [
      {"name": "center", "type": "position"},
      {"name": "radius", "type": "number", "fallback": "length(offset(3,4,0))"}
    ],
    "body": "within($center,$radius)"
  }
]
```

```bash
/bp system reload
/bp edit set paint_if(stone,dirt)
/bp edit set paint_if(stone,dirt,sand)
/bp edit set if(zone(position(10,64,20)),gold_block)
```

### Five types and built-in operations

| Type | Example | Use |
|---|---|---|
| `mask` | `stone\|dirt` | Filter or condition |
| `pattern` | `stone,dirt` | Placement or brush |
| `number` | `length(offset(3,4,0))` | Weight, radius or size |
| `position` | `position(10,64,20)` | Absolute integer coordinates |
| `offset` | `offset(0,1,0)` | Integer displacement |

Supported parameter & return types: `mask`, `pattern`, `number`, `position` (`position(x,y,z)`), and `offset` (`offset(dx,dy,dz)`), with built-in vector helpers `translate`, `difference`, `distance`, `length`, `within`, and `x()`/`y()`/`z()`.

---

## Related Docs

- [Pattern Grammar Reference](PATTERNS_REFERENCE.md)
- [Mask Grammar Reference](MASKS_REFERENCE.md)
- [Automation, World, Navigation & System Guide](../guides/AUTOMATION_AND_WORLD_GUIDE.md)
