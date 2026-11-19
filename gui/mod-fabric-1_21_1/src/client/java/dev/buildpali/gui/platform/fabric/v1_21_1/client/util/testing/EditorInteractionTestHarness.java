package dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing;

import dev.buildpali.gui.integration.CommandBuilder;
import dev.buildpali.gui.integration.SystemCommandHelper;
import dev.buildpali.gui.integration.ShapeCommandHelper;
import dev.buildpali.gui.integration.GenCommandHelper;
import dev.buildpali.gui.integration.CommandContextHelper;
import dev.buildpali.gui.integration.ClipboardCommandHelper;
import dev.buildpali.gui.integration.BrushCommandHelper;
import dev.buildpali.gui.integration.EditCommandHelper;
import dev.buildpali.gui.integration.GuiEditorPackets;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliOwoMainScreen;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.util.ScreenshotRecorder;
import net.minecraft.registry.RegistryKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.GameMode;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.biome.BiomeKeys;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import com.mojang.brigadier.tree.ArgumentCommandNode;
import com.mojang.brigadier.tree.CommandNode;
import com.mojang.brigadier.tree.LiteralCommandNode;
import dev.buildpali.gui.integration.SelectionCommandHelper;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.accessor.MinecraftClientAccessor;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.camera.EditorCameraManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.gizmo.SelectionGrabHandler;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.input.ViewportRaycastManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.DockablePanel;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.render.BlueprintThumbnailTexture;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.render.GhostBlockRenderer;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.AnimatedRebuild;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.AnnotationStore;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.CapabilityState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.ClipboardGhostStore;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.HistoryListStore;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.JobListStore;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.ClipboardHistoryStore;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.NbtViewStore;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.SavedViewStore;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.SchematicListStore;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.SelectionShapeStore;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.WorldRuleStore;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.tab.TabManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.LeverComponent;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.view.PanelViews;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.CropBlock;
import net.minecraft.block.FenceBlock;
import net.minecraft.block.MapColor;
import net.minecraft.block.MushroomBlock;
import net.minecraft.block.PlantBlock;
import net.minecraft.block.RedstoneLampBlock;
import net.minecraft.block.ScaffoldingBlock;
import net.minecraft.block.SlabBlock;
import net.minecraft.block.SnowBlock;
import net.minecraft.block.StairsBlock;
import net.minecraft.block.entity.SignBlockEntity;
import net.minecraft.client.option.CloudRenderMode;
import net.minecraft.client.resource.language.I18n;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.entity.Entity;
import net.minecraft.entity.FallingBlockEntity;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.MovementType;
import net.minecraft.entity.decoration.DisplayEntity;
import net.minecraft.inventory.Inventory;
import net.minecraft.item.BlockItem;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtSizeTracker;
import net.minecraft.network.packet.c2s.play.ClientCommandC2SPacket;
import net.minecraft.registry.Registries;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.server.command.CommandOutput;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.state.property.BooleanProperty;
import net.minecraft.state.property.Properties;
import net.minecraft.text.HoverEvent;
import net.minecraft.text.Style;
import net.minecraft.text.Text;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.GameRules;
import net.minecraft.world.Heightmap;
import net.minecraft.world.LightType;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessFiles.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessLight.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessPlayer.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessUi.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessWorld.*;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.input.InputGate;
import it.unimi.dsi.fastutil.longs.Long2ObjectLinkedOpenHashMap;
import java.util.Arrays;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.BooleanSupplier;
import net.minecraft.client.gui.screen.AccessibilityOnboardingScreen;
import net.minecraft.client.gui.screen.DisconnectedScreen;
import net.minecraft.client.gui.screen.TitleScreen;
import net.minecraft.resource.DataConfiguration;
import net.minecraft.server.world.ChunkHolder;
import net.minecraft.server.world.ServerChunkLoadingManager;
import net.minecraft.world.Difficulty;
import net.minecraft.world.gen.GeneratorOptions;
import net.minecraft.world.gen.WorldPresets;
import net.minecraft.world.level.LevelInfo;

/**
 * 인게임 에디터 상호작용 회귀 테스트 하네스 (Editor Interaction Regression Harness).
 *
 * <p>{@code -Dbuildpali.editorTest=true} 로 활성화된다. Axiom 스타일 인터랙티브
 * 경로(도구 선택 → 뷰포트 좌표 → 실시간 적용)를 실제 C2S 패킷({@link GuiEditorPackets})
 * 으로 구동하고, 통합 서버 월드에 실제로 블록이 바뀌었는지 + {@code /bp history undo}
 * 로 되돌아가는지(비파괴성)를 클라이언트 월드에서 검증한다.</p>
 *
 * <p>각 케이스는 독립된 X 오프셋 영역에서 실행되므로 서로 간섭하지 않는다.
 * 모든 케이스 종료 후 결과 표를 로그와 {@code editor-test-report.txt} 로 출력하고
 * 스크린샷을 저장한 뒤 클라이언트를 종료한다.</p>
 */
public final class EditorInteractionTestHarness {

    static final Logger LOGGER = LoggerFactory.getLogger("buildpali-editor-test");

    private EditorInteractionTestHarness() {}

    // ------------------------------------------------------------------ state
    enum Phase { WAIT_WORLD, SETTLE, READY, OPEN_EDITOR, RUN, AUDIT, REPORT, QUIT, BENCH, LAYOUT, DONE }

    static Phase phase = Phase.WAIT_WORLD;
    static int timer = 0;
    /** The case grid sits in one of LANES lanes around the world spawn, each LANE_DEPTH deep (the grid needs ~630). */
    static final int LANES = 8;
    static final int LANE_DEPTH = 768;

    /** Ticks waited in READY for the world's own light to settle, and the most worth waiting (~30 s). */
    static int readyTicks = 0;
    static final int READY_TIMEOUT_TICKS = 600;
    static int waitTicks = 0;
    /** Why the run stopped early, if it did (shown in the report). */
    static String harnessError = null;

    /** brush.transform_and_smask, util.gsmask_gtransform: the stepper. */
    static int extraStep = 0;
    static int perfWait = 0;
    /** The last click-to-copy value a chat line carried. */
    static String copiedCode = "";

    static BlockPos anchor;           // 첫 테스트 영역의 기준점
    static final int REGION = 12;     // 영역 한 변 (블록)
    static final int SPACING = 18;    // 케이스별 간격
    static final int PER_ROW = 6;     // 한 줄에 놓는 케이스 수 (렌더 거리 내로 제한)

    static final List<Case> CASES = new ArrayList<>();
    static int caseIndex = 0;
    static int step = 0;              // 케이스 내부 서브스텝
    static final List<Result> RESULTS = new ArrayList<>();

