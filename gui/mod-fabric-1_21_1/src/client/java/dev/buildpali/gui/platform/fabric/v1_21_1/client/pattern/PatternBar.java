package dev.buildpali.gui.platform.fabric.v1_21_1.client.pattern;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.render.BlockColorHelper;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle;
import io.wispforest.owo.ui.base.BaseComponent;
import io.wispforest.owo.ui.core.OwoUIDrawContext;
import io.wispforest.owo.ui.core.Sizing;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Supplier;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.block.Blocks;
import net.minecraft.client.gui.tooltip.TooltipComponent;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.Registries;
import net.minecraft.util.Identifier;

/**
 * A pattern as one bar that is 100%: each block a segment as wide as its share, in its colour, with its share written
 * in it when it fits ("60%" or, counting in whole numbers, "3"). Editable (the pattern modal): a click picks a segment,
 * dragging the line between two segments moves share from one to the other (whole units, or 1% - Shift 0.1%); a
 * locked segment keeps its share. Read-only (a tool's material): a click opens the pattern modal.
 */
public final class PatternBar extends BaseComponent {

    /** Within this many pixels of a line between segments, a press grabs the line. */
    private static final int GRAB = 3;

    private final BlockPatternModel model;
    private final Supplier<String> readOnlyPattern;
    private final Runnable onChange;
    private final Runnable onClick;

    /** The segment picked in the editable bar (an index into the model's entries), or -1. */
    public static int selected = -1;

    private int dragLeft = -1, dragRight = -1;
    private double dragCarry;
    private String cachedPattern;
    private final BlockPatternModel cached = new BlockPatternModel();

    private PatternBar(BlockPatternModel model, Supplier<String> readOnlyPattern, Runnable onChange, Runnable onClick, int height) {
        this.model = model;
        this.readOnlyPattern = readOnlyPattern;
        this.onChange = onChange;
        this.onClick = onClick;
        this.sizing(Sizing.fill(100), Sizing.fixed(height));
    }

    /** The modal's bar over {@code model}; {@code onChange} runs when a pick or a drag changed something. */
    public static PatternBar editable(BlockPatternModel model, int height, Runnable onChange) {
        return new PatternBar(model, null, onChange, null, height);
    }

    /** A tool's material: shows {@code pattern} as it is now; a click runs {@code onClick}. */
    public static PatternBar readOnly(Supplier<String> pattern, int height, Runnable onClick) {
        return new PatternBar(null, pattern, null, onClick, height);
    }

    private BlockPatternModel shown() {
        if (model != null) return model;
        String p = readOnlyPattern == null ? "stone" : readOnlyPattern.get();
        if (!p.equals(cachedPattern)) {
            cachedPattern = p;
            cached.clear();
            cached.loadFromPatternString(p);
        }
        return cached;
    }

    /** Each shown segment: its entry index and its left and right x (relative), in order; empty segments left out. */
    private List<int[]> segments() {
        BlockPatternModel m = shown();
        List<int[]> out = new ArrayList<>();
        double total = m.getTotalWeight();
        var entries = m.getEntries();
        if (total <= 0) return out;
        int inner = Math.max(1, width - 2);
        double acc = 0;
        int lastX = 1;
        int lastShown = -1;
        for (int i = 0; i < entries.size(); i++) if (entries.get(i).getWeight() > 0) lastShown = i;
        for (int i = 0; i < entries.size(); i++) {
            double w = entries.get(i).getWeight();
            if (w <= 0) continue;
            acc += w;
            int right = i == lastShown ? width - 1 : 1 + (int) Math.round(inner * acc / total);
            if (right > lastX) out.add(new int[]{ i, lastX, right });
            lastX = right;
        }
        return out;
    }

    private static final Map<String, ItemStack> STACKS = new HashMap<>();

