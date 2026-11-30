package dev.buildpali.gui.platform.fabric.v1_21_1.client.view.panels;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliOwoMainScreen;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliPickerModal;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.GuiIconResources;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle;
import io.wispforest.owo.ui.component.Components;
import io.wispforest.owo.ui.container.Containers;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.Sizing;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.resource.language.I18n;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.Registries;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.w;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.tooltip;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.size;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.view.BPViewBuilder.*;
import io.wispforest.owo.ui.base.BaseComponent;
import io.wispforest.owo.ui.core.Insets;
import io.wispforest.owo.ui.core.OwoUIDrawContext;
import net.minecraft.item.Item;

/**
 * The biome and clentaminator tools' options in the quick tools. The biome tool paints a biome (picked in the picker,
 * every biome the world has, by climate) where you click or drag; the clentaminator sprays terrain, decorations, crops
 * or clears. The scatter studio, which this panel also opened, is in the selection work (nature).
 */
public final class BiomePanelView {

    private BiomePanelView() {}

    /** What kind of place {@code id} is, by its name. */
    static String group(Identifier id) {
        if (!"minecraft".equals(id.getNamespace())) return "mod";
        String p = id.getPath();
        if (p.contains("nether") || p.contains("crimson") || p.contains("warped") || p.contains("basalt") || p.contains("soul_sand")) return "nether";
        if (p.contains("end") && !p.contains("frozen")) return "end";
        if (p.contains("cave") || p.contains("deep_dark")) return "cave";
        if (p.contains("ocean") || p.contains("river") || p.contains("beach") || p.contains("shore")) return "water";
        if (p.contains("snow") || p.contains("frozen") || p.contains("ice") || p.contains("peaks") || p.contains("grove") || p.contains("taiga")) return "cold";
        if (p.contains("desert") || p.contains("badlands") || p.contains("savanna") || p.contains("jungle") || p.contains("mangrove")) return "warm";
        return "temperate";
    }

    private static ItemStack item(String path) {
        var opt = Registries.ITEM.getOrEmpty(Identifier.ofVanilla(path));
        return opt.isPresent() && opt.get() != Items.AIR ? new ItemStack(opt.get()) : ItemStack.EMPTY;
    }

    /** The block that stands for a biome: its ground or its plant. */
    static ItemStack icon(String id) {
        Identifier ident = Identifier.tryParse(id);
        if (ident == null || !"minecraft".equals(ident.getNamespace())) return new ItemStack(Items.GRASS_BLOCK);
        String p = ident.getPath();
        String[][] looks = {
            { "mushroom", "mycelium" }, { "deep_dark", "sculk" }, { "lush", "moss_block" }, { "dripstone", "pointed_dripstone" },
            { "crimson", "crimson_nylium" }, { "warped", "warped_nylium" }, { "soul_sand", "soul_sand" }, { "basalt", "basalt" },
            { "nether", "netherrack" }, { "end", "end_stone" }, { "warm_ocean", "brain_coral_block" }, { "frozen", "ice" },
            { "ocean", "water_bucket" }, { "river", "water_bucket" }, { "beach", "sand" }, { "stony_shore", "stone" },
            { "desert", "sand" }, { "badlands", "terracotta" }, { "savanna", "acacia_sapling" }, { "bamboo", "bamboo" },
            { "jungle", "jungle_sapling" }, { "mangrove", "mangrove_propagule" }, { "swamp", "lily_pad" }, { "cherry", "cherry_sapling" },
            { "dark_forest", "dark_oak_sapling" }, { "birch", "birch_sapling" }, { "taiga", "spruce_sapling" }, { "snowy", "snow_block" },
            { "ice", "packed_ice" }, { "peaks", "snow_block" }, { "grove", "powder_snow_bucket" }, { "meadow", "poppy" },
            { "sunflower", "sunflower" }, { "flower", "allium" }, { "forest", "oak_sapling" }, { "windswept", "gravel" },
            { "plains", "grass_block" } };
        for (String[] l : looks) {
            if (p.contains(l[0])) {
                ItemStack st = item(l[1]);
                if (!st.isEmpty()) return st;
            }
        }
        return new ItemStack(Items.GRASS_BLOCK);
    }