    // --------------------------------------------------------------- registration
    public static void register() {
        if (!Boolean.getBoolean("buildpali.editorTest")) return;
        LOGGER.info("[EditorTest] Editor Interaction Regression Harness ENABLED (-Dbuildpali.editorTest=true)");
        // the real mouse and keyboard left out for the run: someone at the computer does not move its cursor, press
        // its buttons or hold its keys
        InputGate.harness = true;
        // A run goes on with the window in the background: focus lost opened the pause menu, and a paused integrated
        // server stops ticking — an edit mid-way stopped where it was (the bench's 4M set "froze" for minutes).
        // Set in memory each tick, for the harness's run.
        ClientTickEvents.END_CLIENT_TICK.register(c -> {
            if (c.options != null) c.options.pauseOnLostFocus = false;
            // the game hands mouse moves (drags) to a screen only while its window has focus: with another window in
            // front during a long run, every drag case got a press and a release and nothing between
            // (the flag only: the focus-change handler also lays the editor out again, every tick)
            if (!c.isWindowFocused()) markFocused(c);
            holdWindow(c);
        });
        ClientTickEvents.END_CLIENT_TICK.register(EditorInteractionTestHarness::tick);
        // the matrices the world was really drawn with, for viewport.cursor_ray_on_cursor
        net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents.END.register(ctx -> {
            worldProj.set(ctx.projectionMatrix());
            worldView.set(ctx.positionMatrix());
            worldFrames++;
        });
        // a refused command only tells the player, in chat: keep the game messages for the cases to read
        net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents.GAME.register((message, overlay) -> {
            if (overlay) {
                OVERLAY.add(message.getString());
                return;
            }
            List<ChatLink> links = linksOf(message);
            // a click-to-copy value (/bp schem code's share code)
            for (ChatLink l : links) if (l.click().startsWith("copy_to_clipboard:")) copiedCode = l.click().substring("copy_to_clipboard:".length());
            synchronized (CHAT) {
                CHAT.add(message.getString());
                CHAT_LINKS.add(links);
            }
        });
    }

    // ---------------------------------------------------------------- main loop
    static boolean windowHeld;

    /**
     * The window's size held for the run: not resizable (no border to drag, no maximize). A size changed mid-run lays
     * the editor out again, and every case aims and clicks by that layout. Moving it, covering it with other windows
     * and minimizing it stay free (minimized, the game draws fewer frames: the run is slower, not different).
     */
    static void holdWindow(MinecraftClient c) {
        if (windowHeld || c.getWindow() == null) return;
        org.lwjgl.glfw.GLFW.glfwSetWindowAttrib(c.getWindow().getHandle(), org.lwjgl.glfw.GLFW.GLFW_RESIZABLE,
            org.lwjgl.glfw.GLFW.GLFW_FALSE);
        windowHeld = true;
    }

    static void markFocused(MinecraftClient c) {
        try {
            var f = MinecraftClient.class.getDeclaredField("windowFocused");
            f.setAccessible(true);
            f.setBoolean(c, true);
        } catch (ReflectiveOperationException ignored) { }
    }

    static void tick(MinecraftClient client) {
        // minimized: paused until it is up again (its size goes to nothing and back, laying the editor out each time;
        // a case running then aimed and clicked by the wrong layout)
        if (client.getWindow() != null && org.lwjgl.glfw.GLFW.glfwGetWindowAttrib(client.getWindow().getHandle(),
                org.lwjgl.glfw.GLFW.GLFW_ICONIFIED) == org.lwjgl.glfw.GLFW.GLFW_TRUE) return;
        try {
            timer++;
            if (waitTicks > 0) { waitTicks--; return; }

            switch (phase) {
                case WAIT_WORLD -> {
                    if (client.world == null && timer > 100) openOrCreateWorld(client);
                    // a world the harness is making gets 3 minutes (spawn chunks of a new world generate first)
                    if ((client.world != null && client.player != null) || timer > (worldStarted ? 3600 : 1200)) {
                        phase = Phase.SETTLE;
                        waitTicks = 60; // 청크 로드 안정화
                    }
                }
                case SETTLE -> setup(client);
                case READY -> {
                    // the world the quick-play run just loaded is still lighting its chunks: light read by the first
                    // case (edit.section_fill compares two sites') was of a world still settling
                    if (!lightSettled() && ++readyTicks < READY_TIMEOUT_TICKS) {
                        waitTicks = 1;
                        return;
                    }
                    LOGGER.info("[EditorTest] world settled after {} ticks{}", readyTicks,
                        readyTicks >= READY_TIMEOUT_TICKS ? " (gave up waiting for the light engine)" : "");
                    phase = Phase.OPEN_EDITOR;
                    waitTicks = 20;
                }
                case OPEN_EDITOR -> {
                    LOGGER.info("[EditorTest] Opening BuildPali editor screen");
                    client.setScreen(new BuildPaliOwoMainScreen());
                    phase = Phase.RUN;
                    waitTicks = 20;
                }
                case RUN -> runCases(client);
                case AUDIT -> runCommandAudit(client);
                case REPORT -> report(client);
                case BENCH -> { if (EditSpeedBenchmark.tick(client)) phase = Phase.DONE; }
                case LAYOUT -> { if (LayoutAudit.tick(client)) phase = Phase.QUIT; }
                case QUIT -> quitWhenSettled(client);
                case DONE -> { /* no-op */ }
            }
        } catch (Throwable t) {
            LOGGER.error("[EditorTest] harness tick failed", t);
            if (harnessError == null) harnessError = "harness tick failed in " + phase + ": " + t;
            phase = Phase.REPORT;
        }
    }

    /** The world runClient's --quickPlaySingleplayer names (gui/mod-fabric-1_21_1/build.gradle.kts). */
    static final String WORLD = "새로운 세계";
    /** Seed of a world the harness makes itself: the same terrain every time it has to. */
    static final long WORLD_SEED = 20260927L;
    static boolean worldStarted = false;

    /**
     * Quick play only opens a world that exists (a missing one ends on the "disconnected" screen), and on a fresh run
     * dir the first-launch accessibility screen holds it back too — both happened once the run dir was deleted. Still
     * on one of those screens after 5 s: dismiss the onboarding for good, then open the world, making it first if it's
     * gone (creative, cheats on, peaceful, fixed seed).
     */
    static void openOrCreateWorld(MinecraftClient client) {
        if (worldStarted) return;
        var screen = client.currentScreen;
        if (!(screen instanceof TitleScreen
            || screen instanceof DisconnectedScreen
            || screen instanceof AccessibilityOnboardingScreen)) return;
        worldStarted = true;
        if (client.options.onboardAccessibility) {
            client.options.onboardAccessibility = false;
            client.options.write();
        }
        var loader = client.createIntegratedServerLoader();
        var parent = new TitleScreen();
        if (client.getLevelStorage().levelExists(WORLD)) {
            LOGGER.info("[EditorTest] quick play didn't open '{}': opening it", WORLD);
            loader.start(WORLD, () -> client.setScreen(parent));
            return;
        }
        LOGGER.warn("[EditorTest] world '{}' is missing: creating it (seed {})", WORLD, WORLD_SEED);
        var info = new LevelInfo(WORLD, GameMode.CREATIVE, false,
            Difficulty.PEACEFUL, true, new GameRules(), DataConfiguration.SAFE_MODE);
        loader.createAndStart(WORLD, info, new GeneratorOptions(WORLD_SEED, true, false),
            WorldPresets::createDemoOptions, parent);
    }

