package dev.buildpali.gui.platform.fabric.v1_21_1.client.view.panels;

import dev.buildpali.core.logic.texture.FaceFeatures;
import dev.buildpali.core.logic.texture.PaletteShift;
import dev.buildpali.gui.integration.GuiEditorPackets;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.render.BlockColorHelper;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.render.BlockFaceTable;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.render.BlockTextureColors;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliOwoMainScreen;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.GuiText;
import io.wispforest.owo.ui.component.Components;
import io.wispforest.owo.ui.container.Containers;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.Color;
import io.wispforest.owo.ui.core.Sizing;
import io.wispforest.owo.ui.core.VerticalAlignment;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.registry.Registries;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.world.BlockView;
import net.minecraft.world.EmptyBlockView;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.w;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.view.BPViewBuilder.*;

/**
 * Palette replace: the selection's blocks counted (from the world the client sees), a row per kind with what it should
 * become, and one edit that changes them all at once (the server's palette replace, each block reading what was there
 * before, so a swap doesn't chain, states kept, and one undo takes it back). Write what one row becomes and press its ◎: the other rows get blocks moved the same way — as much darker,
 * warmer or rougher ({@link PaletteShift}) — among blocks of their own shape (cubes for cubes, stairs for stairs...).
 */
public final class PaletteReplaceView {

    /** A selection bigger than this isn't counted. */
    static final long MAX_VOLUME = 4_000_000L;
    /** Rows shown at most (the commonest kinds). */
    static final int MAX_ROWS = 48;
    /** The shape families a suggestion stays within: a stair becomes a stair. */
    private static final String[] FAMILIES = {"_stairs", "_slab", "_wall", "_fence_gate", "_fence", "_pressure_plate", "_button",
        "_trapdoor", "_door", "_carpet", "_pane"};

    /** One kind of block in the selection: its id, how many, what it becomes ("" keeps it). */
    public static final class Row {
        public final String id;
        public final int count;
        public String target = "";

        Row(String id, int count) {
            this.id = id;
            this.count = count;
        }
    }

    public static final List<Row> ROWS = new ArrayList<>();
    private static String status = "";

    private PaletteReplaceView() {}

    public static void build(FlowLayout content, BuildPaliOwoMainScreen mainScreen, Runnable onRebuild) {
        content.child(infoLabel(Text.translatable("gui.palette_replace.hint").getString()));
        content.child(dev.buildpali.gui.platform.fabric.v1_21_1.client.creative.CandidateFilter.chips(onRebuild));
        content.child(fullWidthBtn(Text.translatable("gui.palette_replace.analyze").getString(), b -> {
            analyze();
            if (onRebuild != null) onRebuild.run();
        }));
        if (!status.isEmpty()) content.child(infoLabel(status));
        for (Row r : ROWS) content.child(row(r, onRebuild));
        if (!ROWS.isEmpty()) {
            content.child(halfBtnRow(
                Text.translatable("gui.palette_replace.apply").getString(), b -> apply(EditorState.get()),
                Text.translatable("gui.palette_replace.clear").getString(), b -> {
                    for (Row r : ROWS) r.target = "";
                    if (onRebuild != null) onRebuild.run();
                }));
        }
    }

