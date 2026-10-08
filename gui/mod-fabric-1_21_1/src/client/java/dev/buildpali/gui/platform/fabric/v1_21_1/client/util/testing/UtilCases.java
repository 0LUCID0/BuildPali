package dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.RuleTileGrid;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.WorldSlice;
import net.minecraft.server.MinecraftServer;

import dev.buildpali.gui.integration.SystemCommandHelper;
import dev.buildpali.gui.integration.GuiEditorPackets;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliOwoMainScreen;
import net.minecraft.util.math.BlockPos;
import java.io.File;
import java.nio.file.Files;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.DockablePanel;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.JobListStore;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.WorldRuleStore;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.LeverComponent;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.TimeDial;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.view.panels.WorldPanelView;
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.block.FenceBlock;
import net.minecraft.block.RedstoneLampBlock;
import net.minecraft.block.ScaffoldingBlock;
import net.minecraft.entity.Entity;
import net.minecraft.entity.FallingBlockEntity;
import net.minecraft.entity.ItemEntity;
import net.minecraft.registry.Registries;
import net.minecraft.text.Text;
import net.minecraft.util.math.Box;
import net.minecraft.world.GameRules;
import net.minecraft.world.LightType;
import java.util.List;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.EditorInteractionTestHarness.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessFiles.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessLight.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessPlayer.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessUi.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessWorld.*;

/**
 * Editor harness cases: Util and sys commands, jobs, world rules and sync.
 * <p>Cases are defined here and run in {@link EditorInteractionTestHarness#RUN_ORDER}; order matters (an
 * undo reaches two steps past its own edits, and some cases consume what the one before left).</p>
 */
final class UtilCases {

    private UtilCases() {}

    static int rulesPressed = 0;
    static String jobsSeen = "";
    static int jobsWait;
    static boolean jobsModalShowsResume = false;
    static String jobsQueuedSeen = "";
    static boolean worldNotesBefore;
    static String worldGameTimeSeen = "";
    static String worldLeverSeen = "";
    /** world.properties_panel's saved view (for its two-button row). */
    static final String WORLD_VIEW = "bp_harness_view";
    static boolean jobsQueuedIssued = false;
    static long rulesVersionAtAct = 0;
    /** world.block_rules: each World-panel lever's label key and the side it is flipped to. */
    static final String[][] RULE_LEVERS = {
        {"doTileDrops", "false"}, {"buildpaliDoBlockGravity", "false"},
        {"buildpaliDoTrampleFarmland", "false"}, {"buildpaliPlayerInvulnerability", "true"}};
    static int rulesTicks;
    static final String[] SLICE_RULES = {"keepInventory", "fallDamage", "doInsomnia", "doMobLoot", "doVinesSpread"};
    static final java.util.Map<String, Boolean> sliceBefore = new java.util.HashMap<>();
    static int sliceTicks;
    static int mobCrammingBefore, mobTicks, mobStep, mobAt;
    static boolean mobPatrolBefore;
    static String mobSeen = "";
    static final java.util.Map<String, Integer> farmBefore = new java.util.HashMap<>();
    static int farmTicks, farmStep, farmAt;
    static String farmSeen = "";
    static final java.util.Map<String, Integer> bedBefore = new java.util.HashMap<>();
    static int bedTicks, bedStep, bedAt;
    static String bedSeen = "";
    static int skyTicks, skyStep, skyAt;
    static String skySeen = "";
    static String sliceSeen = "";

    /** The cross-section's thing that flips {@code rule} (its id), or "". */
    static String spotId(String rule) {
        var spot = WorldSlice.spotForRule(rule);
        return spot == null ? "" : spot.id();
    }
    static boolean rulesClicked;
    static String rulesSeen = "";
    static int capTicks, capClicks;
    static boolean capBefore;
    static String capSeen = "";
    /** util.timeout_stops_generate: gold after the timed-out generate. */
    static int timeoutGoldBefore = -1;

    /** util.setlight_undo: the probe's light at each stage. */
    static String lightBefore = "?/?";
    static String lightSet = "?";
    static String lightUndone = "?";
    static String lightRemoved = "?";
    static String lightRestored = "?";

    /** util.perf_side_effects: the stepper, ticks waited in a stage, and the two light readings. */
    static int perfStep = 0;
    static int perfLightOff = -1;
    static int perfLightDelayed = -1;

    /** util.confirm_over_limit: the stepper, and whether the set was held before the confirm. */
    static int confirmStep = 0;
    static boolean confirmHeld = false;
    static boolean rulesInvulnBefore = true;
    static int rulesDrops = -1;

    /** util.pregen: the spot this run pre-generates, and whether its region file was there before. */
    static BlockPos pregenAt = BlockPos.ORIGIN;
    static boolean pregenFileBefore = false;
    static int pregenWait = 0;

    /** The world's region file holding {@link #pregenAt}, or null if the save path can't be had. */
    static java.io.File pregenRegionFile() {
        java.nio.file.Path save = onServer(sv -> sv.getSavePath(net.minecraft.util.WorldSavePath.ROOT), null);
        if (save == null) return null;
        int rx = (pregenAt.getX() >> 4) >> 5, rz = (pregenAt.getZ() >> 4) >> 5;
        return save.resolve("region").resolve("r." + rx + "." + rz + ".mca").toFile();
    }

    /** The owo button on the editor screen whose label is {@code label}, or null. */
    /** A boolean game rule by name (BuildPali's own rules aren't reachable from the gui module's classes). */
    static boolean ruleOn(MinecraftServer sv, String name) {
        return sv.getOverworld().getGameRules().getBoolean(
            new GameRules.Key<>(name, GameRules.Category.MISC));
    }

    /** Scroll the panel that holds {@code widget} until it shows (for a screenshot); null: nothing. */
    /**
     * Whether point {@code p} of {@code c} (relative) is inside the visible part of the scroll area around it: a
     * click there reaches it. A scroll asked for in the tick a panel was rebuilt can be lost, so cases ask again
     * until this holds.
     */
    static boolean inView(io.wispforest.owo.ui.core.Component c, int[] p) {
        if (c == null || p == null) return false;
        for (var q = c.parent(); q != null; q = q.parent()) {
            if (q instanceof io.wispforest.owo.ui.container.ScrollContainer<?> sc) return sc.isInBoundingBox(c.x() + p[0], c.y() + p[1]);
        }
        return true;
    }

    /**
     * Scrolls the panel {@code c} is in back to its top (to its first child). scrollIntoView moves as little as it
     * can, so for something taller than the dock (a detail screen) it can leave its top cut off when the panel was
     * scrolled down by an earlier case.
     */
    static void scrollToTop(Object widget) {
        if (!(widget instanceof io.wispforest.owo.ui.core.Component c)) return;
        for (var p = c.parent(); p != null; p = p.parent()) {
            if (p instanceof io.wispforest.owo.ui.container.ScrollContainer<?> sc) {
                if (!sc.children().isEmpty() && sc.children().get(0) instanceof io.wispforest.owo.ui.core.ParentComponent inner
                        && !inner.children().isEmpty()) sc.scrollTo(inner.children().get(0));
                return;
            }
        }
    }

    /**
     * Scrolls the panel {@code c} is in so point {@code p} (relative to {@code c}) sits in its middle: for a thing
     * inside something taller than the dock (the world picture), where scrollIntoView stops at the top's edge.
     */
    static void scrollPointIntoView(Object widget, int[] p) {
        if (!(widget instanceof io.wispforest.owo.ui.core.Component c) || p == null) return;
        for (var q = c.parent(); q != null; q = q.parent()) {
            if (q instanceof io.wispforest.owo.ui.container.ScrollContainer<?> sc) {
                int inContent = c.y() + p[1] - sc.child().y();
                // scrollTo(double) takes a fraction of the container's maxScroll (protected), not pixels
                int max;
                try {
                    var f = io.wispforest.owo.ui.container.ScrollContainer.class.getDeclaredField("maxScroll");
                    f.setAccessible(true);
                    max = f.getInt(sc);
                } catch (ReflectiveOperationException e) {
                    sc.scrollTo(c);
                    return;
                }
                if (max > 0) sc.scrollTo(Math.max(0, Math.min(1, (inContent - sc.height() / 2.0) / max)));
                return;
            }
        }
    }

    static void scrollIntoView(Object widget) {
        if (!(widget instanceof io.wispforest.owo.ui.core.Component c)) return;
        for (var p = c.parent(); p != null; p = p.parent()) {
            if (p instanceof io.wispforest.owo.ui.container.ScrollContainer<?> sc) {
                sc.scrollTo(c);
                return;
            }
        }
    }

    static String describe(io.wispforest.owo.ui.component.ButtonComponent b) {
        return b == null ? "missing" : "(" + b.getX() + "," + b.getY() + " " + b.getWidth() + "w)";
    }

    /** This player's side effects on the integrated server (SideEffects.describe()), or "?". */
    static String serverSideEffects() {
        try {
            Object s = Class.forName("dev.buildpali.core.platform.fabric.v1_21_1.util.SideEffects")
                    .getMethod("of", String.class).invoke(null, MC.player.getUuidAsString());
            return (String) s.getClass().getMethod("describe").invoke(s);
        } catch (Throwable t) {
            return "?";
        }
    }

    /** world.properties_panel: the time before it, and whether it opened the right dock. */
    static long worldTimeBefore = 0L;
    static boolean worldCycleBefore = true;
    static boolean worldWeatherCycleBefore = true;
    static boolean worldKeepInvBefore = false;
    static int worldTickSpeedBefore = 3;
    static boolean worldFireBefore = true;
    /** The server's time after the panel's noon, and what dragging the time dial did. */
    static long worldNoonSeen = -1L;
    static String worldDialSeen = "";
    static int tickBoxTicks, tickBoxResizesBefore;
    static java.util.Set<String> tickBoxBounds = new java.util.LinkedHashSet<>();
    static java.util.Set<String> tickBoxTexts = new java.util.HashSet<>();

    /**
     * Winds the time dial the way a mouse does, through the screen's root (click focus, drags, let go): pressed at
     * time of day {@code fromTod}, then {@code steps} drags of {@code stepTicks} round the ring (negative = back).
     */
    static String windDial(TimeDial dial, int fromTod, int steps, int stepTicks) {
        var root = uiRoot();
        if (root == null) return "no screen";
        int[] p = dial.pointFor(fromTod);
        double px = dial.x() + p[0], py = dial.y() + p[1];
        boolean down = root.onMouseDown(px, py, 0);
        long pressed = dial.shownTime();
        int tod = fromTod;
        for (int i = 0; i < steps; i++) {
            tod = Math.floorMod(tod + stepTicks, 24000);
            int[] q = dial.pointFor(tod);
            double qx = dial.x() + q[0], qy = dial.y() + q[1];
            root.onMouseDrag(qx, qy, qx - px, qy - py, 0);
            px = qx;
            py = qy;
        }
        long end = dial.shownTime();
        root.onMouseUp(px, py, 0);
        return "press taken " + down + " at " + pressed + ", " + (end == 0 ? "held at 0" : "wound to " + end)
            + ", let go at " + dial.shownTime();
    }

    /** A click (press and release) through the screen's root at {@code p}, relative to {@code c}. */
    static void clickOn(io.wispforest.owo.ui.core.Component c, int[] p) {
        var root = uiRoot();
        if (root == null) return;
        root.onMouseDown(c.x() + p[0], c.y() + p[1], 0);
        root.onMouseUp(c.x() + p[0], c.y() + p[1], 0);
    }

    static io.wispforest.owo.ui.component.TextBoxComponent textBoxById(String id) {
        var found = findById(io.wispforest.owo.ui.core.Component.class, id);
        return found instanceof io.wispforest.owo.ui.component.TextBoxComponent t ? t : null;
    }

    /** Clicks {@code box} through the root (focus), puts {@code text} in it and presses Enter; whether it had focus. */
    static boolean typeInto(io.wispforest.owo.ui.core.ParentComponent root,
                            io.wispforest.owo.ui.component.TextBoxComponent box, String text) {
        var c = (io.wispforest.owo.ui.core.Component) (Object) box;
        double x = c.x() + c.width() / 2.0, y = c.y() + c.height() / 2.0;
        root.onMouseDown(x, y, 0);
        root.onMouseUp(x, y, 0);
        boolean focused = box.isFocused();
        box.text(text);
        root.onKeyPress(org.lwjgl.glfw.GLFW.GLFW_KEY_ENTER, 0, 0);
        return focused;
    }