    // ------------------------------------------------------------------- setup
    static void setup(MinecraftClient client) {
        MC = client;
        if (client.player == null || client.world == null) {
            harnessError = "the quick-play world never loaded (waited " + timer / 20 + " s)";
            phase = Phase.REPORT;
            return;
        }
        // 케이스 격자는 월드 스폰을 기준으로 잡고, 실행마다 LANES 개의 줄 중 하나를 쓴다. 예전에는 "플레이어의 지금
        //     위치 + 6"이었는데, 실행이 끝나면 플레이어는 격자 끝(z 로 630칸 너머)에 서 있고 그 자리가 다음 실행의
        //     기준이 됐다 — 실행마다 수백 칸씩 밀려나 z 가 108,000 까지 갔고 개발 월드가 3.1 GB 로 불었다. 이제는
        //     스폰 주변 고리 안에서만 돈다(줄을 나누는 이유: 중단된 실행이 남긴 블록을 바로 다음 실행이 만나지 않게).
        BlockPos spawn = MC.world.getSpawnPos();
        int lane = Integer.getInteger("buildpali.editorTest.lane", (int) ((System.currentTimeMillis() / 1000) % LANES)) % LANES;
        anchor = new BlockPos(spawn.getX() + 64, 250, spawn.getZ() + 64 + lane * LANE_DEPTH);
        LOGGER.info("[EditorTest] anchor {} (spawn {}, lane {} of {})", anchor, spawn, lane, LANES);
        teleportTo(anchor.add(-4, 2, -4));   // the grid, not wherever the last run left the player

        MinecraftServer server = client.getServer();
        if (server != null) {
            server.execute(() -> {
                try {
                    ServerPlayerEntity sp = server.getPlayerManager().getPlayer(client.player.getUuid());
                    if (sp != null) {
                        server.getPlayerManager().addToOperators(sp.getGameProfile()); // 커맨드/브러시 권한 확보
                        sp.changeGameMode(GameMode.CREATIVE);
                    }
                } catch (Throwable t) {
                    LOGGER.warn("[EditorTest] operator elevation skipped: {}", t.toString());
                }
                // Noon, sun stopped, for the whole run (put back in report). A full run outlasts a Minecraft day, so
                // night came partway through and the viewport stayed dark ("the screen goes black in the middle").
                var world = server.getOverworld();
                var cycle = world.getGameRules().get(GameRules.DO_DAYLIGHT_CYCLE);
                runCycleWas = cycle.get();
                runTimeWas = world.getTimeOfDay();
                cycle.set(false, server);
                world.setTimeOfDay(runTimeWas - runTimeWas % 24000L + 6000L);
            });
        }
        if (client.interactionManager != null) client.interactionManager.setGameMode(GameMode.CREATIVE);

        // -PeditorTestFlag=bench: the edit speed benchmark instead of the cases
        if (Boolean.getBoolean("buildpali.editorTest.bench") || Boolean.getBoolean("buildpali.editorTest.bench_fresh")) {
            LOGGER.info("[EditorTest] edit speed benchmark instead of the cases");
            phase = Phase.BENCH;
            waitTicks = 40;
            return;
        }

        // -PeditorTestFlag=layout: every panel and modal measured at several screen sizes instead of the cases
        if (Boolean.getBoolean("buildpali.editorTest.layout") || Boolean.getBoolean("buildpali.editorTest.layoutShots")) {
            LOGGER.info("[EditorTest] layout audit instead of the cases");
            client.setScreen(new BuildPaliOwoMainScreen());
            phase = Phase.LAYOUT;
            waitTicks = 40;
            return;
        }

        buildCases();
        // -PeditorTestOnly=a,b → just those cases, no command audit (quick diagnosis runs)
        String only = System.getProperty("buildpali.editorTest.only", "").trim();
        if (!only.isEmpty()) {
            Set<String> names = new HashSet<>(Arrays.asList(only.split(",")));
            // "row.*": every case whose name starts with "row."
            CASES.removeIf(c -> !names.contains(c.name())
                && names.stream().noneMatch(n -> n.endsWith("*") && c.name().startsWith(n.substring(0, n.length() - 1))));
            filtered = true;
        }
        // -PeditorTestLevel=contract,integration,e2e: just those levels (the command audit only in a full run)
        String levels = System.getProperty("buildpali.editorTest.level", "").trim().toLowerCase(Locale.ROOT);
        if (!levels.isEmpty()) {
            Set<String> keep = new HashSet<>(Arrays.asList(levels.split(",")));
            for (String k : keep) {
                if (Arrays.stream(Level.values()).noneMatch(l -> l.key().equals(k))) {
                    harnessError = "unknown test level '" + k + "' (contract, integration, e2e)";
                }
            }
            CASES.removeIf(c -> !keep.contains(levelOf(c.name()).key()));
            if (keep.size() < Level.values().length) filtered = true;
        }
        LOGGER.info("[EditorTest] anchor={} , {} cases queued{}", anchor, CASES.size(), filtered ? " (filtered)" : "");
        phase = Phase.READY;
        waitTicks = 20;
    }

    // ------------------------------------------------------------------- cases
    /** 한 케이스: prep(밑작업) → act(실제 인터랙션) → verify → undo → verifyRestored. */
    /**
     * {@code region} is the test region the case edits; the undo check snapshots and
     * compares exactly that one. (It used to compare region #caseIndex, which drifted
     * from the hardcoded region numbers as cases were inserted — 27 of 36 restore
     * checks were looking at the wrong region.)
     */
    record Case(String name, int region, Runnable prep, Runnable act, Runnable act2,
                        BooleanSupplier act2Ready,
                        Supplier<String> verify, int undoTimes) {
        /** Most cases need no second step. */
        Case(String name, int region, Runnable prep, Runnable act, Supplier<String> verify, int undoTimes) {
            this(name, region, prep, act, null, null, verify, undoTimes);
        }

        /** act2 after a fixed delay — enough when the gap is our own work queue. */
        Case(String name, int region, Runnable prep, Runnable act, Runnable act2, Supplier<String> verify, int undoTimes) {
            this(name, region, prep, act, act2, null, verify, undoTimes);
        }
    }

    /**
     * Max ticks step 2 waits on {@code act2Ready} (work on threads we don't own, e.g. WorldEdit's). It covers a whole
     * gate, and the fill cases' waits for the light engine (four of them, 10 quiet ticks each) run inside one.
     */
    static final int ACT2_GATE_TIMEOUT = 6000;   // the tool sweep waits up to 20 s for a job, more than once a case
    static int gateTicks = 0;
    /** Polls of the undo check (2 ticks apart) before a region counts as not restored: ~5 s. */
    static final int RESTORE_TIMEOUT_TICKS = 50;
    static int restoreWaitTicks = 0;

    record Result(String name, boolean applied, boolean restored, String detail) {}

    static BlockPos regionMin(int idx) {
        return anchor.add((idx % PER_ROW) * SPACING, 0, (idx / PER_ROW) * SPACING);
    }

    static BlockPos regionCenter(int idx) {
        return regionMin(idx).add(REGION / 2, REGION / 2, REGION / 2);
    }

    /** 영역 내 non-air 블록 수. */
    static int solidCount(MinecraftClient client, int idx) {
        BlockPos min = regionMin(idx);
        int n = 0;
        for (int dx = 0; dx < REGION; dx++)
            for (int dy = 0; dy < REGION; dy++)
                for (int dz = 0; dz < REGION; dz++) {
                    BlockPos b = min.add(dx, dy, dz);
                    if (client.world != null && !client.world.getBlockState(b).isAir()) n++;
                }
        return n;
    }

    static MinecraftClient MC;

    /** Polls spent waiting for a case region's chunks to load on the client (5 ticks apart). */
    static int chunkWaitTicks = 0;
    static final int CHUNK_WAIT_TIMEOUT_TICKS = 40;   // ~10 s

    /** Whether every chunk the region spans is loaded in the client world. */
    static boolean regionLoaded(MinecraftClient client, int idx) {
        if (client.world == null) return false;
        BlockPos min = regionMin(idx), max = min.add(REGION - 1, 0, REGION - 1);
        for (int cx = min.getX() >> 4; cx <= max.getX() >> 4; cx++)
            for (int cz = min.getZ() >> 4; cz <= max.getZ() >> 4; cz++)
                if (!client.world.getChunkManager().isChunkLoaded(cx, cz)) return false;
        return true;
    }
    static boolean worldSidebarOpened = false;

