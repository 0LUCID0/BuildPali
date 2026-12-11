package dev.buildpali.gui.platform.fabric.v1_21_1.client.tool;

import dev.buildpali.core.logic.texture.FaceFeatures;
import dev.buildpali.core.logic.texture.NameAnalogy;
import dev.buildpali.core.logic.texture.PaletteShift;
import dev.buildpali.gui.integration.GuiEditorPackets;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.creative.BlockCandidateFilter;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.render.BlockFaceTable;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.render.BlockTextureColors;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.RegistryIdStore;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.GuiText;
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

/**
 * Pure selection palette-counting, analogy/color-shift suggestion, and replacement execution logic.
 */
public final class PaletteReplaceLogic {

    public static final int MAX_ROWS = 48;
    private static final String[] FAMILIES = {"_stairs", "_slab", "_wall", "_fence_gate", "_fence", "_pressure_plate", "_button",
        "_trapdoor", "_door", "_carpet", "_pane"};

    /** One kind of block in the selection: its id, count, and target replacement. */
    public static final class Row {
        public final String id;
        public final int count;
        public String target = "";
        public String how = "";

        Row(String id, int count) {
            this.id = id;
            this.count = count;
        }
    }

    public record Suggestion(Block block, boolean byName) {}

    public static final List<Row> ROWS = new ArrayList<>();
    private static String status = "";
    private static volatile int counted;
    private static Runnable onUpdate;
    private static boolean listening;

    private PaletteReplaceLogic() {}

    public static String status() {
        return status;
    }

    public static void setOnUpdate(Runnable r) {
        onUpdate = r;
    }

    public static String shortId(String id) {
        return id.startsWith("minecraft:") ? id.substring(10) : id;
    }

    public static void analyze() {
        EditorState st = EditorState.get();
        if (st.selectionPos1 == null || st.selectionPos2 == null) {
            ROWS.clear();
            status = Text.translatable("gui.palette_replace.no_selection").getString();
            return;
        }
        if (!listening) {
            listening = true;
            RegistryIdStore.listen(kind -> {
                if ("palette_count".equals(kind)) received(RegistryIdStore.get(kind));
            });
        }
        status = Text.translatable("gui.palette_replace.counting").getString();
        GuiEditorPackets.op("palette_count");
    }

    public static int counted() {
        return counted;
    }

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
        if (onUpdate != null) onUpdate.run();
    }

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

    public static Suggestion suggestFor(Block src, Block from, Block to, Map<String, List<Block>> pools) {
        FaceFeatures fa = top(from), ft = top(to), fs = top(src);
        if (fa == null || ft == null || fs == null) return null;
        String family = family(src);
        if (family == null) return null;
        Block analog = analog(src, from, to);
        if (analog != null && family.equals(family(analog))
            && !BlockCandidateFilter.excluded(analog, BlockCandidateFilter.EXCLUDED)) {
            if (top(analog) != null && NameAnalogy.trusted(familyDesign(src, from, to, fs), fs.aOpen)) return new Suggestion(analog, true);
        }
        List<Block> pool = pools.computeIfAbsent(family, PaletteReplaceLogic::pool);
        List<FaceFeatures> faces = new ArrayList<>(pool.size());
        for (Block c : pool) faces.add(top(c));
        int i = PaletteShift.pick(fs, fa, ft, faces);
        return i < 0 ? null : new Suggestion(pool.get(i), false);
    }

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

    static Block analog(Block src, Block from, Block to) {
        Identifier a = Registries.BLOCK.getId(from), t = Registries.BLOCK.getId(to), s = Registries.BLOCK.getId(src);
        if (!a.getNamespace().equals(t.getNamespace())) return null;
        String name = NameAnalogy.apply(s.getPath(), NameAnalogy.change(a.getPath(), t.getPath()));
        Block b = name == null ? null : block(s.getNamespace() + ":" + name);
        return b == src ? null : b;
    }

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

    private static List<Block> pool(String family) {
        List<Block> out = new ArrayList<>();
        var flags = BlockCandidateFilter.EXCLUDED;
        Iterable<Block> all = family.equals("cube") ? BlockTextureColors.buildingBlocks() : Registries.BLOCK;
        for (Block b : all) {
            if (!family.equals("cube") && !family.equals(family(b))) continue;
            if (BlockCandidateFilter.excluded(b, flags)) continue;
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

    public static String mapping(List<Row> rows) {
        StringBuilder sb = new StringBuilder();
        int n = 0;
        for (Row r : rows) {
            Block to = block(r.target);
            if (to == null) continue;
            String target = Registries.BLOCK.getId(to).toString();
            if (target.equals(r.id)) continue;
            if (n++ > 0) sb.append("; ");
            sb.append(shortId(r.id)).append(">keep(").append(shortId(target)).append(')');   // keeps the states
        }
        return n == 0 ? null : sb.toString();
    }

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