    static final String[] GROUPS = { "temperate", "warm", "cold", "water", "cave", "nether", "end", "mod" };

    static List<BuildPaliPickerModal.Entry> entries() {
        List<BuildPaliPickerModal.Entry> out = new ArrayList<>();
        var mc = MinecraftClient.getInstance();
        if (mc.world == null) return out;
        var ids = mc.world.getRegistryManager().get(RegistryKeys.BIOME).getIds().stream().map(Identifier::toString).sorted().toList();
        for (String id : ids) {
            Identifier ident = Identifier.tryParse(id);
            if (ident == null) continue;
            out.add(new BuildPaliPickerModal.Entry(id, Text.literal(biomeName(id)), group(ident), icon(id)));
        }
        return out;
    }

    public static void openPicker(Runnable onRebuild) {
        if (!(MinecraftClient.getInstance().currentScreen instanceof BuildPaliOwoMainScreen scr)) return;
        List<BuildPaliPickerModal.Group> groups = new ArrayList<>();
        for (String g : GROUPS) groups.add(new BuildPaliPickerModal.Group(g, Text.translatable("gui.picker.biome.group." + g)));
        scr.modals().openPicker("biome", Text.translatable("gui.picker.biome.title"), groups, entries(), EditorState.get().biomeToolId,
            id -> pick(id, onRebuild));
    }

    /** {@code id} becomes the biome painted, armed. */
    public static void pick(String id, Runnable onRebuild) {
        EditorState st = EditorState.get();
        BuildPaliPickerModal.remember("biome", id);
        st.deactivateActiveTool();
        st.activateBiomeTool(id, false);
        if (onRebuild != null) onRebuild.run();
    }

    /** Shared 2-mode toggle between Biome Paint and Clentaminator inside World/Biome tool options. */
    public static void buildBiomeModeSwitcher(FlowLayout content, Runnable onRebuild) {
        EditorState st = EditorState.get();
        boolean clent = "clentaminator".equals(st.activeTool);
        LeftToolGlobalActionsView.rememberBiomeClentMode(clent);
        FlowLayout modeRow = iconRow(3);
        modeRow.child(w(squareToggleBtn(GuiIconResources.BIOME, 20, "panel.world.mode.biome",
            Text.translatable("gui.panel.biome.mode.biome"), () -> "biome_paint".equals(st.activeTool), b -> {
                st.deactivateActiveTool();
                st.activateBiomeTool(st.biomeToolId, false);
                LeftToolGlobalActionsView.rememberBiomeClentMode(false);
                if (onRebuild != null) onRebuild.run();
            })));
        modeRow.child(w(squareToggleBtn(GuiIconResources.icon16("spray"), 20, "panel.world.mode.clent",
            Text.translatable("gui.panel.biome.mode.clent"), () -> "clentaminator".equals(st.activeTool), b -> {
                st.deactivateActiveTool();
                st.activateClentaminator(null);
                LeftToolGlobalActionsView.rememberBiomeClentMode(true);
                if (onRebuild != null) onRebuild.run();
            })));
        content.child(modeRow);
    }

    /** The biome tool's options: the biome card (click it to pick another) with the recent ones, and the radius. */
    public static void buildBiomeOptions(FlowLayout content, Runnable onRebuild) {
        EditorState st = EditorState.get();
        buildBiomeModeSwitcher(content, onRebuild);
        // the card shows the biome and opens the picker: a button under it named the same biome again
        var card = new LiveBiomeClentCanvas(false);
        card.mouseDown().subscribe((x, y, button) -> {
            if (button != 0) return false;
            openPicker(onRebuild);
            return true;
        });
        tooltip(card, Text.translatable("gui.picker.biome.open_tip"));
        card.id("biome.picker_open");
        content.child(card);
        FlowLayout row = Containers.ltrTextFlow(Sizing.fill(100), Sizing.content());
        row.gap(3);
        for (String id : BuildPaliPickerModal.recent("biome")) {
            if (id.equals(st.biomeToolId)) continue;
            var chip = Components.button(Text.literal(biomeName(id)), b -> pick(id, onRebuild));
            size(chip, Sizing.content(3), Sizing.fixed(18));
            row.child(w(chip));
        }
        if (!row.children().isEmpty()) content.child(row);
        content.child(buildSliderRow(Text.translatable("gui.panel.biome.radius").getString(), 0, dev.buildpali.gui.platform.fabric.v1_21_1.client.state.ServerLimits.biomeRadius(),
            Math.clamp(st.biomeToolRadius, 0, dev.buildpali.gui.platform.fabric.v1_21_1.client.state.ServerLimits.biomeRadius()), v -> st.biomeToolRadius = v));
        content.child(infoLabel(Text.translatable("gui.biome.paint_hint").getString()));
    }

