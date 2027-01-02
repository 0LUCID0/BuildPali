# Copying, pasting and sharing builds

Copy a selection, adjust it and place it somewhere else.

## How it works

<figure class="bp-shot" markdown>
![Original pavilion inside selection gizmo alongside its 90-degree rotated pasted copy](../../assets/images/shot-clipboard-paste.png)
<figcaption>In-game result — original pavilion (front lantern) copied with <code>/bp clipboard copy</code>, rotated with <code>rotate 90</code>, and pasted cleanly beside it via <code>paste -a</code></figcaption>
</figure>

## Basic commands

### Copy

Set opposite corners with `/bp selection pos1` and `/bp selection pos2`. Choose one copy command below. Copy keeps the source intact. Air is included, but cells outside a shaped selection or excluded by `mask=` leave the destination alone. An empty match leaves your clipboard unchanged. The default `maxSelectionVolume` is 10 million blocks.

Use `-e` (`entities=true`) for entities with names, poses and equipment, or `entities=decor` for decorations such as frames and armour stands. Entities follow transforms and paste in one undo step. When tipping a build on X or Z, only displays tilt with it. Other entities move. Schematics and stamps retain entities. Dangerous file contents such as TNT require `buildpali.blockentity.privileged`.

Copy biomes with `-b` (`biomes=true`). This cannot be combined with `lazy=true`, which reads the source at paste time.

```text
/bp clipboard copy
/bp clipboard copy -e
/bp clipboard copy entities=decor
/bp clipboard copy mask=oak_log|oak_leaves
/bp clipboard copy -b
/bp clipboard copy lazy=true
/bp selection pos1
/bp selection pos2
/bp clipboard copy
```

### Cut

Cut replaces the source with air or the `fill=` pattern. Use `mask=` to cut only matching blocks. Entities stay behind without `-e` and unsupported frames can drop. Undo the cut with `/bp history undo`. The left dock mask and fill fields also apply to editor shortcuts.

```text
/bp clipboard cut
/bp clipboard cut -e
/bp clipboard cut mask=oak_log
/bp clipboard cut fill=grass_block
```

### Paste

Your position at copy time lines up with your current position. Stand three blocks from the door when copying to keep that offset. This anchor follows turns and flips and travels with shared copies and `.nbt` or `.schem` files. Files without it use the lowest north-west corner.

Use `corner=true` to put that corner at your feet or `at=x,y,z` for exact coordinates. Use `-o` (`origin=true`) for the original location. The editor places the preview where shown.

Skip air with `-a` (`skipair=true`). Move the selection with `-s` (`moveselection=true`) or mark the site without building with `selectonly=true`. Paste with `-b` to restore copied biomes across the entire box, even where `mask=` excludes blocks. Undo with `/bp history undo`. Paste does not accept `-n`.

Use `ground=true` to lower or raise the whole paste until its underside rests on the ground. Water and plants do not count as ground, and nothing is placed where there is none. Add `fillgap=true` to fill what stays open under it with the same block as the ground there.

Use `randomrotate=true` for a random quarter turn and `randomflip=true` for a random flip. The copy itself does not change. Write a seed such as `seed=42` to get the same result again.

```text
/bp clipboard paste
/bp clipboard paste corner=true
/bp clipboard paste -a
/bp clipboard paste -o
/bp clipboard paste -b mask=stone
/bp clipboard paste selectonly=true
/bp clipboard paste at=100,64,200
/bp clipboard paste -s
/bp clipboard paste ground=true fillgap=true
/bp clipboard paste randomrotate=true randomflip=true
```

## Transforms

### Rotate

Choose an angle from −360 to 360 degrees. Y is the default axis. Quarter turns rotate directional blocks such as stairs, logs and signs. To turn a building from east to south, copy, rotate 90 and paste.

```text
/bp clipboard rotate 90
/bp clipboard rotate 180
/bp clipboard rotate 270
/bp clipboard rotate -90
/bp clipboard rotate 90 x
/bp clipboard rotate 90 z
/bp clipboard copy
/bp clipboard rotate 90
/bp clipboard paste
```

### Flip

North or south mirrors along Z, east or west along X, up or down along Y. Omit the direction or use `me` to follow your view (vertical from 45° up or down). Stair directions and door hinges mirror too. Copy one half and flip east for the other.

```text
/bp clipboard flip north
/bp clipboard flip east
/bp clipboard flip up
/bp clipboard flip
/bp clipboard copy
/bp clipboard flip east
/bp clipboard paste
```

### Scale

Use a factor of 0.25 to 4. At 2 each block becomes a 2 × 2 × 2 cube. The result cannot exceed two million blocks.

```text
/bp clipboard scale 2
```

## Managing the clipboard

### Inspect the contents

Check the block count including air. An empty clipboard is reported.

```text
/bp clipboard info
```

### Clear the clipboard

This leaves your clipboard history intact.

```text
/bp clipboard clear
```

### Share with a player

Replace Builder with an online player. Incoming copies stay in a separate list until loaded. Number 1 is the newest and remains listed.

```text
/bp clipboard share Builder
/bp clipboard received
/bp clipboard received 1
```