    /** The block's item for its icon (water and lava: their buckets; no item: a barrier), cached. */
    private static ItemStack stackOf(String blockId) {
        return STACKS.computeIfAbsent(blockId, id -> {
            String bare = id.contains("[") ? id.substring(0, id.indexOf('[')) : id;
            var ident = Identifier.tryParse(bare.contains(":") ? bare : "minecraft:" + bare);
            if (ident == null) return new ItemStack(Items.BARRIER);
            var block = Registries.BLOCK.get(ident);
            if (block == Blocks.WATER) return new ItemStack(Items.WATER_BUCKET);
            if (block == Blocks.LAVA) return new ItemStack(Items.LAVA_BUCKET);
            var stack = new ItemStack(block.asItem());
            return stack.isEmpty() ? new ItemStack(Items.BARRIER) : stack;
        });
    }

    /** "60%" or "3" (whole numbers) or "33.3%": a share as the bar writes it. */
    public static String shareText(BlockPatternModel m, double weight) {
        if (BlockPatternModel.integerMode) return String.valueOf(Math.round(weight));
        double pct = m.getTotalWeight() > 0 ? weight / m.getTotalWeight() * 100 : 0;
        return Math.abs(pct - Math.round(pct)) < 0.05 ? Math.round(pct) + "%" : String.format(Locale.ROOT, "%.1f%%", pct);
    }

    @Override
    public void draw(OwoUIDrawContext ctx, int mouseX, int mouseY, float partialTicks, float delta) {
        var font = MinecraftClient.getInstance().textRenderer;
        BlockPatternModel m = shown();
        int wellBg = EditorStyle.get(EditorStyle.Token.WINDOW_BG);
        ctx.fill(x, y, x + width, y + height, wellBg);
        // the border first: the picked segment's outline goes over it
        int border = EditorStyle.get(EditorStyle.Token.BORDER);
        ctx.fill(x, y, x + width, y + 1, border);
        ctx.fill(x, y + height - 1, x + width, y + height, border);
        ctx.fill(x, y, x + 1, y + height, border);
        ctx.fill(x + width - 1, y, x + width, y + height, border);
        List<int[]> segs = segments();
        if (segs.isEmpty()) ctx.fill(x + 1, y + 1, x + width - 1, y + height - 1, EditorStyle.get(EditorStyle.Token.SECTION_BG));
        int hovered = -1;
        int divCol = EditorStyle.withAlpha(wellBg, 0xAA);
        int selCol = EditorStyle.get(EditorStyle.Token.ACCENT);
        for (int[] s : segs) {
            var e = m.getEntries().get(s[0]);
            int color = EditorStyle.withAlpha(BlockColorHelper.getColor(e.getBlockId()), 0xFF);
            ctx.fill(x + s[1], y + 1, x + s[2], y + height - 1, color);
            if (s[2] < width - 1) ctx.fill(x + s[2] - 1, y + 1, x + s[2], y + height - 1, divCol);
            if (mouseX >= x + s[1] && mouseX < x + s[2] && mouseY >= y && mouseY < y + height) hovered = s[0];
            // the block's icon, its share beside it, as much as the segment fits (icon first)
            int segW = s[2] - s[1];
            float scale = Math.min(1f, (height - 4) / 16f);
            int icon = Math.round(16 * scale);
            String label = (e.isLocked() ? "* " : "") + shareText(m, e.getWeight());
            int tw = font.getWidth(label);
            boolean showIcon = icon >= 8 && segW >= icon + 4;
            boolean showText = height >= 10 && segW >= (showIcon ? icon + 6 : 4) + tw;
            int used = (showIcon ? icon : 0) + (showIcon && showText ? 2 : 0) + (showText ? tw : 0);
            int left = x + s[1] + Math.max(2, (segW - used) / 2);
            if (showIcon) {
                ctx.getMatrices().push();
                ctx.getMatrices().translate(left, y + (height - icon) / 2f, 0);
                ctx.getMatrices().scale(scale, scale, 1f);
                ctx.drawItem(stackOf(e.getBlockId()), 0, 0);
                ctx.getMatrices().pop();
                left += icon + 2;
            }
            if (showText) {
                ctx.getMatrices().push();
                ctx.getMatrices().translate(0, 0, 200);   // over the items
                ctx.drawText(font, label, left, y + (height - 8) / 2, EditorStyle.contrastTextOn(color), false);
                ctx.getMatrices().pop();
            }
            if (model != null && s[0] == selected) {
                ctx.fill(x + s[1], y, x + s[2], y + 1, selCol);
                ctx.fill(x + s[1], y + height - 1, x + s[2], y + height, selCol);
                ctx.fill(x + s[1], y, x + s[1] + 1, y + height, selCol);
                ctx.fill(x + s[2] - 1, y, x + s[2], y + height, selCol);
            }
        }
        if (hovered >= 0) {
            var e = m.getEntries().get(hovered);
            tooltip(Text.literal(e.getBlockId() + "  " + shareText(m, e.getWeight())
                + (e.isLocked() ? "  [" + Text.translatable("gui.pattern.bar.locked").getString() + "]" : "")));
        } else if (model == null) {
            tooltip(Text.translatable("gui.pattern.bar.open_tip"));
        } else {
            tooltip((List<TooltipComponent>) null);
        }
    }

