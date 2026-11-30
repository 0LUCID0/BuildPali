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
 * The structure tool: what the structure brush and the generate panel's typed vanilla structure did, in one. Pick a
 * structure the server has (vanilla and modded, by where it is found), then place one where you click or paint them
 * (the structure brush).
 */
public final class StructureToolView {

    static String choice = "minecraft:igloo";
    static boolean paint;

    static {
        RegistryIdStore.listen(kind -> {
            if ("structure".equals(kind)) BuildPaliPickerModal.refresh("structure", entries());
        });
    }

    private StructureToolView() {}

    public static String choice() {
        return choice;
    }

    public static boolean isActive(EditorState st) {
        return "structure_place".equals(st.activeTool) || ("left_brush".equals(st.activeTool) && "structure".equals(st.brushType));
    }

    public static void arm() {
        EditorState st = EditorState.get();
        st.deactivateActiveTool();
        if (paint) {
            st.brushType = "structure";
            st.structureId = choice;
            BrushPanelView.armBrushPaint(st);
        } else {
            st.structureId = choice;
            st.activateStructurePlaceTool(choice);
        }
        GhostPreviewRenderer.invalidateCache();
    }

    public static void pick(String id, Runnable onRebuild) {
        choice = id;
        BuildPaliPickerModal.remember("structure", id);
        arm();
        if (onRebuild != null) onRebuild.run();
    }

    /**
     * The structure's name: our translation (gui.structure.namespace.path; Minecraft has none for structures), else
     * its id made readable ("ancient city", a mod's with its namespace). The picker's tooltip and search keep the id.
     */
    public static Text label(String id) {
        Identifier ident = Identifier.tryParse(id);
        if (ident != null) {
            String key = "gui.structure." + ident.getNamespace() + "." + ident.getPath();
            if (net.minecraft.client.resource.language.I18n.hasTranslation(key)) return Text.translatable(key);
        }
        String name = (ident == null ? id : ident.getPath()).replace('_', ' ');
        return Text.literal(ident != null && !"minecraft".equals(ident.getNamespace()) ? name + " (" + ident.getNamespace() + ")" : name);
    }

    static String group(Identifier id) {
        if (!"minecraft".equals(id.getNamespace())) return "mod";
        String p = id.getPath();
        if (p.startsWith("village")) return "village";
        if (p.contains("fortress") || p.contains("bastion") || p.contains("nether")) return "nether";
        if (p.contains("end_city")) return "end";
        if (p.contains("ocean") || p.contains("shipwreck") || p.contains("monument") || p.contains("buried")) return "ocean";
        if (p.contains("ruined_portal") || p.contains("ruins")) return "ruin";
        return "land";
    }

    private static ItemStack item(String path) {
        var opt = Registries.ITEM.getOrEmpty(Identifier.ofVanilla(path));
        return opt.isPresent() && opt.get() != Items.AIR ? new ItemStack(opt.get()) : ItemStack.EMPTY;
    }

    /** The item that stands for a structure: its look (a bell for a village, obsidian for a ruined portal...). */
    static ItemStack icon(String id) {
        Identifier ident = Identifier.tryParse(id);
        if (ident == null || !"minecraft".equals(ident.getNamespace())) return new ItemStack(Items.STRUCTURE_BLOCK);
        String p = ident.getPath();
        String[][] looks = {
            { "village", "bell" }, { "ruined_portal", "crying_obsidian" }, { "shipwreck", "oak_boat" }, { "ocean_ruin", "prismarine_bricks" },
            { "desert_pyramid", "chiseled_sandstone" }, { "jungle_pyramid", "mossy_cobblestone" }, { "igloo", "snow_block" },
            { "swamp_hut", "cauldron" }, { "pillager_outpost", "crossbow" }, { "mansion", "dark_oak_planks" }, { "monument", "prismarine" },
            { "stronghold", "end_portal_frame" }, { "mineshaft", "rail" }, { "fortress", "nether_bricks" }, { "bastion", "gilded_blackstone" },
            { "end_city", "purpur_block" }, { "ancient_city", "sculk" }, { "trail_ruins", "suspicious_gravel" },
            { "trial_chambers", "trial_spawner" }, { "nether_fossil", "bone_block" }, { "buried_treasure", "chest" } };
        for (String[] l : looks) {
            if (p.contains(l[0])) {
                ItemStack s = item(l[1]);
                if (!s.isEmpty()) return s;
            }
        }
        return new ItemStack(Items.STRUCTURE_BLOCK);
    }

    static final String[] GROUPS = { "land", "village", "ruin", "ocean", "nether", "end", "mod" };

    static List<BuildPaliPickerModal.Entry> entries() {
        List<BuildPaliPickerModal.Entry> out = new ArrayList<>();
        for (String id : RegistryIdStore.get("structure")) {
            Identifier ident = Identifier.tryParse(id);
            if (ident == null) continue;
            out.add(new BuildPaliPickerModal.Entry(id, label(id), group(ident), icon(id)));
        }
        return out;
    }

    public static void openPicker(Runnable onRebuild) {
        if (!(MinecraftClient.getInstance().currentScreen instanceof BuildPaliOwoMainScreen scr)) return;
        if (!RegistryIdStore.has("structure")) RegistryIdStore.request("structure");
        List<BuildPaliPickerModal.Group> groups = new ArrayList<>();
        for (String g : GROUPS) groups.add(new BuildPaliPickerModal.Group(g, Text.translatable("gui.picker.structure.group." + g)));
        scr.modals().openPicker("structure", Text.translatable("gui.picker.structure.title"), groups, entries(), choice,
            id -> pick(id, onRebuild));
    }

    public static void buildOptions(FlowLayout content, Runnable onRebuild) {
        EditorState st = EditorState.get();
        if (!RegistryIdStore.has("structure")) RegistryIdStore.request("structure");
        FlowLayout row = Containers.ltrTextFlow(Sizing.fill(100), Sizing.content());
        row.gap(3);
        var open = Components.button(Text.literal(label(choice).getString() + " ▼"), b -> openPicker(onRebuild));
        size(open, Sizing.content(4), Sizing.fixed(18));
        tooltip(open, Text.translatable("gui.picker.structure.open_tip"));
        w(open).id("structure.picker_open");
        row.child(w(open));
        for (String id : BuildPaliPickerModal.recent("structure")) {
            if (id.equals(choice)) continue;
            var chip = Components.button(label(id), b -> pick(id, onRebuild));
            size(chip, Sizing.content(3), Sizing.fixed(18));
            row.child(w(chip));
        }
        content.child(row);

        content.child(infoLabel(Text.translatable("gui.feature.mode").getString()));
        FlowLayout modes = iconRow(3);
        modes.child(w(squareToggleBtn(GuiIconResources.SPAWN, 22, "structure.mode.place",
                Text.translatable("gui.feature.mode.place"), () -> !paint, b -> {
                    paint = false;
                    arm();
                    if (onRebuild != null) onRebuild.run();
                })));
        modes.child(w(squareToggleBtn(GuiIconResources.BRUSH, 22, "structure.mode.paint",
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
        } else {
            content.child(infoLabel(Text.translatable("gui.structure.place_hint").getString()));
        }
    }

    /** "gen structure <id> x y z": one structure, on the block clicked. */
    public static String placeCommand(String id, BlockPos at) {
        return "gen structure " + id.toLowerCase(Locale.ROOT) + " " + at.getX() + " " + at.getY() + " " + at.getZ();
    }
}
