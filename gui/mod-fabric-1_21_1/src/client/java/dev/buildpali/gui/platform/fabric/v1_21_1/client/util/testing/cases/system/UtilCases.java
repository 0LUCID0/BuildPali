package dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.cases.system;

import dev.buildpali.core.platform.fabric.v1_21_1.command.PlayerWorkQueue;
import dev.buildpali.core.platform.fabric.v1_21_1.util.SideEffects;
import dev.buildpali.core.logic.edit.operation.ClientUpdateBudget;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.EditorInteractionTestHarness;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessChunks;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.EditorScreenId;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.EditorUiSurface;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.server.MinecraftServer;

import dev.buildpali.gui.integration.SystemCommandHelper;
import dev.buildpali.gui.integration.GuiEditorPackets;
import net.minecraft.util.math.BlockPos;
import java.io.File;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.JobListStore;
import net.minecraft.block.Blocks;
import net.minecraft.block.FenceBlock;
import net.minecraft.block.RedstoneLampBlock;
import net.minecraft.block.ScaffoldingBlock;
import net.minecraft.entity.Entity;
import net.minecraft.registry.Registries;
import net.minecraft.world.GameRules;
import net.minecraft.world.LightType;
import java.util.List;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.EditorInteractionTestHarness.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessFiles.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessLight.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessPlayer.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessUi.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessWorld.*;
import dev.buildpali.core.logic.edit.BlockColorTable;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.Identifier;
import net.minecraft.util.WorldSavePath;

/**
 * Editor harness cases: Util and sys commands, jobs, world rules and sync.
 * <p>Cases are defined here and run in {@link EditorInteractionTestHarness#RUN_ORDER}; order matters (an
 * undo reaches two steps past its own edits, and some cases consume what the one before left).</p>
 * <p>Parts: selection sync to the client · util commands (drain, replacenear, removeabove, extinguish, setlight,
 * pregen) · limits, confirmation and timeouts · global mask/transform/texture and CraftScripts · live job monitor
 */
public final class UtilCases {

    private UtilCases() {}

    public static int rulesPressed = 0;
    public static String jobsSeen = "";
    public static int jobsWait;
    private static final StringBuilder CANCEL_WRONG = new StringBuilder();
    private static int cancelStage;
    private static int cancelMark;
    public static boolean jobsModalShowsResume = false;
    public static String jobsQueuedSeen = "";
    public static boolean worldNotesBefore;
    public static String worldGameTimeSeen = "";
    public static String worldLeverSeen = "";
    /** world.properties_panel's saved view (for its two-button row). */
    public static final String WORLD_VIEW = "bp_harness_view";
    public static boolean jobsQueuedIssued = false;
    public static long rulesVersionAtAct = 0;
    /** world.block_rules: each World-panel lever's label key and the side it is flipped to. */
    public static final String[][] RULE_LEVERS = {
        {"doTileDrops", "false"}, {"buildpaliDoBlockGravity", "false"},
        {"buildpaliDoTrampleFarmland", "false"}, {"buildpaliPlayerInvulnerability", "true"}};
    public static int rulesTicks;
    public static final String[] SLICE_RULES = {"keepInventory", "fallDamage", "doInsomnia", "doMobLoot", "doVinesSpread"};
    public static final Map<String, Boolean> sliceBefore = new HashMap<>();
    public static int sliceTicks;
    public static int mobCrammingBefore, mobTicks, mobStep, mobAt;
    public static boolean mobPatrolBefore;
    public static String mobSeen = "";
    public static final Map<String, Integer> farmBefore = new HashMap<>();
    public static int farmTicks, farmStep, farmAt;
    public static String farmSeen = "";
    public static final Map<String, Integer> bedBefore = new HashMap<>();
    public static int bedTicks, bedStep, bedAt;
    public static String bedSeen = "";
    public static int skyTicks, skyStep, skyAt;
    public static String skySeen = "";
    public static String sliceSeen = "";

    public static String spotId(String rule) {
        return rule == null ? "" : rule;
    }
    public static boolean rulesClicked;
    public static String rulesSeen = "";
    public static int capTicks, capClicks;
    public static boolean capBefore;
    private static boolean busyHookRegistered;
    private static volatile boolean busyTickActive;
    private static volatile boolean busyTickMeasure;
    private static long busyTickStartNs;
    private static final List<Double> BUSY_TICK_MS = new java.util.ArrayList<>();
    private static int busyChatMark;
    private static int busyTickWait;

