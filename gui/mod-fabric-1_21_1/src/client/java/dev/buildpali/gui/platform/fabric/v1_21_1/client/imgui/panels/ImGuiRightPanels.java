package dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels;

import dev.buildpali.gui.integration.ClipboardCommandHelper;
import dev.buildpali.gui.integration.CommandContextHelper;
import dev.buildpali.gui.integration.EditCommandHelper;
import dev.buildpali.gui.integration.GuiEditorPackets;
import dev.buildpali.gui.integration.SelectionCommandHelper;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ai.AiChatMessage;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ai.AiSessionManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.config.EditorConfigPersistenceManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.ImGuiFit;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.ImGuiMinecraftOverlay;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.ImGuiSceneFramebuffer;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.ImGuiThemeBridge;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.input.ViewportRaycastManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.EditorScreenId;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.GuiIconResources;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.CapabilityState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.ClipboardHistoryStore;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.CurrentMaterial;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.HistoryListStore;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.JobListStore;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.NbtViewStore;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.SchematicListStore;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.ServerLimits;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.WorldRuleStore;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.SliceLayout;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.TimeDialCanvas;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.TimeDialMath;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.WorldSliceCanvas;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.LargeNumberFormatter;
import imgui.ImGui;
import imgui.ImVec2;
import imgui.flag.ImGuiCol;
import imgui.flag.ImGuiKey;
import imgui.type.ImBoolean;
import imgui.type.ImInt;
import imgui.type.ImString;
import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.registry.Registries;
import net.minecraft.text.Text;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Predicate;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.editableIntBox;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.actionTile;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.iconTile;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.sectionAccentHeader;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.smallButton;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.stepperSliderInt;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.toggleSwitchRow;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.tr;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.txt;

/**
 * Draws the right dock's panels: world rules quick bar, target, region, clipboard, World panel, monitoring and AI.
 * <p>Parts: pinned quick bar of world rules · target, region, entity, I/O and clipboard panels · World panel in three
 * view modes (slice canvas, icon grid, list) · monitoring and AI panels
 */
public final class ImGuiRightPanels {

    public enum WorldViewMode {
        INTERACTIVE,
        ICON,
        LIST
    }

    private static final Map<String, String> DETAIL_OF = Map.of(
        "bed", "bed",
        "ticks", "farm",
        "snow", "farm",
        "steve", "steve",
        "mobs", "mobs",
        "server", "server"
    );

    private final ImString ioSearch = new ImString("", 64);
    private final ImString worldRuleFilter = new ImString("", 64);
    private final ImString aiInput = new ImString("", 512);
    private final ImGuiSceneFramebuffer worldSceneFbo = new ImGuiSceneFramebuffer();
    private final Map<String, Boolean> panelAdvancedOpen = new HashMap<>();

    private int historyFindRadius = 8;
    private int historyFindMinutes = 30;
    private int historyScope = 0;
    private boolean clipboardIncludeEntities = false;

    private int quickTimeIdx = 0;
    private int quickWeatherIdx = 0;
    private WorldViewMode worldViewMode = WorldViewMode.INTERACTIVE;
    /** When the command shown in full in the command log ran; 0 for none. */
    private long openLogEntry;
    private boolean dialOpen = false;
    private String worldDetail = null;
    private boolean rulesRequested = false;

    private int sceneHoverLocalX = -1;
    private int sceneHoverLocalY = -1;
    private boolean sceneHovered = false;
    private int dialHoverLocalX = -1;
    private int dialHoverLocalY = -1;
    private boolean dialHovered = false;
    /** Screen pixels per canvas pixel from last frame (whole number), so blocks stay on the pixel grid. 0 = not known yet. */
    private int lastScenePixelScale = 0;

    private final WorldSliceCanvas sliceCanvas = new WorldSliceCanvas(
        WorldRuleStore::on,
        WorldRuleStore::number,
        (rule, on) -> setBooleanRule(rule, on),
        spotId -> {
            String d = DETAIL_OF.get(spotId);
            worldDetail = d != null && d.equals(worldDetail) ? null : d;
        },
        () -> worldDetail,
        t -> GuiEditorPackets.world("time", String.valueOf(t)),
        w -> GuiEditorPackets.world("weather", w),
        () -> dialOpen = !dialOpen,
        () -> dialOpen
    );

    private final TimeDialCanvas timeDialCanvas = new TimeDialCanvas(
        t -> GuiEditorPackets.world("time", String.valueOf(t)),
        w -> GuiEditorPackets.world("weather", w),
        WorldRuleStore::on,
        (rule, on) -> setBooleanRule(rule, on)
    );

    public void dispose() {
        worldSceneFbo.dispose();
    }

    public void setWorldViewMode(WorldViewMode mode) {
        if (mode != null) {
            this.worldViewMode = mode;
        }
    }

    /** Opens a part of the world panel directly: a view, a thing's rules ({@code detail}, null for none) or the clock. */
    public void showWorld(WorldViewMode mode, String detail, boolean clock) {
        worldViewMode = mode;
        worldDetail = detail;
        dialOpen = clock;
    }

    public WorldViewMode worldViewMode() {
        return worldViewMode;
    }

    /**
     * Renders the native Minecraft {@link WorldSliceCanvas} or {@link TimeDialCanvas} into an offscreen
     * framebuffer before ImGui starts its frame so Blaze3D and ImGui never contend over GL state.
     */
    public void prepareWorldSceneFbo(DrawContext context, EditorScreenId activeRightPanel,
                                     boolean rightCollapsed, double scaleFactor, float partialTicks) {
        if (rightCollapsed || activeRightPanel != EditorScreenId.WORLD || worldViewMode != WorldViewMode.INTERACTIVE) {
            return;
        }
        if (dialOpen) {
            worldSceneFbo.render(context, TimeDialCanvas.WIDTH, TimeDialCanvas.HEIGHT,
                sceneScale(scaleFactor),
                ctx -> timeDialCanvas.draw(ctx, dialHoverLocalX, dialHoverLocalY, dialHovered, partialTicks));
        } else if (worldDetail == null) {
            worldSceneFbo.render(context, WorldSliceCanvas.W, WorldSliceCanvas.TOTAL_H,
                sceneScale(scaleFactor),
                ctx -> sliceCanvas.draw(ctx, sceneHoverLocalX, sceneHoverLocalY, sceneHovered, partialTicks));
        }
    }

    /** Texture scale: one canvas pixel becomes exactly {@code lastScenePixelScale} texture pixels, matching the screen. */
    private double sceneScale(double scaleFactor) {
        return lastScenePixelScale > 0 ? lastScenePixelScale : scaleFactor;
    }

    /**
     * Fits a pixel-art canvas to the panel width at a whole-number screen-pixel scale and places the cursor on the
     * physical pixel grid, so every canvas pixel covers the same number of screen pixels (no uneven or shifted pixels).
     * Returns the draw width in ImGui units.
     */
    private float fitPixelCanvas(float availW, int logicalW) {
        float fb = ImGui.getIO().getDisplayFramebufferScaleX();
        if (fb <= 0f) fb = 1f;
        // Reserve the vertical scrollbar gutter even on frames where the content fits.
        float stableWidth = Math.max(1f, Math.min(availW, ImGui.getWindowWidth() - ImGui.getCursorPosX()
            - ImGui.getStyle().getWindowPaddingX() - ImGui.getStyle().getScrollbarSize()));
        int k = Math.min(ImGuiSceneFramebuffer.MAX_PIXEL_SCALE, (int) Math.floor(stableWidth * fb / logicalW));
        if (k < 1) {
            lastScenePixelScale = 0;
            return stableWidth;
        }
        lastScenePixelScale = k;
        float drawW = (float) k * logicalW / fb;
        float startX = ImGui.getCursorScreenPos().x + Math.max(0f, (availW - drawW) * 0.5f);
        float startY = ImGui.getCursorScreenPos().y;
        ImGui.setCursorScreenPos(Math.round(startX * fb) / fb, Math.round(startY * fb) / fb);
        return drawW;
    }

