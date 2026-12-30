package dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.bench.EditSpeedBenchmark;

import dev.buildpali.gui.integration.CommandBuilder;
import dev.buildpali.gui.integration.SystemCommandHelper;
import dev.buildpali.gui.integration.ShapeCommandHelper;
import dev.buildpali.gui.integration.GenCommandHelper;
import dev.buildpali.gui.integration.CommandContextHelper;
import dev.buildpali.gui.integration.ClipboardCommandHelper;
import dev.buildpali.gui.integration.BrushCommandHelper;
import dev.buildpali.gui.integration.EditCommandHelper;
import dev.buildpali.gui.integration.GuiEditorPackets;
import dev.buildpali.gui.testing.EditorTestPlan;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliEditorScreen;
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
import java.util.Collections;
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
 * In-game editor regression harness: drives tools through real C2S packets, checks the world changed and that undo
 * restores it.
 *
 * <p>{@code -Dbuildpali.editorTest=true} 로 활성화된다. Axiom 스타일 인터랙티브
 * 경로(도구 선택 → 뷰포트 좌표 → 실시간 적용)를 실제 C2S 패킷({@link GuiEditorPackets})
 * 으로 구동하고, 통합 서버 월드에 실제로 블록이 바뀌었는지 + {@code /bp history undo}
 * 로 되돌아가는지(비파괴성)를 클라이언트 월드에서 검증한다.</p>
 *
 * <p>각 케이스는 독립된 X 오프셋 영역에서 실행되므로 서로 간섭하지 않는다.
 * 모든 케이스 종료 후 결과 표를 로그와 {@code editor-test-report.txt} 로 출력하고
 * 스크린샷을 저장한 뒤 클라이언트를 종료한다.</p>
 * <p>Parts: phases and case registration · main tick loop (world open, setup, run, audit, report, quit) · Case/Result
 * records and region helpers · case runner with snapshot, diff and undo · command audit and report
 */
public final class EditorInteractionTestHarness {

    public static final Logger LOGGER = LoggerFactory.getLogger("buildpali-editor-test");

    private EditorInteractionTestHarness() {}

    // ------------------------------------------------------------------ state
    public enum Phase { WAIT_WORLD, SETTLE, READY, OPEN_EDITOR, RUN, AUDIT, REPORT, QUIT, BENCH, LAYOUT, DONE }

    public static Phase phase = Phase.WAIT_WORLD;
    public static int timer = 0;
    /** The case grid sits in one of LANES lanes around the world spawn, each LANE_DEPTH deep (the grid needs ~630). */
    public static final int LANES = 8;
    public static final int LANE_DEPTH = 768;

    /** Ticks waited in READY for the world's own light to settle, and the most worth waiting (~30 s). */
    public static int readyTicks = 0;
    public static final int READY_TIMEOUT_TICKS = 600;
    public static int waitTicks = 0;
    /** Why the run stopped early, if it did (shown in the report). */
    public static String harnessError = null;
    /**
     * What threw while the running case was set up, stepped or asked the server something. The case fails for it: what
     * was skipped or answered by a fallback would otherwise look as if nothing was wrong.
     */
    private static final List<String> CASE_ERRORS = Collections.synchronizedList(new ArrayList<>());

    public static void caseError(String where, Throwable t) {
        LOGGER.warn("[EditorTest] {} threw", where, t);
        CASE_ERRORS.add(where + ": " + t);
    }

    /** brush.transform_and_smask, util.gsmask_gtransform: the stepper. */
    public static int extraStep = 0;
    public static int perfWait = 0;
    /** The last click-to-copy value a chat line carried. */
    public static String copiedCode = "";

    public static BlockPos anchor;           // 첫 테스트 영역의 기준점
    public static final int REGION = 12;     // 영역 한 변 (블록)
    public static final int SPACING = 18;    // 케이스별 간격
    public static final int PER_ROW = 6;     // 한 줄에 놓는 케이스 수 (렌더 거리 내로 제한)