    static void add(List<Case> CASES) {
        // 9i) S2C 선택영역 동기화 — 서버에서만 바뀐 선택이 클라 EditorState 에 반영되는지.
        //     selectPos 는 클라에도 직접 쓰므로, 서버만 바꾸는 expand 로 확인해야 한다.
        //     (이 경로는 core 클라 리시버의 리플렉션 패키지명이 틀려서 조용히 죽어 있었다.)
        CASES.add(new Case("sync.selection_s2c", 18,
            () -> selRegion(18, 1, 3),                      // pos1=min+1, pos2=min+4
            () -> GuiEditorPackets.op("expand", 3, "up"),   // 서버에서만 위로 3 확장
            () -> {
                var st = EditorState.get();
                if (st.selectionPos1 == null || st.selectionPos2 == null) return "FAIL no client selection";
                int maxY = Math.max(st.selectionPos1.getY(), st.selectionPos2.getY());
                int expected = regionMin(18).getY() + 4 + 3;
                return (maxY == expected)
                    ? "PASS client selection followed server expand (maxY=" + maxY + ")"
                    : "FAIL maxY=" + maxY + " expected " + expected + " (S2C selection sync dead?)";
            }, 1));

        // 9m) util drain — 물을 실제로 없애는지 (명령이 "성공"만 하는 게 아니라 효과가 있는지).
        //     util 계열은 플레이어 기준이라 해당 영역으로 이동시킨 뒤 실행한다.
        //     물은 유리 껍질 안에 가둔다: 허공에 놓은 물은 물리로 선택영역 밖까지 흘러 나가고,
        //     drain 이 그 흐른 물까지 지운 걸 undo 가 되살리면 원천 없는 물이 남는다
        //     (WorldEdit 의 //set water 도 같다 — 편집기 문제가 아니라 유체 물리).
        CASES.add(new Case("util.drain", 23,
            () -> { selRegion(23, 2, 4); GuiEditorPackets.op("set", "glass"); },           // 5^3 shell
            () -> {
                selRegion(23, 3, 2);                                                        // 3^3 inside
                GuiEditorPackets.op("set", "water");
                teleportTo(regionMin(23).add(4, 8, 4));
            },
            () -> runCommand("util drain 6"),
            () -> {
                int water = countOf(MC, 23, "minecraft:water");
                int glass = countOf(MC, 23, "minecraft:glass");
                return (water == 0 && glass == 98) ? "PASS water drained to 0, glass shell (98) untouched"
                                    : "FAIL water=" + water + " glass=" + glass + " (expected 0 / 98)";
            }, 3));

        // 9n) util replacenear — stone 을 dirt 로 실제 치환하는지
        CASES.add(new Case("util.replacenear", 24,
            () -> { selRegion(24, 3, 3); GuiEditorPackets.op("set", "stone"); },
            () -> teleportTo(regionMin(24).add(5, 5, 5)),
            () -> runCommand("util replacenear 6 stone dirt"),
            () -> {
                int stone = countOf(MC, 24, "minecraft:stone");
                int dirt = countOf(MC, 24, "minecraft:dirt");
                return (dirt > 0 && stone == 0)
                    ? "PASS stone->dirt (dirt=" + dirt + ", stone=0)"
                    : "FAIL stone=" + stone + " dirt=" + dirt;
            }, 2));

        // 9o) util removeabove — 머리 위 블록을 실제로 걷어내는지
        CASES.add(new Case("util.removeabove", 25,
            () -> { selRegion(25, 4, 2); GuiEditorPackets.op("set", "stone"); },
            () -> teleportTo(regionMin(25).add(5, 1, 5)),
            () -> runCommand("util removeabove 4 12"),
            () -> {
                int stone = countOf(MC, 25, "minecraft:stone");
                return (stone == 0) ? "PASS ceiling removed"
                                    : "FAIL stone=" + stone + " (removeabove had no effect)";
            }, 2));

        // 월드 속성 패널 — Axiom 처럼 시간·날씨·월드 멈추기. 패널 버튼이 보내는 패킷 그대로:
        //     정오 → 비 → 해 멈춤. 게임 규칙은 전부 열렸다(op 권한: /gamerule 그대로) — keepInventory 는 바뀌고,
        //     범위 밖(randomTickSpeed 99999)·이상한 값(doFireTick=maybe)·없는 규칙·명령을 섞은 시간은 거절돼야 한다.
        //     끝나면 시간·날씨·규칙을 원래대로 돌린다.
        CASES.add(new Case("world.properties_panel", 82,
            () -> {},
            () -> {
                worldTimeBefore = onServer(server -> server.getOverworld().getTimeOfDay(), 0L);
                worldCycleBefore = onServer(server -> server.getOverworld().getGameRules().getBoolean(GameRules.DO_DAYLIGHT_CYCLE), true);
                worldWeatherCycleBefore = onServer(server -> server.getOverworld().getGameRules().getBoolean(GameRules.DO_WEATHER_CYCLE), true);
                GuiEditorPackets.world("time", "6000");
                // both running, so the dial's switches (clicked in act) stop them
                GuiEditorPackets.world("rule", "doDaylightCycle=true");
                GuiEditorPackets.world("rule", "doWeatherCycle=true");
                worldKeepInvBefore = onServer(server -> server.getOverworld().getGameRules().getBoolean(GameRules.KEEP_INVENTORY), false);
                worldTickSpeedBefore = onServer(server -> server.getOverworld().getGameRules().getInt(GameRules.RANDOM_TICK_SPEED), 3);
                worldFireBefore = onServer(server -> server.getOverworld().getGameRules().getBoolean(GameRules.DO_FIRE_TICK), true);
                GuiEditorPackets.world("rule", "keepInventory=" + !worldKeepInvBefore);   // any rule now, for an op
                GuiEditorPackets.world("rule", "randomTickSpeed=99999");   // over the cap
                GuiEditorPackets.world("rule", "doFireTick=maybe");        // not true/false
                GuiEditorPackets.world("rule", "buildpaliNoSuchRule=true");
                GuiEditorPackets.world("time", "noon; op @a");             // not a tick count
                // a saved view, so the panel has a two-button row to check ("▶ name" | delete); removed in verify
                dev.buildpali.gui.platform.fabric.v1_21_1.client.state.SavedViewStore.save(WORLD_VIEW);
                WorldPanelView.setDialOpen(true);   // the dial is folded above the picture until its sky is clicked
                if (MC.currentScreen instanceof BuildPaliOwoMainScreen scr) {
                    // activateRightPanel opens the dock (also one the layout hid); flipping the user's
                    // collapse here left it shut for the cases after
                    worldSidebarOpened = false;
                    { dev.buildpali.gui.platform.fabric.v1_21_1.client.view.panels.WorldPanelView.setDetail(null); scr.activateRightPanel(DockablePanel.PanelType.WORLD); }
                }
            },
            // the time dial, wound the way a mouse does it (click focus, drag, let go): pressed at 09:00 of day 0 and
            // wound clockwise a turn and a half, which is 39000 (day 1, 21:00), not a time of day that wrapped round;
            // then the rain icon in its corner, clicked through the root too
            () -> {
                worldNoonSeen = onServer(server -> server.getOverworld().getTimeOfDay(), -1L);
                var dial = findById(TimeDial.class, WorldPanelView.TIME_DIAL_ID);
                if (dial == null) {
                    worldDialSeen = "no time dial in the world panel";
                    return;
                }
                worldDialSeen = windDial(dial, 3000, 12, 3000);
                clickOn(dial, dial.weatherPoint(1));
                // the switches under the ring: the time stops, the weather stops changing
                clickOn(dial, dial.flowPoint(0));
                clickOn(dial, dial.flowPoint(1));
                // a lever: "show notes" flips when pressed (put back in verify). Pressed, not clicked at its place:
                // it sits below the panel's fold, where the scroll area takes no clicks
                worldNotesBefore = dev.buildpali.gui.platform.fabric.v1_21_1.client.state.AnnotationStore.isVisible();
                var lever = findButton(Text.translatable("gui.panel.notes.visible").getString());
                if (lever != null) lever.onPress();
                worldLeverSeen = lever == null ? "no notes lever"
                    : "notes lever " + worldNotesBefore + " -> "
                        + dev.buildpali.gui.platform.fabric.v1_21_1.client.state.AnnotationStore.isVisible();
            },
            () -> {
                screenshot("editor-test-world.png");
                // two-button rows: a saved view's "delete" sits beside its "▶ name" and is on screen (buttons used
                // to be pushed off the dock by an expand(100) per button); the view was saved for this in act
                var sunrise = findButton("▶ " + WORLD_VIEW);
                io.wispforest.owo.ui.component.ButtonComponent noonBtn = null;
                if (sunrise != null && ((io.wispforest.owo.ui.core.Component) (Object) sunrise).parent() instanceof
                        io.wispforest.owo.ui.core.ParentComponent row && row.children().size() > 1
                        && row.children().get(1) instanceof io.wispforest.owo.ui.component.ButtonComponent del) {
                    noonBtn = del;
                }
                dev.buildpali.gui.platform.fabric.v1_21_1.client.state.SavedViewStore.delete(WORLD_VIEW);
                boolean sideBySide = sunrise != null && noonBtn != null
                        && noonBtn.getX() >= sunrise.getX() + sunrise.getWidth() && noonBtn.getY() == sunrise.getY()
                        && noonBtn.getX() + noonBtn.getWidth() <= MC.currentScreen.width && noonBtn.getWidth() > 8;
                long tod = worldNoonSeen;
                long dialTod = onServer(server -> server.getOverworld().getTimeOfDay(), -1L);
                boolean dialSet = dialTod >= 39000 && dialTod <= 39020;   // the sun runs until the switch stops it
                boolean raining = onServer(server -> server.getOverworld().isRaining(), false);
                boolean sunStopped = !onServer(server -> server.getOverworld().getGameRules()
                        .getBoolean(GameRules.DO_DAYLIGHT_CYCLE), true);
                boolean weatherStopped = !onServer(server -> server.getOverworld().getGameRules()
                        .getBoolean(GameRules.DO_WEATHER_CYCLE), true);
                boolean keepFlipped = onServer(server -> server.getOverworld().getGameRules()
                        .getBoolean(GameRules.KEEP_INVENTORY), worldKeepInvBefore) != worldKeepInvBefore;
                boolean badRefused = onServer(server -> server.getOverworld().getGameRules().getInt(GameRules.RANDOM_TICK_SPEED), -1) == worldTickSpeedBefore
                        && onServer(server -> server.getOverworld().getGameRules().getBoolean(GameRules.DO_FIRE_TICK), !worldFireBefore) == worldFireBefore;
                GuiEditorPackets.world("rule", "keepInventory=" + worldKeepInvBefore);
                // put the world back - the sun as it was (the run keeps it stopped at noon), not always running
                GuiEditorPackets.world("rule", "doDaylightCycle=" + worldCycleBefore);
                GuiEditorPackets.world("rule", "doWeatherCycle=" + worldWeatherCycleBefore);
                GuiEditorPackets.world("weather", "clear");
                GuiEditorPackets.world("time", String.valueOf(worldTimeBefore));
                if (worldSidebarOpened
                        && MC.currentScreen instanceof BuildPaliOwoMainScreen scr) {
                    scr.toggleRightSidebarCollapse();
                }
                WorldPanelView.setDialOpen(false);
                boolean noon = tod >= 6000 && tod <= 6100;   // the sun runs until the switch stops it (a few ticks)
                boolean leverFlipped = worldLeverSeen.equals("notes lever " + worldNotesBefore + " -> " + !worldNotesBefore);
                dev.buildpali.gui.platform.fabric.v1_21_1.client.state.AnnotationStore.setVisible(worldNotesBefore);
                return (noon && raining && sunStopped && weatherStopped && keepFlipped && badRefused && sideBySide && dialSet && leverFlipped)
                    ? "PASS the world panel set noon, rain (its icon), and stopped the sun and the weather (the dial's switches);"
                        + " keepInventory changed (every rule is open to an op), out-of-range and bad values were refused;"
                        + " its two-button rows show both buttons; the time dial (" + worldDialSeen + ") set " + dialTod
                        + "; " + worldLeverSeen
                    : "FAIL timeOfDay=" + tod + " dial " + worldDialSeen + " -> " + dialTod + " " + worldLeverSeen
                        + " raining=" + raining + " sunStopped=" + sunStopped + " weatherStopped=" + weatherStopped
                        + " keepInventoryChanged=" + keepFlipped + " badValuesRefused=" + badRefused + " twoButtonRow=" + sideBySide
                        + " sunrise=" + describe(sunrise) + " noon=" + describe(noonBtn);
            }, 0));

        // 시간 다이얼의 나머지 입력 — 30000(1일차 정오)에서 반시계로 두 바퀴 감으면 0에서 멈춰야 하고(더 뒤로 안 감),
        //     시 칸의 "25"+Enter 는 거절(원래 시로 돌아감), 틱 칸 "30000"+Enter, 시 칸 "06" 과 분 칸 "30" 은 그날(1일차)의
        //     24500, 시 ▲ 와 분 ▼ 뒤엔 07:29 = 25484. 클릭과 키는 화면 루트로 보내 실제 입력과 같은 길.
        // 틱 칸은 가만히 있어야 한다 — 숫자에 폭을 맞추던 때는 자릿수가 바뀔 때마다 칸이 커졌다 줄며 옮겨 다녔고
        //     (해 표시도 함께), 0 근처에서 다이얼을 감으면 매 걸음 그랬다. 해를 돌려 9999 → 10000 을 넘기고, 이어서
        //     1500 에서 0 까지 한 틱에 한 걸음씩 감으며 매 틱 칸의 위치·폭과 크기 요청 수를 본다.
        CASES.add(new Case("world.tick_box_steady", 82,
            () -> {},
            () -> {
                worldTimeBefore = onServer(server -> server.getOverworld().getTimeOfDay(), 0L);
                worldCycleBefore = onServer(server -> server.getOverworld().getGameRules().getBoolean(GameRules.DO_DAYLIGHT_CYCLE), true);
                GuiEditorPackets.world("rule", "doDaylightCycle=true");
                GuiEditorPackets.world("time", "9960");
                WorldPanelView.setDialOpen(true);   // the dial is folded above the picture until its sky is clicked
                if (MC.currentScreen instanceof BuildPaliOwoMainScreen scr) { dev.buildpali.gui.platform.fabric.v1_21_1.client.view.panels.WorldPanelView.setDetail(null); scr.activateRightPanel(DockablePanel.PanelType.WORLD); }
                tickBoxTicks = 0;
                tickBoxBounds.clear();
                tickBoxTexts.clear();
                tickBoxResizesBefore = -1;
            },
            () -> {},
            () -> {
                var dial = findById(TimeDial.class, WorldPanelView.TIME_DIAL_ID);
                var box = textBoxById(WorldPanelView.TIME_DIAL_ID + "-ticks");
                var root = uiRoot();
                int t = tickBoxTicks++;
                if (dial == null || box == null || root == null) return t >= 60;
                if (t == 4) tickBoxResizesBefore = dial.tickResizes();   // after the panel's first fit
                if (t == 30) {                                           // the sun stopped, at 1500: wind it down
                    GuiEditorPackets.world("rule", "doDaylightCycle=false");
                    GuiEditorPackets.world("time", "1500");
                }
                if (t >= 36 && t <= 52) {                                // a drag step a tick, 1500 -> 0 and held
                    int[] q = dial.pointFor(Math.floorMod(1500 - (t - 36) * 100, 24000));
                    double qx = dial.x() + q[0], qy = dial.y() + q[1];
                    if (t == 36) root.onMouseDown(qx, qy, 0);
                    else if (t == 52) root.onMouseUp(qx, qy, 0);
                    else root.onMouseDrag(qx, qy, 0, 0, 0);
                }
                if (t >= 4) {
                    var c = (io.wispforest.owo.ui.core.Component) (Object) box;
                    tickBoxBounds.add(c.x() + "," + c.y() + " " + c.width() + "x" + c.height());
                    tickBoxTexts.add(box.getText());
                }
                if (t == 20) UiCases.grabPixels("editor-test-dial-running.png");   // the switches on, for a look
                if (t == 57) UiCases.grabPixels("editor-test-dial.png");           // the dial at 0, stopped
                return t >= 58;
            },
            () -> {
                WorldPanelView.setDialOpen(false);
                GuiEditorPackets.world("rule", "doDaylightCycle=" + worldCycleBefore);
                GuiEditorPackets.world("time", String.valueOf(worldTimeBefore));
                var dial = findById(TimeDial.class, WorldPanelView.TIME_DIAL_ID);
                int resizes = dial == null || tickBoxResizesBefore < 0 ? -1 : dial.tickResizes() - tickBoxResizesBefore;
                // both digit changes happened: 4 -> 5 while the sun ran, and 4 -> 3 -> 1 while winding
                boolean crossed = tickBoxTexts.contains("9998") || tickBoxTexts.contains("9999");
                boolean five = tickBoxTexts.stream().anyMatch(x -> x.length() == 5);
                boolean wound = tickBoxTexts.contains("900") && tickBoxTexts.contains("0");
                boolean ok = dial != null && crossed && five && wound && tickBoxBounds.size() == 1 && resizes == 0;
                return (ok ? "PASS the tick box stayed put across 9999 -> 10000 and winding 1500 -> 0: " : "FAIL ")
                    + "at " + tickBoxBounds + ", " + resizes + " resize requests, crossed 10000 " + (crossed && five)
                    + ", wound to 0 " + wound + " (" + tickBoxTexts.size() + " values)";
            }, 0));

        CASES.add(new Case("world.time_field", 82,
            () -> {},
            () -> {
                worldTimeBefore = onServer(server -> server.getOverworld().getTimeOfDay(), 0L);
                worldCycleBefore = onServer(server -> server.getOverworld().getGameRules().getBoolean(GameRules.DO_DAYLIGHT_CYCLE), true);
                GuiEditorPackets.world("rule", "doDaylightCycle=false");
                GuiEditorPackets.world("time", "30000");
                WorldPanelView.setDialOpen(true);   // the dial is folded above the picture until its sky is clicked
                if (MC.currentScreen instanceof BuildPaliOwoMainScreen scr) {
                    // activateRightPanel opens the dock (also one the layout hid); flipping the user's
                    // collapse here left it shut for the cases after
                    worldSidebarOpened = false;
                    { dev.buildpali.gui.platform.fabric.v1_21_1.client.view.panels.WorldPanelView.setDetail(null); scr.activateRightPanel(DockablePanel.PanelType.WORLD); }
                }
            },
            () -> {
                var dial = findById(TimeDial.class, WorldPanelView.TIME_DIAL_ID);
                var hourBox = textBoxById(WorldPanelView.TIME_DIAL_ID + "-hour");
                var minuteBox = textBoxById(WorldPanelView.TIME_DIAL_ID + "-minute");
                var tickBox = textBoxById(WorldPanelView.TIME_DIAL_ID + "-ticks");
                var root = uiRoot();
                if (dial == null || hourBox == null || minuteBox == null || tickBox == null || root == null) {
                    worldDialSeen = "dial " + (dial != null) + ", hour box " + (hourBox != null) + ", minute box "
                        + (minuteBox != null) + ", tick box " + (tickBox != null) + ", screen " + (root != null);
                    return;
                }
                String[] game = TimeDial.gameTimeLines();
                long gameTicks = MC.world == null ? -1 : MC.world.getTime();
                String shown = game == null ? "" : game[0].replaceAll("[^0-9]", "");
                long shownTicks = shown.isEmpty() ? -1 : Long.parseLong(shown);
                worldGameTimeSeen = game == null ? "no game time"
                    : "game time line " + (Math.abs(shownTicks - gameTicks) <= 40 ? "matches" : "is " + shownTicks + ", world " + gameTicks)
                        + (dial.gameTimeClearOfRing() ? ", clear of the ring" : ", over the ring " + java.util.Arrays.toString(dial.gameTimeBox()));
                // noon's colour: clear, rain, thunder — each darker, and greyer (the blue's lead over red shrinks)
                int[] noon = {TimeDial.skyAt(0, 0, 0, 0), TimeDial.skyAt(0, 1, 0, 0), TimeDial.skyAt(0, 1, 1, 0)};
                boolean greys = true;
                for (int k = 1; k < 3; k++) {
                    int a = noon[k - 1], b = noon[k];
                    greys &= (b & 0xFF) < (a & 0xFF) && ((b & 0xFF) - ((b >> 16) & 0xFF)) < ((a & 0xFF) - ((a >> 16) & 0xFF));
                }
                worldGameTimeSeen += greys ? "; the sky greys with rain and thunder"
                    : "; the sky doesn't grey: " + String.format("%06X %06X %06X", noon[0] & 0xFFFFFF, noon[1] & 0xFFFFFF, noon[2] & 0xFFFFFF);
                String wound = windDial(dial, 6000, 16, -3000);
                boolean focused = typeInto(root, hourBox, "25");
                String afterBad = hourBox.getText();
                typeInto(root, tickBox, "30000");
                typeInto(root, hourBox, "06");
                typeInto(root, minuteBox, "30");
                long typed = dial.shownTime();
                clickOn(dial, dial.arrowPoint(true, true));
                clickOn(dial, dial.arrowPoint(false, false));
                worldDialSeen = "wound back two turns: " + wound + "; hour box focused by the click " + focused
                    + ", after 25 it showed " + afterBad + ", after 30000, 06 and 30 " + typed + ", hour up and minute down"
                    + " -> " + dial.shownTime() + " " + TimeDial.clock(dial.shownTime());
            },
            () -> {
                WorldPanelView.setDialOpen(false);
                long now = onServer(server -> server.getOverworld().getTimeOfDay(), -1L);
                GuiEditorPackets.world("rule", "doDaylightCycle=" + worldCycleBefore);
                GuiEditorPackets.world("time", String.valueOf(worldTimeBefore));
                if (worldSidebarOpened && MC.currentScreen instanceof BuildPaliOwoMainScreen scr) {
                    scr.toggleRightSidebarCollapse();
                }
                boolean ok = now == 25484 && worldGameTimeSeen.equals("game time line matches, clear of the ring; the sky greys with rain and thunder") && worldDialSeen.contains("held at 0") && worldDialSeen.contains("focused by the click true")
                    && !worldDialSeen.contains("after 25 it showed 25") && worldDialSeen.contains("06 and 30 24500")
                    && worldDialSeen.endsWith("-> 25484 07:29");
                return (ok ? "PASS the dial's other inputs: " : "FAIL ") + worldDialSeen + "; the server's time " + now
                    + "; " + worldGameTimeSeen;
            }, 0));

        // 월드 속성: 블록과 플레이어 — Axiom 의 Block Drops / Block Gravity / Trample Farmland /
        //     Player Invulnerability. 월드 패널 레버 넷을 클릭해 규칙을 바꾸고 서버에서 결과를 본다: 흙을
        //     부숴도 아이템이 안 나오고, 공중의 모래가 그대로 있고, 10칸에서 떨어져도 농지가 흙이 안
        //     되고, 플레이어가 피해를 안 받는다. 규칙은 끝나면 원래대로 돌린다.
        //     (-PeditorTestFlag=rulesControl: 블록 규칙 버튼을 안 누른다 — 실패해야 한다)
        // 건축 보조 타일 — 레버 열 줄이 타일 격자가 됐다. 빠른 설치 타일을 화면으로 눌러 켜지고(끄고), 다시 눌러
        //     원래대로 돌아오는지 본다. 타일은 도크 아래쪽이라 먼저 스크롤해 보이게 한다.
        // 월드 단면 — 규칙마다 그림 속 사물. 상자(인벤토리 유지)·깃털(낙하 피해)·팬텀(불면증)·화약(몹 전리품)·
        //     덩굴(덩굴 번짐)을 화면으로 눌러 서버의 규칙이 바뀌는지 보고, 명령 블록을 눌러 서랍(레버 9 + 숫자 5)이
        //     열리는지 본다. 규칙은 끝나면 원래대로.
        // 하늘 시계 — 단면의 하늘이 시계다. 해를 정오에서 해질녘 자리까지 끌면 서버 시각이 12000 이 되고, 하늘 오른쪽
        //     위 비 아이콘을 누르면 비가 오고, 빈 하늘을 누르면 다이얼이 펼쳐졌다가 다시 누르면 접힌다. 끝나면 원래대로.
        CASES.add(new Case("world.sky_clock", 82,
            () -> {},
            () -> {
                worldTimeBefore = onServer(server -> server.getOverworld().getTimeOfDay(), 0L);
                worldCycleBefore = onServer(server -> server.getOverworld().getGameRules().getBoolean(GameRules.DO_DAYLIGHT_CYCLE), true);
                GuiEditorPackets.world("rule", "doDaylightCycle=false");
                GuiEditorPackets.world("time", "30000");   // noon of day 1
                WorldPanelView.setDialOpen(false);
                if (MC.currentScreen instanceof BuildPaliOwoMainScreen scr) { dev.buildpali.gui.platform.fabric.v1_21_1.client.view.panels.WorldPanelView.setDetail(null); scr.activateRightPanel(DockablePanel.PanelType.WORLD); }
                skyTicks = 0;
                skyStep = 0;
                skySeen = "";
            },
            () -> {},
            () -> {
                int t = ++skyTicks;
                var slice = findById(WorldSlice.class, WorldPanelView.SLICE_ID);
                var root = uiRoot();
                if (root == null || slice == null && skyStep != 3 && skyStep != 4) return t >= 160;
                if (skyStep == 3 || skyStep == 4) slice = null;   // the clock's screen is up: no picture to look at
                // one step at a time, each once the sky is on screen
                // the drag needs the sun on screen (at sunset it's down by the land), the clicks only the sky
                boolean seen = slice == null || inView(slice, slice.skyPoint()) && (skyStep != 0 || inView(slice, slice.sunPoint()))
                    && (skyStep != 1 || inView(slice, slice.weatherPoint(1)));
                if (!seen) {
                    if (t % 5 == 0) scrollIntoView(slice);
                    return t >= 160;
                }
                if (skyStep == 0 && t >= 8) {   // the sun, pressed where it is and dragged to sunset
                    int[] from = slice.sunPoint();
                    boolean down = root.onMouseDown(slice.x() + from[0], slice.y() + from[1], 0);
                    for (int k = 1; k <= 8; k++) {
                        int[] q = slice.sunPointAt(6000 + k * 750);
                        root.onMouseDrag(slice.x() + q[0], slice.y() + q[1], 0, 0, 0);
                    }
                    int[] to = slice.sunPointAt(12000);
                    root.onMouseUp(slice.x() + to[0], slice.y() + to[1], 0);
                    skySeen += "dragged (press " + down + ");";
                    skyStep = 1;
                    skyAt = t;
                } else if (skyStep == 1 && t >= skyAt + 10) {
                    clickOn(slice, slice.weatherPoint(1));          // rain
                    skySeen += "rain clicked;";
                    skyStep = 2;
                    skyAt = t;
                } else if (skyStep == 2 && t >= skyAt + 6) {
                    screenshot("editor-test-sky.png");              // sunset in the rain, for a look
                    clickOn(slice, slice.skyPoint());               // unfold the dial
                    skyStep = 3;
                    skyAt = t;
                } else if (skyStep == 3 && t >= skyAt + 6) {
                    var header = findById(dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.DetailHeader.class, WorldPanelView.CLOCK_HEADER_ID);
                    if (header == null || !inView(header, header.backPoint())) {
                        if (header != null && t % 5 == 0) scrollToTop(header);
                        if (header == null) {
                            skySeen += "no clock screen;";
                            skyStep = 5;
                        }
                        return t >= 160;
                    }
                    screenshot("editor-test-sky-dial.png");         // the clock's screen, in the picture's place
                    skySeen += "dial " + (findById(TimeDial.class, WorldPanelView.TIME_DIAL_ID) != null ? "unfolded" : "missing") + ";";
                    clickOn(header, header.backPoint());            // ← back to the picture
                    skyStep = 4;
                    skyAt = t;
                } else if (skyStep == 4 && t >= skyAt + 6) {
                    skySeen += "dial " + (findById(TimeDial.class, WorldPanelView.TIME_DIAL_ID) == null
                        && findById(WorldSlice.class, WorldPanelView.SLICE_ID) != null ? "folded" : "still there") + ";";
                    skyStep = 5;
                }
                return skyStep == 5 || t >= 160;
            },
            () -> {
                long tod = onServer(server -> server.getOverworld().getTimeOfDay(), -1L);
                boolean raining = onServer(server -> server.getOverworld().isRaining(), false);
                GuiEditorPackets.world("weather", "clear");
                GuiEditorPackets.world("rule", "doDaylightCycle=" + worldCycleBefore);
                GuiEditorPackets.world("time", String.valueOf(worldTimeBefore));
                WorldPanelView.setDialOpen(false);
                boolean ok = tod == 36000 && raining && skySeen.contains("dial unfolded;") && skySeen.contains("dial folded;");
                return (ok ? "PASS the sun dragged from noon to sunset set 36000 (day 1, 12000); the sky's rain icon made it rain;"
                        + " the open sky unfolded the dial and folded it again" : "FAIL time " + tod + " raining " + raining + " " + skySeen);
            }, 0));

        // 침대 세부 화면 — 단면의 침대를 누르면 그림 자리에 세부 화면이 뜬다. 스폰 반경 칸에 12+Enter, 스폰 청크 반경 ▲,
        //     팬텀(불면증) 클릭이 서버 규칙을 바꾸고, ← 를 누르면 단면이 돌아온다. 규칙은 끝나면 원래대로.
        CASES.add(new Case("world.bed_detail", 113,
            () -> {},
            () -> {
                bedBefore.clear();
                onServer(sv -> {
                    var rules = sv.getOverworld().getGameRules();
                    bedBefore.put("spawnRadius", rules.getInt(GameRules.SPAWN_RADIUS));
                    bedBefore.put("spawnChunkRadius", rules.getInt(GameRules.SPAWN_CHUNK_RADIUS));
                    bedBefore.put("doInsomnia", rules.getBoolean(GameRules.DO_INSOMNIA) ? 1 : 0);
                    return true;
                }, false);
                WorldPanelView.setDetail(null);
                if (MC.currentScreen instanceof BuildPaliOwoMainScreen scr) { dev.buildpali.gui.platform.fabric.v1_21_1.client.view.panels.WorldPanelView.setDetail(null); scr.activateRightPanel(DockablePanel.PanelType.WORLD); }
                bedTicks = 0;
                bedStep = 0;
                bedSeen = "";
            },
            () -> {},
            () -> {
                int t = ++bedTicks;
                var root = uiRoot();
                if (root == null) return t >= 160;
                var slice = findById(WorldSlice.class, WorldPanelView.SLICE_ID);
                var screen = findById(dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.DetailScreen.class, WorldPanelView.DETAIL_ID);
                if (bedStep == 0) {   // the bed in the picture
                    if (slice == null || !inView(slice, slice.spotPoint("bed"))) {
                        if (t % 5 == 0) scrollPointIntoView(slice, slice == null ? null : slice.spotPoint("bed"));
                        if (t == 158) screenshot("editor-test-bed-stuck.png");
                        if (t == 159) bedSeen += "bed never on screen (picture " + (slice == null ? "missing" : "at " + slice.x() + "," + slice.y()
                            + " " + slice.width() + "x" + slice.height()) + ", detail " + (screen != null) + ");";
                        return t >= 160;
                    }
                    clickOn(slice, slice.spotPoint("bed"));
                    bedStep = 1;
                    bedAt = t;
                } else if (bedStep == 1 && t >= bedAt + 4) {
                    var box = textBoxById(WorldPanelView.DETAIL_ID + "-spawnRadius");
                    if (screen == null || box == null) {
                        bedSeen += "no detail screen;";
                        return true;
                    }
                    if (!inView(screen, screen.arrowPoint("spawnChunkRadius", true)) || !inView(screen, screen.togglePoint("insomnia"))) {
                        if (t % 5 == 0) scrollToTop(screen);
                        if (t == 159) bedSeen += "the screen's boxes never on screen;";
                        return t >= 160;
                    }
                    // every rule reached the client (the payload held 32, which cut off the "s" rules)
                    var chunkBox = textBoxById(WorldPanelView.DETAIL_ID + "-spawnChunkRadius");
                    if (chunkBox == null || chunkBox.getText().isEmpty()) bedSeen += "the spawn chunk box was empty;";
                    typeInto(root, box, "12");
                    clickOn(screen, screen.arrowPoint("spawnChunkRadius", true));
                    clickOn(screen, screen.togglePoint("insomnia"));
                    bedSeen += "typed, stepped, toggled;";
                    bedStep = 2;
                    bedAt = t;
                } else if (bedStep == 2 && t >= bedAt + 10) {
                    if (screen == null || !inView(screen, screen.backPoint())) {
                        if (t % 5 == 0) scrollToTop(screen);
                        return t >= 160;
                    }
                    screenshot("editor-test-bed.png");   // the bed's screen after the changes, for a look
                    clickOn(screen, screen.backPoint());
                    bedStep = 3;
                    bedAt = t;
                } else if (bedStep == 3 && t >= bedAt + 4) {
                    bedSeen += (slice != null && screen == null ? "picture back;" : "still the screen;");
                    return true;
                }
                return t >= 160;
            },
            () -> {
                int radius = onServer(sv -> sv.getOverworld().getGameRules().getInt(GameRules.SPAWN_RADIUS), -1);
                int chunks = onServer(sv -> sv.getOverworld().getGameRules().getInt(GameRules.SPAWN_CHUNK_RADIUS), -1);
                boolean insomnia = onServer(sv -> sv.getOverworld().getGameRules().getBoolean(GameRules.DO_INSOMNIA), false);
                int chunksBefore = bedBefore.getOrDefault("spawnChunkRadius", 2);
                boolean insomniaBefore = bedBefore.getOrDefault("doInsomnia", 1) == 1;
                GuiEditorPackets.world("rule", "spawnRadius=" + bedBefore.getOrDefault("spawnRadius", 10));
                GuiEditorPackets.world("rule", "spawnChunkRadius=" + chunksBefore);
                GuiEditorPackets.world("rule", "doInsomnia=" + insomniaBefore);
                WorldPanelView.setDetail(null);
                boolean ok = !bedSeen.contains("empty") && radius == 12 && chunks == chunksBefore + 1 && insomnia != insomniaBefore && bedSeen.endsWith("picture back;");
                return (ok ? "PASS the bed's screen: 12 typed set the spawn radius, ▲ took the spawn chunks to " + chunks
                        + ", the phantom flipped insomnia, and ← brought the picture back"
                        : "FAIL radius " + radius + " chunks " + chunksBefore + "->" + chunks + " insomnia " + insomniaBefore + "->" + insomnia + " " + bedSeen);
            }, 0));

        // 경작지 세부 화면 — 단면의 경작지를 누르면 밭 화면이 뜬다. 랜덤 틱 속도 칸에 30+Enter, 눈 쌓임 ▲, 덩굴 클릭이
        //     서버 규칙을 바꾸고, ← 뒤 단면의 눈을 누르면 같은 화면이 뜬다. 규칙은 끝나면 원래대로.
        CASES.add(new Case("world.farm_detail", 113,
            () -> {},
            () -> {
                farmBefore.clear();
                onServer(sv -> {
                    var rules = sv.getOverworld().getGameRules();
                    farmBefore.put("randomTickSpeed", rules.getInt(GameRules.RANDOM_TICK_SPEED));
                    farmBefore.put("snowAccumulationHeight", rules.getInt(GameRules.SNOW_ACCUMULATION_HEIGHT));
                    farmBefore.put("doVinesSpread", rules.getBoolean(GameRules.DO_VINES_SPREAD) ? 1 : 0);
                    return true;
                }, false);
                WorldPanelView.setDetail(null);
                if (MC.currentScreen instanceof BuildPaliOwoMainScreen scr) { dev.buildpali.gui.platform.fabric.v1_21_1.client.view.panels.WorldPanelView.setDetail(null); scr.activateRightPanel(DockablePanel.PanelType.WORLD); }
                farmTicks = 0;
                farmStep = 0;
                farmSeen = "";
            },
            () -> {},
            () -> {
                int t = ++farmTicks;
                var root = uiRoot();
                if (root == null) return t >= 200;
                var slice = findById(WorldSlice.class, WorldPanelView.SLICE_ID);
                var screen = findById(dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.DetailScreen.class, WorldPanelView.DETAIL_ID);
                if (farmStep == 0 || farmStep == 3) {   // the farmland (then the snow) in the picture
                    String spot = farmStep == 0 ? "ticks" : "snow";
                    if (slice == null || !inView(slice, slice.spotPoint(spot))) {
                        if (t % 5 == 0) scrollToTop(slice);
                        return t >= 200;
                    }
                    clickOn(slice, slice.spotPoint(spot));
                    farmStep++;
                    farmAt = t;
                } else if (farmStep == 1 && t >= farmAt + 4) {
                    var box = textBoxById(WorldPanelView.DETAIL_ID + "-randomTickSpeed");
                    if (screen == null || box == null) {
                        farmSeen += "no field screen;";
                        return true;
                    }
                    if (!inView(screen, screen.arrowPoint("snowAccumulationHeight", true)) || !inView(screen, screen.togglePoint("vines"))) {
                        if (t % 5 == 0) scrollToTop(screen);
                        return t >= 200;
                    }
                    typeInto(root, box, "30");
                    clickOn(screen, screen.arrowPoint("snowAccumulationHeight", true));
                    clickOn(screen, screen.togglePoint("vines"));
                    farmSeen += "typed, stepped, toggled;";
                    farmStep = 2;
                    farmAt = t;
                } else if (farmStep == 2 && t >= farmAt + 10) {
                    if (screen == null || !inView(screen, screen.backPoint())) {
                        if (t % 5 == 0) scrollToTop(screen);
                        return t >= 200;
                    }
                    screenshot("editor-test-farm.png");   // the field after the changes, for a look
                    clickOn(screen, screen.backPoint());
                    farmStep = 3;
                    farmAt = t;
                } else if (farmStep == 4 && t >= farmAt + 4) {
                    farmSeen += (screen != null ? "the snow opened the field;" : "the snow opened nothing;");
                    if (screen != null && inView(screen, screen.backPoint())) clickOn(screen, screen.backPoint());
                    return true;
                }
                return t >= 200;
            },
            () -> {
                int speed = onServer(sv -> sv.getOverworld().getGameRules().getInt(GameRules.RANDOM_TICK_SPEED), -1);
                int snow = onServer(sv -> sv.getOverworld().getGameRules().getInt(GameRules.SNOW_ACCUMULATION_HEIGHT), -1);
                boolean vines = onServer(sv -> sv.getOverworld().getGameRules().getBoolean(GameRules.DO_VINES_SPREAD), false);
                int snowBefore = farmBefore.getOrDefault("snowAccumulationHeight", 1);
                boolean vinesBefore = farmBefore.getOrDefault("doVinesSpread", 1) == 1;
                GuiEditorPackets.world("rule", "randomTickSpeed=" + farmBefore.getOrDefault("randomTickSpeed", 3));
                GuiEditorPackets.world("rule", "snowAccumulationHeight=" + snowBefore);
                GuiEditorPackets.world("rule", "doVinesSpread=" + vinesBefore);
                WorldPanelView.setDetail(null);
                boolean ok = speed == 30 && snow == Math.min(8, snowBefore + 1) && vines != vinesBefore
                    && farmSeen.contains("the snow opened the field;");
                return (ok ? "PASS the field's screen: 30 typed set the random tick speed, ▲ took the snow to " + snow
                        + ", the vines flipped, and the snow in the picture opened the same screen"
                        : "FAIL speed " + speed + " snow " + snowBefore + "->" + snow + " vines " + vinesBefore + "->" + vines + " " + farmSeen);
            }, 0));

        // 몹 세부 화면 — 단면의 ▾(몹)를 누르면 몹 화면: 몹 밀집 칸에 30+Enter, 순찰대 생성 레버가 서버 규칙을 바꾼다.
        //     몹·명령 블록·스티브 화면을 한 장씩 찍어 둔다. 규칙은 끝나면 원래대로.
        CASES.add(new Case("world.mob_detail", 113,
            () -> {},
            () -> {
                mobCrammingBefore = onServer(sv -> sv.getOverworld().getGameRules().getInt(GameRules.MAX_ENTITY_CRAMMING), 24);
                mobPatrolBefore = onServer(sv -> sv.getOverworld().getGameRules().getBoolean(GameRules.DO_PATROL_SPAWNING), true);
                { dev.buildpali.gui.platform.fabric.v1_21_1.client.view.panels.WorldPanelView.setDetail(null); if (MC.currentScreen instanceof BuildPaliOwoMainScreen scr) scr.activateRightPanel(DockablePanel.PanelType.WORLD); }
                mobTicks = 0;
                mobStep = 0;
                mobSeen = "";
            },
            () -> {},
            () -> {
                int t = ++mobTicks;
                var root = uiRoot();
                if (root == null) return t >= 240;
                var slice = findById(WorldSlice.class, WorldPanelView.SLICE_ID);
                var screen = findById(dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.DetailScreen.class, WorldPanelView.DETAIL_ID);
                if (mobStep == 0) {   // the mob mark in the picture
                    if (slice == null || !inView(slice, slice.spotPoint("mobs"))) {
                        if (t % 5 == 0) scrollPointIntoView(slice, slice == null ? null : slice.spotPoint("mobs"));
                        return t >= 240;
                    }
                    clickOn(slice, slice.spotPoint("mobs"));
                    mobStep = 1;
                    mobAt = t;
                } else if (mobStep == 1 && t >= mobAt + 4) {
                    var box = textBoxById(WorldPanelView.DETAIL_ID + "-maxEntityCramming");
                    if (screen == null || box == null) {
                        mobSeen += "no mob screen;";
                        return true;
                    }
                    if (!inView(screen, screen.platePoint("maxEntityCramming"))) {
                        if (t % 5 == 0) scrollToTop(screen);
                        return t >= 240;
                    }
                    screenshot("editor-test-mobs.png");
                    typeInto(root, box, "30");
                    var lever = findButton(Text.translatable("gamerule.doPatrolSpawning").getString());
                    if (lever != null) lever.onPress();
                    mobSeen += "typed, lever " + (lever != null) + ";";
                    mobStep = 2;
                    mobAt = t;
                } else if (mobStep == 2 && t >= mobAt + 6) {   // the command block's and Steve's screens, for a look
                    WorldPanelView.setDetail("server");
                    if (MC.currentScreen instanceof BuildPaliOwoMainScreen scr) scr.activateRightPanel(DockablePanel.PanelType.WORLD);
                    mobStep = 3;
                    mobAt = t;
                } else if (mobStep == 3 && t >= mobAt + 4) {
                    if (screen != null) scrollToTop(screen);
                    mobStep = 4;
                    mobAt = t;
                } else if (mobStep == 4 && t >= mobAt + 6) {
                    screenshot("editor-test-server.png");
                    mobStep = 40;   // then its levers, scrolled down to the panel's foot
                    mobAt = t;
                    scrollPointIntoView(slice, slice.spotPoint("server"));
                } else if (mobStep == 40 && t >= mobAt + 8) {
                    screenshot("editor-test-server-levers.png");
                    WorldPanelView.setDetail("steve");
                    if (MC.currentScreen instanceof BuildPaliOwoMainScreen scr) scr.activateRightPanel(DockablePanel.PanelType.WORLD);
                    mobStep = 5;
                    mobAt = t;
                } else if (mobStep == 5 && t >= mobAt + 4) {
                    if (screen != null) scrollToTop(screen);
                    mobStep = 6;
                    mobAt = t;
                } else if (mobStep == 6 && t >= mobAt + 6) {
                    screenshot("editor-test-steve.png");
                    return true;
                }
                return t >= 240;
            },
            () -> {
                int cramming = onServer(sv -> sv.getOverworld().getGameRules().getInt(GameRules.MAX_ENTITY_CRAMMING), -1);
                boolean patrol = onServer(sv -> sv.getOverworld().getGameRules().getBoolean(GameRules.DO_PATROL_SPAWNING), mobPatrolBefore);
                GuiEditorPackets.world("rule", "maxEntityCramming=" + mobCrammingBefore);
                GuiEditorPackets.world("rule", "doPatrolSpawning=" + mobPatrolBefore);
                WorldPanelView.setDetail(null);
                boolean ok = cramming == 30 && patrol != mobPatrolBefore;
                return (ok ? "PASS the mobs' screen: 30 typed set max entity cramming, its lever flipped patrol spawning"
                        : "FAIL cramming " + cramming + " patrol " + mobPatrolBefore + "->" + patrol + " " + mobSeen);
            }, 0));

        CASES.add(new Case("world.slice_rules", 113,
            () -> {},
            () -> {
                sliceTicks = 0;
                sliceSeen = "";
                sliceBefore.clear();
                onServer(sv -> {
                    var rules = sv.getOverworld().getGameRules();
                    for (String r : SLICE_RULES) {
                        sliceBefore.put(r, rules.getBoolean(new GameRules.Key<GameRules.BooleanRule>(r, GameRules.Category.MISC)));
                    }
                    return true;
                }, false);
                if (MC.currentScreen instanceof BuildPaliOwoMainScreen scr) { dev.buildpali.gui.platform.fabric.v1_21_1.client.view.panels.WorldPanelView.setDetail(null); scr.activateRightPanel(DockablePanel.PanelType.WORLD); }
            },
            () -> {},
            () -> {
                int t = ++sliceTicks;
                var slice = findById(WorldSlice.class, WorldPanelView.SLICE_ID);
                if (slice == null && !sliceSeen.contains("server-open")) return t >= 160;   // (the command block's screen replaces it)
                if (t % 5 == 1) {   // the next thing not yet clicked into the middle (the picture is taller than the dock)
                    for (String r : SLICE_RULES) {
                        if (!sliceSeen.contains(r + ";")) {
                            scrollPointIntoView(slice, slice.spotPoint(spotId(r)));
                            break;
                        }
                    }
                }
                // each rule's thing, once it's on screen; then the command block twice (open, look, fold)
                for (String r : SLICE_RULES) {
                    String id = spotId(r);
                    if (!sliceSeen.contains(r + ";") && inView(slice, slice.spotPoint(id)) && t > 6) {
                        boolean was = dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.dock.BuildPaliPanelDropdownHeader.isDropdownOpen();
                        int[] sp = slice.spotPoint(id);
                        clickOn(slice, sp);
                        sliceSeen += r + ";";
                        if (!was && dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.dock.BuildPaliPanelDropdownHeader.isDropdownOpen())
                            sliceSeen += "MENU OPENED by " + r + " at " + (slice.x() + sp[0]) + "," + (slice.y() + sp[1]) + " under " + ToolCases.whatIsUnder(slice.x() + sp[0], slice.y() + sp[1]) + ";";
                    }
                }
                boolean allClicked = java.util.Arrays.stream(SLICE_RULES).allMatch(r -> sliceSeen.contains(r + ";"));
                if (allClicked && !sliceSeen.contains("server-open") && !inView(slice, slice.spotPoint("server")) && t % 5 == 3) {
                    // the command block is at the picture's foot: scroll to the drawer under it
                    scrollPointIntoView(slice, slice.spotPoint("server"));
                }
                if (allClicked && !sliceSeen.contains("server-open") && inView(slice, slice.spotPoint("server"))) {
                    int[] sp = slice.spotPoint("server");
                    clickOn(slice, sp);
                    sliceSeen += "server-open;";
                    if (dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.dock.BuildPaliPanelDropdownHeader.isDropdownOpen()) sliceSeen += "MENU OPENED by the open click at " + (slice.x() + sp[0]) + "," + (slice.y() + sp[1]) + " under " + ToolCases.whatIsUnder(slice.x() + sp[0], slice.y() + sp[1]) + ";";
                    return false;
                }
                if (sliceSeen.contains("server-open") && !sliceSeen.contains("drawer:")) {
                    int numbers = 0;
                    for (String r : new String[]{"maxCommandChainLength", "maxCommandForkCount", "commandModificationBlockLimit",
                            "playersNetherPortalDefaultDelay", "playersNetherPortalCreativeDelay"}) {
                        if (textBoxById(WorldPanelView.DETAIL_ID + "-" + r) != null) numbers++;
                    }
                    int levers = 0;
                    for (String r : new String[]{"commandBlockOutput", "sendCommandFeedback", "logAdminCommands", "reducedDebugInfo",
                            "announceAdvancements", "showDeathMessages", "globalSoundEvents", "spectatorsGenerateChunks",
                            "disableElytraMovementCheck"}) {
                        if (findButton(Text.translatable("gamerule." + r).getString()) != null) levers++;
                    }
                    sliceSeen += "drawer:" + levers + "+" + numbers + ";";
                }
                if (sliceSeen.contains("drawer:") && !sliceSeen.contains("folded")) {
                    // back to the picture with the screen's ←, once it's on screen
                    var screen = findById(dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.DetailScreen.class, WorldPanelView.DETAIL_ID);
                    if (screen == null || !inView(screen, screen.backPoint())) {
                        if (t % 5 == 0) scrollToTop(screen);
                        return t >= 160;
                    }
                    clickOn(screen, screen.backPoint());
                    sliceSeen += "folded;";
                    if (dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.dock.BuildPaliPanelDropdownHeader.isDropdownOpen()) sliceSeen += "MENU OPENED by the fold click;";
                }
                return sliceSeen.contains("folded;") || t >= 160;
            },
            () -> {
                StringBuilder wrong = new StringBuilder();
                for (String r : SLICE_RULES) {
                    boolean before = sliceBefore.getOrDefault(r, false);
                    boolean now = onServer(sv -> sv.getOverworld().getGameRules()
                        .getBoolean(new GameRules.Key<GameRules.BooleanRule>(r, GameRules.Category.MISC)), before);
                    if (now == before) wrong.append(' ').append(r).append(" stayed ").append(now);
                    GuiEditorPackets.world("rule", r + "=" + before);
                }
                boolean drawer = sliceSeen.contains("drawer:9+5;");
                boolean ok = wrong.isEmpty() && drawer && !sliceSeen.contains("MENU OPENED");
                return (ok ? "PASS five rules flipped by clicks on their things in the picture, and the command block's screen"
                        + " held 9 levers and 5 number boxes" : "FAIL" + wrong + " seen " + sliceSeen);
            }, 0));

        CASES.add(new Case("world.capability_tiles", 113,
            () -> {},
            () -> {
                capTicks = 0;
                capClicks = 0;
                capSeen = "";
                capBefore = dev.buildpali.gui.platform.fabric.v1_21_1.client.state.CapabilityState.fastPlace;
                if (MC.currentScreen instanceof BuildPaliOwoMainScreen scr) { dev.buildpali.gui.platform.fabric.v1_21_1.client.view.panels.WorldPanelView.setDetail(null); scr.activateRightPanel(DockablePanel.PanelType.WORLD); }
            },
            () -> {},
            () -> {
                int t = ++capTicks;
                var grid = findById(RuleTileGrid.class, WorldPanelView.CAP_GRID_ID);
                if (grid == null) {   // the aids are in Steve's drawer under the picture: open it, as a click on him does
                    var slice = findById(WorldSlice.class, WorldPanelView.SLICE_ID);
                    if (slice != null && inView(slice, slice.spotPoint("steve"))) {
                        if (t % 4 == 0) clickOn(slice, slice.spotPoint("steve"));
                    } else if (t % 5 == 0) {
                        scrollPointIntoView(slice, slice == null ? null : slice.spotPoint("steve"));
                    }
                    return t >= 80;
                }
                if (!inView(grid, grid.tilePoint("fast_place"))) {
                    if (t % 5 == 0) scrollIntoView(grid);
                    return t >= 80;
                }
                if (capClicks < 2 && t % 2 == 0) {      // two clicks, a tick apart
                    clickOn(grid, grid.tilePoint("fast_place"));
                    capSeen += (capSeen.isEmpty() ? "" : " -> ") + grid.tileOn("fast_place");
                    capClicks++;
                    if (capClicks == 1) screenshot("editor-test-caps.png");   // fast place on, for a look
                }
                return capClicks >= 2;
            },
            () -> {
                boolean now = dev.buildpali.gui.platform.fabric.v1_21_1.client.state.CapabilityState.fastPlace;
                boolean ok = capSeen.equals(!capBefore + " -> " + capBefore) && now == capBefore;
                if (now != capBefore) dev.buildpali.gui.platform.fabric.v1_21_1.client.state.CapabilityState.fastPlace = capBefore;
                return (ok ? "PASS the fast-place tile flipped the aid and flipped it back: " : "FAIL ")
                    + capBefore + " -> " + capSeen + (ok ? "" : " (now " + now + ")");
            }, 0));

        CASES.add(new Case("world.block_rules", 113,
            () -> {
                GuiEditorPackets.selectPos(1, regionMin(113).add(5, 1, 5));
                GuiEditorPackets.selectPos(2, regionMin(113).add(5, 1, 5));
                GuiEditorPackets.op("set", "farmland[moisture=7]");   // wet: a random tick dries it, never turns it to dirt
                rulesInvulnBefore = onServer(sv -> sv.getPlayerManager().getPlayer(MC.player.getUuid())
                    .isInvulnerableTo(sv.getOverworld().getDamageSources().generic()), true);
                if (MC.currentScreen instanceof BuildPaliOwoMainScreen scr) {
                    // activateRightPanel opens the dock (also one the layout hid); flipping the user's
                    // collapse here left it shut for the cases after
                    worldSidebarOpened = false;
                    { dev.buildpali.gui.platform.fabric.v1_21_1.client.view.panels.WorldPanelView.setDetail(null); scr.activateRightPanel(DockablePanel.PanelType.WORLD); }
                }
            },
            () -> {
                boolean control = Boolean.getBoolean("buildpali.editorTest.rulesControl");
                rulesPressed = 0;
                rulesTicks = 0;
                rulesClicked = false;
                rulesSeen = "";
                rulesVersionAtAct = WorldRuleStore.version();
                // the picture into view; its things are clicked a few ticks on, once the scroll has got there
                scrollIntoView(findById(WorldSlice.class, WorldPanelView.SLICE_ID));
            },
            () -> {
                // bring the picture into view for the screenshot the check takes
                scrollIntoView(findById(WorldSlice.class, WorldPanelView.SLICE_ID));
                onServer(sv -> {
                    var w = sv.getOverworld();
                    var sp = sv.getPlayerManager().getPlayer(MC.player.getUuid());
                    BlockPos r = regionMin(113);
                    w.setBlockState(r.add(2, 1, 2), Blocks.DIRT.getDefaultState());
                    w.breakBlock(r.add(2, 1, 2), true);
                    // count the drop now: the region floats, so an item would fall out of any box by verify time
                    var items = w.getEntitiesByClass(ItemEntity.class,
                        new Box(r.add(2, 1, 2)).expand(2), e -> true);
                    rulesDrops = items.size();
                    items.forEach(Entity::discard);
                    w.setBlockState(r.add(8, 6, 8), Blocks.SAND.getDefaultState());
                    BlockPos f = r.add(5, 1, 5);
                    var farm = w.getBlockState(f);
                    farm.getBlock().onLandedUpon(w, farm, f, sp, 10f);
                    return true;
                }, false);
            },
            () -> {
                int t = ++rulesTicks;
                var grid = findById(WorldSlice.class, WorldPanelView.SLICE_ID);
                // the picture is taller than the dock: each thing is clicked once it is on screen, scrolling between them
                // (a click through the screen, as a player flips it: the panel asked for the rules when it opened, so
                // each thing must already show the other side)
                boolean control = Boolean.getBoolean("buildpali.editorTest.rulesControl");
                boolean scrolled = false;
                for (String[] b : RULE_LEVERS) {
                    if (grid == null || t < 6 || rulesSeen.contains(b[0] + ";")) continue;
                    if (control && !b[0].endsWith("Invulnerability")) {
                        rulesSeen += b[0] + ";";
                        continue;
                    }
                    int[] p = grid.spotPoint(spotId(b[0]));
                    if (p == null || !inView(grid, p)) {
                        if (!scrolled && t % 5 == 0) scrollPointIntoView(grid, p);
                        scrolled = true;
                        continue;
                    }
                    Boolean on = grid.spotOn(spotId(b[0]));
                    if (on != null && on != Boolean.parseBoolean(b[1])) {
                        clickOn(grid, p);
                        rulesPressed++;
                    }
                    rulesSeen += b[0] + ";";
                }
                rulesClicked = java.util.Arrays.stream(RULE_LEVERS).allMatch(b -> rulesSeen.contains(b[0] + ";"));
                if (!rulesClicked) return t >= 120;
                return serverHas(regionMin(113).add(5, 1, 5), "minecraft:farmland")
                    && onServer(sv -> ruleOn(sv, "buildpaliPlayerInvulnerability"), false);
            },
            () -> {
                BlockPos r = regionMin(113);
                int drops = rulesDrops;
                boolean sandStayed = serverHas(r.add(8, 6, 8), "minecraft:sand");
                boolean farmKept = serverHas(r.add(5, 1, 5), "minecraft:farmland");
                boolean invuln = onServer(sv -> sv.getPlayerManager().getPlayer(MC.player.getUuid())
                    .isInvulnerableTo(sv.getOverworld().getDamageSources().generic()), false);
                // the levers show what the server answered after the change
                boolean answered = WorldRuleStore.version() > rulesVersionAtAct;
                StringBuilder leverWrong = new StringBuilder();
                var grid = findById(WorldSlice.class, WorldPanelView.SLICE_ID);
                for (String[] b : RULE_LEVERS) {
                    Boolean on = grid == null ? null : grid.spotOn(spotId(b[0]));
                    if (on == null || on != Boolean.parseBoolean(b[1])) {
                        leverWrong.append(' ').append(b[0]).append('=').append(grid == null ? "missing" : on);
                    }
                }
                screenshot("editor-test-levers.png");
                // put the world back: rules, the sand (placed outside history), stray drops
                for (String rule : new String[]{"doTileDrops=true", "buildpaliDoBlockGravity=true",
                        "buildpaliDoTrampleFarmland=true", "buildpaliPlayerInvulnerability=false"}) {
                    GuiEditorPackets.world("rule", rule);
                }
                onServer(sv -> {
                    var w = sv.getOverworld();
                    for (var e : w.getEntitiesByClass(ItemEntity.class, new Box(r).expand(12), e -> true)) e.discard();
                    for (var e : w.getEntitiesByClass(FallingBlockEntity.class, new Box(r).expand(12), e -> true)) e.discard();
                    for (int y = 0; y <= 7; y++) {
                        if (w.getBlockState(r.add(8, y, 8)).isOf(Blocks.SAND)) w.setBlockState(r.add(8, y, 8), Blocks.AIR.getDefaultState());
                    }
                    return true;
                }, false);
                if (worldSidebarOpened
                        && MC.currentScreen instanceof BuildPaliOwoMainScreen scr) {
                    scr.toggleRightSidebarCollapse();
                }
                return (rulesPressed == 4 && drops == 0 && sandStayed && farmKept && !rulesInvulnBefore && invuln
                        && answered && leverWrong.isEmpty())
                    ? "PASS four things in the World panel picture clicked: broken dirt dropped nothing, floating sand stayed, a 10-block"
                        + " landing left the farmland, the player became invulnerable (was not before), and each lever"
                        + " shows the server's answer"
                    : "FAIL flipped=" + rulesPressed + "/4 drops=" + drops + " sandStayed=" + sandStayed
                        + " farmlandKept=" + farmKept + " invulnerable " + rulesInvulnBefore + " -> " + invuln
                        + " serverAnswered=" + answered + " leversWrong:" + (leverWrong.isEmpty() ? " none" : leverWrong);
            }, 1));

        // FastAsyncWorldEdit 의 /confirm — 한도(util limit)를 넘는 편집은 경고만 하고 그냥 실행됐고, 안내한 "/bp confirm"
        //     은 없는 명령이었다. 한도 10 에 27칸 set 은 멈춰 있다가 util confirm 뒤에야 채워진다.
        CASES.add(new Case("util.confirm_over_limit", 163,
            () -> { },
            () -> {
                BlockPos r = regionMin(163);
                runCommand("util limit 10");
                runCommand("sel pos1 " + xyz(r.add(2, 2, 2)).replace(',', ' '));
                runCommand("sel pos2 " + xyz(r.add(4, 4, 4)).replace(',', ' '));
                runCommand("edit set gold_block");
                confirmStep = 0;
                confirmHeld = false;
            },
            () -> { },
            () -> {
                BlockPos r = regionMin(163);
                if (++confirmStep == 10) {
                    confirmHeld = countIn(new BlockPos[]{r.add(2, 2, 2), r.add(4, 4, 4)}, "minecraft:gold_block") == 0;
                    runCommand("util confirm");
                }
                return confirmStep > 40;
            },
            () -> {
                BlockPos r = regionMin(163);
                int gold = countIn(new BlockPos[]{r.add(2, 2, 2), r.add(4, 4, 4)}, "minecraft:gold_block");
                runCommand("util limit unlimited");
                return (confirmHeld && gold == 27)
                    ? "PASS the 27-block set waited over the limit of 10, and util confirm ran it"
                    : "FAIL held before confirm " + confirmHeld + ", gold after " + gold + "/27";
            }, 1));

        // FastAsyncWorldEdit 의 //gsmask 와 //gtransform — 전역. gsmask gold_block 이면 금·돌 줄을 복사해도 금만 붙고,
        //     gtransform offset 0 5 0 이면 선택한 칸에 한 set 이 5칸 위에 선다.
        CASES.add(new Case("util.gsmask_gtransform", 171,
            () -> {
                BlockPos r = regionMin(171);
                GuiEditorPackets.selectPos(1, r.add(1, 1, 1));
                GuiEditorPackets.selectPos(2, r.add(1, 1, 1));
                GuiEditorPackets.op("set", "gold_block");
                GuiEditorPackets.selectPos(1, r.add(2, 1, 1));
                GuiEditorPackets.selectPos(2, r.add(2, 1, 1));
                GuiEditorPackets.op("set", "stone");
            },
            () -> extraStep = 0,
            () -> { },
            () -> {
                BlockPos r = regionMin(171);
                int step = extraStep++;
                if (step == 0) {
                    if (!(serverHas(r.add(1, 1, 1), "minecraft:gold_block") && serverHas(r.add(2, 1, 1), "minecraft:stone"))) {
                        extraStep = 0;
                        return false;
                    }
                    runCommand("util gsmask gold_block");
                    runCommand("sel pos1 " + xyz(r.add(1, 1, 1)).replace(',', ' '));
                    runCommand("sel pos2 " + xyz(r.add(2, 1, 1)).replace(',', ' '));
                    GuiEditorPackets.op("copy");
                }
                if (step == 10) {
                    runCommand("util gsmask none");
                    GuiEditorPackets.pasteAt(r.add(1, 1, 6));
                }
                if (step == 20) {
                    runCommand("util gtransform offset 0 5 0");
                    runCommand("sel pos1 " + xyz(r.add(8, 1, 8)).replace(',', ' '));
                    runCommand("sel pos2 " + xyz(r.add(8, 1, 8)).replace(',', ' '));
                    runCommand("edit set diamond_block");
                }
                if (step == 35) runCommand("util gtransform none");
                return step > 45;
            },
            () -> {
                BlockPos r = regionMin(171);
                boolean onlyGold = serverHas(r.add(1, 1, 6), "minecraft:gold_block") && serverHas(r.add(2, 1, 6), "minecraft:air");
                boolean lifted = serverHas(r.add(8, 6, 8), "minecraft:diamond_block") && serverHas(r.add(8, 1, 8), "minecraft:air");
                runCommand("util gsmask none");
                runCommand("util gtransform none");
                extraStep = 0;
                return (onlyGold && lifted)
                    ? "PASS gsmask copied only the gold (the stone's cell stayed empty); gtransform lifted the set 5 blocks"
                    : "FAIL gsmask copy only gold " + onlyGold + ", gtransform lift " + lifted;
            }, 4));

        // FastAsyncWorldEdit 의 #color 패턴과 //gtexture — 색에 가장 가까운 블록(건축 블록 전체, 단색 우선). #color:ff0000 은 무늬 적은 빨강 블록,
        //     gtexture 를 테라코타 둘로 좁히면 같은 색이 빨간 테라코타가 된다.
        CASES.add(new Case("util.gtexture_color", 173,
            () -> { },
            () -> {
                BlockPos r = regionMin(173);
                runCommand("sel pos1 " + xyz(r.add(2, 2, 2)).replace(',', ' '));
                runCommand("sel pos2 " + xyz(r.add(2, 2, 2)).replace(',', ' '));
                runCommand("edit set #color:ff0000");
                extraStep = 0;
            },
            () -> { },
            // the sets run as jobs, and a pattern reads the limit when its job runs: one at a time
            () -> {
                BlockPos r = regionMin(173);
                if (extraStep == 0) {
                    if (serverHas(r.add(2, 2, 2), "minecraft:air")) return false;
                    runCommand("util gtexture red_terracotta,orange_terracotta");
                    runCommand("sel pos1 " + xyz(r.add(5, 2, 2)).replace(',', ' '));
                    runCommand("sel pos2 " + xyz(r.add(5, 2, 2)).replace(',', ' '));
                    runCommand("edit set #color:ff0000");
                    extraStep = 1;
                    return false;
                }
                return !serverHas(r.add(5, 2, 2), "minecraft:air");
            },
            () -> {
                BlockPos r = regionMin(173);
                // the full id: with a block mod loaded the pick may be one of its blocks
                String plain = onServer(sv -> Registries.BLOCK.getId(
                    sv.getOverworld().getBlockState(r.add(2, 2, 2)).getBlock()).toString(), "?");
                String limited = onServer(sv -> Registries.BLOCK.getId(
                    sv.getOverworld().getBlockState(r.add(5, 2, 2)).getBlock()).getPath(), "?");
                // #color picks from all the building blocks, flat ones first: a red-dominated block with little pattern
                // (pure red is lighter than red wool or concrete; the nearest is a brighter red block)
                var picked = Registries.BLOCK.get(net.minecraft.util.Identifier.of(plain));
                // the colours #color picked by: this player's table (the vanilla one for what it lacks)
                var mine = dev.buildpali.core.logic.edit.BlockColorTable.forPlayer(net.minecraft.client.MinecraftClient.getInstance().player.getUuidAsString());
                var base = dev.buildpali.core.logic.edit.BlockColorTable.vanilla();
                int pc = mine.top(plain) >= 0 ? mine.top(plain) : base.top(plain);
                double contrast = mine.contrast(plain) >= 0 ? mine.contrast(plain) : base.contrast(plain);
                boolean red = pc >= 0 && (pc >> 16 & 0xFF) > 2 * (pc >> 8 & 0xFF) && (pc >> 16 & 0xFF) > 2 * (pc & 0xFF)
                    && contrast >= 0 && contrast <= 5
                    && !dev.buildpali.gui.platform.fabric.v1_21_1.client.creative.CandidateFilter.isFunctional(picked);
                runCommand("util gtexture none");
                return (red && limited.equals("red_terracotta"))
                    ? "PASS #color:ff0000 set " + plain + " (red, contrast " + contrast + ", no device); with gtexture on two terracottas it set red_terracotta"
                    : "FAIL without gtexture " + plain + ", with it " + limited;
            }, 2));

        // WorldEdit 의 CraftScripts(/cs, /.s) — /bp 명령 스크립트. $1..$4 를 받아 한 칸을 채우는 스크립트를 run 하면
        //     금이, again 에 새 인수를 주면 두 칸 위에 다이아가 선다.
        CASES.add(new Case("sys.cs_scripts", 174,
            () -> {
                try {
                    var dir = net.fabricmc.loader.api.FabricLoader.getInstance().getGameDir().resolve("buildpali").resolve("scripts");
                    java.nio.file.Files.createDirectories(dir);
                    java.nio.file.Files.writeString(dir.resolve("bp_probe.bps"),
                        "# one block: x y z block\n/bp sel pos1 $1 $2 $3\nsel pos2 $1 $2 $3\nedit set $4\n");
                } catch (Exception e) {
                    LOGGER.warn("[EditorTest] couldn't write the probe script: {}", e.toString());
                }
            },
            () -> {
                BlockPos a = regionMin(174).add(3, 2, 3);
                runCommand("sys cs run bp_probe " + a.getX() + " " + a.getY() + " " + a.getZ() + " gold_block");
                extraStep = 0;
            },
            () -> { },
            () -> {
                BlockPos a = regionMin(174).add(3, 2, 3);
                if (extraStep == 0) {
                    if (!serverHas(a, "minecraft:gold_block")) return false;
                    runCommand("sys cs again " + a.getX() + " " + (a.getY() + 2) + " " + a.getZ() + " diamond_block");
                    extraStep = 1;
                    return false;
                }
                return serverHas(a.up(2), "minecraft:diamond_block") || ++extraStep > 60;
            },
            () -> {
                BlockPos a = regionMin(174).add(3, 2, 3);
                boolean run = serverHas(a, "minecraft:gold_block");
                boolean again = serverHas(a.up(2), "minecraft:diamond_block");
                try {
                    java.nio.file.Files.deleteIfExists(net.fabricmc.loader.api.FabricLoader.getInstance().getGameDir()
                        .resolve("buildpali").resolve("scripts").resolve("bp_probe.bps"));
                } catch (Exception ignored) {
                    // a probe left behind is harmless
                }
                extraStep = 0;
                return (run && again)
                    ? "PASS the script set gold at its arguments, and cs again with new ones set diamond two above"
                    : "FAIL run " + run + ", again " + again;
            }, 2));

        // WorldEdit 의 //perf — 부수 효과 하나씩. 각 효과를 켠 쪽과 기본값(대조) 쪽을 나란히 놓고 월드 상태로 본다:
        //     lighting off 면 발광석 옆 블록광 0, delayed 면 편집 뒤 14. neighbors 켜면 레드스톤 블록 옆 램프가 켜지고,
        //     validation 켜면 돌 옆 울타리가 이어지고, update 켜면 발판 위 비계가 거리를 다시 잰다(3 -> 0).
        //     entity_ai off 여도 클라이언트는 블록을 받는다. 대조 쪽은 모두 그대로. 효과마다 편집이 따로라
        //     (설정은 작업이 돌 때 읽힌다) 블록이 선 걸 보고 다음 설정으로 넘어간다. 바뀐 칸은 모두 편집이 쓴 칸이라
        //     기본값으로 undo 해도 복원된다.
        CASES.add(new Case("util.perf_side_effects", 175,
            () -> { },
            () -> {
                BlockPos r = regionMin(175);
                teleportLooking(r.add(6, 14, -3), 0f, 45f);
                perfStep = 0;
                perfWait = 0;
                perfLightOff = -1;
                perfLightDelayed = -1;
                runCommand("util perf lighting off");
                setOne(r.add(1, 2, 1), "glowstone");
            },
            () -> { },
            () -> {
                BlockPos r = regionMin(175);
                switch (perfStep) {
                    case 0 -> {
                        if (!serverHas(r.add(1, 2, 1), "minecraft:glowstone")) return false;
                        perfWait = 0;
                        perfStep = 1;
                    }
                    case 1 -> {
                        // the light engine runs after the tick, on its own thread: give it time to (not) light
                        if (++perfWait < 10) return false;
                        perfLightOff = onServer(sv -> sv.getOverworld().getLightLevel(LightType.BLOCK, r.add(1, 3, 1)), -1);
                        runCommand("util perf lighting delayed");
                        setOne(r.add(10, 2, 1), "glowstone");
                        perfStep = 2;
                    }
                    case 2 -> {
                        if (!serverHas(r.add(10, 2, 1), "minecraft:glowstone")) return false;
                        perfWait = 0;
                        perfStep = 3;
                    }
                    case 3 -> {
                        // lit once the edit has stopped writing and the engine has run: poll for it
                        if (++perfWait < 10) return false;
                        perfLightDelayed = onServer(sv -> sv.getOverworld().getLightLevel(LightType.BLOCK, r.add(10, 3, 1)), -1);
                        if (perfLightDelayed <= 0 && perfWait < 60) return false;
                        runCommand("util perf lighting on");
                        // with the defaults: both lamps, the control's redstone block, both fences, the control's
                        // stone, both scaffolding pads and the control's scaffolding
                        setOne(r.add(1, 2, 5), "redstone_lamp");
                        setOne(r.add(2, 2, 5), "redstone_block");
                        setOne(r.add(5, 2, 5), "redstone_lamp");
                        setOne(r.add(1, 2, 8), "oak_fence");
                        setOne(r.add(2, 2, 8), "stone");
                        setOne(r.add(5, 2, 8), "oak_fence");
                        setOne(r.add(1, 1, 11), "stone");
                        setOne(r.add(5, 1, 11), "stone");
                        setOne(r.add(1, 2, 11), "scaffolding[distance=3,bottom=true]");
                        perfStep = 4;
                    }
                    case 4 -> {
                        if (!serverHas(r.add(1, 2, 11), "minecraft:scaffolding")) return false;
                        runCommand("util perf neighbors on");
                        setOne(r.add(6, 2, 5), "redstone_block");
                        perfStep = 5;
                    }
                    case 5 -> {
                        if (!serverHas(r.add(6, 2, 5), "minecraft:redstone_block")) return false;
                        runCommand("util perf neighbors off");
                        runCommand("util perf validation on");
                        setOne(r.add(6, 2, 8), "stone");
                        perfStep = 6;
                    }
                    case 6 -> {
                        if (!serverHas(r.add(6, 2, 8), "minecraft:stone")) return false;
                        runCommand("util perf validation off");
                        runCommand("util perf update on");
                        setOne(r.add(5, 2, 11), "scaffolding[distance=3,bottom=true]");
                        perfStep = 7;
                    }
                    case 7 -> {
                        if (!serverHas(r.add(5, 2, 11), "minecraft:scaffolding")) return false;
                        runCommand("util perf update off");
                        runCommand("util perf entity_ai off");
                        setOne(r.add(9, 2, 8), "emerald_block");
                        perfStep = 8;
                    }
                    case 8 -> {
                        if (!serverHas(r.add(9, 2, 8), "minecraft:emerald_block")) return false;
                        runCommand("util perf entity_ai on");
                        chatMark = CHAT.size();
                        runCommand("util perf");
                        runCommand("util perf neighbors delayed");
                        perfWait = 0;
                        perfStep = 9;
                    }
                    default -> {
                        return ++perfWait > 5;
                    }
                }
                return false;
            },
            () -> {
                BlockPos r = regionMin(175);
                var lamp = RedstoneLampBlock.LIT;
                var east = FenceBlock.EAST;
                var dist = ScaffoldingBlock.DISTANCE;
                String lamps = onServer(sv -> {
                    var w = sv.getOverworld();
                    var a = w.getBlockState(r.add(1, 2, 5));
                    var b = w.getBlockState(r.add(5, 2, 5));
                    return (a.contains(lamp) ? a.get(lamp) : "?") + "/" + (b.contains(lamp) ? b.get(lamp) : "?");
                }, "?");
                String fences = onServer(sv -> {
                    var w = sv.getOverworld();
                    var a = w.getBlockState(r.add(1, 2, 8));
                    var b = w.getBlockState(r.add(5, 2, 8));
                    return (a.contains(east) ? a.get(east) : "?") + "/" + (b.contains(east) ? b.get(east) : "?");
                }, "?");
                String scaffolds = onServer(sv -> {
                    var w = sv.getOverworld();
                    var a = w.getBlockState(r.add(1, 2, 11));
                    var b = w.getBlockState(r.add(5, 2, 11));
                    return (a.contains(dist) ? a.get(dist) : "?") + "/" + (b.contains(dist) ? b.get(dist) : "?");
                }, "?");
                boolean clientGotIt = MC.world != null
                    && MC.world.getBlockState(r.add(9, 2, 8)).isOf(Blocks.EMERALD_BLOCK);
                boolean box = chatSince(chatMark, "Entity AI") || chatSince(chatMark, "몹 AI");
                boolean refused = chatSince(chatMark, "can't be delayed") || chatSince(chatMark, "미룰 수 없습니다");
                String settings = serverSideEffects();
                // back to the defaults whatever happened above
                runCommand("util physics off");
                runCommand("util perf lighting on");
                runCommand("util perf entity_ai on");
                perfStep = 0;
                boolean ok = perfLightOff == 0 && perfLightDelayed >= 13
                    && lamps.equals("false/true") && fences.equals("false/true") && scaffolds.equals("3/0")
                    && clientGotIt && box && refused
                    && settings.equals("lighting=on neighbors=off update=off validation=off entity_ai=on");
                String what = "block light by the unlit glowstone " + perfLightOff + ", by the delayed one " + perfLightDelayed
                    + "; lamps lit (defaults/neighbors on) " + lamps + ", fences joined east (defaults/validation on) " + fences
                    + ", scaffolding distance (defaults/update on) " + scaffolds + "; client got the entity_ai-off block "
                    + clientGotIt + "; perf box " + box + ", neighbors delayed refused " + refused + "; settings after " + settings;
                return (ok ? "PASS " : "FAIL ") + what;
            }, 15));

        // FastAsyncWorldEdit 의 //setblocklight · //removelighting — 돌 바닥 위 빈 칸들에 setblocklight 12 면 서버의 블록광이
        //     12, undo 한 번이면 원래대로. removelighting 은 블록광·하늘광을 0 으로, undo 한 번(한 묶음)에 하늘광이 돌아온다.
        CASES.add(new Case("util.setlight_undo", 183,
            () -> { },
            () -> {
                BlockPos r = regionMin(183);
                runCommand("sel pos1 " + (r.getX() + 2) + " " + (r.getY() + 1) + " " + (r.getZ() + 2));
                runCommand("sel pos2 " + (r.getX() + 6) + " " + (r.getY() + 1) + " " + (r.getZ() + 6));
                runCommand("edit set stone");
                extraStep = 0;
                perfWait = 0;
            },
            () -> { },
            () -> {
                BlockPos r = regionMin(183);
                BlockPos probe = r.add(4, 3, 4);
                java.util.function.Function<LightType, Integer> light = t -> onServer(sv ->
                    sv.getOverworld().getLightLevel(t, probe), -1);
                switch (extraStep) {
                    case 0 -> {
                        if (!serverHas(r.add(6, 1, 6), "minecraft:stone") || ++perfWait < 10) return false;
                        lightBefore = light.apply(LightType.BLOCK) + "/" + light.apply(LightType.SKY);
                        runCommand("sel pos1 " + (r.getX() + 3) + " " + (r.getY() + 2) + " " + (r.getZ() + 3));
                        runCommand("sel pos2 " + (r.getX() + 5) + " " + (r.getY() + 4) + " " + (r.getZ() + 5));
                        runCommand("util setblocklight 12");
                        perfWait = 0;
                        extraStep = 1;
                    }
                    case 1 -> {
                        if (light.apply(LightType.BLOCK) != 12 && ++perfWait < 60) return false;
                        // and the client got it (what the player sees)
                        int client = MC.world != null ? MC.world.getLightLevel(LightType.BLOCK, probe) : -1;
                        if (client != 12 && perfWait < 60) {
                            perfWait++;
                            return false;
                        }
                        lightSet = light.apply(LightType.BLOCK) + "/" + (serverHas(probe, "minecraft:air") ? "air" : "block!")
                            + "/client" + client;
                        runCommand("history undo block 1");
                        perfWait = 0;
                        extraStep = 2;
                    }
                    case 2 -> {
                        if (light.apply(LightType.BLOCK) == 12 && ++perfWait < 60) return false;
                        lightUndone = String.valueOf(light.apply(LightType.BLOCK));
                        runCommand("util removelighting");
                        perfWait = 0;
                        extraStep = 3;
                    }
                    case 3 -> {
                        if (light.apply(LightType.SKY) != 0 && ++perfWait < 60) return false;
                        lightRemoved = light.apply(LightType.BLOCK) + "/" + light.apply(LightType.SKY);
                        runCommand("history undo block 1");
                        perfWait = 0;
                        extraStep = 4;
                    }
                    default -> {
                        if (light.apply(LightType.SKY) == 0 && ++perfWait < 60) return false;
                        lightRestored = String.valueOf(light.apply(LightType.SKY));
                        return true;
                    }
                }
                return false;
            },
            () -> {
                String[] before = lightBefore.split("/");
                boolean set = lightSet.equals("12/air/client12");
                boolean undone = lightUndone.equals(before[0]);
                boolean removed = lightRemoved.equals("0/0") && !before[1].equals("0");
                boolean restored = lightRestored.equals(before[1]);
                extraStep = 0;
                boolean ok = set && undone && removed && restored;
                return (ok ? "PASS " : "FAIL ") + "block/sky light before " + lightBefore + "; setblocklight 12 gave " + lightSet
                    + ", one undo " + lightUndone + "; removelighting gave " + lightRemoved + ", one undo brought sky back to " + lightRestored;
            }, 5));

        // WorldEdit 의 //timeout — util timeout 1 뒤에는 12³ 을 채우는 gen generate 가 시간이 다 돼 멈추고 아무것도
        //     안 놓으며, util timeout 0(제한 없음) 뒤 같은 명령은 1728 칸을 다 채운다.
        CASES.add(new Case("util.timeout_stops_generate", 145,
            () -> {
                BlockPos r = regionMin(145);
                runCommand("sel pos1 " + xyz(r).replace(',', ' '));
                runCommand("sel pos2 " + xyz(r.add(11, 11, 11)).replace(',', ' '));
                runCommand("util timeout 1");
                runCommand("gen generate gold_block sin(x)*cos(z)*sin(y)+cos(x*y) < 3");
            },
            () -> timeoutGoldBefore = countOf(MC, 145, "minecraft:gold_block"),
            () -> {
                runCommand("util timeout 0");
                runCommand("gen generate gold_block sin(x)*cos(z)*sin(y)+cos(x*y) < 3");
            },
            () -> {
                int gold = countOf(MC, 145, "minecraft:gold_block");
                return (timeoutGoldBefore == 0 && gold == 1728)
                    ? "PASS a 1 ms timeout stopped the generate with nothing placed; with no limit it filled all 1728"
                    : "FAIL gold after the 1 ms run " + timeoutGoldBefore + " (want 0), after the unlimited run " + gold + " (want 1728)";
            }, 1));

        // WorldEdit 의 /ex — 네더랙 위 불 셋이 util ex 8 로 꺼지고(되돌리기로 돌아옴), 반경 밖 불은 그대로.
        CASES.add(new Case("util.extinguish", 142,
            () -> {
                BlockPos r = regionMin(142);
                GuiEditorPackets.selectPos(1, r.add(2, 1, 2));
                GuiEditorPackets.selectPos(2, r.add(10, 1, 2));
                GuiEditorPackets.op("set", "netherrack");
                GuiEditorPackets.selectPos(1, r.add(2, 2, 2));
                GuiEditorPackets.selectPos(2, r.add(4, 2, 2));
                GuiEditorPackets.op("set", "fire");
                GuiEditorPackets.selectPos(1, r.add(10, 2, 2));
                GuiEditorPackets.selectPos(2, r.add(10, 2, 2));
                GuiEditorPackets.op("set", "fire");
            },
            () -> teleportLooking(regionMin(142).add(3, 4, 2), 0f, 90f),
            () -> runCommand("util ex 4"),
            () -> serverHas(regionMin(142).add(10, 2, 2), "minecraft:fire") && playerNear(regionMin(142).add(3, 2, 2), 3.5),
            () -> {
                BlockPos r = regionMin(142);
                int near = 0;
                for (int x = 2; x <= 4; x++) if (serverHas(r.add(x, 2, 2), "minecraft:fire")) near++;
                boolean farKept = serverHas(r.add(10, 2, 2), "minecraft:fire");
                return (near == 0 && farKept)
                    ? "PASS util ex 4 put out the three fires near the player; the one 7 blocks off still burns"
                    : "FAIL near fires left " + near + ", far fire kept " + farKept;
            }, 4));

        // WorldEdit 의 //placement — util placement pos1 2 0 0 뒤에 좌표 없는 shape sphere 는 플레이어가 아니라
        //     pos1 에서 x+2 인 곳을 중심으로 생긴다. 끝나면 player 로 되돌린다.
        CASES.add(new Case("util.placement_pos1", 137,
            () -> {},
            () -> {
                BlockPos r = regionMin(137);
                runCommand("sel pos1 " + xyz(r.add(3, 6, 6)).replace(',', ' '));
                runCommand("util placement pos1 2 0 0");
                runCommand("shape sphere gold_block 1");
                runCommand("util placement player");
            },
            () -> {
                BlockPos c = regionMin(137).add(5, 6, 6);
                int gold = countOf(MC, 137, "minecraft:gold_block");
                boolean centre = serverHas(c, "minecraft:gold_block") && serverHas(c.east(), "minecraft:gold_block") && serverHas(c.west(), "minecraft:gold_block");
                boolean atPos1 = serverHas(regionMin(137).add(3, 6, 6), "minecraft:gold_block");
                return (centre && !atPos1 && gold >= 7)
                    ? "PASS the sphere without coordinates centred on pos1 + (2,0,0) (" + gold + " gold)"
                    : "FAIL centre " + centre + " atPos1 " + atPos1 + " gold " + gold;
            }, 1));

        CASES.add(new Case("util.pregen", 208,
            () -> {
                int strip = (int) ((System.currentTimeMillis() / 1000) % 512);
                pregenAt = new BlockPos(((anchor.getX() - 60_000 - strip * 512) >> 4) << 4, 40, (anchor.getZ() >> 4) << 4);
                pregenWait = 0;
                pregenFileBefore = pregenRegionFile() != null && pregenRegionFile().isFile();
            },
            () -> {
                runCommand("sel pos1 " + pregenAt.getX() + " 60 " + pregenAt.getZ());
                runCommand("sel pos2 " + (pregenAt.getX() + 31) + " 70 " + (pregenAt.getZ() + 31));
                runCommand("util pregen");
            },
            () -> onServer(sv -> {   // what pre-generating left is written when the chunks unload; make sure it is
                sv.getCommandManager().executeWithPrefix(sv.getCommandSource(), "save-all");
                return 0;
            }, 0),
            () -> ++pregenWait > 60,   // 3 s: four chunks take well under one
            () -> {
                java.io.File f = pregenRegionFile();
                boolean there = f != null && f.isFile() && f.length() > 0;
                if (pregenFileBefore) {
                    return "SOFT this run's spot had been generated before (its region file was already there): "
                        + pregenAt.getX() + "," + pregenAt.getZ();
                }
                return (there ? "PASS " : "FAIL ") + "/bp util pregen made the four chunks at " + pregenAt.getX() + ","
                    + pregenAt.getZ() + " (never generated before): its region file " + (f == null ? "?" : f.getName())
                    + " is " + (there ? f.length() + " bytes now" : "still not there");
            }, 0));

        // 작업 모니터 — Gemini 의 모달은 가짜 작업 세 개와 고정 TPS 20.0 을 보여 주고, 버튼은 없는 명령을 보냈다.
        //     이제 서버의 작업 목록: 바닐라 배치로 큰 상자를 채우는 작업을 서버에서 멈춰 두고 모니터를 열면, 그 작업이
        //     '일시 정지됨'과 [재개] 버튼으로 보여야 하고 TPS 가 들어와야 한다. [재개] 버튼 경로로 다시 돌린다.
        //     (위쪽 큰 상자라 다른 케이스에 그늘을 드리우지 않게 맨 마지막 케이스)
        CASES.add(new Case("jobs.monitor_live", 193,
            () -> {
                jobsSeen = "";
                jobsWait = 0;
                jobsModalShowsResume = false;
                jobsQueuedIssued = false;
                runCommand("util fast off");   // vanilla placement: the job lasts over a second
            },
            () -> {
                BlockPos r = regionMin(193);
                int yLo = r.getY() + 14, yHi = Math.min(319, yLo + 59);
                // 160x60x160: at 560k blocks the vanilla set once ended in 1.5 s, before the list ever showed it
                GuiEditorPackets.selectPos(1, new BlockPos(r.getX() - 40, yLo, r.getZ() - 40));
                GuiEditorPackets.selectPos(2, new BlockPos(r.getX() + 119, yHi, r.getZ() + 119));
                GuiEditorPackets.op("set", "stone");
            },
            () -> {
                JobListStore.request();
                if (MC.currentScreen instanceof BuildPaliOwoMainScreen scr) scr.modals().openJobMonitorModal();
            },
            // the job is running: pause it as soon as the server lists it; then a second set behind it (inside the
            // first box, so it changes nothing), which the list shows waiting, with when it should start and end
            () -> {
                JobListStore.requestIfStale(50);
                var listed = JobListStore.jobs();
                if (listed.isEmpty()) return ++jobsWait > 300;   // it never started, or it is already over
                if (!listed.get(0).paused()) {
                    runCommand("sys job pause all");   // until the list itself says it stopped
                    return ++jobsWait > 300;
                }
                if (!jobsQueuedIssued) {
                    jobsQueuedIssued = true;
                    BlockPos r = regionMin(193);
                    int yLo = r.getY() + 14;
                    GuiEditorPackets.selectPos(1, new BlockPos(r.getX(), yLo, r.getZ()));
                    GuiEditorPackets.selectPos(2, new BlockPos(r.getX() + 9, yLo + 9, r.getZ() + 9));
                    GuiEditorPackets.op("set", "stone");
                }
                return !JobListStore.queued().isEmpty() || ++jobsWait > 390;
            },
            () -> {
                var queued = JobListStore.queued();
                var q = queued.isEmpty() ? null : queued.get(0);
                jobsQueuedSeen = q == null ? "no waiting job listed"
                    : queued.size() + " waiting, " + q.name() + " starts in " + q.startsInMs() + " ms, done in "
                        + q.finishesInMs() + " ms";
                var jobs = JobListStore.jobs();
                double tps = JobListStore.tps();
                var job = jobs.isEmpty() ? null : jobs.get(0);
                jobsSeen = job == null ? "none" : "#" + job.number() + " " + job.completed() + "/" + job.total()
                    + (job.paused() ? " paused" : " running");
                String resume = "▶ " + Text.translatable("gui.job_monitor.btn_resume").getString();
                var resumeBtn = findButton(resume);
                jobsModalShowsResume = resumeBtn != null;
                // the button's own path resumes it
                if (resumeBtn != null) resumeBtn.onPress();
                else if (job != null) SystemCommandHelper.sendJobResumeCommand(String.valueOf(job.number()));
                if (MC.currentScreen instanceof BuildPaliOwoMainScreen scr) scr.modals().closeJobMonitorModal();
                runCommand("util fast on");
                boolean ok = job != null && job.paused() && job.total() > 100_000 && tps > 0 && jobsModalShowsResume
                    && jobsQueuedSeen.startsWith("1 waiting, set starts in ") && !jobsQueuedSeen.contains("in -1 ms");
                return (ok ? "PASS the monitor listed the server's job (" : "FAIL listed ") + jobsSeen
                    + ", TPS " + String.format(java.util.Locale.ROOT, "%.1f", tps)
                    + (jobsModalShowsResume ? ", with its Resume button" : ", no Resume button in the modal")
                    + "; " + jobsQueuedSeen + (ok ? "); resumed from that button" : "");
            }, 2));   // the second set is its own undo step
    }
}