    private static final String DEFAULT_QUICK_BAR_ITEMS = "time,weather,noclip,reach,force_place,grid_snap";
    private static final List<String> QUICK_BAR_PRESET_IDS = List.of(
        "time", "weather", "noclip", "reach", "force_place", "grid_snap",
        "rule:keepInventory", "rule:doMobSpawning", "rule:doFireTick",
        "rule:doDaylightCycle", "rule:doWeatherCycle", "rule:buildpaliDoBlockGravity"
    );

    private static List<String> parseQuickBarItems(EditorState st) {
        String raw = st != null && st.rightQuickBarItems != null ? st.rightQuickBarItems : DEFAULT_QUICK_BAR_ITEMS;
        LinkedHashSet<String> items = new LinkedHashSet<>();
        for (String part : raw.split(",")) {
            String trimmed = part.trim();
            if (!trimmed.isEmpty()) items.add(trimmed);
        }
        return new ArrayList<>(items);
    }

    private static void saveQuickBarItems(EditorState st, List<String> items) {
        if (st == null) return;
        st.rightQuickBarItems = String.join(",", items);
        EditorConfigPersistenceManager.autoSaveSettings();
    }

    private static boolean hasQuickBarRule(EditorState st, String rule) {
        return parseQuickBarItems(st).contains("rule:" + rule);
    }

    private static void toggleQuickBarRule(EditorState st, String rule) {
        if (st == null) return;
        String id = "rule:" + rule;
        List<String> items = parseQuickBarItems(st);
        if (items.contains(id)) items.remove(id);
        else items.add(id);
        saveQuickBarItems(st, items);
    }

    private static void drawRulePinContextMenu(EditorState st, String rule) {
        if (ImGuiFit.beginPopupContextItem("##ctx_qr_" + rule)) {
            boolean pinned = hasQuickBarRule(st, rule);
            if (ImGui.menuItem(tr(pinned ? "gui.quickbar.unpin_from_bar" : "gui.quickbar.pin_to_bar"))) {
                toggleQuickBarRule(st, rule);
            }
            ImGuiFit.endPopup();
        }
    }

    private static String quickBarItemLabel(String id) {
        return switch (id) {
            case "time" -> tr("gui.quickbar.time");
            case "weather" -> tr("gui.quickbar.weather");
            case "noclip" -> tr("gui.cap.noclip");
            case "reach" -> tr("gui.cap.reach");
            case "force_place" -> tr("gui.cap.force_place");
            case "grid_snap" -> tr("gui.quickbar.grid_snap");
            default -> id.startsWith("rule:") ? ruleName(id.substring(5)) : id;
        };
    }

    private static String ruleName(String rule) {
        for (SliceLayout.Spot s : SliceLayout.SPOTS) {
            if (!s.drawer() && rule.equals(s.what())) {
                return Text.translatable(WorldSliceCanvas.labelKey(s)).getString();
            }
        }
        String key = "gamerule." + rule;
        String t = Text.translatable(key).getString();
        return key.equals(t) ? rule : t;
    }

    private static String quickRuleIcon(String rule) {
        for (SliceLayout.Spot s : SliceLayout.SPOTS) {
            if (!s.drawer() && rule.equals(s.what())) {
                return spotIcon(s.id());
            }
        }
        return "globe";
    }

    /** Spec §9.14 customizable pinned quick bar rendered at the top of Right Dock across all 4 activities. */
    public void drawPinnedQuickBar(EditorState st) {
        List<String> items = parseQuickBarItems(st);
        float availW = Math.max(80f, ImGui.getContentRegionAvail().x);
        int cols = Math.max(4, (int) Math.floor((availW + 2f) / 20f));
        String removeId = null;

        for (int i = 0; i < items.size(); i++) {
            String id = items.get(i);
            if (i % cols != 0) ImGui.sameLine(0, 2f);
            boolean clicked = false;
            String tipDetail = tr("gui.quickbar.unpin_hint");
            switch (id) {
                case "time" -> {
                    String[] times = {"1000", "6000", "13000"};
                    String[] timeKeys = {"gui.panel.world.sunrise", "gui.panel.world.noon", "gui.panel.world.midnight"};
                    clicked = iconTile("##qb_" + i + "_time", GuiIconResources.icon16("sun"), 18f,
                        tr("gui.quickbar.time") + ": " + tr(timeKeys[quickTimeIdx]), "/time set " + times[(quickTimeIdx + 1) % times.length], false);
                    if (clicked) {
                        quickTimeIdx = (quickTimeIdx + 1) % times.length;
                        GuiEditorPackets.world("time", times[quickTimeIdx]);
                    }
                }
                case "weather" -> {
                    String[] weathers = {"clear", "rain", "thunder"};
                    String[] weatherKeys = {"gui.panel.world.clear", "gui.panel.world.rain", "gui.panel.world.thunder"};
                    clicked = iconTile("##qb_" + i + "_weather", GuiIconResources.icon16("droplet"), 18f,
                        tr("gui.quickbar.weather") + ": " + tr(weatherKeys[quickWeatherIdx]), "/weather " + weathers[(quickWeatherIdx + 1) % weathers.length], false);
                    if (clicked) {
                        quickWeatherIdx = (quickWeatherIdx + 1) % weathers.length;
                        GuiEditorPackets.world("weather", weathers[quickWeatherIdx]);
                    }
                }
                case "noclip" -> {
                    if (iconTile("##qb_" + i + "_noclip", GuiIconResources.icon16("wall_pass_arrow"), 18f,
                        tr("gui.cap.noclip"), tipDetail, CapabilityState.noClip)) {
                        CapabilityState.setNoClip(!CapabilityState.noClip);
                    }
                }
                case "reach" -> {
                    if (iconTile("##qb_" + i + "_reach", GuiIconResources.icon16("expand"), 18f,
                        tr("gui.cap.reach"), tipDetail, CapabilityState.infiniteReach)) {
                        CapabilityState.setInfiniteReach(!CapabilityState.infiniteReach);
                    }
                }
                case "force_place" -> {
                    if (iconTile("##qb_" + i + "_force", GuiIconResources.icon16("place"), 18f,
                        tr("gui.cap.force_place"), tipDetail, CapabilityState.forcePlace)) {
                        CapabilityState.forcePlace = !CapabilityState.forcePlace;
                    }
                }
                case "grid_snap" -> {
                    if (st != null && iconTile("##qb_" + i + "_snap", GuiIconResources.icon16("grid"), 18f,
                        tr("gui.quickbar.grid_snap"), tipDetail, st.selectedGridSnap > 0)) {
                        st.selectedGridSnap = st.selectedGridSnap > 0 ? 0 : 1;
                    }
                }
                default -> {
                    if (id.startsWith("rule:")) {
                        String rule = id.substring(5);
                        boolean on = Boolean.TRUE.equals(WorldRuleStore.on(rule));
                        if (iconTile("##qb_" + i + "_" + rule, GuiIconResources.icon16(quickRuleIcon(rule)), 18f,
                            ruleName(rule), tr(on ? "gui.common.on" : "gui.common.off") + " | " + tipDetail, on)) {
                            setBooleanRule(rule, !on);
                        }
                    }
                }
            }
            if (ImGuiFit.beginPopupContextItem("##qb_ctx_" + i)) {
                if (ImGui.menuItem(tr("gui.layout.unpin"))) {
                    removeId = id;
                }
                ImGuiFit.endPopup();
            }
        }
        if (removeId != null) {
            items.remove(removeId);
            saveQuickBarItems(st, items);
        }

        if (items.size() % cols != 0) ImGui.sameLine(0, 2f);
        if (iconTile("##qb_add", GuiIconResources.icon16("plus"), 18f, tr("gui.quickbar.customize"), null, false)) {
            ImGui.openPopup("##BPQuickBarAddPopup");
        }
        if (ImGuiFit.beginPopup("##BPQuickBarAddPopup")) {
            for (String candidate : QUICK_BAR_PRESET_IDS) {
                boolean pinned = items.contains(candidate);
                if (ImGui.menuItem(txt((pinned ? "* " : "") + quickBarItemLabel(candidate)) + "##qba_" + candidate)) {
                    List<String> updated = new ArrayList<>(items);
                    if (pinned) updated.remove(candidate);
                    else updated.add(candidate);
                    saveQuickBarItems(st, updated);
                }
            }
            ImGui.separator();
            if (ImGui.menuItem(tr("gui.quickbar.reset_defaults"))) {
                saveQuickBarItems(st, Arrays.asList(DEFAULT_QUICK_BAR_ITEMS.split(",")));
            }
            ImGuiFit.endPopup();
        }
    }

