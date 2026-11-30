package dev.buildpali.gui.platform.fabric.v1_21_1.client.view.panels;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.render.GhostPreviewRenderer;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliOwoMainScreen;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliPickerModal;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.RegistryIdStore;
import io.wispforest.owo.ui.component.Components;
import io.wispforest.owo.ui.container.Containers;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.Sizing;
import net.minecraft.client.MinecraftClient;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.Registries;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.size;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.tooltip;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.w;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.view.BPViewBuilder.*;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.GuiIconResources;
import net.minecraft.util.math.BlockPos;

/**
 * The feature tool: one place for what used to be four - the generate panel's tree chips, the tree-planting tool,
 * the feature brush and the typed vanilla feature. Pick a feature in the picker (BuildPali's own trees, with their
 * preview, then every feature the server has, vanilla and modded, by kind), then how: place one where you click, or
 * paint them with a density (the feature brush). BuildPali's trees are planted with a click or a drag.
 */
public final class FeatureToolView {

    /** BuildPali's own trees ("tree:oak"): planted with their preview, a click or a drag. */
    static final String[] BP_TREES = { "oak", "birch", "spruce", "jungle", "acacia", "dark_oak", "cherry",
        "mangrove", "azalea", "big_oak", "mega_spruce", "mega_jungle" };
    static final String TREE_PREFIX = "tree:";

    /** The feature picked: "tree:oak" or a configured feature id. */
    static String choice = TREE_PREFIX + "oak";
    /** For a server feature: place one per click, or paint (the feature brush). */
    static boolean paint;

    static {
        // a list that arrives while the picker is open goes into it
        RegistryIdStore.listen(kind -> {
            if ("feature".equals(kind)) BuildPaliPickerModal.refresh("feature", entries());
        });
    }

    private FeatureToolView() {}

    public static String choice() {
        return choice;
    }

    static boolean isTree(String id) {
        return id != null && id.startsWith(TREE_PREFIX);
    }

    /** Whether the active tool is this one (a tree being planted, a feature placed or painted). */
    public static boolean isActive(EditorState st) {
        return "tree_plant".equals(st.activeTool) || "feature_place".equals(st.activeTool)
            || ("left_brush".equals(st.activeTool) && "feature".equals(st.brushType));
    }

    /** Arms the tool for the current choice and mode. */
    public static void arm() {
        EditorState st = EditorState.get();
        st.deactivateActiveTool();
        if (isTree(choice)) {
            st.activateTreePlantTool(choice.substring(TREE_PREFIX.length()));
        } else if (paint) {
            st.brushType = "feature";
            st.featureId = choice;
            if (st.brushAmount < 1 || st.brushAmount > 100) st.brushAmount = 20;
            BrushPanelView.armBrushPaint(st);
        } else {
            st.featureId = choice;
            st.activateFeaturePlaceTool(choice);
        }
        GhostPreviewRenderer.invalidateCache();
    }

    public static void pick(String id, Runnable onRebuild) {
        choice = id;
        BuildPaliPickerModal.remember("feature", id);
        arm();
        if (onRebuild != null) onRebuild.run();
    }

    public static Text label(String id) {
        if (isTree(id)) return Text.translatable("gui.feature.tree." + id.substring(TREE_PREFIX.length()));
        Identifier ident = Identifier.tryParse(id);
        String path = ident == null ? id : ident.getPath();
        String name = path.replace('_', ' ');
        return Text.literal(ident != null && !"minecraft".equals(ident.getNamespace()) ? name + " (" + ident.getNamespace() + ")" : name);
    }