    private static void ensureBusyHook() {
        if (busyHookRegistered) return;
        busyHookRegistered = true;
        ServerTickEvents.START_SERVER_TICK.register(server -> {
            if (!busyTickActive) return;
            busyTickStartNs = System.nanoTime();
            long target = busyTickStartNs + 25_000_000L;
            while (System.nanoTime() < target) {
                Thread.onSpinWait();
            }
        });
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            if (!busyTickActive || !busyTickMeasure || busyTickStartNs == 0L) return;
            double ms = (System.nanoTime() - busyTickStartNs) / 1_000_000.0;
            synchronized (BUSY_TICK_MS) {
                BUSY_TICK_MS.add(ms);
            }
        });
    }

    private static boolean pacingFrameHookRegistered;
    private static volatile boolean pacingFrameActive;
    private static long pacingLastFrameNs;
    private static volatile long pacingMaxFrameNs;
    private static volatile BlockPos pacingNearCorner;
    private static volatile BlockPos pacingFarCorner;
    private static volatile int pacingTicks;
    private static volatile int nearArrivedTick;
    private static volatile int farArrivedTick;
    private static int pacingPollWait;

    private static void ensurePacingFrameHook() {
        if (pacingFrameHookRegistered) return;
        pacingFrameHookRegistered = true;
        WorldRenderEvents.END.register(ctx -> {
            if (!pacingFrameActive) return;
            long now = System.nanoTime();
            if (pacingLastFrameNs > 0L) {
                pacingMaxFrameNs = Math.max(pacingMaxFrameNs, now - pacingLastFrameNs);
            }
            pacingLastFrameNs = now;
        });
        net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (!pacingFrameActive || client.world == null) return;
            int tick = ++pacingTicks;
            if (nearArrivedTick == 0 && pacingNearCorner != null
                    && client.world.getBlockState(pacingNearCorner).isOf(Blocks.STONE)) {
                nearArrivedTick = tick;
            }
            if (farArrivedTick == 0 && pacingFarCorner != null
                    && client.world.getBlockState(pacingFarCorner).isOf(Blocks.STONE)) {
                farArrivedTick = tick;
            }
        });
    }
    public static String capSeen = "";
    /** util.timeout_stops_generate: gold after the timed-out generate. */
    public static int timeoutGoldBefore = -1;

    /** util.setlight_undo: the probe's light at each stage. */
    public static String lightBefore = "?/?";
    public static String lightSet = "?";
    public static String lightUndone = "?";
    public static String lightRemoved = "?";
    public static String lightRestored = "?";

    /** util.perf_side_effects: the stepper, ticks waited in a stage, and the two light readings. */
    public static int perfStep = 0;
    public static int perfLightOff = -1;
    public static int perfLightDelayed = -1;
    /** When the last step began (the wait for the client's copy is by the clock). */
    public static long perfSince;
    /** Polls (one a tick) a light check waits for its condition: ~20 s, for a runner whose light engine lags. */
    public static final int LIGHT_POLLS = 400;

    /** util.confirm_over_limit: the stepper, and whether the set was held before the confirm. */
    public static int confirmStep = 0;
    public static boolean confirmHeld = false;
    public static boolean rulesInvulnBefore = true;
    public static int rulesDrops = -1;

    /** util.pregen: the spot this run pre-generates, and whether its region file was there before. */
    public static BlockPos pregenAt = BlockPos.ORIGIN;
    public static boolean pregenFileBefore = false;
    public static int pregenWait = 0;
    /** util.pregen: when the pre-generation was sent (its file is looked for up to a minute after). */
    public static long pregenSince;

    /** The world's region file holding {@link #pregenAt}, or null if the save path can't be had. */
    public static File pregenRegionFile() {
        Path save = onServer(sv -> sv.getSavePath(WorldSavePath.ROOT), null);
        if (save == null) return null;
        int rx = (pregenAt.getX() >> 4) >> 5, rz = (pregenAt.getZ() >> 4) >> 5;
        return save.resolve("region").resolve("r." + rx + "." + rz + ".mca").toFile();
    }

    /** A boolean game rule by name (BuildPali's own rules aren't reachable from the gui module's classes). */
    public static boolean ruleOn(MinecraftServer sv, String name) {
        return sv.getOverworld().getGameRules().getBoolean(
            new GameRules.Key<>(name, GameRules.Category.MISC));
    }

    /** This player's side effects on the integrated server (SideEffects.describe()). */
    public static String serverSideEffects() {
        return SideEffects.of(MC.player.getUuidAsString()).describe();
    }

    /** world.properties_panel: the time before it, and whether it opened the right dock. */
    public static long worldTimeBefore = 0L;
    public static boolean worldCycleBefore = true;
    public static boolean worldWeatherCycleBefore = true;
    public static boolean worldKeepInvBefore = false;
    public static int worldTickSpeedBefore = 3;
    public static boolean worldFireBefore = true;
    /** The server's time after the panel's noon, and what dragging the time dial did. */
    public static long worldNoonSeen = -1L;
    public static String worldDialSeen = "";
    public static int tickBoxTicks, tickBoxResizesBefore;
    public static Set<String> tickBoxBounds = new LinkedHashSet<>();
    public static Set<String> tickBoxTexts = new HashSet<>();

    public static void add(List<Case> CASES) {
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

        // 9m) near drain — 물을 실제로 없애는지 (명령이 "성공"만 하는 게 아니라 효과가 있는지).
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
            () -> runCommand("near drain 6"),
            () -> {
                int water = countOf(MC, 23, "minecraft:water");
                int glass = countOf(MC, 23, "minecraft:glass");
                return (water == 0 && glass == 98) ? "PASS water drained to 0, glass shell (98) untouched"
                                    : "FAIL water=" + water + " glass=" + glass + " (expected 0 / 98)";
            }, 3));

        // 9n) near replace — stone 을 dirt 로 실제 치환하는지
        CASES.add(new Case("util.replacenear", 24,
            () -> { selRegion(24, 3, 3); GuiEditorPackets.op("set", "stone"); },
            () -> teleportTo(regionMin(24).add(5, 5, 5)),
            () -> runCommand("near replace stone dirt 6"),
            () -> {
                int stone = countOf(MC, 24, "minecraft:stone");
                int dirt = countOf(MC, 24, "minecraft:dirt");
                return (dirt > 0 && stone == 0)
                    ? "PASS stone->dirt (dirt=" + dirt + ", stone=0)"
                    : "FAIL stone=" + stone + " dirt=" + dirt;
            }, 2));

        // 9o) near remove above — 머리 위 블록을 실제로 걷어내는지
        CASES.add(new Case("util.removeabove", 25,
            () -> { selRegion(25, 4, 2); GuiEditorPackets.op("set", "stone"); },
            () -> teleportTo(regionMin(25).add(5, 1, 5)),
            () -> runCommand("near remove above 4 12"),
            () -> {
                int stone = countOf(MC, 25, "minecraft:stone");
                return (stone == 0) ? "PASS ceiling removed"
                                    : "FAIL stone=" + stone + " (removeabove had no effect)";
            }, 2));

        UtilWorldPanelCases.add(CASES);
        // FastAsyncWorldEdit 의 /confirm — 한도(sys limit)를 넘는 편집은 경고만 하고 그냥 실행됐고, 안내한 "/bp confirm"
        //     은 없는 명령이었다. 한도 10 에 27칸 set 은 멈춰 있다가 sys job confirm 뒤에야 채워진다.
        CASES.add(new Case("util.confirm_over_limit", 163,
            () -> { },
            () -> {
                BlockPos r = regionMin(163);
                runCommand("system configuration limit 10");
                runCommand("selection pos1 " + xyz(r.add(2, 2, 2)).replace(',', ' '));
                runCommand("selection pos2 " + xyz(r.add(4, 4, 4)).replace(',', ' '));
                runCommand("edit set gold_block");
                confirmStep = 0;
                confirmHeld = false;
            },
            () -> { },
            () -> {
                BlockPos r = regionMin(163);
                if (++confirmStep == 10) {
                    confirmHeld = countIn(new BlockPos[]{r.add(2, 2, 2), r.add(4, 4, 4)}, "minecraft:gold_block") == 0;
                    runCommand("system job confirm");
                }
                return confirmStep > 40;
            },
            () -> {
                BlockPos r = regionMin(163);
                int gold = countIn(new BlockPos[]{r.add(2, 2, 2), r.add(4, 4, 4)}, "minecraft:gold_block");
                runCommand("system configuration limit unlimited");
                return (confirmHeld && gold == 27)
                    ? "PASS the 27-block set waited over the limit of 10, and sys job confirm ran it"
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
                    runCommand("mask source gold_block");
                    runCommand("selection pos1 " + xyz(r.add(1, 1, 1)).replace(',', ' '));
                    runCommand("selection pos2 " + xyz(r.add(2, 1, 1)).replace(',', ' '));
                    GuiEditorPackets.op("copy");
                }
                if (step == 10) {
                    runCommand("mask source none");
                    GuiEditorPackets.pasteAt(r.add(1, 1, 6));
                }
                if (step == 20) {
                    runCommand("mask transform offset 0 5 0");
                    runCommand("selection pos1 " + xyz(r.add(8, 1, 8)).replace(',', ' '));
                    runCommand("selection pos2 " + xyz(r.add(8, 1, 8)).replace(',', ' '));
                    runCommand("edit set diamond_block");
                }
                if (step == 35) runCommand("mask transform none");
                return step > 45;
            },
            () -> {
                BlockPos r = regionMin(171);
                boolean onlyGold = serverHas(r.add(1, 1, 6), "minecraft:gold_block") && serverHas(r.add(2, 1, 6), "minecraft:air");
                boolean lifted = serverHas(r.add(8, 6, 8), "minecraft:diamond_block") && serverHas(r.add(8, 1, 8), "minecraft:air");
                runCommand("mask source none");
                runCommand("mask transform none");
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
                runCommand("selection pos1 " + xyz(r.add(2, 2, 2)).replace(',', ' '));
                runCommand("selection pos2 " + xyz(r.add(2, 2, 2)).replace(',', ' '));
                runCommand("edit set color(ff0000)");
                extraStep = 0;
            },
            () -> { },
            // the sets run as jobs, and a pattern reads the limit when its job runs: one at a time
            () -> {
                BlockPos r = regionMin(173);
                if (extraStep == 0) {
                    if (serverHas(r.add(2, 2, 2), "minecraft:air")) return false;
                    runCommand("mask texture red_terracotta|orange_terracotta");
                    runCommand("selection pos1 " + xyz(r.add(5, 2, 2)).replace(',', ' '));
                    runCommand("selection pos2 " + xyz(r.add(5, 2, 2)).replace(',', ' '));
                    runCommand("edit set color(ff0000)");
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
                var picked = Registries.BLOCK.get(Identifier.of(plain));
                // the colours #color picked by: this player's table (the vanilla one for what it lacks)
                var mine = BlockColorTable.forPlayer(MinecraftClient.getInstance().player.getUuidAsString());
                var base = BlockColorTable.vanilla();
                int pc = mine.top(plain) >= 0 ? mine.top(plain) : base.top(plain);
                double contrast = mine.contrast(plain) >= 0 ? mine.contrast(plain) : base.contrast(plain);
                boolean red = pc >= 0 && (pc >> 16 & 0xFF) > 2 * (pc >> 8 & 0xFF) && (pc >> 16 & 0xFF) > 2 * (pc & 0xFF)
                    && contrast >= 0 && contrast <= 5
                    && !dev.buildpali.gui.platform.fabric.v1_21_1.client.creative.BlockCandidateFilter.isFunctional(picked);
                runCommand("mask texture none");
                return (red && limited.equals("red_terracotta"))
                    ? "PASS #color:ff0000 set " + plain + " (red, contrast " + contrast + ", no device); with gtexture on two terracottas it set red_terracotta"
                    : "FAIL without gtexture " + plain + ", with it " + limited;
            }, 2));

        // WorldEdit 의 CraftScripts(/cs, /.s) — /bp 명령 스크립트. $1..$4 를 받아 한 칸을 채우는 스크립트를 run 하면
        //     금이, again 에 새 인수를 주면 두 칸 위에 다이아가 선다.
        CASES.add(new Case("util.perf_side_effects", 175,
            () -> { },
            () -> {
                BlockPos r = regionMin(175);
                teleportLooking(r.add(6, 14, -3), 0f, 45f);
                perfStep = 0;
                perfWait = 0;
                perfLightOff = -1;
                perfLightDelayed = -1;
                runCommand("system configuration performance.lighting off");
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
                        runCommand("system configuration performance.lighting delayed");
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
                        if (perfLightDelayed <= 0 && perfWait < 400) return false;   // ~20 s: a loaded runner lights late
                        runCommand("system configuration performance.lighting on");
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
                        runCommand("system configuration performance.neighbors on");
                        setOne(r.add(6, 2, 5), "redstone_block");
                        perfStep = 5;
                    }
                    case 5 -> {
                        if (!serverHas(r.add(6, 2, 5), "minecraft:redstone_block")) return false;
                        runCommand("system configuration performance.neighbors off");
                        runCommand("system configuration performance.validation on");
                        setOne(r.add(6, 2, 8), "stone");
                        perfStep = 6;
                    }
                    case 6 -> {
                        if (!serverHas(r.add(6, 2, 8), "minecraft:stone")) return false;
                        runCommand("system configuration performance.validation off");
                        runCommand("system configuration performance.update on");
                        setOne(r.add(5, 2, 11), "scaffolding[distance=3,bottom=true]");
                        perfStep = 7;
                    }
                    case 7 -> {
                        if (!serverHas(r.add(5, 2, 11), "minecraft:scaffolding")) return false;
                        runCommand("system configuration performance.update off");
                        runCommand("system configuration performance.entity_ai off");
                        setOne(r.add(9, 2, 8), "emerald_block");
                        perfStep = 8;
                    }
                    case 8 -> {
                        if (!serverHas(r.add(9, 2, 8), "minecraft:emerald_block")) return false;
                        runCommand("system configuration performance.entity_ai on");
                        chatMark = CHAT.size();
                        runCommand("system configuration performance");
                        runCommand("system configuration performance.neighbors delayed");
                        perfWait = 0;
                        perfSince = System.currentTimeMillis();
                        perfStep = 9;
                    }
                    default -> {
                        // the client sees the emerald a packet later: on a loaded runner well past 5 frames
                        boolean seen = MC.world != null && MC.world.getBlockState(r.add(9, 2, 8)).isOf(Blocks.EMERALD_BLOCK);
                        return ++perfWait > 5 && (seen || System.currentTimeMillis() - perfSince > 15_000);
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
                boolean refused = chatSince(chatMark, "can't be delayed") || chatSince(chatMark, "미룰 수 없습니다")
                    || chatSince(chatMark, "지연 불가");
                String settings = serverSideEffects();
                // back to the defaults whatever happened above
                runCommand("system configuration physics off");
                runCommand("system configuration performance.lighting on");
                runCommand("system configuration performance.entity_ai on");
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
                runCommand("selection pos1 " + (r.getX() + 2) + " " + (r.getY() + 1) + " " + (r.getZ() + 2));
                runCommand("selection pos2 " + (r.getX() + 6) + " " + (r.getY() + 1) + " " + (r.getZ() + 6));
                runCommand("edit set stone");
                extraStep = 0;
                perfWait = 0;
            },
            () -> { },
            () -> {
                BlockPos r = regionMin(183);
                BlockPos probe = r.add(4, 3, 4);
                Function<LightType, Integer> light = t -> onServer(sv ->
                    sv.getOverworld().getLightLevel(t, probe), -1);
                switch (extraStep) {
                    case 0 -> {
                        if (!serverHas(r.add(6, 1, 6), "minecraft:stone") || ++perfWait < 10) return false;
                        lightBefore = light.apply(LightType.BLOCK) + "/" + light.apply(LightType.SKY);
                        runCommand("selection pos1 " + (r.getX() + 3) + " " + (r.getY() + 2) + " " + (r.getZ() + 3));
                        runCommand("selection pos2 " + (r.getX() + 5) + " " + (r.getY() + 4) + " " + (r.getZ() + 5));
                        runCommand("edit light block 12");
                        perfWait = 0;
                        extraStep = 1;
                    }
                    case 1 -> {
                        if (light.apply(LightType.BLOCK) != 12 && ++perfWait < LIGHT_POLLS) return false;
                        // and the client got it (what the player sees)
                        int client = MC.world != null ? MC.world.getLightLevel(LightType.BLOCK, probe) : -1;
                        if (client != 12 && perfWait < LIGHT_POLLS) {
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
                        if (light.apply(LightType.BLOCK) == 12 && ++perfWait < LIGHT_POLLS) return false;
                        lightUndone = String.valueOf(light.apply(LightType.BLOCK));
                        runCommand("edit light clear");
                        perfWait = 0;
                        extraStep = 3;
                    }
                    case 3 -> {
                        if (light.apply(LightType.SKY) != 0 && ++perfWait < LIGHT_POLLS) return false;
                        lightRemoved = light.apply(LightType.BLOCK) + "/" + light.apply(LightType.SKY);
                        runCommand("history undo block 1");
                        perfWait = 0;
                        extraStep = 4;
                    }
                    default -> {
                        if (light.apply(LightType.SKY) == 0 && ++perfWait < LIGHT_POLLS) return false;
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

        // WorldEdit 의 //timeout — sys timeout 1 뒤에는 12³ 을 채우는 gen generate 가 시간이 다 돼 멈추고 아무것도
        //     안 놓으며, sys timeout 0(제한 없음) 뒤 같은 명령은 1728 칸을 다 채운다.
        CASES.add(new Case("util.timeout_stops_generate", 145,
            () -> {
                BlockPos r = regionMin(145);
                runCommand("selection pos1 " + xyz(r).replace(',', ' '));
                runCommand("selection pos2 " + xyz(r.add(11, 11, 11)).replace(',', ' '));
                runCommand("system configuration timeout 1");
                runCommand("edit generate gold_block \"sin(x)*cos(z)*sin(y)+cos(x*y) < 3\"");
            },
            () -> timeoutGoldBefore = countOf(MC, 145, "minecraft:gold_block"),
            () -> {
                runCommand("system configuration timeout 0");
                runCommand("edit generate gold_block \"sin(x)*cos(z)*sin(y)+cos(x*y) < 3\"");
            },
            () -> {
                int gold = countOf(MC, 145, "minecraft:gold_block");
                return (timeoutGoldBefore == 0 && gold == 1728)
                    ? "PASS a 1 ms timeout stopped the generate with nothing placed; with no limit it filled all 1728"
                    : "FAIL gold after the 1 ms run " + timeoutGoldBefore + " (want 0), after the unlimited run " + gold + " (want 1728)";
            }, 1));

        // WorldEdit 의 /ex — 네더랙 위 불 셋이 near extinguish 8 로 꺼지고(되돌리기로 돌아옴), 반경 밖 불은 그대로.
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
            () -> runCommand("near extinguish 4"),
            () -> serverHas(regionMin(142).add(10, 2, 2), "minecraft:fire") && playerNear(regionMin(142).add(3, 2, 2), 3.5),
            () -> {
                BlockPos r = regionMin(142);
                int near = 0;
                for (int x = 2; x <= 4; x++) if (serverHas(r.add(x, 2, 2), "minecraft:fire")) near++;
                boolean farKept = serverHas(r.add(10, 2, 2), "minecraft:fire");
                return (near == 0 && farKept)
                    ? "PASS near extinguish 4 put out the three fires near the player; the one 7 blocks off still burns"
                    : "FAIL near fires left " + near + ", far fire kept " + farKept;
            }, 4));

        // WorldEdit 의 //placement — sys placement pos1 2 0 0 뒤에 좌표 없는 shape sphere 는 플레이어가 아니라
        //     pos1 에서 x+2 인 곳을 중심으로 생긴다. 끝나면 player 로 되돌린다.
        CASES.add(new Case("util.placement_pos1", 137,
            () -> {},
            () -> {
                BlockPos r = regionMin(137);
                runCommand("selection pos1 " + xyz(r.add(3, 6, 6)).replace(',', ' '));
                runCommand("system configuration placement pos1 2 0 0");
                runCommand("generate sphere gold_block 1");
                runCommand("system configuration placement player");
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
                runCommand("selection pos1 " + pregenAt.getX() + " 60 " + pregenAt.getZ());
                runCommand("selection pos2 " + (pregenAt.getX() + 31) + " 70 " + (pregenAt.getZ() + 31));
                runCommand("world chunk pregenerate");
                pregenSince = System.currentTimeMillis();
            },
            () -> { },
            // saved and looked for each second, up to a minute: what pre-generating left is written when it is saved,
            // and a CI runner was still making the chunks after a fixed 3 s (its file not there yet). (Saved by the
            // server itself: save-all is a dedicated server's command, and the integrated one answered a parse error.)
            () -> {
                if (++pregenWait % 20 != 0) return false;
                onServer(sv -> sv.saveAll(true, true, true), false);
                File f = pregenRegionFile();
                return (f != null && f.isFile() && f.length() > 0) || System.currentTimeMillis() - pregenSince > 60_000;
            },
            () -> {
                File f = pregenRegionFile();
                boolean there = f != null && f.isFile() && f.length() > 0;
                if (pregenFileBefore) {
                    return "SOFT this run's spot had been generated before (its region file was already there): "
                        + pregenAt.getX() + "," + pregenAt.getZ();
                }
                return (there ? "PASS " : "FAIL ") + "/bp world pregenerate made the four chunks at " + pregenAt.getX() + ","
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
                runCommand("system configuration fast off");   // vanilla placement: the job lasts over a second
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
                if (MC.currentScreen instanceof EditorUiSurface scr) scr.openScreen(EditorScreenId.MONITORING.id);
            },
            // the job is running: pause it as soon as the server lists it; then a second set behind it (inside the
            // first box, so it changes nothing), which the list shows waiting, with when it should start and end
            () -> {
                JobListStore.requestIfStale(50);
                var listed = JobListStore.jobs();
                if (listed.isEmpty()) return ++jobsWait > 300;   // it never started, or it is already over
                if (!listed.get(0).paused()) {
                    runCommand("system job pause all");   // until the list itself says it stopped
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
                boolean resumedViaUi = job != null && MC.currentScreen instanceof EditorUiSurface scr
                    && scr.invokeAction("jobs.item.toggle." + job.number());
                jobsModalShowsResume = job != null && MC.currentScreen instanceof EditorUiSurface scr
                    && (resumedViaUi || scr.isScreenOpen(EditorScreenId.MONITORING.id));
                if (!resumedViaUi && job != null) SystemCommandHelper.sendJobResumeCommand(String.valueOf(job.number()));
                if (MC.currentScreen instanceof EditorUiSurface scr) scr.closeOverlay(EditorScreenId.MONITORING.id);
                runCommand("system configuration fast on");
                boolean ok = job != null && job.paused() && job.total() > 100_000 && tps > 0 && jobsModalShowsResume
                    && jobsQueuedSeen.startsWith("1 waiting, set starts in ") && !jobsQueuedSeen.contains("in -1 ms");
                return (ok ? "PASS the monitor listed the server's job (" : "FAIL listed ") + jobsSeen
                    + ", TPS " + String.format(Locale.ROOT, "%.1f", tps)
                    + (jobsModalShowsResume ? ", with its Resume button" : ", no Resume button in the modal")
                    + "; " + jobsQueuedSeen + (ok ? "); resumed from that button" : "");
            }, 2));   // the second set is its own undo step

        // one edit cancelled from the monitor while it places, one made of many jobs between two of them, and an undo, which
        // says it cannot be cancelled: the first two must leave the region empty, and no step to undo
        CASES.add(new Case("jobs.cancel_takes_back", 193,
            () -> {
                CANCEL_WRONG.setLength(0);
                cancelStage = 0;
                jobsWait = 0;
                cancelMark = CHAT.size();
                runCommand("system configuration fast off");   // vanilla placement: the job lasts over a second
            },
            () -> {},
            () -> {},
            UtilCases::cancelStep,
            () -> {
                runCommand("system configuration fast on");
                return CANCEL_WRONG.isEmpty() && cancelStage == 7
                    ? "PASS a cancelled edit and a cancelled repeated line left nothing; an undo said it runs to its end"
                    : "FAIL stage " + cancelStage + ":" + CANCEL_WRONG;
            }, 0));

        HarnessChunks.alsoHold("edit.busy_tick_budget",
            () -> new BlockPos[]{regionMin(198), regionMin(198).add(31, 0, 31)});
        CASES.add(new Case("edit.busy_tick_budget", 198,
            () -> {
                ensureBusyHook();
                synchronized (BUSY_TICK_MS) { BUSY_TICK_MS.clear(); }
                busyTickWait = 0;
                busyChatMark = CHAT.size();
                runCommand("system configuration fast off");
            },
            () -> {
                BlockPos r = regionMin(198);
                int yLo = Math.min(220, r.getY() + 20);
                GuiEditorPackets.selectPos(1, new BlockPos(r.getX(), yLo, r.getZ()));
                GuiEditorPackets.selectPos(2, new BlockPos(r.getX() + 31, yLo + 15, r.getZ() + 31));
                busyTickActive = true;
                busyTickMeasure = true;
                GuiEditorPackets.op("set", "stone");
            },
            () -> {
                busyTickMeasure = false;
                busyTickActive = false;
            },
            () -> (chatSince(busyChatMark, "blocks in") || chatSince(busyChatMark, "블록 ("))
                || ++busyTickWait > 400,
            () -> {
                busyTickMeasure = false;
                busyTickActive = false;
                runCommand("system configuration fast on");
                BlockPos r = regionMin(198);
                int yLo = Math.min(220, r.getY() + 20);
                boolean placedOk = countIn(
                    new BlockPos[]{new BlockPos(r.getX(), yLo, r.getZ()), new BlockPos(r.getX() + 31, yLo + 15, r.getZ() + 31)},
                    "minecraft:stone") == 16_384;
                List<Double> samples;
                synchronized (BUSY_TICK_MS) {
                    samples = new java.util.ArrayList<>(BUSY_TICK_MS);
                }
                samples.sort(Double::compareTo);
                double median = samples.isEmpty() ? 999.0 : samples.get(samples.size() / 2);
                double limitMs = 50.0 * EditorInteractionTestHarness.perfScale();
                boolean ok = placedOk && samples.size() >= 3 && median <= limitMs;
                return (ok ? "PASS " : "FAIL ") + "ticks=" + samples.size()
                    + ", median=" + String.format(Locale.ROOT, "%.1f", median) + "ms"
                    + " (limit " + String.format(Locale.ROOT, "%.1f", limitMs) + "ms), placed=" + placedOk;
            }, 1));

        HarnessChunks.alsoHold("edit.client_update_pacing",
            () -> {
                BlockPos r = regionMin(199);
                int x0 = (r.getX() >> 4) << 4, z0 = (r.getZ() >> 4) << 4;
                return new BlockPos[]{new BlockPos(x0, 224, z0), new BlockPos(x0 + 63, 224, z0 + 63)};
            });
        CASES.add(new Case("edit.client_update_pacing", 199,
            () -> {
                ensurePacingFrameHook();
                pacingFrameActive = false;
                pacingMaxFrameNs = 0L;
                pacingLastFrameNs = 0L;
                pacingTicks = 0;
                pacingPollWait = 0;
                nearArrivedTick = 0;
                farArrivedTick = 0;
                BlockPos r = regionMin(199);
                int x0 = (r.getX() >> 4) << 4, z0 = (r.getZ() >> 4) << 4;
                pacingNearCorner = new BlockPos(x0 + 1, 225, z0 + 1);
                pacingFarCorner = new BlockPos(x0 + 62, 225, z0 + 62);
                runCommand("system configuration fast on");
                runCommand("system configuration maxClientChunksPerTick 4");
                teleportLooking(new BlockPos(x0 + 2, 244, z0 + 2), -45f, 35f);
            },
            () -> {
                BlockPos r = regionMin(199);
                int x0 = (r.getX() >> 4) << 4, z0 = (r.getZ() >> 4) << 4;
                GuiEditorPackets.selectPos(1, new BlockPos(x0, 224, z0));
                GuiEditorPackets.selectPos(2, new BlockPos(x0 + 63, 239, z0 + 63));
                pacingTicks = 0;
                nearArrivedTick = 0;
                farArrivedTick = 0;
                pacingPollWait = 0;
                pacingLastFrameNs = System.nanoTime();
                pacingFrameActive = true;
                GuiEditorPackets.op("set", "stone");
            },
            () -> pacingFrameActive = false,
            () -> farArrivedTick > 0 || ++pacingPollWait > 300,
            () -> {
                pacingFrameActive = false;
                runCommand("system configuration maxClientChunksPerTick " + ClientUpdateBudget.DEFAULT_CHUNKS_PER_TICK);
                BlockPos r = regionMin(199);
                int x0 = (r.getX() >> 4) << 4, z0 = (r.getZ() >> 4) << 4;
                boolean placedOk = countIn(
                    new BlockPos[]{new BlockPos(x0, 224, z0), new BlockPos(x0 + 63, 239, z0 + 63)},
                    "minecraft:stone") == 65_536;
                int spread = farArrivedTick - nearArrivedTick;
                double maxFrameMs = pacingMaxFrameNs / 1_000_000.0;
                boolean ok = placedOk && nearArrivedTick > 0 && farArrivedTick > 0
                    && nearArrivedTick < farArrivedTick && spread >= 2;
                return (ok ? "PASS " : "FAIL ") + "nearTick=" + nearArrivedTick
                    + ", farTick=" + farArrivedTick + ", spread=" + spread
                    + ", maxFrame=" + String.format(Locale.ROOT, "%.1f", maxFrameMs) + "ms, placed=" + placedOk;
            }, 1));
    }

    private static void cancelSelect() {
        BlockPos r = regionMin(193);
        int yLo = r.getY() + 14;
        GuiEditorPackets.selectPos(1, new BlockPos(r.getX() - 40, yLo, r.getZ() - 40));
        GuiEditorPackets.selectPos(2, new BlockPos(r.getX() + 119, Math.min(319, yLo + 59), r.getZ() + 119));
    }

    /** How many of a few cells all over the box, and of the repeated line, hold stone on the server: the client sees it some ticks later. */
    private static int cancelStone() {
        return onServer(server -> cancelStone(server.getOverworld()), -1);
    }

    private static int cancelStone(net.minecraft.world.World world) {
        BlockPos r = regionMin(193);
        int yLo = r.getY() + 14, yHi = Math.min(319, yLo + 59), stone = 0;
        for (int x = -40; x <= 119; x += 53) {
            for (int z = -40; z <= 119; z += 53) {
                for (int y : new int[]{yLo, (yLo + yHi) / 2, yHi}) {
                    if (world.getBlockState(new BlockPos(r.getX() + x, y, r.getZ() + z)).isOf(Blocks.STONE)) stone++;
                }
            }
        }
        for (int i = 0; i < 400; i += 3) if (world.getBlockState(cancelLineCell(i)).isOf(Blocks.STONE)) stone++;
        return stone;
    }

    private static BlockPos cancelLineCell(int i) {
        BlockPos r = regionMin(193);
        return new BlockPos(r.getX() + i % 20, r.getY() + 2, r.getZ() + i / 20);
    }

    /** The next step of jobs.cancel_takes_back; true when it is over or stands still. */
    private static boolean cancelStep() {
        boolean en = chatSince(cancelMark, "blocks taken back"), ko = chatSince(cancelMark, "칸을 되돌렸습니다");
        if (++jobsWait > 1200) return true;
        switch (cancelStage) {
            case 0 -> {   // the case before may still be undoing its own edit
                var earlier = PlayerWorkQueue.get(MC.player.getUuidAsString());
                if (earlier != null && !earlier.isIdle()) return false;
                cancelMark = CHAT.size();
                cancelSelect();
                GuiEditorPackets.op("set", "stone");
                cancelStage = 1;
            }
            case 1 -> {
                JobListStore.requestIfStale(50);
                var jobs = JobListStore.jobs();
                if (jobs.isEmpty() || jobs.get(0).percent() < 20) return false;
                if (!(MC.currentScreen instanceof EditorUiSurface scr)
                    || !scr.invokeAction("jobs.item.cancel." + jobs.get(0).number())) {
                    CANCEL_WRONG.append(" the monitor's cancel button did nothing;");
                }
                cancelStage = 2;
            }
            case 2 -> {
                if (!en && !ko) return false;
                int left = cancelStone();
                if (left != 0) CANCEL_WRONG.append(" the cancelled set left ").append(left).append(" of its cells;");
                BlockPos r = regionMin(193);
                cancelMark = CHAT.size();
                runCommand("edit set stone at=" + r.getX() + "+$i," + (r.getY() + 2) + "," + r.getZ() + "+$j for=(j=0..19,i=0..19)");
                cancelStage = 3;
            }
            case 3 -> {
                if (!isBlock(cancelLineCell(6), "minecraft:stone")) return false;
                runCommand("system job cancel");
                cancelStage = 4;
            }
            case 4 -> {
                if (!chatSince(cancelMark, "Earlier parts of that edit") && !chatSince(cancelMark, "그 편집이 앞서 바꾼")) return false;
                int left = cancelStone();
                if (left != 0) CANCEL_WRONG.append(" the cancelled line left ").append(left).append(" cells;");
                if (isBlock(cancelLineCell(399), "minecraft:stone")) CANCEL_WRONG.append(" the line ran to its end;");
                cancelMark = CHAT.size();
                cancelSelect();
                GuiEditorPackets.op("set", "stone");
                cancelStage = 5;
            }
            case 5 -> {
                if (!chatSince(cancelMark, "blocks in") && !chatSince(cancelMark, "블록 (")) return false;
                cancelMark = CHAT.size();
                runCommand("history undo");
                runCommand("system job cancel");
                cancelStage = 6;
            }
            default -> {
                if (cancelStone() != 0) return false;
                if (!chatSince(cancelMark, "must finish") && !chatSince(cancelMark, "진행 중인 되돌리기와 다시 실행, 취소한 편집의 원상복구는 끝까지 진행됩니다.")) {
                    CANCEL_WRONG.append(" an undo did not say it runs to its end;");
                }
                cancelStage = 7;
                return true;
            }
        }
        return false;
    }
}