    @Override
    public boolean canFocus(FocusSource source) {
        return model != null && source == FocusSource.MOUSE_CLICK;
    }

    @Override
    public boolean onMouseDown(double mouseX, double mouseY, int button) {
        super.onMouseDown(mouseX, mouseY, button);
        if (button != 0) return false;
        if (model == null) {
            if (onClick != null) onClick.run();
            return true;
        }
        List<int[]> segs = segments();
        for (int k = 0; k + 1 < segs.size(); k++) {
            if (Math.abs(mouseX - segs.get(k)[2]) <= GRAB) {
                var l = model.getEntries().get(segs.get(k)[0]);
                var r = model.getEntries().get(segs.get(k + 1)[0]);
                if (l.isLocked() || r.isLocked()) return true;   // a locked share doesn't move
                dragLeft = segs.get(k)[0];
                dragRight = segs.get(k + 1)[0];
                dragCarry = 0;
                return true;
            }
        }
        for (int[] s : segs) {
            if (mouseX >= s[1] && mouseX < s[2]) {
                selected = s[0];
                if (onChange != null) onChange.run();
                return true;
            }
        }
        return true;
    }

    @Override
    public boolean onMouseDrag(double mouseX, double mouseY, double deltaX, double deltaY, int button) {
        super.onMouseDrag(mouseX, mouseY, deltaX, deltaY, button);
        if (dragLeft < 0) return false;
        double total = model.getTotalWeight();
        double step = BlockPatternModel.integerMode ? 1 : (Screen.hasShiftDown() ? 0.1 : 1.0) * total / 100.0;
        double min = BlockPatternModel.integerMode ? 1 : 0.1 * total / 100.0;
        dragCarry += deltaX * total / Math.max(1, width - 2);
        int n = (int) (dragCarry / step);
        if (n == 0) return true;
        var l = model.getEntries().get(dragLeft);
        var r = model.getEntries().get(dragRight);
        double move = n * step;
        if (l.getWeight() + move < min) move = min - l.getWeight();
        if (r.getWeight() - move < min) move = r.getWeight() - min;
        l.setWeight(round(l.getWeight() + move));
        r.setWeight(round(r.getWeight() - move));
        dragCarry -= n * step;
        model.notifyChanged();
        return true;
    }

    private static double round(double w) {
        return BlockPatternModel.integerMode ? Math.round(w) : Math.round(w * 10) / 10.0;
    }

    @Override
    public boolean onMouseUp(double mouseX, double mouseY, int button) {
        super.onMouseUp(mouseX, mouseY, button);
        if (dragLeft < 0) return false;
        dragLeft = dragRight = -1;
        if (onChange != null) onChange.run();
        return true;
    }

    /** The middle of the line after segment {@code k} (shown order), relative: for the harness. */
    public int[] linePoint(int k) {
        List<int[]> segs = segments();
        return k < segs.size() ? new int[]{ segs.get(k)[2], height / 2 } : null;
    }
}