    public static String activityIcon(EditorScreenId.RightGroup group) {
        return switch (group) {
            case INSPECTOR -> "target_ray";
            case LIBRARY -> "folder";
            case WORLD_JOBS -> "globe";
            case AI -> "chat_hammer";
        };
    }

    public void drawPanelBody(
        EditorScreenId panel,
        EditorState st,
        Set<String> visibleControlIds,
        Consumer<String> openScreen,
        Predicate<String> invokeAction,
        Consumer<String> openPaletteWithCommand
    ) {
        if (panel == null) return;
        switch (panel) {
            case TARGET -> drawTargetPanel(st, openScreen);
            case REGION_INFO -> drawRegionInfoPanel(st, openScreen);
            case ENTITY_MANAGER -> drawEntityManagerPanel(st, openScreen);
            case IO -> drawIoPanel(openScreen);
            case CLIPBOARD -> drawClipboardPanel(st, openScreen);
            case HISTORY -> drawHistoryPanel(st, openScreen, openPaletteWithCommand);
            case WORLD -> drawWorldPanel(st, visibleControlIds);
            case MONITORING -> drawMonitoringPanel(visibleControlIds, invokeAction);
            case AI -> drawAiPanel();
            default -> ImGuiWidgets.paragraph(txt(panel.id));
        }
    }

    private boolean drawPanelAdvancedToggle(EditorState st, String panelKey) {
        if (st != null && st.alwaysShowAllOptions) {
            return true;
        }
        boolean open = Boolean.TRUE.equals(panelAdvancedOpen.get(panelKey));
        ImGui.spacing();
        if (ImGuiWidgets.disclosure("##padv_" + panelKey, tr("gui.tools.advanced"), open)) {
            open = !open;
            panelAdvancedOpen.put(panelKey, open);
        }
        return open;
    }

    private void drawTargetPanel(EditorState st, Consumer<String> openScreen) {
        MinecraftClient mc = MinecraftClient.getInstance();
        BlockHitResult hit = ViewportRaycastManager.getCurrentHit();
        if (hit == null || hit.getType() != HitResult.Type.BLOCK || mc == null || mc.world == null) {
            ImGuiWidgets.note(tr("gui.panel.properties.none"));
            return;
        }
        BlockPos pos = hit.getBlockPos();
        BlockState bs = mc.world.getBlockState(pos);
        String blockId = Registries.BLOCK.getId(bs.getBlock()).toString();
        ImVec2 bp = ImGui.getCursorScreenPos();
        ImGuiMinecraftOverlay.submitBlock(blockId, bp.x, bp.y + 1f, 16f);
        ImGui.dummy(18f, 18f);
        ImGui.sameLine(0, 4f);
        ImGuiWidgets.paragraph(txt(blockId.replace("minecraft:", "")));
        ImGuiWidgets.note(txt(pos.getX() + ", " + pos.getY() + ", " + pos.getZ()));
        for (var prop : bs.getProperties()) {
            ImGuiWidgets.note(txt(prop.getName() + "=" + bs.get(prop)));
            ImGui.sameLine(0, 4f);
            if (smallButton("~" + "##flip_" + prop.getName())) {
                GuiEditorPackets.stateFlip(pos, prop.getName());
            }
        }
        if (mc.world.getBlockEntity(pos) != null) {
            ImGuiWidgets.note(tr("gui.panel.target.be_present"));
        }
        ImGui.spacing();
        if (actionTile("##tgt_nbt", GuiIconResources.icon16("code"),
            tr("gui.panel.properties.edit_be"), null, false)) {
            openScreen.accept(EditorScreenId.BLOCK_ENTITY_EDITOR.id);
        }

        if (drawPanelAdvancedToggle(st, "target")) {
            float hardness = bs.getHardness(mc.world, pos);
            float blast = bs.getBlock().getBlastResistance();
            int light = bs.getLuminance();
            ImGuiWidgets.note(tr("gui.panel.target.physical", hardness, blast, light));
            ImGuiWidgets.note(tr(bs.isOpaque() ? "gui.panel.target.opaque_yes" : "gui.panel.target.opaque_no"));
            if (smallButton(tr("gui.panel.target.count_in_sel") + "##tgt_cnt")) {
                GuiEditorPackets.bpCommand("/bp selection count " + blockId);
            }
            NbtViewStore.View nbt = NbtViewStore.last();
            if (nbt != null && nbt.snbt() != null && !nbt.snbt().isBlank()) {
                ImGuiWidgets.paragraph(txt(nbt.snbt()));
            }
        }
    }

    private void drawRegionInfoPanel(EditorState st, Consumer<String> openScreen) {
        if (st == null || st.selectionPos1 == null || st.selectionPos2 == null) {
            ImGuiWidgets.note(tr("gui.panel.region.empty"));
            if (smallButton(tr("gui.panel.history.start_select") + "##reg_empty_sel")) openScreen.accept("quick.tool.select");
            return;
        }
        BlockPos p1 = st.selectionPos1;
        BlockPos p2 = st.selectionPos2;
        int w = Math.abs(p2.getX() - p1.getX()) + 1;
        int h = Math.abs(p2.getY() - p1.getY()) + 1;
        int d = Math.abs(p2.getZ() - p1.getZ()) + 1;
        long vol = (long) w * h * d;
        ImGui.textUnformatted(txt("Pos1: " + p1.getX() + ", " + p1.getY() + ", " + p1.getZ()));
        ImGui.textUnformatted(txt("Pos2: " + p2.getX() + ", " + p2.getY() + ", " + p2.getZ()));
        ImGui.textUnformatted(tr("gui.panel.region_info.dims", w, h, d, vol));
        ImGui.spacing();
        if (actionTile("##reg_size", GuiIconResources.icon16("info"), tr("gui.panel.region.size"), "/bp selection info", false)) {
            SelectionCommandHelper.sendRegionSizeCommand();
        }
        ImGui.sameLine(0, 4f);
        if (actionTile("##reg_center", GuiIconResources.icon16("center"), tr("gui.panel.region.center"), "/bp selection info", false)) {
            SelectionCommandHelper.sendRegionCenterCommand();
        }
        ImGui.sameLine(0, 4f);
        if (actionTile("##reg_distr", GuiIconResources.icon16("filter_color"), tr("gui.panel.region.distr"), "/bp selection distribution", false)) {
            EditCommandHelper.sendRegionDistrCommand();
        }
        ImGui.sameLine(0, 4f);
        if (actionTile("##reg_ent_cnt", GuiIconResources.icon16("armor_stand"), tr("gui.sel.entities_count"), null, false)) {
            GuiEditorPackets.entityCount("all", 0, BlockPos.ORIGIN, true);
        }
    }