    /** What kind of feature {@code path} is, by its name (the registry has no categories). */
    static String group(Identifier id) {
        if (!"minecraft".equals(id.getNamespace())) return "mod";
        String p = id.getPath();
        if (p.startsWith("ore_")) return "ore";
        if (p.contains("tree") || p.contains("oak") || p.contains("birch") || p.contains("spruce") || p.contains("pine")
            || p.contains("jungle") || p.contains("acacia") || p.contains("cherry") || p.contains("mangrove")
            || p.startsWith("huge_") || p.startsWith("mega_") || p.contains("azalea_tree") || p.contains("bamboo_vegetation")) return "tree";
        if (p.contains("flower") || p.startsWith("patch_") || p.contains("grass") || p.contains("fern") || p.contains("bamboo")
            || p.contains("kelp") || p.contains("seagrass") || p.contains("pickle") || p.contains("vine") || p.contains("cactus")
            || p.contains("sugar_cane") || p.contains("mushroom") || p.contains("moss") || p.contains("dripleaf")
            || p.contains("lily") || p.contains("berry") || p.contains("lichen") || p.contains("coral") || p.contains("roots")
            || p.contains("fungus") || p.contains("sprouts") || p.contains("forest_flowers")) return "plant";
        if (p.startsWith("disk_") || p.contains("lake") || p.contains("spring") || p.contains("ice") || p.contains("rock")
            || p.contains("basalt") || p.contains("delta") || p.contains("glowstone") || p.contains("geode") || p.contains("fossil")
            || p.contains("dripstone") || p.contains("monster_room") || p.contains("blackstone") || p.contains("magma")
            || p.contains("clay") || p.contains("sculk") || p.contains("amethyst")) return "terrain";
        return "other";
    }

    private static ItemStack item(String path) {
        var opt = Registries.ITEM.getOrEmpty(Identifier.ofVanilla(path));
        return opt.isPresent() && opt.get() != Items.AIR ? new ItemStack(opt.get()) : ItemStack.EMPTY;
    }

    private static ItemStack firstItem(String... paths) {
        for (String p : paths) {
            ItemStack s = item(p);
            if (!s.isEmpty()) return s;
        }
        return new ItemStack(Items.GRASS_BLOCK);
    }

    /** The item that stands for a feature in the picker: its own block when it has one, else one of its kind. */
    static ItemStack icon(String id) {
        if (isTree(id)) {
            String t = id.substring(TREE_PREFIX.length());
            return firstItem(t.replace("big_", "").replace("mega_", "") + "_sapling", "mangrove".equals(t) ? "mangrove_propagule" : t, "oak_sapling");
        }
        Identifier ident = Identifier.tryParse(id);
        if (ident == null) return new ItemStack(Items.GRASS_BLOCK);
        String p = ident.getPath();
        String g = group(ident);
        switch (g) {
            case "ore" -> {
                String m = p.substring(4).replace("_lower", "").replace("_upper", "").replace("_buried", "").replace("_small", "")
                    .replace("_large", "").replace("_middle", "");
                return firstItem(m + "_ore", "deepslate_" + m + "_ore", "nether_" + m + "_ore", "stone");
            }
            case "tree" -> {
                for (String sp : new String[]{ "dark_oak", "birch", "spruce", "jungle", "acacia", "cherry", "oak" })
                    if (p.contains(sp)) return firstItem(sp + "_sapling");
                if (p.contains("pine")) return firstItem("spruce_sapling");
                if (p.contains("mangrove")) return firstItem("mangrove_propagule");
                if (p.contains("azalea")) return firstItem("azalea");
                if (p.contains("red_mushroom")) return firstItem("red_mushroom_block");
                if (p.contains("brown_mushroom")) return firstItem("brown_mushroom_block");
                return firstItem("oak_sapling");
            }
            case "plant" -> {
                String bare = p.replace("patch_", "").replace("flower_", "");
                return firstItem(bare, bare + "s", "short_grass".contains(bare) ? "short_grass" : bare, "poppy");
            }
            case "terrain" -> {
                if (p.contains("lava")) return firstItem("lava_bucket");
                if (p.contains("water") || p.contains("spring")) return firstItem("water_bucket");
                if (p.contains("geode") || p.contains("amethyst")) return firstItem("amethyst_block");
                if (p.contains("fossil")) return firstItem("bone_block");
                if (p.contains("ice")) return firstItem("packed_ice");
                return firstItem(p.replace("disk_", ""), p.replace("_column", ""), "cobblestone");
            }
            case "mod" -> {
                return new ItemStack(Items.COMMAND_BLOCK);
            }
            default -> {
                return firstItem(p, "grass_block");
            }
        }
    }

    static final String[] GROUPS = { "bp_tree", "tree", "plant", "ore", "terrain", "other", "mod" };