    /** Only some cases were asked for (-PeditorTestOnly): the command audit is skipped. */
    static boolean filtered = false;


    /**
     * How far a case reaches: the harness's test levels (the unit tests are the JUnit suites, {@code gradlew test},
     * run without the game).
     * <ul>
     * <li>{@code CONTRACT}: checks inside the running game that neither edit the world nor drive the UI (every command
     *     documented and parsing, every help page, every icon loading). Fast; a failure means a wiring gap.</li>
     * <li>{@code INTEGRATION}: an operation through the real path, a packet or a command (or a player's click packet)
     *     to the server, checked on the world it changed, then undone and compared cell by cell.</li>
     * <li>{@code E2E}: the screens a player uses, clicks, scrolls, typing and keys on the real owo UI (and the
     *     viewport's gizmo and camera), checked on what the server then did and what the screen shows.</li>
     * </ul>
     * A full run goes level by level (contract, integration, e2e), each in {@link #RUN_ORDER}'s order;
     * {@code -PeditorTestLevel=contract,e2e} runs only those levels. A case is INTEGRATION unless {@link #CONTRACT_CASES}
     * or {@link #E2E_CASES} lists it (adding a case: RUN_ORDER, and its level's list if it is one of those). Cases
     * that hand something on (a file saved, an edit left standing for the next to undo) must share a level, or the
     * sort pulls them apart: schem.browser_folder_pick opens a panel but stays INTEGRATION, between the case that
     * saves its file and the one that uses its copy.
     */
    enum Level {
        CONTRACT, INTEGRATION, E2E;

        String key() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    /** The contract checks (see {@link Level}). */
    static final String[] CONTRACT_CASES = {
        "commands.documented_paths_parse", "ui.icons_load", "ui.activities_cover_panels", "commands.gui_buttons_parse",
        "help.covers_every_command", "help.bare_equals_help"
    };

    /** The cases that drive the UI (see {@link Level}). */
    static final String[] E2E_CASES = {
        "gizmo.extrude_carve", "gizmo.drag_move_negative", "gizmo.drag_face_contract", "gizmo.drag_extrude", "gizmo.no_tool_drag_moves", "gizmo.no_tool_face_extrudes", "gizmo.alt_drag_stacks", "gizmo.menu_flip", "mouse.box_select_drag", "mouse.box_select_second", "mouse.box_face_resize", "mouse.face_extrudes", "mouse.arrow_moves", "mouse.arrow_moves_up_over_itself", "mouse.ring_turns", "mouse.ring_turn_keeps_round_it", "mouse.undo_puts_selection_back", "mouse.handle_menu_and_click", "mouse.brush_stroke", "mouse.shape_click", "mouse.eyedropper_and_click_replace",
        "clipboard.paste_at_preview", "camera.editor_cam_moves_view", "selection.magic_select_exact",
        "world.properties_panel", "world.time_field", "world.tick_box_steady", "ui.every_panel_and_modal_opens",
        "ui.side_buttons_follow_docks", "ui.dock_follows_active_tab", "ui.quick_brush_options_only", "ui.quick_tool_options_only", "ui.brush_picker", "ui.feature_tool", "ui.structure_tool", "ui.text_tool", "ui.palette_hub", "ui.tool_groups", "ui.pattern_bar", "ui.material_typed", "ui.splitter_keeps_right_bar", "camera.t_teleports_player",
        "biome.panel_picks_biome", "annotations.pin_and_draw", "palette.pick_block", "world.block_rules",
        "world.capability_tiles", "world.slice_rules", "world.sky_clock", "world.bed_detail", "world.farm_detail",
        "world.mob_detail", "tool.clentaminator", "window.animated_rebuild", "tool.superpickaxe_area",
        "ui.style_editor_recolors", "keys.ctrl_z_undoes", "keys.r_rotates_clipboard", "keys.ctrl_c_ctrl_v",
        "schem.browser_thumbnail", "schem.rich_thumbnail", "tool.paste_place_click", "clip.history_modal",
        "settings.ai_provider_key", "settings.pages_apply", "creative.hotbar_history", "tools.click_replace",
        "tools.sculpt_mode", "settings.survives_resize", "ui.modals_follow_resize", "ui.responsive_and_viewport_bar", "ui.palette_fits_small_screen", "ui.statusbar_fits_small_screen",
        "brush.stroke_follows_ground", "gizmo.ring_rotate", "viewport.cursor_ray_on_cursor", "jobs.monitor_live"
    };

    /** A case's level. */
    static Level levelOf(String name) {
        if (Arrays.asList(CONTRACT_CASES).contains(name)) return Level.CONTRACT;
        if (Arrays.asList(E2E_CASES).contains(name) || name.startsWith("row.")) return Level.E2E;
        return Level.INTEGRATION;
    }