    private void drawEntityManagerPanel(EditorState st, Consumer<String> openScreen) {
        MinecraftClient mc = MinecraftClient.getInstance();
        int count = 0;
        if (mc != null && mc.world != null) {
            for (var ignored : mc.world.getEntities()) count++;
        }
        ImGui.textUnformatted(tr("gui.panel.entity.nearby_count", count));
        if (actionTile("##ent_edit", GuiIconResources.icon16("armor_stand"),
            tr("gui.panel.entity.open_editor"), null, false)) {
            openScreen.accept(EditorScreenId.ENTITY_EDITOR.id);
        }
        ImGui.sameLine(0, 4f);
        if (actionTile("##ent_butcher", GuiIconResources.icon16("butcher"),
            tr("gui.entity.butcher_items"), "/bp near remove entity items", false)) {
            GuiEditorPackets.bpCommand("/bp near remove entity items");
        }

        ImGui.spacing();
        ImGuiWidgets.note(tr("gui.panel.entity.create_display"));
        BlockPos aim = CommandContextHelper.getCrosshairTarget();
        BlockPos spawnAt = aim != null ? aim.up() : (mc != null && mc.player != null ? mc.player.getBlockPos() : BlockPos.ORIGIN);
        String[] kinds = {"block", "item", "text"};
        String[] kindKeys = {"gui.panel.display.block", "gui.panel.display.item", "gui.panel.display.text"};
        float scale = st != null ? Math.max(0.1f, st.displayScaleTenths / 10.0f) : 1.0f;
        int yaw = st != null ? st.displayYaw : 0;
        for (int i = 0; i < kinds.length; i++) {
            if (i > 0) ImGui.sameLine(0, 4f);
            if (smallButton(tr(kindKeys[i]) + "##ent_disp_" + kinds[i])) {
                String content = "text".equals(kinds[i]) ? "Text" : CurrentMaterial.get();
                GuiEditorPackets.displaySpawn(spawnAt, kinds[i], content, scale, yaw);
                if (st != null) st.displayKind = kinds[i];
                openScreen.accept(EditorScreenId.ENTITY_EDITOR.id);
            }
        }
    }

    private void drawIoPanel(Consumer<String> openScreen) {
        if (actionTile("##io_save", GuiIconResources.icon16("save"), tr("gui.panel.io.save"), "/bp schematic save", false)) {
            GuiEditorPackets.schemSaveSelection("quick_save");
        }
        ImGui.sameLine(0, 4f);
        if (actionTile("##io_browser", GuiIconResources.icon16("folder"), tr(EditorScreenId.SCHEMATIC_BROWSER.langKey), null, false)) {
            openScreen.accept(EditorScreenId.SCHEMATIC_BROWSER.id);
        }
        ImGui.sameLine(0, 4f);
        if (actionTile("##io_export", GuiIconResources.icon16("export"), tr("gui.export_modal.title"), null, false)) {
            openScreen.accept(EditorScreenId.EXPORT.id);
        }
        ImGui.sameLine(0, 4f);
        if (actionTile("##io_refresh", GuiIconResources.icon16("refresh"), tr("gui.common.refresh"), "/bp schematic list", false)) {
            GuiEditorPackets.schemList();
        }

        ImGui.setNextItemWidth(Math.max(80f, ImGui.getContentRegionAvail().x));
        ImGui.inputTextWithHint("##io_q", tr("gui.panel.io.search"), ioSearch);
        String q = ioSearch.get().toLowerCase(Locale.ROOT);
        int shown = 0;
        for (SchematicListStore.Entry e : SchematicListStore.getEntries()) {
            if (!q.isEmpty() && !e.name().toLowerCase(Locale.ROOT).contains(q)) continue;
            shown++;
            if (ImGuiWidgets.listRow(e.name() + " (" + e.size() + ")", "##io_" + e.name(), e.name().equals(SchematicListStore.getSelected()))) {
                SchematicListStore.setSelected(e.name());
                GuiEditorPackets.schemLoad(e.name());
            }
        }
        if (shown == 0) ImGuiWidgets.note(tr(q.isEmpty() ? "gui.panel.io.empty" : "gui.panel.io.no_match"));
    }

    private void drawClipboardPanel(EditorState st, Consumer<String> openScreen) {
        if (actionTile("##cp_copy", GuiIconResources.icon16("copy"), tr("gui.panel.actions.copy"),
            clipboardIncludeEntities ? "/bp clipboard copy -e" : "/bp clipboard copy", false)) {
            performClipboardCopy(st);
        }
        ImGui.sameLine(0, 4f);
        if (actionTile("##cp_paste", GuiIconResources.icon16("paste"), tr("gui.panel.actions.paste"),
            clipboardIncludeEntities ? "/bp clipboard paste" : "/bp clipboard paste", false)) {
            if (clipboardIncludeEntities) {
                GuiEditorPackets.bpCommand("/bp clipboard paste");
            } else {
                EditorState.get().armPastePlacement();
            }
        }
        ImGui.sameLine(0, 4f);
        if (actionTile("##cp_rot", GuiIconResources.icon16("rotate"), tr("gui.panel.clip.rotate"), "/bp clipboard rotate 90", false)) {
            ClipboardCommandHelper.sendRotateCommand(90);
        }
        ImGui.sameLine(0, 4f);
        if (actionTile("##cp_flip", GuiIconResources.icon16("flip"), tr("gui.panel.clip.flip"), "/bp clipboard flip", false)) {
            ClipboardCommandHelper.sendFlipCommand("look");
        }
        ImGui.sameLine(0, 4f);
        if (actionTile("##cp_hist", GuiIconResources.icon16("history"), tr("gui.clipboard_history.title"), "/bp history clipboard", false)) {
            ClipboardHistoryStore.request();
            openScreen.accept(EditorScreenId.CLIPBOARD_HISTORY.id);
        }

        ImBoolean incEnt = new ImBoolean(clipboardIncludeEntities);
        if (ImGuiWidgets.checkbox(tr("gui.panel.clip.include_entities"), incEnt)) {
            clipboardIncludeEntities = incEnt.get();
        }

        ImGui.spacing();
        List<ClipboardHistoryStore.ClipboardEntry> entries = ClipboardHistoryStore.getEntries();
        if (entries.isEmpty()) {
            ImGuiWidgets.paragraph(tr("gui.panel.clipboard.empty_hint"));
            if (st != null && st.hasSelection) {
                if (smallButton(tr("gui.panel.actions.copy") + "##cp_empty_act")) {
                    performClipboardCopy(st);
                }
            } else if (smallButton(tr("gui.panel.history.start_select") + "##cp_empty_sel")) {
                openScreen.accept("quick.tool.select");
            }
        } else {
            for (var ce : entries) {
                String lbl = "#" + ce.slot() + " " + ce.width() + "x" + ce.height() + "x" + ce.depth()
                    + " (" + LargeNumberFormatter.format(ce.blockCount()) + ")";
                if (ImGuiWidgets.listRow(lbl, "##ce_" + ce.slot(), ce.current())) {
                    GuiEditorPackets.bpCommand("/bp history clipboard use " + ce.slot());
                }
            }
        }
    }