    private static FlowLayout row(Row r, Runnable onRebuild) {
        FlowLayout row = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(20));
        row.gap(3);
        row.verticalAlignment(VerticalAlignment.CENTER);
        FlowLayout swatch = Containers.horizontalFlow(Sizing.fixed(8), Sizing.fixed(14));
        swatch.surface((ctx, c) -> ctx.fill(c.x(), c.y(), c.x() + c.width(), c.y() + c.height(), BlockColorHelper.getColor(r.id)));
        row.child(swatch);
        var label = Components.label(Text.literal(shortId(r.id) + " ×" + r.count));
        label.color(Color.ofArgb(0xFFD0D4DA));
        label.horizontalSizing(Sizing.fill(40));
        row.child(w(label));
        var box = Components.textBox(Sizing.expand(), r.target);
        box.onChanged().subscribe(s -> r.target = s.trim());
        row.child(w(box));
        var anchor = Components.button(Text.literal("◎"), b -> {
            suggest(r);
            if (onRebuild != null) onRebuild.run();
        });
        OwoCompat.size(anchor, Sizing.fixed(16), Sizing.fixed(16));
        OwoCompat.tooltip(anchor, Text.translatable("gui.palette_replace.anchor_tip"));
        row.child(w(anchor));
        return row;
    }

    private static String shortId(String id) {
        return id.startsWith("minecraft:") ? id.substring(10) : id;
    }

    /** Counts the selection's blocks into the rows (air left out), commonest first. */
    public static void analyze() {
        EditorState st = EditorState.get();
        MinecraftClient mc = MinecraftClient.getInstance();
        ROWS.clear();
        if (st.selectionPos1 == null || st.selectionPos2 == null || mc.world == null) {
            status = Text.translatable("gui.palette_replace.no_selection").getString();
            return;
        }
        Map<String, Integer> counts = count(mc.world, st.selectionPos1, st.selectionPos2);
        if (counts == null) {
            status = GuiText.tr("gui.palette_replace.too_big", MAX_VOLUME).getString();
            return;
        }
        List<Map.Entry<String, Integer>> sorted = new ArrayList<>(counts.entrySet());
        sorted.sort((x, y) -> Integer.compare(y.getValue(), x.getValue()));
        int total = 0;
        for (Map.Entry<String, Integer> e : sorted) total += e.getValue();
        for (int i = 0; i < sorted.size() && i < MAX_ROWS; i++) ROWS.add(new Row(sorted.get(i).getKey(), sorted.get(i).getValue()));
        status = GuiText.tr("gui.palette_replace.analyzed", counts.size(), total).getString();
    }

    /** Block id → count in the box (air left out), or null when the box is too big. */
    public static Map<String, Integer> count(BlockView world, BlockPos a, BlockPos b) {
        int x0 = Math.min(a.getX(), b.getX()), x1 = Math.max(a.getX(), b.getX());
        int y0 = Math.min(a.getY(), b.getY()), y1 = Math.max(a.getY(), b.getY());
        int z0 = Math.min(a.getZ(), b.getZ()), z1 = Math.max(a.getZ(), b.getZ());
        if ((long) (x1 - x0 + 1) * (y1 - y0 + 1) * (z1 - z0 + 1) > MAX_VOLUME) return null;
        Map<Block, Integer> byBlock = new HashMap<>();
        BlockPos.Mutable p = new BlockPos.Mutable();
        for (int x = x0; x <= x1; x++) {
            for (int y = y0; y <= y1; y++) {
                for (int z = z0; z <= z1; z++) {
                    BlockState s = world.getBlockState(p.set(x, y, z));
                    if (s.isAir()) continue;
                    byBlock.merge(s.getBlock(), 1, Integer::sum);
                }
            }
        }
        Map<String, Integer> out = new LinkedHashMap<>();
        for (Map.Entry<Block, Integer> e : byBlock.entrySet()) out.put(Registries.BLOCK.getId(e.getKey()).toString(), e.getValue());
        return out;
    }

    /**
     * Fills the other rows from {@code anchor}: each becomes the block of its own shape that is to it as the anchor's
     * new block is to the anchor (left empty when that is itself, or nothing of its shape has a face to compare).
     */
    public static void suggest(Row anchor) {
        Block from = block(anchor.id), to = block(anchor.target);
        if (from == null || to == null) {
            status = Text.translatable("gui.palette_replace.anchor_needs_target").getString();
            return;
        }
        FaceFeatures fa = top(from), ft = top(to);
        if (fa == null || ft == null) return;
        Map<String, List<Block>> pools = new HashMap<>();
        int filled = 0;
        for (Row r : ROWS) {
            if (r == anchor) continue;
            Block src = block(r.id);
            FaceFeatures fs = src == null ? null : top(src);
            if (fs == null) continue;
            String family = family(src);
            if (family == null) continue;
            List<Block> pool = pools.computeIfAbsent(family, PaletteReplaceView::pool);
            List<FaceFeatures> faces = new ArrayList<>(pool.size());
            for (Block c : pool) faces.add(top(c));
            int i = PaletteShift.pick(fs, fa, ft, faces);
            if (i < 0) continue;
            Block pick = pool.get(i);
            r.target = pick == src ? "" : Registries.BLOCK.getId(pick).toString();
            if (!r.target.isEmpty()) filled++;
        }
        status = GuiText.tr("gui.palette_replace.suggested", filled).getString();
    }

    /** The shape family a block's suggestions stay in: a name ending ("_stairs"), "cube" for a full block, or null. */
    static String family(Block b) {
        String path = Registries.BLOCK.getId(b).getPath();
        for (String f : FAMILIES) if (path.endsWith(f)) return f;
        try {
            if (b.getDefaultState().isOpaqueFullCube(EmptyBlockView.INSTANCE, BlockPos.ORIGIN)) return "cube";
        } catch (RuntimeException e) {
            return null;
        }
        return null;
    }

    /** The candidates of a shape family, less what the candidate flags leave out. */
    private static List<Block> pool(String family) {
        List<Block> out = new ArrayList<>();
        var flags = dev.buildpali.gui.platform.fabric.v1_21_1.client.creative.CandidateFilter.EXCLUDED;
        Iterable<Block> all = family.equals("cube") ? BlockTextureColors.buildingBlocks() : Registries.BLOCK;
        for (Block b : all) {
            if (!family.equals("cube") && !family.equals(family(b))) continue;
            if (dev.buildpali.gui.platform.fabric.v1_21_1.client.creative.CandidateFilter.excluded(b, flags)) continue;
            out.add(b);
        }
        return out;
    }

    private static FaceFeatures top(Block b) {
        return BlockFaceTable.face(b.getDefaultState(), Direction.UP);
    }

    private static Block block(String id) {
        if (id == null || id.isBlank()) return null;
        String s = id.trim();
        Identifier key = Identifier.tryParse(s.contains(":") ? s : "minecraft:" + s);
        return key != null && Registries.BLOCK.containsId(key) ? Registries.BLOCK.get(key) : null;
    }

    /** "from>^to; ..." for the filled rows (^ keeps each block's state), or null when none changes anything. */
    public static String mapping(List<Row> rows) {
        StringBuilder sb = new StringBuilder();
        int n = 0;
        for (Row r : rows) {
            Block to = block(r.target);
            if (to == null) continue;
            String target = Registries.BLOCK.getId(to).toString();
            if (target.equals(r.id)) continue;
            if (n++ > 0) sb.append("; ");
            sb.append(shortId(r.id)).append(">^").append(shortId(target));
        }
        return n == 0 ? null : sb.toString();
    }

    /** Sends the replacement over the selection: one edit, one undo. */
    public static void apply(EditorState st) {
        String mapping = mapping(ROWS);
        if (mapping == null) {
            st.showToast(Text.translatable("gui.palette_replace.nothing").getString(), true);
            return;
        }
        if (mapping.length() > GuiEditorPackets.MAX_BLOCK) {
            st.showToast(Text.translatable("gui.palette_replace.too_many").getString(), true);
            return;
        }
        GuiEditorPackets.paletteReplace(mapping);
        int kinds = mapping.split(";").length;
        st.showToast(GuiText.tr("gui.palette_replace.done", kinds).getString(), false);
    }
}