    /** Every case, in the order the harness runs them (cases are defined in the *Cases files by domain). */
    static final String[] RUN_ORDER = {
        "brush.sphere",
        "shape.sphere",
        "shape.cylinder",
        "selection.set",
        "selection.walls",
        "brush.replace_mask",
        "selection.stack",
        "selection.move",
        "tool.tree",
        "brush.raise",
        "selection.expand",
        "selection.clone",
        "brush.flatten",
        "brush.paint",
        "brush.scatter",
        "shape.hollow_sphere",
        "shape.torus",
        "sync.selection_s2c",
        "clipboard.copy_paste",
        "clipboard.rotate",
        "util.drain",
        "util.replacenear",
        "util.removeabove",
        "gizmo.rotate_inplace",
        "gizmo.flip_inplace",
        "clipboard.apply_hollow",
        "clipboard.history_undo",
        "clipboard.apply_center",
        "gizmo.extrude_out",
        "gizmo.extrude_carve",
        "gizmo.drag_move_negative",
        "gizmo.drag_face_contract",
        "gizmo.drag_extrude", "gizmo.no_tool_drag_moves", "gizmo.no_tool_face_extrudes", "gizmo.alt_drag_stacks", "gizmo.menu_flip", "mouse.box_select_drag", "mouse.box_select_second", "mouse.box_face_resize", "mouse.face_extrudes", "mouse.arrow_moves", "mouse.arrow_moves_up_over_itself", "mouse.ring_turns", "mouse.ring_turn_keeps_round_it", "mouse.undo_puts_selection_back", "mouse.handle_menu_and_click", "mouse.brush_stroke", "mouse.shape_click", "mouse.eyedropper_and_click_replace",
        "schem.worldedit_interop",
        "state.paste_keeps_facing",
        "state.undo_restores_facing",
        "state.rotate_turns_facing",
        "state.rotate_all_properties",
        "state.flip_all_properties",
        "state.flip_y_slab",
        "history.snapshot_keeps_state",
        "clipboard.preview_follows_load",
        "clipboard.paste_at_preview",
        "schem.export_to_worldedit",
        "blockentity.undo_keeps_chest",
        "blockentity.copy_paste_chest",
        "blockentity.rotate_keeps_chest",
        "blockentity.nbt_keeps_chest",
        "blockentity.schem_roundtrip_chest",
        "blockentity.worldedit_reads_chest",
        "physics.off_by_default",
        "physics.toggle_on_falls",
        "physics.off_keeps_supports",
        "commands.documented_paths_parse",
        "tool.deltree_click",
        "tool.cycler_click",
        "tool.repl_pick_and_place",
        "edit.jobs_apply_in_order",
        "edit.bad_biome_frees_slot",
        "tool.lrbuild_far_right",
        "tool.lrbuild_far_left",
        "tool.compass_far_jump",
        "wand.far_pos1",
        "edit.paste_waits_for_set",
        "camera.editor_cam_moves_view",
        "camera.chunks_follow_camera",
        "viewport.reach_and_zoom",
        "selection.magic_select_exact",
        "world.properties_panel",
        "world.time_field",
        "world.tick_box_steady",
        "ui.every_panel_and_modal_opens",
        "ui.icons_load",
        "ui.activities_cover_panels",
        "ui.side_buttons_follow_docks",
        "ui.dock_follows_active_tab",
        "ui.quick_brush_options_only",
        "ui.quick_tool_options_only",
        "ui.brush_picker",
        "ui.feature_tool",
        "ui.structure_tool",
        "ui.text_tool",
        "ui.palette_hub", "ui.tool_groups",
        "ui.pattern_bar",
        "ui.material_typed",
        "ui.splitter_keeps_right_bar",
        "commands.gui_buttons_parse",
        "gui.mask_panel_via_packet",
        "block.state_flip_and_sign",
        "tool.symmetry_mirrors_shape",
        "camera.t_teleports_player",
        "views.saved_view_round_trip",
        "tool.text_places_letters",
        "tool.biome_paint_undo",
        "biome.panel_picks_biome",
        "edit.replace_exact_and_type",
        "selection.lasso_triangle",
        "selection.filter_mask",
        "history.timeline_jump",
        "annotations.pin_and_draw",
        "palette.pick_block",
        "brush.script_disc",
        "brush.blend_seam",
        "selection.freehand_paint",
        "clipboard.scale_up",
        "edit.autoshade_cube",
        "edit.palette_replace",
        "brush.weld_holes",
        "edit.distort_wall",
        "tool.path_curve",
        "object.move_keeps_state_and_undoes",
        "edit.shatter_block",
        "display.place_remove_undo",
        "display.rotate_selection",
        "tool.symmetry_rotate4",
        "capabilities.reach_replace_angel_tinker",
        "capabilities.force_place",
        "world.block_rules",
        "world.capability_tiles",
        "world.slice_rules",
        "world.sky_clock",
        "world.bed_detail",
        "world.farm_detail",
        "world.mob_detail",
        "tool.clentaminator",
        "window.animated_rebuild",
        "capabilities.bulldozer_fastplace",
        "capabilities.no_clip",
        "capabilities.phantom",
        "capabilities.no_updates",
        "mask.we_offset_gmask",
        "mask.we_space_and_surface",
        "pattern.we_state_random_tag",
        "mask.we_biome_expr_state",
        "brush.melt_rounds_cube",
        "brush.roughen_remove_add",
        "brush.fluid_ball",
        "brush.freehand_draw_joins",
        "sel.trim_to_blocks",
        "gen.vanilla_feature",
        "gen.vanilla_structure",
        "brush.feature_forest",
        "tool.stacker",
        "edit.snowsmooth",
        "tool.range_tracemask",
        "fawe.lay_and_recursive",
        "fawe.target_stencil_pull",
        "brush.gravity_clipboard_fall",
        "gen.flora_and_forest",
        "gen.pumpkins",
        "brush.catenary_hangs",
        "brush.surfacespline_on_ground",
        "gen.image_in_blocks",
        "brush.sweep_clipboard",
        "brush.image_paints_ground",
        "brush.shatter_cracks",
        "util.confirm_over_limit",
        "schem.loadall_random_paste",
        "clip.lazycopy_reads_at_paste",
        "brush.secondary_left_click",
        "brush.item_hoe_tills",
        "schem.code_install",
        "brush.scroll_size",
        "brush.transform_and_smask",
        "util.gsmask_gtransform",
        "history.rollback_radius",
        "util.gtexture_color",
        "sys.cs_scripts",
        "util.perf_side_effects",
        "history.list_find",
        "brush.save_load",
        "mask.fawe_adjacent_angle_yaxis",
        "pattern.fawe_linear_offset_typeswap",
        "pattern.fawe_shade_biome_radius",
        "pattern.biome_pattern_hotbar_mask",
        "brush.spline_joins_shapes",
        "util.setlight_undo",
        "help.covers_every_command",
        "help.bare_equals_help",
        "history.undo_big_chunk_edit",
        "light.fast_matches_vanilla",
        "edit.section_fill",
        "edit.section_fill_undo",
        "edit.gradient_and_scatter",
        "chat.number_grouping",
        "chat.pos_feedback_order",
        "cmd.refusals_and_sys_answers",
        "schem.move_to_folder",
        "tool.modelling_surfaces",
        "fawe.blob_surface_command",
        "gen.ores_in_stone",
        "fawe.featureplacer",
        "util.timeout_stops_generate",
        "gen.heightmap_image_and_brush",
        "edit.deform_moves_blocks",
        "util.extinguish",
        "sel.toggleeditwand_report",
        "history.snap_select_restore",
        "brush.dilate_fills_inside_corner",
        "brush.stroke_follows_ground",
        "ghost.matches_placed",
        "builder.ghosts_match",
        "gizmo.ring_rotate",
        "tool.superpickaxe_area",
        "util.placement_pos1",
        "edit.update_shapes",
        "ui.style_editor_recolors",
        "keys.ctrl_z_undoes",
        "keys.r_rotates_clipboard",
        "keys.ctrl_c_ctrl_v",
        "physics.gui_op_toggles",
        "selection.union_fills_only_boxes",
        "edit.regen_restores_terrain",
        "mask.gmask_limits_set",
        "schem.browser_thumbnail",
        "schem.rich_thumbnail",
        "tool.paste_place_click",
        "schem.browser_folders_search",
        "schem.browser_folder_pick",
        "schem.browser_spaced_name",
        "schem.browser_roundtrip",
        "schem.browser_delete",
        "schem.cli_roundtrip",
        "tool.biome",
        "entities.panel_ops",
        "nbt.editor_roundtrip",
        "clip.history_modal",
        "history.block_rollback_rerun",
        "gen.recipe_pillar_spiral",
        "gen.recipe_arch_wall",
        "gen.maze_quarters_round_pond",
        "gen.maze_in_cylinder_selection",
        "gen.maze_three_levels",
        "gen.maze_seed_and_doors",
        "gen.maze_under_mask",
        "gen.maze_preview_is_the_maze",
        "gen.maze_hard_ladders_goal",
        "bench.maze_panel_shot",
        "gen.maze_pattern_walls",
        "gen.maze_round_cut_by_mask",
        "gen.maze_preview_cut_shape",
        "gen.maze_solution_path",
        "gen.maze_solution_path_levels",
        "gen.maze_preview_off_thread",
        "gen.maze_big_server_ticks",
        "gen.maze_pick_way",
        "gen.maze_level_materials",
        "gen.ai_llm_watchtower",
        "settings.ai_provider_key",
        "settings.pages_apply",
        "creative.hotbar_history",
        "tools.click_replace",
        "tools.sculpt_mode",
        "settings.survives_resize",
        "ui.modals_follow_resize",
        "ui.responsive_and_viewport_bar",
        "ui.palette_fits_small_screen",
        "ui.statusbar_fits_small_screen",
        "viewport.cursor_ray_on_cursor",
        "util.pregen",
        "jobs.monitor_live",
    };