    private void performClipboardCopy(EditorState st) {
        if (!clipboardIncludeEntities) {
            ClipboardCommandHelper.sendCopyCommandWithTracking();
            return;
        }
        GuiEditorPackets.bpCommand("/bp clipboard copy -e");
        if (st != null && st.selectionPos1 != null && st.selectionPos2 != null) {
            int cw = Math.abs(st.selectionPos2.getX() - st.selectionPos1.getX()) + 1;
            int ch = Math.abs(st.selectionPos2.getY() - st.selectionPos1.getY()) + 1;
            int cd = Math.abs(st.selectionPos2.getZ() - st.selectionPos1.getZ()) + 1;
            st.setClipboard(cw, ch, cd);
            st.showToast(tr("gui.toast.clip_copy_dim", cw, ch, cd), false);
        } else if (st != null) {
            st.showToast(tr("gui.toast.clip_copy"), false);
        }
    }

    private void drawHistoryPanel(
        EditorState st,
        Consumer<String> openScreen,
        Consumer<String> openPaletteWithCommand
    ) {
        if (actionTile("##h_undo", GuiIconResources.icon16("undo"), tr("gui.panel.actions.undo"), "/bp history undo", false)) {
            ClipboardCommandHelper.sendUndoCommand();
        }
        ImGui.sameLine(0, 4f);
        if (actionTile("##h_redo", GuiIconResources.icon16("redo"), tr("gui.panel.actions.redo"), "/bp history redo", false)) {
            ClipboardCommandHelper.sendRedoCommand();
        }
        ImGui.sameLine(0, 4f);
        if (actionTile("##h_snap", GuiIconResources.icon16("save"), tr("gui.panel.history.snapshot"), "/bp history snapshot save", false)) {
            ClipboardCommandHelper.sendSnapshotCommand("");
        }

        MinecraftClient mc = MinecraftClient.getInstance();
        ImGui.spacing();
        List<String> undo = HistoryListStore.undoRows();
        if (undo.isEmpty()) {
            ImGuiWidgets.paragraph(tr("gui.panel.history.empty"));
            if (smallButton(tr("gui.panel.history.start_select") + "##h_empty_sel")) {
                openScreen.accept("quick.tool.select");
            }
        } else {
            for (int i = 0; i < undo.size(); i++) {
                String row = undo.get(i);
                if (ImGuiWidgets.listRow(row, "##hr_" + i, false)) {
                    if (mc != null && mc.keyboard != null) {
                        mc.keyboard.setClipboard(row);
                    }
                    EditorState.get().showToast(tr("gui.toast.copied", row), false);
                }
            }
        }

        ImGui.separator();
        ImGuiWidgets.note(tr("gui.panel.history.cmd_log"));
        List<GuiEditorPackets.CommandLogEntry> cmdLog = GuiEditorPackets.commandLog();
        if (!cmdLog.isEmpty()) {
            ImGui.sameLine(0, 8f);
            if (smallButton(tr("gui.panel.history.cmd_log_copy_all") + "##hcl_all")) {
                StringBuilder all = new StringBuilder();
                for (int i = 0; i < cmdLog.size(); i++) {
                    if (i > 0) all.append('\n');
                    all.append(cmdLog.get(i).command());
                }
                if (mc != null && mc.keyboard != null) {
                    mc.keyboard.setClipboard(all.toString());
                }
                EditorState.get().showToast(tr("gui.toast.copied", cmdLog.size() + " cmds"), false);
            }
            ImGui.sameLine(0, 4f);
            if (smallButton(tr("gui.panel.history.cmd_log_clear") + "##hcl_clr")) {
                GuiEditorPackets.clearCommandLog();
                cmdLog = List.of();
            }
        }
        if (ImGui.beginChild("##h_cmd_log", 0f, 112f, true)) {
            if (cmdLog.isEmpty()) {
                ImGuiWidgets.note(tr("gui.panel.history.cmd_log_empty"));
            } else {
                var zone = java.time.ZoneId.systemDefault();
                for (int i = 0; i < cmdLog.size(); i++) {
                    GuiEditorPackets.CommandLogEntry entry = cmdLog.get(i);
                    var lt = java.time.Instant.ofEpochMilli(entry.timestampMs()).atZone(zone).toLocalTime();
                    String ts = String.format(Locale.ROOT, "%02d:%02d:%02d", lt.getHour(), lt.getMinute(), lt.getSecond());
                    if (smallButton(">##hcp_" + i)) {
                        if (openPaletteWithCommand != null) {
                            openPaletteWithCommand.accept(entry.command());
                        }
                    }
                    if (ImGui.isItemHovered()) {
                        ImGuiWidgets.tooltip(tr("gui.panel.history.cmd_to_palette"), entry.command());
                    }
                    ImGui.sameLine(0, 4f);
                    if (ImGuiWidgets.listRow(ts + "  " + entry.command(), "##hcl_" + i, entry.timestampMs() == openLogEntry)) {
                        openLogEntry = entry.timestampMs();
                        if (mc != null && mc.keyboard != null) {
                            mc.keyboard.setClipboard(entry.command());
                        }
                        EditorState.get().showToast(tr("gui.toast.copied", entry.command()), false);
                    }
                    if (ImGui.isItemHovered()) {
                        ImGuiWidgets.tooltip(entry.command(), tr("gui.status.cmd_copy_tip"));
                    }
                }
            }
        }
        ImGuiFit.endChild();

        if (drawPanelAdvancedToggle(st, "history")) {
            ImGui.separator();
            ImGuiWidgets.note(tr("gui.panel.history.world_changes"));
            String[] scopeKeys = {
                "gui.panel.history.scope.nearby",
                "gui.panel.history.scope.target",
                "gui.panel.history.scope.selection"
            };
            for (int i = 0; i < scopeKeys.length; i++) {
                if (i > 0) ImGui.sameLine(0, 4f);
                boolean act = historyScope == i;
                if (act) ImGui.pushStyleColor(ImGuiCol.Button, ImGui.getColorU32(ImGuiCol.ButtonActive));
                if (smallButton(tr(scopeKeys[i]) + "##hsc_" + i)) {
                    historyScope = i;
                }
                if (act) ImGui.popStyleColor();
            }

            ImGui.alignTextToFramePadding();
            ImGuiWidgets.note(tr("gui.panel.history.radius"));
            ImGui.sameLine(0, 4f);
            int maxRad = ServerLimits.searchRadius();
            historyFindRadius = Math.min(historyFindRadius, maxRad);
            ImInt rad = new ImInt(historyFindRadius);
            if (editableIntBox("h_rad", rad, 0, maxRad, 42f)) {
                historyFindRadius = rad.get();
            }
            ImGui.sameLine(0, 8f);
            ImGui.alignTextToFramePadding();
            ImGuiWidgets.note(tr("gui.panel.history.minutes"));
            ImGui.sameLine(0, 4f);
            ImInt mins = new ImInt(historyFindMinutes);
            if (editableIntBox("h_min", mins, 1, 1440, 46f)) {
                historyFindMinutes = mins.get();
            }

            BlockPos scopePos = null;
            if (historyScope == 0) {
                scopePos = mc != null && mc.player != null ? mc.player.getBlockPos() : BlockPos.ORIGIN;
            } else if (historyScope == 1) {
                BlockHitResult hit = ViewportRaycastManager.getCurrentHit();
                if (hit != null && hit.getType() == HitResult.Type.BLOCK) {
                    scopePos = hit.getBlockPos();
                } else {
                    scopePos = mc != null && mc.player != null ? mc.player.getBlockPos() : BlockPos.ORIGIN;
                }
            }
            if (smallButton(tr("gui.history.find") + "##h_wfind")) {
                if (scopePos == null) {
                    CommandContextHelper.sendCommand("history find " + Math.max(1, historyFindMinutes) + " " + Math.max(0, historyFindRadius));
                } else {
                    ClipboardCommandHelper.sendHistoryFindCommand(historyFindRadius, historyFindMinutes, scopePos);
                }
            }
            ImGui.sameLine(0, 4f);
            if (smallButton(tr("gui.panel.history.rollback") + "##h_wroll")) {
                ClipboardCommandHelper.sendHistoryRestoreCommand(false, historyFindMinutes, historyFindRadius, scopePos);
            }
            ImGui.sameLine(0, 4f);
            if (smallButton(tr("gui.panel.history.rerun") + "##h_wrer")) {
                ClipboardCommandHelper.sendHistoryRestoreCommand(true, historyFindMinutes, historyFindRadius, scopePos);
            }
        }
    }

