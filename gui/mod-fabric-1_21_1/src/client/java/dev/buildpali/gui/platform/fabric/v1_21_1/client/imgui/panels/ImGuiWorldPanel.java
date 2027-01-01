package dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels;

import dev.buildpali.gui.integration.GuiEditorPackets;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.ImGuiSceneFramebuffer;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiRightPanels.WorldViewMode;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.EditorScreenId;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.GuiIconResources;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.WorldRuleStore;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.SliceLayout;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.TimeDialCanvas;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.TimeDialMath;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.WorldSliceCanvas;
import imgui.ImGui;
import imgui.ImVec2;
import imgui.flag.ImGuiKey;
import imgui.type.ImInt;
import imgui.type.ImString;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.text.Text;

import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.actionTile;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.editableIntBox;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.iconTile;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.toggleSwitchRow;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.tr;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.txt;

/**
 * Renders the World dock panel's interactive diorama, clock dial, icon grid, and searchable gamerule list.
 * <p>Parts: offscreen FBO rendering for slice and dial · interactive canvas hit and focus handling ·
 * detail drawers, icon grid, and searchable gamerule list · rule naming and icon mapping
 */
public final class ImGuiWorldPanel {

    private static final Map<String, String> DETAIL_OF = Map.of(
        "bed", "bed",
        "ticks", "farm",
        "snow", "farm",
        "steve", "steve",
        "mobs", "mobs",
        "server", "server"
    );

    private final ImString worldRuleFilter = new ImString("", 64);
    private final ImGuiSceneFramebuffer worldSceneFbo = new ImGuiSceneFramebuffer();

    private WorldViewMode worldViewMode = WorldViewMode.INTERACTIVE;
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

    void draw(EditorState st, Set<String> visibleControlIds) {
        if (!rulesRequested) {
            rulesRequested = true;
            GuiEditorPackets.world("rules", "");
        }

        String[] modes = {WorldViewMode.INTERACTIVE.name(), WorldViewMode.ICON.name(), WorldViewMode.LIST.name()};
        String picked = ImGuiWidgets.choice("world_mode", modes, worldViewMode.name(),
            m -> tr("gui.panel.world.mode." + m.toLowerCase(Locale.ROOT)));
        if (picked != null) worldViewMode = WorldViewMode.valueOf(picked);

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
        drawTimeAndWeather();

        ImGui.spacing();
        int idx = 0;
        Set<String> shown = new HashSet<>();
        for (SliceLayout.Spot s : SliceLayout.SPOTS) {
            // the scene shows some rules in two places; here one tile is enough
            if (s.drawer() || !shown.add(s.what())) continue;
            if (idx > 0) ImGui.sameLine(0, 4f);
            boolean on = Boolean.TRUE.equals(WorldRuleStore.on(s.what()));
            String title = Text.translatable(WorldSliceCanvas.labelKey(s)).getString();
            String state = tr(on ? "gui.common.on" : "gui.common.off");
            if (actionTile("##wir_" + s.id() + "_" + idx, GuiIconResources.icon16(spotIcon(s.id())),
                title, state, on)) {
                setBooleanRule(s.what(), !on);
            }
            ImGuiQuickBar.drawRulePinContextMenu(st, s.what());
            idx++;
        }
    }

    private static void drawTimeAndWeather() {
        String[][] acts = {
            {"sun", "gui.panel.world.sunrise", "time", "1000"}, {"light_bulb", "gui.panel.world.noon", "time", "6000"},
            {"star", "gui.panel.world.midnight", "time", "13000"}, {"globe", "gui.panel.world.clear", "weather", "clear"},
            {"droplet", "gui.panel.world.rain", "weather", "rain"}, {"snowflake", "gui.panel.world.thunder", "weather", "thunder"}
        };
        for (int i = 0; i < acts.length; i++) {
            if (i % 3 != 0) ImGui.sameLine(0, 2f);
            String[] a = acts[i];
            if (actionTile("##wt_" + a[3], GuiIconResources.icon16(a[0]), tr(a[1]),
                ("time".equals(a[2]) ? "/time set " : "/weather ") + a[3], false)) {
                GuiEditorPackets.world(a[2], a[3]);
            }
        }
    }

    private void drawWorldListMode(EditorState st) {
        MinecraftClient mc = MinecraftClient.getInstance();
        String clk = mc != null && mc.world != null ? TimeDialMath.clock(mc.world.getTimeOfDay()) : "12:00";
        ImGui.textUnformatted(tr("gui.panel.world.time_fmt", clk));
        drawTimeAndWeather();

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
                ImGuiQuickBar.drawRulePinContextMenu(st, e.getKey());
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
            ImGuiQuickBar.drawRulePinContextMenu(st, rule);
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

    static void setBooleanRule(String rule, boolean next) {
        String val = next ? "true" : "false";
        WorldRuleStore.assume(rule, val);
        GuiEditorPackets.world("gamerule", rule + " " + val);
    }

    static String ruleName(String rule) {
        for (SliceLayout.Spot s : SliceLayout.SPOTS) {
            if (!s.drawer() && rule.equals(s.what())) {
                return Text.translatable(WorldSliceCanvas.labelKey(s)).getString();
            }
        }
        String key = "gamerule." + rule;
        String t = Text.translatable(key).getString();
        return key.equals(t) ? rule : t;
    }

    static String quickRuleIcon(String rule) {
        for (SliceLayout.Spot s : SliceLayout.SPOTS) {
            if (!s.drawer() && rule.equals(s.what())) {
                return spotIcon(s.id());
            }
        }
        return "globe";
    }

    static String spotIcon(String spotId) {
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