    static void buildCases() {
        CASES.clear();
        List<Case> defined = new ArrayList<>();
        BrushCases.add(defined);
        ToolCases.add(defined);
        EditCases.add(defined);
        LightFillCases.add(defined);
        SchemCases.add(defined);
        ClipboardCases.add(defined);
        SelectionCases.add(defined);
        PatternMaskCases.add(defined);
        GenCases.add(defined);
        HistoryCases.add(defined);
        UtilCases.add(defined);
        UiCases.add(defined);
        CommandCases.add(defined);
        ClientStateCases.add(defined);
        MouseCases.add(defined);
        // every tool of the tools row, with the mouse: named from the row itself ("row.brush.smooth"), so they run after
        // RUN_ORDER in the order they are defined
        List<Case> sweep = new ArrayList<>();
        ToolSweepCases.add(sweep);
        KeyCases.add(sweep);
        ChunkLoadCases.add(sweep);
        CommandRootCases.add(sweep);
        AliasArgCases.add(sweep);
        PermissionCases.add(sweep);
        DocTreeCases.add(sweep);
        FormatCases.add(sweep);
        FaceTableCases.add(sweep);
        AxiomCompareCases.add(sweep);
        ResourcePackCases.add(sweep);
        ModBlockCases.add(sweep);
        McpCases.add(sweep);
        defined.addAll(sweep);
        Map<String, Case> byName = new HashMap<>();
        for (Case c : defined) {
            if (byName.put(c.name(), c) != null) throw new IllegalStateException("case defined twice: " + c.name());
        }
        for (String n : RUN_ORDER) {
            Case c = byName.remove(n);
            if (c == null) throw new IllegalStateException("RUN_ORDER names a case nobody defines: " + n);
            CASES.add(c);
        }
        for (Case c : sweep) CASES.add(byName.remove(c.name()));
        if (!byName.isEmpty()) throw new IllegalStateException("cases missing from RUN_ORDER: " + byName.keySet());
        for (String[] list : new String[][]{CONTRACT_CASES, E2E_CASES}) {
            for (String n : list) {
                if (!Arrays.asList(RUN_ORDER).contains(n)) throw new IllegalStateException("a level lists a case RUN_ORDER doesn't: " + n);
            }
        }
        CASES.sort(Comparator.comparing(c -> levelOf(c.name())));   // level by level, RUN_ORDER inside (a stable sort)
    }

    // -------------------------------------------------------------- run cases
    static void runCases(MinecraftClient client) {
        if (caseIndex >= CASES.size()) {
            phase = filtered ? Phase.REPORT : Phase.AUDIT;
            waitTicks = 20;
            return;
        }
        Case c = CASES.get(caseIndex);

        switch (step) {
            case 0 -> {
                // The baseline must see the real blocks: a chunk the client hasn't loaded yet reads
                // as void_air and "changes" to air once it arrives (a filtered run's first case, far
                // from the player, reported all 1728 cells as not restored).
                if (!regionLoaded(client, c.region()) && ++chunkWaitTicks < CHUNK_WAIT_TIMEOUT_TICKS) {
                    // a far region never loads by waiting: in a full run earlier cases happen to walk
                    // the player near it, a filtered run starting there doesn't. Go and stand by it,
                    // above and in front, clear of the box.
                    if (chunkWaitTicks == 1) teleportLooking(regionMin(c.region()).add(REGION / 2, REGION + 2, -4), 0f, 30f);
                    waitTicks = 5;
                    return;
                }
                // "loaded" can come before the blocks do: a cell still reading void_air means the
                // region isn't really there yet (roughen's first-case run still saw 1728 of them)
                if (hasVoidAir(snapshot(client, c.region())) && ++chunkWaitTicks < CHUNK_WAIT_TIMEOUT_TICKS) {
                    waitTicks = 5;
                    return;
                }
                if (chunkWaitTicks >= CHUNK_WAIT_TIMEOUT_TICKS) {
                    LOGGER.warn("[EditorTest]   {}: region chunks still not loaded — snapshotting anyway", c.name());
                }
                chunkWaitTicks = 0;
                // Terrain never reaches the grid (every first run on a lane found all regions empty), so blocks in a
                // region no case has used yet this run were left by an earlier run - an aborted case, or one whose
                // undo missed cells - and they skew this case's baseline (light.fast_matches_vanilla built on its own
                // leftovers and saw "0 changed"). Clear them first; a region used earlier this run is left alone
                // (edit.section_fill_undo takes what edit.section_fill leaves).
                if (USED_REGIONS.add(c.region())) {
                    LEFTOVER_KINDS.clear();
                    int cleared = clearLeftovers(client, c.region());
                    if (cleared > 0) {
                        LOGGER.warn("[EditorTest]   {}: cleared {} blocks an earlier run left in region {}: {}", c.name(), cleared, c.region(), LEFTOVER_KINDS);
                        waitTicks = 10;   // let the client see it before the snapshot
                        return;
                    }
                }
                LOGGER.info("[EditorTest] === case {}/{}: {} ===", caseIndex + 1, CASES.size(), c.name());
                pendingBaseline = solidCount(client, c.region());
                pendingSnapshot = snapshot(client, c.region());
                if (pendingBaseline > 0) {
                    LOGGER.info("[EditorTest]   baseline: {} pre-existing solid blocks (terrain)", pendingBaseline);
                }
                safe(c.prep(), c.name() + ".prep");
                step = 1;
                waitTicks = 20;
            }
            case 1 -> {
                safe(c.act(), c.name() + ".act");
                step = 2;
                waitTicks = c.act2() != null ? 20 : 35;
            }
            case 2 -> {
                // 비동기 워크큐를 기다려야 하는 2단계 동작 (예: copy 완료 후 save)
                if (c.act2() != null) {
                    if (c.act2Ready() != null && !safeReady(c)) {
                        if (++gateTicks < ACT2_GATE_TIMEOUT) {
                            waitTicks = 1;
                            return;
                        }
                        LOGGER.warn("[EditorTest]   {}: act2 gate not ready after {} ticks — running anyway",
                                c.name(), ACT2_GATE_TIMEOUT);
                    }
                    gateTicks = 0;
                    safe(c.act2(), c.name() + ".act2");
                    step = 3;
                    waitTicks = 35;
                    return;
                }
                step = 3;
            }
            case 3 -> {
                String detail;
                boolean applied;
                try {
                    detail = c.verify().get();
                } catch (Throwable t) {
                    detail = "ERROR " + t;
                }
                applied = detail.startsWith("PASS") || detail.startsWith("SOFT");
                LOGGER.info("[EditorTest]   apply  : {}", detail);
                // undo
                MinecraftServer server = client.getServer();
                if (server != null && c.undoTimes() > 0) {
                    server.execute(() -> runUndo(server, client, c.undoTimes()));
                }
                pendingDetail = detail;
                pendingApplied = applied;
                step = 4;
                waitTicks = 35;
            }
            case 4 -> {
                int solid = solidCount(client, c.region());
                // Restored means every cell is back to the exact state it had before —
                // not "same number of solid blocks" (regions overlap terrain, and a count
                // can't see stone left where dirt was, or a stair put back facing north).
                List<String> diffs = diffCells(client, c.region(), pendingSnapshot);
                // Poll rather than trust the fixed delay: the first undo of a run is cold
                // (class loading, JIT) and once took 1.98 s, landing after the check.
                if (!diffs.isEmpty() && ++restoreWaitTicks < RESTORE_TIMEOUT_TICKS) {
                    waitTicks = 2;
                    return;
                }
                restoreWaitTicks = 0;
                boolean restored = diffs.isEmpty();
                LOGGER.info("[EditorTest]   undo   : region solid={} (baseline {}), {} cells differ -> {}",
                        solid, pendingBaseline, diffs.size(), restored ? "restored" : "NOT restored");
                for (int k = 0; k < Math.min(3, diffs.size()); k++) {
                    LOGGER.info("[EditorTest]     diff {}", diffs.get(k));
                }
                RESULTS.add(new Result(c.name(), pendingApplied, restored, pendingDetail));
                caseIndex++;
                step = 0;
                waitTicks = 10;
            }
        }
    }