    private void drawWorldPanel(EditorState st, Set<String> visibleControlIds) {
        if (!rulesRequested) {
            rulesRequested = true;
            GuiEditorPackets.world("rules", "");
        }

        float availW = Math.max(80f, ImGui.getContentRegionAvail().x);
        ImVec2 hdrPos = ImGui.getCursorScreenPos();
        sectionAccentHeader(tr("gui.panel.world.header"));
        float hdrH = Math.max(15f, ImGui.getTextLineHeight() + 3f);
        float btnSz = 13f;
        float btnY = hdrPos.y + (float) Math.floor((hdrH - btnSz) * 0.5f);
        float btnX = hdrPos.x + availW - (btnSz * 3f + 4f + 2f);
        ImGui.setCursorScreenPos(btnX, btnY);
        if (iconTile("##wm_interactive", GuiIconResources.icon16("display"), btnSz,
            tr("gui.panel.world.mode.interactive"), null, worldViewMode == WorldViewMode.INTERACTIVE)) {
            worldViewMode = WorldViewMode.INTERACTIVE;
        }
        ImGui.sameLine(0, 2f);
        if (iconTile("##wm_icon", GuiIconResources.icon16("grid"), btnSz,
            tr("gui.panel.world.mode.icon"), null, worldViewMode == WorldViewMode.ICON)) {
            worldViewMode = WorldViewMode.ICON;
        }
        ImGui.sameLine(0, 2f);
        if (iconTile("##wm_list", GuiIconResources.icon16("list_view"), btnSz,
            tr("gui.panel.world.mode.list"), null, worldViewMode == WorldViewMode.LIST)) {
            worldViewMode = WorldViewMode.LIST;
        }
        ImGui.setCursorScreenPos(hdrPos.x, hdrPos.y + hdrH + 2f);
        ImGui.dummy(availW, 0f);

        switch (worldViewMode) {
            case INTERACTIVE -> drawWorldInteractiveMode(st, visibleControlIds);
            case ICON -> drawWorldIconMode(st);
            case LIST -> drawWorldListMode(st);
        }
    }

    private void drawWorldInteractiveMode(EditorState st, Set<String> visibleControlIds) {
        visibleControlIds.add("world.view.interactive");
        float availW = Math.max(80f, ImGui.getContentRegionAvail().x);
        if (dialOpen) {
            if (iconTile("##dial_back", GuiIconResources.icon16("back"), 18f, tr("gui.panel.world.back_to_slice"), null, false)) {
                dialOpen = false;
                return;
            }
            ImGui.sameLine(0, 4f);
            ImGui.textUnformatted(tr("gui.panel.world.slice.clock"));

            float drawW = fitPixelCanvas(availW, TimeDialCanvas.WIDTH);
            float drawH = TimeDialCanvas.HEIGHT * (drawW / TimeDialCanvas.WIDTH);
            ImVec2 p = ImGui.getCursorScreenPos();
            long tex = worldSceneFbo.textureId();
            if (tex > 0L) {
                ImGui.image(tex, drawW, drawH, 0f, 1f, 1f, 0f);
                ImGui.setCursorScreenPos(p.x, p.y);
            }
            ImGui.invisibleButton("##world_dial_hit", drawW, drawH);
            boolean hov = ImGui.isItemHovered();
            ImVec2 mp = ImGui.getMousePos();
            float invScale = TimeDialCanvas.WIDTH / Math.max(1f, drawW);
            dialHoverLocalX = Math.round((mp.x - p.x) * invScale);
            dialHoverLocalY = Math.round((mp.y - p.y) * invScale);
            dialHovered = hov;
            if (ImGui.isItemActivated()) {
                timeDialCanvas.onMouseDown(dialHoverLocalX, dialHoverLocalY, 0);
            }
            if (ImGui.isItemActive() && ImGui.isMouseDragging(0, 0f)) {
                timeDialCanvas.onMouseDrag(dialHoverLocalX, dialHoverLocalY, 0);
            }
            if (timeDialCanvas.isDragging() && ImGui.isMouseReleased(0)) {
                timeDialCanvas.onMouseUp(0);
            }

            long shown = timeDialCanvas.shownTime();
            ImInt hr = new ImInt(TimeDialCanvas.hourOf(shown));
            ImInt mn = new ImInt(TimeDialCanvas.minuteOf(shown));
            float dialBoxW = Math.max(40f, availW * 0.45f);
            if (editableIntBox("dial_h", hr, 0, 23, dialBoxW)) {
                timeDialCanvas.setClock(hr.get(), mn.get());
            }
            ImGui.sameLine(0, 4f);
            if (editableIntBox("dial_m", mn, 0, 59, dialBoxW)) {
                timeDialCanvas.setClock(hr.get(), mn.get());
            }
            return;
        }

        if (worldDetail != null) {
            drawWorldDetailDrawer(st);
            return;
        }

        float drawW = fitPixelCanvas(availW, WorldSliceCanvas.W);
        float drawH = WorldSliceCanvas.TOTAL_H * (drawW / WorldSliceCanvas.W);
        ImVec2 p = ImGui.getCursorScreenPos();
        long tex = worldSceneFbo.textureId();
        if (tex > 0L) {
            ImGui.image(tex, drawW, drawH, 0f, 1f, 1f, 0f);
            ImGui.setCursorScreenPos(p.x, p.y);
        }
        ImGui.invisibleButton("##world_slice_hit", drawW, drawH);
        boolean hov = ImGui.isItemHovered();
        ImVec2 mp = ImGui.getMousePos();
        float invScale = WorldSliceCanvas.W / Math.max(1f, drawW);
        sceneHoverLocalX = Math.round((mp.x - p.x) * invScale);
        sceneHoverLocalY = Math.round((mp.y - p.y) * invScale);
        sceneHovered = hov;
        if (ImGui.isItemActivated()) {
            sliceCanvas.clearFocus();
            sliceCanvas.onMouseDown(sceneHoverLocalX, sceneHoverLocalY, 0);
        }
        if (ImGui.isItemActive() && ImGui.isMouseDragging(0, 0f)) {
            sliceCanvas.onMouseDrag(sceneHoverLocalX, sceneHoverLocalY, 0);
        }
        if (sliceCanvas.isDragging() && ImGui.isMouseReleased(0)) {
            sliceCanvas.onMouseUp(0);
        }
        if (ImGui.isWindowFocused() && !ImGui.getIO().getWantTextInput()) {
            if (ImGui.isKeyPressed(ImGuiKey.RightArrow, false) || ImGui.isKeyPressed(ImGuiKey.Tab, false)) {
                sliceCanvas.cycleFocus(1);
            } else if (ImGui.isKeyPressed(ImGuiKey.LeftArrow, false)) {
                sliceCanvas.cycleFocus(-1);
            } else if (ImGui.isKeyPressed(ImGuiKey.Space, false) || ImGui.isKeyPressed(ImGuiKey.Enter, false)) {
                sliceCanvas.activateFocused();
            } else if (ImGui.isKeyPressed(ImGuiKey.Escape, false)) {
                sliceCanvas.clearFocus();
            }
        }
        String cap = sliceCanvas.currentCaption(sceneHoverLocalX, sceneHoverLocalY, sceneHovered);
        ImGuiWidgets.note(txt(cap));
    }

