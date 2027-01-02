# Clipboard Copy, Paste & Sharing Guide (`clipboard`)

`/bp clipboard` stores a per-player copied region in memory so you can rotate, flip, scale, preview with translucent ghost blocks, paste anywhere, or transfer directly to another player on the same server.

<figure class="bp-shot" markdown>
![Original pavilion inside selection gizmo alongside its 90-degree rotated pasted copy](../../assets/images/shot-clipboard-paste.png)
<figcaption>In-game result — original pavilion (front lantern) copied with <code>/bp clipboard copy</code>, rotated with <code>rotate 90</code>, and pasted cleanly beside it via <code>paste -a</code></figcaption>
</figure>

---

## 1. How Clipboard Coordinates Work

- A paste keeps the build where it lay around you: copy from three blocks in front of a house and it is pasted three blocks in front of where you stand now. Rotating or flipping turns that point along, and `.nbt` and `.schem` files keep it.
- Pass `corner=true` to put the clipboard's lowest corner on the block you stand in, or `at=x,y,z` to put it at a coordinate.
- Pass `-o` (`origin=true`) to paste back at the exact world coordinates where the structure was originally copied.
- Copying a **sphere, cylinder, or lasso** selection captures only the blocks inside that shape—pasting leaves surrounding world blocks outside the shape untouched.
- Maximum copy volume obeys the server's `maxSelectionVolume` limit (default 10 million blocks).

---

## 2. Copy, Cut & Paste Reference

| Command | Flags & Options | Behavior |
|---|---|---|
| `/bp clipboard copy` | `-e` (`entities=true`), `mask=`, `lazy=true` | Copy active selection. `mask=oak_log` takes only the blocks it matches; pasting leaves the rest of the box as it is. `-e` captures armor stands, item frames, paintings, and displays (with poses, names, and gear). `lazy=true` defers reading source blocks until paste time |
| `/bp clipboard cut` | `-e` (`entities=true`), `mask=`, `fill=` | Copy and replace source blocks with air, or with the pattern in `fill=`. With `mask=` only the matching blocks are cut (fully undoable via `/bp history undo`). Without `-e`, entities remain in place |
| `/bp clipboard paste` | `-a` (`skipair=true`), `corner=true`, `at=x,y,z`, `-o` (`origin=true`), `-s` (`moveselection=true`) | Paste relative to where you stood when copying. `-a` skips air blocks; `corner=true` puts the lowest corner at your block; `-o` pastes at original origin; `-s` moves your selection box onto the pasted bounds |
| `/bp clipboard info` | — | Print clipboard dimensions, block count, and entity count |
| `/bp clipboard clear` | — | Free the active clipboard |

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
    - **Left Dock**: with an area selected, choose what goes with a copy or cut: entities (off, decor, all), only these blocks (a mask), and what a cut leaves behind (a pattern). While pasting, it has rotate, flip, random rotate and random flip (++ctrl+r++ / ++ctrl+f++ also work).
    - **Right Dock, Clipboard panel**: what you copied and what other players sent you. Click an entry to make it the clipboard; double-click it to start placing it right away.

---

## 3. Transforms, In-Place Modifiers & Player Sharing

```bash
# Rotate (-360..360°; axis x|y|z, default y; directional block states & displays rotate automatically)
/bp clipboard rotate 90
/bp clipboard rotate -90

# Flip along an axis or facing direction
/bp clipboard flip x

# Scale clipboard (0.25x..4x)
/bp clipboard scale 2

# Modify clipboard contents before pasting
/bp clipboard apply hollow 1
/bp clipboard apply center sea_lantern

# Switch between previous clipboard history entries
/bp history clipboard list
/bp history clipboard use 2

# Share your clipboard directly with another online player
/bp clipboard share Alex

# List what others sent you, then load the newest (it stays in the list)
/bp clipboard received
/bp clipboard received 1
```

---

## 4. Troubleshooting

??? warning "My clipboard vanished after a server restart"
    Clipboards are held in session memory per player. To keep builds permanently across restarts, save them with `/bp schematic save <name>`.

??? warning "Paintings or item frames dropped when I ran `/bp clipboard cut`"
    Add `-e` (`/bp clipboard cut -e`) so entities are captured and removed cleanly alongside the wall blocks behind them.

??? warning "Why did `/bp clipboard paste -b` fail?"
    Biome copying (`-b`) is not part of clipboard paste; unknown flags are rejected immediately rather than silently ignored. Use `/bp edit biome set` or `/bp near biome` to paint biomes.

---

## Related Guides

- [Schematics & History Guide](SCHEMATIC_AND_HISTORY_GUIDE.md) — Permanent `.nbt`/`.schem` saves and share codes
- [Brush & Tool Guide](BRUSH_GUIDE.md) — Stamp your clipboard rapidly with `/bp tool brush clipboard`
- [Region Selection & Physics Check Guide](SELECTION_GUIDE.md)