    /** Regions a case has run in during this run. */
    static final Set<Integer> USED_REGIONS = new HashSet<>();

    /** What the last clearLeftovers found (block@y offset -> count), for its log line. */
    static final Map<String, Integer> LEFTOVER_KINDS = new TreeMap<>();

    /** Sets every non-air cell of a region to air on the server (no drops, no neighbour updates); how many there were. */
    static int clearLeftovers(MinecraftClient client, int idx) {
        BlockPos min = regionMin(idx);
        return onServer(sv -> {
            var w = sv.getOverworld();
            int n = 0;
            BlockPos.Mutable p = new BlockPos.Mutable();
            for (int x = 0; x < REGION; x++)
                for (int y = 0; y < REGION; y++)
                    for (int z = 0; z < REGION; z++) {
                        p.set(min.getX() + x, min.getY() + y, min.getZ() + z);
                        if (!w.getBlockState(p).isAir()) {
                            LEFTOVER_KINDS.merge(Registries.BLOCK.getId(w.getBlockState(p).getBlock()).getPath() + "@y" + y, 1, Integer::sum);
                            w.setBlockState(p, Blocks.AIR.getDefaultState(),
                                Block.NOTIFY_LISTENERS | Block.FORCE_STATE | Block.SKIP_DROPS);
                            n++;
                        }
                    }
            return n;
        }, 0);
    }

    /** Solid blocks already present before a case ran (terrain, not our edits). */
    static int pendingBaseline = 0;
    /** Every block state in the case's region before it ran — the exact-restore baseline. */
    static BlockState[] pendingSnapshot = null;

    static boolean hasVoidAir(BlockState[] cells) {
        for (BlockState s : cells) {
            if (s == null || s.isOf(Blocks.VOID_AIR)) return true;
        }
        return false;
    }

    static BlockState[] snapshot(MinecraftClient client, int idx) {
        BlockPos min = regionMin(idx);
        BlockState[] out = new BlockState[REGION * REGION * REGION];
        int i = 0;
        for (int dx = 0; dx < REGION; dx++)
            for (int dy = 0; dy < REGION; dy++)
                for (int dz = 0; dz < REGION; dz++)
                    out[i++] = client.world != null ? client.world.getBlockState(min.add(dx, dy, dz)) : null;
        return out;
    }

    /** "x,y,z before -> after" for each cell whose state differs from {@code before}. */
    static List<String> diffCells(MinecraftClient client, int idx, BlockState[] before) {
        List<String> out = new ArrayList<>();
        if (before == null) return out;
        BlockState[] now = snapshot(client, idx);
        BlockPos min = regionMin(idx);
        int i = 0;
        for (int dx = 0; dx < REGION; dx++)
            for (int dy = 0; dy < REGION; dy++)
                for (int dz = 0; dz < REGION; dz++, i++)
                    if (!Objects.equals(before[i], now[i])) {
                        out.add("+(" + dx + "," + dy + "," + dz + ") " + before[i] + " -> " + now[i]
                                + " @" + xyz(min.add(dx, dy, dz)));
                    }
        return out;
    }
    static String pendingDetail = "";
    static boolean pendingApplied = false;

    static void runUndo(MinecraftServer server, MinecraftClient client, int times) {
        try {
            ServerPlayerEntity sp = server.getPlayerManager().getPlayer(client.player.getUuid());
            var source = sp != null ? sp.getCommandSource() : server.getCommandSource();
            server.getCommandManager().executeWithPrefix(source, "/bp history undo all " + Math.max(1, times + 2));
        } catch (Throwable t) {
            LOGGER.warn("[EditorTest] undo failed: {}", t.toString());
        }
    }

    static void safe(Runnable r, String label) {
        try {
            if (r != null) r.run();
        } catch (Throwable t) {
            LOGGER.warn("[EditorTest] {} threw {}", label, t.toString());
        }
    }

    static boolean safeReady(Case c) {
        try {
            return c.act2Ready().getAsBoolean();
        } catch (Throwable t) {
            return false;
        }
    }


    // ------------------------------------------------------- command audit
    /**
     * Runs every {@code /bp} command family once and records whether it actually
     * reaches an implementation. Several commands are registered in the brigadier
     * tree but route to {@code executeShapeCommand("<name>")}, and if no selection
     * command with that id is registered the engine answers
     * "Unknown command or invalid syntax" — a registered command that silently
     * does nothing. Static reading can only produce suspects; this executes them.
     */
    static final String[] AUDIT_COMMANDS = {
        // clipboard family
        "clip copy", "clip cut", "clip paste", "clip clear", "clip info",
        "clip rotate 90", "clip flip x",
        // util / fluid
        "util drain 4", "util fixwater 4", "util fixlava 4",
        "util removeabove 4", "util removebelow 4", "util removenear stone 4",
        "util fillr stone 4", "util setbiome plains",
        // edit
        "edit regen", "edit light", "edit naturalize", "edit smooth 1", "edit update",
        "tool stacker 3 air", "tool none", "tool range 256", "tool tracemask", "sel chunkinfo", "sel listchunks",
        "util placement", "util toggleplace", "util toggleplace", "history snap list", "history tz",
        "sys trace", "sys trace", "sys report", "sel toggleeditwand", "sel toggleeditwand", "sys reload", "util ex 3",
        "util timeout", "util timeout 0", "edit fixblocks", "tool featureplacer minecraft:oak", "tool none",
        "tool target block 0", "sys threads", "history distr",
        // history / selection
        "history undo all 1", "sel expand 1 up", "sel contract 1 up",
        // families the full-tree scan surfaced after the first 22-command sample
        "util replacenear 4 stone dirt",
        "clip apply hollow 1", "clip history list",
        "sys job status", "sys job list", "sys info", "tool info",
        // routed to engine commands that never existed (cliphistory, queue, sys, flora)
        "history clip list", "history clip undo", "sys job pause 1", "sys config", "sys config includeFluids",
        "sys limit", "sys help edit", "edit flora 5", "shape flora 3 5",
        "brush catenary stone 1.3 1 -hs", "brush surfacespline stone 1 0.5", "brush sweep 5", "brush cliff 4", "brush image bp_test_colour 3", "brush none",
        // were "requires 3DIO" stubs in dev runs; save/load are driven by schem.cli_roundtrip
        "schem list", "schem formats", "schem loadall bp_no_such_folder", "schem unload",
        "util physics off",
        "util perf", "util perf lighting",
        "history list", "history find 3",
        "brush saved",
    };

    static int auditIndex = 0;
    static final List<String> AUDIT_RESULTS = new ArrayList<>();

    static int auditWait = 0;
    /** How far around the audit's spot its commands can reach (radius-4 fills, a 64-block paste, radius-5 brushes). */
    static final int AUDIT_CLEAR = 16;

    /** Where the command audit runs: in the lane, 48 blocks west of the case grid, clear of every region. */
    static BlockPos auditSpot() {
        return anchor.add(-48, 0, REGION);
    }

