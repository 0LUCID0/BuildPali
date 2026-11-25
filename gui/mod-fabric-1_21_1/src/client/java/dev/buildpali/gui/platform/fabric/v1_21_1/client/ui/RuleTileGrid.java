package dev.buildpali.gui.platform.fabric.v1_21_1.client.ui;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.GuiIconResources;
import io.wispforest.owo.ui.base.BaseComponent;
import io.wispforest.owo.ui.core.CursorStyle;
import io.wispforest.owo.ui.core.OwoUIDrawContext;
import io.wispforest.owo.ui.core.Sizing;
import net.minecraft.client.MinecraftClient;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * On/off settings as a grid of icon tiles, in groups, in place of a lever per row: a tile is lit with a yellow
 * underline when on and dimmed when off (as the time dial's switches), and a click flips it. Each group's name sits
 * under its tiles; hovering a tile puts its name and state on that line instead (no tooltip over the tiles).
 * Groups wrap onto new rows when the panel is narrow.
 */
public final class RuleTileGrid extends BaseComponent {

    /** A tile: its id (the harness finds it by it), icon, name in the lang file, where it stands (null: not known yet), and what a click sets. */
    public record Tile(String id, Identifier icon, String labelKey, Supplier<Boolean> on, Consumer<Boolean> set) {}

    /** Tiles under one name. */
    public record Group(String labelKey, List<Tile> tiles) {}

    private static final int TILE = 20, GAP = 3, GROUP_GAP = 8, LABEL_H = 10, ROW_GAP = 3;

    private final List<Group> groups;
    /** Laid out for this width: each tile's top-left, and each group's label (x, y, width, group). */
    private int laidFor = -1, contentH = TILE + LABEL_H;
    private final Map<String, int[]> at = new LinkedHashMap<>();
    private final Map<String, Tile> byId = new LinkedHashMap<>();
    private final List<int[]> labels = new ArrayList<>();

    public RuleTileGrid(List<Group> groups) {
        this.groups = List.copyOf(groups);
        for (Group g : groups) for (Tile t : g.tiles()) byId.put(t.id(), t);
        this.sizing(Sizing.fill(100), Sizing.content());
        this.cursorStyle(CursorStyle.HAND);
    }

    private void layout(int w) {
        if (w == laidFor) return;
        laidFor = w;
        at.clear();
        labels.clear();
        int x = 0, y = 0;
        for (int gi = 0; gi < groups.size(); gi++) {
            List<Tile> tiles = groups.get(gi).tiles();
            int gw = tiles.size() * TILE + (tiles.size() - 1) * GAP;
            if (x > 0 && x + Math.min(gw, w) > w) {   // the group starts a row of its own
                x = 0;
                y += TILE + LABEL_H + ROW_GAP;
            }
            int labelX = x, labelY = y;
            for (Tile t : tiles) {
                if (x > labelX && x + TILE > w) {     // wider than the panel: its tiles wrap too
                    labels.add(new int[]{labelX, labelY + TILE + 1, x - GAP - labelX, gi});
                    x = 0;
                    y += TILE + LABEL_H + ROW_GAP;
                    labelX = -1;                      // the name only once, under the first row
                    labelY = y;
                }
                at.put(t.id(), new int[]{x, y});
                x += TILE + GAP;
            }
            if (labelX >= 0) labels.add(new int[]{labelX, labelY + TILE + 1, x - GAP - labelX, gi});
            x += GROUP_GAP - GAP;
        }
        contentH = y + TILE + LABEL_H;
        // a name may run on past its tiles, into the gap up to the next group on its row (or the edge)
        for (int[] l : labels) {
            int limit = w - l[0];
            for (int[] o : labels) if (o != l && o[1] == l[1] && o[0] > l[0]) limit = Math.min(limit, o[0] - l[0] - 4);
            l[2] = Math.max(l[2], limit);
        }
    }

    @Override
    protected int determineVerticalContentSize(Sizing sizing) {
        layout(Math.max(TILE, this.width));
        return contentH;
    }

    /** The tile at a point relative to the component, or null. */
    private Tile tileAt(double mx, double my) {
        layout(Math.max(TILE, width));
        for (var e : at.entrySet()) {
            int[] p = e.getValue();
            if (mx >= p[0] && mx < p[0] + TILE && my >= p[1] && my < p[1] + TILE) return byId.get(e.getKey());
        }
        return null;
    }

    /** The middle of tile {@code id}, relative to the component (for the harness), or null. */
    public int[] tilePoint(String id) {
        layout(Math.max(TILE, width));
        int[] p = at.get(id);
        return p == null ? null : new int[]{p[0] + TILE / 2, p[1] + TILE / 2};
    }

    /** Where tile {@code id} stands, or null (not known yet, or no such tile). */
    public Boolean tileOn(String id) {
        Tile t = byId.get(id);
        return t == null ? null : t.on().get();
    }

    @Override
    public boolean onMouseDown(double mouseX, double mouseY, int button) {
        super.onMouseDown(mouseX, mouseY, button);
        if (button != 0) return false;
        Tile t = tileAt(mouseX, mouseY);
        if (t == null) return false;
        t.set().accept(!Boolean.TRUE.equals(t.on().get()));
        return true;
    }

    @Override
    public void draw(OwoUIDrawContext ctx, int mouseX, int mouseY, float partialTicks, float delta) {
        layout(width);
        var font = MinecraftClient.getInstance().textRenderer;
        Tile hovered = isInBoundingBox(mouseX, mouseY) ? tileAt(mouseX - x, mouseY - y) : null;
        int hoveredRowY = hovered == null ? -1 : at.get(hovered.id())[1];
        int accent = EditorStyle.get(EditorStyle.Token.ACCENT);
        int textCol = EditorStyle.get(EditorStyle.Token.TEXT);
        int muted = EditorStyle.get(EditorStyle.Token.TEXT_MUTED);
        int unknownTint = EditorStyle.withAlpha(muted, 0x88);
        for (Group g : groups) {
            for (Tile t : g.tiles()) {
                int[] p = at.get(t.id());
                int tx = x + p[0], ty = y + p[1];
                Boolean on = t.on().get();
                boolean over = t == hovered;
                boolean lit = Boolean.TRUE.equals(on);
                int tileBg = lit
                    ? EditorStyle.get(EditorStyle.Token.CHIP_ARMED)
                    : over
                        ? EditorStyle.get(EditorStyle.Token.BUTTON_HOVERED)
                        : EditorStyle.get(EditorStyle.Token.BUTTON);
                ctx.fill(tx, ty, tx + TILE, ty + TILE, tileBg);
                if (lit) ctx.fill(tx, ty + TILE - 1, tx + TILE, ty + TILE, accent);
                int tint = lit ? EditorStyle.contrastTextOn(tileBg) : on == null ? unknownTint : over ? textCol : muted;
                GuiIconResources.draw(ctx, t.icon(), tx + (TILE - 16) / 2, ty + (TILE - 16) / 2, tint);
            }
        }
        // the group names, except on the hovered tile's row: there, the tile's name and where it stands
        for (int[] l : labels) {
            if (l[1] - TILE - 1 == hoveredRowY) continue;
            String name = font.trimToWidth(Text.translatable(groups.get(l[3]).labelKey()).getString(), Math.max(0, l[2]));
            ctx.drawText(font, name, x + l[0], y + l[1], muted, false);
        }
        if (hovered != null) {
            Boolean on = hovered.on().get();
            String state = on == null ? "…" : Text.translatable(on ? "gui.panel.world.dial.on" : "gui.panel.world.dial.off").getString();
            String line = font.trimToWidth(Text.translatable(hovered.labelKey()).getString() + " · " + state, width);
            ctx.drawText(font, line, x, y + hoveredRowY + TILE + 1, textCol, false);
        }
    }
}