    /** The clentaminator's options: the spray (a mode chip arms it), its kind, radius and density. */
    public static void buildClentOptions(FlowLayout content, Runnable onRebuild) {
        EditorState st = EditorState.get();
        buildBiomeModeSwitcher(content, onRebuild);
        content.child(new LiveBiomeClentCanvas(true));
        content.child(infoLabel(Text.translatable("gui.panel.clent.hint").getString()));
        boolean spraying = "clentaminator".equals(st.activeTool);
        FlowLayout modes = iconRow(3);
        String[] modeIds = {"terrain", "decorations", "crops", "clear"};
        Identifier[] modeIcons = {GuiIconResources.CUBE, GuiIconResources.TREE, GuiIconResources.GROW, GuiIconResources.AIR};
        for (int i = 0; i < modeIds.length; i++) {
            final String m = modeIds[i];
            modes.child(w(squareToggleBtn(modeIcons[i], 22, "panel.clent.mode." + m,
                Text.translatable("gui.panel.clent.mode." + m),
                () -> spraying && m.equals(st.clentMode), b -> {
                    boolean same = "clentaminator".equals(st.activeTool) && m.equals(st.clentMode);
                    st.deactivateActiveTool();
                    if (!same) st.activateClentaminator(m);
                    if (onRebuild != null) onRebuild.run();
                })));
        }
        content.child(modes);
        switch (st.clentMode) {
            case "terrain" -> {
                FlowLayout grounds = iconRow(3);
                String[] gIds = {"grass_block", "dirt", "stone", "sand", "gravel", "ocean_floor"};
                Item[] gItems = {
                    Items.GRASS_BLOCK, Items.DIRT, Items.STONE,
                    Items.SAND, Items.GRAVEL, Items.PRISMARINE
                };
                for (int i = 0; i < gIds.length; i++) {
                    final String g = gIds[i];
                    var gBtn = Components.button(Text.empty(), b -> {
                        st.clentGround = g;
                        if (onRebuild != null) onRebuild.run();
                    });
                    size(gBtn, Sizing.fixed(22), Sizing.fixed(22));
                    GuiIconResources.styleItemSquareToggleButton(gBtn, new ItemStack(gItems[i]),
                        () -> g.equals(st.clentGround));
                    w(gBtn).id("panel.clent.ground." + g);
                    tooltip(gBtn, Text.translatable("gui.panel.clent.ground." + g));
                    grounds.child(w(gBtn));
                }
                content.child(grounds);
            }
            case "decorations" -> content.child(leverRow(Text.translatable("gui.panel.clent.tall").getString(),
                () -> st.clentTall, v -> st.clentTall = v));
            case "crops" -> {
                FlowLayout crops = iconRow(3);
                String[] cIds = {"wheat", "carrots", "potatoes", "beetroots"};
                Item[] cItems = {
                    Items.WHEAT, Items.CARROT,
                    Items.POTATO, Items.BEETROOT
                };
                for (int i = 0; i < cIds.length; i++) {
                    final String c = cIds[i];
                    var cBtn = Components.button(Text.empty(), b -> {
                        st.clentCrop = c;
                        if (onRebuild != null) onRebuild.run();
                    });
                    size(cBtn, Sizing.fixed(22), Sizing.fixed(22));
                    GuiIconResources.styleItemSquareToggleButton(cBtn, new ItemStack(cItems[i]),
                        () -> c.equals(st.clentCrop));
                    w(cBtn).id("panel.clent.crop." + c);
                    tooltip(cBtn, Text.translatable("gui.panel.clent.crop." + c));
                    crops.child(w(cBtn));
                }
                content.child(crops);
                content.child(leverRow(Text.translatable("gui.panel.clent.grown").getString(),
                    () -> st.clentGrown, v -> st.clentGrown = v));
            }
            default -> { }
        }
        content.child(buildSliderRow(Text.translatable("gui.panel.clent.radius").getString(), 1, 16,
            Math.clamp(st.clentRadius, 1, 16), v -> st.clentRadius = v));
        content.child(buildSliderRow(Text.translatable("gui.panel.clent.density").getString(), 5, 100,
            Math.clamp(st.clentDensity, 5, 100), v -> st.clentDensity = v));
    }