    /** Sets every non-air cell in a box to air on the server (no drops, no neighbour updates); how many there were. */
    static int clearBox(BlockPos min, BlockPos max) {
        return onServer(sv -> {
            var w = sv.getOverworld();
            int n = 0;
            for (BlockPos p : BlockPos.iterate(min, max)) {
                if (!w.getBlockState(p).isAir()) {
                    w.setBlockState(p, Blocks.AIR.getDefaultState(),
                        Block.NOTIFY_LISTENERS | Block.FORCE_STATE | Block.SKIP_DROPS);
                    n++;
                }
            }
            return n;
        }, 0);
    }

    static void runCommandAudit(MinecraftClient client) {
        if (auditIndex == 0 && auditWait == 0) {
            LOGGER.info("[EditorTest] === command audit: {} commands ===", AUDIT_COMMANDS.length);
            // The audit's commands edit where the player stands and in the selection, and nothing undoes them. It ran
            // wherever the last case left the player (tools.sculpt_mode, region 203: util fillr/replacenear left ~256
            // blocks there) with its selection in region 21 (schem.browser_delete's: 16 more), and the next run on
            // the lane started with them. It now runs at its own spot beside the grid, cleared when it is done.
            BlockPos spot = auditSpot();
            teleportTo(spot.add(2, 6, 2));
            // a valid selection, so selection-dependent commands fail for the right reason (missing impl), not input
            runCommand("sel pos1 " + xyz(spot.add(1, 1, 1)).replace(',', ' '));
            runCommand("sel pos2 " + xyz(spot.add(3, 3, 3)).replace(',', ' '));
            auditWait = 1;
            waitTicks = 40;   // the spot's chunks load before the first command
            return;
        }
        if (auditIndex >= AUDIT_COMMANDS.length) {
            // the last commands' jobs finish before the spot is cleared
            if (++auditWait < 40 || (bpJobs() > 0 && auditWait < 400)) {
                waitTicks = 1;
                return;
            }
            int cleared = clearBox(auditSpot().add(-AUDIT_CLEAR, -AUDIT_CLEAR, -AUDIT_CLEAR), auditSpot().add(AUDIT_CLEAR, AUDIT_CLEAR, AUDIT_CLEAR));
            LOGGER.info("[EditorTest] command audit done: cleared {} blocks its commands left at its spot", cleared);
            phase = Phase.REPORT;
            return;
        }
        String cmd = AUDIT_COMMANDS[auditIndex++];
        MinecraftServer server = client.getServer();
        if (server != null) {
            server.execute(() -> {
                try {
                    ServerPlayerEntity sp = server.getPlayerManager().getPlayer(client.player.getUuid());
                    var src = sp != null ? sp.getCommandSource() : server.getCommandSource();
                    // Marker line so the log can be correlated with the command.
                    LOGGER.info("[EditorTest] [AUDIT] >>> /bp {}", cmd);
                    server.getCommandManager().executeWithPrefix(src, "/bp " + cmd);
                } catch (Throwable t) {
                    LOGGER.warn("[EditorTest] [AUDIT] {} threw {}", cmd, t.toString());
                }
            });
        }
        waitTicks = 12;
    }

    // -------------------------------------------------------------- reporting
    /** The day cycle and time before the run pinned them (setup), put back when it ends. */
    static boolean runCycleWas = true;
    static long runTimeWas = -1;

    static void report(MinecraftClient client) {
        MinecraftServer timeServer = client.getServer();
        if (timeServer != null && runTimeWas >= 0) {
            timeServer.execute(() -> {
                timeServer.getOverworld().getGameRules().get(GameRules.DO_DAYLIGHT_CYCLE).set(runCycleWas, timeServer);
                timeServer.getOverworld().setTimeOfDay(runTimeWas);
            });
        }
        StringBuilder sb = new StringBuilder();
        sb.append("BuildPali Editor Interaction Regression Report\n");
        sb.append("=============================================\n");
        int pass = 0, restoredCount = 0;
        Map<Level, int[]> perLevel = new EnumMap<>(Level.class);   // passed, ran
        Level shown = null;
        for (Result r : RESULTS) {
            Level level = levelOf(r.name());
            if (level != shown) {
                sb.append("[").append(level.key()).append("]\n");
                shown = level;
            }
            int[] n = perLevel.computeIfAbsent(level, l -> new int[2]);
            n[1]++;
            if (r.applied()) {
                pass++;
                n[0]++;
            }
            if (r.restored()) restoredCount++;
            sb.append(String.format("  %-22s apply=%-5s undo=%-5s  %s%n",
                r.name(), r.applied(), r.restored(), r.detail()));
        }
        sb.append("---------------------------------------------\n");
        for (var e : perLevel.entrySet()) {
            sb.append(String.format("  %-9s: %d / %d%n", e.getKey().key(), e.getValue()[0], e.getValue()[1]));
        }
        sb.append(String.format("  applied  : %d / %d%n", pass, RESULTS.size()));
        sb.append(String.format("  restored : %d / %d (non-destructive)%n", restoredCount, RESULTS.size()));
        // a run that never got going must not read like a clean one
        if (harnessError != null) sb.append("  HARNESS ERROR: ").append(harnessError).append('\n');
        if (RESULTS.isEmpty()) sb.append("  NO CASES RAN\n");

        String text = sb.toString();
        for (String line : text.split("\n")) LOGGER.info("[EditorTest] {}", line);

        try {
            File out = new File("editor-test-report.txt");
            Files.write(out.toPath(), text.getBytes(StandardCharsets.UTF_8));
            LOGGER.info("[EditorTest] report written: {}", out.getAbsolutePath());
        } catch (Throwable t) {
            LOGGER.warn("[EditorTest] could not write report file: {}", t.toString());
        }

        try {
            NativeImage img = ScreenshotRecorder.takeScreenshot(client.getFramebuffer());
            File shot = new File("editor-test-screenshot.png");
            img.writeTo(shot);
            img.close();
            LOGGER.info("[EditorTest] screenshot: {}", shot.getAbsolutePath());
        } catch (Throwable t) {
            LOGGER.warn("[EditorTest] screenshot failed: {}", t.toString());
        }

        phase = Phase.QUIT;
        waitTicks = 20;
    }

    static int quitWait = 0, quitQuiet = 0;

    /**
     * Quits once no chunk is being generated. Quitting while one was (a case had just teleported the player far off)
     * sometimes hung the server at "Saving worlds" for good, the window black: vanilla's shutdown retries a chunk's
     * unload in one loop with no time limit, and the generation step still holding references on that chunk waits for
     * work on the server thread that the loop never lets run (reference count stuck at 5, workers idle).
     */
    static void quitWhenSettled(MinecraftClient client) {
        int busy = onServer(sv -> {
            int n = 0;
            for (var world : sv.getWorlds()) {
                try {
                    var f = ServerChunkLoadingManager.class.getDeclaredField("chunkHolders");
                    f.setAccessible(true);
                    var holders = (Long2ObjectLinkedOpenHashMap<?>) f.get(world.getChunkManager().chunkLoadingManager);
                    for (Object h : holders.values()) {
                        if (((ChunkHolder) h).getRefCount() > 0) n++;
                    }
                } catch (ReflectiveOperationException e) {
                    return 0;
                }
            }
            return n;
        }, 0);
        quitQuiet = busy == 0 ? quitQuiet + 1 : 0;
        if (quitQuiet < 20 && ++quitWait < 600) {
            waitTicks = 1;
            return;
        }
        LOGGER.info("[EditorTest] complete — shutting down client ({} ticks waiting for chunk generation to finish{})",
            quitWait, quitWait >= 600 ? ", gave up" : "");
        phase = Phase.DONE;
        client.scheduleStop();
    }
}
