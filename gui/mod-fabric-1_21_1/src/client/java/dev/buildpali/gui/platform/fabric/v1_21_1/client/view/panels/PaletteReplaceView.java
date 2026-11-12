package dev.buildpali.gui.platform.fabric.v1_21_1.client.view.panels;

import dev.buildpali.core.logic.texture.FaceFeatures;
import dev.buildpali.core.logic.texture.NameAnalogy;
import dev.buildpali.core.logic.texture.TextureSimilarity;
import dev.buildpali.core.logic.texture.PaletteShift;
import dev.buildpali.gui.integration.GuiEditorPackets;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.render.BlockColorHelper;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.render.BlockFaceTable;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.render.BlockTextureColors;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliOwoMainScreen;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.GuiIconResources;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.GuiText;
import io.wispforest.owo.ui.component.Components;
import io.wispforest.owo.ui.container.Containers;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.Color;
import io.wispforest.owo.ui.core.Sizing;
import io.wispforest.owo.ui.core.VerticalAlignment;
import net.minecraft.block.Block;
import net.minecraft.registry.Registries;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.world.EmptyBlockView;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.w;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.view.BPViewBuilder.*;

/**
 * Palette replace: the selection's blocks counted (by the server, in the selection's shape), a row per kind with what it should
 * become, and one edit that changes them all at once (the server's palette replace, each block reading what was there
 * before, so a swap doesn't chain, states kept, and one undo takes it back). Write what one row becomes and press its ◎: the other rows get blocks moved the same way — as much darker,
 * warmer or rougher ({@link PaletteShift}) — among blocks of their own shape (cubes for cubes, stairs for stairs...).
 */
public final class PaletteReplaceView {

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
        /** How the suggestion was made: "name", "colour", or "" (written by hand or none). */
        public String how = "";

