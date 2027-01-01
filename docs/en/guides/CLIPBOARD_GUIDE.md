# Clipboard Copy, Paste & Sharing Guide (`clipboard`)

`/bp clipboard` stores a copied selection per player so you can rotate, flip, scale, preview with ghost blocks, paste anywhere, or share directly with another player on the server.

---

## 1. Copy, Cut & Paste

=== "Commands (/bp)"

    ```bash
    # Copy selection (-e includes entities; lazy=true reads source at paste time)
    /bp clipboard copy
    /bp clipboard copy -e
    /bp clipboard copy lazy=true

    # Cut selection (replaces source with air; undoable via /bp history undo)
    /bp clipboard cut -e

    # Paste at current position
    /bp clipboard paste               # Paste including air
    /bp clipboard paste -a            # Skip air blocks
    /bp clipboard paste -o            # Paste at original copy coordinates
    /bp clipboard paste -s            # Move selection box to pasted area
    ```

=== "Editor GUI"

    - Press ++ctrl+c++ / ++ctrl+x++ / ++ctrl+v++ directly in the viewport.
    - When pasting, a **live ghost-block preview** shows the exact placement before you confirm.
    - Press ++ctrl+r++ to rotate or ++ctrl+f++ to flip, or browse previous clipboard entries in the Right Dock **Clipboard** panel.

!!! note "Entities & Non-Cuboid Shapes"
    Copying a sphere, cylinder, or lasso selection captures only the blocks inside that shape. Including `-e` (`entities=true`) captures armor stands, item frames, paintings, and displays—preserving poses, names, and gear across rotations, flips, schematic saves, and clipboard brush strokes.

---

## 2. Transforming & Modifying the Clipboard

```bash
# Rotate (-360 to 360 degrees; axis x|y|z, default y)
/bp clipboard rotate 90
/bp clipboard rotate 180 y

# Flip along an axis or facing direction
/bp clipboard flip x

# Scale clipboard (0.25x to 4x)
/bp clipboard scale 2

# Modify clipboard contents directly
/bp clipboard apply hollow 1
/bp clipboard apply center glowstone

# Inspect or clear
/bp clipboard info
/bp clipboard clear
```

---

## 3. Clipboard History & Player Sharing

Switch back to earlier copies or send your clipboard directly to a teammate:

```bash
# Switch between recent clipboard slots
/bp history clipboard list
/bp history clipboard use 2

# Share your clipboard with another online player
/bp clipboard share Alex

# Receive and load shared clipboards
/bp clipboard received 1
```

---

## Related Guides

- [Schematic & History Guide](SCHEMATIC_AND_HISTORY_GUIDE.md) — Save clipboards permanently to `.nbt`/`.schem` or share via code strings
- [Brush & Tool Guide](BRUSH_GUIDE.md) — Stamp your clipboard rapidly with `/bp tool brush clipboard`
- [Selection Guide](SELECTION_GUIDE.md)