    private void drawWorldDetailDrawer(EditorState st) {
        if (iconTile("##wd_back", GuiIconResources.icon16("back"), 18f, tr("gui.panel.world.back_to_slice"), null, false)) {
            worldDetail = null;
            return;
        }
        ImGui.sameLine(0, 4f);
        ImGui.textUnformatted(tr(worldSliceKey(worldDetail)));
        switch (worldDetail) {
            case "steve" -> drawRuleToggleList(st,
                "naturalRegeneration", "buildpaliPlayerInvulnerability", "fallDamage",
                "drowningDamage", "freezeDamage", "fireDamage"
            );
            case "bed" -> {
                drawRuleToggleList(st, "doInsomnia", "doImmediateRespawn", "keepInventory", "enderPearlsVanishOnDeath");
                drawRuleNumber("spawnRadius", 10, 0, 128);
                drawRuleNumber("spawnChunkRadius", 2, 0, 32);
                drawRuleNumber("playersSleepingPercentage", 100, 0, 100);
            }
            case "farm" -> {
                drawRuleToggleList(st, "doVinesSpread", "buildpaliDoTrampleFarmland");
                drawRuleNumber("randomTickSpeed", 3, 0, 1000);
                drawRuleNumber("snowAccumulationHeight", 1, 0, 8);
            }
            case "mobs" -> {
                drawRuleToggleList(st, "doMobSpawning", "mobGriefing", "doMobLoot");
                drawRuleNumber("maxEntityCramming", 24, 0, 256);
            }
            case "server" -> {
                drawRuleToggleList(st, "disableElytraMovementCheck");
                drawRuleNumber("maxCommandChainLength", 65536, 0, 1_000_000);
                drawRuleNumber("commandModificationBlockLimit", 32768, 1, 1_000_000);
            }
            default -> worldDetail = null;
        }
    }

    private void drawWorldIconMode(EditorState st) {
        MinecraftClient mc = MinecraftClient.getInstance();
        String clk = mc != null && mc.world != null ? TimeDialMath.clock(mc.world.getTimeOfDay()) : "12:00";
        ImGui.textUnformatted(txt(clk));
        ImGui.sameLine(0, 8f);
        if (iconTile("##wi_dawn", GuiIconResources.icon16("sun"), 20f, tr("gui.panel.world.sunrise"), "/time set 1000", false)) GuiEditorPackets.world("time", "1000");
        ImGui.sameLine(0, 2f);
        if (iconTile("##wi_noon", GuiIconResources.icon16("light_bulb"), 20f, tr("gui.panel.world.noon"), "/time set 6000", false)) GuiEditorPackets.world("time", "6000");
        ImGui.sameLine(0, 2f);
        if (iconTile("##wi_night", GuiIconResources.icon16("star"), 20f, tr("gui.panel.world.midnight"), "/time set 13000", false)) GuiEditorPackets.world("time", "13000");
        ImGui.sameLine(0, 4f);
        if (iconTile("##wi_clear", GuiIconResources.icon16("globe"), 20f, tr("gui.panel.world.clear"), "/weather clear", false)) GuiEditorPackets.world("weather", "clear");
        ImGui.sameLine(0, 2f);
        if (iconTile("##wi_rain", GuiIconResources.icon16("droplet"), 20f, tr("gui.panel.world.rain"), "/weather rain", false)) GuiEditorPackets.world("weather", "rain");
        ImGui.sameLine(0, 2f);
        if (iconTile("##wi_thun", GuiIconResources.icon16("snowflake"), 20f, tr("gui.panel.world.thunder"), "/weather thunder", false)) GuiEditorPackets.world("weather", "thunder");

        ImGui.spacing();
        float availW = Math.max(80f, ImGui.getContentRegionAvail().x);
        int cols = Math.max(4, (int) Math.floor((availW + 3f) / 25f));
        int idx = 0;
        for (SliceLayout.Spot s : SliceLayout.SPOTS) {
            if (s.drawer()) continue;
            if (idx % cols != 0) ImGui.sameLine(0, 4f);
            boolean on = Boolean.TRUE.equals(WorldRuleStore.on(s.what()));
            String title = Text.translatable(WorldSliceCanvas.labelKey(s)).getString();
            String state = tr(on ? "gui.common.on" : "gui.common.off");
            if (actionTile("##wir_" + s.id() + "_" + idx, GuiIconResources.icon16(spotIcon(s.id())),
                title, state, on)) {
                setBooleanRule(s.what(), !on);
            }
            drawRulePinContextMenu(st, s.what());
            idx++;
        }
    }

    private void drawWorldListMode(EditorState st) {
        MinecraftClient mc = MinecraftClient.getInstance();
        String clk = mc != null && mc.world != null ? TimeDialMath.clock(mc.world.getTimeOfDay()) : "12:00";
        ImGui.textUnformatted(tr("gui.panel.world.time_fmt", clk));
        ImGui.sameLine(0, 8f);
        if (iconTile("##wl_day", GuiIconResources.icon16("sun"), 18f, tr("gui.panel.world.sunrise"), null, false)) GuiEditorPackets.world("time", "1000");
        ImGui.sameLine(0, 2f);
        if (iconTile("##wl_noon", GuiIconResources.icon16("light_bulb"), 18f, tr("gui.panel.world.noon"), null, false)) GuiEditorPackets.world("time", "6000");
        ImGui.sameLine(0, 2f);
        if (iconTile("##wl_night", GuiIconResources.icon16("star"), 18f, tr("gui.panel.world.midnight"), null, false)) GuiEditorPackets.world("time", "13000");
        ImGui.sameLine(0, 4f);
        if (iconTile("##wl_clear", GuiIconResources.icon16("globe"), 18f, tr("gui.panel.world.clear"), null, false)) GuiEditorPackets.world("weather", "clear");
        ImGui.sameLine(0, 2f);
        if (iconTile("##wl_rain", GuiIconResources.icon16("droplet"), 18f, tr("gui.panel.world.rain"), null, false)) GuiEditorPackets.world("weather", "rain");

        ImGui.setNextItemWidth(Math.max(80f, ImGui.getContentRegionAvail().x));
        ImGui.inputTextWithHint("##wr_filter", tr("gui.panel.world.rule_search"), worldRuleFilter);
        String q = worldRuleFilter.get().toLowerCase(Locale.ROOT);
        for (Map.Entry<String, String> e : WorldRuleStore.snapshot().entrySet()) {
            if (!q.isEmpty() && !(e.getKey() + " " + ruleName(e.getKey())).toLowerCase(Locale.ROOT).contains(q)) continue;
            String val = e.getValue();
            if ("true".equals(val) || "false".equals(val)) {
                boolean on = "true".equals(val);
                if (ruleRow("##rule_", e.getKey(), on)) {
                    setBooleanRule(e.getKey(), !on);
                }
                drawRulePinContextMenu(st, e.getKey());
            } else {
                try {
                    int curNum = Integer.parseInt(val);
                    int maxBound = Math.max(1000, Math.abs(curNum) * 2);
                    drawRuleNumber(e.getKey(), curNum, 0, maxBound);
                } catch (NumberFormatException nfe) {
                    ImGuiWidgets.note(txt(e.getKey() + " = " + val));
                }
            }
        }
    }

    /** A game rule by its name in the player's language; the word a command takes is in the tooltip. */
    private static boolean ruleRow(String id, String rule, boolean on) {
        boolean clicked = toggleSwitchRow(id + rule, ruleName(rule), on);
        if (ImGui.isItemHovered()) ImGuiWidgets.tooltip(ruleName(rule), "/gamerule " + rule);
        return clicked;
    }