        Row(String id, int count) {
            this.id = id;
            this.count = count;
        }
    }

    public static final List<Row> ROWS = new ArrayList<>();
    private static String status = "";
    /** How many counts the server has sent back (the harness waits on it). */
    private static volatile int counted;
    private static Runnable rebuild;
    private static boolean listening;

    private PaletteReplaceView() {}

    public static void build(FlowLayout content, BuildPaliOwoMainScreen mainScreen, Runnable onRebuild) {
        rebuild = onRebuild;
        content.child(infoLabel(Text.translatable("gui.palette_replace.hint").getString()));
        content.child(dev.buildpali.gui.platform.fabric.v1_21_1.client.creative.CandidateFilter.chips(onRebuild));
        content.child(w(squareIconBtn(GuiIconResources.SEARCH, 22, "palette_replace.analyze",
                Text.translatable("gui.palette_replace.analyze"), b -> {
                    analyze();
                    if (onRebuild != null) onRebuild.run();
                })));
        if (!status.isEmpty()) content.child(infoLabel(status));
        for (Row r : ROWS) content.child(row(r, onRebuild));
        if (!ROWS.isEmpty()) {
            FlowLayout actions = iconRow(3);
            actions.child(w(squareSemanticBtn(GuiIconResources.CHECK, 22, "palette_replace.apply",
                    Text.translatable("gui.palette_replace.apply"),
                    0xFF1E3A2F, 0xFF2B5443, 0xFF34D399, b -> apply(EditorState.get()))));
            actions.child(w(squareIconBtn(GuiIconResources.CLEAR, 22, "palette_replace.clear",
                    Text.translatable("gui.palette_replace.clear"), b -> {
                        for (Row r : ROWS) r.target = "";
                        if (onRebuild != null) onRebuild.run();
                    })));
            content.child(actions);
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
        if (!r.how.isEmpty()) {
            var how = Components.label(Text.translatable("gui.palette_replace.by_" + r.how));
            how.color(Color.ofArgb(r.how.equals("name") ? 0xFF9FD89F : 0xFFB0B4BA));
            OwoCompat.tooltip(how, Text.translatable("gui.palette_replace.by_" + r.how + "_tip"));
            row.child(w(how));
        }
        var box = Components.textBox(Sizing.expand(), r.target);
        box.onChanged().subscribe(s -> {
            String t = s.trim();
            if (!t.equals(r.target)) r.how = "";
            r.target = t;
        });
        row.child(w(box));
        var anchor = Components.button(Text.empty(), b -> {
            suggest(r);
            if (onRebuild != null) onRebuild.run();
        });
        OwoCompat.size(anchor, Sizing.fixed(16), Sizing.fixed(16));
        GuiIconResources.styleThemedIconButton(anchor, GuiIconResources.PIN);
        OwoCompat.tooltip(anchor, Text.translatable("gui.palette_replace.anchor_tip"));
        row.child(w(anchor));
        return row;
    }

    private static String shortId(String id) {
        return id.startsWith("minecraft:") ? id.substring(10) : id;
    }

    /**
     * Asks the server to count the selection's blocks (all of them, in the selection's shape, loaded here or not); the
     * rows fill when the answer comes ({@link #counted()} goes up).
     */
    public static void analyze() {
        EditorState st = EditorState.get();
        if (st.selectionPos1 == null || st.selectionPos2 == null) {
            ROWS.clear();
            status = Text.translatable("gui.palette_replace.no_selection").getString();
            return;
        }
        if (!listening) {
            listening = true;
            dev.buildpali.gui.platform.fabric.v1_21_1.client.state.RegistryIdStore.listen(kind -> {
                if ("palette_count".equals(kind)) received(dev.buildpali.gui.platform.fabric.v1_21_1.client.state.RegistryIdStore.get(kind));
            });
        }
        status = Text.translatable("gui.palette_replace.counting").getString();
        GuiEditorPackets.op("palette_count");
    }

    /** How many counts have come back from the server. */
    public static int counted() {
        return counted;
    }

    /** The server's count: "id count" lines, commonest first. */
    static void received(List<String> lines) {
        ROWS.clear();
        int total = 0, kinds = 0;
        for (String line : lines) {
            int sp = line.lastIndexOf(' ');
            if (sp <= 0) continue;
            int n;
            try {
                n = Integer.parseInt(line.substring(sp + 1));
            } catch (NumberFormatException e) {
                continue;
            }
            kinds++;
            total += n;
            if (ROWS.size() < MAX_ROWS) ROWS.add(new Row(line.substring(0, sp), n));
        }
        status = GuiText.tr("gui.palette_replace.analyzed", kinds, total).getString();
        counted++;
        if (rebuild != null) rebuild.run();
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
        if (top(from) == null || top(to) == null) return;
        Map<String, List<Block>> pools = new HashMap<>();
        int filled = 0;
        for (Row r : ROWS) {
            if (r == anchor) continue;
            Block src = block(r.id);
            if (src == null) continue;
            Suggestion s = suggestFor(src, from, to, pools);
            if (s == null) continue;
            r.target = s.block == src ? "" : Registries.BLOCK.getId(s.block).toString();
            r.how = r.target.isEmpty() ? "" : s.byName ? "name" : "color";
            if (!r.target.isEmpty()) filled++;
        }
        status = GuiText.tr("gui.palette_replace.suggested", filled).getString();
    }

    /** A suggested block and whether it came from the name analogy (else from colour and surface). */
    public record Suggestion(Block block, boolean byName) {}

    /**
     * What {@code src} becomes when {@code from} becomes {@code to}, or null. First by name ({@link NameAnalogy}): the
     * anchor's changed words swapped in src's name, taken when that block exists, is of src's shape family, isn't left
     * out by the candidate flags and src's name family keeps one design ({@link NameAnalogy#trusted}: each glazed
     * terracotta has its own; a face too open to judge, a fence post's top, leaves it to the name); otherwise by colour and surface ({@link PaletteShift}) among src's shape family.
     * {@code pools} caches the families' candidates between calls.
     */
    public static Suggestion suggestFor(Block src, Block from, Block to, Map<String, List<Block>> pools) {
        FaceFeatures fa = top(from), ft = top(to), fs = top(src);
        if (fa == null || ft == null || fs == null) return null;
        String family = family(src);
        if (family == null) return null;
        Block analog = analog(src, from, to);
        if (analog != null && family.equals(family(analog))
            && !dev.buildpali.gui.platform.fabric.v1_21_1.client.creative.CandidateFilter.excluded(analog,
                dev.buildpali.gui.platform.fabric.v1_21_1.client.creative.CandidateFilter.EXCLUDED)) {
            if (top(analog) != null && NameAnalogy.trusted(familyDesign(src, from, to, fs), fs.aOpen)) return new Suggestion(analog, true);
        }
        List<Block> pool = pools.computeIfAbsent(family, PaletteReplaceView::pool);
        List<FaceFeatures> faces = new ArrayList<>(pool.size());
        for (Block c : pool) faces.add(top(c));
        int i = PaletteShift.pick(fs, fa, ft, faces);
        return i < 0 ? null : new Suggestion(pool.get(i), false);
    }

    /**
     * How alike src's name family's designs are ({@link NameAnalogy#familyDesign}): src's name with the anchor's changed
     * words put as each word that fits the anchor's slot (the 16 colours for red to blue concrete), in src's namespace.
     */
    static double familyDesign(Block src, Block from, Block to, FaceFeatures fs) {
        Identifier a = Registries.BLOCK.getId(from), t = Registries.BLOCK.getId(to), s = Registries.BLOCK.getId(src);
        String[] change = NameAnalogy.change(a.getPath(), t.getPath());
        List<String> anchorNames = new ArrayList<>();
        for (Identifier id : Registries.BLOCK.getIds()) if (id.getNamespace().equals(a.getNamespace())) anchorNames.add(id.getPath());
        List<FaceFeatures> members = new ArrayList<>();
        for (String w : NameAnalogy.alternatives(a.getPath(), change, anchorNames)) {
            String name = NameAnalogy.apply(s.getPath(), new String[]{change[0], w});
            Block m = name == null ? null : block(s.getNamespace() + ":" + name);
            if (m != null && m != src) members.add(top(m));
        }
        return NameAnalogy.familyDesign(fs, members);
    }

    /**
     * The block named as src with the anchor's changed words swapped, in src's namespace (red to blue concrete carries to
     * another mod's red_concrete_tiles), or null; the anchor and its target share a namespace.
     */
    static Block analog(Block src, Block from, Block to) {
        Identifier a = Registries.BLOCK.getId(from), t = Registries.BLOCK.getId(to), s = Registries.BLOCK.getId(src);
        if (!a.getNamespace().equals(t.getNamespace())) return null;
        String name = NameAnalogy.apply(s.getPath(), NameAnalogy.change(a.getPath(), t.getPath()));
        Block b = name == null ? null : block(s.getNamespace() + ":" + name);
        return b == src ? null : b;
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