    static List<BuildPaliPickerModal.Entry> entries() {
        List<BuildPaliPickerModal.Entry> out = new ArrayList<>();
        for (String t : BP_TREES) out.add(new BuildPaliPickerModal.Entry(TREE_PREFIX + t, label(TREE_PREFIX + t), "bp_tree", icon(TREE_PREFIX + t)));
        for (String id : RegistryIdStore.get("feature")) {
            Identifier ident = Identifier.tryParse(id);
            if (ident == null) continue;
            out.add(new BuildPaliPickerModal.Entry(id, label(id), group(ident), icon(id)));
        }
        return out;
    }

    public static void openPicker(Runnable onRebuild) {
        if (!(MinecraftClient.getInstance().currentScreen instanceof BuildPaliOwoMainScreen scr)) return;
        if (!RegistryIdStore.has("feature")) RegistryIdStore.request("feature");
        List<BuildPaliPickerModal.Group> groups = new ArrayList<>();
        for (String g : GROUPS) groups.add(new BuildPaliPickerModal.Group(g, Text.translatable("gui.picker.feature.group." + g)));
        scr.modals().openPicker("feature", Text.translatable("gui.picker.feature.title"), groups, entries(), choice,
            id -> pick(id, onRebuild));
    }

    /** The quick tools' part for the feature tool: the choice, how it's applied, and that mode's options. */
    public static void buildOptions(FlowLayout content, Runnable onRebuild) {
        EditorState st = EditorState.get();
        if (!RegistryIdStore.has("feature")) RegistryIdStore.request("feature");

        FlowLayout row = Containers.ltrTextFlow(Sizing.fill(100), Sizing.content());
        row.gap(3);
        var open = Components.button(Text.literal(label(choice).getString() + " ▼"), b -> openPicker(onRebuild));
        size(open, Sizing.content(4), Sizing.fixed(18));
        tooltip(open, Text.translatable("gui.picker.feature.open_tip"));
        w(open).id("feature.picker_open");
        row.child(w(open));
        for (String id : BuildPaliPickerModal.recent("feature")) {
            if (id.equals(choice)) continue;
            var chip = Components.button(label(id), b -> pick(id, onRebuild));
            size(chip, Sizing.content(3), Sizing.fixed(18));
            row.child(w(chip));
        }
        content.child(row);

        if (isTree(choice)) {
            content.child(infoLabel(Text.translatable("gui.feature.tree_hint").getString()));
            content.child(w(squareIconBtn(GuiIconResources.REFRESH, 22, "feature.reroll",
                    Text.translatable("gui.panel.biome.reroll"), b -> st.rerollTreeSalt())));
            return;
        }
        content.child(infoLabel(Text.translatable("gui.feature.mode").getString()));
        FlowLayout modes = iconRow(3);
        modes.child(w(squareToggleBtn(GuiIconResources.SPAWN, 22, "feature.mode.place",
                Text.translatable("gui.feature.mode.place"), () -> !paint, b -> {
                    paint = false;
                    arm();
                    if (onRebuild != null) onRebuild.run();
                })));
        modes.child(w(squareToggleBtn(GuiIconResources.BRUSH, 22, "feature.mode.paint",
                Text.translatable("gui.feature.mode.paint"), () -> paint, b -> {
                    paint = true;
                    arm();
                    if (onRebuild != null) onRebuild.run();
                })));
        content.child(modes);
        if (paint) {
            content.child(buildSliderRow(Text.translatable("gui.panel.brush.radius").getString(), 1, dev.buildpali.gui.platform.fabric.v1_21_1.client.state.ServerLimits.brushRadius(), Math.max(1, st.brushRadius), v -> {
                st.brushRadius = v;
                if ("left_brush".equals(st.activeTool)) BrushPanelView.reconfigureBrush(st);
            }));
            content.child(buildSliderRow(Text.translatable("gui.panel.brush.density").getString(), 1, 100, Math.clamp(st.brushAmount, 1, 100), v -> {
                st.brushAmount = v;
                if ("left_brush".equals(st.activeTool)) BrushPanelView.reconfigureBrush(st);
            }));
        } else {
            content.child(infoLabel(Text.translatable("gui.feature.place_hint").getString()));
        }
    }

    /** "gen feature <id> x y z": one feature, on the block clicked. */
    public static String placeCommand(String id, BlockPos at) {
        return "gen feature " + id.toLowerCase(Locale.ROOT) + " " + at.getX() + " " + at.getY() + " " + at.getZ();
    }
}