    public static final List<Case> CASES = new ArrayList<>();
    public static int caseIndex = 0;
    public static int step = 0;              // 케이스 내부 서브스텝
    public static final List<Result> RESULTS = new ArrayList<>();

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
            // a click-to-copy value (/bp schematic code's share code)
            for (ChatLink l : links) if (l.click().startsWith("copy_to_clipboard:")) copiedCode = l.click().substring("copy_to_clipboard:".length());
            synchronized (CHAT) {
                CHAT.add(message.getString());
                CHAT_LINKS.add(links);
            }
        });
    }

    // ---------------------------------------------------------------- main loop
    public static boolean windowHeld;

    /**
     * The window's size held for the run: not resizable (no border to drag, no maximize). A size changed mid-run lays
     * the editor out again, and every case aims and clicks by that layout. Moving it, covering it with other windows
     * and minimizing it stay free (minimized, the game draws fewer frames: the run is slower, not different).
     */
    public static void holdWindow(MinecraftClient c) {
        if (windowHeld || c.getWindow() == null) return;
        org.lwjgl.glfw.GLFW.glfwSetWindowAttrib(c.getWindow().getHandle(), org.lwjgl.glfw.GLFW.GLFW_RESIZABLE,
            org.lwjgl.glfw.GLFW.GLFW_FALSE);
        windowHeld = true;
    }

    public static void markFocused(MinecraftClient c) {
        try {
            var f = MinecraftClient.class.getDeclaredField("windowFocused");
            f.setAccessible(true);
            f.setBoolean(c, true);
        } catch (ReflectiveOperationException ignored) { }
    }

    public static void tick(MinecraftClient client) {
        // minimized: paused until it is up again (its size goes to nothing and back, laying the editor out each time;
        // a case running then aimed and clicked by the wrong layout)
        if (client.getWindow() != null && org.lwjgl.glfw.GLFW.glfwGetWindowAttrib(client.getWindow().getHandle(),
                org.lwjgl.glfw.GLFW.GLFW_ICONIFIED) == org.lwjgl.glfw.GLFW.GLFW_TRUE) return;
        try {
            timer++;
            if (waitTicks > 0) { waitTicks--; return; }

            switch (phase) {
                case WAIT_WORLD -> {
                    // a join dropped on the way in (CI: "DecoderException: IllegalReferenceCountException: refCnt: 0"
                    // while a new world was being made, about one shard in eight): open it once more, not give up
                    if (client.world == null && worldStarted && joinRetries < 1
                            && client.currentScreen instanceof DisconnectedScreen && client.getServer() == null) {
                        joinRetries++;
                        LOGGER.warn("[EditorTest] the join was dropped: opening the world again");
                        worldStarted = false;
                        timer = 101;
                    }
                    if (client.world == null && timer > 100) {
                        try {
                            openOrCreateWorld(client);
                        } catch (java.nio.channels.OverlappingFileLockException e) {
                            // the dropped server still holds the world's lock while it finishes saving: try again later
                            LOGGER.warn("[EditorTest] the world is still locked by the server that dropped the join: waiting");
                            // (the loader's "reading world data" screen stays up, and openOrCreateWorld opens only
                            // from the title screen: a run waited out its minute without a second try)
                            worldStarted = false;
                            client.setScreen(new TitleScreen());
                            waitTicks = 40;
                            return;
                        }
                    }
                    // a world the harness is making gets 3 minutes (spawn chunks of a new world generate first)
                    if ((client.world != null && client.player != null) || timer > (worldStarted ? 3600 : 1200)) {
                        phase = Phase.SETTLE;
                        waitTicks = 60; // 청크 로드 안정화
                    }
                }
                case SETTLE -> setup(client);
                case READY -> {
                    if (!HarnessChunks.ready()) {
                        waitTicks = 20;
                        return;
                    }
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
                    client.setScreen(new BuildPaliEditorScreen());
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
    public static final String WORLD = System.getProperty("buildpali.editorTest.world", "새로운 세계");
    /** Seed of a world the harness makes itself: the same terrain every time it has to. */
    public static final long WORLD_SEED = 20260927L;
    public static boolean worldStarted = false;
    /** Times a dropped join has been retried (once at most). */
    public static int joinRetries = 0;

    /**
     * Quick play only opens a world that exists (a missing one ends on the "disconnected" screen), and on a fresh run
     * dir the first-launch accessibility screen holds it back too — both happened once the run dir was deleted. Still
     * on one of those screens after 5 s: dismiss the onboarding for good, then open the world, making it first if it's
     * gone (creative, cheats on, peaceful, fixed seed).
     */
    public static void openOrCreateWorld(MinecraftClient client) {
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
    public static void setup(MinecraftClient client) {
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
                // clear weather too: the grid stands at y 250, cold enough to snow in most biomes, and the snow layers
                // a fresh CI world's first rain left filled the open cells a maze case looked for
                var weather = world.getGameRules().get(GameRules.DO_WEATHER_CYCLE);
                runWeatherCycleWas = weather.get();
                weather.set(false, server);
                world.setWeather(12000, 0, false, false);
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
        if (Boolean.getBoolean("buildpali.editorTest.layout") || Boolean.getBoolean("buildpali.editorTest.layoutShots")
                || Boolean.getBoolean("buildpali.editorTest.layoutTools")
                || Boolean.getBoolean("buildpali.editorTest.layoutStates")
                || Boolean.getBoolean("buildpali.editorTest.layoutStateSizes")) {
            LOGGER.info("[EditorTest] layout audit instead of the cases");
            client.setScreen(new BuildPaliEditorScreen());
            phase = Phase.LAYOUT;
            waitTicks = 40;
            return;
        }

        buildCases();
        // -PeditorTestOnly=a,b → just those cases, no command audit (quick diagnosis runs)
        String only = System.getProperty("buildpali.editorTest.only", "").trim();
        if (!only.isEmpty()) {
            Set<String> names = new HashSet<>(Arrays.asList(only.split(",")));
            // A name that matches no case would silently shrink a CI run (a renamed case): report it instead
            List<String> unknown = new ArrayList<>();
            for (String n : names) {
                String p = n.endsWith("*") ? n.substring(0, n.length() - 1) : null;
                boolean hit = CASES.stream().anyMatch(c -> p != null ? c.name().startsWith(p) : c.name().equals(n));
                if (!hit) unknown.add(n);
            }
            if (!unknown.isEmpty()) {
                unknown.sort(null);
                harnessError = "unknown case in -PeditorTestOnly: " + String.join(", ", unknown);
            }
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
        // -PeditorTestSuite=contract,ai-mcp: logical domain suites
        String suiteProp = System.getProperty("buildpali.editorTest.suite", "").trim();
        if (!suiteProp.isEmpty()) {
            try {
                Set<EditorTestPlan.Suite> suites = EditorTestPlan.parseSuites(suiteProp);
                CASES.removeIf(c -> !EditorTestPlan.matchesAnySuite(c.name(), suites));
                filtered = true;
            } catch (IllegalArgumentException e) {
                harnessError = e.getMessage();
            }
        }
        // -PeditorTestShard=k/N: deterministic contiguous shard (1-based)
        String shardProp = System.getProperty("buildpali.editorTest.shard", "").trim();
        int totalBeforeShard = CASES.size();
        activeShard = null;
        if (!shardProp.isEmpty()) {
            try {
                activeShard = EditorTestPlan.parseShard(shardProp);
                List<Case> sliced = EditorTestPlan.selectShard(CASES, activeShard, Case::name);
                CASES.clear();
                CASES.addAll(sliced);
                filtered = true;
            } catch (IllegalArgumentException e) {
                harnessError = e.getMessage();
            }
        }
        String auditProp = System.getProperty("buildpali.editorTest.audit", "").trim();
        runAudit = auditProp.isEmpty() ? !filtered : Boolean.parseBoolean(auditProp);
        if (activeShard != null) {
            LOGGER.info("[EditorTest] anchor={} , shard {} -> {} of {} cases queued (audit={})",
                anchor, activeShard, CASES.size(), totalBeforeShard, runAudit);
        } else {
            LOGGER.info("[EditorTest] anchor={} , {} cases queued{} (audit={})",
                anchor, CASES.size(), filtered ? " (filtered)" : "", runAudit);
        }
        // every region's chunks generated before the first case: on a slow machine (a CI runner) a teleport to a
        // region of new chunks stalled the server for 8-10 s and the case ran on chunks the client didn't have
        HarnessChunks.request(client.getServer(), CASES);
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
    public record Case(String name, int region, Runnable prep, Runnable act, Runnable act2,
                        BooleanSupplier act2Ready,
                        Supplier<String> verify, int undoTimes) {
        /** Most cases need no second step. */
        public Case(String name, int region, Runnable prep, Runnable act, Supplier<String> verify, int undoTimes) {
            this(name, region, prep, act, null, null, verify, undoTimes);
        }

        /** act2 after a fixed delay — enough when the gap is our own work queue. */
        public Case(String name, int region, Runnable prep, Runnable act, Runnable act2, Supplier<String> verify, int undoTimes) {
            this(name, region, prep, act, act2, null, verify, undoTimes);
        }
    }

    /**
     * Max ticks step 2 waits on {@code act2Ready} (work on threads we don't own, e.g. WorldEdit's). It covers a whole
     * gate, and the fill cases' waits for the light engine (four of them, 10 quiet ticks each) run inside one.
     */
    public static final int ACT2_GATE_TIMEOUT = 6000;
    /** The gate for the case running now: a case that waits on many things in turn may raise it in its act (reset after). */
    public static int act2GateTimeout = ACT2_GATE_TIMEOUT;   // the tool sweep waits up to 20 s for a job, more than once a case
    public static int gateTicks = 0;
    /** Polls of the undo check (2 ticks apart) before a region counts as not restored: ~5 s. */
    public static final int RESTORE_TIMEOUT_TICKS = 50;
    public static int restoreWaitTicks = 0;

    public record Result(String name, boolean applied, boolean restored, String detail) {}

    public static BlockPos regionMin(int idx) {
        return anchor.add((idx % PER_ROW) * SPACING, 0, (idx / PER_ROW) * SPACING);
    }

    public static BlockPos regionCenter(int idx) {
        return regionMin(idx).add(REGION / 2, REGION / 2, REGION / 2);
    }

    /** 영역 내 non-air 블록 수. */
    public static int solidCount(MinecraftClient client, int idx) {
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

    public static MinecraftClient MC;

    /**
     * How much slower than a developer machine this one is allowed to be in time limits that measure the machine
     * (render call budgets), from {@code -PeditorTestPerfScale}. 1 everywhere but a software-rendered CI runner: it is
     * never a way to loosen a limit for everyone.
     */
    public static double perfScale() {
        try {
            return Math.max(1.0, Double.parseDouble(System.getProperty("buildpali.editorTest.perfScale", "1")));
        } catch (NumberFormatException e) {
            return 1.0;
        }
    }

    /** Polls spent waiting for a case region's chunks to load on the client (5 ticks apart); the first teleports. */
    public static int chunkWaitTicks = 0;
    /** When that wait began (0: not waiting). It is by the clock: a loaded machine's ticks are not 50 ms. */
    public static long chunkWaitSince = 0;
    /** A region whose chunks are held ({@link HarnessChunks}) arrives in seconds; one that generates late can take 30. */
    public static final long CHUNK_WAIT_TIMEOUT_MS = 60_000;

    /**
     * The editor camera put back on the player before a case. The server sends the chunks round the camera while it is
     * on (EditorCameraChunks), and it follows the player only on long jumps: one left behind by an earlier case kept
     * every later region from arriving (a CI shard's camera was 200-400 blocks away for its last 22 cases).
     */
    public static void cameraBackToPlayer(MinecraftClient client, String caseName) {
        if (!EditorCameraManager.isActive() || client.player == null) return;
        double d = EditorCameraManager.getPos().distanceTo(client.player.getEyePos());
        if (d <= 24) return;
        LOGGER.info("[EditorTest]   {}: the editor camera was {} blocks from the player (left by an earlier case): back to the player",
            caseName, (int) d);
        EditorCameraManager.returnCameraToPlayer(client);
    }

    /** Where both sides think the player is and which of the region's chunks each has: why a region never arrived. */
    public static String chunkDiagnosis(MinecraftClient client, int idx) {
        BlockPos min = regionMin(idx), max = min.add(REGION - 1, 0, REGION - 1);
        int total = 0, onClient = 0;
        for (int cx = min.getX() >> 4; cx <= max.getX() >> 4; cx++)
            for (int cz = min.getZ() >> 4; cz <= max.getZ() >> 4; cz++) {
                total++;
                if (client.world != null && client.world.getChunkManager().isChunkLoaded(cx, cz)) onClient++;
            }
        int voids = 0;
        for (BlockState st : snapshot(client, idx)) if (st != null && st.isOf(net.minecraft.block.Blocks.VOID_AIR)) voids++;
        String server = HarnessWorld.onServer(sv -> {
            var sp = MC.player == null ? null : sv.getPlayerManager().getPlayer(MC.player.getUuid());
            int n = 0;
            for (int cx = min.getX() >> 4; cx <= max.getX() >> 4; cx++)
                for (int cz = min.getZ() >> 4; cz <= max.getZ() >> 4; cz++)
                    if (sv.getOverworld().getChunkManager().getWorldChunk(cx, cz) != null) n++;
            return (sp == null ? "no server player" : "server player " + sp.getBlockPos().toShortString() + " in "
                + sp.getWorld().getRegistryKey().getValue() + (sp.isDisconnected() ? " (disconnected)" : "")) + ", server has " + n;
        }, "server query failed");
        return "region " + idx + " at " + min.toShortString() + ": client has " + onClient + "/" + total + " chunks, "
            + voids + " void cells; client player " + (client.player == null ? "none" : client.player.getBlockPos().toShortString())
            + " in " + (client.world == null ? "no world" : client.world.getRegistryKey().getValue())
            + ", camera " + client.gameRenderer.getCamera().getBlockPos().toShortString()
            + ", loaded chunks " + (client.world == null ? 0 : client.world.getChunkManager().getLoadedChunkCount())
            + "; " + server;
    }

    /** Whether every chunk the region spans is loaded in the client world. */
    public static boolean regionLoaded(MinecraftClient client, int idx) {
        if (client.world == null) return false;
        BlockPos min = regionMin(idx), max = min.add(REGION - 1, 0, REGION - 1);
        for (int cx = min.getX() >> 4; cx <= max.getX() >> 4; cx++)
            for (int cz = min.getZ() >> 4; cz <= max.getZ() >> 4; cz++)
                if (!client.world.getChunkManager().isChunkLoaded(cx, cz)) return false;
        return true;
    }
    public static boolean worldSidebarOpened = false;

    /** Only some cases were asked for (-PeditorTestOnly / level / suite / shard): the command audit is skipped unless overridden. */
    public static boolean filtered = false;
    public static EditorTestPlan.ShardSpec activeShard = null;
    public static boolean runAudit = true;


    /**
     * How far a case reaches: the harness's test levels (the unit tests are the JUnit suites, {@code gradlew test},
     * run without the game).
     * <ul>
     * <li>{@code CONTRACT}: checks inside the running game that neither edit the world nor drive the UI (every command
     *     documented and parsing, every help page, every icon loading). Fast; a failure means a wiring gap.</li>
     * <li>{@code INTEGRATION}: an operation through the real path, a packet or a command (or a player's click packet)
     *     to the server, checked on the world it changed, then undone and compared cell by cell.</li>
     * <li>{@code E2E}: the screens a player uses, clicks, scrolls, typing and keys on the real ImGui UI (and the
     *     viewport's gizmo and camera), checked on what the server then did and what the screen shows.</li>
     * </ul>
     * A full run goes level by level (contract, integration, e2e), each in {@link #RUN_ORDER}'s order;
     * {@code -PeditorTestLevel=contract,e2e} runs only those levels. A case is INTEGRATION unless {@link #CONTRACT_CASES}
     * or {@link #E2E_CASES} lists it (adding a case: RUN_ORDER, and its level's list if it is one of those). Cases
     * that hand something on (a file saved, an edit left standing for the next to undo) must share a level, or the
     * sort pulls them apart: schem.browser_folder_pick opens a panel but stays INTEGRATION, between the case that
     * saves its file and the one that uses its copy.
     */
    public enum Level {
        CONTRACT, INTEGRATION, E2E;

        public String key() {
            return name().toLowerCase(Locale.ROOT);
        }
    }


    public static Level levelOf(String name) {
        return HarnessRegistry.levelOf(name);
    }

    public static void buildCases() {
        HarnessRegistry.buildCases();
    }


    // -------------------------------------------------------------- run cases
    public static void runCases(MinecraftClient client) {
        if (caseIndex >= CASES.size()) {
            phase = runAudit ? Phase.AUDIT : Phase.REPORT;
            waitTicks = 20;
            return;
        }
        Case c = CASES.get(caseIndex);

        switch (step) {
            case 0 -> {
                // The baseline must see the real blocks: a chunk the client hasn't loaded yet reads
                // as void_air and "changes" to air once it arrives (a filtered run's first case, far
                // from the player, reported all 1728 cells as not restored).
                if (chunkWaitSince == 0) chunkWaitSince = System.currentTimeMillis();
                cameraBackToPlayer(client, c.name());
                boolean chunkWaitOver = System.currentTimeMillis() - chunkWaitSince > CHUNK_WAIT_TIMEOUT_MS;
                if (!regionLoaded(client, c.region()) && !chunkWaitOver) {
                    // a far region never loads by waiting: in a full run earlier cases happen to walk
                    // the player near it, a filtered run starting there doesn't. Go and stand by it,
                    // above and in front, clear of the box.
                    if (++chunkWaitTicks == 1) teleportLooking(regionMin(c.region()).add(REGION / 2, REGION + 2, -4), 0f, 30f);
                    waitTicks = 5;
                    return;
                }
                // "loaded" can come before the blocks do: a cell still reading void_air means the
                // region isn't really there yet (roughen's first-case run still saw 1728 of them)
                if (hasVoidAir(snapshot(client, c.region())) && !chunkWaitOver) {
                    waitTicks = 5;
                    return;
                }
                if (chunkWaitOver) {
                    LOGGER.warn("[EditorTest]   {}: region chunks still not loaded — snapshotting anyway; {}", c.name(), chunkDiagnosis(client, c.region()));
                }
                chunkWaitTicks = 0;
                chunkWaitSince = 0;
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
                CASE_ERRORS.clear();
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
                if (c.act2() == null) startBarrier(client);
                step = 2;
                waitTicks = c.act2() != null ? 20 : 35;
            }
            case 2 -> {
                // 비동기 워크큐를 기다려야 하는 2단계 동작 (예: copy 완료 후 save)
                if (c.act2() != null) {
                    if (c.act2Ready() != null && !safeReady(c)) {
                        if (++gateTicks < act2GateTimeout) {
                            waitTicks = 1;
                            return;
                        }
                        LOGGER.warn("[EditorTest]   {}: act2 gate not ready after {} ticks — running anyway",
                                c.name(), act2GateTimeout);
                    }
                    gateTicks = 0;
                    act2GateTimeout = ACT2_GATE_TIMEOUT;
                    safe(c.act2(), c.name() + ".act2");
                    startBarrier(client);
                    step = 3;
                    waitTicks = 35;
                    return;
                }
                step = 3;
            }
            case 3 -> {
                // the commands the case sent have run on the server (a stalled server ran them after the fixed delay:
                // shape.dir_and_scale was checked before either shape was made)
                if (serverBarrier != null && !serverBarrier.isDone()
                        && System.currentTimeMillis() - barrierSince < BARRIER_TIMEOUT_MS) {
                    waitTicks = 1;
                    return;
                }
                serverBarrier = null;
                String detail;
                boolean applied;
                try {
                    detail = c.verify().get();
                } catch (Throwable t) {
                    detail = "ERROR " + t;
                }
                if (!CASE_ERRORS.isEmpty()) {
                    detail = "FAIL threw " + List.copyOf(CASE_ERRORS).stream().distinct().limit(3).toList() + "; " + detail;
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

    /** A no-op queued on the server after the case's act: done once everything queued before it has run. */
    public static java.util.concurrent.Future<?> serverBarrier;
    public static long barrierSince;
    public static final long BARRIER_TIMEOUT_MS = 60_000;

    public static void startBarrier(MinecraftClient client) {
        MinecraftServer server = client.getServer();
        serverBarrier = server == null ? null : server.submit(() -> { });
        barrierSince = System.currentTimeMillis();
    }

    /** Regions a case has run in during this run. */
    public static final Set<Integer> USED_REGIONS = new HashSet<>();

    /** What the last clearLeftovers found (block@y offset -> count), for its log line. */
    public static final Map<String, Integer> LEFTOVER_KINDS = new TreeMap<>();

    /** Sets every non-air cell of a region to air on the server (no drops, no neighbour updates); how many there were. */
    public static int clearLeftovers(MinecraftClient client, int idx) {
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
    public static int pendingBaseline = 0;
    /** Every block state in the case's region before it ran — the exact-restore baseline. */
    public static BlockState[] pendingSnapshot = null;

    public static boolean hasVoidAir(BlockState[] cells) {
        for (BlockState s : cells) {
            if (s == null || s.isOf(Blocks.VOID_AIR)) return true;
        }
        return false;
    }

    public static BlockState[] snapshot(MinecraftClient client, int idx) {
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
    public static List<String> diffCells(MinecraftClient client, int idx, BlockState[] before) {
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
    public static String pendingDetail = "";
    public static boolean pendingApplied = false;

    public static void runUndo(MinecraftServer server, MinecraftClient client, int times) {
        try {
            ServerPlayerEntity sp = server.getPlayerManager().getPlayer(client.player.getUuid());
            var source = sp != null ? sp.getCommandSource() : server.getCommandSource();
            server.getCommandManager().executeWithPrefix(source, "/bp history undo all " + Math.max(1, times + 2));
        } catch (Throwable t) {
            LOGGER.warn("[EditorTest] undo failed: {}", t.toString());
        }
    }

    public static void safe(Runnable r, String label) {
        try {
            if (r != null) r.run();
        } catch (Throwable t) {
            caseError(label, t);
        }
    }

    public static boolean safeReady(Case c) {
        try {
            return c.act2Ready().getAsBoolean();
        } catch (Throwable t) {
            return false;
        }
    }


    // ------------------------------------------------------- command audit

    public static final List<String> AUDIT_RESULTS = HarnessCommandAudit.AUDIT_RESULTS;

    public static void runCommandAudit(MinecraftClient client) {
        HarnessCommandAudit.run(client);
    }

    // -------------------------------------------------------------- reporting
    /** The day and weather cycles and time before the run pinned them (setup), put back when it ends. */
    public static boolean runCycleWas = true, runWeatherCycleWas = true;
    public static long runTimeWas = -1;

    public static void report(MinecraftClient client) {
        HarnessReportWriter.writeReport(client);
    }

    public static int quitWait = 0, quitQuiet = 0;

    /**
     * Quits once no chunk is being generated. Quitting while one was (a case had just teleported the player far off)
     * sometimes hung the server at "Saving worlds" for good, the window black: vanilla's shutdown retries a chunk's
     * unload in one loop with no time limit, and the generation step still holding references on that chunk waits for
     * work on the server thread that the loop never lets run (reference count stuck at 5, workers idle).
     */
    public static void quitWhenSettled(MinecraftClient client) {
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
                    throw new IllegalStateException("cannot tell whether chunks are being made", e);
                }
            }
            return n;
        }, 1);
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