    private static void drawRuleToggleList(EditorState st, String... rules) {
        for (String rule : rules) {
            boolean on = Boolean.TRUE.equals(WorldRuleStore.on(rule));
            if (ruleRow("##det_", rule, on)) {
                setBooleanRule(rule, !on);
            }
            drawRulePinContextMenu(st, rule);
        }
    }

    private static void drawRuleNumber(String rule, int fallback, int min, int max) {
        Integer cur = WorldRuleStore.number(rule);
        ImInt val = new ImInt(Math.max(min, Math.min(max, cur != null ? cur : fallback)));
        if (ImGuiWidgets.numberRow("rule_" + rule, ruleName(rule), val, min, max)) {
            String v = String.valueOf(val.get());
            WorldRuleStore.assume(rule, v);
            GuiEditorPackets.world("gamerule", rule + " " + v);
        }
    }

    private static void setBooleanRule(String rule, boolean next) {
        String val = next ? "true" : "false";
        WorldRuleStore.assume(rule, val);
        GuiEditorPackets.world("gamerule", rule + " " + val);
    }

    private static String spotIcon(String spotId) {
        return switch (spotId) {
            case "regen" -> "regen";
            case "invuln" -> "person";
            case "insomnia" -> "winged_block";
            case "fall" -> "fall";
            case "drown" -> "droplet";
            case "freeze" -> "snowflake";
            case "fire_dmg", "fire_tick", "lava" -> "sparkles";
            case "trample", "vines", "vines2" -> "rule_growth";
            case "keep" -> "chest";
            case "pearl" -> "globe";
            case "gravity" -> "gravity";
            case "arrow" -> "target_ray";
            case "creeper", "grief", "loot" -> "rule_mobs";
            case "drops" -> "cracked_block";
            case "cart" -> "blocks";
            case "water" -> "pour_bucket";
            case "craft" -> "tools";
            case "respawn" -> "spawn";
            default -> "command";
        };
    }

    private void drawMonitoringPanel(Set<String> visibleControlIds, Predicate<String> invokeAction) {
        JobListStore.requestIfStale(500);
        ImGui.textUnformatted(tr("gui.panel.monitoring.stats", JobListStore.tps(), JobListStore.waiting()));
        List<JobListStore.Job> jobs = JobListStore.jobs();
        if (jobs.isEmpty()) {
            ImGuiWidgets.note(tr("gui.panel.monitoring.empty"));
            return;
        }
        for (var job : jobs) {
            String btnId = "jobs.item.toggle." + job.number();
            visibleControlIds.add(btnId);
            float frac = Math.max(0f, Math.min(1f, job.percent() / 100.0f));
            ImGui.textUnformatted(ImGuiWidgets.wrapped(txt("#" + job.number() + " " + job.name()), ImGui.getContentRegionAvailX()));
            float rowX = ImGui.getCursorPosX(), rowY = ImGui.getCursorPosY();
            float rowW = Math.max(110f, ImGui.getContentRegionAvailX());
            ImGui.setCursorPosY(rowY + 6f);
            ImGui.progressBar(frac, rowW - 60f, 8f, "");
            ImGui.sameLine(0, 4f);
            ImGui.setCursorPosY(rowY + 3f);
            ImGui.textUnformatted(txt(job.percent() + "%"));
            ImGui.sameLine(0, 0f);
            ImGui.setCursorPosX(rowX + rowW - 20f);
            ImGui.setCursorPosY(rowY);
            if (iconTile("##" + btnId,
                GuiIconResources.icon16(job.paused() ? "play" : "pause"), 20f,
                tr(job.paused() ? "gui.panel.monitoring.resume" : "gui.panel.monitoring.pause"), null, !job.paused())) {
                invokeAction.test(btnId);
            }
        }
    }

    /** One turn of the talk: what the user asked on a tinted ground, answers plain, notices muted, failures in the danger colour. */
    private static void drawAiMessage(AiChatMessage msg) {
        String said = msg.content == null ? "" : msg.content;
        boolean asked = msg.role == AiChatMessage.Role.USER;
        if (asked) {
            float w = ImGui.getContentRegionAvailX();
            String shown = ImGuiWidgets.wrapped(txt(said), w - 10f);
            float h = ImGui.calcTextSize(shown).y + 6f;
            ImVec2 p = ImGui.getCursorScreenPos();
            ImGui.getWindowDrawList().addRectFilled(p.x, p.y, p.x + w, p.y + h,
                ImGuiThemeBridge.abgr(EditorStyle.get(EditorStyle.Token.PILL_BG)), 3f);
            ImGui.getWindowDrawList().addText(p.x + 5f, p.y + 3f, ImGui.getColorU32(ImGuiCol.Text), shown);
            ImGui.dummy(w, h);
        } else if (msg.isError) {
            ImGui.pushStyleColor(ImGuiCol.Text, ImGuiThemeBridge.abgr(EditorStyle.semanticDangerText()));
            ImGuiWidgets.paragraph(txt(said));
            ImGui.popStyleColor();
        } else if (msg.isThinking || msg.role == AiChatMessage.Role.SYSTEM) {
            if (!said.isEmpty()) ImGuiWidgets.note(txt(said));
        } else if (!said.isEmpty()) {
            ImGuiWidgets.paragraph(txt(said));
        }
        if (msg.hasStatus()) ImGuiWidgets.note(txt(msg.statusText));
        for (int i = 0; msg.commands != null && i < msg.commands.size(); i++) {
            String command = msg.commands.get(i);
            if (ImGuiWidgets.listRow(command, "##ai_cmd_" + msg.jobId + "_" + i, false)) {
                MinecraftClient.getInstance().keyboard.setClipboard(command);
                EditorState.get().showToast(tr("gui.toast.copied", command), false);
            }
            if (ImGui.isItemHovered()) ImGuiWidgets.tooltip(command, tr("gui.status.cmd_copy_tip"));
        }
        ImGui.dummy(0f, 4f);
    }

    private void drawAiPanel() {
        AiSessionManager ai = AiSessionManager.getInstance();
        float availH = Math.max(80f, ImGui.getContentRegionAvail().y - 34f);
        if (ImGui.beginChild("##ai_hist", 0f, availH, false)) {
            if (ai.getMessages().isEmpty()) ImGuiWidgets.note(tr("gui.panel.ai.welcome"));
            for (AiChatMessage msg : ai.getMessages()) drawAiMessage(msg);
        }
        ImGuiFit.endChild();

        float inputW = Math.max(60f, ImGui.getContentRegionAvail().x - 52f);
        ImGui.setNextItemWidth(inputW);
        ImGui.inputTextWithHint("##ai_in", tr("gui.ai.placeholder"), aiInput);
        ImGui.sameLine(0, 4f);
        if (iconTile("##ai_send", GuiIconResources.icon16("play"), 20f, tr("gui.panel.ai.send"), null, ai.isProcessing())) {
            String prompt = aiInput.get().trim();
            if (!prompt.isEmpty()) {
                ai.submitPrompt(prompt);
                aiInput.set("");
            }
        }
        ImGui.sameLine(0, 4f);
        if (iconTile("##ai_clr", GuiIconResources.icon16("trash"), 20f, tr("gui.panel.ai.clear_chat"), null, false)) {
            ai.clearHistory();
        }
    }

    private static String worldSliceKey(String detail) {
        if (detail == null) return "gui.panel.world.header";
        return switch (detail) {
            case "steve" -> "gui.panel.world.slice.steve";
            case "bed" -> "gui.panel.world.slice.bed";
            case "farm", "ticks" -> "gui.panel.world.slice.ticks";
            case "mobs" -> "gui.panel.world.slice.mobs";
            case "server" -> "gui.panel.world.slice.server";
            case "clock" -> "gui.panel.world.slice.clock";
            case "snow" -> "gui.panel.world.slice.snow";
            default -> "gui.panel.world.header";
        };
    }
}