    public static String biomeName(String id) {
        Identifier i = Identifier.tryParse(id == null ? "" : id);
        if (i == null) return String.valueOf(id);
        String key = "biome." + i.getNamespace() + "." + i.getPath();
        return I18n.hasTranslation(key)
            ? I18n.translate(key) : i.getPath();
    }

    /**
     * 60fps Live Biome & Clentaminator Telemetry Canvas:
     * Renders the biome/spray representative item icon, climate/mode badge, and live radius/density gauge.
     */
    private static final class LiveBiomeClentCanvas extends BaseComponent {
        private final boolean clent;

        LiveBiomeClentCanvas(boolean clent) {
            this.clent = clent;
            this.sizing(Sizing.fill(100), Sizing.fixed(38));
            this.margins(Insets.of(1, 0, 2, 0));
        }

        @Override
        public void draw(OwoUIDrawContext ctx, int mouseX, int mouseY, float partialTicks, float delta) {
            var font = MinecraftClient.getInstance().textRenderer;
            int bx = this.x, by = this.y, bw = this.width, bh = this.height;
            int accent = EditorStyle.get(EditorStyle.Token.ACCENT);
            ctx.fill(bx, by, bx + bw, by + bh, EditorStyle.get(EditorStyle.Token.SECTION_BG));
            ctx.drawBorder(bx, by, bw, bh, EditorStyle.get(EditorStyle.Token.BORDER));

            EditorState st = EditorState.get();
            // Left 26x26 icon box
            int ix = bx + 5, iy = by + 6;
            ctx.fill(ix, iy, ix + 24, iy + 24, EditorStyle.get(EditorStyle.Token.WINDOW_BG));
            ctx.drawBorder(ix, iy, 24, 24, clent ? EditorStyle.semanticSuccessText() : accent);

            ItemStack stack;
            if (clent) {
                String m = st.clentMode == null ? "terrain" : st.clentMode;
                stack = switch (m) {
                    case "decorations" -> new ItemStack(Items.FERN);
                    case "crops" -> new ItemStack(Items.WHEAT);
                    case "clear" -> new ItemStack(Items.SHEARS);
                    default -> item(st.clentGround == null ? "grass_block" : st.clentGround);
                };
                if (stack.isEmpty()) stack = new ItemStack(Items.GRASS_BLOCK);
            } else {
                stack = icon(st.biomeToolId);
            }
            ctx.drawItem(stack, ix + 4, iy + 4);

            int rx = ix + 30;
            int rw = Math.max(20, bw - (rx - bx) - 4);
            if (clent) {
                String mode = st.clentMode == null ? "terrain" : st.clentMode;
                ctx.drawText(font, font.trimToWidth(I18n.translate("gui.panel.clent.mode." + mode), rw), rx, by + 6,
                    EditorStyle.semanticSuccessText(), false);
                String sub = I18n.translate("gui.panel.clent.card_sub", st.clentRadius, st.clentDensity);
                ctx.drawText(font, font.trimToWidth(sub, rw), rx, by + 20,
                    EditorStyle.get(EditorStyle.Token.TEXT_MUTED), false);
            } else {
                String bName = biomeName(st.biomeToolId);
                ctx.drawText(font, font.trimToWidth(bName, rw), rx, by + 6,
                    EditorStyle.get(EditorStyle.Token.TEXT), false);
                Identifier ident = Identifier.tryParse(st.biomeToolId == null ? "" : st.biomeToolId);
                String grp = ident != null ? group(ident) : "temperate";
                String sub = I18n.translate("gui.panel.biome.card_sub", I18n.translate("gui.picker.biome.group." + grp), st.biomeToolRadius);
                ctx.drawText(font, font.trimToWidth(sub, rw), rx, by + 20, accent, false);
            }
        }
    }
}