### In the editor

=== "Commands (/bp)"

    ```bash
    # Copy with entities, rotate 90° around Y, and paste skipping air
    /bp clipboard copy -e
    /bp clipboard rotate 90
    /bp clipboard paste -a -s
    ```

=== "Editor GUI"

    - Press ++ctrl+c++ / ++ctrl+x++ / ++ctrl+v++ in the 3D viewport.
    - ++ctrl+v++ shows a **ghost-block preview** under the cursor. Click to place it, click again to place another, ++esc++ to stop.
    - **Left Dock**: with an area selected, choose what goes with a copy or cut: entities (off, decor, all), only these blocks (a mask), and what a cut leaves behind (a pattern). While pasting, it has rotate, flip, drop to ground (with "Fill the gap" once it is on), random rotate and random flip, and the preview shows how the next one will lie (++ctrl+r++ / ++ctrl+f++ also work).
    - **Right Dock, Clipboard panel**: what you copied and what other players sent you. Click an entry to make it the clipboard; double-click it to start placing it right away.

## Clipboard history

### Choose an entry

Copy, cut and each transform, including apply, add entries. The latest ten are kept per player. Count from 0 at the oldest. Copying after going back discards later entries. Try three copies, go back twice and load slot 1.

```text
/bp history clipboard list
/bp history undo clipboard
/bp history redo clipboard
/bp history clear clipboard
/bp clipboard copy
/bp clipboard copy
/bp clipboard copy
/bp history undo clipboard
/bp history undo clipboard
/bp history clipboard use 1
```

## Advanced tools

### Change the copy with apply

Hollow keeps an outer shell 1–10 blocks thick (default 1). Sealed cavities do not count as outside air. Center fills the middle block or pair on each axis, up to eight blocks.

```text
/bp clipboard apply hollow 1
/bp clipboard apply center stone
```

## Building examples

### Copy a building

Select a building with the wand. Move to the destination between copy and paste.

```text
/bp tool give selection
/bp clipboard copy
/bp clipboard paste
```

### Face four directions

Move to a fresh site before each paste. Turn another quarter turn each time.

```text
/bp clipboard copy
/bp clipboard paste
/bp clipboard rotate 90
/bp clipboard paste
/bp clipboard rotate 90
/bp clipboard paste
/bp clipboard rotate 90
/bp clipboard paste
```

### Mirror a palace

Copy the left half, flip east and move to the other side.

```text
/bp clipboard copy
/bp clipboard flip east
/bp clipboard paste
```

### Stack a tower

Copy one floor and move up by its height before each paste.

```text
/bp clipboard copy
/bp clipboard paste
/bp clipboard paste
/bp clipboard paste
```

## Use a schematic

Save the current copy, load it later and paste.

```text
/bp schematic save tower
/bp schematic load tower
/bp clipboard paste
```

## Tips

### Quick copy and paste

Skip air to preserve the surroundings.

```text
/bp clipboard copy
/bp clipboard paste -a
```

### Place a precise corner

Stand at the lowest north-west corner of the destination.

```text
/bp clipboard paste corner=true
```

### Combine rotations

Four quarter turns return to the original orientation. Use −90 for a single reverse turn.

```text
/bp clipboard rotate 90
/bp clipboard rotate 90
/bp clipboard rotate 90
/bp clipboard rotate 90
/bp clipboard rotate -90
```

### Check the size

Check the block count before placing.

```text
/bp clipboard info
```

## Cautions

Each player has a separate clipboard. Split large builds. Rotations accumulate, so two quarter turns make a half turn.

```text
/bp clipboard rotate 90
/bp clipboard rotate 90
```

## Troubleshooting

??? warning "My clipboard vanished after a server restart"
    Clipboards are held in session memory per player. To keep builds permanently across restarts, save them with `/bp schematic save <name>`.

??? warning "Paintings or item frames dropped when I ran `/bp clipboard cut`"
    Add `-e` (`/bp clipboard cut -e`) so entities are captured and removed cleanly alongside the wall blocks behind them.

??? warning "The biomes did not come along"
    Write `-b` (`biomes=true`) both when you copy and when you paste. `mask=` on the paste picks blocks only: the biomes go to the whole copied box.

For repeated stamps, copy first and use `/bp tool brush clipboard`.

## Checklist

- [ ] Both corners and contents checked with `/bp selection info`?
- [ ] Enough memory and space at the destination?
- [ ] Rotation, mirror and air handling (`-a`) checked?

## Save and load schematic files (`/bp schematic`)

Use your own name in place of tower. Save the clipboard or add `from=object` for an object. Load a saved build (`.nbt`, `.schem` or `.bpobj`) to refresh its preview. Inspect size and count with info. Use delete only to remove a saved file.

```text
/bp schematic save tower
/bp schematic load tower
/bp schematic info tower
/bp schematic list
/bp schematic delete tower
```

## Related guides

[Command guide](COMMAND_GUIDE.md) · [Schematics and history](SCHEMATIC_AND_HISTORY_GUIDE.md) · [Brushes](BRUSH_GUIDE.md)
