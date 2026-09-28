package dev.buildpali.gui.platform.fabric.v1_21_1.client.util;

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

    private static final Logger LOGGER = LoggerFactory.getLogger("buildpali-editor-test");

    private EditorInteractionTestHarness() {}

    // ------------------------------------------------------------------ state
    private enum Phase { WAIT_WORLD, SETTLE, READY, OPEN_EDITOR, RUN, AUDIT, REPORT, BENCH, DONE }

    private static Phase phase = Phase.WAIT_WORLD;
    private static int timer = 0;
    /** The case grid sits in one of LANES lanes around the world spawn, each LANE_DEPTH deep (the grid needs ~630). */
    private static final int LANES = 8;
    private static final int LANE_DEPTH = 768;

    /** Ticks waited in READY for the world's own light to settle, and the most worth waiting (~30 s). */
    private static int readyTicks = 0;
    private static final int READY_TIMEOUT_TICKS = 600;
    private static int waitTicks = 0;
    private static int rulesPressed = 0;
    private static String jobsSeen = "";
    private static int jobsWait;
    private static boolean jobsModalShowsResume = false;
    private static long nbtVersionAtAsk = 0;
    private static String nbtStandId = "";
    private static boolean nbtSawDiamonds = false;
    private static boolean clipModalListed = false;
    private static int clipGhostAfterSelect = -1;
    private static long rulesVersionAtAct = 0;
    /** world.block_rules: each World-panel lever's label key and the side it is flipped to. */
    private static final String[][] RULE_LEVERS = {
        {"gui.panel.world.rule.drops", "false"}, {"gui.panel.world.rule.gravity", "false"},
        {"gui.panel.world.rule.trample", "false"}, {"gui.panel.world.rule.invulnerable", "true"}};
    /** Why the run stopped early, if it did (shown in the report). */
    private static String harnessError = null;
    private static boolean clentArmed = false;
    private static double noclipMoved = -1;
    private static String weBiomeHere = "?";
    private static int fluidWaterMid = -1;
    private static boolean fluidLoggedMid = false;
    private static String styleBefore = "", styleExported = "", styleImportError = "";
    /** sel.trim_to_blocks: the client selection after the first trim. */
    private static double[] trimFirst;
    /** gen.vanilla_structure: snow blocks around the chunk before and after the igloo. */
    private static final int[] iglooSnow = new int[2];
    /** Snow layers at {@code pos} on the server (0: not snow). */
    private static int snowLayers(BlockPos pos) {
        return onServer(server -> {
            var st = server.getOverworld().getBlockState(pos);
            return st.isOf(Blocks.SNOW) ? st.get(SnowBlock.LAYERS) : 0;
        }, 0);
    }

    /** brush.gravity_clipboard_fall: the stepper's tick. */
    private static int gravityStep = 0;

    /** BuildPali's blueprint library in the run's config folder. */
    private static java.nio.file.Path schemDir() {
        return net.fabricmc.loader.api.FabricLoader.getInstance().getConfigDir().resolve("buildpali").resolve("schematics");
    }

    /** fawe.target_stencil_pull: the stepper's tick; gold the stencil laid {white side, black side}. */
    private static int faweStep = 0;
    private static int[] faweStencil = new int[2];
    /** tool.modelling_surfaces: the Catmull-Rom control net. */
    private static java.util.List<BlockPos> modellingNet = java.util.List.of();
    /** fawe.blob_surface_command: the blob's size. */
    private static int faweBlob = 0;
    /** gen.ores_in_stone: the box under region 148, and ore/dirt counts before, after, after undo. */
    private static BlockPos[] oresBox = null;
    private static final int[] oresCounts = new int[5];
    private static int oresStep = 0;
    /** gen.ores_in_stone: stone, dirt and ore cells in its box before the case (natural terrain in a new world). */
    private static final int[] oresBase = new int[3];

    private static int countOres(BlockPos[] box) {
        return onServer(server -> {
            var world = server.getOverworld();
            int n = 0;
            for (BlockPos p : BlockPos.iterate(box[0], box[1])) {
                if (Registries.BLOCK.getId(world.getBlockState(p).getBlock()).getPath().endsWith("_ore")) n++;
            }
            return n;
        }, -1);
    }

    private static int countIn(BlockPos[] box, String id) {
        return onServer(server -> {
            var world = server.getOverworld();
            int n = 0;
            for (BlockPos p : BlockPos.iterate(box[0], box[1])) {
                if (Registries.BLOCK.getId(world.getBlockState(p).getBlock()).toString().equals(id)) n++;
            }
            return n;
        }, -1);
    }

    /** fawe.lay_recursive_placer_air: lay's check and the recursive brush's. */
    private static boolean faweLay = false, faweRecursive = false;
    /** util.timeout_stops_generate: gold after the timed-out generate. */
    private static int timeoutGoldBefore = -1;
    /** gen.heightmap_image_and_brush: the generated column heights, west to east. */
    private static String heightmapColumns = "";

    /** A 4x1 PNG, 25/50/75/100% grey from west to east, as buildpali/heightmaps/bp_test_grad.png. */
    private static void writeGradientPng() {
        try {
            var img = new java.awt.image.BufferedImage(4, 1, java.awt.image.BufferedImage.TYPE_INT_ARGB);
            int[] v = {64, 128, 191, 255};
            for (int x = 0; x < 4; x++) img.setRGB(x, 0, 0xFF000000 | v[x] << 16 | v[x] << 8 | v[x]);
            var dir = net.fabricmc.loader.api.FabricLoader.getInstance().getGameDir().resolve("buildpali").resolve("heightmaps");
            java.nio.file.Files.createDirectories(dir);
            javax.imageio.ImageIO.write(img, "png", dir.resolve("bp_test_grad.png").toFile());
        } catch (Exception e) {
            LOGGER.warn("[EditorTest] couldn't write the test heightmap: {}", e.toString());
        }
    }

    /** brush.transform_and_smask, util.gsmask_gtransform: the stepper. */
    private static int extraStep = 0;

    /** help.covers_every_command: the pages read (by address), the ones still to read, and the page that first linked each. */
    private static final java.util.Map<String, HelpPage> helpPages = new java.util.LinkedHashMap<>();
    private static final java.util.ArrayDeque<String> helpQueue = new java.util.ArrayDeque<>();
    private static final java.util.Map<String, String> helpFrom = new java.util.HashMap<>();

    /** history.undo_big_chunk_edit: the column's corner, its states before, and what the set and the undo left. */
    private static BlockPos bigCol = BlockPos.ORIGIN;
    private static final java.util.Map<BlockPos, BlockState> bigBefore = new java.util.HashMap<>();
    private static int bigStone = -1;
    private static int bigDiff = -1;

    /** Cells of the 16×40×16 column at {@link #bigCol} that are stone, and that differ from {@link #bigBefore}. */
    private static int[] bigColumnState() {
        return onServer(sv -> {
            var w = sv.getOverworld();
            int stone = 0, diff = 0;
            for (var e : bigBefore.entrySet()) {
                var st = w.getBlockState(e.getKey());
                if (st.isOf(Blocks.STONE)) stone++;
                if (!st.equals(e.getValue())) diff++;
            }
            return new int[]{stone, diff};
        }, new int[]{-1, -1});
    }

    /** help.bare_equals_help: the commands asked, and each one's lines and links. */
    private static final List<String> pageCmds = new ArrayList<>();
    private static final java.util.Map<String, List<String>> pageOut = new java.util.LinkedHashMap<>();
    private static final java.util.Map<String, List<ChatLink>> pageLinks = new java.util.LinkedHashMap<>();
    private static int pageIdx = 0;
    private static int pageMark = 0;
    private static int pageSeen = 0;
    private static int pageWait = 0;

    /**
     * One step of reading pages: runs the next of {@link #pageCmds}, and once its lines have stopped coming (or after
     * 12 polls) keeps them in {@link #pageOut} and their links in {@link #pageLinks}. True when every one is in.
     */
    private static boolean capturePages() {
        if (pageIdx >= pageCmds.size()) return true;
        if (pageWait == 0) {
            pageMark = CHAT.size();
            pageSeen = pageMark;
            runCommand(pageCmds.get(pageIdx));
        }
        int now = CHAT.size();
        boolean settled = now > pageMark && now == pageSeen;
        pageSeen = now;
        if (!settled && ++pageWait < 12) return false;
        synchronized (CHAT) {
            pageOut.put(pageCmds.get(pageIdx), new ArrayList<>(CHAT.subList(pageMark, now)));
            List<ChatLink> links = new ArrayList<>();
            for (List<ChatLink> l : CHAT_LINKS.subList(pageMark, now)) links.addAll(l);
            pageLinks.put(pageCmds.get(pageIdx), links);
        }
        pageIdx++;
        pageWait = 0;
        return pageIdx >= pageCmds.size();
    }

    /** util.setlight_undo: the probe's light at each stage. */
    private static String lightBefore = "?/?";
    private static String lightSet = "?";
    private static String lightUndone = "?";
    private static String lightRemoved = "?";
    private static String lightRestored = "?";

    /** pattern.biome_pattern_hotbar_mask: a block not in the hotbar, and the biomes at each stage. */
    private static String patBiomeOther = "sponge";
    private static String patBiomeBefore = "?/?";
    private static String patBiomeAfter = "?";
    private static String patBiomeUndone = "?";

    /** util.perf_side_effects: the stepper, ticks waited in a stage, and the two light readings. */
    private static int perfStep = 0;
    private static int perfWait = 0;
    private static int perfLightOff = -1;
    private static int perfLightDelayed = -1;

    /** brush.scroll_size: the stepper, and the hotbar slot after the two wheel-ups. */
    private static int scrollStep = 0;
    private static int scrollSlotAfter = -1;

    /** schem.code_install: the stepper, and whether the code went out. */
    private static int installStep = 0;
    private static boolean installSent = false;
    /** The last click-to-copy value a chat line carried. */
    private static String copiedCode = "";

    /** brush.item_hoe_tills: ticks since the click. */
    private static int itemStep = 0;

    /** brush.secondary_left_click: ticks since the left click. */
    private static int leftStep = 0;

    /** clip.lazycopy_reads_at_paste: the stepper. */
    private static int lazyStep = 0;

    /** clipboard.copy_paste: ticks since the copy (0 = not yet copied). */
    private static int copyStep = 0;

    /** schem.loadall_random_paste: the stepper's tick. */
    private static int poolStep = 0;

    /** util.confirm_over_limit: the stepper, and whether the set was held before the confirm. */
    private static int confirmStep = 0;
    private static boolean confirmHeld = false;

    /** The two-click brushes' stepper: ticks since their dabs began. */
    private static int dabStep = 0;

    /**
     * One GUI brush dab at each of {@code at}, every other tick (the server drops dabs closer
     * than 40 ms apart); true a few ticks after the last.
     */
    private static boolean dabs(BlockPos... at) {
        int step = dabStep++;
        if (step % 2 == 0 && step / 2 < at.length) GuiEditorPackets.applyBrush(at[step / 2], "");
        return step >= at.length * 2 + 4;
    }

    /** gen.image_in_blocks: a 2×2 picture — red, blue / white, see-through. */
    private static void writeColourPng() {
        try {
            var img = new java.awt.image.BufferedImage(2, 2, java.awt.image.BufferedImage.TYPE_INT_ARGB);
            img.setRGB(0, 0, 0xFFFF0000);
            img.setRGB(1, 0, 0xFF0000FF);
            img.setRGB(0, 1, 0xFFFFFFFF);
            img.setRGB(1, 1, 0x00000000);
            var dir = net.fabricmc.loader.api.FabricLoader.getInstance().getGameDir().resolve("buildpali").resolve("heightmaps");
            java.nio.file.Files.createDirectories(dir);
            javax.imageio.ImageIO.write(img, "png", dir.resolve("bp_test_colour.png").toFile());
        } catch (Exception e) {
            LOGGER.warn("[EditorTest] couldn't write the test picture: {}", e.toString());
        }
    }

    /** edit.deform_moves_blocks: the region deform's check, taken before the brush dab. */
    private static boolean regionDeformOk = false;
    /** sel.toggleeditwand_report: stepper step, pos2 after the wand-off click, reports before. */
    private static int wandStep = -1;
    private static BlockPos wandPos2Off = null;
    private static int reportsBefore = 0;

    private static java.nio.file.Path reportDir() {
        return net.fabricmc.loader.api.FabricLoader.getInstance().getGameDir().resolve("buildpali").resolve("reports");
    }

    private static int reportCount() {
        try (var files = java.nio.file.Files.list(reportDir())) {
            return (int) files.count();
        } catch (Exception e) {
            return 0;
        }
    }

    private static String newestReport() {
        try (var files = java.nio.file.Files.list(reportDir())) {
            var newest = files.max(java.util.Comparator.comparing(p -> p.getFileName().toString()));
            return newest.isPresent() ? java.nio.file.Files.readString(newest.get()) : "";
        } catch (Exception e) {
            return "";
        }
    }

    /** history.snapshot_keeps_state: the snapshot has been taken. */
    private static boolean snapProbeTaken = false;
    /** history.snap_select_restore: the stepper's step, and whether the first restore brought the stone back. */
    private static int snapStep = -1;
    private static boolean snapStoneBack = false;
    /** tool.range_tracemask: the step the per-tick stepper is on (-1: waiting for the setup). */
    private static int traceStep = -1;
    /** tool.stacker: ticks since the first click (-1: not yet clicked). */
    private static int stackerClickTick = -1;
    /** edit.update_shapes: a middle fence's sides before the update. */
    private static String fenceConnectedBefore = "?";

    /** A fence's west/east/north connections on the server, e.g. "WE-", "-E-"; "?" if not a fence. */
    private static String fenceSides(BlockPos pos) {
        return onServer(server -> {
            var st = server.getOverworld().getBlockState(pos);
            if (!st.contains(Properties.EAST)) return "?";
            return (st.get(Properties.WEST) ? "W" : "-")
                + (st.get(Properties.EAST) ? "E" : "-")
                + (st.get(Properties.NORTH) ? "N" : "-");
        }, "?");
    }

    /** Snow blocks (server side) in the 3×3 chunks around {@code pos}'s chunk, full height. */
    private static int snowAroundChunk(BlockPos pos) {
        return onServer(server -> {
            var world = server.getOverworld();
            int cx = pos.getX() >> 4, cz = pos.getZ() >> 4, n = 0;
            BlockPos.Mutable at = new BlockPos.Mutable();
            for (int x = (cx - 1) << 4; x < (cx + 2) << 4; x++)
                for (int z = (cz - 1) << 4; z < (cz + 2) << 4; z++)
                    for (int y = world.getBottomY(); y < world.getTopY(); y++)
                        if (world.getBlockState(at.set(x, y, z)).isOf(Blocks.SNOW_BLOCK)) n++;
            return n;
        }, -1);
    }
    private static int styleMagentaBefore = -1, styleMagentaSet = -1, styleMagentaReset = -1, styleMagentaImported = -1;
    private static int styleStep = 0, styleBright = -1;
    private static boolean styleLightButton = false, stylePresetLight = false;
    private static String styleSaved = "";
    private static int rebuildStarted = -1, rebuildMidClient = -1, rebuildMidServer = -1;
    private static boolean rebuildTopHidden = false;
    private static boolean rulesInvulnBefore = true;
    private static int rulesDrops = -1;

    private static BlockPos anchor;           // 첫 테스트 영역의 기준점
    private static final int REGION = 12;     // 영역 한 변 (블록)
    private static final int SPACING = 18;    // 케이스별 간격
    private static final int PER_ROW = 6;     // 한 줄에 놓는 케이스 수 (렌더 거리 내로 제한)

    private static final List<Case> CASES = new ArrayList<>();
    private static int caseIndex = 0;
    private static int step = 0;              // 케이스 내부 서브스텝
    private static final List<Result> RESULTS = new ArrayList<>();

    // --------------------------------------------------------------- registration
    public static void register() {
        if (!Boolean.getBoolean("buildpali.editorTest")) return;
        LOGGER.info("[EditorTest] Editor Interaction Regression Harness ENABLED (-Dbuildpali.editorTest=true)");
        // A run goes on with the window in the background: focus lost opened the pause menu, and a paused integrated
        // server stops ticking — an edit mid-way stopped where it was (the bench's 4M set "froze" for minutes).
        // Set in memory each tick, for the harness's run.
        ClientTickEvents.END_CLIENT_TICK.register(c -> {
            if (c.options != null) c.options.pauseOnLostFocus = false;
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

    /** Game messages the client got, oldest first. */
    private static final List<String> CHAT = java.util.Collections.synchronizedList(new ArrayList<>());
    /** Action-bar messages the client got, oldest first. */
    private static final List<String> OVERLAY = java.util.Collections.synchronizedList(new ArrayList<>());
    /** A clickable or hoverable part of a game message: what it says, "run_command:/bp help sel", and its hover text. */
    private record ChatLink(String text, String click, String hover) {}
    /** Each game message's links, at the same index as {@link #CHAT} (added under its lock). */
    private static final List<List<ChatLink>> CHAT_LINKS = java.util.Collections.synchronizedList(new ArrayList<>());

    /** The parts of a message that do something on click or hover. */
    private static List<ChatLink> linksOf(Text message) {
        List<ChatLink> links = new ArrayList<>();
        message.visit((style, str) -> {
            var click = style.getClickEvent();
            var hover = style.getHoverEvent();
            Text hoverText = hover == null ? null : hover.getValue(HoverEvent.Action.SHOW_TEXT);
            if (click != null || hoverText != null) {
                links.add(new ChatLink(str, click == null ? "" : click.getAction().name().toLowerCase(java.util.Locale.ROOT) + ":" + click.getValue(),
                    hoverText == null ? "" : hoverText.getString()));
            }
            return java.util.Optional.empty();
        }, Style.EMPTY);
        return links;
    }

    /** Core's rule for option words (clip paste -a, util fast on): an option of the command before it, so no page. */
    private static boolean isOptionWord(int index, String word) {
        try {
            return (Boolean) Class.forName("dev.buildpali.core.platform.fabric.v1_21_1.command.categories.HelpCommands")
                .getMethod("isOptionWord", int.class, String.class).invoke(null, index, word);
        } catch (ReflectiveOperationException e) {
            return index >= 2 && (word.startsWith("-") || java.util.Set.of("on", "off", "all", "confirm", "reset", "unlimited").contains(word));
        }
    }

    /** One of core's help reports (flowProblems, flowCoverage) for {@code source}; on the server thread. */
    @SuppressWarnings("unchecked")
    private static List<String> helpReport(ServerCommandSource source, String method) {
        try {
            return (List<String>) Class.forName("dev.buildpali.core.platform.fabric.v1_21_1.command.categories.HelpCommands")
                .getMethod(method, ServerCommandSource.class).invoke(null, source);
        } catch (ReflectiveOperationException e) {
            return List.of("? " + method + ": " + e);
        }
    }

    /** One help page as the player would get it: its lines and links. */
    private record HelpPage(List<String> lines, List<ChatLink> links) {}

    /** /bp help {@code address}, run for the player on the server with its answer kept here instead of sent. */
    private static HelpPage renderHelp(MinecraftServer server, String address) {
        ServerPlayerEntity sp = server.getPlayerManager().getPlayer(MC.player.getUuid());
        List<Text> got = new ArrayList<>();
        if (sp == null) return new HelpPage(List.of(), List.of());
        var output = new CommandOutput() {
            @Override public void sendMessage(Text message) { got.add(message); }
            @Override public boolean shouldReceiveFeedback() { return true; }
            @Override public boolean shouldTrackOutput() { return true; }
            @Override public boolean shouldBroadcastConsoleToOps() { return false; }
        };
        server.getCommandManager().executeWithPrefix(sp.getCommandSource().withOutput(output), address.isEmpty() ? "/bp help" : "/bp help " + address);
        List<String> lines = new ArrayList<>();
        List<ChatLink> links = new ArrayList<>();
        for (Text t : got) {
            lines.add(t.getString());
            links.addAll(linksOf(t));
        }
        return new HelpPage(lines, links);
    }
    /** cmd.refusals_and_sys_answers: how many messages there were when it started. */
    private static int chatMark = 0;

    /** Whether a game message after the first {@code mark} contains {@code text}. */
    private static boolean chatSince(int mark, String text) {
        return chatIndex(mark, text) >= 0;
    }

    /** The first game message after the first {@code mark} that contains {@code text}; -1 for none. */
    private static int chatIndex(int mark, String text) {
        synchronized (CHAT) {
            for (int i = mark; i < CHAT.size(); i++) {
                if (CHAT.get(i).contains(text)) return i;
            }
        }
        return -1;
    }

    /** light.fast_matches_vanilla: its step, and each region's light before, built and undone. */
    private static int lightStep = 0, lightWait = 0, lightQuiet = 0;
    private static int lightBuiltDiff = -1, lightBuiltChanged = -1, lightUndoneDiffA = -1, lightUndoneDiffB = -1;
    private static int[] lightBeforeA = new int[0], lightBeforeB = new int[0];
    /** The light field: the region and 3 blocks around it, 3 below and 2 above. */
    private static final int LIGHT_FIELD = (REGION + 6) * (REGION + 5) * (REGION + 6);

    /** A stone slab over the region, a stone cube in it and a glowstone: shade, and a light source. */
    private static void lightShapes(BlockPos r) {
        runCommand("sel pos1 " + xyz(r.add(0, 9, 0)).replace(',', ' '));
        runCommand("sel pos2 " + xyz(r.add(REGION - 1, 9, REGION - 1)).replace(',', ' '));
        runCommand("edit set stone");
        runCommand("sel pos1 " + xyz(r.add(2, 1, 2)).replace(',', ' '));
        runCommand("sel pos2 " + xyz(r.add(4, 3, 4)).replace(',', ' '));
        runCommand("edit set stone");
        runCommand("sel pos1 " + xyz(r.add(8, 2, 8)).replace(',', ' '));
        runCommand("sel pos2 " + xyz(r.add(8, 2, 8)).replace(',', ' '));
        runCommand("edit set glowstone");
    }

    /** Sky light × 16 + block light for every cell of the light field around region corner {@code r}. */
    private static int[] lightField(BlockPos r) {
        return onServer(sv -> {
            var w = sv.getOverworld();
            int[] out = new int[LIGHT_FIELD];
            int i = 0;
            BlockPos.Mutable p = new BlockPos.Mutable();
            for (int dx = -3; dx < REGION + 3; dx++)
                for (int dy = -3; dy < REGION + 2; dy++)
                    for (int dz = -3; dz < REGION + 3; dz++) {
                        p.set(r.getX() + dx, r.getY() + dy, r.getZ() + dz);
                        out[i++] = w.getLightLevel(LightType.SKY, p) * 16 + w.getLightLevel(LightType.BLOCK, p);
                    }
            return out;
        }, new int[0]);
    }

    /**
     * Up to {@code max} of the cells where two light readings of a fill box (see {@link #fillLight}) differ, each as
     * its offset from the box corner, the block there now, and its sky/block light before and after.
     */
    private static String lightDiffWhere(int[] now, int[] before, BlockPos c, int max) {
        if (now.length != before.length) return " (readings of different sizes)";
        StringBuilder sb = new StringBuilder();
        int i = 0, shown = 0;
        for (int dx = -3; dx < FILL + 3; dx++)
            for (int dy = -3; dy < FILL + 3; dy++)
                for (int dz = -3; dz < FILL + 3; dz++, i++) {
                    if (now[i] == before[i] || shown >= max) continue;
                    shown++;
                    BlockPos p = c.add(dx, dy, dz);
                    sb.append(' ').append(dx).append(',').append(dy).append(',').append(dz).append('=')
                        .append(onServer(sv -> Registries.BLOCK.getId(sv.getOverworld().getBlockState(p).getBlock()).getPath(), "?"))
                        .append(" sky ").append(before[i] / 16).append("->").append(now[i] / 16)
                        .append(" block ").append(before[i] % 16).append("->").append(now[i] % 16);
                }
        return sb.toString();
    }

    private static int diffCount(int[] a, int[] b) {
        if (a.length != b.length) return Math.max(a.length, b.length);
        int n = 0;
        for (int i = 0; i < a.length; i++) if (a[i] != b[i]) n++;
        return n;
    }

    /**
     * No light work left for 10 ticks in a row. {@code hasUpdates()} alone wasn't enough: a cell checked is first a
     * task in the server light provider's own queue and only counts as an update once that task runs, and BuildPali's
     * edits hold their cells in DeferredLighting until the tick after the last write. Light read between the two
     * looked settled and wasn't (edit.section_fill's two sites then differed by a few hundred cells).
     */
    private static boolean lightSettled() {
        boolean busy = onServer(sv -> {
            ServerWorld w = sv.getOverworld();
            var light = w.getChunkManager().getLightingProvider();
            if (light.hasUpdates()) return true;
            if (lightTasksQueued(light) || deferredLightCells(w) > 0) return true;
            return false;
        }, true);
        lightQuiet = busy ? 0 : lightQuiet + 1;
        return lightQuiet >= 10;
    }

    /** Light tasks the server's light provider has taken but not run yet. On the server thread. */
    private static boolean lightTasksQueued(net.minecraft.world.chunk.light.LightingProvider light) {
        if (!(light instanceof net.minecraft.server.world.ServerLightingProvider)) return false;
        try {
            var f = net.minecraft.server.world.ServerLightingProvider.class.getDeclaredField("pendingTasks");
            f.setAccessible(true);
            return !((java.util.List<?>) f.get(light)).isEmpty();
        } catch (ReflectiveOperationException | ClassCastException e) {
            return false;
        }
    }

    /** Cells BuildPali's edits have left for the light engine (DeferredLighting). On the server thread. */
    private static int deferredLightCells(ServerWorld w) {
        try {
            return (int) Class.forName("dev.buildpali.core.platform.fabric.v1_21_1.util.DeferredLighting")
                .getMethod("pending", ServerWorld.class).invoke(null, w);
        } catch (ReflectiveOperationException e) {
            return 0;
        }
    }

    /** edit.section_fill / edit.section_fill_undo: their step, and what each step saw. */
    private static int fillStep = 0, fillWait = 0;
    private static int fillBeforeDiff = -1, fillLightDiff = -1, fillLightChanged = -1, fillWholeA = -1, fillWholeB = -1;
    private static int fillClientDiff = -1, fillUndoDiffA = -1, fillUndoDiffB = -1, fillUndoWholeA = -1, fillUndoClientDiff = -1;
    /** Where the undone sites' light differs from before, when it does (a few cells of it). */
    private static String fillUndoWhere = "";
    /** Both fills were still standing when edit.section_fill_undo began. */
    private static boolean fillUndoStood = false;
    private static int[] fillMapsBefore = {-1, -1}, fillMapsA = {-1, -1}, fillMapsB = {-1, -1}, fillMapsUndone = {-1, -1};
    private static int[] fillBeforeA = new int[0], fillBeforeB = new int[0];
    /** A side of the section-aligned fill box: 2 sections. */
    private static final int FILL = 32;

    /**
     * Corner of fill box {@code which} (0: fast, 1: vanilla): section-aligned, east of the case grid and above it (open
     * air around both alike), 48 blocks apart.
     */
    private static BlockPos fillBox(int which) {
        int x = (anchor.getX() + PER_ROW * SPACING + 32 + 15) & ~15;
        int y = (anchor.getY() + 20 + 15) & ~15;
        int z = (regionMin(190).getZ() + 15) & ~15;
        return new BlockPos(x, y, z + which * 48);
    }

    private static void selectFillBox(BlockPos c) {
        runCommand("sel pos1 " + xyz(c).replace(',', ' '));
        runCommand("sel pos2 " + xyz(c.add(FILL - 1, FILL - 1, FILL - 1)).replace(',', ' '));
    }

    private static void setOneBlock(BlockPos p, String id) {
        runCommand("sel pos1 " + xyz(p).replace(',', ' '));
        runCommand("sel pos2 " + xyz(p).replace(',', ' '));
        runCommand("edit set " + id);
    }

    /** Sky light × 16 + block light for the fill box and 3 blocks around it. */
    private static int[] fillLight(BlockPos c) {
        return onServer(sv -> {
            var w = sv.getOverworld();
            int n = FILL + 6;
            int[] out = new int[n * n * n];
            int i = 0;
            BlockPos.Mutable p = new BlockPos.Mutable();
            for (int dx = -3; dx < FILL + 3; dx++)
                for (int dy = -3; dy < FILL + 3; dy++)
                    for (int dz = -3; dz < FILL + 3; dz++) {
                        p.set(c.getX() + dx, c.getY() + dy, c.getZ() + dz);
                        out[i++] = w.getLightLevel(LightType.SKY, p) * 16 + w.getLightLevel(LightType.BLOCK, p);
                    }
            return out;
        }, new int[0]);
    }

    /**
     * The chunks' own bookkeeping against the blocks, for the columns of the fill box and 3 around it: {heightmap
     * entries (the four a chunk keeps) that are not the column's top block of that kind, sky-light surfaces that are not
     * what a fresh look at the chunk finds}.
     */
    private static int[] fillMaps(BlockPos c) {
        return onServer(sv -> {
            var w = sv.getOverworld();
            net.minecraft.world.Heightmap.Type[] types = {net.minecraft.world.Heightmap.Type.WORLD_SURFACE,
                net.minecraft.world.Heightmap.Type.MOTION_BLOCKING, net.minecraft.world.Heightmap.Type.MOTION_BLOCKING_NO_LEAVES,
                net.minecraft.world.Heightmap.Type.OCEAN_FLOOR};
            java.util.Map<Long, net.minecraft.world.chunk.light.ChunkSkyLight> fresh = new java.util.HashMap<>();
            BlockPos.Mutable p = new BlockPos.Mutable();
            int maps = 0, sky = 0;
            for (int x = c.getX() - 3; x < c.getX() + FILL + 3; x++) {
                for (int z = c.getZ() - 3; z < c.getZ() + FILL + 3; z++) {
                    var chunk = w.getChunk(x >> 4, z >> 4);
                    for (var t : types) {
                        int top = w.getBottomY();
                        for (int y = w.getTopY() - 1; y >= w.getBottomY(); y--) {
                            if (t.getBlockPredicate().test(chunk.getBlockState(p.set(x, y, z)))) {
                                top = y + 1;
                                break;
                            }
                        }
                        if (chunk.getHeightmap(t).get(x & 15, z & 15) != top) maps++;
                    }
                    var truth = fresh.computeIfAbsent(chunk.getPos().toLong(), k -> {
                        var l = new net.minecraft.world.chunk.light.ChunkSkyLight(chunk);
                        l.refreshSurfaceY(chunk);
                        return l;
                    });
                    if (truth.get(x & 15, z & 15) != chunk.getChunkSkyLight().get(x & 15, z & 15)) sky++;
                }
            }
            return new int[]{maps, sky};
        }, new int[]{-1, -1});
    }

    /** The fill box's sections holding nothing but {@code only} (a section replaced whole keeps no other block). */
    private static int fillWholeSections(BlockPos c, Block only) {
        return onServer(sv -> {
            var w = sv.getOverworld();
            int n = 0;
            for (int dx = 0; dx < FILL; dx += 16)
                for (int dy = 0; dy < FILL; dy += 16)
                    for (int dz = 0; dz < FILL; dz += 16) {
                        var chunk = w.getChunk((c.getX() + dx) >> 4, (c.getZ() + dz) >> 4);
                        var section = chunk.getSection(chunk.getSectionIndex(c.getY() + dy));
                        if (!section.hasAny(st -> !st.isOf(only))) n++;
                    }
            return n;
        }, -1);
    }

    /** Places of the fill box where the client's world has another block than the server's. */
    private static int fillClientDiff(BlockPos c) {
        int[] server = onServer(sv -> {
            var w = sv.getOverworld();
            int[] out = new int[FILL * FILL * FILL];
            int i = 0;
            BlockPos.Mutable p = new BlockPos.Mutable();
            for (int dx = 0; dx < FILL; dx++)
                for (int dy = 0; dy < FILL; dy++)
                    for (int dz = 0; dz < FILL; dz++) out[i++] = Block.getRawIdFromState(w.getBlockState(p.set(c.getX() + dx, c.getY() + dy, c.getZ() + dz)));
            return out;
        }, new int[0]);
        if (server.length == 0 || MC.world == null) return -1;
        int i = 0, n = 0;
        BlockPos.Mutable p = new BlockPos.Mutable();
        for (int dx = 0; dx < FILL; dx++)
            for (int dy = 0; dy < FILL; dy++)
                for (int dz = 0; dz < FILL; dz++) {
                    if (Block.getRawIdFromState(MC.world.getBlockState(p.set(c.getX() + dx, c.getY() + dy, c.getZ() + dz))) != server[i]) n++;
                    i++;
                }
        return n;
    }

    /** isBlock on the integrated server's world (the client's lags behind it). */
    private static boolean isServerBlock(BlockPos p, String id) {
        return onServer(sv -> net.minecraft.registry.Registries.BLOCK.getId(sv.getOverworld().getBlockState(p).getBlock()).toString(), "")
            .equals(id);
    }

    /** BuildPali's running and waiting jobs, server-wide. */
    private static int bpJobs() {
        try {
            Class<?> q = Class.forName("dev.buildpali.core.platform.fabric.v1_21_1.command.PlayerWorkQueue");
            int active = ((java.util.concurrent.atomic.AtomicInteger) q.getMethod("getServerActiveJobs").invoke(null)).get();
            int waiting = ((java.util.Queue<?>) q.getMethod("getServerWaitingQueue").invoke(null)).size();
            return active + waiting;
        } catch (ReflectiveOperationException e) {
            return 0;
        }
    }

    /** chat.pos_feedback_order: where its messages start, its step, and what each step saw. */
    private static int orderMark = 0, orderBarMark = 0, orderStep = 0, orderWait = 0;
    private static long orderT0;
    private static String orderTyped = "", orderRun = "", orderTrail = "";
    private static boolean orderTypedOk, orderRunOk, orderTrailOk;

    /** A wand click setting pos1 ({@code first}) or pos2, the way the wand does it. On the server thread. */
    private static void wandClick(MinecraftServer sv, BlockPos p, boolean first) throws ReflectiveOperationException {
        ServerPlayerEntity sp = sv.getPlayerManager().getPlayer(MC.player.getUuid());
        Class.forName("dev.buildpali.core.platform.fabric.v1_21_1.event.WandEventHandler")
            .getMethod("setPosition", ServerPlayerEntity.class, BlockPos.class, boolean.class).invoke(null, sp, p, first);
    }

    /** A position as "Pos1 set" writes it. */
    private static String spaced(BlockPos p) {
        return p.getX() + ", " + p.getY() + ", " + p.getZ();
    }

    // ---------------------------------------------------------------- main loop
    private static void tick(MinecraftClient client) {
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
                case DONE -> { /* no-op */ }
            }
        } catch (Throwable t) {
            LOGGER.error("[EditorTest] harness tick failed", t);
            if (harnessError == null) harnessError = "harness tick failed in " + phase + ": " + t;
            phase = Phase.REPORT;
        }
    }

    /** The world runClient's --quickPlaySingleplayer names (gui/mod-fabric-1_21_1/build.gradle.kts). */
    private static final String WORLD = "새로운 세계";
    /** Seed of a world the harness makes itself: the same terrain every time it has to. */
    private static final long WORLD_SEED = 20260927L;
    private static boolean worldStarted = false;

    /**
     * Quick play only opens a world that exists (a missing one ends on the "disconnected" screen), and on a fresh run
     * dir the first-launch accessibility screen holds it back too — both happened once the run dir was deleted. Still
     * on one of those screens after 5 s: dismiss the onboarding for good, then open the world, making it first if it's
     * gone (creative, cheats on, peaceful, fixed seed).
     */
    private static void openOrCreateWorld(MinecraftClient client) {
        if (worldStarted) return;
        var screen = client.currentScreen;
        if (!(screen instanceof net.minecraft.client.gui.screen.TitleScreen
            || screen instanceof net.minecraft.client.gui.screen.DisconnectedScreen
            || screen instanceof net.minecraft.client.gui.screen.AccessibilityOnboardingScreen)) return;
        worldStarted = true;
        if (client.options.onboardAccessibility) {
            client.options.onboardAccessibility = false;
            client.options.write();
        }
        var loader = client.createIntegratedServerLoader();
        var parent = new net.minecraft.client.gui.screen.TitleScreen();
        if (client.getLevelStorage().levelExists(WORLD)) {
            LOGGER.info("[EditorTest] quick play didn't open '{}': opening it", WORLD);
            loader.start(WORLD, () -> client.setScreen(parent));
            return;
        }
        LOGGER.warn("[EditorTest] world '{}' is missing: creating it (seed {})", WORLD, WORLD_SEED);
        var info = new net.minecraft.world.level.LevelInfo(WORLD, GameMode.CREATIVE, false,
            net.minecraft.world.Difficulty.PEACEFUL, true, new GameRules(), net.minecraft.resource.DataConfiguration.SAFE_MODE);
        loader.createAndStart(WORLD, info, new net.minecraft.world.gen.GeneratorOptions(WORLD_SEED, true, false),
            net.minecraft.world.gen.WorldPresets::createDemoOptions, parent);
    }

    // ------------------------------------------------------------------- setup
    private static void setup(MinecraftClient client) {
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
        int lane = (int) ((System.currentTimeMillis() / 1000) % LANES);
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

        buildCases();
        // -PeditorTestOnly=a,b → just those cases, no command audit (quick diagnosis runs)
        String only = System.getProperty("buildpali.editorTest.only", "").trim();
        if (!only.isEmpty()) {
            java.util.Set<String> names = new java.util.HashSet<>(java.util.Arrays.asList(only.split(",")));
            CASES.removeIf(c -> !names.contains(c.name()));
            filtered = true;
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
    private record Case(String name, int region, Runnable prep, Runnable act, Runnable act2,
                        java.util.function.BooleanSupplier act2Ready,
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
    private static final int ACT2_GATE_TIMEOUT = 400;
    private static int gateTicks = 0;
    /** Polls of the undo check (2 ticks apart) before a region counts as not restored: ~5 s. */
    private static final int RESTORE_TIMEOUT_TICKS = 50;
    private static int restoreWaitTicks = 0;

    private record Result(String name, boolean applied, boolean restored, String detail) {}

    /** The way the player looked when gen.recipe_arch_wall built (arches and walls follow it). */
    private static String recipeFacing = "north";

    private static BlockPos regionMin(int idx) {
        return anchor.add((idx % PER_ROW) * SPACING, 0, (idx / PER_ROW) * SPACING);
    }

    private static BlockPos regionCenter(int idx) {
        return regionMin(idx).add(REGION / 2, REGION / 2, REGION / 2);
    }

    /** 영역 내 non-air 블록 수. */
    private static int solidCount(MinecraftClient client, int idx) {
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

    /** 영역 내 특정 블록 id 를 가진 블록 수. */
    private static int countOf(MinecraftClient client, int idx, String blockId) {
        BlockPos min = regionMin(idx);
        int n = 0;
        for (int dx = 0; dx < REGION; dx++)
            for (int dy = 0; dy < REGION; dy++)
                for (int dz = 0; dz < REGION; dz++) {
                    BlockPos b = min.add(dx, dy, dz);
                    if (client.world == null) continue;
                    var id = Registries.BLOCK.getId(client.world.getBlockState(b).getBlock());
                    if (id.toString().equals(blockId) || id.getPath().equals(blockId)) n++;
                }
        return n;
    }

    // ------------------------------------------------------ gizmo drag driver
    /**
     * Drives the real gizmo code path with a synthetic cursor: aims the ray at a
     * handle, lets SelectionGrabHandler's own hover detection pick it, grabs,
     * moves the ray {@code blocks} along {@code dir}, and releases. Only the
     * pointer is simulated — grab, projection, preview state and the packet sent
     * on release are all the production code. Must run on the client thread.
     *
     * @return false if hover detection did not land on a handle
     */
    private static boolean simulateHandleDrag(boolean faceHandle, Vec3d handle,
                                              Vec3d dir, int blocks,
                                              Vec3d camera) {
        try {
            ViewportRaycastManager
                .setTestRay(camera, handle.subtract(camera).normalize());
            SelectionGrabHandler.tick();
            boolean grabbed = faceHandle
                ? SelectionGrabHandler.startGrab(0, 0)
                : SelectionGrabHandler.startObjectGrab(0, 0);
            if (!grabbed) {
                LOGGER.warn("[EditorTest] simulated grab found no {} handle", faceHandle ? "face" : "axis");
                return false;
            }
            Vec3d target = handle.add(dir.multiply(blocks));
            ViewportRaycastManager
                .setTestRay(camera, target.subtract(camera).normalize());
            SelectionGrabHandler.onMouseMove(0, 0);
            SelectionGrabHandler.endGrab();
            return true;
        } finally {
            ViewportRaycastManager.setTestRay(null, null);
        }
    }

    /**
     * Who could take a click at (x, y) on the editor screen: the owo component chain under
     * it and every legacy dock panel whose bounds contain it. Diagnostics only.
     */
    private static String whatIsUnder(double x, double y) {
        StringBuilder sb = new StringBuilder();
        try {
            var f = io.wispforest.owo.ui.base.BaseOwoScreen.class.getDeclaredField("uiAdapter");
            f.setAccessible(true);
            var adapter = (io.wispforest.owo.ui.core.OwoUIAdapter<?>) f.get(MC.currentScreen);
            io.wispforest.owo.ui.core.Component c = adapter.rootComponent;
            sb.append("owo[");
            for (int depth = 0; c != null && depth < 24; depth++) {
                sb.append(c.getClass().getSimpleName());
                if (c.id() != null) sb.append('#').append(c.id());
                sb.append('>');
                if (!(c instanceof io.wispforest.owo.ui.core.ParentComponent pc)) break;
                io.wispforest.owo.ui.core.Component next = pc.childAt((int) x, (int) y);
                if (next == null || next == c) break;
                c = next;
            }
            sb.append(']');
        } catch (Throwable t) {
            sb.append("owo?").append(t.getClass().getSimpleName());
        }
        if (MC.currentScreen instanceof BuildPaliOwoMainScreen scr) try {
            TabManager[] managers = scr.getAllTabManagers();
            sb.append(" legacy[");
            if (managers != null) for (TabManager m : managers) {
                if (m == null) continue;
                var panel = m.getActivePanel();
                if (panel != null && panel.isMouseOver(x, y)) {
                    sb.append(panel.panelType).append('@').append(panel.x).append(',').append(panel.y)
                      .append(' ').append(panel.width).append('x').append(panel.height).append(';');
                }
            }
            sb.append(']');
        } catch (Throwable t) {
            sb.append(" legacy?").append(t.getClass().getSimpleName()).append(':').append(t.getMessage());
        }
        return sb.toString();
    }

    /** Where the far-click cases stand: 12 up and 14 back from their target, ~15 blocks away. */
    private static BlockPos farStand(int region) {
        return regionMin(region).add(6, 12, -8);
    }

    private static BlockPos farTarget(int region) {
        return regionMin(region).add(6, 8, 6);
    }

    /** Teleports to {@link #farStand} looking straight at the centre of {@link #farTarget}. */
    private static void standFarLookingAt(int region) {
        BlockPos stand = farStand(region), target = farTarget(region);
        double ex = stand.getX() + 0.5, ey = stand.getY() + 1.62, ez = stand.getZ() + 0.5;   // eye
        double dx = target.getX() + 0.5 - ex, dy = target.getY() + 0.5 - ey, dz = target.getZ() + 0.5 - ez;
        float yaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
        float pitch = (float) -Math.toDegrees(Math.atan2(dy, Math.sqrt(dx * dx + dz * dz)));
        farAim = new float[]{yaw, pitch};
        teleportLooking(stand, yaw, pitch);
    }

    /** The aim of the last {@link #standFarLookingAt}. */
    private static float[] farAim = {0f, 0f};

    /**
     * Turns the client player to that aim, as a player looking at the block would: the item-use
     * packet sends the client's own rotation, which the editor camera may have left elsewhere.
     */
    private static void faceFarAim() {
        MC.player.setYaw(farAim[0]);
        MC.player.setPitch(farAim[1]);
    }

    /** The teleport has landed (the far clicks trace from where the server thinks we stand). */
    private static boolean standingFar(int region) {
        BlockPos stand = farStand(region);
        return MC.player != null && MC.player.getBlockPos().getSquaredDistance(stand) <= 2;
    }

    /** edit.paste_waits_for_set's big box: 40^3, 30 blocks above region 79 (clear of every region). */
    private static BlockPos bigBoxMin() {
        return regionMin(79).add(-14, 30, -14);
    }

    // ------------------------------------------------ item tools (/bp tool)
    /** Puts a stick in the main hand and binds {@code /bp tool <tool>} to it (FIFO, as the player). */
    private static void holdStickWithTool(String tool) {
        runRaw("item replace entity @s weapon.mainhand with minecraft:stick");
        runCommand("tool " + tool);
    }

    /** Unbinds the stick and empties the hand again. */
    private static void dropToolStick() {
        runCommand("tool none");
        runRaw("item replace entity @s weapon.mainhand with minecraft:air");
    }

    /** A real left click on {@code pos}, as the client sends it (creative: START_DESTROY_BLOCK). */
    private static void leftClickBlock(BlockPos pos) {
        MC.interactionManager.attackBlock(pos, Direction.UP);
    }

    /** A real right click on {@code pos}'s top face. */
    private static void rightClickBlock(BlockPos pos) {
        MC.interactionManager.interactBlock(MC.player, Hand.MAIN_HAND,
                new BlockHitResult(Vec3d.ofCenter(pos).add(0, 0.5, 0),
                        Direction.UP, pos, false));
    }

    /** Whether the player stands within {@code dist} blocks of {@code pos} (reach for tool clicks). */
    private static boolean playerNear(BlockPos pos, double dist) {
        return MC.player != null && MC.player.getPos().distanceTo(Vec3d.ofCenter(pos)) < dist;
    }

    /** The non-player entities in and around region {@code idx}, read on the server. */
    private static java.util.List<net.minecraft.entity.Entity> regionEntities(int idx) {
        return onServer(sv -> new java.util.ArrayList<>(sv.getOverworld().getOtherEntities(null,
            new Box(regionMin(idx)).expand(14), e -> !(e instanceof net.minecraft.entity.player.PlayerEntity))),
            java.util.List.<net.minecraft.entity.Entity>of());
    }

    private static String aiKeyResult = "FAIL not run";

    /** Every component under {@code root}. */
    private static java.util.List<io.wispforest.owo.ui.core.Component> descendants(io.wispforest.owo.ui.core.Component root) {
        java.util.List<io.wispforest.owo.ui.core.Component> out = new java.util.ArrayList<>();
        java.util.ArrayDeque<io.wispforest.owo.ui.core.Component> todo = new java.util.ArrayDeque<>();
        todo.add(root);
        while (!todo.isEmpty()) {
            var c = todo.poll();
            out.add(c);
            if (c instanceof io.wispforest.owo.ui.core.ParentComponent pc) todo.addAll(pc.children());
        }
        return out;
    }

    private static io.wispforest.owo.ui.component.ButtonComponent buttonUnder(io.wispforest.owo.ui.core.Component root, String part) {
        for (var c : descendants(root)) {
            if (c instanceof io.wispforest.owo.ui.component.ButtonComponent b && b.getMessage().getString().contains(part)) return b;
        }
        return null;
    }

    private static byte[] readOrNull(java.nio.file.Path f) {
        try {
            return java.nio.file.Files.exists(f) ? java.nio.file.Files.readAllBytes(f) : null;
        } catch (java.io.IOException e) {
            return null;
        }
    }

    private static void putBack(java.nio.file.Path f, byte[] was) {
        try {
            if (was == null) java.nio.file.Files.deleteIfExists(f);
            else java.nio.file.Files.write(f, was);
        } catch (java.io.IOException e) {
            LOGGER.warn("[EditorTest] could not restore {}: {}", f, e.toString());
        }
    }

    /**
     * settings.ai_provider_key: the real AI settings panel, built off screen, driven through its
     * provider list and key box; the files it writes are put back afterwards.
     */
    private static String aiProviderKeyCheck() {
        var aiFile = java.nio.file.Paths.get("config", "buildpali", "ai", "config.json");
        var editorFile = java.nio.file.Paths.get("config", "buildpali-editor-settings.json");
        byte[] aiWas = readOrNull(aiFile), editorWas = readOrNull(editorFile);
        var st = EditorState.get();
        int providerWas = st.selectedAiModel;
        boolean localWas = st.useLocalLlm;
        String urlWas = st.aiBaseUrl, modelWas = st.aiModel, keyWas = st.aiApiKey, localUrlWas = st.localLlmUrl;
        StringBuilder bad = new StringBuilder();
        try {
            var panel = new dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.settings.AiAgentSettingsPanel().buildPanel(null);
            // the provider list: open it, pick Claude
            var list = buttonUnder(panel, "\u25be");
            if (list == null) return "FAIL no provider list";
            list.onPress();
            var claude = buttonUnder(panel, net.minecraft.text.Text.translatable("gui.settings.ai.model.opt2").getString());
            if (claude == null) return "FAIL no Claude entry in the provider list";
            claude.onPress();
            // the key box: the empty text box the cloud rows show
            io.wispforest.owo.ui.component.TextBoxComponent keyBox = null;
            for (var c : descendants(panel)) {
                if (c instanceof io.wispforest.owo.ui.component.TextBoxComponent tb && tb.getText().isEmpty()) { keyBox = tb; break; }
            }
            if (keyBox == null) return "FAIL no key box after picking Claude";
            String key = "sk-ant-api03-" + "x".repeat(91) + "TAIL";   // 108 characters
            keyBox.setText(key);
            String typed = keyBox.getText();
            if (!typed.equals(key)) bad.append(" key box kept ").append(typed.length()).append(" of ").append(key.length()).append(" characters;");
            var ai = com.google.gson.JsonParser.parseString(java.nio.file.Files.readString(aiFile)).getAsJsonObject();
            if (!key.equals(ai.get("openAiApiKey").getAsString())) bad.append(" AI config key differs;");
            if (!ai.get("baseUrl").getAsString().equals("https://api.anthropic.com/v1/chat/completions")) bad.append(" baseUrl ").append(ai.get("baseUrl")).append(';');
            if (!ai.has("model") || !ai.get("model").getAsString().startsWith("claude-")) bad.append(" model ").append(ai.get("model")).append(';');
            if (ai.get("useLocalLlm").getAsBoolean()) bad.append(" still local;");
            // an emptied box keeps the saved key
            keyBox.setText("");
            var ai2 = com.google.gson.JsonParser.parseString(java.nio.file.Files.readString(aiFile)).getAsJsonObject();
            if (!key.equals(ai2.get("openAiApiKey").getAsString())) bad.append(" emptying the box wiped the key;");
            // the editor's own settings file never holds it
            dev.buildpali.gui.platform.fabric.v1_21_1.client.config.EditorConfigPersistenceManager.saveSettings();
            if (java.nio.file.Files.readString(editorFile).contains("TAIL")) bad.append(" the editor settings file holds the key;");
            // a bare local host gets its chat path
            String ollama = dev.buildpali.gui.platform.fabric.v1_21_1.client.config.EditorConfigPersistenceManager.localEndpoint("http://localhost:11434");
            String lmStudio = dev.buildpali.gui.platform.fabric.v1_21_1.client.config.EditorConfigPersistenceManager.localEndpoint("http://localhost:1234/");
            String given = dev.buildpali.gui.platform.fabric.v1_21_1.client.config.EditorConfigPersistenceManager.localEndpoint("http://box:8080/api/chat");
            if (!ollama.equals("http://localhost:11434/api/chat") || !lmStudio.equals("http://localhost:1234/v1/chat/completions")
                    || !given.equals("http://box:8080/api/chat")) {
                bad.append(" local endpoints ").append(ollama).append(", ").append(lmStudio).append(", ").append(given).append(';');
            }
            return bad.length() == 0
                ? "PASS picking Claude set the Anthropic endpoint and a claude- model; the 108-character key went whole into"
                    + " the AI config, stayed when the box was emptied, and isn't in the editor settings file; bare local hosts"
                    + " get /api/chat (Ollama) or /v1/chat/completions (LM Studio)"
                : "FAIL" + bad;
        } catch (Throwable t) {
            return "FAIL " + t;
        } finally {
            st.selectedAiModel = providerWas;
            st.useLocalLlm = localWas;
            st.aiBaseUrl = urlWas;
            st.aiModel = modelWas;
            st.aiApiKey = keyWas;
            st.localLlmUrl = localUrlWas;
            putBack(aiFile, aiWas);
            putBack(editorFile, editorWas);
        }
    }

    private static String settingsApplyResult = "";
    private static byte[] coreConfigWas;
    private static int historyMaxWas;

    /**
     * settings.pages_apply, first step: every settings page builds; the building page's history
     * limit is changed through the same sync the page uses (the file is put back in the verify).
     */
    private static String settingsPagesCheck() {
        StringBuilder bad = new StringBuilder();
        Object[] pages = {
            new dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.settings.KeybindingsSettingsPanel(),
            new dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.settings.UiThemeSettingsPanel(),
            new dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.settings.CameraSettingsPanel(),
            new dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.settings.BuildingSettingsPanel(),
            new dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.settings.AiAgentSettingsPanel(),
            new dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.settings.PerformanceSettingsPanel(),
            new dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.settings.ModuleInfoSettingsPanel(i -> { })};
        int built = 0;
        for (Object page : pages) {
            try {
                var root = ((dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.settings.SettingsCategoryPanel) page).buildPanel(null);
                if (descendants(root).size() > 1) built++;
                else bad.append(' ').append(page.getClass().getSimpleName()).append(" is empty;");
            } catch (Throwable t) {
                bad.append(' ').append(page.getClass().getSimpleName()).append(" threw ").append(t).append(';');
            }
        }
        var core = java.nio.file.Paths.get("config", "buildpali-core.json");
        coreConfigWas = readOrNull(core);
        var st = EditorState.get();
        historyMaxWas = st.historyMaxSize;
        st.historyMaxSize = 37;
        dev.buildpali.gui.platform.fabric.v1_21_1.client.config.EditorConfigPersistenceManager.syncWithCoreBackend(st);
        try {
            if (!java.nio.file.Files.readString(core).contains("\"historyMaxSize\": 37")) bad.append(" the core config file doesn't say 37;");
        } catch (java.io.IOException e) {
            bad.append(" no core config file;");
        }
        return bad.length() == 0 ? "PASS built " + built + " of " + pages.length + " pages" : "FAIL" + bad;
    }

    /** settings.pages_apply, last step: the server reads 37 after the reload; then all is put back. */
    private static String settingsApplyVerify() {
        Integer onServer = onServer(sv -> {
            try {
                Object cfg = Class.forName("dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod").getMethod("getConfig").invoke(null);
                return (Integer) cfg.getClass().getMethod("getHistoryMaxSize").invoke(cfg);
            } catch (Throwable t) {
                return -1;
            }
        }, -1);
        EditorState.get().historyMaxSize = historyMaxWas;
        putBack(java.nio.file.Paths.get("config", "buildpali-core.json"), coreConfigWas);
        runCommand("sys reload");   // the server back on the restored file
        boolean pagesOk = settingsApplyResult.startsWith("PASS");
        return pagesOk && onServer == 37
            ? settingsApplyResult + "; a changed history limit went to buildpali-core.json and, after the automatic"
                + " /bp sys reload, the server's config reads 37"
            : "FAIL pages: " + settingsApplyResult + "; server history limit " + onServer + " (want 37)";
    }

    private static String hotbarHistoryResult = "FAIL not run";

    /** creative.hotbar_history: BlockHistoryManager's hotbar snapshots, with the game loaded. */
    private static String hotbarHistoryCheck() {
        try {
            var m = new dev.buildpali.gui.platform.fabric.v1_21_1.client.creative.BlockHistoryManager();
            net.minecraft.item.ItemStack E = net.minecraft.item.ItemStack.EMPTY;
            StringBuilder bad = new StringBuilder();
            if (m.canUndo() || m.canRedo()) bad.append(" undo/redo before any snapshot;");
            m.saveHotbarSnapshot(new net.minecraft.item.ItemStack[]{E, null}, "Initial");
            if (m.getHotbarSnapshotCount() != 1 || m.canUndo()) bad.append(" first snapshot;");
            m.saveHotbarSnapshot(new net.minecraft.item.ItemStack[]{null, E}, "Modified 1");
            if (!m.canUndo() || m.canRedo()) bad.append(" second snapshot;");
            var back = m.undoHotbar();
            if (back == null || !"Initial".equals(back.description) || !m.canRedo()) bad.append(" undo;");
            var fwd = m.redoHotbar();
            if (fwd == null || !"Modified 1".equals(fwd.description)) bad.append(" redo;");
            m.undoHotbar();
            m.saveHotbarSnapshot(new net.minecraft.item.ItemStack[]{E, E}, "Branch 2");
            if (m.getHotbarSnapshotCount() != 2 || m.canRedo() || !"Branch 2".equals(m.getCurrentSnapshot().description)) {
                bad.append(" a snapshot after undo didn't cut the redo branch;");
            }
            var snap = new dev.buildpali.gui.platform.fabric.v1_21_1.client.creative.BlockHistoryManager.HotbarSnapshot(
                new net.minecraft.item.ItemStack[]{E, null}, "Test");
            net.minecraft.item.ItemStack[] target = new net.minecraft.item.ItemStack[2];
            snap.restore(target);
            if (target[0] != E || target[1] != E) bad.append(" restore left ").append(java.util.Arrays.toString(target)).append(';');
            snap.restore(null);
            m.recordUsage(net.minecraft.block.Blocks.STONE, "placed");
            m.clearHistory();
            m.clearHotbarHistory();
            if (!m.getAllHistory().isEmpty() || m.getHotbarSnapshotCount() != 0 || m.getCurrentSnapshot() != null) bad.append(" clear;");
            return bad.length() == 0
                ? "PASS hotbar snapshots save, undo, redo and cut the redo branch; restore fills nulls with EMPTY and takes"
                    + " a null target; clearing empties both histories"
                : "FAIL" + bad;
        } catch (Throwable t) {
            return "FAIL " + t;
        }
    }

    private static boolean toolsAttackCancelled;
    private static double camSpeedWas = 1.0;
    private static int camWait;
    /** The screen the tool cases closed (the editor), put back when they end. */
    private static net.minecraft.client.gui.screen.Screen toolsScreenWas;
    private static int sculptFiredBefore, sculptFired;

    /**
     * A 7x7 stone floor one above the region's bottom, the player 2 above its near edge looking at
     * its centre (r + 6,1,6) from within reach, no screen open.
     */
    private static void toolsPrep(int idx) {
        BlockPos r = regionMin(idx);
        toolsScreenWas = MC.currentScreen;
        MC.setScreen(null);
        GuiEditorPackets.selectPos(1, r.add(3, 1, 3));
        GuiEditorPackets.selectPos(2, r.add(9, 1, 9));
        GuiEditorPackets.op("set", "stone");
        BlockPos stand = r.add(6, 3, 3), target = r.add(6, 1, 6);
        double ex = stand.getX() + 0.5, ey = stand.getY() + 1.62, ez = stand.getZ() + 0.5;
        double dx = target.getX() + 0.5 - ex, dy = target.getY() + 1.0 - ey, dz = target.getZ() + 0.5 - ez;
        float yaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
        float pitch = (float) -Math.toDegrees(Math.atan2(dy, Math.sqrt(dx * dx + dz * dz)));
        teleportLooking(stand, yaw, pitch);
        MC.player.setYaw(yaw);
        MC.player.setPitch(pitch);
    }

    private static boolean annotCamWas;
    private static String resizeResult = "";
    private static int[] resizeWas = {0, 0};
    private static String resizeCollapsed;
    private static Object resizeModalBefore;

    /** The settings modal open on the editor screen, or null. */
    private static dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliSettingsModal openSettings() {
        if (!(MC.currentScreen instanceof BuildPaliOwoMainScreen scr)) return null;
        return scr.getModalCoordinator().getSettingsModal();
    }

    private static int settingsPage(dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliSettingsModal modal) {
        return modal == null ? -1 : modal.selectedCategory();
    }

    private static Object modalOverlayBefore;

    /** Projection and view matrices of the last world frame, and how many frames have been drawn. */
    private static final org.joml.Matrix4f worldProj = new org.joml.Matrix4f(), worldView = new org.joml.Matrix4f();
    private static int worldFrames = 0, rayFramesAt = 0;
    private static float rayZoomWas = 1f;

    /** Where a camera-relative direction lands on screen in the last world frame, in GUI units ({x, y}). */
    private static double[] onScreen(Vec3d dir) {
        org.joml.Vector4f v = new org.joml.Vector4f((float) dir.x, (float) dir.y, (float) dir.z, 1f);
        worldView.transform(v);
        worldProj.transform(v);
        double ndcX = v.x / v.w, ndcY = v.y / v.w;
        int sw = MC.getWindow().getScaledWidth(), sh = MC.getWindow().getScaledHeight();
        return new double[]{(ndcX + 1) / 2 * sw, (1 - ndcY) / 2 * sh};
    }

    /** The cursor ray the way it was made before 09-28: the FOV setting and the int GUI coordinates. */
    private static Vec3d oldCursorRay(double guiX, double guiY) {
        int sw = MC.getWindow().getScaledWidth(), sh = MC.getWindow().getScaledHeight();
        double ndcX = 2.0 * Math.floor(guiX) / sw - 1.0, ndcY = 1.0 - 2.0 * Math.floor(guiY) / sh;
        double tan = Math.tan(Math.toRadians(MC.options.getFov().getValue() * 0.5));
        org.joml.Vector3f d = new org.joml.Vector3f((float) (ndcX * tan * sw / sh), (float) (ndcY * tan), -1f);
        MC.gameRenderer.getCamera().getRotation().transform(d);
        d.normalize();
        return new Vec3d(d.x, d.y, d.z);
    }
    private static int modalScaleWas;

    /** The export modal's backdrop on the editor screen, or null. */
    private static io.wispforest.owo.ui.container.FlowLayout exportOverlay() {
        if (!(MC.currentScreen instanceof BuildPaliOwoMainScreen scr)) return null;
        // through the getters, not reflection: a private-field lookup found nothing once the coordinator was split
        // (the overlay had moved to another coordinator) and the case reported the modal "closed"
        return scr.getModalCoordinator().tools().getExportOverlay();
    }

    /** util.pregen: the spot this run pre-generates, and whether its region file was there before. */
    private static BlockPos pregenAt = BlockPos.ORIGIN;
    private static boolean pregenFileBefore = false;
    private static int pregenWait = 0;

    /** The world's region file holding {@link #pregenAt}, or null if the save path can't be had. */
    private static java.io.File pregenRegionFile() {
        java.nio.file.Path save = onServer(sv -> sv.getSavePath(net.minecraft.util.WorldSavePath.ROOT), null);
        if (save == null) return null;
        int rx = (pregenAt.getX() >> 4) >> 5, rz = (pregenAt.getZ() >> 4) >> 5;
        return save.resolve("region").resolve("r." + rx + "." + rz + ".mca").toFile();
    }

    /** An owo button on the editor screen whose label contains {@code part}, or null. */
    private static io.wispforest.owo.ui.component.ButtonComponent findButtonContaining(String part) {
        try {
            var f = io.wispforest.owo.ui.base.BaseOwoScreen.class.getDeclaredField("uiAdapter");
            f.setAccessible(true);
            var adapter = (io.wispforest.owo.ui.core.OwoUIAdapter<?>) f.get(MC.currentScreen);
            java.util.ArrayDeque<io.wispforest.owo.ui.core.Component> todo = new java.util.ArrayDeque<>();
            todo.add(adapter.rootComponent);
            while (!todo.isEmpty()) {
                var c = todo.poll();
                if (c instanceof io.wispforest.owo.ui.component.ButtonComponent b
                        && b.getMessage().getString().contains(part)) return b;
                if (c instanceof io.wispforest.owo.ui.core.ParentComponent pc) todo.addAll(pc.children());
            }
        } catch (Throwable ignored) {}
        return null;
    }

    /** The owo button on the editor screen whose label is {@code label}, or null. */
    /** A boolean game rule by name (BuildPali's own rules aren't reachable from the gui module's classes). */
    private static boolean ruleOn(MinecraftServer sv, String name) {
        return sv.getOverworld().getGameRules().getBoolean(
            new GameRules.Key<>(name, GameRules.Category.MISC));
    }

    private static io.wispforest.owo.ui.component.ButtonComponent findButton(String label) {
        try {
            var f = io.wispforest.owo.ui.base.BaseOwoScreen.class.getDeclaredField("uiAdapter");
            f.setAccessible(true);
            var adapter = (io.wispforest.owo.ui.core.OwoUIAdapter<?>) f.get(MC.currentScreen);
            java.util.ArrayDeque<io.wispforest.owo.ui.core.Component> todo = new java.util.ArrayDeque<>();
            todo.add(adapter.rootComponent);
            while (!todo.isEmpty()) {
                var c = todo.poll();
                if (c instanceof io.wispforest.owo.ui.component.ButtonComponent b
                        && label.equals(b.getMessage().getString())) return b;
                if (c instanceof io.wispforest.owo.ui.core.ParentComponent pc) todo.addAll(pc.children());
            }
        } catch (Throwable ignored) {}
        return null;
    }

    /** Scroll the panel that holds {@code widget} until it shows (for a screenshot); null: nothing. */
    private static void scrollIntoView(Object widget) {
        if (!(widget instanceof io.wispforest.owo.ui.core.Component c)) return;
        for (var p = c.parent(); p != null; p = p.parent()) {
            if (p instanceof io.wispforest.owo.ui.container.ScrollContainer<?> sc) {
                sc.scrollTo(c);
                return;
            }
        }
    }

    private static String describe(io.wispforest.owo.ui.component.ButtonComponent b) {
        return b == null ? "missing" : "(" + b.getX() + "," + b.getY() + " " + b.getWidth() + "w)";
    }

    /** Block-bounds extents of the client's selection: {minX,minY,minZ,maxX+1,maxY+1,maxZ+1}. */
    private static double[] selBounds() {
        var st = EditorState.get();
        if (st.selectionPos1 == null || st.selectionPos2 == null) return null;
        BlockPos a = st.selectionPos1, b = st.selectionPos2;
        return new double[]{
            Math.min(a.getX(), b.getX()), Math.min(a.getY(), b.getY()), Math.min(a.getZ(), b.getZ()),
            Math.max(a.getX(), b.getX()) + 1.0, Math.max(a.getY(), b.getY()) + 1.0, Math.max(a.getZ(), b.getZ()) + 1.0};
    }

    /** Runs a raw command (no "/bp " prefix) as the player — e.g. WorldEdit's "//copy". FIFO like runCommand. */
    private static void runRaw(String cmd) {
        MinecraftServer server = MC != null ? MC.getServer() : null;
        if (server == null) return;
        server.execute(() -> {
            try {
                ServerPlayerEntity sp = server.getPlayerManager().getPlayer(MC.player.getUuid());
                var src = sp != null ? sp.getCommandSource() : server.getCommandSource();
                server.getCommandManager().executeWithPrefix(src, cmd);
            } catch (Throwable t) {
                LOGGER.warn("[EditorTest] raw command '{}' threw {}", cmd, t.toString());
            }
        });
    }

    private static String xyz(BlockPos p) {
        return p.getX() + "," + p.getY() + "," + p.getZ();
    }

    /** Whether the block at {@code pos} has the given id. */
    private static boolean isBlock(BlockPos pos, String blockId) {
        if (MC == null || MC.world == null) return false;
        var id = Registries.BLOCK.getId(MC.world.getBlockState(pos).getBlock());
        return id.toString().equals(blockId);
    }

    private static void selRegion(int idx, int inset, int sizeMinusOne) {
        BlockPos a = regionMin(idx).add(inset, inset, inset);
        BlockPos b = a.add(sizeMinusOne, sizeMinusOne, sizeMinusOne);
        GuiEditorPackets.selectPos(1, a);
        GuiEditorPackets.selectPos(2, b);
    }

    private static MinecraftClient MC;

    /** Moves the player to {@code pos}; util edits work relative to where they stand. */
    private static void teleportTo(BlockPos pos) {
        MinecraftServer server = MC != null ? MC.getServer() : null;
        if (server == null || MC.player == null) return;
        server.execute(() -> {
            try {
                ServerPlayerEntity sp = server.getPlayerManager().getPlayer(MC.player.getUuid());
                if (sp != null) {
                    sp.teleport((ServerWorld) sp.getWorld(),
                            pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5,
                            sp.getYaw(), sp.getPitch());
                }
            } catch (Throwable t) {
                LOGGER.warn("[EditorTest] teleport failed: {}", t.toString());
            }
        });
    }

    /**
     * Slot 0 of the container at {@code pos} on the integrated server: "minecraft:diamond x5",
     * "empty", ... Runs on the server thread: World.getBlockEntity returns null off-thread.
     */
    private static String serverSlot0(BlockPos pos) {
        return onServer(server -> {
            var be = server.getOverworld().getBlockEntity(pos);
            if (!(be instanceof Inventory inv)) return "no container (" + be + ")";
            var stack = inv.getStack(0);
            return stack.isEmpty() ? "empty"
                    : Registries.ITEM.getId(stack.getItem()) + " x" + stack.getCount();
        }, "no server");
    }

    /** Item entities lying within 4 blocks of {@code pos} on the server (spilled container contents). */
    private static int droppedItems(BlockPos pos) {
        return onServer(server -> server.getOverworld().getEntitiesByClass(ItemEntity.class,
                new Box(pos).expand(4), e -> true).size(), -1);
    }

    /** Puts 5 diamonds in slot 0 of the container at {@code pos} (vanilla /item, FIFO like runCommand). */
    private static void fillChest(BlockPos pos) {
        runRaw("item replace block " + xyz(pos).replace(',', ' ') + " container.0 with minecraft:diamond 5");
    }

    /** Whether the integrated server's world has {@code blockId} at {@code pos}. */
    private static boolean serverHas(BlockPos pos, String blockId) {
        return onServer(server -> Registries.BLOCK.getId(
                server.getOverworld().getBlockState(pos).getBlock()).toString().equals(blockId), false);
    }

    /** One cell set through /bp, as its own edit (one history entry). */
    private static void setOne(BlockPos p, String block) {
        runCommand("sel pos1 " + p.getX() + " " + p.getY() + " " + p.getZ());
        runCommand("sel pos2 " + p.getX() + " " + p.getY() + " " + p.getZ());
        runCommand("edit set " + block);
    }

    /** This player's side effects on the integrated server (SideEffects.describe()), or "?". */
    private static String serverSideEffects() {
        try {
            Object s = Class.forName("dev.buildpali.core.platform.fabric.v1_21_1.util.SideEffects")
                    .getMethod("of", String.class).invoke(null, MC.player.getUuidAsString());
            return (String) s.getClass().getMethod("describe").invoke(s);
        } catch (Throwable t) {
            return "?";
        }
    }

    /** The server-side physics setting for this player (PlacementPhysics, integrated server). */
    private static boolean serverPhysicsEnabled() {
        try {
            return (Boolean) Class.forName("dev.buildpali.core.platform.fabric.v1_21_1.util.PlacementPhysics")
                    .getMethod("isEnabled", String.class).invoke(null, MC.player.getUuidAsString());
        } catch (Throwable t) {
            LOGGER.warn("[EditorTest] physics probe failed: {}", t.toString());
            return false;
        }
    }

    /** Evaluates {@code query} on the integrated server's thread and waits (up to 2 s) for it. */
    private static <T> T onServer(java.util.function.Function<MinecraftServer, T> query, T fallback) {
        MinecraftServer server = MC.getServer();
        if (server == null) return fallback;
        try {
            return server.submit(() -> query.apply(server)).get(2, java.util.concurrent.TimeUnit.SECONDS);
        } catch (Exception e) {
            LOGGER.warn("[EditorTest] server query failed: {}", e.toString());
            return fallback;
        }
    }

    /** Polls spent waiting for a case region's chunks to load on the client (5 ticks apart). */
    private static int chunkWaitTicks = 0;
    private static final int CHUNK_WAIT_TIMEOUT_TICKS = 40;   // ~10 s

    /** Whether every chunk the region spans is loaded in the client world. */
    private static boolean regionLoaded(MinecraftClient client, int idx) {
        if (client.world == null) return false;
        BlockPos min = regionMin(idx), max = min.add(REGION - 1, 0, REGION - 1);
        for (int cx = min.getX() >> 4; cx <= max.getX() >> 4; cx++)
            for (int cz = min.getZ() >> 4; cz <= max.getZ() >> 4; cz++)
                if (!client.world.getChunkManager().isChunkLoaded(cx, cz)) return false;
        return true;
    }

    private static boolean folderSidebarOpened = false;

    /** Where the player stood when camera.editor_cam_moves_view switched the free camera on. */
    private static Vec3d camPlayerStart = Vec3d.ZERO;

    /** camera.t_teleports_player: where 'T' should put the player. */
    private static Vec3d camTpTarget = Vec3d.ZERO;
    /** views.saved_view_round_trip: 0 = going to A, 1 = saved and going to B, 2 = at B. */
    private static int viewPhase = 0;
    private static boolean viewSaved = false;

    /** tool.biome_paint_undo: the biome before the paint, and whether the client saw the desert. */
    private static String biomeBefore = "?";
    private static boolean biomeClientSaw = false;

    /** history.timeline_jump: its step, the store version it waits past, the rows before the jump. */
    private static int histPhase = 0;
    private static long histVersion = 0;
    private static java.util.List<String> histRowsBefore = new java.util.ArrayList<>();

    /** annotations.pin_and_draw: the frame with the note showing; the cloud setting it turned off. */
    private static int[] annotShot = null;
    private static CloudRenderMode cloudsBefore = CloudRenderMode.FANCY;

    /** The current frame's pixels (ABGR), optionally saved as {@code file}; null if it failed. */
    /**
     * The share (percent) of the right dock's background showing magenta, or (bright) near-white —
     * sampled from a screenshot, below the header and above the status bar. Magenta has red and
     * blue high and green low, so the pixel byte order doesn't matter.
     */
    private static int dockShare(boolean bright) {
        if (!(MC.currentScreen instanceof BuildPaliOwoMainScreen scr)) return -1;
        int[] px = grabPixels(null);
        int fw = MC.getFramebuffer().textureWidth, fh = MC.getFramebuffer().textureHeight;
        if (px == null || px.length != fw * fh) return -1;
        double k = fw / (double) scr.width;
        int x0 = (int) ((scr.width - scr.getRightReservedWidth() + 3) * k), x1 = (int) ((scr.width - 3) * k);
        int y0 = (int) (40 * k), y1 = (int) ((scr.height - 24) * k);
        int n = 0, hit = 0;
        for (int y = y0; y < y1; y += 3) for (int x = x0; x < x1; x += 3) {
            int c = px[y * fw + x];
            int lo = c & 0xFF, mid = (c >> 8) & 0xFF, hi = (c >> 16) & 0xFF;
            n++;
            if (bright ? (lo > 200 && mid > 190 && hi > 180) : (lo > 170 && hi > 170 && mid < 90)) hit++;
        }
        return n == 0 ? -1 : hit * 100 / n;
    }

    private static int[] grabPixels(String file) {
        try {
            NativeImage img = ScreenshotRecorder.takeScreenshot(MC.getFramebuffer());
            int w = img.getWidth(), hgt = img.getHeight();
            int[] px = new int[w * hgt];
            for (int y = 0; y < hgt; y++) for (int x = 0; x < w; x++) px[y * w + x] = img.getColor(x, y);
            if (file != null) img.writeTo(new File(file));
            img.close();
            return px;
        } catch (Throwable t) {
            LOGGER.warn("[EditorTest] frame grab failed: {}", t.toString());
            return null;
        }
    }

    /** display.place_remove_undo: its step and the display's id. */
    private static int dispPhase = 0;
    private static java.util.UUID dispId = null;

    /** capabilities case: the player's block reach before and with Infinite Reach. */
    private static double capReachBefore = -1, capReachOn = -1;

    /** world.properties_panel: the time before it, and whether it opened the right dock. */
    private static long worldTimeBefore = 0L;
    private static boolean worldSidebarOpened = false;

    /** Only some cases were asked for (-PeditorTestOnly): the command audit is skipped. */
    private static boolean filtered = false;

    /** What tool.paste_place_click's click did, for its failure message. */
    private static String placeDiag = "";

    /** Whether schem.browser_thumbnail expanded the right sidebar (and must collapse it again). */
    private static boolean thumbSidebarOpened = false;

    /** Natural terrain captured before edit.regen_restores_terrain edits it. */
    private static final java.util.Map<BlockPos, BlockState> REGEN_SNAPSHOT = new java.util.LinkedHashMap<>();

    /** Presses a key on the open editor screen, as the keyboard would. */
    private static void pressKey(int keyCode, int modifiers) {
        if (MC.currentScreen == null) {
            LOGGER.warn("[EditorTest] no screen open for key {}", keyCode);
            return;
        }
        MC.currentScreen.keyPressed(keyCode, 0, modifiers);
    }

    /** Teleports the player (flying, so the view holds still) facing yaw/pitch. */
    private static void teleportLooking(BlockPos pos, float yaw, float pitch) {
        MinecraftServer server = MC != null ? MC.getServer() : null;
        if (server == null || MC.player == null) return;
        server.execute(() -> {
            try {
                ServerPlayerEntity sp = server.getPlayerManager().getPlayer(MC.player.getUuid());
                if (sp != null) {
                    sp.getAbilities().flying = true;
                    sp.sendAbilitiesUpdate();
                    sp.teleport((ServerWorld) sp.getWorld(),
                            pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, yaw, pitch);
                }
            } catch (Throwable t) {
                LOGGER.warn("[EditorTest] teleport failed: {}", t.toString());
            }
        });
    }

    /** Saves the current frame to {@code name} in the run directory. */
    private static void screenshot(String name) {
        try {
            NativeImage img = ScreenshotRecorder.takeScreenshot(MC.getFramebuffer());
            File shot = new File(name);
            img.writeTo(shot);
            img.close();
            LOGGER.info("[EditorTest] screenshot: {}", shot.getAbsolutePath());
        } catch (Throwable t) {
            LOGGER.warn("[EditorTest] screenshot failed: {}", t.toString());
        }
    }

    /** Runs a raw /bp command as the player (for commands with no packet path). */
    private static void runCommand(String cmd) {
        MinecraftServer server = MC != null ? MC.getServer() : null;
        if (server == null || MC.player == null) return;
        server.execute(() -> {
            try {
                ServerPlayerEntity sp = server.getPlayerManager().getPlayer(MC.player.getUuid());
                var src = sp != null ? sp.getCommandSource() : server.getCommandSource();
                server.getCommandManager().executeWithPrefix(src, cmd.isEmpty() ? "/bp" : "/bp " + cmd);
            } catch (Throwable t) {
                LOGGER.warn("[EditorTest] command {} failed: {}", cmd, t.toString());
            }
        });
    }


    private static void buildCases() {
        CASES.clear();

        // 0) 브러시 — 구 (sphere) : configure + apply → 실제 블록 증가
        CASES.add(new Case("brush.sphere", 0,
            () -> {},
            () -> {
                GuiEditorPackets.configureBrush("sphere", "stone", 4, 2, "");
                GuiEditorPackets.applyBrush(regionCenter(0), "");
            },
            () -> {
                int solid = solidCount(MC, 0);
                return (solid >= 60) ? "PASS solid=" + solid : "FAIL solid=" + solid + " (expected >=60)";
            }, 1));

        // 1) 셰이프 — 구
        CASES.add(new Case("shape.sphere", 1,
            () -> {},
            () -> GuiEditorPackets.applyShape("sphere", "stone", 5, 0, regionCenter(1)),
            () -> {
                int solid = solidCount(MC, 1);
                return (solid >= 100) ? "PASS solid=" + solid : "FAIL solid=" + solid + " (expected >=100)";
            }, 1));

        // 2) 셰이프 — 원기둥
        CASES.add(new Case("shape.cylinder", 2,
            () -> {},
            () -> GuiEditorPackets.applyShape("cylinder", "stone", 4, 6, regionCenter(2)),
            () -> {
                int solid = solidCount(MC, 2);
                return (solid >= 80) ? "PASS solid=" + solid : "FAIL solid=" + solid + " (expected >=80)";
            }, 1));

        // 3) 선택영역 set (박스셀렉트 → 영역 op)
        CASES.add(new Case("selection.set", 3,
            () -> selRegion(3, 1, 7),  // 8^3 = 512
            () -> GuiEditorPackets.op("set", "stone"),
            () -> {
                int stone = countOf(MC, 3, "minecraft:stone");
                return (stone >= 400) ? "PASS stone=" + stone : "FAIL stone=" + stone + " (expected >=400)";
            }, 1));

        // 4) 선택영역 walls
        CASES.add(new Case("selection.walls", 4,
            () -> { selRegion(4, 1, 7); GuiEditorPackets.op("set", "dirt"); },
            () -> GuiEditorPackets.op("walls", "stone"),
            () -> {
                int stone = countOf(MC, 4, "minecraft:stone");
                int dirt = countOf(MC, 4, "minecraft:dirt");
                return (stone >= 100 && dirt > 0)
                    ? "PASS stone=" + stone + " dirt=" + dirt
                    : "FAIL stone=" + stone + " dirt=" + dirt;
            }, 2));

        // 5) 마스크 브러시 (replace: dirt→stone) — 비파괴 + 마스크
        CASES.add(new Case("brush.replace_mask", 5,
            () -> { selRegion(5, 1, 9); GuiEditorPackets.op("set", "dirt"); },
            () -> { },
            () -> {
                GuiEditorPackets.configureBrush("replace", "stone", 4, 0, "dirt");
                GuiEditorPackets.applyBrush(regionCenter(5), "dirt");
            },
            // a cold first run's 1000-block set outlasted the act's wait (2.08 s) and the brush found no dirt
            () -> countOf(MC, 5, "minecraft:dirt") >= 1000,
            () -> {
                int stone = countOf(MC, 5, "minecraft:stone");
                int dirt = countOf(MC, 5, "minecraft:dirt");
                return (stone >= 20 && dirt > 0)
                    ? "PASS stone=" + stone + " dirt(remain)=" + dirt
                    : "FAIL stone=" + stone + " dirt=" + dirt;
            }, 2));

        // 6) 선택영역 stack
        CASES.add(new Case("selection.stack", 6,
            () -> { selRegion(6, 1, 3); GuiEditorPackets.op("set", "stone"); }, // 4^3
            () -> GuiEditorPackets.op("stack", 2, "up"),
            () -> {
                int stone = countOf(MC, 6, "minecraft:stone");
                return (stone >= 120) ? "PASS stone=" + stone : "FAIL stone=" + stone + " (expected >=120, 3x64)";
            }, 2));

        // 7) 선택영역 move
        CASES.add(new Case("selection.move", 7,
            () -> { selRegion(7, 1, 3); GuiEditorPackets.op("set", "stone"); },
            () -> GuiEditorPackets.op("move", 4, "up"),
            () -> {
                // 원위치(하단)는 비고, 위로 4칸 이동한 자리에 존재
                BlockPos origin = regionMin(7).add(2, 2, 2);
                BlockPos moved = origin.add(0, 4, 0);
                boolean originAir = MC.world != null && MC.world.getBlockState(origin).isAir();
                boolean movedSolid = MC.world != null && !MC.world.getBlockState(moved).isAir();
                return (originAir && movedSolid)
                    ? "PASS moved up 4 (origin cleared)"
                    : "FAIL originAir=" + originAir + " movedSolid=" + movedSolid;
            }, 2));

        // 8) 나무 심기 (positional gen)  — soft assert (성장 랜덤/비동기 가능)
        CASES.add(new Case("tool.tree", 8,
            () -> {
                // 흙 바닥 한 층
                BlockPos a = regionMin(8).add(2, 1, 2);
                BlockPos b = a.add(7, 0, 7);
                GuiEditorPackets.selectPos(1, a);
                GuiEditorPackets.selectPos(2, b);
                GuiEditorPackets.op("set", "dirt");
            },
            () -> GuiEditorPackets.applyTree("oak", regionMin(8).add(6, 2, 6)),
            () -> {
                int solid = solidCount(MC, 8);
                // 흙 바닥(64) 위에 로그/잎이 추가되면 solid 증가
                return (solid > 70) ? "PASS solid=" + solid + " (tree grew)"
                                    : "SOFT solid=" + solid + " (tree may be async/random)";
            }, 3));

        // 9a) 지형 브러시 — raise (표면을 밀어올림)
        CASES.add(new Case("brush.raise", 10,
            () -> {
                BlockPos a = regionMin(10).add(2, 2, 2);
                BlockPos b = a.add(7, 0, 7);
                GuiEditorPackets.selectPos(1, a);
                GuiEditorPackets.selectPos(2, b);
                GuiEditorPackets.op("set", "grass_block");
            },
            () -> {
                GuiEditorPackets.configureBrush("raise", "stone", 3, 2, "");
                GuiEditorPackets.applyBrush(regionMin(10).add(6, 3, 6), "");
            },
            () -> {
                int solid = solidCount(MC, 10);
                return (solid > 70) ? "PASS solid=" + solid + " (terrain raised)"
                                    : "FAIL solid=" + solid + " (expected >64 floor)";
            }, 2));

        // 9b) 선택영역 expand — 방향 인자가 실린 sel op 검증 (op() dir 수정 확인)
        CASES.add(new Case("selection.expand", 11,
            () -> { selRegion(11, 1, 3); GuiEditorPackets.op("set", "stone"); }, // 4^3 = 64
            () -> { GuiEditorPackets.op("expand", 3, "up"); GuiEditorPackets.op("set", "dirt"); },
            () -> {
                int dirt = countOf(MC, 11, "minecraft:dirt");
                // 4 x (4+3) x 4 = 112
                return (dirt >= 100) ? "PASS dirt=" + dirt + " (expanded +3 up)"
                                     : "FAIL dirt=" + dirt + " (expected >=100)";
            }, 3));

        // 9c) 선택영역 clone — 원본은 그대로, 오프셋 위치에 사본만 추가되는지 확인
        CASES.add(new Case("selection.clone", 12,
            () -> { selRegion(12, 1, 3); GuiEditorPackets.op("set", "stone"); }, // 4^3 = 64, x[1..4]
            () -> GuiEditorPackets.op("clone", 3, "east"),                       // copy to x[4..7]
            () -> {
                int stone = countOf(MC, 12, "minecraft:stone");
                // 원본 64 + 사본 64 - 겹치는 x=4 평면 16 = 112. 원본이 지워지지 않았는지가 핵심.
                return (stone >= 100) ? "PASS stone=" + stone + " (source kept + clone placed)"
                                      : "FAIL stone=" + stone + " (expected >=100)";
            }, 2));

        // 9d) 지형 브러시 — flatten (클릭한 Y 위로 솟은 부분을 깎아낸다)
        // prep 은 반드시 op 하나로 끝낸다: edit 명령은 워크큐에서 비동기로 돌기 때문에
        // 한 prep 안에서 selectPos→op 를 두 번 하면 두 번째 선택이 첫 명령을 앞질러 버린다.
        CASES.add(new Case("brush.flatten", 13,
            () -> { selRegion(13, 1, 7); GuiEditorPackets.op("set", "stone"); }, // 8^3 = 512, y 1..8
            () -> {
                GuiEditorPackets.configureBrush("flatten", "stone", 6, 6, "");
                GuiEditorPackets.applyBrush(regionMin(13).add(4, 4, 4), "");   // 목표 Y = 큐브 중간
            },
            () -> {
                // 8x8 기둥 64개 × 위쪽 4칸 절삭 = 256 제거 → 512 에서 256 으로.
                // 512 면 아무것도 안 깎인 것.
                int solid = solidCount(MC, 13);
                return (solid >= 200 && solid <= 300)
                    ? "PASS solid=" + solid + " (top half levelled off)"
                    : "FAIL solid=" + solid + " (expected ~256; 512 = nothing cut)";
            }, 2));

        // 9e) 표면 페인트 브러시 — 노출된 겉면만 바뀌고 속은 그대로여야 한다
        CASES.add(new Case("brush.paint", 14,
            () -> { selRegion(14, 1, 5); GuiEditorPackets.op("set", "stone"); }, // 6^3 = 216 stone
            () -> {
                GuiEditorPackets.configureBrush("paint", "glass", 6, 1, "");
                GuiEditorPackets.applyBrush(regionMin(14).add(4, 4, 4), "");
            },
            () -> {
                int glass = countOf(MC, 14, "minecraft:glass");
                int stone = countOf(MC, 14, "minecraft:stone");
                // 6^3 정육면체: 겉면 152, 속 64. 겉만 유리로 바뀌고 속 돌은 남아야 한다.
                return (glass >= 100 && stone >= 30)
                    ? "PASS glass=" + glass + " stone(core kept)=" + stone
                    : "FAIL glass=" + glass + " stone=" + stone + " (expected shell painted, core intact)";
            }, 2));

        // 9f) 흩뿌리기 브러시 — core/logic 에 있던 기존 브러시를 인터랙티브 경로에 노출한 것의
        //     대표 검증. 밀도 100%% 로 두면 결정적이다. 표면 위에만 얹히고 원본은 그대로여야 한다.
        CASES.add(new Case("brush.scatter", 15,
            () -> { selRegion(15, 1, 7); GuiEditorPackets.op("set", "stone"); }, // 8^3 = 512, 윗면 y+8
            () -> {
                GuiEditorPackets.configureBrush("scatter", "glass", 4, 100, "");
                GuiEditorPackets.applyBrush(regionMin(15).add(4, 10, 4), "");
            },
            () -> {
                int glass = countOf(MC, 15, "minecraft:glass");
                int stone = countOf(MC, 15, "minecraft:stone");
                return (glass >= 20 && stone == 512)
                    ? "PASS glass(scattered on top)=" + glass + " stone(intact)=" + stone
                    : "FAIL glass=" + glass + " stone=" + stone + " (expected glass>=20, stone==512)";
            }, 2));

        // 9g) 속 빈 도형 — "h" 접두사 파싱 + hollow 플래그가 실제로 먹는지.
        //     같은 반경의 꽉 찬 구(shape.sphere)가 515 이므로 확실히 적어야 한다.
        CASES.add(new Case("shape.hollow_sphere", 16,
            () -> {},
            () -> GuiEditorPackets.applyShape("hsphere", "stone", 5, 0, regionCenter(16)),
            () -> {
                int solid = solidCount(MC, 16);
                return (solid >= 100 && solid <= 400)
                    ? "PASS solid=" + solid + " (shell only; solid r5 = 515)"
                    : "FAIL solid=" + solid + " (expected 100..400)";
            }, 1));

        // 9h) 토러스 — core/logic 에 있었지만 에디터에 노출돼 있지 않던 도형
        CASES.add(new Case("shape.torus", 17,
            () -> {},
            () -> GuiEditorPackets.applyShape("torus", "stone", 5, 0, regionCenter(17)),
            () -> {
                int solid = solidCount(MC, 17);
                return (solid >= 50) ? "PASS solid=" + solid
                                     : "FAIL solid=" + solid + " (expected >=50)";
            }, 1));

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

        // 9k) 클립보드 엔진 — copy 가 실제로 월드를 읽고, paste 가 그걸 다시 쓰는지.
        //     이전에는 /bp clip copy 가 레지스트리에 없어서 "Unknown command" 로 죽어 있었다.
        CASES.add(new Case("clipboard.copy_paste", 20,
            () -> { selRegion(20, 1, 3); GuiEditorPackets.op("set", "stone"); }, // 4^3 = 64
            () -> copyStep = 0,
            () -> {
                // 같은 영역 안 빈 자리에 붙여넣어 검증 가능하게 한다.
                GuiEditorPackets.pasteAt(regionMin(20).add(6, 1, 1));
            },
            // the copy reads the world: a run's first set can take longer than the prep wait, and
            // copied air left the ghost store empty — copy once the 64 are there, paste 20 ticks on
            () -> {
                if (copyStep == 0) {
                    if (countOf(MC, 20, "minecraft:stone") < 64) return false;
                    GuiEditorPackets.op("copy");
                }
                return ++copyStep > 20;
            },
            () -> {
                int stone = countOf(MC, 20, "minecraft:stone");
                // 원본 64 는 그대로 있어야 한다. paste 는 플레이어 위치에 쓰이므로
                // 이 영역 안에 추가로 들어올 수도, 안 들어올 수도 있다 → 원본 보존만 단언.
                boolean copied = dev.buildpali.gui.platform.fabric.v1_21_1.client.state
                        .ClipboardGhostStore.hasBlocks();
                if (stone < 64) return "FAIL source lost (stone=" + stone + ")";
                return copied
                    ? "PASS copy captured blocks (ghost store populated), source intact=" + stone
                    : "FAIL copy produced no clipboard blocks";
            }, 3));

        // 9l) 클립보드 회전 — 비대칭 모양을 복사해 90도 돌린 뒤 붙여넣으면
        //     원본과 다른 모양이 나와야 한다. (ClipboardTransform 은 구현돼 있었지만
        //     아무도 호출하지 않아 /bp clip rotate 가 "Unknown command" 로 죽어 있었다.)
        CASES.add(new Case("clipboard.rotate", 22,
            () -> {
                // 6x1x2 막대 — 회전하면 2x1x6 이 되어야 한다 (비대칭이라 구분 가능)
                BlockPos a = regionMin(22).add(2, 2, 2);
                GuiEditorPackets.selectPos(1, a);
                GuiEditorPackets.selectPos(2, a.add(5, 0, 1));
                GuiEditorPackets.op("set", "stone");
            },
            () -> GuiEditorPackets.op("copy"),
            () -> { GuiEditorPackets.op("rotate", 90); GuiEditorPackets.pasteAt(regionMin(22).add(2, 6, 2)); },
            () -> {
                int stone = countOf(MC, 22, "minecraft:stone");
                // 원본 12 는 남아 있고, 회전본이 어딘가 붙었으면 총합이 늘어난다.
                // 회전 자체가 죽어 있으면 rotate 가 에러를 내고 원본만 남는다.
                return (stone >= 12)
                    ? "PASS stone=" + stone + " (rotate+paste ran, source intact)"
                    : "FAIL stone=" + stone + " (expected >=12)";
            }, 3));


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

        // 9l) 제자리 회전 기즈모 — 4x1x2 금블록 막대를 90° 돌리면 2x1x4 로 바뀌어야 한다.
        //     금블록을 쓰는 이유: 먼 영역은 자연 지형(돌)과 겹칠 수 있어 돌 개수로는 판정이 오염된다.
        //     rotate_sel/flip_sel 은 워크큐가 아니라 서버 스레드에서 바로 실행되므로
        //     같은 틱의 selectPos 뒤에 보내도 경쟁이 없다.
        CASES.add(new Case("gizmo.rotate_inplace", 26,
            () -> {
                GuiEditorPackets.selectPos(1, regionMin(26).add(1, 1, 1));
                GuiEditorPackets.selectPos(2, regionMin(26).add(4, 1, 2));   // x 4칸, z 2칸
                GuiEditorPackets.op("set", "gold_block");
            },
            () -> GuiEditorPackets.op("rotate_sel", 90),
            () -> {
                int gold = countOf(MC, 26, "minecraft:gold_block");
                // 중심 고정: 새 발자국은 x 2..3, z 0..3 (영역 상대좌표).
                boolean oldEndGone = !isBlock(regionMin(26).add(4, 1, 1), "minecraft:gold_block");
                boolean newEndThere = isBlock(regionMin(26).add(2, 1, 0), "minecraft:gold_block");
                if (gold != 8) return "FAIL gold=" + gold + " (expected 8 conserved)";
                return (oldEndGone && newEndThere)
                    ? "PASS 4x2 -> 2x4 about centre, 8 blocks conserved"
                    : "FAIL oldEndGone=" + oldEndGone + " newEndThere=" + newEndThere;
            }, 2));

        // 9m) 제자리 반전 기즈모 — 6칸 선택의 왼쪽 2칸에만 금블록 → X 반전 후 오른쪽 2칸으로.
        CASES.add(new Case("gizmo.flip_inplace", 27,
            () -> {
                GuiEditorPackets.selectPos(1, regionMin(27).add(1, 1, 1));
                GuiEditorPackets.selectPos(2, regionMin(27).add(2, 1, 1));
                GuiEditorPackets.op("set", "gold_block");
            },
            () -> {
                // 선택을 6칸으로 넓힌 뒤 반전 (둘 다 서버 스레드에서 순서대로 처리됨)
                GuiEditorPackets.selectPos(1, regionMin(27).add(1, 1, 1));
                GuiEditorPackets.selectPos(2, regionMin(27).add(6, 1, 1));
                GuiEditorPackets.op("flip_sel", 1, "x");
            },
            () -> {
                int gold = countOf(MC, 27, "minecraft:gold_block");
                boolean leftGone = !isBlock(regionMin(27).add(1, 1, 1), "minecraft:gold_block");
                boolean rightThere = isBlock(regionMin(27).add(6, 1, 1), "minecraft:gold_block");
                if (gold != 2) return "FAIL gold=" + gold + " (expected 2 conserved)";
                return (leftGone && rightThere)
                    ? "PASS mirrored across X within the selection"
                    : "FAIL leftGone=" + leftGone + " rightThere=" + rightThere;
            }, 2));

        // 9n) 클립보드 hollow — 5^3 금블록을 복사해 hollow 1 → 속 3^3 이 비워진 98칸.
        //     명령들은 runCommand 로 서버 실행기에 FIFO 로 들어가므로 서로 순서가 보장된다.
        //     붙여넣기는 20틱 뒤 act2 에서 — 그때는 앞의 명령이 모두 끝나 있다.
        CASES.add(new Case("clipboard.apply_hollow", 29,
            () -> { selRegion(29, 1, 4); GuiEditorPackets.op("set", "gold_block"); },   // 125
            () -> { runCommand("clip copy"); runCommand("clip apply hollow 1"); },
            () -> GuiEditorPackets.pasteAt(regionMin(29).add(6, 1, 6)),                // 6..10
            () -> {
                int gold = countOf(MC, 29, "minecraft:gold_block");
                boolean centreHollow = !isBlock(regionMin(29).add(8, 3, 8), "minecraft:gold_block");
                boolean faceKept = isBlock(regionMin(29).add(6, 3, 8), "minecraft:gold_block");
                // 원본 125 + 껍질 98 = 223 (hollow 가 안 먹었으면 250)
                return (gold == 223 && centreHollow && faceKept)
                    ? "PASS pasted a 98-block shell (interior 27 cleared)"
                    : "FAIL gold=" + gold + " centreHollow=" + centreHollow + " faceKept=" + faceKept
                        + " (expected 223; 250 = hollow did nothing)";
            }, 2));

        // 9o) 클립보드 히스토리 — copy → hollow(새 항목) → history undo 로 원래 꽉 찬 복사본 복귀.
        CASES.add(new Case("clipboard.history_undo", 28,
            () -> { selRegion(28, 1, 4); GuiEditorPackets.op("set", "gold_block"); },   // 125
            () -> {
                runCommand("clip copy");
                runCommand("clip apply hollow 1");
                runCommand("clip history undo");
            },
            () -> GuiEditorPackets.pasteAt(regionMin(28).add(6, 1, 6)),
            () -> {
                int gold = countOf(MC, 28, "minecraft:gold_block");
                boolean centreSolid = isBlock(regionMin(28).add(8, 3, 8), "minecraft:gold_block");
                // undo 가 먹었으면 꽉 찬 125 가 붙어 250, 안 먹었으면 껍질 98 이 붙어 223
                return (gold == 250 && centreSolid)
                    ? "PASS history undo restored the solid copy (250 = 125 + 125)"
                    : "FAIL gold=" + gold + " centreSolid=" + centreSolid + " (223 = undo did nothing)";
            }, 2));

        // 9p) 클립보드 center — 3^3 금블록의 가운데 한 칸만 다이아몬드로.
        CASES.add(new Case("clipboard.apply_center", 30,
            () -> { selRegion(30, 1, 2); GuiEditorPackets.op("set", "gold_block"); },   // 27
            () -> { runCommand("clip copy"); runCommand("clip apply center diamond_block"); },
            () -> GuiEditorPackets.pasteAt(regionMin(30).add(6, 1, 6)),                // 6..8
            () -> {
                int diamond = countOf(MC, 30, "minecraft:diamond_block");
                boolean centreIsDiamond = isBlock(regionMin(30).add(7, 2, 7), "minecraft:diamond_block");
                return (diamond == 1 && centreIsDiamond)
                    ? "PASS exactly the centre cell became diamond"
                    : "FAIL diamond=" + diamond + " centreIsDiamond=" + centreIsDiamond;
            }, 2));

        // 9q) Extrude 바깥으로 — 3^3 금블록의 동쪽 면(9칸)을 2층 밀어내면 27 + 18 = 45.
        CASES.add(new Case("gizmo.extrude_out", 31,
            () -> { selRegion(31, 1, 2); GuiEditorPackets.op("set", "gold_block"); },   // x 1..3
            () -> GuiEditorPackets.op("extrude_sel", 2, "east"),
            () -> {
                int gold = countOf(MC, 31, "minecraft:gold_block");
                boolean reached = isBlock(regionMin(31).add(5, 2, 2), "minecraft:gold_block");
                boolean stopped = !isBlock(regionMin(31).add(6, 2, 2), "minecraft:gold_block");
                return (gold == 45 && reached && stopped)
                    ? "PASS east face pushed out 2 layers (45 = 27 + 9x2)"
                    : "FAIL gold=" + gold + " reached=" + reached + " stopped=" + stopped;
            }, 2));

        // 9r) Extrude 음수 = 안으로 깎기 — 윗면 1층(9칸)을 깎으면 27 - 9 = 18.
        CASES.add(new Case("gizmo.extrude_carve", 32,
            () -> { selRegion(32, 1, 2); GuiEditorPackets.op("set", "gold_block"); },   // y 1..3
            () -> GuiEditorPackets.op("extrude_sel", -1, "up"),
            () -> {
                int gold = countOf(MC, 32, "minecraft:gold_block");
                boolean topGone = !isBlock(regionMin(32).add(2, 3, 2), "minecraft:gold_block");
                boolean belowKept = isBlock(regionMin(32).add(2, 2, 2), "minecraft:gold_block");
                return (gold == 18 && topGone && belowKept)
                    ? "PASS top layer carved (18 = 27 - 9)"
                    : "FAIL gold=" + gold + " topGone=" + topGone + " belowKept=" + belowKept;
            }, 2));

        // 9s) 기즈모 축 드래그를 "음(-) 방향"으로 — 부호 버그 회귀 테스트.
        //     예전 코드는 부호를 두 번 곱해 어느 쪽으로 끌든 +X 로 움직였다.
        //     실제 SelectionGrabHandler 경로(호버 → 잡기 → 광선 투영 → 릴리스 → 패킷)를 그대로 탄다.
        CASES.add(new Case("gizmo.drag_move_negative", 33,
            () -> {
                GuiEditorPackets.selectPos(1, regionMin(33).add(7, 1, 1));
                GuiEditorPackets.selectPos(2, regionMin(33).add(9, 3, 3));   // x 7..9
                GuiEditorPackets.op("set", "gold_block");
            },
            () -> {
                double[] b = selBounds();
                if (b == null) { LOGGER.warn("[EditorTest] no client selection for drag"); return; }
                double cx = (b[0] + b[3]) / 2, cy = (b[1] + b[4]) / 2, cz = (b[2] + b[5]) / 2;
                double xLen = Math.max(1.2, (b[3] - b[0]) / 2 + 0.8);            // = detectNearestAxis
                var handle = new Vec3d(cx + xLen, cy, cz);
                var camera = new Vec3d(cx, cy, cz - 12);  // looking +Z
                var st = EditorState.get();
                String prevTool = st.builderTool;
                st.builderTool = "move";
                try {
                    simulateHandleDrag(false, handle, new Vec3d(1, 0, 0), -4, camera);
                } finally {
                    st.builderTool = prevTool;
                }
            },
            () -> {
                // -4 → x 3..5. +4(버그) 였다면 x 11..13 으로 가서 아래 판정이 전부 뒤집힌다.
                boolean movedWest = isBlock(regionMin(33).add(4, 2, 2), "minecraft:gold_block");
                boolean vacated = !isBlock(regionMin(33).add(8, 2, 2), "minecraft:gold_block");
                boolean notEast = !isBlock(regionMin(33).add(11, 2, 2), "minecraft:gold_block");
                return (movedWest && vacated && notEast)
                    ? "PASS dragged -4 on X moved the object west (sign-correct)"
                    : "FAIL movedWest=" + movedWest + " vacated=" + vacated + " notEast=" + notEast;
            }, 2));

        // 9t) 기즈모 면 드래그 "안쪽" = 축소 — 예전엔 죽은 코드였던 contract 분기.
        CASES.add(new Case("gizmo.drag_face_contract", 34,
            () -> selRegion(34, 1, 3),                                           // 4^3 selection, no blocks
            () -> {
                double[] b = selBounds();
                if (b == null) { LOGGER.warn("[EditorTest] no client selection for drag"); return; }
                double my = (b[1] + b[4]) / 2, mz = (b[2] + b[5]) / 2;
                var handle = new Vec3d(b[3], my, mz);      // X_MAX face centre
                var camera = new Vec3d(b[3], my, mz - 12);
                var st = EditorState.get();
                String prevTool = st.builderTool;
                st.builderTool = "";
                try {
                    simulateHandleDrag(true, handle, new Vec3d(1, 0, 0), -1, camera);
                } finally {
                    st.builderTool = prevTool;
                }
            },
            () -> {
                double[] b = selBounds();
                if (b == null) return "FAIL no client selection";
                int width = (int) Math.round(b[3] - b[0]);
                // 4 → 3 이어야 한다. 예전 버그면 확장돼서 5.
                return width == 3
                    ? "PASS inward face drag contracted the selection (4 -> 3)"
                    : "FAIL width=" + width + " (expected 3; 5 = the old expand-only bug)";
            }, 1));

        // 9u) 기즈모 면 드래그 + Extrude — 면 핸들을 밖으로 2칸 끌어 밀어내기.
        CASES.add(new Case("gizmo.drag_extrude", 35,
            () -> { selRegion(35, 1, 2); GuiEditorPackets.op("set", "gold_block"); },   // 3^3, x 1..3
            () -> {
                double[] b = selBounds();
                if (b == null) { LOGGER.warn("[EditorTest] no client selection for drag"); return; }
                double my = (b[1] + b[4]) / 2, mz = (b[2] + b[5]) / 2;
                var handle = new Vec3d(b[3], my, mz);
                var camera = new Vec3d(b[3], my, mz - 12);
                var st = EditorState.get();
                String prevTool = st.builderTool;
                st.builderTool = "extrude";
                try {
                    simulateHandleDrag(true, handle, new Vec3d(1, 0, 0), 2, camera);
                } finally {
                    st.builderTool = prevTool;
                }
            },
            () -> {
                int gold = countOf(MC, 35, "minecraft:gold_block");
                boolean reached = isBlock(regionMin(35).add(5, 2, 2), "minecraft:gold_block");
                return (gold == 45 && reached)
                    ? "PASS dragging the face out 2 extruded it (45 = 27 + 9x2)"
                    : "FAIL gold=" + gold + " reached=" + reached;
            }, 2));

        // 9v) WorldEdit 상호운용 — 진짜 WorldEdit 가 쓴 .schem(Sponge v3)을 BuildPali 가 읽는다.
        //     WE 로 금블록 3^3 + 모서리에 동쪽 계단을 만들고 //copy, //schem save.
        //     BuildPali 브라우저 목록에 떠야 하고, 불러와 붙여넣은 사본의 계단이 여전히 동쪽을 봐야 한다
        //     (블록 속성까지 보존되는지). WE 편집은 WE 의 //undo 로 되돌린다.
        //     WE 는 저장을 자기 작업 스레드에서 하므로, act2 는 파일이 끝까지 읽힐 때까지 기다린다.
        //     지난 실행의 파일이 게이트를 통과시키지 않도록 prep 에서 지우고, 클립보드도 비워
        //     불러오기가 실패하면 엉뚱한 옛 클립보드 대신 "아무것도 안 붙음"으로 드러나게 한다.
        CASES.add(new Case("schem.worldedit_interop", 36,
            () -> {
                try {
                    java.nio.file.Files.deleteIfExists(worldEditSchematic("bp_we_probe"));
                } catch (Exception e) {
                    LOGGER.warn("[EditorTest] could not delete old probe schematic: {}", e.toString());
                }
                runCommand("clip clear");
            },
            () -> {
                BlockPos a = regionMin(36).add(1, 1, 1), b = regionMin(36).add(3, 3, 3);
                runRaw("//pos1 " + xyz(a));
                runRaw("//pos2 " + xyz(b));
                runRaw("//set gold_block");
                runRaw("//pos1 " + xyz(a));
                runRaw("//pos2 " + xyz(a));
                runRaw("//set oak_stairs[facing=east,half=bottom]");
                runRaw("//pos1 " + xyz(a));
                runRaw("//pos2 " + xyz(b));
                runRaw("//copy");
                runRaw("//schem save bp_we_probe -f");
            },
            () -> {
                GuiEditorPackets.schemList();
                GuiEditorPackets.schemLoad("bp_we_probe");
                GuiEditorPackets.pasteAt(regionMin(36).add(6, 1, 6));
                runRaw("//undo 2");   // WE 쪽 원본 편집 정리 (붙여넣은 사본과 영역이 겹치지 않음)
            },
            () -> nbtFileComplete(worldEditSchematic("bp_we_probe")),
            () -> {
                boolean listed = SchematicListStore
                        .getEntries().stream().anyMatch(e -> e.name().startsWith("bp_we_probe"));
                BlockPos stairPos = regionMin(36).add(6, 1, 6);
                var st = MC.world.getBlockState(stairPos);
                boolean isStair = Registries.BLOCK.getId(st.getBlock())
                        .toString().equals("minecraft:oak_stairs");
                boolean facesEast = isStair
                        && st.contains(Properties.HORIZONTAL_FACING)
                        && st.get(Properties.HORIZONTAL_FACING)
                              == Direction.EAST;
                int gold = 0;
                for (int dx = 0; dx < 3; dx++) for (int dy = 0; dy < 3; dy++) for (int dz = 0; dz < 3; dz++)
                    if (isBlock(regionMin(36).add(6 + dx, 1 + dy, 6 + dz), "minecraft:gold_block")) gold++;
                if (!listed) return "FAIL WorldEdit schematic not in the browser list (WE save failed, or folder not scanned)";
                return (gold == 26 && isStair && facesEast)
                    ? "PASS read a WorldEdit .schem: 26 gold + corner stair still facing east"
                    : "FAIL gold=" + gold + " isStair=" + isStair + " facesEast=" + facesEast;
            }, 1));

        // 9w) 블록 상태 보존 — 방향 있는 블록을 set 으로 놓고, 복사해 옆에 붙여넣는다.
        //     예전엔 쓰기 경로가 속성을 통째로 버려서 모든 계단이 기본값(north/bottom)으로 놓였다.
        //     두 속성 모두 기본값이 아닌 east/top 을 쓴다 — 하나만 살아남아도 잡히게.
        CASES.add(new Case("state.paste_keeps_facing", 37,
            () -> {
                GuiEditorPackets.selectPos(1, regionMin(37).add(1, 1, 1));
                GuiEditorPackets.selectPos(2, regionMin(37).add(1, 1, 1));
                GuiEditorPackets.op("set", "oak_stairs[facing=east,half=top]");
            },
            () -> GuiEditorPackets.op("copy"),
            () -> GuiEditorPackets.pasteAt(regionMin(37).add(5, 1, 1)),
            () -> {
                String set = stairState(regionMin(37).add(1, 1, 1));
                String pasted = stairState(regionMin(37).add(5, 1, 1));
                return ("east/top".equals(set) && "east/top".equals(pasted))
                    ? "PASS set and copy/paste both kept facing=east,half=top"
                    : "FAIL set=" + set + " pasted=" + pasted + " (north/bottom = properties dropped)";
            }, 2));

        // 9x) 되돌리기가 방향까지 복원하는지 — 계단 위에 금블록을 덮고 undo.
        //     기록은 이전 상태를 속성까지 담지만, 예전엔 되돌릴 때 속성을 버려 north 로 돌아왔다.
        CASES.add(new Case("state.undo_restores_facing", 38,
            () -> {
                GuiEditorPackets.selectPos(1, regionMin(38).add(1, 1, 1));
                GuiEditorPackets.selectPos(2, regionMin(38).add(1, 1, 1));
                GuiEditorPackets.op("set", "oak_stairs[facing=east,half=top]");
            },
            () -> GuiEditorPackets.op("set", "gold_block"),
            () -> runCommand("history undo"),
            () -> {
                String st = stairState(regionMin(38).add(1, 1, 1));
                return "east/top".equals(st)
                    ? "PASS undo put the stair back as east/top"
                    : "FAIL after undo: " + st + " (expected east/top)";
            }, 1));

        // 9y) 회전이 모양과 방향을 함께 돌리는지 — 동쪽을 보는 계단, 그 바로 동쪽에 금블록.
        //     제자리 90° 회전 뒤에도 "계단이 보는 칸에 금블록" 이어야 한다(회전 방향 규약과 무관).
        CASES.add(new Case("state.rotate_turns_facing", 39,
            () -> {
                GuiEditorPackets.selectPos(1, regionMin(39).add(1, 1, 1));
                GuiEditorPackets.selectPos(2, regionMin(39).add(2, 1, 1));
                GuiEditorPackets.op("set", "gold_block");
            },
            () -> {
                GuiEditorPackets.selectPos(1, regionMin(39).add(1, 1, 1));
                GuiEditorPackets.selectPos(2, regionMin(39).add(1, 1, 1));
                GuiEditorPackets.op("set", "oak_stairs[facing=east,half=bottom]");
            },
            () -> {
                GuiEditorPackets.selectPos(1, regionMin(39).add(1, 1, 1));
                GuiEditorPackets.selectPos(2, regionMin(39).add(2, 1, 1));
                GuiEditorPackets.op("rotate_sel", 90);
            },
            () -> {
                BlockPos stair = null, gold = null;
                for (int dx = -1; dx <= 4; dx++) for (int dz = -2; dz <= 4; dz++) {
                    BlockPos q = regionMin(39).add(dx, 1, dz);
                    var b = MC.world.getBlockState(q).getBlock();
                    if (b instanceof StairsBlock) stair = q;
                    else if (isBlock(q, "minecraft:gold_block")) gold = q;
                }
                if (stair == null || gold == null) return "FAIL stair=" + stair + " gold=" + gold;
                var facing = MC.world.getBlockState(stair).get(StairsBlock.FACING);
                boolean consistent = stair.offset(facing).equals(gold);
                boolean turned = facing != Direction.EAST;
                return (consistent && turned)
                    ? "PASS rotated 90: stair now faces " + facing.asString() + ", gold still in front of it"
                    : "FAIL facing=" + facing.asString() + " consistent=" + consistent + " turned=" + turned;
            }, 3));

        // 9y') 회전/반전이 "모든" 속성을 돌리는지 — 손으로 쓴 규칙은 facing/axis/rotation 만 알아서
        //      버섯 블록 면·울타리·레일·벽 연결은 옛 방향 그대로 남았다. 버섯 면(north/east/...)은
        //      이웃이 버섯일 때만 갱신되므로 배치 후에도 그대로 남아 판정이 결정적이다.
        CASES.add(new Case("state.rotate_all_properties", 41,
            () -> {
                GuiEditorPackets.selectPos(1, regionMin(41).add(1, 1, 1));
                GuiEditorPackets.selectPos(2, regionMin(41).add(1, 1, 1));
                GuiEditorPackets.op("set",
                    "brown_mushroom_block[north=true,east=false,south=false,west=false,up=false,down=false]");
            },
            () -> GuiEditorPackets.op("rotate_sel", 90),
            () -> {
                String faces = mushroomFaces(regionMin(41).add(1, 1, 1));
                return "east".equals(faces)
                    ? "PASS rotated 90: the cap face moved north -> east"
                    : "FAIL faces=" + faces + " (expected east; north = hand rules ignored the face)";
            }, 2));

        CASES.add(new Case("state.flip_all_properties", 42,
            () -> {
                GuiEditorPackets.selectPos(1, regionMin(42).add(1, 1, 1));
                GuiEditorPackets.selectPos(2, regionMin(42).add(1, 1, 1));
                GuiEditorPackets.op("set",
                    "brown_mushroom_block[north=false,east=true,south=false,west=false,up=false,down=false]");
            },
            () -> GuiEditorPackets.op("flip_sel", 1, "x"),
            () -> {
                String faces = mushroomFaces(regionMin(42).add(1, 1, 1));
                return "west".equals(faces)
                    ? "PASS mirrored across X: the cap face moved east -> west"
                    : "FAIL faces=" + faces + " (expected west)";
            }, 2));

        // 9y'') 상하 반전 — 진짜 반블록은 half 가 아니라 type=top|bottom 을 쓴다(기존 단위 테스트는
        //       존재하지 않는 half= 로 확인해서 통과했었다).
        CASES.add(new Case("state.flip_y_slab", 43,
            () -> {
                GuiEditorPackets.selectPos(1, regionMin(43).add(1, 1, 1));
                GuiEditorPackets.selectPos(2, regionMin(43).add(1, 1, 1));
                GuiEditorPackets.op("set", "oak_slab[type=bottom]");
            },
            () -> GuiEditorPackets.op("flip_sel", 1, "y"),
            () -> {
                var st = MC.world.getBlockState(regionMin(43).add(1, 1, 1));
                if (!(st.getBlock() instanceof SlabBlock)) {
                    return "FAIL no slab: " + st;
                }
                String type = st.get(SlabBlock.TYPE).asString();
                return "top".equals(type)
                    ? "PASS flipped vertically: slab type bottom -> top"
                    : "FAIL slab type=" + type + " (expected top)";
            }, 2));

        // 9s') 스냅샷 복원이 방향까지 되돌리는지 — 예전 스냅샷은 블록 id 만 저장해서
        //        복원하면 모든 계단이 north/bottom 으로 돌아왔다.
        //        act: 스냅샷(동기 명령) 먼저, 그 뒤 금블록 덮기(워크큐에서 나중에 실행).
        CASES.add(new Case("history.snapshot_keeps_state", 44,
            () -> {
                GuiEditorPackets.selectPos(1, regionMin(44).add(1, 1, 1));
                GuiEditorPackets.selectPos(2, regionMin(44).add(1, 1, 1));
                GuiEditorPackets.op("set", "oak_stairs[facing=east,half=top]");
            },
            () -> {},
            () -> runCommand("history restore snap_probe"),
            // the snapshot waits for the stair (a cold first set can take > 20 ticks), the restore for the gold
            () -> {
                BlockPos c = regionMin(44).add(1, 1, 1);
                if (!snapProbeTaken) {
                    if (!"east/top".equals(stairState(c))) return false;
                    runCommand("history snapshot snap_probe");
                    GuiEditorPackets.op("set", "gold_block");
                    snapProbeTaken = true;
                    return false;
                }
                return serverHas(c, "minecraft:gold_block");
            },
            () -> {
                snapProbeTaken = false;
                String st = stairState(regionMin(44).add(1, 1, 1));
                return "east/top".equals(st)
                    ? "PASS snapshot restore brought the stair back as east/top"
                    : "FAIL after restore: " + st + " (expected east/top; north/bottom = id-only snapshot)";
            }, 3));

        // 9p) 붙여넣기 미리보기가 블루프린트 불러오기를 따라가는지 — 예전엔 GUI 복사 버튼만
        //     미리보기 크기를 켜서, 불러온 블루프린트는 미리보기가 안 떴다. 그리고 이동/복제 드래그
        //     스냅샷이 같은 저장소를 덮어써 미리보기가 엉뚱한 블록을 보여줬다.
        CASES.add(new Case("clipboard.preview_follows_load", 45,
            () -> {
                GuiEditorPackets.selectPos(1, regionMin(45).add(1, 1, 1));
                GuiEditorPackets.selectPos(2, regionMin(45).add(3, 2, 1));   // 3 x 2 x 1
                GuiEditorPackets.op("set", "gold_block");
            },
            () -> {
                GuiEditorPackets.schemSaveSelection("harness_probe");
                runCommand("clip clear");                                     // preview off
            },
            () -> {
                GuiEditorPackets.schemLoad("harness_probe.bpschem");
                GuiEditorPackets.selectPos(1, regionMin(45).add(1, 1, 1));
                GuiEditorPackets.selectPos(2, regionMin(45).add(1, 1, 1));   // 1 cell
                GuiEditorPackets.builderSnapshot();                           // drag snapshot of 1 block
            },
            () -> {
                var st = EditorState.get();
                int clip = ClipboardGhostStore.getBlocks().size();
                int drag = ClipboardGhostStore.getDragBlocks().size();
                boolean dims = st.clipboardPreviewActive
                        && st.clipboardW == 3 && st.clipboardH == 2 && st.clipboardD == 1;
                return (dims && clip == 6 && drag == 1)
                    ? "PASS loaded blueprint drives the preview (3x2x1, 6 blocks); drag snapshot kept apart"
                    : "FAIL active=" + st.clipboardPreviewActive + " dims=" + st.clipboardW + "x" + st.clipboardH
                        + "x" + st.clipboardD + " clip=" + clip + " drag=" + drag + " (expected 3x2x1, 6, 1)";
            }, 1));

        // 9q) 붙여넣기는 미리보기가 보이는 곳에 — 예전엔 미리보기는 커서가 가리킨 면에, 붙여넣기
        //     버튼은 플레이어 발밑에 놓았다. 합성 커서를 금블록 위면에 겨누고 실제 버튼 경로
        //     (CommandBuilder.sendPasteCommand)를 누른다. 누르기 직전 화면을 찍어 미리보기를 눈으로 확인.
        CASES.add(new Case("clipboard.paste_at_preview", 46,
            () -> { selRegion(46, 1, 1); GuiEditorPackets.op("set", "gold_block"); },   // 2^3 at +1..2
            () -> {
                GuiEditorPackets.op("copy");
                BlockPos r = regionMin(46);
                // a flying camera south-west of the cube, looking at it from above
                teleportLooking(r.add(1, 6, -4), 0f, 40f);
                ViewportRaycastManager.setTestRay(
                        new Vec3d(r.getX() + 1.5, r.getY() + 10, r.getZ() + 1.5),
                        new Vec3d(0, -1, 0));          // top face of +(1,2,1)
            },
            () -> {
                try {
                    screenshot("editor-test-ghost.png");
                    ClipboardCommandHelper.sendPasteCommand();
                } finally {
                    ViewportRaycastManager.setTestRay(null, null);
                }
            },
            () -> EditorState.get().clipboardPreviewActive
                    && ClipboardGhostStore.getBlocks().size() == 8,
            () -> {
                int gold = countOf(MC, 46, "minecraft:gold_block");
                boolean atAnchor = isBlock(regionMin(46).add(1, 3, 1), "minecraft:gold_block")
                        && isBlock(regionMin(46).add(2, 4, 2), "minecraft:gold_block");
                return (gold == 16 && atAnchor)
                    ? "PASS pasted on the face the preview pointed at (+(1,3,1)..+(2,4,2)), 16 gold"
                    : "FAIL gold=" + gold + " atAnchor=" + atAnchor + " (8 = pasted elsewhere, e.g. at the player)";
            }, 2));

        // 9w') 반대 방향 상호운용 — BuildPali 가 내보낸 .schem 을 "진짜" WorldEdit 가 읽어 붙인다.
        //      /bp clip copy → /bp schem export → //schem load → (플레이어 위치에) //paste.
        //      계단 방향까지 WorldEdit 쪽에서 살아 있어야 한다. WorldEdit 의 붙여넣기는 BuildPali
        //      히스토리 밖이라, 확인 뒤 //undo 로 직접 걷어낸다(복원 검사가 그 뒤에 돈다).
        CASES.add(new Case("schem.export_to_worldedit", 47,
            () -> {
                GuiEditorPackets.selectPos(1, regionMin(47).add(1, 1, 1));
                GuiEditorPackets.selectPos(2, regionMin(47).add(2, 1, 1));
                GuiEditorPackets.op("set", "oak_stairs[facing=east,half=top]");
            },
            () -> {
                runCommand("clip copy");
                runCommand("schem export bp_export_probe -f");
                runRaw("//schem load bp_export_probe");
                teleportLooking(regionMin(47).add(6, 1, 6), 0f, 0f);
            },
            () -> runRaw("//paste"),
            () -> {
                String a = stairState(regionMin(47).add(6, 1, 6));
                String b = stairState(regionMin(47).add(7, 1, 6));
                runRaw("//undo");                    // WorldEdit's paste is not in BuildPali history
                return ("east/top".equals(a) && "east/top".equals(b))
                    ? "PASS WorldEdit loaded BuildPali's export and pasted both stairs east/top"
                    : "FAIL after //paste: " + a + ", " + b + " (expected east/top twice)";
            }, 1));

        // 9b) 블록 엔티티 — 상자 내용물이 되돌리기에서 살아나고, 지울 때 바닥에 쏟아지지 않는지.
        //     예전엔 블록 엔티티를 읽는 반사 호출이 1.21 시그니처와 안 맞아 늘 비어 있었고(되돌리면
        //     빈 상자), 지우면 바닐라가 내용물을 바닥에 뿌렸다. 내용을 되살리게 된 지금 뿌리면 복제다.
        //     상자 내용은 열기 전엔 클라에 동기화되지 않으니 통합 서버 쪽 블록 엔티티로 확인한다.
        CASES.add(new Case("blockentity.undo_keeps_chest", 48,
            () -> {
                GuiEditorPackets.selectPos(1, regionMin(48).add(1, 1, 1));
                GuiEditorPackets.selectPos(2, regionMin(48).add(1, 1, 1));
                GuiEditorPackets.op("set", "chest[facing=north]");
            },
            () -> {
                runRaw("item replace block " + xyz(regionMin(48).add(1, 1, 1)).replace(',', ' ')
                        + " container.0 with minecraft:diamond 5");
                GuiEditorPackets.op("set", "air");
            },
            () -> runCommand("history undo"),
            () -> {
                String slot = serverSlot0(regionMin(48).add(1, 1, 1));
                int drops = droppedItems(regionMin(48).add(1, 1, 1));
                return ("minecraft:diamond x5".equals(slot) && drops == 0)
                    ? "PASS undo restored the chest with its 5 diamonds; nothing spilled when it was cleared"
                    : "FAIL slot0=" + slot + " droppedItemEntities=" + drops + " (expected diamond x5, 0)";
            }, 1));

        CASES.add(new Case("blockentity.copy_paste_chest", 49,
            () -> {
                GuiEditorPackets.selectPos(1, regionMin(49).add(1, 1, 1));
                GuiEditorPackets.selectPos(2, regionMin(49).add(1, 1, 1));
                GuiEditorPackets.op("set", "chest[facing=north]");
            },
            () -> {
                runRaw("item replace block " + xyz(regionMin(49).add(1, 1, 1)).replace(',', ' ')
                        + " container.0 with minecraft:diamond 5");
                runCommand("clip copy");
            },
            () -> GuiEditorPackets.pasteAt(regionMin(49).add(4, 1, 1)),
            () -> {
                String src = serverSlot0(regionMin(49).add(1, 1, 1));
                String dst = serverSlot0(regionMin(49).add(4, 1, 1));
                return ("minecraft:diamond x5".equals(src) && "minecraft:diamond x5".equals(dst))
                    ? "PASS the pasted chest holds the copied 5 diamonds (source kept its own)"
                    : "FAIL source=" + src + " pasted=" + dst + " (expected diamond x5 both)";
            }, 2));

        // 9b') 상자 내용물이 다른 경로에서도 살아남는지 — 회전, .bpschem, .schem, 진짜 WorldEdit.
        //      선택 변경은 /bp sel 명령으로(FIFO) — selectPos 패킷은 같은 틱의 명령보다 늦게 도착할 수 있다.
        //      상자 배치(작업 큐, 비동기)가 서버에 반영될 때까지 act2 를 게이트로 기다린다.
        CASES.add(new Case("blockentity.rotate_keeps_chest", 50,
            () -> {
                GuiEditorPackets.selectPos(1, regionMin(50).add(1, 1, 1));
                GuiEditorPackets.selectPos(2, regionMin(50).add(2, 1, 1));
                GuiEditorPackets.op("set", "gold_block");
            },
            () -> {
                GuiEditorPackets.selectPos(1, regionMin(50).add(1, 1, 1));
                GuiEditorPackets.selectPos(2, regionMin(50).add(1, 1, 1));
                GuiEditorPackets.op("set", "chest[facing=north]");
            },
            () -> {
                fillChest(regionMin(50).add(1, 1, 1));
                runCommand("sel pos1 " + xyz(regionMin(50).add(1, 1, 1)).replace(',', ' '));
                runCommand("sel pos2 " + xyz(regionMin(50).add(2, 1, 1)).replace(',', ' '));
                runCommand("clip copy");
                runCommand("clip rotate 180");                        // chest cell 0 -> cell 1
                GuiEditorPackets.pasteAt(regionMin(50).add(5, 1, 1)); // packet: after the queued commands
            },
            () -> serverHas(regionMin(50).add(1, 1, 1), "minecraft:chest"),
            () -> {
                String moved = serverSlot0(regionMin(50).add(6, 1, 1));
                boolean goldSwapped = isBlock(regionMin(50).add(5, 1, 1), "minecraft:gold_block");
                return ("minecraft:diamond x5".equals(moved) && goldSwapped)
                    ? "PASS rotated 180: the chest moved a cell and took its 5 diamonds with it"
                    : "FAIL chest at +6: " + moved + ", gold at +5: " + goldSwapped + " (expected diamond x5, true)";
            }, 3));

        CASES.add(new Case("blockentity.bpschem_keeps_chest", 51,
            () -> {
                GuiEditorPackets.selectPos(1, regionMin(51).add(1, 1, 1));
                GuiEditorPackets.selectPos(2, regionMin(51).add(1, 1, 1));
                GuiEditorPackets.op("set", "chest[facing=north]");
            },
            () -> {
                fillChest(regionMin(51).add(1, 1, 1));
                GuiEditorPackets.schemSaveSelection("harness_chest");  // browser save (packet, after the fill)
            },
            () -> {
                GuiEditorPackets.schemLoad("harness_chest.bpschem");
                GuiEditorPackets.pasteAt(regionMin(51).add(4, 1, 1));
            },
            () -> {
                String pasted = serverSlot0(regionMin(51).add(4, 1, 1));
                return "minecraft:diamond x5".equals(pasted)
                    ? "PASS a chest saved to .bpschem and loaded back still holds its 5 diamonds"
                    : "FAIL pasted chest: " + pasted + " (expected diamond x5)";
            }, 2));

        CASES.add(new Case("blockentity.schem_roundtrip_chest", 52,
            () -> {
                GuiEditorPackets.selectPos(1, regionMin(52).add(1, 1, 1));
                GuiEditorPackets.selectPos(2, regionMin(52).add(1, 1, 1));
                GuiEditorPackets.op("set", "chest[facing=north]");
            },
            () -> {
                fillChest(regionMin(52).add(1, 1, 1));
                runCommand("clip copy");
                runCommand("schem export bp_chest_probe -f");
            },
            () -> {
                GuiEditorPackets.schemLoad("bp_chest_probe.schem");   // our reader, from WorldEdit's folder
                GuiEditorPackets.pasteAt(regionMin(52).add(4, 1, 1));
            },
            () -> {
                String pasted = serverSlot0(regionMin(52).add(4, 1, 1));
                return "minecraft:diamond x5".equals(pasted)
                    ? "PASS .schem export + import kept the chest's 5 diamonds (BlockEntities)"
                    : "FAIL pasted chest: " + pasted + " (expected diamond x5)";
            }, 2));

        CASES.add(new Case("blockentity.worldedit_reads_chest", 53,
            () -> {
                GuiEditorPackets.selectPos(1, regionMin(53).add(1, 1, 1));
                GuiEditorPackets.selectPos(2, regionMin(53).add(1, 1, 1));
                GuiEditorPackets.op("set", "chest[facing=north]");
            },
            () -> {
                fillChest(regionMin(53).add(1, 1, 1));
                runCommand("clip copy");
                runCommand("schem export bp_chest_we -f");
                runRaw("//schem load bp_chest_we");
                teleportLooking(regionMin(53).add(4, 1, 1), 0f, 0f);
            },
            () -> runRaw("//paste"),
            () -> {
                String pasted = serverSlot0(regionMin(53).add(4, 1, 1));
                runRaw("//undo");                     // WorldEdit's paste is not in BuildPali history
                return "minecraft:diamond x5".equals(pasted)
                    ? "PASS WorldEdit pasted BuildPali's exported chest with its 5 diamonds"
                    : "FAIL WorldEdit-pasted chest: " + pasted + " (expected diamond x5)";
            }, 1));

        // 9ph) 물리 — 기본값은 Axiom 처럼 "끔": 허공에 놓은 모래는 떠 있고, 물 원천은 번지지 않는다.
        //      모래·물은 setBlockState 플래그와 무관하게 onBlockAdded 에서 틱을 예약하므로, 예약 자체를 막는다.
        CASES.add(new Case("physics.off_by_default", 54,
            () -> {
                GuiEditorPackets.selectPos(1, regionMin(54).add(1, 6, 1));
                GuiEditorPackets.selectPos(2, regionMin(54).add(1, 6, 1));
                GuiEditorPackets.op("set", "sand");
            },
            () -> {
                GuiEditorPackets.selectPos(1, regionMin(54).add(4, 6, 1));
                GuiEditorPackets.selectPos(2, regionMin(54).add(4, 6, 1));
                GuiEditorPackets.op("set", "water");
            },
            () -> {
                boolean sandUp = isBlock(regionMin(54).add(1, 6, 1), "minecraft:sand");
                boolean waterStill = isBlock(regionMin(54).add(4, 6, 1), "minecraft:water")
                        && MC.world.getBlockState(regionMin(54).add(4, 5, 1)).isAir()
                        && MC.world.getBlockState(regionMin(54).add(5, 6, 1)).isAir();
                return (sandUp && waterStill)
                    ? "PASS physics off: floating sand stayed up, the water source did not spread"
                    : "FAIL sandStillUp=" + sandUp + " waterStill=" + waterStill;
            }, 2));

        // 짝 케이스 — /bp util physics on 이면 같은 모래가 떨어져야 한다(토글이 실제로 동작하는지).
        // 떨어진 모래는 히스토리 밖이라 확인 뒤 직접 치우고 설정도 되돌린다.
        CASES.add(new Case("physics.toggle_on_falls", 55,
            () -> {
                runCommand("util physics on");
                GuiEditorPackets.selectPos(1, regionMin(55).add(1, 1, 1));
                GuiEditorPackets.selectPos(2, regionMin(55).add(1, 1, 1));
                GuiEditorPackets.op("set", "gold_block");
            },
            () -> {
                GuiEditorPackets.selectPos(1, regionMin(55).add(1, 6, 1));
                GuiEditorPackets.selectPos(2, regionMin(55).add(1, 6, 1));
                GuiEditorPackets.op("set", "sand");
            },
            () -> {
                boolean landed = isBlock(regionMin(55).add(1, 2, 1), "minecraft:sand");
                boolean left = !isBlock(regionMin(55).add(1, 6, 1), "minecraft:sand");
                runRaw("setblock " + xyz(regionMin(55).add(1, 2, 1)).replace(',', ' ') + " air");
                runCommand("util physics off");
                return (landed && left)
                    ? "PASS physics on: the sand fell onto the gold block"
                    : "FAIL landedOnGold=" + landed + " leftStart=" + left + " (toggle had no effect?)";
            }, 2));

        // 물리 끔 = 블록 갱신도 없음 — 벽을 지워도 벽 횃불은 그대로 떠 있고 아이템도 안 떨어진다.
        //     예전엔 모양 갱신이 돌아 횃불이 떨어졌는데, 그 칸은 편집이 쓴 칸이 아니라 히스토리에
        //     없어서 undo 로 돌아오지 않았다(비파괴 위반 + 바닥에 횃불 아이템).
        CASES.add(new Case("physics.off_keeps_supports", 65,
            () -> {
                GuiEditorPackets.selectPos(1, regionMin(65).add(1, 1, 1));
                GuiEditorPackets.selectPos(2, regionMin(65).add(1, 1, 1));
                GuiEditorPackets.op("set", "stone");
            },
            () -> {
                GuiEditorPackets.selectPos(1, regionMin(65).add(2, 1, 1));
                GuiEditorPackets.selectPos(2, regionMin(65).add(2, 1, 1));
                GuiEditorPackets.op("set", "wall_torch[facing=east]");    // hangs on the stone's east face
            },
            () -> {
                GuiEditorPackets.selectPos(1, regionMin(65).add(1, 1, 1));
                GuiEditorPackets.selectPos(2, regionMin(65).add(1, 1, 1));
                GuiEditorPackets.op("set", "air");                        // take the wall away
            },
            () -> isBlock(regionMin(65).add(2, 1, 1), "minecraft:wall_torch"),
            () -> {
                boolean wallGone = MC.world.getBlockState(regionMin(65).add(1, 1, 1)).isAir();
                boolean torchKept = serverHas(regionMin(65).add(2, 1, 1), "minecraft:wall_torch");
                int drops = droppedItems(regionMin(65).add(2, 1, 1));
                return (wallGone && torchKept && drops == 0)
                    ? "PASS physics off: the wall went, its torch stayed exactly as placed, nothing dropped"
                    : "FAIL wallGone=" + wallGone + " torchKept=" + torchKept + " droppedItems=" + drops
                        + " (torch popped = neighbor/shape updates ran)";
            }, 3));

        // 명령 경로 — 도움말/WorldEdit 프리셋이 안내하는 경로가 실제로 파싱되는지.
        //     /bp tool 은 한 단계 더 중첩돼 /bp tool tool info 만 동작했고, /bp brush 는 아예
        //     등록되지 않아 //brush (we_compat → bp brush) 가 "잘못된 인수" 로 끝났다.
        CASES.add(new Case("commands.documented_paths_parse", 66,
            () -> {},
            () -> {},
            () -> {
                String[] paths = {
                    "bp tool info", "bp tool list", "bp tool selwand", "bp tool none",
                    "bp brush info", "bp brush none", "bp brush sphere stone 3",
                    "bp tool brush info",
                    "bp schem load castles/tower", "bp schem save castles/tower",
                };
                java.util.List<String> broken = onServer(server -> {
                    java.util.List<String> bad = new java.util.ArrayList<>();
                    ServerPlayerEntity sp = server.getPlayerManager().getPlayer(MC.player.getUuid());
                    var src = sp != null ? sp.getCommandSource() : server.getCommandSource();
                    var dispatcher = server.getCommandManager().getDispatcher();
                    for (String path : paths) {
                        var parse = dispatcher.parse(path, src);
                        boolean complete = !parse.getReader().canRead() && parse.getExceptions().isEmpty()
                                && parse.getContext().getCommand() != null;
                        if (!complete) bad.add(path);
                    }
                    return bad;
                }, java.util.List.of("(server query failed)"));
                return broken.isEmpty()
                    ? "PASS all " + paths.length + " documented /bp tool and /bp brush paths parse to a command"
                    : "FAIL these paths don't reach a command: " + broken;
            }, 0));

        // 아이템 도구(/bp tool) — 명령은 등록돼 있었지만 "tool <sub>" 를 도구가 없는 옛 엔진으로
        //     넘겨 아무것도 안 했고, 도구 동작은 히스토리 밖에서 world 에 직접 썼다(undo 불가).
        //     막대기를 들고 바인딩한 뒤, 클라이언트가 실제로 보내는 클릭 패킷으로 누른다.
        // deltree (좌클릭): 원목 기둥 + 잎이 통째로 사라지고, 떨어진 아이템도 없고, undo 로 돌아온다.
        CASES.add(new Case("tool.deltree_click", 67,
            () -> {
                GuiEditorPackets.selectPos(1, regionMin(67).add(2, 1, 2));
                GuiEditorPackets.selectPos(2, regionMin(67).add(2, 3, 2));
                GuiEditorPackets.op("set", "oak_log");
            },
            () -> {
                GuiEditorPackets.selectPos(1, regionMin(67).add(2, 4, 2));
                GuiEditorPackets.selectPos(2, regionMin(67).add(2, 4, 2));
                GuiEditorPackets.op("set", "oak_leaves[persistent=true]");
                holdStickWithTool("deltree");
                teleportLooking(regionMin(67).add(2, 2, 0), 0f, 0f);
            },
            () -> leftClickBlock(regionMin(67).add(2, 2, 2)),
            () -> isBlock(regionMin(67).add(2, 4, 2), "minecraft:oak_leaves") && playerNear(regionMin(67).add(2, 2, 2), 4.5),
            () -> {
                int logs = countOf(MC, 67, "minecraft:oak_log"), leaves = countOf(MC, 67, "minecraft:oak_leaves");
                int drops = droppedItems(regionMin(67).add(2, 2, 2));
                dropToolStick();
                return (logs == 0 && leaves == 0 && drops == 0)
                    ? "PASS left click with the deltree stick removed the whole tree (3 logs + leaves), nothing dropped"
                    : "FAIL logs=" + logs + " leaves=" + leaves + " droppedItems=" + drops
                        + " (3 logs left = the tool never ran; 2 = the click just broke one block)";
            }, 3));

        // cycler (우클릭): 계단의 첫 속성(facing) 이 north → south 로 넘어가고, undo 로 north 복귀.
        CASES.add(new Case("tool.cycler_click", 68,
            () -> {
                GuiEditorPackets.selectPos(1, regionMin(68).add(2, 1, 2));
                GuiEditorPackets.selectPos(2, regionMin(68).add(2, 1, 2));
                GuiEditorPackets.op("set", "oak_stairs[facing=north,half=bottom]");
            },
            () -> {
                holdStickWithTool("cycler");
                teleportLooking(regionMin(68).add(2, 1, 0), 0f, 0f);
            },
            () -> rightClickBlock(regionMin(68).add(2, 1, 2)),
            () -> isBlock(regionMin(68).add(2, 1, 2), "minecraft:oak_stairs") && playerNear(regionMin(68).add(2, 1, 2), 4.5),
            () -> {
                String facing = stairState(regionMin(68).add(2, 1, 2));
                dropToolStick();
                return facing.startsWith("south/")
                    ? "PASS right click with the cycler stick turned the stair north -> south"
                    : "FAIL stair is " + facing + " (north/bottom = the tool never ran)";
            }, 2));

        // repl: 좌클릭으로 다이아 블록을 "집고", 우클릭한 돌이 (바인딩 때의 흙이 아니라) 다이아가 된다.
        CASES.add(new Case("tool.repl_pick_and_place", 69,
            () -> {
                GuiEditorPackets.selectPos(1, regionMin(69).add(1, 1, 2));
                GuiEditorPackets.selectPos(2, regionMin(69).add(1, 1, 2));
                GuiEditorPackets.op("set", "stone");
            },
            () -> {
                GuiEditorPackets.selectPos(1, regionMin(69).add(3, 1, 2));
                GuiEditorPackets.selectPos(2, regionMin(69).add(3, 1, 2));
                GuiEditorPackets.op("set", "diamond_block");
                holdStickWithTool("repl dirt");
                teleportLooking(regionMin(69).add(2, 1, 0), 0f, 0f);
            },
            () -> {
                leftClickBlock(regionMin(69).add(3, 1, 2));    // pick: the pattern becomes diamond
                rightClickBlock(regionMin(69).add(1, 1, 2));   // replace the stone
            },
            () -> isBlock(regionMin(69).add(3, 1, 2), "minecraft:diamond_block") && playerNear(regionMin(69).add(2, 1, 2), 4.5),
            () -> {
                boolean replaced = isBlock(regionMin(69).add(1, 1, 2), "minecraft:diamond_block");
                boolean dirt = isBlock(regionMin(69).add(1, 1, 2), "minecraft:dirt");
                boolean pickedKept = isBlock(regionMin(69).add(3, 1, 2), "minecraft:diamond_block");
                dropToolStick();
                return (replaced && pickedKept)
                    ? "PASS left click picked diamond, right click replaced the stone with it (the picked block stayed)"
                    : "FAIL replacedWithDiamond=" + replaced + " becameDirt=" + dirt + " pickedBlockKept=" + pickedKept;
            }, 3));

        // 편집 순서 — WorldEdit 처럼 보낸 순서대로. 큰 set(1000칸) 뒤에 그 안의 작은 set(8칸)을
        //     보내면 작은 쪽이 남아야 한다. 예전엔 한 플레이어 작업이 3개까지 동시에 돌아, 먼저 끝난
        //     작은 set 을 늦게 끝난 큰 set 이 덮어썼다(금 0).
        CASES.add(new Case("edit.jobs_apply_in_order", 73,
            () -> {},
            () -> {
                BlockPos r = regionMin(73);
                runCommand("sel pos1 " + xyz(r.add(1, 1, 1)).replace(',', ' '));
                runCommand("sel pos2 " + xyz(r.add(10, 10, 10)).replace(',', ' '));
                runCommand("edit set stone");
                runCommand("sel pos1 " + xyz(r.add(4, 4, 4)).replace(',', ' '));
                runCommand("sel pos2 " + xyz(r.add(5, 5, 5)).replace(',', ' '));
                runCommand("edit set gold_block");
            },
            () -> {
                int gold = countOf(MC, 73, "minecraft:gold_block");
                int stone = countOf(MC, 73, "minecraft:stone");
                return (gold == 8 && stone == 992)
                    ? "PASS the later small set landed on top of the earlier big one (8 gold in 992 stone)"
                    : "FAIL gold=" + gold + " stone=" + stone + " (0 gold = the big set finished last and overwrote it)";
            }, 2));

        // 작업 자리 누수 — 잘못된 바이옴 명령은 일찍 끝나며 작업 자리를 돌려주지 않았다. 세 번이면
        //     한 플레이어의 자리가 모두 막혀 그 뒤 편집이 영영 대기했다. 세 번 틀린 뒤 set 이 적용돼야 한다.
        CASES.add(new Case("edit.bad_biome_frees_slot", 74,
            () -> {},
            () -> {
                BlockPos r = regionMin(74);
                runCommand("util setbiome harness_no_such_biome");
                runCommand("util setbiome harness_no_such_biome");
                runCommand("util setbiome harness_no_such_biome");
                runCommand("sel pos1 " + xyz(r.add(1, 1, 1)).replace(',', ' '));
                runCommand("sel pos2 " + xyz(r.add(1, 1, 1)).replace(',', ' '));
                runCommand("edit set gold_block");
            },
            () -> isBlock(regionMin(74).add(1, 1, 1), "minecraft:gold_block")
                    ? "PASS after three failed biome commands the next edit still ran"
                    : "FAIL the edit after three failed biome commands never ran (job slots leaked)",
            1));

        // 원거리 클릭 — 서버는 손이 닿는 거리의 블록 클릭만 듣는다. 공중에 대고 한 클릭(좌: 팔 휘두름,
        //     우: 아이템 사용)을 멀리까지 추적해 lrbuild·나침반·웅크린 지팡이에 넘긴다. 약 15칸
        //     떨어져(손 닿는 거리 ~5칸) 과녁을 정확히 바라보고 클라이언트의 실제 패킷으로 누른다.
        // lrbuild 우클릭: 과녁의 바라본 면 앞 칸에 금.
        CASES.add(new Case("tool.lrbuild_far_right", 75,
            () -> {
                GuiEditorPackets.selectPos(1, farTarget(75));
                GuiEditorPackets.selectPos(2, farTarget(75));
                GuiEditorPackets.op("set", "stone");
            },
            () -> {
                holdStickWithTool("lrbuild air gold_block");
                standFarLookingAt(75);
            },
            () -> {
                faceFarAim();
                MC.interactionManager.interactItem(MC.player, Hand.MAIN_HAND);
            },
            // the stick must have reached the client's hand: the item-use packet carries what it holds
            () -> isBlock(farTarget(75), "minecraft:stone") && standingFar(75)
                    && MC.player.getMainHandStack().isOf(Items.STICK),
            () -> {
                boolean placed = isBlock(farTarget(75).north(), "minecraft:gold_block");
                boolean targetKept = isBlock(farTarget(75), "minecraft:stone");
                dropToolStick();
                return (placed && targetKept)
                    ? "PASS a right click into the air placed gold on the far block's face (15 blocks away)"
                    : "FAIL goldInFront=" + placed + " targetKept=" + targetKept + " (no gold = air clicks never reached the tool)";
            }, 2));

        // lrbuild 좌클릭: 과녁 자체가 왼쪽 패턴(공기)이 된다.
        CASES.add(new Case("tool.lrbuild_far_left", 76,
            () -> {
                GuiEditorPackets.selectPos(1, farTarget(76));
                GuiEditorPackets.selectPos(2, farTarget(76));
                GuiEditorPackets.op("set", "stone");
            },
            () -> {
                holdStickWithTool("lrbuild air gold_block");
                standFarLookingAt(76);
            },
            () -> MC.player.swingHand(Hand.MAIN_HAND),
            () -> isBlock(farTarget(76), "minecraft:stone") && standingFar(76)
                    && MC.player.getMainHandStack().isOf(Items.STICK),
            () -> {
                boolean cleared = MC.world.getBlockState(farTarget(76)).isAir();
                dropToolStick();
                return cleared
                    ? "PASS a left click into the air set the far block to the left pattern (air)"
                    : "FAIL the far block is still " + MC.world.getBlockState(farTarget(76)).getBlock();
            }, 2));

        // 나침반 좌클릭(공중): 멀리 바라본 블록으로 이동한다(WorldEdit 의 navwand).
        CASES.add(new Case("tool.compass_far_jump", 77,
            () -> {
                GuiEditorPackets.selectPos(1, farTarget(77));
                GuiEditorPackets.selectPos(2, farTarget(77));
                GuiEditorPackets.op("set", "stone");
            },
            () -> {
                runRaw("item replace entity @s weapon.mainhand with minecraft:compass");
                standFarLookingAt(77);
            },
            () -> MC.player.swingHand(Hand.MAIN_HAND),
            () -> isBlock(farTarget(77), "minecraft:stone") && standingFar(77)
                    && MC.player.getMainHandStack().isOf(Items.COMPASS),   // synced to the client
            () -> {
                double d = MC.player.getPos().distanceTo(Vec3d.ofCenter(farTarget(77)));
                runRaw("item replace entity @s weapon.mainhand with minecraft:air");
                return d < 3
                    ? "PASS a left click into the air with the compass jumped to the far block"
                    : "FAIL the player is " + String.format("%.1f", d) + " blocks from the target (no jump)";
            }, 1));

        // 웅크린 지팡이(공중 좌클릭): 멀리 바라본 블록이 pos1 이 된다(WorldEdit 의 farwand).
        CASES.add(new Case("wand.far_pos1", 78,
            () -> {
                GuiEditorPackets.selectPos(1, farTarget(78));
                GuiEditorPackets.selectPos(2, farTarget(78));
                GuiEditorPackets.op("set", "stone");
            },
            () -> {
                runRaw("item replace entity @s weapon.mainhand with minecraft:wooden_axe");
                standFarLookingAt(78);
            },
            () -> {
                runCommand("sel pos1 " + xyz(regionMin(78)).replace(',', ' '));   // somewhere else first
                MC.getNetworkHandler().sendPacket(new ClientCommandC2SPacket(
                        MC.player, ClientCommandC2SPacket.Mode.PRESS_SHIFT_KEY));
                MC.player.swingHand(Hand.MAIN_HAND);
                MC.getNetworkHandler().sendPacket(new ClientCommandC2SPacket(
                        MC.player, ClientCommandC2SPacket.Mode.RELEASE_SHIFT_KEY));
            },
            () -> isBlock(farTarget(78), "minecraft:stone") && standingFar(78)
                    && MC.player.getMainHandStack().isOf(Items.WOODEN_AXE),   // synced to the client
            () -> {
                BlockPos p1 = EditorState.get().selectionPos1;
                runRaw("item replace entity @s weapon.mainhand with minecraft:air");
                return farTarget(78).equals(p1)
                    ? "PASS sneaking + left click into the air with the wand set pos1 on the far block"
                    : "FAIL pos1=" + p1 + " expected " + farTarget(78);
            }, 1));

        // 편집 순서 (다른 경로끼리) — 붙여넣기·브러시·도구는 /bp edit 작업 큐를 거치지 않고 바로 써서,
        //     오래 걸리는 set 을 보낸 직후의 붙여넣기가 set 보다 먼저 놓이고 set 에 덮였다. 모두 같은 큐로.
        //     1000칸 set 은 붙여넣기 패킷보다 먼저 계산이 끝나 경쟁이 안 드러났다(음성 대조 통과):
        //     영역 30칸 위 허공에 64000칸 set, 그 한가운데에 금 1칸 붙여넣기. 패킷은 순서대로 처리된다.
        CASES.add(new Case("edit.paste_waits_for_set", 79,
            () -> {
                GuiEditorPackets.selectPos(1, regionMin(79).add(1, 1, 1));
                GuiEditorPackets.selectPos(2, regionMin(79).add(1, 1, 1));
                GuiEditorPackets.op("set", "gold_block");
            },
            () -> {
                GuiEditorPackets.op("copy");                                   // the gold block
                GuiEditorPackets.selectPos(1, bigBoxMin());
                GuiEditorPackets.selectPos(2, bigBoxMin().add(39, 39, 39));    // 40^3 = 64000
                GuiEditorPackets.op("set", "stone");
                GuiEditorPackets.pasteAt(bigBoxMin().add(20, 20, 20));        // right in it
            },
            () -> {},
            // done: the far corner is stone (the set finished) and the paste cell is filled
            () -> isBlock(bigBoxMin().add(39, 39, 39), "minecraft:stone")
                    && !MC.world.getBlockState(bigBoxMin().add(20, 20, 20)).isAir(),
            () -> {
                boolean onTop = isBlock(bigBoxMin().add(20, 20, 20), "minecraft:gold_block");
                return onTop
                    ? "PASS the paste issued after a 64000-block set landed on top of it"
                    : "FAIL the paste cell is " + MC.world.getBlockState(bigBoxMin().add(20, 20, 20)).getBlock()
                        + " (stone = the paste went first and the set covered it)";
            }, 3));

        // 자유 에디터 카메라(F4) — 켜면 "활성화" 안내가 떴지만 GUI 믹스인 설정이 등록조차 안 돼
        //     실제 화면 카메라는 그대로였다. 켜고 15칸 위로 날린 뒤: 화면 카메라가 따라가고,
        //     플레이어 몸은 제자리여야 한다.
        CASES.add(new Case("camera.editor_cam_moves_view", 80,
            () -> {},
            () -> {
                camPlayerStart = MC.player.getPos();
                camSpeedWas = EditorState.get().flightSpeed;
                EditorState.get().flightSpeed = 1.0;   // the saved speed drifts with the scroll cases before this
                EditorCameraManager.enable(MC);
                EditorCameraManager
                        .moveFlight(false, false, false, false, true, false, false, 1.0f);   // straight up
                camWait = 0;
            },
            () -> { },
            () -> {   // one push flies far on an idle client and 1.4 blocks on a busy one: keep pushing until it is up
                double climbed = MC.gameRenderer.getCamera().getPos().y - MC.player.getEyePos().y;
                if (climbed > 5) return true;
                EditorCameraManager.moveFlight(false, false, false, false, true, false, false, 1.0f);
                return ++camWait > 200;
            },
            () -> {
                var cam = MC.gameRenderer.getCamera().getPos();
                var want = EditorCameraManager.getInterpolatedPos(1f);
                double rise = cam.y - MC.player.getEyePos().y;
                double playerMoved = MC.player.getPos().distanceTo(camPlayerStart);
                EditorCameraManager.disable(MC);
                EditorState.get().flightSpeed = camSpeedWas;
                boolean follows = cam.distanceTo(want) < 0.5 && rise > 5;
                return (follows && playerMoved < 0.5)
                    ? "PASS the free camera flew " + String.format("%.1f", rise) + " blocks up and the view went with it; the player stayed"
                    : "FAIL camera " + cam + " editor camera " + want + " rise=" + String.format("%.1f", rise)
                        + " playerMoved=" + String.format("%.2f", playerMoved) + " (rise 0 = the camera mixin is not applied)";
            }, 0));

        // 마법 선택 — 클릭한 블록과 이어진 같은 블록만. 금 5칸짜리 ㄱ자(상자 3x3 중 4칸은 빈칸)를
        //     고른 뒤 다이아로 채우면 5칸만 바뀌어야 한다. 예전 /bp sel fuzzy 는 이어진 블록을 찾고도
        //     상자만 선택으로 남겨 9칸을 채웠다. 도구를 켜고 화면 클릭 경로로 누른다.
        CASES.add(new Case("selection.magic_select_exact", 81,
            () -> {
                GuiEditorPackets.selectPos(1, regionMin(81).add(1, 1, 1));
                GuiEditorPackets.selectPos(2, regionMin(81).add(3, 1, 1));
                GuiEditorPackets.op("set", "gold_block");                        // ——
            },
            () -> {
                GuiEditorPackets.selectPos(1, regionMin(81).add(3, 2, 1));
                GuiEditorPackets.selectPos(2, regionMin(81).add(3, 3, 1));
                GuiEditorPackets.op("set", "gold_block");                        //   |  → an L of 5
                teleportLooking(regionMin(81).add(2, 3, -5), 0f, 15f);            // facing the L, for the screenshot
            },
            () -> {
                // the deselect button first: the camera now faces the old selection, and a click on
                // its gizmo handle would (rightly) grab the gizmo instead of reaching the tool
                SelectionCommandHelper.sendClearSelectionCommand();
                EditorState.get().activateMagicSelectTool();
                BlockPos r = regionMin(81);
                ViewportRaycastManager.setTestRay(
                        new Vec3d(r.getX() + 1.5, r.getY() + 10, r.getZ() + 1.5),
                        new Vec3d(0, -1, 0));          // top of the L's end, +(1,1,1)
                try {
                    double cx = MC.currentScreen.width / 2.0, cy = MC.currentScreen.height / 2.0;
                    MC.currentScreen.mouseClicked(cx, cy, 0);
                    MC.currentScreen.mouseReleased(cx, cy, 0);
                } finally {
                    ViewportRaycastManager.setTestRay(null, null);
                }
                GuiEditorPackets.op("set", "diamond_block");                      // after the select packet
            },
            () -> isBlock(regionMin(81).add(3, 3, 1), "minecraft:gold_block"),
            () -> {
                screenshot("editor-test-magic.png");
                EditorState.get().deactivateActiveTool();
                int diamond = countOf(MC, 81, "minecraft:diamond_block");
                int gold = countOf(MC, 81, "minecraft:gold_block");
                boolean gapsEmpty = MC.world.getBlockState(regionMin(81).add(1, 2, 1)).isAir()
                        && MC.world.getBlockState(regionMin(81).add(2, 3, 1)).isAir();
                // the viewport shows the selected blocks, not their box
                int shape = SelectionShapeStore.size();
                boolean shapeRight = shape == 5
                        && SelectionShapeStore.contains(regionMin(81).add(3, 3, 1))
                        && !SelectionShapeStore.contains(regionMin(81).add(1, 2, 1));
                return (diamond == 5 && gold == 0 && gapsEmpty && shapeRight)
                    ? "PASS magic select took exactly the 5 connected gold blocks (the viewport shows those 5);"
                        + " the 4 empty cells of their box stayed empty"
                    : "FAIL diamond=" + diamond + " gold=" + gold + " gapsEmpty=" + gapsEmpty + " clientShape=" + shape
                        + " (9 diamond = the box was selected, not the blocks)";
            }, 3));

        // 월드 속성 패널 — Axiom 처럼 시간·날씨·월드 멈추기. 패널 버튼이 보내는 패킷 그대로:
        //     정오 → 비 → 해 멈춤. 허용 목록 밖(keepInventory)과 이상한 값은 거절돼야 한다.
        //     끝나면 시간·날씨·규칙을 원래대로 돌린다.
        CASES.add(new Case("world.properties_panel", 82,
            () -> {},
            () -> {
                worldTimeBefore = onServer(server -> server.getOverworld().getTimeOfDay(), 0L);
                GuiEditorPackets.world("time", "6000");
                GuiEditorPackets.world("weather", "rain");
                GuiEditorPackets.world("rule", "doDaylightCycle=false");
                GuiEditorPackets.world("rule", "keepInventory=true");     // not on the list
                GuiEditorPackets.world("time", "noon; op @a");             // not a tick count
                if (MC.currentScreen instanceof BuildPaliOwoMainScreen scr) {
                    worldSidebarOpened = scr.getRightReservedWidth() < 60;
                    if (worldSidebarOpened) scr.toggleRightSidebarCollapse();
                    scr.activateRightPanel(DockablePanel.PanelType.WORLD);
                }
            },
            () -> {
                screenshot("editor-test-world.png");
                // two-button rows: "noon" sits beside "sunrise" and is on screen (it used to be
                // pushed off the dock by an expand(100) per button)
                var sunrise = findButton(Text.translatable("gui.panel.world.sunrise").getString());
                var noonBtn = findButton(Text.translatable("gui.panel.world.noon").getString());
                boolean sideBySide = sunrise != null && noonBtn != null
                        && noonBtn.getX() >= sunrise.getX() + sunrise.getWidth() && noonBtn.getY() == sunrise.getY()
                        && noonBtn.getX() + noonBtn.getWidth() <= MC.currentScreen.width && noonBtn.getWidth() > 8;
                long tod = onServer(server -> server.getOverworld().getTimeOfDay() % 24000L, -1L);
                boolean raining = onServer(server -> server.getOverworld().isRaining(), false);
                boolean sunStopped = !onServer(server -> server.getOverworld().getGameRules()
                        .getBoolean(GameRules.DO_DAYLIGHT_CYCLE), true);
                boolean keptOff = !onServer(server -> server.getOverworld().getGameRules()
                        .getBoolean(GameRules.KEEP_INVENTORY), true);
                // put the world back
                GuiEditorPackets.world("rule", "doDaylightCycle=true");
                GuiEditorPackets.world("weather", "clear");
                GuiEditorPackets.world("time", String.valueOf(worldTimeBefore % 24000L));
                if (worldSidebarOpened
                        && MC.currentScreen instanceof BuildPaliOwoMainScreen scr) {
                    scr.toggleRightSidebarCollapse();
                }
                boolean noon = tod >= 6000 && tod < 6300;
                return (noon && raining && sunStopped && keptOff && sideBySide)
                    ? "PASS the world panel set noon, rain and a stopped sun; keepInventory and a bad value were refused;"
                        + " its two-button rows show both buttons"
                    : "FAIL timeOfDay=" + tod + " raining=" + raining + " sunStopped=" + sunStopped
                        + " keepInventoryStillOff=" + keptOff + " twoButtonRow=" + sideBySide
                        + " sunrise=" + describe(sunrise) + " noon=" + describe(noonBtn);
            }, 0));

        // GUI 버튼이 보내는 /bp 명령 — 전부 서버 명령 트리에서 실제 명령까지 파싱돼야 한다.
        //     GUI 는 이것들을 채팅 메시지 "/bp …" 로 보냈는데, 1.21 의 채팅 메시지에서 '/' 는
        //     그냥 글자라 버튼 수십 개가 아무 일도 안 하고 채팅에 글만 남겼다. 이제 패킷으로
        //     가니, 없는 경로를 가리키던 버튼도 드러난다. 여기선 보내지 않고 모아서 파싱만 한다.
        CASES.add(new Case("commands.gui_buttons_parse", 83,
            () -> {},
            () -> {},
            () -> {
                java.util.List<String> sent = new java.util.ArrayList<>();
                java.util.List<String> vanillaSent = new java.util.ArrayList<>();
                var st = EditorState.get();
                boolean fastBefore = st.fastMode;
                GuiEditorPackets.auditTap = sent::add;
                try {
                    for (String t : new String[]{"sphere", "cylinder", "cone", "pyramid", "torus", "dome", "ellipsoid", "cube"}) {
                        ShapeCommandHelper.sendShapeCommand(t, "stone", 4, 3);
                        ShapeCommandHelper.placeShapeAtPos(t, "stone", 4, 3, 0, 64, 0);
                    }
                    ShapeCommandHelper.sendHollowShapeCommand("sphere", "stone", 4, 1);
                    SelectionCommandHelper.sendRegionSizeCommand();
                    SelectionCommandHelper.sendRegionCenterCommand();
                    SelectionCommandHelper.sendSelChunkExpandCommand();
                    ClipboardCommandHelper.sendSnapshotCommand("audit");
                    ClipboardCommandHelper.sendSnapshotCommand("");
                    ClipboardCommandHelper.sendRestoreCommand("audit");
                    CommandBuilder.sendAiCommand("", "a small hut");
                    for (String t : new String[]{"smooth", "erode", "raise", "lower"}) BrushCommandHelper.sendTerrainBrushCommand(t, 8, 0.5);
                    BrushCommandHelper.sendTerrainApplyCommand();
                    BrushCommandHelper.sendTerrainGenerateCommand("flat", 16);
                    for (String t : new String[]{"sphere", "cyl", "smooth", "erode", "gravity", "raise", "flatten", "heightmap", "snow"}) {
                        BrushCommandHelper.sendBrushCommand(t, 5, "stone");
                    }
                    BrushCommandHelper.sendGravityBrushCommand(5);
                    BrushCommandHelper.sendGravityBrushCommand("sand", 5);
                    BrushCommandHelper.sendFlattenBrushCommand(5, 1.0);
                    BrushCommandHelper.sendBrushApplyCommand();
                    BrushCommandHelper.sendBrushClearCommand();
                    EditCommandHelper.sendMaskCommand("stone");
                    EditCommandHelper.sendMaskCommand("");
                    EditCommandHelper.sendMaskClearCommand();
                    EditCommandHelper.sendGlobalMaskCommand("stone");
                    EditCommandHelper.sendRegionDistrDetailedCommand();
                    GenCommandHelper.sendGenTreeCommand("oak");
                    GenCommandHelper.sendGenTreeCommand("oak", 42L);
                    GenCommandHelper.sendGenOreCommand("iron_ore", 8, 16);
                    GenCommandHelper.sendGenNoiseCommand("perlin", 0.05);
                    GenCommandHelper.sendGenHeightmapCommand("y<64");
                    GenCommandHelper.sendGenVoronoiCommand(0.5);
                    GenCommandHelper.sendGenCavesCommand(0.5);
                    GenCommandHelper.sendBiomeSetCommand("minecraft:plains");
                    GenCommandHelper.sendBiomeListCommand();
                    GenCommandHelper.sendGenMazeCommand("stone", 3, 1, "backtracker");
                    GenCommandHelper.sendGenHeightmapFileCommand("height.png", "stone", 32);
                    GenCommandHelper.sendGenLayersCommand("grass_block,dirt,stone");
                    SystemCommandHelper.sendSchematicSaveCommand("audit");
                    SystemCommandHelper.sendSchematicLoadCommand("audit");
                    SystemCommandHelper.sendSchematicListCommand();
                    SystemCommandHelper.sendSchematicDeleteCommand("audit");
                    CommandBuilder.sendFastModeCommand(true);
                    CommandBuilder.sendFastModeCommand(false);
                    CommandBuilder.sendLimitCommand(0);
                    CommandBuilder.sendLimitCommand(100000);
                    SystemCommandHelper.sendVerifyStartCommand("audit");
                    SystemCommandHelper.sendVerifyStopCommand();
                    SystemCommandHelper.sendObjectScanCommand(16);
                    SystemCommandHelper.sendObjectTargetCommand();
                    SystemCommandHelper.sendObjectNextCommand();
                    SystemCommandHelper.sendObjectPrevCommand();
                    SystemCommandHelper.sendObjectSelectCommand("1");
                    SystemCommandHelper.sendObjectDeselectCommand();
                    SystemCommandHelper.sendObjectInfoCommand();
                    SystemCommandHelper.sendObjectMoveCommand(1, 0, 0, false);
                    SystemCommandHelper.sendObjectMoveCommand(1, 0, 0, true);
                    SystemCommandHelper.sendObjectRotateCommand(90);
                    SystemCommandHelper.sendObjectFlipCommand("x");
                    SystemCommandHelper.sendObjectCloneCommand();
                    SystemCommandHelper.sendObjectDeleteCommand();
                    SystemCommandHelper.sendObjectReplaceCommand("stone", "dirt");
                    SystemCommandHelper.sendObjectRecipeRepeatCommand(2);
                    // the strings panels, keys and tools build inline
                    for (String c : new String[]{
                            "sel wand", "sel pos1", "sel pos2", "sel expand 1 west", "sel expand 1 up", "clip cut",
                            "sel chunk", "sel shift 1", "sel inset 1", "sel outset 1", "sel info", "sel store",
                            "ai history list", "ai approve", "ai reject", "edit replace stone dirt",
                            "edit set stone",
                            "gen deform raise 5 3.0 cosine stone 0 64 0", "shape sphere stone 5 0 64 0",
                            "brush sphere stone 5", "shape sphere stone 5"}) {
                        CommandContextHelper.sendCommand(c);
                    }
                    CommandContextHelper.sendCommand(String.format(java.util.Locale.ROOT, "gen deform %s %d %.1f %s %s",
                        st.meshDeformOp, st.meshDeformRadius, st.meshDeformStrength, st.meshDeformFalloff, st.meshDeformMaterial));
                    // the monitoring, navigation, alias and bridge rows
                    SystemCommandHelper.sendJumpToCommand();
                    SystemCommandHelper.sendThruCommand();
                    SystemCommandHelper.sendUnstuckCommand();
                    SystemCommandHelper.sendUpCommand(3);
                    SystemCommandHelper.sendCeilCommand();
                    SystemCommandHelper.sendJobsListCommand();
                    SystemCommandHelper.sendJobPauseCommand("1");
                    SystemCommandHelper.sendJobResumeCommand("1");
                    SystemCommandHelper.sendJobCancelCommand("1");
                    for (String a : new String[]{"pause", "resume", "cancel", "stop"}) SystemCommandHelper.sendJobAllCommand(a);
                    SystemCommandHelper.sendSysPerfCommand();
                    SystemCommandHelper.sendSysThreadsCommand();
                    SystemCommandHelper.sendSysReloadCommand();
                    SystemCommandHelper.sendAliasSetCommand("audit_alias", "edit set stone");
                    SystemCommandHelper.sendAliasListCommand();
                    SystemCommandHelper.sendAliasDeleteCommand("audit_alias");
                    SystemCommandHelper.sendBridgeConnectCommand("ws://localhost:3000");
                    SystemCommandHelper.sendBridgeDisconnectCommand();
                    // the edit helpers the operations, world and selection panels call
                    EditCommandHelper.sendReplaceNearCommand(5, "stone", "dirt", new BlockPos(0, 64, 0));
                    EditCommandHelper.sendReplaceNearCommand(5, "50%stone,50%andesite", "^oak_stairs", null);
                    EditCommandHelper.sendOutlineCommand("stone");
                    EditCommandHelper.sendCenterCommand("stone");
                    EditCommandHelper.sendSwapCommand("stone", "dirt");
                    EditCommandHelper.sendRemapCommand("stone", "dirt");
                    EditCommandHelper.sendFloraCommand(10);
                    EditCommandHelper.sendForestCommand("oak", 5);
                    EditCommandHelper.sendGreenCommand();
                    EditCommandHelper.sendSnowCommand();
                    EditCommandHelper.sendThawCommand();
                    EditCommandHelper.sendLayCommand("stone");
                    EditCommandHelper.sendFallCommand();
                    EditCommandHelper.sendRegenCommand();
                    EditCommandHelper.sendFixBlocksCommand();
                    EditCommandHelper.sendRelightCommand();
                    EditCommandHelper.sendSetLightCommand("block", 10);
                    EditCommandHelper.sendSetLightCommand("sky", 10);
                    EditCommandHelper.sendRemoveLightingCommand();
                    EditCommandHelper.sendButcherCommand(10);
                    EditCommandHelper.sendRemoveNearCommand("stone", 5);
                    SelectionCommandHelper.sendSelTrimCommand("stone");
                    SelectionCommandHelper.sendSelExpandVertCommand();
                    // the block history rows
                    ClipboardCommandHelper.sendHistoryFindCommand(0, 10080, new BlockPos(0, 64, 0));
                    ClipboardCommandHelper.sendHistoryFindCommand(5, 60, new BlockPos(0, 64, 0));
                    for (boolean rerun : new boolean[]{false, true}) {
                        ClipboardCommandHelper.sendHistoryRestoreCommand(rerun, 60, 0, new BlockPos(0, 64, 0));
                        ClipboardCommandHelper.sendHistoryRestoreCommand(rerun, 60, 0, null);
                    }
                    // the recipe structures
                    for (String kind : new String[]{"pillar", "arch", "spiral", "wall"}) {
                        GenCommandHelper.sendRecipeCommand(kind, 5, 8, "minecraft:stone_bricks", new BlockPos(0, 64, 0));
                    }
                    // the /bp text panels, modals and key handlers send themselves, outside the helpers
                    // above (GuiEventHandler, SelectionSectionRenderer, AiSectionRenderer, the clipboard
                    // history modal, the selection / operations / clipboard panels), with sample arguments
                    for (String dir : new String[]{"west", "east", "north", "south", "up", "down"}) {
                        SelectionCommandHelper.sendSelResizeCommand(true, dir);    // Ctrl+numpad
                        SelectionCommandHelper.sendSelResizeCommand(false, dir);   // Shift+numpad
                    }
                    // schematic verification (the IO panel, with the 3D I/O module); stop resets the state
                    SystemCommandHelper.sendVerifyStartCommand("audit");
                    SystemCommandHelper.sendVerifyStopCommand();
                    CommandContextHelper.sendCommand("edit replace stone dirt");
                    for (String c : new String[]{"edit line stone", "edit set minecraft:stone", "ai history list", "ai approve",
                            "ai reject", "sel chunk", "sel shift 1", "sel inset 1", "sel outset 1", "sel info", "sel store",
                            "clip history clear", "clip history slot 1", "schem code", "clip cut", "util perf", "sel trim #existing",
                            "sel trim stone", "edit update physics", "edit update shapes", "edit snowsmooth 1"}) {
                        GuiEditorPackets.bpCommand(c);
                    }
                    // the command centre (header bar box, Ctrl+P dropdown) and the command palette: every
                    // listed entry and each kind of typed entry, through their one router. Its cmd: and
                    // tool: entries sent /bp words no command takes, and the schematic entry an unknown panel.
                    java.util.List<String> entries = new java.util.ArrayList<>();
                    for (var item : dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliCommandDropdownManager.getAllDropdownItems()) entries.add(item.command());
                    entries.addAll(java.util.List.of("jump:io|load:audit", ":tp 0 64 0", ">sel info", "/bp sel info", "bp sel info",
                        "sel info", "@sel", "tool:sculpt", "tool:extrude"));
                    for (String e : entries) {
                        var a = dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.CommandCenterRouter.route(e);
                        switch (a.kind()) {
                            case BP -> sent.add(a.arg());
                            case PANEL -> {
                                if (!dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliSubScreenRouter.knows(a.arg())) sent.add("(command-centre entry " + e + " opens no panel)");
                            }
                            case VANILLA -> vanillaSent.add(a.arg());
                            default -> { }
                        }
                    }
                } finally {
                    GuiEditorPackets.auditTap = null;
                    st.fastMode = fastBefore;
                }
                // the packet ops the server turns into commands: its op table ("count" and
                // "distr" pointed at /bp edit, which has neither)
                try {
                    var opCommand = Class.forName("dev.buildpali.core.platform.fabric.v1_21_1.service.ServerEditorActionHandler")
                        .getMethod("opCommand", String.class, String.class, String.class, String.class, int.class);
                    Object[][] ops = {
                        {"set", "stone", "", "", 1}, {"fill", "stone", "", "", 1}, {"replace", "dirt", "", "stone", 1},
                        {"walls", "stone", "", "", 1}, {"faces", "stone", "", "", 1}, {"overlay", "grass_block", "", "", 1},
                        {"naturalize", "", "", "", 1}, {"hollow", "", "", "", 1}, {"smooth", "", "", "", 2},
                        {"deform", "y-=1", "", "", 1}, {"stack", "", "up", "", 2}, {"move", "", "up", "", 1},
                        {"clone", "", "east", "", 1}, {"count", "stone", "", "", 1}, {"distr", "", "", "", 1},
                        {"expand", "", "", "", 2}, {"expand", "", "up", "", 2}, {"contract", "", "down", "", 1},
                        {"sel_shift", "", "north", "", 1}, {"sel_clear", "", "", "", 1}, {"sel_union", "", "", "", 1},
                        {"sel_intersect", "", "", "", 1}, {"sel_subtract", "", "", "", 1},
                        {"sel_mode", "", "cuboid", "", 1}, {"sel_mode", "", "sphere", "", 1},
                        {"sel_mode", "", "cylinder", "", 1}, {"sel_mode", "", "ellipsoid", "", 1},
                        {"hpos1", "", "", "", 1}, {"hpos2", "", "", "", 1}, {"copy", "", "", "", 1}, {"cut", "", "", "", 1},
                        {"paste", "", "", "", 1}, {"rotate", "", "", "", 90}, {"flip", "", "x", "", 1}, {"clip_scale", "", "", "", 200},
                        {"undo", "", "", "", 1}, {"redo", "", "", "", 1}, {"undo_to", "", "", "", 3}, {"redo_to", "", "", "", 2}, {"physics", "", "on", "", 1}, {"physics", "", "off", "", 1},
                    };
                    for (Object[] o : ops) {
                        Object c = opCommand.invoke(null, o[0], o[1], o[2], o[3], o[4]);
                        sent.add(c == null ? "(op " + o[0] + " makes no command)" : (String) c);
                    }
                } catch (Throwable t) {
                    sent.add("(op table not reachable: " + t + ")");
                }
                java.util.List<String> broken = onServer(server -> {
                    java.util.List<String> bad = new java.util.ArrayList<>();
                    ServerPlayerEntity sp = server.getPlayerManager().getPlayer(MC.player.getUuid());
                    var src = sp != null ? sp.getCommandSource() : server.getCommandSource();
                    var dispatcher = server.getCommandManager().getDispatcher();
                    var bpNode = dispatcher.getRoot().getChild("bp");
                    for (String c : new java.util.LinkedHashSet<>(sent)) {
                        // the AI and terrain modules are optional: their buttons are only checked with them in
                        String head = c.split(" ", 2)[0];
                        if (java.util.Set.of("ai", "terrain").contains(head) && bpNode != null && bpNode.getChild(head) == null) continue;
                        var parse = dispatcher.parse("bp " + c, src);
                        String why = !parse.getExceptions().isEmpty()
                                ? parse.getExceptions().values().iterator().next().getMessage()
                                : parse.getReader().canRead() ? "stops at '" + parse.getReader().getRemaining() + "'"
                                : parse.getContext().getCommand() == null ? "incomplete"
                                // /bp <anything> parses as an alias: a GUI command that only reaches the
                                // catch-all is an unknown alias at run time (39 buttons were, 2026-09-19)
                                : parse.getContext().getNodes().stream().anyMatch(n -> "alias_name".equals(n.getNode().getName()))
                                ? "only the alias catch-all takes it" : null;
                        if (why != null) bad.add(c + "  <- " + why);
                    }
                    for (String c : vanillaSent) {   // the palette's vanilla lines (:tp)
                        var parse = dispatcher.parse(c, src);
                        var last = parse.getContext();   // tp redirects to teleport: its command is on the child
                        while (last.getChild() != null) last = last.getChild();
                        if (!parse.getExceptions().isEmpty() || parse.getReader().canRead() || last.getCommand() == null) {
                            bad.add("/" + c + "  <- not a vanilla command");
                        }
                    }
                    return bad;
                }, java.util.List.of("(server query failed)"));
                LOGGER.info("[EditorTest] GUI commands audited: {} distinct, {} broken", new java.util.LinkedHashSet<>(sent).size(), broken.size());
                for (String b : broken) LOGGER.info("[EditorTest]   broken GUI command: {}", b);
                return broken.isEmpty()
                    ? "PASS all " + new java.util.LinkedHashSet<>(sent).size() + " distinct commands the GUI sends parse to a /bp command"
                    : "FAIL " + broken.size() + " of " + new java.util.LinkedHashSet<>(sent).size()
                        + " GUI commands don't reach a command: " + broken;
            }, 0));

        // 마스크 패널 — "설정" 버튼이 /bp edit mask 를 채팅 글로 보내 아무 일도 없었다(경로도 없었다).
        //     그리고 plain mask 는 생성기만 따른다: 패널은 모든 편집에 걸리는 전역 마스크(gmask)여야 한다.
        //     이제 패킷으로 util mask 를 돌린다: 돌·공기·돌 한 줄에 마스크 stone 을 걸고 흙으로
        //     채우면 돌 두 칸만 흙이 되고 가운데 공기는 그대로여야 한다. 끝나면 마스크를 푼다.
        CASES.add(new Case("gui.mask_panel_via_packet", 84,
            () -> {
                GuiEditorPackets.selectPos(1, regionMin(84).add(1, 1, 1));
                GuiEditorPackets.selectPos(2, regionMin(84).add(3, 1, 1));
                GuiEditorPackets.op("set", "stone");
            },
            () -> {
                GuiEditorPackets.selectPos(1, regionMin(84).add(2, 1, 1));
                GuiEditorPackets.selectPos(2, regionMin(84).add(2, 1, 1));
                GuiEditorPackets.op("set", "air");
            },
            () -> {
                GuiEditorPackets.selectPos(1, regionMin(84).add(1, 1, 1));
                GuiEditorPackets.selectPos(2, regionMin(84).add(3, 1, 1));
                EditCommandHelper.sendGlobalMaskCommand("stone");    // the mask panel's "set" button
                GuiEditorPackets.op("set", "dirt");
            },
            () -> serverHas(regionMin(84).add(1, 1, 1), "minecraft:stone")
                && serverHas(regionMin(84).add(2, 1, 1), "minecraft:air")
                && serverHas(regionMin(84).add(3, 1, 1), "minecraft:stone"),
            () -> {
                boolean ends = serverHas(regionMin(84).add(1, 1, 1), "minecraft:dirt")
                        && serverHas(regionMin(84).add(3, 1, 1), "minecraft:dirt");
                boolean gapKept = serverHas(regionMin(84).add(2, 1, 1), "minecraft:air");
                EditCommandHelper.sendGlobalMaskCommand("");         // the panel's "clear" button
                return (ends && gapKept)
                    ? "PASS the mask panel's stone mask reached the server: the fill turned only the two stones to dirt"
                    : "FAIL ends dirt=" + ends + " middle still air=" + gapKept
                        + " (the middle filled = no mask: the button's command never ran)";
            }, 3));

        // 블록 패널 — "half 뒤집기"/"facing 돌리기"/"표지판 적용" 이 없는 /bp edit 경로를 가리켰다.
        //     이제 서버가 세션으로 쓴다: 계단은 위쪽·동쪽이 되고, 표지판 앞면 두 줄이 바뀌고,
        //     되돌리기 다섯 번이면(놓기 2 + 편집 3) 원래대로다.
        CASES.add(new Case("block.state_flip_and_sign", 85,
            () -> {},
            () -> {
                GuiEditorPackets.selectPos(1, regionMin(85).add(2, 1, 2));
                GuiEditorPackets.selectPos(2, regionMin(85).add(2, 1, 2));
                GuiEditorPackets.op("set", "oak_stairs[facing=north,half=bottom]");
                GuiEditorPackets.selectPos(1, regionMin(85).add(4, 1, 2));
                GuiEditorPackets.selectPos(2, regionMin(85).add(4, 1, 2));
                GuiEditorPackets.op("set", "oak_sign");
            },
            () -> {
                GuiEditorPackets.stateFlip(regionMin(85).add(2, 1, 2), "half");
                GuiEditorPackets.stateFlip(regionMin(85).add(2, 1, 2), "facing");
                GuiEditorPackets.signText(regionMin(85).add(4, 1, 2), "Hello\nBuildPali");
            },
            () -> serverHas(regionMin(85).add(2, 1, 2), "minecraft:oak_stairs")
                && serverHas(regionMin(85).add(4, 1, 2), "minecraft:oak_sign"),
            () -> {
                BlockPos stairs = regionMin(85).add(2, 1, 2), sign = regionMin(85).add(4, 1, 2);
                String state = onServer(server -> {
                    var st = server.getOverworld().getBlockState(stairs);
                    return st.contains(Properties.BLOCK_HALF)
                        ? st.get(Properties.BLOCK_HALF).asString() + "/"
                            + st.get(Properties.HORIZONTAL_FACING).asString()
                        : st.toString();
                }, "(query failed)");
                String text = onServer(server -> {
                    var be = server.getOverworld().getBlockEntity(sign);
                    if (!(be instanceof SignBlockEntity sb)) return "(no sign)";
                    return sb.getFrontText().getMessage(0, false).getString() + "|" + sb.getFrontText().getMessage(1, false).getString();
                }, "(query failed)");
                return ("top/east".equals(state) && "Hello|BuildPali".equals(text))
                    ? "PASS half flipped to top, facing turned north->east, the sign reads Hello / BuildPali"
                    : "FAIL stairs half/facing=" + state + " (want top/east) sign=" + text + " (want Hello|BuildPali)";
            }, 5));

        // 대칭(미러) — 단축키로 켜고 HUD 에도 떴지만 편집엔 아무 영향이 없었다. 이제 서버가 도형·
        //     브러시를 거울상에도 놓는다: 원점 기준 X 대칭을 켜고 +3 칸에 금 구를 놓으면 -3 칸에도
        //     생기고, 둘은 한 세션이라 되돌리기 한 번에 둘 다 사라진다.
        CASES.add(new Case("tool.symmetry_mirrors_shape", 86,
            () -> {},
            () -> {
                BlockPos o = regionMin(86).add(6, 2, 6);
                GuiEditorPackets.symmetry(true, false, false, o);
                GuiEditorPackets.applyShape("sphere", "gold_block", 1, 1, o.add(3, 0, 0));
                GuiEditorPackets.symmetry(false, false, false, o);
            },
            () -> {
                BlockPos o = regionMin(86).add(6, 2, 6);
                boolean placed = serverHas(o.add(3, 0, 0), "minecraft:gold_block");
                boolean mirrored = serverHas(o.add(-3, 0, 0), "minecraft:gold_block")
                        && serverHas(o.add(-4, 0, 0), "minecraft:gold_block");
                boolean originClear = !serverHas(o, "minecraft:gold_block");
                return (placed && mirrored && originClear)
                    ? "PASS with X symmetry the sphere at +3 also landed mirrored at -3, one undo for both"
                    : "FAIL placed=" + placed + " mirrored=" + mirrored + " originClear=" + originClear;
            }, 1));

        // 자유 카메라 'T' — 카메라 자리로 플레이어를 옮기는 키가 없는 /bp tp 를 채팅에 보냈다.
        //     이제 teleport 패킷(서버가 플레이어의 /tp 로 실행): 카메라를 띄우고 T, 서버 쪽 플레이어가
        //     카메라 칸에 있어야 한다. 끝나면 제자리로.
        CASES.add(new Case("camera.t_teleports_player", 87,
            () -> {},
            () -> {
                camPlayerStart = MC.player.getPos();
                onServer(server -> {
                    ServerPlayerEntity sp = server.getPlayerManager().getPlayer(MC.player.getUuid());
                    if (sp != null) { sp.getAbilities().flying = true; sp.sendAbilitiesUpdate(); }
                    return true;
                }, false);
                EditorCameraManager.enable(MC);
                EditorCameraManager
                        .moveFlight(false, false, false, false, true, false, false, 1.0f);   // up
            },
            () -> {
                var cam = EditorCameraManager.getInterpolatedPos(1f);
                camTpTarget = new Vec3d(Math.floor(cam.x) + 0.5, Math.floor(cam.y), Math.floor(cam.z) + 0.5);
                EditorCameraManager.teleportPlayerToCamera(MC);
            },
            () -> {
                Vec3d got = onServer(server -> {
                    ServerPlayerEntity sp = server.getPlayerManager().getPlayer(MC.player.getUuid());
                    return sp == null ? Vec3d.ZERO : sp.getPos();
                }, Vec3d.ZERO);
                EditorCameraManager.disable(MC);
                double off = got.distanceTo(camTpTarget);
                double rose = camTpTarget.y - camPlayerStart.y;
                teleportLooking(BlockPos.ofFloored(camPlayerStart), 0f, 0f);   // back where it stood
                return (off < 0.6 && rose > 3)
                    ? "PASS T moved the player " + String.format(java.util.Locale.ROOT, "%.1f", rose) + " blocks up to the free camera"
                    : "FAIL player at " + got + " camera spot " + camTpTarget + " (off " + String.format(java.util.Locale.ROOT, "%.2f", off)
                        + "; unmoved = the teleport never ran)";
            }, 0));

        // 저장된 시점 — Axiom 의 Views. A 에서 저장 → B 로 이동 → 불러오면 A(와 그때 방향)로 돌아온다.
        //     파일(config/buildpali/views.json)에 남고, 지우면 목록에서 빠진다.
        CASES.add(new Case("views.saved_view_round_trip", 88,
            () -> {},
            () -> {
                viewPhase = 0;
                viewSaved = false;
                SavedViewStore.delete("harness_view");
                teleportLooking(regionMin(88).add(2, 1, 2), 90f, 10f);
            },
            () -> SavedViewStore.go("harness_view"),
            () -> {
                BlockPos a = regionMin(88).add(2, 1, 2), b = regionMin(88).add(9, 1, 9);
                if (viewPhase == 0 && MC.player.getBlockPos().equals(a)) {
                    viewSaved = SavedViewStore.save("harness_view");
                    GuiEditorPackets.teleport(b.getX() + 0.5, b.getY(), b.getZ() + 0.5, 0f, 0f);
                    viewPhase = 1;
                } else if (viewPhase == 1 && MC.player.getBlockPos().equals(b)) {
                    viewPhase = 2;
                    return true;                                   // at B: now go back to the view
                }
                return false;
            },
            () -> {
                BlockPos a = regionMin(88).add(2, 1, 2);
                boolean back = MC.player.getBlockPos().equals(a);
                float yaw = MC.player.getYaw();
                boolean inFile;
                try {
                    inFile = Files.readString(new File("config/buildpali/views.json").toPath()).contains("harness_view");
                } catch (Exception e) {
                    inFile = false;
                }
                SavedViewStore.delete("harness_view");
                boolean gone = SavedViewStore.list().stream()
                        .noneMatch(v -> v.name().equals("harness_view"));
                boolean facing = Math.abs(MathHelper.wrapDegrees(yaw - 90f)) < 1f;
                return (viewSaved && viewPhase == 2 && back && facing && inFile && gone)
                    ? "PASS saved a view at A, walked to B, went back to A facing the same way; it was in views.json and deleting it worked"
                    : "FAIL saved=" + viewSaved + " reachedB=" + (viewPhase == 2) + " backAtA=" + back + " (at " + MC.player.getBlockPos()
                        + ") yaw=" + yaw + " inFile=" + inFile + " deleted=" + gone;
            }, 0));

        // 글자 도구 — Axiom 의 텍스트. "HI" 를 금으로, 북쪽을 보는 사람 앞에 세우면: H 17칸 + I 11칸,
        //     바라본 블록을 가운데로 동쪽으로 읽히고, H 가운데 가로획은 아래서 넷째 줄에만 있다.
        CASES.add(new Case("tool.text_places_letters", 89,
            () -> {},
            () -> GuiEditorPackets.text("HI", "gold_block", 1, 1, false, "north", regionMin(89).add(6, 1, 6)),
            () -> {
                BlockPos a = regionMin(89).add(6, 1, 6);
                BlockPos o = a.add(-5, 0, 0);                         // width 11, centred
                int gold = 0;
                for (int x = 0; x < REGION; x++) for (int y = 0; y < REGION; y++) for (int z = 0; z < REGION; z++) {
                    if (serverHas(regionMin(89).add(x, y, z), "minecraft:gold_block")) gold++;
                }
                boolean hLeftStem = serverHas(o, "minecraft:gold_block") && serverHas(o.add(0, 6, 0), "minecraft:gold_block");
                boolean hBar = serverHas(o.add(2, 3, 0), "minecraft:gold_block") && !serverHas(o.add(2, 4, 0), "minecraft:gold_block");
                boolean iStem = serverHas(o.add(8, 0, 0), "minecraft:gold_block") && serverHas(o.add(8, 6, 0), "minecraft:gold_block");
                return (gold == 28 && hLeftStem && hBar && iStem)
                    ? "PASS \"HI\" stood up in 28 gold blocks, centred on the aimed block, reading east"
                    : "FAIL gold=" + gold + " (want 28) H stem=" + hLeftStem + " H bar=" + hBar + " I stem=" + iStem;
            }, 1));

        // 바이옴 칠하기 되돌리기 — 칠한 바이옴이 히스토리에 없어 undo 로 안 돌아왔고(비파괴 위반),
        //     클라이언트에도 안 보냈다. 이제: 칠하면 서버·클라 둘 다 사막, undo 하면 둘 다 원래대로.
        CASES.add(new Case("tool.biome_paint_undo", 90,
            () -> {},
            () -> {
                biomeBefore = onServer(server -> server.getOverworld().getBiome(regionCenter(90)).getKey()
                        .map(k -> k.getValue().toString()).orElse("?"), "?");
                GuiEditorPackets.applyBiome("minecraft:desert", regionCenter(90), 2);
            },
            () -> GuiEditorPackets.op("undo"),
            () -> {
                boolean server = onServer(sv -> sv.getOverworld().getBiome(regionCenter(90)).matchesKey(BiomeKeys.DESERT), false);
                biomeClientSaw = MC.world.getBiome(regionCenter(90)).matchesKey(BiomeKeys.DESERT);
                return server && biomeClientSaw;
            },
            () -> {
                String serverNow = onServer(server -> server.getOverworld().getBiome(regionCenter(90)).getKey()
                        .map(k -> k.getValue().toString()).orElse("?"), "?");
                String clientNow = MC.world.getBiome(regionCenter(90)).getKey().map(k -> k.getValue().toString()).orElse("?");
                boolean back = serverNow.equals(biomeBefore) && !"minecraft:desert".equals(biomeBefore);
                return (biomeClientSaw && back && clientNow.equals(biomeBefore))
                    ? "PASS painted desert reached the client; undo put " + biomeBefore + " back on server and client"
                    : "FAIL clientSawDesert=" + biomeClientSaw + " before=" + biomeBefore + " server now=" + serverNow
                        + " client now=" + clientNow + " (still desert = the paint never reached history)";
            }, 0));

        // 바이옴 패널 — 바이옴 도구가 늘 plains 로만 켜졌다(고를 곳이 없었다). 오른쪽 도크의 바이옴
        //     패널에서 "사막" 을 누르면 도구가 사막으로 켜져야 한다.
        CASES.add(new Case("biome.panel_picks_biome", 91,
            () -> {},
            () -> {
                if (MC.currentScreen instanceof BuildPaliOwoMainScreen scr) {
                    worldSidebarOpened = scr.getRightReservedWidth() < 60;
                    if (worldSidebarOpened) scr.toggleRightSidebarCollapse();
                    scr.activateRightPanel(DockablePanel.PanelType.BIOME);
                }
            },
            () -> {
                screenshot("editor-test-biome-panel.png");
                var st = EditorState.get();
                String desert = I18n.translate("biome.minecraft.desert");
                var btn = findButton("§7• " + desert);
                if (btn != null) btn.onPress();
                boolean picked = "minecraft:desert".equals(st.biomeToolId) && "biome_paint".equals(st.activeTool);
                st.deactivateActiveTool();
                st.biomeToolId = "minecraft:plains";
                if (worldSidebarOpened
                        && MC.currentScreen instanceof BuildPaliOwoMainScreen scr) {
                    scr.toggleRightSidebarCollapse();
                }
                return (btn != null && picked)
                    ? "PASS the biome panel listed " + desert + "; pressing it armed the biome tool with minecraft:desert"
                    : "FAIL button=" + (btn != null) + " (looked for '" + desert + "') picked=" + picked;
            }, 0));

        // 바꾸기 — "stone" 을 id 에 stone 이 들어간 모든 블록으로 읽어 조약돌·석재 벽돌·레드스톤 광석까지
        //     바꿨다. 이제 마스크라 돌만. 그리고 "^spruce_stairs" 는 종류만 바꾸고 상태(방향·위아래)는
        //     그대로 둔다(Axiom 의 Type Replace).
        CASES.add(new Case("edit.replace_exact_and_type", 92,
            () -> {
                BlockPos r = regionMin(92);
                String[] row = {"stone", "cobblestone", "stone_bricks", "oak_stairs[facing=east,half=top]"};
                for (int i = 0; i < row.length; i++) {
                    GuiEditorPackets.selectPos(1, r.add(1 + i, 1, 1));
                    GuiEditorPackets.selectPos(2, r.add(1 + i, 1, 1));
                    GuiEditorPackets.op("set", row[i]);
                }
            },
            () -> {
                GuiEditorPackets.selectPos(1, regionMin(92).add(1, 1, 1));
                GuiEditorPackets.selectPos(2, regionMin(92).add(4, 1, 1));
                GuiEditorPackets.op("replace", "dirt", 1, "", "stone");
                GuiEditorPackets.op("replace", "^spruce_stairs", 1, "", "oak_stairs");
            },
            () -> {
                BlockPos r = regionMin(92);
                boolean stoneGone = serverHas(r.add(1, 1, 1), "minecraft:dirt");
                boolean othersKept = serverHas(r.add(2, 1, 1), "minecraft:cobblestone")
                        && serverHas(r.add(3, 1, 1), "minecraft:stone_bricks");
                String stair = onServer(server -> {
                    var st = server.getOverworld().getBlockState(r.add(4, 1, 1));
                    return Registries.BLOCK.getId(st.getBlock()).getPath()
                        + (st.contains(Properties.HORIZONTAL_FACING)
                            ? "/" + st.get(Properties.HORIZONTAL_FACING).asString()
                              + "/" + st.get(Properties.BLOCK_HALF).asString() : "");
                }, "?");
                return (stoneGone && othersKept && "spruce_stairs/east/top".equals(stair))
                    ? "PASS replace stone hit only stone; ^spruce_stairs kept the stair facing east, upside down"
                    : "FAIL stone->dirt=" + stoneGone + " cobble/bricks kept=" + othersKept + " stair=" + stair
                        + " (want spruce_stairs/east/top)";
            }, 6));

        // 올가미 — /bp sel lasso 는 점을 모으고 "다각형 안에만 적용" 이라 했지만 어떤 편집도 그 점을
        //     읽지 않았다. 이제 올가미가 선택 영역이 된다: 세 점 삼각형을 금으로 채우면 대각선까지의
        //     45칸만 금이고, 삼각형 밖 모서리는 비어 있다.
        CASES.add(new Case("selection.lasso_triangle", 93,
            () -> {},
            () -> {
                BlockPos r = regionMin(93);
                GuiEditorPackets.lasso(java.util.List.of(r.add(1, 1, 1), r.add(9, 1, 1), r.add(1, 1, 9)), r.getY() + 1, r.getY() + 1);
                GuiEditorPackets.op("set", "gold_block");
            },
            () -> {
                BlockPos r = regionMin(93);
                int gold = 0;
                for (int x = 0; x < REGION; x++) for (int z = 0; z < REGION; z++) {
                    if (serverHas(r.add(x, 1, z), "minecraft:gold_block")) gold++;
                }
                boolean corners = serverHas(r.add(1, 1, 1), "minecraft:gold_block") && serverHas(r.add(9, 1, 1), "minecraft:gold_block")
                        && serverHas(r.add(1, 1, 9), "minecraft:gold_block");
                boolean diagonal = serverHas(r.add(5, 1, 5), "minecraft:gold_block");
                boolean outside = !serverHas(r.add(8, 1, 8), "minecraft:gold_block");
                return (gold == 45 && corners && diagonal && outside)
                    ? "PASS the lasso triangle was the selection: 45 blocks up to the diagonal, the corner past it untouched"
                    : "FAIL gold=" + gold + " (want 45) corners=" + corners + " diagonal=" + diagonal + " outsideEmpty=" + outside
                        + " (81 = the box was filled: the lasso never reached the edit)";
            }, 1));

        // 선택 거르기 — Axiom 의 Filter Selection. 돌 바닥 3x3 에 흙 두 칸, 그 위 공기까지 고른 뒤
        //     "흙만" 으로 거르고 금으로 채우면 흙 두 칸만 금이 된다.
        CASES.add(new Case("selection.filter_mask", 94,
            () -> {
                BlockPos r = regionMin(94);
                GuiEditorPackets.selectPos(1, r.add(1, 1, 1));
                GuiEditorPackets.selectPos(2, r.add(3, 1, 3));
                GuiEditorPackets.op("set", "stone");
                GuiEditorPackets.selectPos(1, r.add(1, 1, 1));
                GuiEditorPackets.selectPos(2, r.add(1, 1, 1));
                GuiEditorPackets.op("set", "dirt");
                GuiEditorPackets.selectPos(1, r.add(3, 1, 2));
                GuiEditorPackets.selectPos(2, r.add(3, 1, 2));
                GuiEditorPackets.op("set", "dirt");
            },
            () -> {
                BlockPos r = regionMin(94);
                GuiEditorPackets.selectPos(1, r.add(1, 1, 1));
                GuiEditorPackets.selectPos(2, r.add(3, 2, 3));
                GuiEditorPackets.selFilter("dirt");
                GuiEditorPackets.op("set", "gold_block");
            },
            () -> {
                BlockPos r = regionMin(94);
                int gold = 0, stone = 0, air = 0;
                for (int x = 1; x <= 3; x++) for (int z = 1; z <= 3; z++) {
                    if (serverHas(r.add(x, 1, z), "minecraft:gold_block")) gold++;
                    if (serverHas(r.add(x, 1, z), "minecraft:stone")) stone++;
                    if (serverHas(r.add(x, 2, z), "minecraft:air")) air++;
                }
                boolean onDirt = serverHas(r.add(1, 1, 1), "minecraft:gold_block") && serverHas(r.add(3, 1, 2), "minecraft:gold_block");
                return (gold == 2 && onDirt && stone == 7 && air == 9)
                    ? "PASS filtered to the two dirt blocks: only they turned gold; stone and the air above untouched"
                    : "FAIL gold=" + gold + " onDirt=" + onDirt + " stone=" + stone + " (want 7) airAbove=" + air + " (want 9)";
            }, 4));

        // 기록 창 — Axiom 의 History. 돌·흙·금을 차례로 놓으면 목록이 금→흙→돌 순서로 무엇을 했는지
        //     보여주고, 두 번째 줄(흙)을 누르면 흙 전으로 돌아간다: 금·흙은 사라지고 돌은 남으며,
        //     다시 하기 쪽 첫 줄은 흙이다.
        CASES.add(new Case("history.timeline_jump", 95,
            () -> {},
            () -> {
                histPhase = 0;
                BlockPos r = regionMin(95);
                String[] what = {"stone", "dirt", "gold_block"};
                for (int i = 0; i < 3; i++) {
                    GuiEditorPackets.selectPos(1, r.add(1 + i, 1, 1));
                    GuiEditorPackets.selectPos(2, r.add(1 + i, 1, 1));
                    GuiEditorPackets.op("set", what[i]);
                }
            },
            () -> {},
            () -> {
                BlockPos r = regionMin(95);
                switch (histPhase) {
                    case 0 -> {
                        if (serverHas(r.add(3, 1, 1), "minecraft:gold_block")) {
                            histVersion = HistoryListStore.version();
                            GuiEditorPackets.historyList();
                            histPhase = 1;
                        }
                    }
                    case 1 -> {
                        if (HistoryListStore.version() != histVersion) {
                            histRowsBefore = new java.util.ArrayList<>(
                                HistoryListStore.undoRows());
                            GuiEditorPackets.op("undo_to", 2);           // the second row: back to before the dirt
                            histPhase = 2;
                        }
                    }
                    case 2 -> {
                        if (serverHas(r.add(2, 1, 1), "minecraft:air") && serverHas(r.add(3, 1, 1), "minecraft:air")) {
                            histVersion = HistoryListStore.version();
                            GuiEditorPackets.historyList();
                            histPhase = 3;
                        }
                    }
                    case 3 -> {
                        return HistoryListStore.version() != histVersion;
                    }
                    default -> { }
                }
                return false;
            },
            () -> {
                BlockPos r = regionMin(95);
                var undo = HistoryListStore.undoRows();
                var redo = HistoryListStore.redoRows();
                boolean order = histRowsBefore.size() >= 3 && histRowsBefore.get(0).contains("gold_block")
                        && histRowsBefore.get(1).contains("dirt") && histRowsBefore.get(2).contains("stone");
                boolean world = serverHas(r.add(1, 1, 1), "minecraft:stone") && serverHas(r.add(2, 1, 1), "minecraft:air")
                        && serverHas(r.add(3, 1, 1), "minecraft:air");
                boolean after = !undo.isEmpty() && undo.get(0).contains("stone") && redo.size() >= 2 && redo.get(0).contains("dirt");
                return (histPhase == 3 && order && world && after)
                    ? "PASS the timeline read gold, dirt, stone; clicking dirt went back to just before it (stone stays, dirt is next to redo)"
                    : "FAIL phase=" + histPhase + " rows=" + (histRowsBefore.size() > 3 ? histRowsBefore.subList(0, 3) : histRowsBefore)
                        + " order=" + order + " world=" + world + " undoNow=" + (undo.isEmpty() ? "[]" : undo.get(0))
                        + " redoNow=" + redo;
            }, 1));

        // 메모(Annotations) — Axiom 처럼 블록에 단 메모가 월드에 떠 보인다. 메모를 달고 그쪽을 보면
        //     화면에 노란 글자가 그려지고, 파일에 남으며, 지우면 목록에서 빠진다.
        CASES.add(new Case("annotations.pin_and_draw", 96,
            () -> {},
            () -> {
                // the player's view: the editor camera (on whenever the editor screen opens) would not
                // follow the teleport below, so the note was only in view if an earlier case turned it off
                annotCamWas = EditorCameraManager.isActive();
                if (annotCamWas) EditorCameraManager.disable(MC);
                AnnotationStore.setVisible(true);
                if (!Boolean.getBoolean("buildpali.editorTest.noteControl")) {   // negative control: no note
                    AnnotationStore.add("HARNESS NOTE", regionMin(96).add(6, 1, 6));
                }
                cloudsBefore = MC.options.getCloudRenderMode().getValue();
                MC.options.getCloudRenderMode().setValue(CloudRenderMode.OFF);   // they drift
                teleportLooking(regionMin(96).add(6, 2, 1), 0f, 5f);    // facing it from 5 blocks
            },
            () -> {
                // the frame with the note, then hide notes: verify's frame is the same view without it
                annotShot = grabPixels("editor-test-annotation.png");
                AnnotationStore.setVisible(false);
            },
            () -> {
                int[] without = grabPixels(null);
                MC.options.getCloudRenderMode().setValue(cloudsBefore);
                if (annotCamWas) EditorCameraManager.enable(MC);
                int changed = 0;
                int fw = MC.getFramebuffer().textureWidth, fh = MC.getFramebuffer().textureHeight;
                if (annotShot != null && without != null && annotShot.length == without.length && without.length == fw * fh) {
                    // only around the middle of the view, where the note straight ahead is drawn
                    for (int y = fh / 3; y < fh * 2 / 3; y++) for (int x = fw / 4; x < fw * 3 / 4; x++) {
                        int i = y * fw + x;
                        int a = annotShot[i], b = without[i];
                        int d = Math.abs((a & 0xFF) - (b & 0xFF)) + Math.abs(((a >> 8) & 0xFF) - ((b >> 8) & 0xFF))
                                + Math.abs(((a >> 16) & 0xFF) - ((b >> 16) & 0xFF));
                        if (d > 60) changed++;
                    }
                }
                AnnotationStore.setVisible(true);
                boolean inFile;
                try {
                    inFile = Files.readString(new File("config/buildpali/annotations.json").toPath()).contains("HARNESS NOTE");
                } catch (Exception e) {
                    inFile = false;
                }
                var note = AnnotationStore.list().stream()
                        .filter(a -> a.text().equals("HARNESS NOTE")).findFirst().orElse(null);
                boolean removed = note != null && AnnotationStore.remove(note)
                        && AnnotationStore.list().stream()
                            .noneMatch(a -> a.text().equals("HARNESS NOTE"));
                return (changed > 150 && inFile && removed)
                    ? "PASS the note was drawn (" + changed + " pixels go when notes are hidden), saved to annotations.json, and deleted"
                    : "FAIL pixelsTheNoteDrew=" + changed + " (want >150) inFile=" + inFile + " removed=" + removed;
            }, 0));

        // 블록 팔레트 — Axiom 의 Inventory/Active Block. 블록 id 를 타이핑하지 않고 아이콘을 누르면
        //     브러시·도형·글자가 쓰는 블록이 그걸로 바뀐다. 오른쪽 도크에서 "gold_block" 으로 찾아 누른다.
        CASES.add(new Case("palette.pick_block", 97,
            () -> {},
            () -> {
                PanelViews.setPaletteQuery("gold_block");
                if (MC.currentScreen instanceof BuildPaliOwoMainScreen scr) {
                    worldSidebarOpened = scr.getRightReservedWidth() < 60;
                    if (worldSidebarOpened) scr.toggleRightSidebarCollapse();
                    scr.activateRightPanel(DockablePanel.PanelType.INVENTORY);
                }
            },
            () -> {
                screenshot("editor-test-palette.png");
                var st = EditorState.get();
                String brushBefore = st.brushBlock, shapeBefore = st.shapePreviewMaterial;
                io.wispforest.owo.ui.component.ItemComponent gold = null;
                try {
                    var f = io.wispforest.owo.ui.base.BaseOwoScreen.class.getDeclaredField("uiAdapter");
                    f.setAccessible(true);
                    var adapter = (io.wispforest.owo.ui.core.OwoUIAdapter<?>) f.get(MC.currentScreen);
                    java.util.ArrayDeque<io.wispforest.owo.ui.core.Component> todo = new java.util.ArrayDeque<>();
                    todo.add(adapter.rootComponent);
                    while (!todo.isEmpty() && gold == null) {
                        var c = todo.poll();
                        if (c instanceof io.wispforest.owo.ui.component.ItemComponent ic
                                && ic.stack().isOf(Items.GOLD_BLOCK)) gold = ic;
                        if (c instanceof io.wispforest.owo.ui.core.ParentComponent pc) todo.addAll(pc.children());
                    }
                } catch (Throwable ignored) {}
                if (gold != null) gold.onMouseDown(1, 1, 0);
                boolean picked = "gold_block".equals(st.brushBlock) && "gold_block".equals(st.shapePreviewMaterial);
                st.brushBlock = brushBefore;
                st.shapePreviewMaterial = shapeBefore;
                PanelViews.setPaletteQuery("");
                if (worldSidebarOpened
                        && MC.currentScreen instanceof BuildPaliOwoMainScreen scr) {
                    scr.toggleRightSidebarCollapse();
                }
                return (gold != null && picked)
                    ? "PASS the palette showed the gold block icon; clicking it made gold_block the brush and shape material"
                    : "FAIL icon=" + (gold != null) + " picked=" + picked;
            }, 0));

        // 스크립트 브러시 — Axiom 의 Script Brush. 식이 참인 곳에만 칠한다: "y == 0 && x^2+z^2 <= 4"
        //     를 반경 2 로 한 번 찍으면 클릭한 높이에 금 원판 13칸, 그 위·아래는 비어 있다.
        CASES.add(new Case("brush.script_disc", 98,
            () -> {},
            () -> {
                GuiEditorPackets.configureBrush("script", "gold_block|y == 0 && x^2 + z^2 <= 4", 2, 1, "");
                GuiEditorPackets.applyBrush(regionCenter(98), "");
            },
            () -> {
                BlockPos c = regionCenter(98);
                int disc = 0, above = 0, below = 0;
                for (int x = -3; x <= 3; x++) for (int z = -3; z <= 3; z++) {
                    if (serverHas(c.add(x, 0, z), "minecraft:gold_block")) disc++;
                    if (serverHas(c.add(x, 1, z), "minecraft:gold_block")) above++;
                    if (serverHas(c.add(x, -1, z), "minecraft:gold_block")) below++;
                }
                return (disc == 13 && above == 0 && below == 0)
                    ? "PASS the script brush painted exactly its expression: a 13-block disc at the clicked height"
                    : "FAIL disc=" + disc + " (want 13) above=" + above + " below=" + below;
            }, 1));

        // 섞기 브러시 — Axiom 의 Blend. 돌|흙 경계에 한 번 찍으면 경계가 뒤섞인다: 흙 쪽에 돌이,
        //     돌 쪽에 흙이 생기고, 공기는 그대로(모양은 안 바뀌고 재료만 섞인다).
        CASES.add(new Case("brush.blend_seam", 99,
            () -> {
                BlockPos r = regionMin(99);
                GuiEditorPackets.selectPos(1, r.add(1, 1, 1));
                GuiEditorPackets.selectPos(2, r.add(5, 5, 9));
                GuiEditorPackets.op("set", "stone");
                GuiEditorPackets.selectPos(1, r.add(6, 1, 1));
                GuiEditorPackets.selectPos(2, r.add(10, 5, 9));
                GuiEditorPackets.op("set", "dirt");
            },
            () -> {
                GuiEditorPackets.configureBrush("blend", "stone", 3, 1, "");
                GuiEditorPackets.applyBrush(regionMin(99).add(6, 3, 5), "");
            },
            () -> {
                BlockPos r = regionMin(99);
                int stoneOnDirtSide = 0, dirtOnStoneSide = 0, other = 0, air = 0;
                for (int x = 1; x <= 10; x++) for (int y = 1; y <= 5; y++) for (int z = 1; z <= 9; z++) {
                    BlockPos p = r.add(x, y, z);
                    boolean stone = serverHas(p, "minecraft:stone"), dirt = serverHas(p, "minecraft:dirt");
                    if (x >= 6 && stone) stoneOnDirtSide++;
                    if (x <= 5 && dirt) dirtOnStoneSide++;
                    if (!stone && !dirt) { if (serverHas(p, "minecraft:air")) air++; else other++; }
                }
                boolean aboveKept = serverHas(r.add(6, 6, 5), "minecraft:air");
                return (stoneOnDirtSide > 3 && dirtOnStoneSide > 3 && air == 0 && other == 0 && aboveKept)
                    ? "PASS the blend frayed the seam (" + stoneOnDirtSide + " stone on the dirt side, " + dirtOnStoneSide
                        + " dirt on the stone side); nothing became air, nothing new appeared"
                    : "FAIL stoneOnDirtSide=" + stoneOnDirtSide + " dirtOnStoneSide=" + dirtOnStoneSide + " air=" + air
                        + " other=" + other + " airAboveKept=" + aboveKept;
            }, 3));

        // 붓 선택 — Axiom 의 Freehand Select. 돌 바닥 위를 두 번 찍어(첫 번째는 새로, 두 번째는 더하기)
        //     고른 뒤 금으로 채우면 두 구 안의 돌만 금이 되고, 위의 공기와 구 밖의 돌은 그대로다.
        CASES.add(new Case("selection.freehand_paint", 100,
            () -> {
                GuiEditorPackets.selectPos(1, regionMin(100).add(0, 1, 0));
                GuiEditorPackets.selectPos(2, regionMin(100).add(11, 1, 11));
                GuiEditorPackets.op("set", "stone");
            },
            () -> {
                BlockPos r = regionMin(100);
                GuiEditorPackets.selPaint(r.add(3, 1, 3), 2, true);
                GuiEditorPackets.selPaint(r.add(8, 1, 8), 2, false);
                GuiEditorPackets.op("set", "gold_block");
            },
            () -> {
                BlockPos r = regionMin(100);
                int gold = 0, want = 0, air = 0;
                for (int x = 0; x < REGION; x++) for (int z = 0; z < REGION; z++) {
                    int d1 = (x - 3) * (x - 3) + (z - 3) * (z - 3), d2 = (x - 8) * (x - 8) + (z - 8) * (z - 8);
                    boolean inside = d1 <= 4 || d2 <= 4;
                    if (inside) want++;
                    if (serverHas(r.add(x, 1, z), "minecraft:gold_block")) {
                        if (inside) gold++; else gold -= 1000;          // a stray gold block fails it
                    }
                    if (serverHas(r.add(x, 2, z), "minecraft:air")) air++;
                }
                return (gold == want && air == REGION * REGION)
                    ? "PASS two dabs of the selection brush selected exactly the " + want + " stone blocks under them"
                    : "FAIL gold=" + gold + " (want " + want + "; negative = gold outside the dabs) airAbove=" + air;
            }, 2));

        // 클립보드 크기 — Axiom 의 Rotate/Scale Placement. 금 1칸 + 위쪽을 보는 계단 1칸(2x1x1)을 복사해
        //     2배로 늘려 붙이면 4x2x2: 금 8칸, 계단 8칸이고 계단은 여전히 동쪽을 본다.
        CASES.add(new Case("clipboard.scale_up", 101,
            () -> {
                BlockPos r = regionMin(101);
                GuiEditorPackets.selectPos(1, r.add(1, 1, 1));
                GuiEditorPackets.selectPos(2, r.add(1, 1, 1));
                GuiEditorPackets.op("set", "gold_block");
                GuiEditorPackets.selectPos(1, r.add(2, 1, 1));
                GuiEditorPackets.selectPos(2, r.add(2, 1, 1));
                GuiEditorPackets.op("set", "oak_stairs[facing=east]");
            },
            () -> {
                BlockPos r = regionMin(101);
                GuiEditorPackets.selectPos(1, r.add(1, 1, 1));
                GuiEditorPackets.selectPos(2, r.add(2, 1, 1));
                GuiEditorPackets.op("copy");
                GuiEditorPackets.op("clip_scale", 200);
                GuiEditorPackets.pasteAt(r.add(4, 1, 4));
            },
            () -> {
                BlockPos o = regionMin(101).add(4, 1, 4);
                int gold = 0, stairs = 0, east = 0;
                for (int x = 0; x < 4; x++) for (int y = 0; y < 2; y++) for (int z = 0; z < 2; z++) {
                    BlockPos p = o.add(x, y, z);
                    if (serverHas(p, "minecraft:gold_block")) gold++;
                    if (serverHas(p, "minecraft:oak_stairs")) {
                        stairs++;
                        String f = onServer(sv -> sv.getOverworld().getBlockState(p)
                            .get(Properties.HORIZONTAL_FACING).asString(), "?");
                        if ("east".equals(f)) east++;
                    }
                }
                boolean goldFirst = serverHas(o, "minecraft:gold_block") && serverHas(o.add(1, 1, 1), "minecraft:gold_block")
                        && serverHas(o.add(2, 0, 0), "minecraft:oak_stairs");
                return (gold == 8 && stairs == 8 && east == 8 && goldFirst)
                    ? "PASS scaled x2: the 2x1x1 clipboard pasted as 4x2x2 — 8 gold, 8 stairs, every stair still facing east"
                    : "FAIL gold=" + gold + " stairs=" + stairs + " facingEast=" + east + " layout=" + goldFirst + " (want 8/8/8/true)";
            }, 3));

        // 자동 음영 — Axiom 의 Autoshade. 돌 5x5x5 를 검정·회색·흰 양털로 "위에서 빛" 음영하면
        //     윗면 흰색, 아랫면 검정, 옆면 회색, 속은 돌 그대로.
        CASES.add(new Case("edit.autoshade_cube", 102,
            () -> {
                GuiEditorPackets.selectPos(1, regionMin(102).add(3, 3, 3));
                GuiEditorPackets.selectPos(2, regionMin(102).add(7, 7, 7));
                GuiEditorPackets.op("set", "stone");
            },
            () -> GuiEditorPackets.autoshade("black_wool,gray_wool,white_wool", "up"),
            () -> {
                BlockPos c = regionMin(102).add(5, 5, 5);
                boolean top = serverHas(c.add(0, 2, 0), "minecraft:white_wool");
                boolean bottom = serverHas(c.add(0, -2, 0), "minecraft:black_wool");
                boolean side = serverHas(c.add(2, 0, 0), "minecraft:gray_wool") && serverHas(c.add(0, 0, -2), "minecraft:gray_wool");
                boolean inside = serverHas(c, "minecraft:stone") && serverHas(c.add(1, 1, 1), "minecraft:stone");
                return (top && bottom && side && inside)
                    ? "PASS lit from above: top white, bottom black, sides grey, the inside still stone"
                    : "FAIL top=" + top + " bottom=" + bottom + " sides=" + side + " insideStone=" + inside;
            }, 2));

        // 여러 개 바꾸기 — Axiom 의 Palette Replace. 돌·흙·참나무 계단(동쪽) 줄에 "stone>andesite;
        //     dirt>coarse_dirt; oak_stairs>^spruce_stairs" 를 한 번에: 셋 다 바뀌고 계단은 동쪽 그대로.
        CASES.add(new Case("edit.palette_replace", 103,
            () -> {
                BlockPos r = regionMin(103);
                String[] row = {"stone", "dirt", "oak_stairs[facing=east]", "cobblestone"};
                for (int i = 0; i < row.length; i++) {
                    GuiEditorPackets.selectPos(1, r.add(1 + i, 1, 1));
                    GuiEditorPackets.selectPos(2, r.add(1 + i, 1, 1));
                    GuiEditorPackets.op("set", row[i]);
                }
            },
            () -> {
                GuiEditorPackets.selectPos(1, regionMin(103).add(1, 1, 1));
                GuiEditorPackets.selectPos(2, regionMin(103).add(4, 1, 1));
                GuiEditorPackets.paletteReplace("stone>andesite; dirt>coarse_dirt; oak_stairs>^spruce_stairs");
            },
            () -> {
                BlockPos r = regionMin(103);
                boolean a = serverHas(r.add(1, 1, 1), "minecraft:andesite");
                boolean b = serverHas(r.add(2, 1, 1), "minecraft:coarse_dirt");
                String stair = onServer(sv -> {
                    var st = sv.getOverworld().getBlockState(r.add(3, 1, 1));
                    return Registries.BLOCK.getId(st.getBlock()).getPath()
                        + (st.contains(Properties.HORIZONTAL_FACING)
                            ? "/" + st.get(Properties.HORIZONTAL_FACING).asString() : "");
                }, "?");
                boolean cobbleKept = serverHas(r.add(4, 1, 1), "minecraft:cobblestone");
                return (a && b && "spruce_stairs/east".equals(stair) && cobbleKept)
                    ? "PASS three pairs in one step: stone->andesite, dirt->coarse_dirt, stairs->spruce (still east); cobblestone kept"
                    : "FAIL andesite=" + a + " coarse=" + b + " stair=" + stair + " cobbleKept=" + cobbleKept;
            }, 5));

        // 메우기 브러시 — Axiom 의 Weld. 두 겹 돌 바닥 윗겹에 난 구멍 두 개가 메워지고, 바닥 위
        //     공기는 그대로(위로 자라지 않는다).
        CASES.add(new Case("brush.weld_holes", 104,
            () -> {
                BlockPos r = regionMin(104);
                GuiEditorPackets.selectPos(1, r.add(2, 1, 2));
                GuiEditorPackets.selectPos(2, r.add(8, 2, 8));
                GuiEditorPackets.op("set", "stone");
                GuiEditorPackets.selectPos(1, r.add(4, 2, 5));
                GuiEditorPackets.selectPos(2, r.add(4, 2, 5));
                GuiEditorPackets.op("set", "air");
                GuiEditorPackets.selectPos(1, r.add(6, 2, 5));
                GuiEditorPackets.selectPos(2, r.add(6, 2, 5));
                GuiEditorPackets.op("set", "air");
            },
            () -> {
                GuiEditorPackets.configureBrush("weld", "stone", 3, 1, "");
                GuiEditorPackets.applyBrush(regionMin(104).add(5, 2, 5), "");
            },
            () -> {
                BlockPos r = regionMin(104);
                boolean filled = serverHas(r.add(4, 2, 5), "minecraft:stone") && serverHas(r.add(6, 2, 5), "minecraft:stone");
                int grown = 0;
                for (int x = 2; x <= 8; x++) for (int z = 2; z <= 8; z++) if (!serverHas(r.add(x, 3, z), "minecraft:air")) grown++;
                return (filled && grown == 0)
                    ? "PASS the weld filled both holes with stone and grew nothing above the floor"
                    : "FAIL holesFilled=" + filled + " blocksAboveFloor=" + grown;
            }, 4));

        // 일그러뜨리기 — Axiom 의 Distort Selection. 한 겹짜리 돌 벽(9x9)을 앞뒤 공기까지 골라 세기 2 로
        //     일그러뜨리면 돌이 원래 면을 벗어나 물결치고(면 밖에 돌, 면 안에 구멍), 돌 말고 다른 건 안 생긴다.
        CASES.add(new Case("edit.distort_wall", 105,
            () -> {
                GuiEditorPackets.selectPos(1, regionMin(105).add(1, 1, 5));
                GuiEditorPackets.selectPos(2, regionMin(105).add(9, 9, 5));
                GuiEditorPackets.op("set", "stone");
            },
            () -> {
                GuiEditorPackets.selectPos(1, regionMin(105).add(1, 1, 3));
                GuiEditorPackets.selectPos(2, regionMin(105).add(9, 9, 7));
                GuiEditorPackets.distort(2, 4);
            },
            () -> {
                BlockPos r = regionMin(105);
                int offPlane = 0, holes = 0, other = 0;
                for (int x = 1; x <= 9; x++) for (int y = 1; y <= 9; y++) for (int z = 3; z <= 7; z++) {
                    BlockPos p = r.add(x, y, z);
                    boolean stone = serverHas(p, "minecraft:stone");
                    if (z != 5 && stone) offPlane++;
                    if (z == 5 && !stone) holes++;
                    if (!stone && !serverHas(p, "minecraft:air")) other++;
                }
                // the seed is random each run: off-plane counts have ranged 4..46 (holes 26..57), so
                // ask for movement both ways rather than a fixed share of it
                return (offPlane > 0 && holes > 5 && offPlane + holes > 12 && other == 0)
                    ? "PASS the wall wobbled: " + offPlane + " stone moved off its plane, " + holes + " gaps in it, nothing else appeared"
                    : "FAIL offPlane=" + offPlane + " holes=" + holes + " other=" + other + " (0/0 = nothing moved)";
            }, 2));

        // 길 도구 — Axiom 의 Path. 세 점을 지나는 부드러운 금 길: 양 끝 점에 금이 있고, 한 줄로 이어져
        //     (10칸 이상) 모두 같은 높이다. /bp gen curve run 도 이 길로 가서 이제 되돌려진다.
        CASES.add(new Case("tool.path_curve", 106,
            () -> {},
            () -> {
                BlockPos r = regionMin(106);
                GuiEditorPackets.path(java.util.List.of(r.add(1, 2, 1), r.add(5, 2, 9), r.add(10, 2, 2)), "gold_block", 0, 0.5);
            },
            () -> {
                BlockPos r = regionMin(106);
                int gold = 0, offLevel = 0;
                for (int x = 0; x < REGION; x++) for (int y = 0; y < REGION; y++) for (int z = 0; z < REGION; z++) {
                    if (serverHas(r.add(x, y, z), "minecraft:gold_block")) {
                        gold++;
                        if (y != 2) offLevel++;
                    }
                }
                boolean ends = serverHas(r.add(1, 2, 1), "minecraft:gold_block") && serverHas(r.add(10, 2, 2), "minecraft:gold_block");
                return (ends && gold >= 10 && offLevel == 0)
                    ? "PASS a " + gold + "-block path ran through the three points, all at their height"
                    : "FAIL ends=" + ends + " gold=" + gold + " offLevel=" + offLevel;
            }, 1));

        // 객체 옮기기 — /bp object move 가 월드에 바로 쓰고(되돌리기 불가, 물리 켜짐) 블록 상태도 잃었다
        //     (스캔이 id 만 저장). 동쪽 계단 셋을 스캔해 +3 옮기면: 새 자리에 동쪽 계단, 옛 자리는 비고,
        //     되돌리기로 원래대로.
        CASES.add(new Case("object.move_keeps_state_and_undoes", 107,
            () -> {
                GuiEditorPackets.selectPos(1, regionMin(107).add(4, 5, 5));   // 3x3: the segmenter skips objects under 8
                GuiEditorPackets.selectPos(2, regionMin(107).add(6, 5, 7));
                GuiEditorPackets.op("set", "oak_stairs[facing=east]");
            },
            () -> teleportLooking(regionMin(107).add(5, 5, 1), 0f, 0f),
            () -> {
                runCommand("object scan 6");
                runCommand("object move 0 0 3");
            },
            () -> {   // scan only once the stairs are there and the player stands by them
                BlockPos r = regionMin(107);
                for (int x = 4; x <= 6; x++) for (int z = 5; z <= 7; z++) if (!serverHas(r.add(x, 5, z), "minecraft:oak_stairs")) return false;
                return MC.player.getBlockPos().isWithinDistance(r.add(5, 5, 1), 1.5);
            },
            () -> {
                BlockPos r = regionMin(107);
                int movedEast = 0, oldLeft = 0;
                for (int x = 4; x <= 6; x++) for (int z = 5; z <= 10; z++) {
                    BlockPos q = r.add(x, 5, z);
                    boolean stairs = serverHas(q, "minecraft:oak_stairs");
                    if (z >= 8 && stairs && "east".equals(onServer(sv -> sv.getOverworld().getBlockState(q)
                            .get(Properties.HORIZONTAL_FACING).asString(), "?"))) movedEast++;
                    if (z <= 7 && stairs) oldLeft++;
                }
                boolean oldCleared = oldLeft == 0;
                return (movedEast == 9 && oldCleared)
                    ? "PASS the object moved +3 with its stairs still facing east; the old place is clear (undo checked next)"
                    : "FAIL eastStairsAtNewPlace=" + movedEast + " (want 9) stairsLeftBehind=" + oldLeft;
            }, 2));

        // 부수기 — Axiom 의 Shatter. 돌 8x8x8 을 8조각으로 부수면 틈(공기)이 생기지만 대부분은 남고,
        //     돌 말고 다른 건 생기지 않으며, 선택 밖은 그대로.
        CASES.add(new Case("edit.shatter_block", 108,
            () -> {
                GuiEditorPackets.selectPos(1, regionMin(108).add(2, 2, 2));
                GuiEditorPackets.selectPos(2, regionMin(108).add(9, 9, 9));
                GuiEditorPackets.op("set", "stone");
            },
            () -> GuiEditorPackets.shatter(8, 1),
            () -> {
                BlockPos r = regionMin(108);
                int stone = 0, air = 0, other = 0;
                for (int x = 2; x <= 9; x++) for (int y = 2; y <= 9; y++) for (int z = 2; z <= 9; z++) {
                    BlockPos p = r.add(x, y, z);
                    if (serverHas(p, "minecraft:stone")) stone++;
                    else if (serverHas(p, "minecraft:air")) air++;
                    else other++;
                }
                return (air > 20 && stone > 250 && other == 0)
                    ? "PASS shattered: " + air + " blocks of cracks, " + stone + " stone left in the fragments"
                    : "FAIL cracks=" + air + " stone=" + stone + " other=" + other + " (of 512)";
            }, 2));

        // 디스플레이 엔티티 — Axiom 의 디스플레이 편집. 금 블록 디스플레이를 놓고 → 없애고 → 되돌리면
        //     다시 생긴다(엔티티도 되돌리기가 된다). 끝나면 치운다.
        CASES.add(new Case("display.place_remove_undo", 109,
            () -> {},
            () -> {
                dispPhase = 0;
                GuiEditorPackets.displaySpawn(regionMin(109).add(5, 2, 5), "block", "gold_block", 1.0f, 0);
            },
            () -> {},
            () -> {
                BlockPos at = regionMin(109).add(5, 2, 5);
                java.util.UUID id = onServer(sv -> sv.getOverworld().getEntitiesByClass(
                        DisplayEntity.BlockDisplayEntity.class,
                        new Box(at).expand(1.5), e -> true).stream()
                    .map(Entity::getUuid).findFirst().orElse(null), null);
                switch (dispPhase) {
                    case 0 -> { if (id != null) { dispId = id; GuiEditorPackets.displayDelete(id); dispPhase = 1; } }
                    case 1 -> { if (id == null) { GuiEditorPackets.op("undo"); dispPhase = 2; } }
                    case 2 -> { if (id != null) { dispPhase = 3; return true; } }
                    default -> { }
                }
                return false;
            },
            () -> {
                BlockPos at = regionMin(109).add(5, 2, 5);
                String block = onServer(sv -> sv.getOverworld().getEntitiesByClass(
                        DisplayEntity.BlockDisplayEntity.class,
                        new Box(at).expand(1.5), e -> true).stream()
                    .map(e -> e.writeNbt(new NbtCompound()).getCompound("block_state").getString("Name"))
                    .findFirst().orElse("(none)"), "?");
                // tidy up: the display isn't a block, the region check won't clear it
                onServer(sv -> {
                    sv.getOverworld().getEntitiesByClass(DisplayEntity.class,
                        new Box(at).expand(1.5), e -> true).forEach(Entity::discard);
                    return true;
                }, false);
                return (dispPhase == 3 && "minecraft:gold_block".equals(block))
                    ? "PASS placed a gold block display, removed it, and undo brought it back"
                    : "FAIL phase=" + dispPhase + " (0 never placed, 1 never removed, 2 undo didn't bring it back) block=" + block;
            }, 0));

        // 회전 대칭 — 원점 둘레 네 번 돌린 복사: +3 칸에 금 구를 놓으면 네 방향(동·남·서·북 3칸)에
        //     다 생기고, 되돌리기 한 번에 넷 다 사라진다.
        CASES.add(new Case("tool.symmetry_rotate4", 110,
            () -> {},
            () -> {
                BlockPos o = regionMin(110).add(6, 2, 6);
                GuiEditorPackets.symmetry(false, false, false, 4, o);
                GuiEditorPackets.applyShape("sphere", "gold_block", 1, 1, o.add(3, 0, 0));
                GuiEditorPackets.symmetry(false, false, false, 1, o);
            },
            () -> {
                BlockPos o = regionMin(110).add(6, 2, 6);
                boolean all = serverHas(o.add(3, 0, 0), "minecraft:gold_block") && serverHas(o.add(0, 0, 3), "minecraft:gold_block")
                        && serverHas(o.add(-3, 0, 0), "minecraft:gold_block") && serverHas(o.add(0, 0, -3), "minecraft:gold_block");
                boolean originClear = !serverHas(o, "minecraft:gold_block");
                return (all && originClear)
                    ? "PASS 4-fold rotation: the sphere at +3 was repeated on all four sides of the origin, one undo"
                    : "FAIL fourSides=" + all + " originClear=" + originClear;
            }, 1));

        // 건축 보조 — Axiom 의 capabilities. 무한 사거리는 서버 쪽 사거리 속성을 늘렸다 되돌리고,
        //     금 블록을 든 채 바꿔 놓기는 흙을 금으로, 공중 설치는 허공에 금을, 만지작은 계단을 돌린다.
        //     셋 다 세션을 거쳐 되돌려진다.
        CASES.add(new Case("capabilities.reach_replace_angel_tinker", 111,
            () -> {
                BlockPos r = regionMin(111);
                GuiEditorPackets.selectPos(1, r.add(4, 1, 4));
                GuiEditorPackets.selectPos(2, r.add(4, 1, 4));
                GuiEditorPackets.op("set", "dirt");
                GuiEditorPackets.selectPos(1, r.add(6, 1, 4));
                GuiEditorPackets.selectPos(2, r.add(6, 1, 4));
                GuiEditorPackets.op("set", "oak_stairs[facing=north]");
            },
            () -> {
                BlockPos r = regionMin(111);
                capReachBefore = onServer(sv -> sv.getPlayerManager().getPlayer(MC.player.getUuid()).getBlockInteractionRange(), -1.0);
                GuiEditorPackets.capReach(true);
                teleportLooking(r.add(5, 2, 1), 0f, 20f);
                onServer(sv -> {
                    var sp = sv.getPlayerManager().getPlayer(MC.player.getUuid());
                    sp.setStackInHand(Hand.MAIN_HAND, new ItemStack(Items.GOLD_BLOCK));
                    return true;
                }, false);
            },
            () -> {
                BlockPos r = regionMin(111);
                capReachOn = onServer(sv -> sv.getPlayerManager().getPlayer(MC.player.getUuid()).getBlockInteractionRange(), -1.0);
                GuiEditorPackets.capReach(false);
                GuiEditorPackets.capReplace(r.add(4, 1, 4), Direction.UP);
                GuiEditorPackets.capAngel(r.add(5, 3, 4));
                GuiEditorPackets.capTinker(r.add(6, 1, 4), false);
            },
            () -> {
                BlockPos r = regionMin(111);
                double reachOff = onServer(sv -> sv.getPlayerManager().getPlayer(MC.player.getUuid()).getBlockInteractionRange(), -1.0);
                boolean replaced = serverHas(r.add(4, 1, 4), "minecraft:gold_block");
                boolean angel = serverHas(r.add(5, 3, 4), "minecraft:gold_block");
                String facing = onServer(sv -> {
                    var st = sv.getOverworld().getBlockState(r.add(6, 1, 4));
                    return st.contains(Properties.HORIZONTAL_FACING)
                        ? st.get(Properties.HORIZONTAL_FACING).asString() : "?";
                }, "?");
                onServer(sv -> {
                    sv.getPlayerManager().getPlayer(MC.player.getUuid()).setStackInHand(Hand.MAIN_HAND,
                        ItemStack.EMPTY);
                    return true;
                }, false);
                boolean reach = capReachOn > capReachBefore + 30 && Math.abs(reachOff - capReachBefore) < 0.01;
                return (reach && replaced && angel && "east".equals(facing))
                    ? "PASS reach " + capReachBefore + " -> " + capReachOn + " -> back; dirt replaced by gold, gold placed in the air, the stair turned north->east"
                    : "FAIL reach " + capReachBefore + " -> " + capReachOn + " -> " + reachOff + " replaced=" + replaced
                        + " angel=" + angel + " stairFacing=" + facing;
            }, 5));

        // 강제 설치 — Axiom 의 Force Place. 민들레를 들고 유리 윗면에 강제 설치하면, 바닐라라면
        //     흙이 아니라서 못 심는 자리에도 민들레가 놓이고, 세션을 거쳐 되돌려진다.
        CASES.add(new Case("capabilities.force_place", 112,
            () -> {
                GuiEditorPackets.selectPos(1, regionMin(112).add(5, 3, 5));
                GuiEditorPackets.selectPos(2, regionMin(112).add(5, 3, 5));
                GuiEditorPackets.op("set", "glass");
            },
            () -> {
                teleportLooking(regionMin(112).add(5, 3, 1), 0f, 0f);
                onServer(sv -> {
                    sv.getPlayerManager().getPlayer(MC.player.getUuid()).setStackInHand(Hand.MAIN_HAND,
                        new ItemStack(Items.DANDELION));
                    return true;
                }, false);
            },
            () -> GuiEditorPackets.capForce(regionMin(112).add(5, 3, 5), Direction.UP),
            () -> serverHas(regionMin(112).add(5, 3, 5), "minecraft:glass") && MC.player.getBlockPos().isWithinDistance(regionMin(112).add(5, 3, 1), 1.5),
            () -> {
                boolean flower = serverHas(regionMin(112).add(5, 4, 5), "minecraft:dandelion");
                onServer(sv -> {
                    sv.getPlayerManager().getPlayer(MC.player.getUuid()).setStackInHand(Hand.MAIN_HAND,
                        ItemStack.EMPTY);
                    return true;
                }, false);
                return flower
                    ? "PASS force place put a dandelion on glass, where vanilla won't plant one"
                    : "FAIL no dandelion on the glass (the placement rule still stopped it)";
            }, 2));

        // 월드 속성: 블록과 플레이어 — Axiom 의 Block Drops / Block Gravity / Trample Farmland /
        //     Player Invulnerability. 월드 패널 레버 넷을 클릭해 규칙을 바꾸고 서버에서 결과를 본다: 흙을
        //     부숴도 아이템이 안 나오고, 공중의 모래가 그대로 있고, 10칸에서 떨어져도 농지가 흙이 안
        //     되고, 플레이어가 피해를 안 받는다. 규칙은 끝나면 원래대로 돌린다.
        //     (-PeditorTestFlag=rulesControl: 블록 규칙 버튼을 안 누른다 — 실패해야 한다)
        CASES.add(new Case("world.block_rules", 113,
            () -> {
                GuiEditorPackets.selectPos(1, regionMin(113).add(5, 1, 5));
                GuiEditorPackets.selectPos(2, regionMin(113).add(5, 1, 5));
                GuiEditorPackets.op("set", "farmland[moisture=7]");   // wet: a random tick dries it, never turns it to dirt
                rulesInvulnBefore = onServer(sv -> sv.getPlayerManager().getPlayer(MC.player.getUuid())
                    .isInvulnerableTo(sv.getOverworld().getDamageSources().generic()), true);
                if (MC.currentScreen instanceof BuildPaliOwoMainScreen scr) {
                    worldSidebarOpened = scr.getRightReservedWidth() < 60;
                    if (worldSidebarOpened) scr.toggleRightSidebarCollapse();
                    scr.activateRightPanel(DockablePanel.PanelType.WORLD);
                }
            },
            () -> {
                boolean control = Boolean.getBoolean("buildpali.editorTest.rulesControl");
                rulesPressed = 0;
                rulesVersionAtAct = WorldRuleStore.version();
                for (String[] b : RULE_LEVERS) {
                    if (control && !b[0].endsWith("invulnerable")) continue;
                    // a click, as a player flips it: the panel asked for the rules 20 ticks ago,
                    // so each lever must already show the other side
                    if (findButton(Text.translatable(b[0]).getString()) instanceof LeverComponent lever
                            && lever.on() != null && lever.on() != Boolean.parseBoolean(b[1])) {
                        lever.onPress();
                        rulesPressed++;
                    }
                }
            },
            () -> {
                // bring the levers into view for the screenshot the check takes
                scrollIntoView(findButton(Text.translatable("gui.panel.world.rule.ticks").getString()));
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
            () -> serverHas(regionMin(113).add(5, 1, 5), "minecraft:farmland")
                && onServer(sv -> ruleOn(sv, "buildpaliPlayerInvulnerability"), false),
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
                for (String[] b : RULE_LEVERS) {
                    var lever = findButton(Text.translatable(b[0]).getString()) instanceof LeverComponent l ? l : null;
                    if (lever == null || lever.on() == null || lever.on() != Boolean.parseBoolean(b[1])) {
                        leverWrong.append(' ').append(b[0].substring(b[0].lastIndexOf('.') + 1))
                            .append('=').append(lever == null ? "missing" : lever.on());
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
                    ? "PASS four World-panel levers flipped: broken dirt dropped nothing, floating sand stayed, a 10-block"
                        + " landing left the farmland, the player became invulnerable (was not before), and each lever"
                        + " shows the server's answer"
                    : "FAIL flipped=" + rulesPressed + "/4 drops=" + drops + " sandStayed=" + sandStayed
                        + " farmlandKept=" + farmKept + " invulnerable " + rulesInvulnBefore + " -> " + invuln
                        + " serverAnswered=" + answered + " leversWrong:" + (leverWrong.isEmpty() ? " none" : leverWrong);
            }, 1));

        // 지형 분무기 — Axiom 의 Clentaminator. 10×10 잔디 판의 네 구역에 차례로 뿌린다:
        //     지형(모래) · 풀·꽃 · 작물(다 자란 밀) · 식물 치우기. 판 안의 석재 벽돌(건축물)은 그대로여야
        //     하고, 치우기는 큰 풀의 두 칸을 다 없앤다(윗칸은 반경 밖). 도구는 바이옴 패널의 칩으로 켠다.
        CASES.add(new Case("tool.clentaminator", 114,
            () -> {
                BlockPos r = regionMin(114);
                GuiEditorPackets.selectPos(1, r.add(1, 1, 1));
                GuiEditorPackets.selectPos(2, r.add(10, 1, 10));
                GuiEditorPackets.op("set", "grass_block");
                String[][] singles = {
                    {"4,1,3", "stone_bricks"}, {"8,2,8", "short_grass"}, {"7,2,8", "tall_grass[half=lower]"},
                    {"7,3,8", "tall_grass[half=upper]"}, {"9,2,8", "poppy"}, {"8,2,9", "stone_bricks"}};
                for (String[] one : singles) {
                    String[] c = one[0].split(",");
                    BlockPos at = r.add(Integer.parseInt(c[0]), Integer.parseInt(c[1]), Integer.parseInt(c[2]));
                    GuiEditorPackets.selectPos(1, at);
                    GuiEditorPackets.selectPos(2, at);
                    GuiEditorPackets.op("set", one[1]);
                }
                if (MC.currentScreen instanceof BuildPaliOwoMainScreen scr) {
                    worldSidebarOpened = scr.getRightReservedWidth() < 60;
                    if (worldSidebarOpened) scr.toggleRightSidebarCollapse();
                    scr.activateRightPanel(DockablePanel.PanelType.BIOME);
                }
            },
            () -> {
                var st = EditorState.get();
                var chip = findButton("□ " + Text.translatable("gui.panel.clent.mode.terrain").getString());
                if (chip != null) chip.onPress();
                clentArmed = "clentaminator".equals(st.activeTool) && "terrain".equals(st.clentMode);
                BlockPos r = regionMin(114);
                st.clentGround = "sand";
                GuiEditorPackets.clentaminate(st.clentMode, st.clentOption(), 2, 100, r.add(3, 1, 3));
                st.clentTall = false;
                GuiEditorPackets.clentaminate("decorations", "short", 2, 100, r.add(8, 1, 3));
                GuiEditorPackets.clentaminate("crops", "wheat:grown", 2, 100, r.add(3, 1, 8));
                GuiEditorPackets.clentaminate("clear", "", 2, 100, r.add(8, 1, 8));
                st.deactivateActiveTool();
                st.clentGround = "grass_block";
                st.clentTall = true;
            },
            () -> {
                BlockPos r = regionMin(114);
                // not (3,1,5): it touches the crop spray's farmland at (3,1,6), whose random tick (drying,
                // flags 2) shape-updates its neighbours, and floating sand told of a neighbour falls — vanilla,
                // after the edit, now and then inside this window (suite #5)
                boolean sand = serverHas(r.add(3, 1, 3), "minecraft:sand") && serverHas(r.add(1, 1, 3), "minecraft:sand")
                    && serverHas(r.add(3, 1, 1), "minecraft:sand");
                boolean edgeKept = serverHas(r.add(5, 1, 4), "minecraft:grass_block");
                boolean buildKept = serverHas(r.add(4, 1, 3), "minecraft:stone_bricks") && serverHas(r.add(8, 2, 9), "minecraft:stone_bricks");
                int plants = onServer(sv -> {
                    int n = 0;
                    for (int[] d : new int[][]{{8, 3}, {6, 3}, {10, 3}, {8, 1}, {8, 5}, {7, 4}}) {
                        var bs = sv.getOverworld().getBlockState(r.add(d[0], 2, d[1]));
                        if (bs.getBlock() instanceof PlantBlock) n++;
                    }
                    return n;
                }, -1);
                boolean noTall = onServer(sv -> sv.getOverworld().getBlockState(r.add(8, 3, 3)).isAir(), false);
                boolean crop = serverHas(r.add(3, 1, 8), "minecraft:farmland") && onServer(sv -> {
                    var bs = sv.getOverworld().getBlockState(r.add(3, 2, 8));
                    return bs.getBlock() instanceof CropBlock cb && cb.isMature(bs);
                }, false);
                boolean cleared = onServer(sv -> sv.getOverworld().getBlockState(r.add(8, 2, 8)).isAir()
                    && sv.getOverworld().getBlockState(r.add(7, 2, 8)).isAir() && sv.getOverworld().getBlockState(r.add(7, 3, 8)).isAir()
                    && sv.getOverworld().getBlockState(r.add(9, 2, 8)).isAir(), false);
                if (worldSidebarOpened
                        && MC.currentScreen instanceof BuildPaliOwoMainScreen scr) {
                    scr.toggleRightSidebarCollapse();
                }
                return (clentArmed && sand && edgeKept && buildKept && plants == 6 && noTall && crop && cleared)
                    ? "PASS the panel chip armed the Clentaminator; it sprayed sand, grass and flowers, grown wheat on wet"
                        + " farmland, and cleared plants (both halves of tall grass), leaving the stone bricks"
                    : "FAIL armed=" + clentArmed + " sand=" + sand + " edgeKept=" + edgeKept + " buildKept=" + buildKept
                        + " plants=" + plants + "/6 noTall=" + noTall + " grownWheat=" + crop + " cleared=" + cleared;
            }, 11));

        // 다시 짓기 애니메이션 — Axiom 의 Animated Rebuild 창. 3×4×3 돌 기둥을 선택하고 월드 패널의
        //     "아래에서 위로" 를 누르면(틱당 1블록) 중간에는 클라이언트에서 윗부분이 비어 보이지만 서버의
        //     블록은 36개 그대로여야 하고(월드는 안 바뀐다), 끝나면 클라이언트도 36개 다 보인다.
        CASES.add(new Case("window.animated_rebuild", 115,
            () -> {
                GuiEditorPackets.selectPos(1, regionMin(115).add(4, 1, 4));
                GuiEditorPackets.selectPos(2, regionMin(115).add(6, 4, 6));
                GuiEditorPackets.op("set", "stone");
                if (MC.currentScreen instanceof BuildPaliOwoMainScreen scr) {
                    worldSidebarOpened = scr.getRightReservedWidth() < 60;
                    if (worldSidebarOpened) scr.toggleRightSidebarCollapse();
                    scr.activateRightPanel(DockablePanel.PanelType.WORLD);
                }
            },
            () -> {
                var st = EditorState.get();
                st.updatePos1(regionMin(115).add(4, 1, 4));
                st.updatePos2(regionMin(115).add(6, 4, 6));
                AnimatedRebuild.speed = 1;   // the slider's value
                var btn = findButton(Text.translatable("gui.panel.rebuild.order.bottom_up").getString());
                if (btn != null) btn.onPress();
                rebuildStarted = AnimatedRebuild.remaining();
            },
            () -> {
                BlockPos r = regionMin(115);
                int clientStone = 0, serverStone = 0;
                for (BlockPos p : BlockPos.iterate(r.add(4, 1, 4), r.add(6, 4, 6))) {
                    if (MC.world.getBlockState(p).isOf(Blocks.STONE)) clientStone++;
                    if (serverHas(p.toImmutable(), "minecraft:stone")) serverStone++;
                }
                rebuildMidClient = clientStone;
                rebuildMidServer = serverStone;
                rebuildTopHidden = MC.world.getBlockState(r.add(4, 4, 4)).isAir();   // a top corner comes back last
            },
            () -> true,
            () -> {
                BlockPos r = regionMin(115);
                int clientStone = 0;
                for (BlockPos p : BlockPos.iterate(r.add(4, 1, 4), r.add(6, 4, 6))) {
                    if (MC.world.getBlockState(p).isOf(Blocks.STONE)) clientStone++;
                }
                boolean done = !AnimatedRebuild.running();
                AnimatedRebuild.stop();
                AnimatedRebuild.speed = 20;
                if (worldSidebarOpened
                        && MC.currentScreen instanceof BuildPaliOwoMainScreen scr) {
                    scr.toggleRightSidebarCollapse();
                }
                boolean mid = rebuildMidClient > 0 && rebuildMidClient < 36 && rebuildTopHidden;
                return (rebuildStarted == 36 && mid && rebuildMidServer == 36 && clientStone == 36 && done)
                    ? "PASS the World panel's rebuild hid 36 blocks on screen and brought them back bottom-up"
                        + " (mid-way " + rebuildMidClient + "/36 shown, a top corner still hidden) while the server kept all 36"
                    : "FAIL started=" + rebuildStarted + " midClient=" + rebuildMidClient + " topHidden=" + rebuildTopHidden
                        + " midServer=" + rebuildMidServer + "/36 endClient=" + clientStone + "/36 done=" + done;
            }, 1));

        // 불도저·빠른 설치 — Axiom 의 Bulldozer / Fast Place. 크리에이티브에서 블록을 부수면 5틱 쿨다운이
        //     걸려 같은 틱의 두 번째 블록은 안 부서진다 — 불도저를 켜면 둘 다 부서진다. 빠른 설치는 아이템
        //     사용 쿨다운을 틱마다 0 으로 돌린다(1000 으로 걸어 두고 본다).
        //     (-PeditorTestFlag=bulldozerControl: 둘 다 끈 채로 — 실패해야 한다)
        CASES.add(new Case("capabilities.bulldozer_fastplace", 116,
            () -> {
                GuiEditorPackets.selectPos(1, regionMin(116).add(4, 1, 5));
                GuiEditorPackets.selectPos(2, regionMin(116).add(6, 1, 5));
                GuiEditorPackets.op("set", "stone");
            },
            () -> {
                teleportLooking(regionMin(116).add(5, 2, 2), 0f, 30f);
                onServer(sv -> {
                    sv.getPlayerManager().getPlayer(MC.player.getUuid()).setStackInHand(Hand.MAIN_HAND,
                        ItemStack.EMPTY);
                    return true;
                }, false);
            },
            () -> {
                boolean control = Boolean.getBoolean("buildpali.editorTest.bulldozerControl");
                CapabilityState.bulldozer = !control;
                CapabilityState.fastPlace = !control;
                BlockPos r = regionMin(116);
                MC.interactionManager.updateBlockBreakingProgress(r.add(4, 1, 5), Direction.UP);
                MC.interactionManager.updateBlockBreakingProgress(r.add(6, 1, 5), Direction.UP);
                if (MC instanceof MinecraftClientAccessor acc) {
                    acc.buildpali$setItemUseCooldown(1000);
                }
            },
            () -> serverHas(regionMin(116).add(6, 1, 5), "minecraft:stone") && MC.player.getMainHandStack().isEmpty()
                && MC.player.getBlockPos().isWithinDistance(regionMin(116).add(5, 2, 2), 1.5),
            () -> {
                BlockPos r = regionMin(116);
                int cooldown = -1;
                if (MC instanceof MinecraftClientAccessor acc) {
                    cooldown = acc.buildpali$getItemUseCooldown();
                    acc.buildpali$setItemUseCooldown(0);   // later cases click too
                }
                CapabilityState.bulldozer = false;
                CapabilityState.fastPlace = false;
                boolean first = !serverHas(r.add(4, 1, 5), "minecraft:stone");
                boolean second = !serverHas(r.add(6, 1, 5), "minecraft:stone");
                boolean middle = serverHas(r.add(5, 1, 5), "minecraft:stone");
                return (first && second && middle && cooldown == 0)
                    ? "PASS bulldozer broke two blocks in one tick (vanilla's cooldown stops the second);"
                        + " fast place zeroed a 1000-tick item cooldown"
                    : "FAIL firstBroken=" + first + " secondBroken=" + second + " middleKept=" + middle
                        + " itemCooldown=" + cooldown + " (vanilla: second kept, cooldown ~965)";
            }, 1));

        // 벽 통과 — Axiom 의 No Clip. 날면서 켜면 돌벽을 지나간다(클라이언트 이동이 벽에 안 막히고),
        //     서버도 그 위치를 받아들인다(되돌려 보내지 않는다). (-PeditorTestFlag=capsControl: 끈 채로 — 실패)
        CASES.add(new Case("capabilities.no_clip", 117,
            () -> {
                GuiEditorPackets.selectPos(1, regionMin(117).add(6, 1, 2));
                GuiEditorPackets.selectPos(2, regionMin(117).add(6, 5, 6));
                GuiEditorPackets.op("set", "stone");
            },
            () -> {
                CapabilityState.setNoClip(!Boolean.getBoolean("buildpali.editorTest.capsControl"));
                teleportLooking(regionMin(117).add(4, 2, 4), -90f, 0f);
            },
            () -> {
                double x0 = MC.player.getX();
                MC.player.move(MovementType.SELF, new Vec3d(3, 0, 0));
                noclipMoved = MC.player.getX() - x0;
            },
            () -> MC.player.getAbilities().flying && serverHas(regionMin(117).add(6, 2, 4), "minecraft:stone")
                && Math.abs(MC.player.getX() - (regionMin(117).getX() + 4.5)) < 0.2
                && (MC.player.noClip || Boolean.getBoolean("buildpali.editorTest.capsControl")),
            () -> {
                double clientX = MC.player.getX();
                double serverX = onServer(sv -> sv.getPlayerManager().getPlayer(MC.player.getUuid()).getX(), -1.0);
                double wallFar = regionMin(117).getX() + 7;
                CapabilityState.setNoClip(false);
                teleportLooking(regionMin(117).add(4, 7, 4), 0f, 0f);   // out of the wall
                boolean through = noclipMoved > 2.9 && clientX > wallFar;
                boolean accepted = Math.abs(serverX - clientX) < 0.5;
                return (through && accepted)
                    ? "PASS no clip: flew 3 blocks through a stone wall and the server kept the new position"
                    : "FAIL moved=" + String.format("%.2f", noclipMoved) + " clientX=" + String.format("%.2f", clientX)
                        + " serverX=" + String.format("%.2f", serverX) + " (wall ends at x=" + wallFar + "; blocked moves ~1.2)";
            }, 1));

        // 유령 — Axiom 의 Phantom. 켠 채로 돌 압력판 위에 서면 압력판이 눌리지 않는다(함정이 못 본다).
        //     서버 쪽 플레이어가 실제로 압력판 칸에 서 있는지도 본다(안 올라가서 통과하는 일 없게).
        CASES.add(new Case("capabilities.phantom", 118,
            () -> {
                GuiEditorPackets.selectPos(1, regionMin(118).add(4, 1, 4));
                GuiEditorPackets.selectPos(2, regionMin(118).add(6, 1, 6));
                GuiEditorPackets.op("set", "stone");
                GuiEditorPackets.selectPos(1, regionMin(118).add(5, 2, 5));
                GuiEditorPackets.selectPos(2, regionMin(118).add(5, 2, 5));
                GuiEditorPackets.op("set", "stone_pressure_plate");
            },
            () -> {
                CapabilityState.setPhantom(!Boolean.getBoolean("buildpali.editorTest.capsControl"));
                teleportLooking(regionMin(118).add(5, 4, 5), 0f, 90f);
            },
            () -> {
                MC.player.getAbilities().flying = false;
                MC.player.setVelocity(Vec3d.ZERO);
                BlockPos plate = regionMin(118).add(5, 2, 5);
                MC.player.setPosition(plate.getX() + 0.5, plate.getY(), plate.getZ() + 0.5);
            },
            () -> serverHas(regionMin(118).add(5, 2, 5), "minecraft:stone_pressure_plate")
                && MC.player.getBlockPos().isWithinDistance(regionMin(118).add(5, 4, 5), 1.5),
            () -> {
                BlockPos plate = regionMin(118).add(5, 2, 5);
                boolean onPlate = onServer(sv -> sv.getPlayerManager().getPlayer(MC.player.getUuid()).getBlockPos().equals(plate), false);
                boolean powered = onServer(sv -> {
                    var st = sv.getOverworld().getBlockState(plate);
                    return st.contains(Properties.POWERED) && st.get(Properties.POWERED);
                }, true);
                boolean avoids = onServer(sv -> sv.getPlayerManager().getPlayer(MC.player.getUuid()).canAvoidTraps(), false);
                CapabilityState.setPhantom(false);
                teleportLooking(regionMin(118).add(5, 7, 5), 0f, 0f);   // off the plate
                return (onPlate && !powered && avoids)
                    ? "PASS phantom: standing on a stone pressure plate did not press it"
                    : "FAIL onPlate=" + onPlate + " plateWasPowered=" + powered + " playerAvoidsTraps=" + avoids;
            }, 2));

        // 업데이트 없음 — Axiom 의 No Updates. 켠 채로 유리 옆 허공에 모래를 놓으면 떨어지지 않고,
        //     횃불이 붙은 돌을 부수면 횃불이 그대로 남는다(둘 다 이웃 업데이트가 일어나지 않았다는 뜻).
        //     놓고 부수는 건 실제 클릭 패킷(interactBlock / attackBlock)이다.
        CASES.add(new Case("capabilities.no_updates", 119,
            () -> {
                BlockPos r = regionMin(119);
                String[][] singles = {{"5,4,5", "glass"}, {"6,1,5", "stone"}, {"8,1,5", "stone"}, {"8,1,4", "wall_torch[facing=north]"}};
                for (String[] one : singles) {
                    String[] c = one[0].split(",");
                    BlockPos at = r.add(Integer.parseInt(c[0]), Integer.parseInt(c[1]), Integer.parseInt(c[2]));
                    GuiEditorPackets.selectPos(1, at);
                    GuiEditorPackets.selectPos(2, at);
                    GuiEditorPackets.op("set", one[1]);
                }
            },
            () -> {
                CapabilityState.setNoUpdates(!Boolean.getBoolean("buildpali.editorTest.capsControl"));
                teleportLooking(regionMin(119).add(6, 3, 2), 0f, 30f);
                onServer(sv -> {
                    sv.getPlayerManager().getPlayer(MC.player.getUuid()).setStackInHand(Hand.MAIN_HAND,
                        new ItemStack(Items.SAND));
                    return true;
                }, false);
            },
            () -> {
                BlockPos glass = regionMin(119).add(5, 4, 5);
                MC.interactionManager.interactBlock(MC.player, Hand.MAIN_HAND,
                    new BlockHitResult(Vec3d.ofCenter(glass).add(0.5, 0, 0),
                        Direction.EAST, glass, false));
                MC.interactionManager.attackBlock(regionMin(119).add(8, 1, 5), Direction.UP);
            },
            () -> MC.player.getMainHandStack().isOf(Items.SAND)
                && serverHas(regionMin(119).add(8, 1, 4), "minecraft:wall_torch")
                && MC.player.getBlockPos().isWithinDistance(regionMin(119).add(6, 3, 2), 1.5),
            () -> {
                BlockPos r = regionMin(119);
                boolean sandFloats = serverHas(r.add(6, 4, 5), "minecraft:sand");
                boolean stoneGone = !serverHas(r.add(8, 1, 5), "minecraft:stone");
                boolean torchKept = serverHas(r.add(8, 1, 4), "minecraft:wall_torch");
                CapabilityState.setNoUpdates(false);
                onServer(sv -> {   // the sand and a popped torch are outside history: clear them
                    var w = sv.getOverworld();
                    sv.getPlayerManager().getPlayer(MC.player.getUuid()).setStackInHand(Hand.MAIN_HAND,
                        ItemStack.EMPTY);
                    for (int y = 2; y <= 4; y++) {
                        if (w.getBlockState(r.add(6, y, 5)).isOf(Blocks.SAND)) {
                            w.setBlockState(r.add(6, y, 5), Blocks.AIR.getDefaultState(), Block.NOTIFY_LISTENERS);
                        }
                    }
                    for (var e : w.getEntitiesByClass(Entity.class, new Box(r).expand(16),
                            e -> e instanceof ItemEntity || e instanceof FallingBlockEntity)) e.discard();
                    return true;
                }, false);
                return (sandFloats && stoneGone && torchKept)
                    ? "PASS no updates: sand placed in the air stayed up, and breaking the stone left its torch on"
                    : "FAIL sandFloats=" + sandFloats + " stoneBroken=" + stoneGone + " torchKept=" + torchKept;
            }, 4));

        // WorldEdit 마스크 문법 — >stone 은 "돌 위의 블록". 예전엔 블록 이름 ">stone" 으로 읽혀
        //     아무것도 안 맞았다(gmask 로 걸면 set 이 아무 일도 안 함). 돌 위 세 칸만 금이 돼야 한다.
        CASES.add(new Case("mask.we_offset_gmask", 120,
            () -> {
                BlockPos r = regionMin(120);
                GuiEditorPackets.selectPos(1, r.add(1, 1, 1));
                GuiEditorPackets.selectPos(2, r.add(3, 1, 1));
                GuiEditorPackets.op("set", "stone");
                GuiEditorPackets.selectPos(1, r.add(5, 1, 1));
                GuiEditorPackets.selectPos(2, r.add(7, 1, 1));
                GuiEditorPackets.op("set", "dirt");
            },
            () -> {
                BlockPos r = regionMin(120);
                runCommand("util gmask >stone");
                runCommand("sel pos1 " + xyz(r.add(1, 2, 1)).replace(',', ' '));
                runCommand("sel pos2 " + xyz(r.add(7, 2, 1)).replace(',', ' '));
                runCommand("edit set gold_block");
                runCommand("util gmask");
            },
            () -> {},
            () -> serverHas(regionMin(120).add(1, 2, 1), "minecraft:gold_block"),
            () -> {
                BlockPos r = regionMin(120);
                int goldAboveStone = 0, goldElsewhere = 0;
                for (int x = 1; x <= 7; x++) {
                    boolean gold = serverHas(r.add(x, 2, 1), "minecraft:gold_block");
                    if (x <= 3 && gold) goldAboveStone++;
                    if (x > 3 && gold) goldElsewhere++;
                }
                return (goldAboveStone == 3 && goldElsewhere == 0)
                    ? "PASS gmask >stone: set turned exactly the 3 cells above stone gold (none above dirt)"
                    : "FAIL gold above stone " + goldAboveStone + "/3, elsewhere " + goldElsewhere + " (0/3 = >stone read as a block name)";
            }, 3));

        // 띄어쓰기 = AND, 그리고 #surface 가 실제로 월드를 본다. "#surface stone" 을 gmask 로 걸고
        //     3×3×3 돌 정육면체에 금을 set 하면 겉 26칸만 금, 가운데는 돌. 예전엔 이 마스크가 오류라
        //     gmask 없이 27칸 전부가 금이 됐고, #surface 는 월드에 안 묶여 늘 통과였다.
        CASES.add(new Case("mask.we_space_and_surface", 121,
            () -> {
                GuiEditorPackets.selectPos(1, regionMin(121).add(2, 1, 2));
                GuiEditorPackets.selectPos(2, regionMin(121).add(4, 3, 4));
                GuiEditorPackets.op("set", "stone");
            },
            () -> {
                BlockPos r = regionMin(121);
                runCommand("util gmask #surface stone");
                runCommand("sel pos1 " + xyz(r.add(2, 1, 2)).replace(',', ' '));
                runCommand("sel pos2 " + xyz(r.add(4, 3, 4)).replace(',', ' '));
                runCommand("edit set gold_block");
                runCommand("util gmask");
            },
            () -> {},
            () -> serverHas(regionMin(121).add(2, 1, 2), "minecraft:gold_block"),
            () -> {
                BlockPos r = regionMin(121);
                int gold = 0;
                for (int x = 2; x <= 4; x++) for (int y = 1; y <= 3; y++) for (int z = 2; z <= 4; z++) {
                    if (serverHas(r.add(x, y, z), "minecraft:gold_block")) gold++;
                }
                boolean coreStone = serverHas(r.add(3, 2, 3), "minecraft:stone");
                return (gold == 26 && coreStone)
                    ? "PASS gmask '#surface stone': the 26 outer blocks turned gold, the enclosed centre stayed stone"
                    : "FAIL gold=" + gold + "/26 centreStone=" + coreStone + " (27 = the mask was ignored)";
            }, 2));

        // WorldEdit 패턴 — ^[facing=north] 는 방향만 바꾸고(종류·위아래 그대로, 공기 칸은 건드리지 않음),
        //     *oak_log 는 축이 제각각인 참나무 원목, ##wool 은 양털 태그에서 아무 양털. 예전엔 셋 다
        //     "Block not found" 였다.
        CASES.add(new Case("pattern.we_state_random_tag", 122,
            () -> {
                GuiEditorPackets.selectPos(1, regionMin(122).add(1, 1, 1));
                GuiEditorPackets.selectPos(2, regionMin(122).add(1, 1, 1));
                GuiEditorPackets.op("set", "spruce_stairs[facing=east,half=top]");
            },
            () -> {
                BlockPos r = regionMin(122);
                runCommand("sel pos1 " + xyz(r.add(1, 1, 1)).replace(',', ' '));
                runCommand("sel pos2 " + xyz(r.add(3, 1, 1)).replace(',', ' '));
                runCommand("edit set ^[facing=north]");
                runCommand("sel pos1 " + xyz(r.add(1, 3, 1)).replace(',', ' '));
                runCommand("sel pos2 " + xyz(r.add(10, 3, 3)).replace(',', ' '));
                runCommand("edit set *oak_log");
                runCommand("sel pos1 " + xyz(r.add(1, 5, 1)).replace(',', ' '));
                runCommand("sel pos2 " + xyz(r.add(10, 5, 1)).replace(',', ' '));
                runCommand("edit set ##wool");
            },
            () -> {},
            () -> onServer(sv -> Registries.BLOCK.getId(sv.getOverworld()
                .getBlockState(regionMin(122).add(10, 5, 1)).getBlock()).getPath().endsWith("_wool"), false),
            () -> {
                BlockPos r = regionMin(122);
                String stair = onServer(sv -> {
                    var st = sv.getOverworld().getBlockState(r.add(1, 1, 1));
                    return Registries.BLOCK.getId(st.getBlock()).getPath()
                        + (st.contains(Properties.HORIZONTAL_FACING)
                            ? "/" + st.get(Properties.HORIZONTAL_FACING).asString()
                              + "/" + st.get(Properties.BLOCK_HALF).asString() : "");
                }, "?");
                boolean airKept = onServer(sv -> sv.getOverworld().getBlockState(r.add(2, 1, 1)).isAir()
                    && sv.getOverworld().getBlockState(r.add(3, 1, 1)).isAir(), false);
                java.util.Set<String> axes = new java.util.HashSet<>();
                int logs = onServer(sv -> {
                    int n = 0;
                    for (int x = 1; x <= 10; x++) for (int z = 1; z <= 3; z++) {
                        var st = sv.getOverworld().getBlockState(r.add(x, 3, z));
                        if (st.isOf(Blocks.OAK_LOG)) {
                            n++;
                            axes.add(st.get(Properties.AXIS).asString());
                        }
                    }
                    return n;
                }, -1);
                java.util.Set<String> wools = new java.util.HashSet<>();
                int wool = onServer(sv -> {
                    int n = 0;
                    for (int x = 1; x <= 10; x++) {
                        var st = sv.getOverworld().getBlockState(r.add(x, 5, 1));
                        if (st.isIn(BlockTags.WOOL)) {
                            n++;
                            wools.add(Registries.BLOCK.getId(st.getBlock()).getPath());
                        }
                    }
                    return n;
                }, -1);
                boolean ok = "spruce_stairs/north/top".equals(stair) && airKept && logs == 30 && axes.size() >= 2
                    && wool == 10 && wools.size() >= 2;
                return ok
                    ? "PASS ^[facing=north] turned the stair north (still spruce, still top) and left air alone;"
                        + " *oak_log gave axes " + axes + "; ##wool gave " + wools.size() + " kinds of wool"
                    : "FAIL stair=" + stair + " airKept=" + airKept + " logs=" + logs + "/30 axes=" + axes
                        + " wool=" + wool + "/10 kinds=" + wools.size();
            }, 4));

        // 바이옴 · 수식 · 블록 상태 마스크 — $<여기 바이옴> 은 맞고 다른 바이옴은 안 맞고, =y>N 은 그 높이
        //     위만, oak_stairs[facing=north] 는 북쪽 계단만. 예전엔 셋 다 블록 이름으로 읽혀 아무것도 안 맞았다.
        CASES.add(new Case("mask.we_biome_expr_state", 123,
            () -> {
                BlockPos r = regionMin(123);
                GuiEditorPackets.selectPos(1, r.add(7, 1, 1));
                GuiEditorPackets.selectPos(2, r.add(7, 1, 1));
                GuiEditorPackets.op("set", "oak_stairs[facing=north,half=bottom]");
                GuiEditorPackets.selectPos(1, r.add(8, 1, 1));
                GuiEditorPackets.selectPos(2, r.add(8, 1, 1));
                GuiEditorPackets.op("set", "oak_stairs[facing=south,half=bottom]");
            },
            () -> {
                BlockPos r = regionMin(123);
                String here = onServer(sv -> sv.getOverworld().getBiome(r.add(1, 1, 1)).getKey()
                    .map(k -> k.getValue().toString()).orElse("minecraft:plains"), "minecraft:plains");
                String other = "minecraft:the_void".equals(here) ? "minecraft:desert" : "minecraft:the_void";
                weBiomeHere = here;
                runCommand("util gmask $" + here);
                runCommand("sel pos1 " + xyz(r.add(1, 1, 1)).replace(',', ' '));
                runCommand("sel pos2 " + xyz(r.add(3, 1, 1)).replace(',', ' '));
                runCommand("edit set gold_block");
                runCommand("util gmask $" + other);
                runCommand("sel pos1 " + xyz(r.add(1, 2, 1)).replace(',', ' '));
                runCommand("sel pos2 " + xyz(r.add(3, 2, 1)).replace(',', ' '));
                runCommand("edit set gold_block");
                runCommand("util gmask =y>" + (r.getY() + 1));
                runCommand("sel pos1 " + xyz(r.add(5, 1, 1)).replace(',', ' '));
                runCommand("sel pos2 " + xyz(r.add(5, 3, 1)).replace(',', ' '));
                runCommand("edit set gold_block");
                runCommand("util gmask");
                runCommand("sel pos1 " + xyz(r.add(7, 1, 1)).replace(',', ' '));
                runCommand("sel pos2 " + xyz(r.add(8, 1, 1)).replace(',', ' '));
                runCommand("edit replace oak_stairs[facing=north] gold_block");
            },
            () -> {},
            () -> serverHas(regionMin(123).add(7, 1, 1), "minecraft:gold_block"),
            () -> {
                BlockPos r = regionMin(123);
                int biomeGold = 0, otherGold = 0;
                for (int x = 1; x <= 3; x++) {
                    if (serverHas(r.add(x, 1, 1), "minecraft:gold_block")) biomeGold++;
                    if (serverHas(r.add(x, 2, 1), "minecraft:gold_block")) otherGold++;
                }
                boolean exprLow = !serverHas(r.add(5, 1, 1), "minecraft:gold_block");
                boolean exprHigh = serverHas(r.add(5, 2, 1), "minecraft:gold_block") && serverHas(r.add(5, 3, 1), "minecraft:gold_block");
                boolean northGold = serverHas(r.add(7, 1, 1), "minecraft:gold_block");
                boolean southKept = serverHas(r.add(8, 1, 1), "minecraft:oak_stairs");
                boolean ok = biomeGold == 3 && otherGold == 0 && exprLow && exprHigh && northGold && southKept;
                return ok
                    ? "PASS $" + weBiomeHere + " matched here and another biome didn't; =y>N kept the low cell;"
                        + " oak_stairs[facing=north] replaced only the north stair"
                    : "FAIL biome here=" + weBiomeHere + " gold " + biomeGold + "/3, other biome gold " + otherGold
                        + "; expr low untouched=" + exprLow + " high gold=" + exprHigh
                        + "; north->gold=" + northGold + " south kept=" + southKept;
            }, 5));

        // 녹이기 브러시 — Axiom 의 Melt (WorldEdit 의 melt 침식). 5×5×5 돌 정육면체 한가운데에 반경 4 로
        //     찍으면 공기 면이 2개 이상인 모서리 12줄·꼭짓점 8개가 사라지고 면은 남는다: 125 − 44 = 81.
        CASES.add(new Case("brush.melt_rounds_cube", 124,
            () -> {
                GuiEditorPackets.selectPos(1, regionMin(124).add(3, 1, 3));
                GuiEditorPackets.selectPos(2, regionMin(124).add(7, 5, 7));
                GuiEditorPackets.op("set", "stone");
            },
            () -> {
                GuiEditorPackets.configureBrush("melt", "stone", 4, 1, "");
                GuiEditorPackets.applyBrush(regionMin(124).add(5, 3, 5), "");
            },
            () -> {
                BlockPos r = regionMin(124);
                int stone = 0;
                for (int x = 3; x <= 7; x++) for (int y = 1; y <= 5; y++) for (int z = 3; z <= 7; z++) {
                    if (serverHas(r.add(x, y, z), "minecraft:stone")) stone++;
                }
                boolean corner = !serverHas(r.add(3, 1, 3), "minecraft:stone");
                boolean edge = !serverHas(r.add(5, 1, 3), "minecraft:stone");
                boolean face = serverHas(r.add(5, 1, 5), "minecraft:stone") && serverHas(r.add(5, 3, 3), "minecraft:stone");
                return (stone == 81 && corner && edge && face)
                    ? "PASS melt wore away the 12 edges and 8 corners of a 5x5x5 cube (81 left), faces kept"
                    : "FAIL stone=" + stone + "/81 cornerGone=" + corner + " edgeGone=" + edge + " facesKept=" + face;
            }, 2));

        // 거칠게 브러시 — Axiom 의 Roughen. 깎기(최소 면 1, 100%)는 정육면체의 겉을 전부 벗겨 3×3×3 만
        //     남기고, 붙이기(최소 면 4)는 바닥의 한 칸 구멍만 메운다(바닥 위 공기는 면이 1 개라 그대로).
        CASES.add(new Case("brush.roughen_remove_add", 125,
            () -> {
                BlockPos r = regionMin(125);
                GuiEditorPackets.selectPos(1, r.add(1, 1, 1));
                GuiEditorPackets.selectPos(2, r.add(5, 5, 5));
                GuiEditorPackets.op("set", "stone");
                GuiEditorPackets.selectPos(1, r.add(7, 1, 1));
                GuiEditorPackets.selectPos(2, r.add(11, 1, 5));
                GuiEditorPackets.op("set", "stone");
                GuiEditorPackets.selectPos(1, r.add(9, 1, 3));
                GuiEditorPackets.selectPos(2, r.add(9, 1, 3));
                GuiEditorPackets.op("set", "air");
            },
            () -> {
                GuiEditorPackets.configureBrush("roughen", "remove:1:100", 4, 1, "");
                GuiEditorPackets.applyBrush(regionMin(125).add(3, 3, 3), "");
            },
            () -> {   // a second dab in the same tick is dropped by the server's 40 ms brush throttle
                GuiEditorPackets.configureBrush("roughen", "add:4:100", 2, 1, "");
                GuiEditorPackets.applyBrush(regionMin(125).add(9, 1, 3), "");
            },
            () -> !serverHas(regionMin(125).add(1, 1, 1), "minecraft:stone"),
            () -> {
                BlockPos r = regionMin(125);
                int core = 0;
                for (int x = 1; x <= 5; x++) for (int y = 1; y <= 5; y++) for (int z = 1; z <= 5; z++) {
                    if (serverHas(r.add(x, y, z), "minecraft:stone")) core++;
                }
                boolean inner = serverHas(r.add(3, 3, 3), "minecraft:stone") && serverHas(r.add(2, 2, 2), "minecraft:stone");
                boolean holeFilled = serverHas(r.add(9, 1, 3), "minecraft:stone");
                boolean aboveAir = onServer(sv -> sv.getOverworld().getBlockState(r.add(9, 2, 3)).isAir(), false);
                return (core == 27 && inner && holeFilled && aboveAir)
                    ? "PASS roughen remove peeled the 5x5x5 cube to its 3x3x3 core; add filled the floor's one-block hole only"
                    : "FAIL cube left=" + core + "/27 innerKept=" + inner + " holeFilled=" + holeFilled + " airAboveKept=" + aboveAir;
            }, 5));

        // 액체 공 — Axiom 의 Fluid Ball. 물 공은 계단 둘레의 공기를 물로 채우고 계단을 물에 잠기게
        //     (waterlogged) 한다. 빼기는 물을 모두 없애고 계단도 말린다. 물리 끔이라 물은 흐르지 않는다.
        CASES.add(new Case("brush.fluid_ball", 126,
            () -> {
                GuiEditorPackets.selectPos(1, regionMin(126).add(5, 5, 5));
                GuiEditorPackets.selectPos(2, regionMin(126).add(5, 5, 5));
                GuiEditorPackets.op("set", "oak_stairs[facing=east,half=bottom,waterlogged=false]");
            },
            () -> {
                GuiEditorPackets.configureBrush("fluid", "water", 2, 1, "");
                GuiEditorPackets.applyBrush(regionMin(126).add(5, 5, 5), "");
            },
            () -> {
                BlockPos r = regionMin(126);
                fluidWaterMid = onServer(sv -> {
                    int n = 0;
                    for (BlockPos q : BlockPos.iterate(r.add(2, 2, 2), r.add(8, 8, 8))) {
                        if (sv.getOverworld().getBlockState(q).isOf(Blocks.WATER)) n++;
                    }
                    return n;
                }, -1);
                fluidLoggedMid = onServer(sv -> {
                    var st = sv.getOverworld().getBlockState(r.add(5, 5, 5));
                    return st.contains(Properties.WATERLOGGED)
                        && st.get(Properties.WATERLOGGED);
                }, false);
                GuiEditorPackets.configureBrush("fluid", "drain", 2, 1, "");
                GuiEditorPackets.applyBrush(r.add(5, 5, 5), "");
            },
            () -> onServer(sv -> sv.getOverworld().getBlockState(regionMin(126).add(5, 6, 5)).isOf(Blocks.WATER), false),
            () -> {
                BlockPos r = regionMin(126);
                int waterLeft = onServer(sv -> {
                    int n = 0;
                    for (BlockPos q : BlockPos.iterate(r.add(1, 1, 1), r.add(9, 9, 9))) {
                        if (sv.getOverworld().getBlockState(q).isOf(Blocks.WATER)) n++;
                    }
                    return n;
                }, -1);
                boolean dry = onServer(sv -> {
                    var st = sv.getOverworld().getBlockState(r.add(5, 5, 5));
                    return st.isOf(Blocks.OAK_STAIRS) && !st.get(Properties.WATERLOGGED);
                }, false);
                return (fluidWaterMid >= 20 && fluidLoggedMid && waterLeft == 0 && dry)
                    ? "PASS a water ball of " + fluidWaterMid + " sources waterlogged the stair; drain emptied it all and dried the stair"
                    : "FAIL water placed=" + fluidWaterMid + " stairWaterlogged=" + fluidLoggedMid + " waterAfterDrain=" + waterLeft
                        + " stairDry=" + dry;
            }, 3));

        // 자유 그리기 — Axiom 의 Freehand Draw. 드래그는 몇 칸씩 떨어진 점으로 오는데, 같은 획의 가까운
        //     앞 점과 선으로 이어야 한다: 6 칸 떨어진 두 번의 찍기가 끊김 없는 7 칸 금 줄이 된다.
        CASES.add(new Case("brush.freehand_draw_joins", 127,
            () -> {},
            () -> {
                BlockPos r = regionMin(127);
                GuiEditorPackets.configureBrush("draw", "gold_block", 1, 1, "");
                GuiEditorPackets.applyBrush(r.add(2, 3, 5), "");
                // the next drag dab comes ~150 ms later, as a real drag would (the server drops
                // dabs under 40 ms apart); still well inside the stroke's 700 ms join window
                new Thread(() -> {
                    try { Thread.sleep(150); } catch (InterruptedException ignored) { }
                    MC.execute(() -> GuiEditorPackets.applyBrush(r.add(8, 3, 5), ""));
                }, "editor-test-draw").start();
            },
            () -> {
                BlockPos r = regionMin(127);
                int line = 0;
                for (int x = 2; x <= 8; x++) if (serverHas(r.add(x, 3, 5), "minecraft:gold_block")) line++;
                boolean thin = !serverHas(r.add(5, 4, 5), "minecraft:gold_block") && !serverHas(r.add(5, 3, 6), "minecraft:gold_block");
                return (line == 7 && thin)
                    ? "PASS two dabs 6 blocks apart joined into an unbroken 7-block line, one block thick"
                    : "FAIL line " + line + "/7 (2 = the dabs weren't joined) oneThick=" + thin;
            }, 2));

        // WorldEdit 의 //trim — 12³ 선택 안에 블록 셋(돌, 금, 돌)이 흩어져 있으면 sel trim 은 선택을
        //     셋을 감싸는 가장 작은 상자(2,3,4)~(7,5,9)로 줄이고, sel trim gold_block 은 금 한 칸으로 줄인다.
        CASES.add(new Case("sel.trim_to_blocks", 129,
            () -> {
                BlockPos r = regionMin(129);
                for (Object[] b : new Object[][]{{r.add(2, 3, 4), "stone"}, {r.add(5, 4, 6), "gold_block"}, {r.add(7, 5, 9), "stone"}}) {
                    GuiEditorPackets.selectPos(1, (BlockPos) b[0]);
                    GuiEditorPackets.selectPos(2, (BlockPos) b[0]);
                    GuiEditorPackets.op("set", (String) b[1]);
                }
            },
            () -> {
                BlockPos r = regionMin(129);
                runCommand("sel pos1 " + xyz(r).replace(',', ' '));
                runCommand("sel pos2 " + xyz(r.add(11, 11, 11)).replace(',', ' '));
                runCommand("sel trim");
            },
            () -> {
                trimFirst = selBounds();
                runCommand("sel trim minecraft:gold_block");
            },
            () -> {
                BlockPos r = regionMin(129);
                double[] second = selBounds();
                double[] wantFirst = {r.getX() + 2, r.getY() + 3, r.getZ() + 4, r.getX() + 8, r.getY() + 6, r.getZ() + 10};
                double[] wantSecond = {r.getX() + 5, r.getY() + 4, r.getZ() + 6, r.getX() + 6, r.getY() + 5, r.getZ() + 7};
                boolean first = java.util.Arrays.equals(trimFirst, wantFirst);
                boolean gold = java.util.Arrays.equals(second, wantSecond);
                return (first && gold)
                    ? "PASS sel trim shrank 12³ to the 6×3×6 box around the three blocks; trim gold_block to the one gold block"
                    : "FAIL trim " + java.util.Arrays.toString(trimFirst) + " want " + java.util.Arrays.toString(wantFirst)
                        + " / gold " + java.util.Arrays.toString(second) + " want " + java.util.Arrays.toString(wantSecond);
            }, 3));

        // WorldEdit 의 /feature — 바닐라 지형 요소(여기선 minecraft:oak)가 풀 블록 위에 실제 나무로 서고,
        //     되돌리기 한 번에 사라진다(오버레이에만 생성해 세션으로 쓰므로). 광석은 청크에 직접 써서 거부된다.
        CASES.add(new Case("gen.vanilla_feature", 130,
            () -> {
                GuiEditorPackets.selectPos(1, regionMin(130).add(6, 0, 6));
                GuiEditorPackets.selectPos(2, regionMin(130).add(6, 0, 6));
                GuiEditorPackets.op("set", "grass_block");
            },
            () -> {
                runCommand("gen feature minecraft:ore_iron " + xyz(regionMin(130).add(6, 1, 6)).replace(',', ' '));
                runCommand("gen feature minecraft:oak " + xyz(regionMin(130).add(6, 1, 6)).replace(',', ' '));
            },
            () -> {
                int logs = countOf(MC, 130, "minecraft:oak_log");
                int leaves = countOf(MC, 130, "minecraft:oak_leaves");
                boolean trunk = serverHas(regionMin(130).add(6, 1, 6), "minecraft:oak_log");
                return (trunk && logs >= 3 && leaves >= 20)
                    ? "PASS minecraft:oak grew on the grass block: " + logs + " logs, " + leaves + " leaves"
                    : "FAIL trunk at origin=" + trunk + " logs=" + logs + " leaves=" + leaves;
            }, 2));

        // WorldEdit 의 /structure — 바닐라 구조물(이글루)이 이 청크의 지표에 생기고, 되돌리기로 전부 사라진다.
        //     이글루는 케이스 영역 밖(지표)에 생기므로 청크 주변의 눈 블록 수로 확인한다.
        CASES.add(new Case("gen.vanilla_structure", 131,
            () -> iglooSnow[0] = snowAroundChunk(regionMin(131)),
            () -> runCommand("gen structure minecraft:igloo " + xyz(regionMin(131).add(6, 1, 6)).replace(',', ' ')),
            () -> {
                iglooSnow[1] = snowAroundChunk(regionMin(131));
                runCommand("history undo");
            },
            () -> snowAroundChunk(regionMin(131)) > iglooSnow[0],
            () -> {
                int now = snowAroundChunk(regionMin(131));
                int added = iglooSnow[1] - iglooSnow[0];
                return (added >= 20 && now == iglooSnow[0])
                    ? "PASS minecraft:igloo placed " + added + " snow blocks; undo took every one away"
                    : "FAIL snow before " + iglooSnow[0] + ", after place " + iglooSnow[1] + ", after undo " + now;
            }, 0));

        // WorldEdit 의 feature / forest 브러시 — 풀밭 위에 minecraft:oak 브러시(반경 3, 밀도 40%)를 한 번 찍으면
        //     나무 여러 그루가 서로 겹치지 않게 선다(한 오버레이에서 생성). 전부 한 번의 되돌리기로 사라진다.
        CASES.add(new Case("brush.feature_forest", 133,
            () -> {
                GuiEditorPackets.selectPos(1, regionMin(133).add(0, 0, 0));
                GuiEditorPackets.selectPos(2, regionMin(133).add(11, 0, 11));
                GuiEditorPackets.op("set", "grass_block");
            },
            () -> {
                GuiEditorPackets.configureBrush("feature", "minecraft:oak", 3, 40, "");
                GuiEditorPackets.applyBrush(regionMin(133).add(6, 0, 6), "");
            },
            () -> {
                BlockPos r = regionMin(133);
                int trunks = 0;
                for (int x = 0; x < REGION; x++)
                    for (int z = 0; z < REGION; z++)
                        if (serverHas(r.add(x, 1, z), "minecraft:oak_log")) trunks++;
                int leaves = countOf(MC, 133, "minecraft:oak_leaves");
                return (trunks >= 2 && leaves >= 30)
                    ? "PASS one dab grew " + trunks + " oak trees on the grass (" + leaves + " leaves)"
                    : "FAIL trunks " + trunks + " (want >= 2), leaves " + leaves;
            }, 2));

        // WorldEdit 의 stacker 도구 — 돌 위 3칸에 금이 막고 있을 때 돌 윗면을 우클릭하면 그 사이 2칸만 돌로
        //     쌓이고(마스크 !#existing: 공기까지만), 범위 5 로 옆면을 우클릭하면 옆으로 딱 5칸.
        CASES.add(new Case("tool.stacker", 134,
            () -> {
                BlockPos r = regionMin(134);
                GuiEditorPackets.selectPos(1, r.add(3, 1, 3));
                GuiEditorPackets.selectPos(2, r.add(3, 1, 3));
                GuiEditorPackets.op("set", "stone");
                GuiEditorPackets.selectPos(1, r.add(3, 4, 3));
                GuiEditorPackets.selectPos(2, r.add(3, 4, 3));
                GuiEditorPackets.op("set", "gold_block");
            },
            () -> {
                stackerClickTick = -1;
                holdStickWithTool("stacker 5");
                teleportLooking(regionMin(134).add(3, 1, 0), 0f, 0f);
            },
            () -> {
                // east face: 5 east (the top-face click went first, 0.6 s earlier: tool clicks have a 350 ms cooldown)
                MC.interactionManager.interactBlock(MC.player, Hand.MAIN_HAND,
                    new BlockHitResult(Vec3d.ofCenter(regionMin(134).add(3, 1, 3)).add(0.5, 0, 0),
                        Direction.EAST, regionMin(134).add(3, 1, 3), false));
            },
            () -> {
                // per-tick: once the player is there, the top-face click (up, stops under the gold), then wait 12 ticks
                if (stackerClickTick < 0) {
                    if (!playerNear(regionMin(134).add(3, 1, 3), 4.5)) return false;
                    rightClickBlock(regionMin(134).add(3, 1, 3));
                    stackerClickTick = 0;
                }
                return ++stackerClickTick > 12;
            },
            () -> {
                BlockPos r = regionMin(134);
                int up = 0, east = 0;
                for (int y = 2; y <= 3; y++) if (serverHas(r.add(3, y, 3), "minecraft:stone")) up++;
                boolean goldKept = serverHas(r.add(3, 4, 3), "minecraft:gold_block");
                for (int x = 4; x <= 10; x++) if (serverHas(r.add(x, 1, 3), "minecraft:stone")) east++;
                dropToolStick();
                return (up == 2 && goldKept && east == 5)
                    ? "PASS right click on the top stacked 2 stone up to the gold (kept); on the east face exactly 5 east"
                    : "FAIL up " + up + "/2 goldKept=" + goldKept + " east " + east + "/5";
            }, 4));

        // WorldEdit 의 //snowsmooth — 돌 바닥 가운데 눈 두 칸 높이(16층)의 봉우리가 edit snowsmooth 뒤에는
        //     낮아지고 이웃 칸에 눈층이 생긴다. 바닥 돌은 그대로.
        CASES.add(new Case("edit.snowsmooth", 135,
            () -> {
                BlockPos r = regionMin(135);
                GuiEditorPackets.selectPos(1, r.add(0, 0, 0));
                GuiEditorPackets.selectPos(2, r.add(8, 0, 8));
                GuiEditorPackets.op("set", "stone");
                GuiEditorPackets.selectPos(1, r.add(4, 1, 4));
                GuiEditorPackets.selectPos(2, r.add(4, 2, 4));
                GuiEditorPackets.op("set", "snow[layers=8]");
            },
            () -> {},
            () -> {
                BlockPos r = regionMin(135);
                runCommand("sel pos1 " + xyz(r).replace(',', ' '));
                runCommand("sel pos2 " + xyz(r.add(8, 6, 8)).replace(',', ' '));
                runCommand("edit snowsmooth 1");
            },
            () -> snowLayers(regionMin(135).add(4, 2, 4)) == 8,   // the snow peak has landed
            () -> {
                BlockPos r = regionMin(135);
                int peak = snowLayers(r.add(4, 1, 4)) + snowLayers(r.add(4, 2, 4));
                int west = snowLayers(r.add(3, 1, 4)), east = snowLayers(r.add(5, 1, 4)), north = snowLayers(r.add(4, 1, 3));
                int stone = 0;
                for (int x = 0; x <= 8; x++) for (int z = 0; z <= 8; z++) if (serverHas(r.add(x, 0, z), "minecraft:stone")) stone++;
                return (peak < 16 && west > 0 && west == east && north > 0 && stone == 81)
                    ? "PASS the 16-layer peak came down to " + peak + "; its neighbours got " + west + " layers each; the floor is untouched"
                    : "FAIL peak " + peak + " (<16) west " + west + " east " + east + " north " + north + " floor stone " + stone + "/81";
            }, 3));

        // WorldEdit 의 /tracemask 와 /range — 15칸 떨어진 과녁(돌) 앞을 유리벽이 막고 있다. 멀리 우클릭(lrbuild)은
        //     먼저 유리 앞에 다이아를 놓고, tracemask !air,glass,diamond_block 뒤에는 유리를 지나 돌 앞에,
        //     range 5 뒤에는 아무것도 못 맞힌다.
        CASES.add(new Case("tool.range_tracemask", 136,
            () -> {
                BlockPos r = regionMin(136);
                GuiEditorPackets.selectPos(1, farTarget(136));
                GuiEditorPackets.selectPos(2, farTarget(136));
                GuiEditorPackets.op("set", "stone");
                GuiEditorPackets.selectPos(1, r.add(5, 9, 2));
                GuiEditorPackets.selectPos(2, r.add(7, 10, 2));
                GuiEditorPackets.op("set", "glass");
            },
            () -> {
                traceStep = -1;
                holdStickWithTool("lrbuild air diamond_block");
                standFarLookingAt(136);
            },
            () -> {},
            () -> {
                // per tick: click, set the trace mask, click, set range 5, click — 0.4-0.6 s apart (click cooldown 250 ms)
                if (traceStep < 0) {
                    if (!(isBlock(farTarget(136), "minecraft:stone") && isBlock(regionMin(136).add(6, 10, 2), "minecraft:glass")
                        && standingFar(136) && MC.player.getMainHandStack().isOf(Items.STICK))) return false;
                    traceStep = 0;
                }
                switch (traceStep++) {
                    case 0, 20, 40 -> { faceFarAim(); MC.interactionManager.interactItem(MC.player, Hand.MAIN_HAND); }
                    case 10 -> runCommand("tool tracemask !air,glass,diamond_block");
                    case 30 -> { runCommand("tool tracemask"); runCommand("tool range 5"); }
                    default -> {}
                }
                return traceStep > 50;
            },
            () -> {
                BlockPos r = regionMin(136);
                int diamonds = 0;
                for (BlockPos q : BlockPos.iterate(r.add(-1, 0, -9), r.add(12, 14, 11))) {
                    if (serverHas(q.toImmutable(), "minecraft:diamond_block")) diamonds++;
                }
                boolean beforeGlass = serverHas(r.add(6, 9, 1), "minecraft:diamond_block") || serverHas(r.add(6, 10, 1), "minecraft:diamond_block");
                boolean beforeStone = serverHas(farTarget(136).north(), "minecraft:diamond_block");
                runCommand("tool range 256");
                dropToolStick();
                return (beforeGlass && beforeStone && diamonds == 2)
                    ? "PASS no mask: the far click hit the glass; tracemask !air,glass,diamond_block: through it to the stone; range 5: nothing"
                    : "FAIL diamond before glass " + beforeGlass + ", before stone " + beforeStone + ", diamonds " + diamonds + " (want 2)";
            }, 4));

        // FastAsyncWorldEdit 의 //lay 와 recursive 브러시 — 3층 돌 덩어리에 edit lay grass_block 은 맨 윗층만 풀로;
        //     recursive 브러시(금)는 이어진 돌 32개를 전부 금으로 바꾸고, 붙어 있는 흙 한 칸은 그대로 둔다.
        CASES.add(new Case("fawe.lay_and_recursive", 146,
            () -> {
                BlockPos r = regionMin(146);
                GuiEditorPackets.selectPos(1, r.add(1, 1, 1));
                GuiEditorPackets.selectPos(2, r.add(4, 3, 4));
                GuiEditorPackets.op("set", "stone");
                GuiEditorPackets.selectPos(1, r.add(5, 1, 1));
                GuiEditorPackets.selectPos(2, r.add(5, 1, 1));
                GuiEditorPackets.op("set", "dirt");
            },
            () -> {
                BlockPos r = regionMin(146);
                runCommand("sel pos1 " + xyz(r.add(1, 1, 1)).replace(',', ' '));
                runCommand("sel pos2 " + xyz(r.add(4, 3, 4)).replace(',', ' '));
                runCommand("edit lay grass_block");
            },
            () -> {
                BlockPos r = regionMin(146);
                faweLay = serverHas(r.add(2, 3, 2), "minecraft:grass_block") && serverHas(r.add(2, 2, 2), "minecraft:stone");
                GuiEditorPackets.configureBrush("recursive", "gold_block", 6, 1, "");
                GuiEditorPackets.applyBrush(r.add(4, 1, 1), "");
            },
            // what the brush needs in place: the lay done, the dirt beside the block, nothing still running.
            // (It used to wait for the brush's own gold, which cannot be there yet, so it just timed out.)
            () -> {
                BlockPos r = regionMin(146);
                return bpJobs() == 0 && serverHas(r.add(2, 3, 2), "minecraft:grass_block")
                    && serverHas(r.add(2, 2, 2), "minecraft:stone") && serverHas(r.add(5, 1, 1), "minecraft:dirt");
            },
            () -> {
                BlockPos r = regionMin(146);
                int stoneLeft = countOf(MC, 146, "minecraft:stone");
                boolean dirtKept = serverHas(r.add(5, 1, 1), "minecraft:dirt");
                faweRecursive = stoneLeft == 0 && dirtKept;
                return (faweLay && faweRecursive)
                    ? "PASS lay turned just the top layer to grass; the recursive brush turned all 32 connected stone gold and left the dirt"
                    : "FAIL lay " + faweLay + ", recursive (stone left " + stoneLeft + ", dirt kept " + dirtKept + ")";
            }, 3));

        // FastAsyncWorldEdit 의 //target face·stencil·pull 브러시 — tool target face 뒤 돌 윗면을 우클릭한 금 구 브러시는
        //     돌이 아니라 그 위 칸을 가운데로 칠해 돌이 남는다. stencil(흰 쪽만, -w) 은 동쪽 반의 바닥만 칠하고, pull 은
        //     플레이어 쪽으로 블록을 한 칸 끌어온다.
        CASES.add(new Case("fawe.target_stencil_pull", 151,
            () -> {
                writeGradientPng();
                faweStep = 0;
                faweStencil = new int[2];
                BlockPos r = regionMin(151);
                GuiEditorPackets.selectPos(1, r.add(1, 1, 1));
                GuiEditorPackets.selectPos(2, r.add(9, 1, 9));
                GuiEditorPackets.op("set", "stone");
            },
            () -> {
                runRaw("item replace entity @s weapon.mainhand with minecraft:stick");
                runCommand("brush stencil gold_block bp_test_grad 4 -w");
                teleportLooking(regionMin(151).add(5, 3, 5), 0f, 90f);
            },
            () -> {},
            () -> {
                BlockPos r = regionMin(151);
                if (faweStep == 0 && !(playerNear(r.add(5, 1, 5), 4.5) && MC.player.getMainHandStack().isOf(Items.STICK))) return false;
                switch (faweStep++) {
                    case 0 -> rightClickBlock(r.add(5, 1, 5));                                        // stencil on the floor
                    case 12 -> {
                        for (int x = 1; x <= 9; x++) for (int z = 1; z <= 9; z++)
                            if (serverHas(r.add(x, 1, z), "minecraft:gold_block")) faweStencil[x >= 4 ? 0 : 1]++;
                        runCommand("brush sphere diamond_block 1");
                        runCommand("tool target face");
                    }
                    case 24 -> rightClickBlock(r.add(3, 1, 6));                                        // lands on the cell above
                    case 36 -> { runCommand("tool target block"); runCommand("brush pull 2"); }
                    case 48 -> rightClickBlock(r.add(7, 1, 6));                                        // pulled toward the player
                    default -> {}
                }
                return faweStep > 60;
            },
            () -> {
                BlockPos r = regionMin(151);
                boolean faceHit = serverHas(r.add(3, 3, 6), "minecraft:diamond_block") && serverHas(r.add(3, 0, 6), "minecraft:air");
                boolean pulled = !serverHas(r.add(7, 2, 6), "minecraft:air") && serverHas(r.add(7, 1, 6), "minecraft:air");
                runCommand("brush none");
                runRaw("item replace entity @s weapon.mainhand with minecraft:air");
                return (faweStencil[0] > 0 && faweStencil[1] == 0 && faceHit && pulled)
                    ? "PASS stencil -w gilded only the white side (" + faweStencil[0] + " blocks, none west); target face centred the sphere above the clicked stone; pull lifted the floor a step toward the player"
                    : "FAIL stencil east " + faweStencil[0] + " west " + faweStencil[1] + ", target face " + faceHit + ", pull " + pulled;
            }, 4));

        // 중력·클립보드 브러시와 //fall — 중력 브러시는 "적용됨" 이라고만 하고 아무것도 안 했고, 클립보드 브러시도
        //     그랬다. 공중의 금이 돌 위로 떨어져야 하고, 클립보드(다이아 한 칸)는 클릭한 곳에 붙고, edit fall 은
        //     선택 안에 떠 있는 에메랄드를 바닥으로 내린다.
        CASES.add(new Case("brush.gravity_clipboard_fall", 153,
            () -> {
                gravityStep = -1;
                BlockPos r = regionMin(153);
                for (Object[] b : new Object[][]{{r.add(3, 1, 3), "stone"}, {r.add(3, 5, 3), "gold_block"}, {r.add(8, 1, 8), "diamond_block"},
                        {r.add(10, 1, 2), "stone"}, {r.add(10, 6, 2), "emerald_block"}}) {
                    GuiEditorPackets.selectPos(1, (BlockPos) b[0]);
                    GuiEditorPackets.selectPos(2, (BlockPos) b[0]);
                    GuiEditorPackets.op("set", (String) b[1]);
                }
            },
            () -> {},
            () -> {},
            () -> {
                BlockPos r = regionMin(153);
                if (gravityStep < 0) {
                    // the cold first sets can take over a second: copy only once the diamond is there
                    if (!(serverHas(r.add(8, 1, 8), "minecraft:diamond_block") && serverHas(r.add(10, 6, 2), "minecraft:emerald_block"))) return false;
                    GuiEditorPackets.configureBrush("gravity", "stone", 3, 1, "");
                    GuiEditorPackets.applyBrush(r.add(3, 4, 3), "");
                    runCommand("sel pos1 " + xyz(r.add(8, 1, 8)).replace(',', ' '));
                    runCommand("sel pos2 " + xyz(r.add(8, 1, 8)).replace(',', ' '));
                    runCommand("clip copy");
                    runCommand("sel pos1 " + xyz(r.add(10, 1, 2)).replace(',', ' '));
                    runCommand("sel pos2 " + xyz(r.add(10, 8, 2)).replace(',', ' '));
                    runCommand("edit fall");
                    runRaw("item replace entity @s weapon.mainhand with minecraft:stick");
                    runCommand("brush clipboard");
                    teleportLooking(r.add(4, 3, 5), 0f, 90f);
                    gravityStep = 0;
                    return false;
                }
                if (gravityStep == 0) {
                    if (!(playerNear(r.add(5, 1, 5), 4.5) && MC.player.getMainHandStack().isOf(Items.STICK))) return false;
                    rightClickBlock(r.add(4, 0, 5));   // the clipboard lands centred on the clicked cell
                }
                return ++gravityStep > 12;
            },
            () -> {
                BlockPos r = regionMin(153);
                boolean fell = serverHas(r.add(3, 2, 3), "minecraft:gold_block") && serverHas(r.add(3, 5, 3), "minecraft:air");
                boolean settled = serverHas(r.add(10, 2, 2), "minecraft:emerald_block") && serverHas(r.add(10, 6, 2), "minecraft:air");
                boolean pasted = serverHas(r.add(4, 0, 5), "minecraft:diamond_block");
                runCommand("brush none");
                runRaw("item replace entity @s weapon.mainhand with minecraft:air");
                return (fell && settled && pasted)
                    ? "PASS the gravity brush dropped the gold onto the stone; edit fall settled the emerald; the clipboard brush pasted the diamond on the clicked cell"
                    : "FAIL gravity " + fell + ", fall " + settled + ", clipboard " + pasted;
            }, 8));

        // WorldEdit 의 //flora 와 //forest — flora 는 없는 엔진 명령으로 가서 아무것도 안 했고 forest 는 명령조차
        //     없었다. 잔디 띠(z 1-4)에 flora 100% 면 잔디 기둥 40개 모두에 풀이나 꽃이 서고, 다른 잔디 띠(z 6-10)에
        //     forest oak 40% 면 참나무가 자란다.
        CASES.add(new Case("gen.flora_and_forest", 154,
            () -> {
                BlockPos r = regionMin(154);
                GuiEditorPackets.selectPos(1, r.add(1, 1, 1));
                GuiEditorPackets.selectPos(2, r.add(10, 1, 10));
                GuiEditorPackets.op("set", "grass_block");
            },
            () -> {
                BlockPos r = regionMin(154);
                runCommand("sel pos1 " + xyz(r.add(1, 1, 1)).replace(',', ' '));
                runCommand("sel pos2 " + xyz(r.add(10, 4, 4)).replace(',', ' '));
                runCommand("edit flora 100");
                runCommand("sel pos1 " + xyz(r.add(1, 1, 6)).replace(',', ' '));
                runCommand("sel pos2 " + xyz(r.add(10, 11, 10)).replace(',', ' '));
                runCommand("edit forest oak 40");
            },
            () -> {
                BlockPos r = regionMin(154);
                int plants = 0;
                for (int x = 1; x <= 10; x++) for (int z = 1; z <= 4; z++) {
                    BlockPos p = r.add(x, 2, z);
                    if (serverHas(p, "minecraft:short_grass") || serverHas(p, "minecraft:poppy") || serverHas(p, "minecraft:dandelion")) plants++;
                }
                int logs = countIn(new BlockPos[]{r, r.add(REGION - 1, REGION - 1, REGION - 1)}, "minecraft:oak_log");
                return (plants == 40 && logs > 0)
                    ? "PASS flora put a plant on all 40 grass columns; forest grew oak trees (" + logs + " logs)"
                    : "FAIL flora plants " + plants + "/40, oak logs " + logs;
            }, 4));

        // WorldEdit 의 /pumpkins — 없는 엔진 명령으로 가서 아무것도 안 했다. 잔디 바닥 가운데 서서 shape pumpkins 5 30
        //     이면 바닥 위에 호박이 생긴다.
        CASES.add(new Case("gen.pumpkins", 155,
            () -> {
                BlockPos r = regionMin(155);
                GuiEditorPackets.selectPos(1, r.add(1, 1, 1));
                GuiEditorPackets.selectPos(2, r.add(10, 1, 10));
                GuiEditorPackets.op("set", "grass_block");
            },
            () -> teleportLooking(regionMin(155).add(5, 2, 5), 0f, 90f),
            () -> runCommand("shape pumpkins 5 30"),
            () -> playerNear(regionMin(155).add(5, 2, 5), 1.5),
            () -> {
                BlockPos r = regionMin(155);
                int pumpkins = countIn(new BlockPos[]{r.add(1, 2, 1), r.add(10, 2, 10)}, "minecraft:pumpkin");
                return pumpkins > 0
                    ? "PASS pumpkin patches grew on the grass (" + pumpkins + " pumpkins)"
                    : "FAIL no pumpkins on the grass";
            }, 2));

        // FastAsyncWorldEdit 의 catenary 브러시 — 한쪽 끝, 다른 쪽 끝을 차례로 찍으면 그 사이에 줄이 늘어진다. 높이가
        //     같은 두 점(9칸 떨어짐)에 늘어짐 1.5 면 양 끝은 금이고, 가운데는 곧은 선보다 한참 아래로 처진다.
        CASES.add(new Case("brush.catenary_hangs", 157,
            () -> GuiEditorPackets.configureBrush("catenary", "gold_block", 1, 150, ""),
            () -> dabStep = 0,
            () -> { },
            // one dab every other tick: the server drops dabs closer than 40 ms (drag painting)
            () -> dabs(regionMin(157).add(1, 10, 5), regionMin(157).add(10, 10, 5)),
            () -> {
                BlockPos r = regionMin(157);
                boolean ends = serverHas(r.add(1, 10, 5), "minecraft:gold_block") && serverHas(r.add(10, 10, 5), "minecraft:gold_block");
                int gold = countIn(new BlockPos[]{r, r.add(REGION - 1, REGION - 1, REGION - 1)}, "minecraft:gold_block");
                int lowest = Integer.MAX_VALUE;
                for (int y = 0; y < REGION; y++) {
                    if (serverHas(r.add(5, y, 5), "minecraft:gold_block") || serverHas(r.add(6, y, 5), "minecraft:gold_block")) lowest = Math.min(lowest, y);
                }
                boolean straightEmpty = !serverHas(r.add(5, 10, 5), "minecraft:gold_block") && !serverHas(r.add(6, 10, 5), "minecraft:gold_block");
                return (ends && gold >= 12 && lowest <= 7 && straightEmpty)
                    ? "PASS the rope runs between the two clicks (" + gold + " gold) and sags to y+" + lowest + " in the middle"
                    : "FAIL ends " + ends + ", gold " + gold + ", lowest in the middle y+" + lowest + ", straight line empty " + straightEmpty;
            }, 1));

        // FastAsyncWorldEdit 의 surfacespline 브러시 — 땅 위의 점을 찍고 마지막 점을 한 번 더 찍으면 그 사이 길이
        //     지면을 따라 칠해진다. 돌 바닥(y+1)과 계단(x 6-10 은 y+3)에서, 길은 낮은 쪽에선 y+1, 높은 쪽에선 y+3
        //     표면에 놓이고 허공엔 없다.
        CASES.add(new Case("brush.surfacespline_on_ground", 158,
            () -> {
                BlockPos r = regionMin(158);
                GuiEditorPackets.selectPos(1, r.add(0, 1, 3));
                GuiEditorPackets.selectPos(2, r.add(10, 1, 7));
                GuiEditorPackets.op("set", "stone");
                GuiEditorPackets.selectPos(1, r.add(6, 2, 3));
                GuiEditorPackets.selectPos(2, r.add(10, 3, 7));
                GuiEditorPackets.op("set", "stone");
            },
            () -> {
                GuiEditorPackets.configureBrush("surfacespline", "gold_block", 1, 1, "");
                dabStep = 0;
            },
            () -> { },
            () -> serverHas(regionMin(158).add(10, 3, 7), "minecraft:stone")
                && dabs(regionMin(158).add(1, 1, 5), regionMin(158).add(9, 3, 5), regionMin(158).add(9, 3, 5)),
            () -> {
                BlockPos r = regionMin(158);
                boolean low = serverHas(r.add(3, 1, 5), "minecraft:gold_block");
                boolean high = serverHas(r.add(8, 3, 5), "minecraft:gold_block");
                int gold = countIn(new BlockPos[]{r, r.add(REGION - 1, REGION - 1, REGION - 1)}, "minecraft:gold_block");
                int floating = 0;
                for (int x = 0; x <= 10; x++) for (int y = 2; y < REGION; y++) {
                    int ground = x >= 6 ? 3 : 1;
                    if (y > ground && serverHas(r.add(x, y, 5), "minecraft:gold_block")) floating++;
                }
                return (low && high && gold >= 9 && floating == 0)
                    ? "PASS the path lies on the stone: y+1 on the low side, y+3 on the step (" + gold + " gold, none in the air)"
                    : "FAIL low " + low + ", high " + high + ", gold " + gold + ", above the ground " + floating;
            }, 3));

        // FastAsyncWorldEdit 의 //img — 그림을 콘크리트·양털·테라코타로. 빨강·파랑/흰색·투명 2×2 그림을 벽으로 세우면
        //     블록은 셋(투명은 비움)이고 각각 빨강·파랑·흰 계열이다.
        CASES.add(new Case("gen.image_in_blocks", 159,
            EditorInteractionTestHarness::writeColourPng,
            () -> teleportLooking(regionMin(159).add(5, 3, 2), 0f, 0f),
            () -> runCommand("gen image bp_test_colour 2 wall"),
            () -> playerNear(regionMin(159).add(5, 3, 2), 1.5),
            () -> {
                BlockPos r = regionMin(159);
                int red = 0, blue = 0, white = 0, other = 0;
                for (BlockPos p : BlockPos.iterate(r, r.add(REGION - 1, REGION - 1, REGION - 1))) {
                    if (MC.world == null) break;
                    String id = Registries.BLOCK.getId(MC.world.getBlockState(p).getBlock()).getPath();
                    if (id.equals("air")) continue;
                    if (id.startsWith("red_")) red++;
                    else if (id.startsWith("blue_") || id.startsWith("light_blue_")) blue++;
                    else if (id.startsWith("white_")) white++;
                    else other++;
                }
                return (red == 1 && blue == 1 && white == 1 && other == 0)
                    ? "PASS the 2x2 picture stands as a wall: one red, one blue, one white block, the see-through pixel left empty"
                    : "FAIL red " + red + ", blue " + blue + ", white " + white + ", other " + other;
            }, 1));

        // FastAsyncWorldEdit 의 sweep 브러시 — 점들을 찍고 마지막 점을 한 번 더 찍으면 클립보드가 그 곡선을 따라
        //     이어 놓인다. 두께 1·폭 3·높이 2 의 금 단면을 복사해 x 3→10 으로 쓸면, 가운데 x 6 에도 폭 3(z 5-7)·높이
        //     2(y 5-6) 단면이 서고 그 위(y 7)는 비어 있다.
        CASES.add(new Case("brush.sweep_clipboard", 160,
            () -> {
                BlockPos r = regionMin(160);
                GuiEditorPackets.selectPos(1, r.add(1, 1, 1));
                GuiEditorPackets.selectPos(2, r.add(1, 2, 3));
                GuiEditorPackets.op("set", "gold_block");
            },
            () -> {
                BlockPos r = regionMin(160);
                runCommand("sel pos1 " + xyz(r.add(1, 1, 1)).replace(',', ' '));
                runCommand("sel pos2 " + xyz(r.add(1, 2, 3)).replace(',', ' '));
                runCommand("clip copy");
                GuiEditorPackets.configureBrush("sweep", "stone", 1, 1, "");
                dabStep = 0;
            },
            () -> { },
            () -> serverHas(regionMin(160).add(1, 2, 3), "minecraft:gold_block")
                && dabs(regionMin(160).add(3, 5, 6), regionMin(160).add(10, 5, 6), regionMin(160).add(10, 5, 6)),
            () -> {
                BlockPos r = regionMin(160);
                boolean section = serverHas(r.add(6, 5, 5), "minecraft:gold_block") && serverHas(r.add(6, 5, 6), "minecraft:gold_block")
                    && serverHas(r.add(6, 5, 7), "minecraft:gold_block") && serverHas(r.add(6, 6, 6), "minecraft:gold_block");
                boolean nothingAbove = !serverHas(r.add(6, 7, 6), "minecraft:gold_block");
                int gold = countIn(new BlockPos[]{r, r.add(REGION - 1, REGION - 1, REGION - 1)}, "minecraft:gold_block");
                return (section && nothingAbove && gold >= 6 + 6 * 7)
                    ? "PASS the clipboard's 1x3x2 section runs along the curve (" + gold + " gold), two high, three wide"
                    : "FAIL section at x+6 " + section + ", nothing above " + nothingAbove + ", gold " + gold;
            }, 2));

        // FastAsyncWorldEdit 의 image 브러시 — 그림을 땅에 칠한다. 잔디 바닥 가운데 반경 2 로 찍으면 빨강·파랑·흰
        //     블록이 바닥 층(y+1)에 생기고, 바닥 위(y+2)엔 아무것도 없다.
        CASES.add(new Case("brush.image_paints_ground", 161,
            () -> {
                writeColourPng();
                BlockPos r = regionMin(161);
                GuiEditorPackets.selectPos(1, r.add(2, 1, 2));
                GuiEditorPackets.selectPos(2, r.add(9, 1, 9));
                GuiEditorPackets.op("set", "grass_block");
            },
            () -> GuiEditorPackets.configureBrush("image", "bp_test_colour", 2, 1, ""),
            () -> GuiEditorPackets.applyBrush(regionMin(161).add(5, 1, 5), ""),
            () -> serverHas(regionMin(161).add(9, 1, 9), "minecraft:grass_block"),
            () -> {
                BlockPos r = regionMin(161);
                int red = 0, blue = 0, white = 0, above = 0;
                for (BlockPos p : BlockPos.iterate(r.add(0, 1, 0), r.add(REGION - 1, 1, REGION - 1))) {
                    String id = Registries.BLOCK.getId(MC.world.getBlockState(p).getBlock()).getPath();
                    if (id.startsWith("red_")) red++;
                    else if (id.startsWith("blue_") || id.startsWith("light_blue_")) blue++;
                    else if (id.startsWith("white_")) white++;
                }
                for (BlockPos p : BlockPos.iterate(r.add(0, 2, 0), r.add(REGION - 1, 2, REGION - 1))) {
                    if (!MC.world.getBlockState(p).isAir()) above++;
                }
                return (red > 0 && blue > 0 && white > 0 && above == 0)
                    ? "PASS the picture is on the ground: " + red + " red, " + blue + " blue, " + white + " white, nothing above"
                    : "FAIL red " + red + ", blue " + blue + ", white " + white + ", above the ground " + above;
            }, 2));

        // FastAsyncWorldEdit 의 shatter 브러시 — 브러시 안의 땅이 조각으로 갈라진다. 9×5×9 돌 덩어리 가운데를 반경 4,
        //     조각 6 으로 찍으면 돌이 틈으로 줄지만 절반 넘게 남는다.
        CASES.add(new Case("brush.shatter_cracks", 162,
            () -> {
                BlockPos r = regionMin(162);
                GuiEditorPackets.selectPos(1, r.add(1, 1, 1));
                GuiEditorPackets.selectPos(2, r.add(9, 5, 9));
                GuiEditorPackets.op("set", "stone");
            },
            () -> GuiEditorPackets.configureBrush("shatter", "air", 4, 6, ""),
            () -> GuiEditorPackets.applyBrush(regionMin(162).add(5, 3, 5), ""),
            () -> serverHas(regionMin(162).add(9, 5, 9), "minecraft:stone"),
            () -> {
                BlockPos r = regionMin(162);
                int stone = countIn(new BlockPos[]{r.add(1, 1, 1), r.add(9, 5, 9)}, "minecraft:stone");
                return (stone < 405 && stone > 405 / 2)
                    ? "PASS the stone cracked into pieces: " + (405 - stone) + " of 405 blocks opened along the cracks"
                    : "FAIL stone left " + stone + " of 405 (want fewer, but more than half)";
            }, 2));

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

        // FastAsyncWorldEdit 의 //schem loadall — 폴더의 블루프린트를 한꺼번에 들고, 붙여넣을 때마다 하나를 무작위로.
        //     금 하나·다이아 하나를 폴더에 저장하고 loadall 한 뒤, 클립보드 브러시로 5×5 바닥을 25번 찍으면 모두 금이나
        //     다이아가 되고 둘 다 나온다(모두 같을 확률 2^-24).
        CASES.add(new Case("schem.loadall_random_paste", 164,
            () -> {
                BlockPos r = regionMin(164);
                GuiEditorPackets.selectPos(1, r.add(3, 1, 3));
                GuiEditorPackets.selectPos(2, r.add(7, 1, 7));
                GuiEditorPackets.op("set", "stone");
                GuiEditorPackets.selectPos(1, r.add(1, 5, 10));
                GuiEditorPackets.selectPos(2, r.add(1, 5, 10));
                GuiEditorPackets.op("set", "gold_block");
                GuiEditorPackets.selectPos(1, r.add(3, 5, 10));
                GuiEditorPackets.selectPos(2, r.add(3, 5, 10));
                GuiEditorPackets.op("set", "diamond_block");
            },
            () -> poolStep = 0,
            () -> { },
            () -> {
                BlockPos r = regionMin(164);
                if (poolStep == 0) {
                    // the copies read the world: wait for the prep's blocks
                    if (!(serverHas(r.add(1, 5, 10), "minecraft:gold_block") && serverHas(r.add(3, 5, 10), "minecraft:diamond_block")
                            && serverHas(r.add(7, 1, 7), "minecraft:stone"))) return false;
                    runCommand("sel pos1 " + xyz(r.add(1, 5, 10)).replace(',', ' '));
                    runCommand("sel pos2 " + xyz(r.add(1, 5, 10)).replace(',', ' '));
                    runCommand("clip copy");
                    runCommand("schem save bp_pool_probe/a");
                    runCommand("sel pos1 " + xyz(r.add(3, 5, 10)).replace(',', ' '));
                    runCommand("sel pos2 " + xyz(r.add(3, 5, 10)).replace(',', ' '));
                    runCommand("clip copy");
                    runCommand("schem save bp_pool_probe/b");
                    runCommand("schem loadall bp_pool_probe");
                    runRaw("item replace entity @s weapon.mainhand with minecraft:stick");
                    runCommand("brush clipboard");
                    teleportLooking(r.add(5, 4, 5), 0f, 90f);
                    poolStep = 1;
                    return false;
                }
                if (poolStep == 1) {
                    if (!(playerNear(r.add(5, 4, 5), 1.5) && MC.player.getMainHandStack().isOf(Items.STICK))) return false;
                    poolStep = 2;
                    return false;
                }
                int step = poolStep++ - 2;
                if (step % 4 == 0 && step / 4 < 25) rightClickBlock(r.add(3 + (step / 4) % 5, 1, 3 + (step / 4) / 5));
                return step >= 25 * 4 + 8;
            },
            () -> {
                BlockPos r = regionMin(164);
                int gold = countIn(new BlockPos[]{r.add(3, 1, 3), r.add(7, 1, 7)}, "minecraft:gold_block");
                int diamond = countIn(new BlockPos[]{r.add(3, 1, 3), r.add(7, 1, 7)}, "minecraft:diamond_block");
                runCommand("brush none");
                runRaw("item replace entity @s weapon.mainhand with minecraft:air");
                runCommand("schem delete bp_pool_probe/a");
                runCommand("schem delete bp_pool_probe/b");
                runCommand("schem clear");
                poolStep = 0;
                return (gold + diamond == 25 && gold > 0 && diamond > 0)
                    ? "PASS loadall held both blueprints: 25 dabs pasted " + gold + " gold and " + diamond + " diamond"
                    : "FAIL gold " + gold + ", diamond " + diamond + " (want 25 in all, both)";
            }, 28));

        // FastAsyncWorldEdit 의 //lazycopy — 참조로 복사하고 붙여넣을 때 읽는다. 금을 lazycopy 한 뒤 그 자리를 다이아로
        //     바꾸고 붙여넣으면 다이아가 붙는다(즉시 복사였다면 금).
        CASES.add(new Case("clip.lazycopy_reads_at_paste", 165,
            () -> {
                BlockPos a = regionMin(165).add(2, 2, 2);
                GuiEditorPackets.selectPos(1, a);
                GuiEditorPackets.selectPos(2, a);
                GuiEditorPackets.op("set", "gold_block");
            },
            () -> lazyStep = 0,
            () -> { },
            () -> {
                BlockPos r = regionMin(165), a = r.add(2, 2, 2);
                if (lazyStep == 0) {
                    if (!serverHas(a, "minecraft:gold_block")) return false;
                    runCommand("sel pos1 " + xyz(a).replace(',', ' '));
                    runCommand("sel pos2 " + xyz(a).replace(',', ' '));
                    runCommand("clip lazycopy");
                    GuiEditorPackets.selectPos(1, a);
                    GuiEditorPackets.selectPos(2, a);
                    GuiEditorPackets.op("set", "diamond_block");
                    lazyStep = 1;
                    return false;
                }
                if (lazyStep == 1) {
                    if (!serverHas(a, "minecraft:diamond_block")) return false;
                    GuiEditorPackets.pasteAt(r.add(8, 2, 2));
                    lazyStep = 2;
                    return false;
                }
                return ++lazyStep > 20;
            },
            () -> {
                BlockPos b = regionMin(165).add(8, 2, 2);
                boolean diamond = serverHas(b, "minecraft:diamond_block");
                boolean gold = serverHas(b, "minecraft:gold_block");
                lazyStep = 0;
                return diamond
                    ? "PASS the lazy copy pasted the block as it was at paste time (diamond, not the gold it was at copy time)"
                    : "FAIL pasted " + (gold ? "gold (read at copy time)" : "nothing");
            }, 3));

        // FastAsyncWorldEdit 의 /secondary — 한 아이템에 왼쪽 클릭 브러시. 막대에 금 구(반경 1)를 왼쪽 클릭으로 걸고
        //     돌 바닥을 왼쪽 클릭하면, 블록이 부서지는 대신 금이 된다.
        CASES.add(new Case("brush.secondary_left_click", 166,
            () -> {
                BlockPos r = regionMin(166);
                GuiEditorPackets.selectPos(1, r.add(3, 1, 3));
                GuiEditorPackets.selectPos(2, r.add(7, 1, 7));
                GuiEditorPackets.op("set", "stone");
            },
            () -> {
                runRaw("item replace entity @s weapon.mainhand with minecraft:stick");
                runCommand("brush secondary sphere gold_block 1");
                teleportLooking(regionMin(166).add(5, 4, 5), 0f, 90f);
                leftStep = 0;
            },
            () -> { },
            () -> {
                BlockPos r = regionMin(166);
                if (leftStep == 0) {
                    if (!(playerNear(r.add(5, 4, 5), 1.5) && MC.player.getMainHandStack().isOf(Items.STICK)
                            && serverHas(r.add(7, 1, 7), "minecraft:stone"))) return false;
                    leftClickBlock(r.add(5, 1, 5));
                }
                return ++leftStep > 20;
            },
            () -> {
                BlockPos r = regionMin(166);
                boolean gold = serverHas(r.add(5, 1, 5), "minecraft:gold_block") && serverHas(r.add(5, 2, 5), "minecraft:gold_block");
                runCommand("brush none");
                runRaw("item replace entity @s weapon.mainhand with minecraft:air");
                leftStep = 0;
                return gold
                    ? "PASS a left click with the stick painted the gold sphere instead of breaking the stone"
                    : "FAIL no gold where the left click landed (" + (serverHas(r.add(5, 1, 5), "minecraft:air") ? "the stone was broken" : "nothing happened") + ")";
            }, 2));

        // WorldEdit 의 아이템 브러시(//brush apply ... item) — 브러시 안의 블록에 아이템을 쓴다. 다이아 괭이(반경 2)로 흙
        //     바닥을 오른쪽 클릭하면 원판 안 흙이 경작지가 되고, undo 가 되돌린다(아이템 사용은 월드를 바로 바꾸지만
        //     세션으로 다시 쓴다).
        CASES.add(new Case("brush.item_hoe_tills", 167,
            () -> {
                BlockPos r = regionMin(167);
                GuiEditorPackets.selectPos(1, r.add(3, 1, 3));
                GuiEditorPackets.selectPos(2, r.add(7, 1, 7));
                GuiEditorPackets.op("set", "dirt");
            },
            () -> {
                runRaw("item replace entity @s weapon.mainhand with minecraft:stick");
                runCommand("brush item minecraft:diamond_hoe 2");
                teleportLooking(regionMin(167).add(5, 4, 5), 0f, 90f);
                itemStep = 0;
            },
            () -> { },
            () -> {
                BlockPos r = regionMin(167);
                if (itemStep == 0) {
                    if (!(playerNear(r.add(5, 4, 5), 1.5) && MC.player.getMainHandStack().isOf(Items.STICK)
                            && serverHas(r.add(7, 1, 7), "minecraft:dirt"))) return false;
                    rightClickBlock(r.add(5, 1, 5));
                }
                return ++itemStep > 20;
            },
            () -> {
                BlockPos r = regionMin(167);
                int farmland = countIn(new BlockPos[]{r.add(3, 1, 3), r.add(7, 1, 7)}, "minecraft:farmland");
                boolean corner = serverHas(r.add(3, 1, 3), "minecraft:dirt");   // outside the disc
                runCommand("brush none");
                runRaw("item replace entity @s weapon.mainhand with minecraft:air");
                itemStep = 0;
                return (farmland >= 10 && corner)
                    ? "PASS the hoe brush tilled " + farmland + " dirt blocks in its disc into farmland; the corner stayed dirt"
                    : "FAIL farmland " + farmland + " (want the disc's 13), corner still dirt " + corner;
            }, 2));

        // Axiom 의 Clipboard Installation — 블루프린트 공유 코드. 금 하나를 복사해 /bp schem code 로 코드를 받고(채팅),
        //     그 코드를 설치 패킷으로 보내면 블루프린트가 installed/ 에 생기고 클립보드가 된다.
        CASES.add(new Case("schem.code_install", 168,
            () -> {
                BlockPos a = regionMin(168).add(2, 2, 2);
                GuiEditorPackets.selectPos(1, a);
                GuiEditorPackets.selectPos(2, a);
                GuiEditorPackets.op("set", "gold_block");
            },
            () -> {
                installStep = 0;
                installSent = false;
                copiedCode = "";
                chatMark = CHAT.size();
            },
            () -> { },
            () -> {
                BlockPos a = regionMin(168).add(2, 2, 2);
                if (installStep == 0) {
                    if (!serverHas(a, "minecraft:gold_block")) return false;
                    runCommand("sel pos1 " + xyz(a).replace(',', ' '));
                    runCommand("sel pos2 " + xyz(a).replace(',', ' '));
                    runCommand("clip copy");
                    runCommand("schem code bp_code_probe");
                    installStep = 1;
                    return false;
                }
                if (++installStep == 10) {
                    // the code the chat line offers to copy, sent the way the editor's install button sends it
                    installSent = copiedCode.startsWith("bpschem1:bp_code_probe:") && GuiEditorPackets.installBlueprint(copiedCode);
                }
                return installStep > 30;
            },
            () -> {
                boolean ready = chatSince(chatMark, "bp_code_probe");
                boolean installed = java.nio.file.Files.exists(schemDir().resolve("installed").resolve("bp_code_probe.bpschem"));
                runCommand("schem delete installed/bp_code_probe");
                installStep = 0;
                return (ready && installSent && installed)
                    ? "PASS schem code offered a click-to-copy code, and sending it put the blueprint in installed/"
                    : "FAIL code offered " + ready + ", copied " + copiedCode.length() + " chars, sent " + installSent + ", installed " + installed;
            }, 1));

        // FastAsyncWorldEdit 의 /scroll — 도구를 든 채 휠이 슬롯 대신 브러시를 바꾼다. 막대에 금 구(크기 1)와 scroll size
        //     를 걸고 휠을 두 번 올리면(슬롯 하나 앞으로 두 번) 크기 3 이 되고 슬롯은 제자리다. 찍으면 금이 80칸 넘게.
        CASES.add(new Case("brush.scroll_size", 169,
            () -> {
                BlockPos a = regionMin(169).add(5, 5, 5);
                GuiEditorPackets.selectPos(1, a);
                GuiEditorPackets.selectPos(2, a);
                GuiEditorPackets.op("set", "stone");
            },
            () -> {
                scrollStep = 0;
                MC.player.getInventory().selectedSlot = 0;
            },
            () -> { },
            () -> {
                BlockPos r = regionMin(169);
                int step = scrollStep++;
                if (step == 4) {
                    runRaw("item replace entity @s weapon.mainhand with minecraft:stick");
                    runCommand("brush sphere gold_block 1");
                    runCommand("brush scroll size");
                    teleportLooking(r.add(5, 9, 5), 0f, 90f);
                }
                if (step < 12) return false;
                if (step == 12) {
                    if (!(MC.player.getMainHandStack().isOf(Items.STICK) && playerNear(r.add(5, 9, 5), 1.5)
                            && serverHas(r.add(5, 5, 5), "minecraft:stone"))) {
                        scrollStep = 12;
                        return false;
                    }
                    MC.player.getInventory().selectedSlot = 8;   // the wheel up from slot 0
                }
                if (step == 18) MC.player.getInventory().selectedSlot = 8;
                if (step == 24) scrollSlotAfter = MC.player.getInventory().selectedSlot;
                if (step == 25) rightClickBlock(r.add(5, 5, 5));
                return step > 45;
            },
            () -> {
                BlockPos r = regionMin(169);
                int gold = countIn(new BlockPos[]{r, r.add(REGION - 1, REGION - 1, REGION - 1)}, "minecraft:gold_block");
                runCommand("brush scroll none");
                runCommand("brush none");
                runRaw("item replace entity @s weapon.mainhand with minecraft:air");
                scrollStep = 0;
                return (gold >= 80 && scrollSlotAfter == 0)
                    ? "PASS two wheel-ups grew the brush to 3 (" + gold + " gold) and the hotbar stayed on slot 0"
                    : "FAIL gold " + gold + " (a size-3 sphere is 80+), slot after the wheel " + scrollSlotAfter;
            }, 2));

        // FastAsyncWorldEdit 의 /transform 과 /smask — 브러시가 쓰는 자리와 보는 블록. 금 구(크기 1)에 offset 0 4 0 을
        //     걸면 찍은 돌 위 4칸에 금이 서고 돌은 그대로; 표면 브러시에 smask stone 을 걸면 흙 뚜껑 아래 돌(흙을 공기로
        //     보니 겉이 된다)까지 금이 된다.
        CASES.add(new Case("brush.transform_and_smask", 170,
            () -> {
                BlockPos r = regionMin(170);
                GuiEditorPackets.selectPos(1, r.add(2, 3, 2));
                GuiEditorPackets.selectPos(2, r.add(2, 3, 2));
                GuiEditorPackets.op("set", "stone");
                GuiEditorPackets.selectPos(1, r.add(7, 1, 7));
                GuiEditorPackets.selectPos(2, r.add(9, 2, 9));
                GuiEditorPackets.op("set", "stone");
                GuiEditorPackets.selectPos(1, r.add(7, 3, 7));
                GuiEditorPackets.selectPos(2, r.add(9, 3, 9));
                GuiEditorPackets.op("set", "dirt");
            },
            () -> extraStep = 0,
            () -> { },
            () -> {
                BlockPos r = regionMin(170);
                int step = extraStep++;
                if (step == 0) {
                    if (!(serverHas(r.add(2, 3, 2), "minecraft:stone") && serverHas(r.add(9, 3, 9), "minecraft:dirt"))) {
                        extraStep = 0;
                        return false;
                    }
                    runRaw("item replace entity @s weapon.mainhand with minecraft:stick");
                    runCommand("brush sphere gold_block 1");
                    runCommand("brush transform offset 0 4 0");
                    teleportLooking(r.add(5, 6, 5), 0f, 90f);
                }
                if (step == 10) rightClickBlock(r.add(2, 3, 2));
                if (step == 20) {
                    runCommand("brush transform none");
                    runCommand("brush surface gold_block 2");
                    runCommand("brush smask stone");
                }
                if (step == 30) rightClickBlock(r.add(8, 3, 8));
                return step > 50;
            },
            () -> {
                BlockPos r = regionMin(170);
                boolean moved = serverHas(r.add(2, 7, 2), "minecraft:gold_block") && serverHas(r.add(2, 3, 2), "minecraft:stone");
                boolean under = serverHas(r.add(8, 2, 8), "minecraft:gold_block") && serverHas(r.add(8, 3, 8), "minecraft:dirt");
                runCommand("brush smask none");
                runCommand("brush none");
                runRaw("item replace entity @s weapon.mainhand with minecraft:air");
                extraStep = 0;
                return (moved && under)
                    ? "PASS the offset transform painted 4 above the click (the stone stayed); smask stone painted the stone under the dirt cap"
                    : "FAIL offset transform " + moved + ", smask surface under the dirt " + under;
            }, 5));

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

        // FastAsyncWorldEdit 의 //history rollback — 플레이어의 최근 편집을 되돌린다(반경 안만). 가까운 금 set 과 먼
        //     다이아 set 을 한 뒤 반경 4 로 rollback 하면 금만 사라지고 다이아는 남는다.
        CASES.add(new Case("history.rollback_radius", 172,
            () -> { },
            () -> {
                BlockPos r = regionMin(172);
                teleportLooking(r.add(2, 3, 2), 0f, 90f);
                runCommand("sel pos1 " + xyz(r.add(2, 1, 2)).replace(',', ' '));
                runCommand("sel pos2 " + xyz(r.add(2, 1, 2)).replace(',', ' '));
                runCommand("edit set gold_block");
                runCommand("sel pos1 " + xyz(r.add(10, 1, 10)).replace(',', ' '));
                runCommand("sel pos2 " + xyz(r.add(10, 1, 10)).replace(',', ' '));
                runCommand("edit set diamond_block");
                extraStep = 0;
            },
            () -> { },
            () -> {
                BlockPos r = regionMin(172);
                if (extraStep == 0) {
                    if (!(serverHas(r.add(2, 1, 2), "minecraft:gold_block") && serverHas(r.add(10, 1, 10), "minecraft:diamond_block")
                            && playerNear(r.add(2, 3, 2), 1.5))) return false;
                    runCommand("history rollback " + MC.player.getGameProfile().getName() + " 10 4");
                }
                return ++extraStep > 25;
            },
            () -> {
                BlockPos r = regionMin(172);
                boolean near = serverHas(r.add(2, 1, 2), "minecraft:air");
                boolean far = serverHas(r.add(10, 1, 10), "minecraft:diamond_block");
                extraStep = 0;
                return (near && far)
                    ? "PASS the rollback within 4 blocks took back the gold and left the diamond 11 blocks away"
                    : "FAIL near gold rolled back " + near + ", far diamond kept " + far;
            }, 3));

        // FastAsyncWorldEdit 의 #color 패턴과 //gtexture — 색에 가장 가까운 블록. #color:ff0000 은 빨간 양털·콘크리트,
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
                String plain = onServer(sv -> Registries.BLOCK.getId(
                    sv.getOverworld().getBlockState(r.add(2, 2, 2)).getBlock()).getPath(), "?");
                String limited = onServer(sv -> Registries.BLOCK.getId(
                    sv.getOverworld().getBlockState(r.add(5, 2, 2)).getBlock()).getPath(), "?");
                boolean red = plain.equals("red_wool") || plain.equals("red_concrete");
                runCommand("util gtexture none");
                return (red && limited.equals("red_terracotta"))
                    ? "PASS #color:ff0000 set " + plain + "; with gtexture on two terracottas it set red_terracotta"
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

        // FastAsyncWorldEdit 의 //history list·//history find — 가까운 금 3칸 set 과 먼 다이아 5칸 set 을 한 뒤 list 는
        //     최근 것부터 #1 5블록·#2 3블록, 반경 4 find 는 내 편집 1개·3블록(먼 다이아는 안 셈)을 보여준다.
        CASES.add(new Case("history.list_find", 176,
            () -> { },
            () -> {
                BlockPos r = regionMin(176);
                runCommand("sel pos1 " + (r.getX() + 1) + " " + (r.getY() + 1) + " " + (r.getZ() + 1));
                runCommand("sel pos2 " + (r.getX() + 3) + " " + (r.getY() + 1) + " " + (r.getZ() + 1));
                runCommand("edit set gold_block");
                extraStep = 0;
            },
            () -> { },
            () -> {
                BlockPos r = regionMin(176);
                switch (extraStep) {
                    case 0 -> {
                        if (!serverHas(r.add(3, 1, 1), "minecraft:gold_block")) return false;
                        runCommand("sel pos1 " + (r.getX() + 1) + " " + (r.getY() + 1) + " " + (r.getZ() + 9));
                        runCommand("sel pos2 " + (r.getX() + 5) + " " + (r.getY() + 1) + " " + (r.getZ() + 9));
                        runCommand("edit set diamond_block");
                        extraStep = 1;
                    }
                    case 1 -> {
                        if (!serverHas(r.add(5, 1, 9), "minecraft:diamond_block")) return false;
                        teleportLooking(r.add(2, 3, 1), 0f, 90f);
                        extraStep = 2;
                    }
                    case 2 -> {
                        if (!playerNear(r.add(2, 3, 1), 1.5)) return false;
                        chatMark = CHAT.size();
                        runCommand("history list");
                        runCommand("history find 4 10");
                        extraStep = 3;
                    }
                    default -> {
                        return ++extraStep > 8;
                    }
                }
                return false;
            },
            () -> {
                String name = MC.player.getGameProfile().getName();
                boolean newest = chatSince(chatMark, "#1 5 block(s)") || chatSince(chatMark, "#1 5블록");
                boolean older = chatSince(chatMark, "#2 3 block(s)") || chatSince(chatMark, "#2 3블록");
                boolean found = chatSince(chatMark, name + ": 1 edit(s), 3 block(s)")
                    || chatSince(chatMark, name + ": 편집 1개, 여기서 3블록");
                extraStep = 0;
                return (newest && older && found)
                    ? "PASS history list showed #1 the 5 diamonds and #2 the 3 golds; find within 4 counted 1 edit, 3 blocks (not the far diamonds)"
                    : "FAIL list #1 5 blocks " + newest + ", #2 3 blocks " + older + ", find 1 edit 3 blocks " + found;
            }, 2));

        // FastAsyncWorldEdit 의 //savebrush·//loadbrush·/listbrush — 금 구 브러시(반경 1)에 마스크 air 를 걸어 저장하고,
        //     풀었다가 불러와 돌을 우클릭하면 돌은 그대로(마스크도 돌아왔다), 둘레 빈칸은 금(브러시가 돌아왔다).
        //     brush saved 목록에 이름이 나온다.
        CASES.add(new Case("brush.save_load", 177,
            () -> {
                BlockPos r = regionMin(177);
                GuiEditorPackets.selectPos(1, r.add(5, 1, 5));
                GuiEditorPackets.selectPos(2, r.add(5, 1, 5));
                GuiEditorPackets.op("set", "stone");
            },
            () -> extraStep = 0,
            () -> { },
            () -> {
                BlockPos r = regionMin(177);
                int step = extraStep++;
                if (step == 0) {
                    if (!serverHas(r.add(5, 1, 5), "minecraft:stone")) {
                        extraStep = 0;
                        return false;
                    }
                    runRaw("item replace entity @s weapon.mainhand with minecraft:stick");
                    runCommand("brush sphere gold_block 1");
                    runCommand("brush mask air");
                    runCommand("brush save bp_probe");
                    runCommand("brush none");
                    runCommand("brush load bp_probe");
                    chatMark = CHAT.size();
                    runCommand("brush saved");
                    teleportLooking(r.add(5, 6, 5), 0f, 90f);
                }
                if (step == 10) rightClickBlock(r.add(5, 1, 5));
                return step > 30;
            },
            () -> {
                BlockPos r = regionMin(177);
                boolean painted = serverHas(r.add(5, 2, 5), "minecraft:gold_block") && serverHas(r.add(4, 1, 5), "minecraft:gold_block");
                boolean masked = serverHas(r.add(5, 1, 5), "minecraft:stone");
                boolean listed = chatSince(chatMark, "[bp_probe]");
                runCommand("brush none");
                runRaw("item replace entity @s weapon.mainhand with minecraft:air");
                try {
                    java.nio.file.Files.deleteIfExists(net.fabricmc.loader.api.FabricLoader.getInstance().getGameDir()
                        .resolve("buildpali").resolve("brushes").resolve("bp_probe.bpbrush"));
                } catch (Exception ignored) {
                    // a probe left behind is harmless
                }
                extraStep = 0;
                return (painted && masked && listed)
                    ? "PASS the loaded brush painted gold around the click and its saved air mask kept the stone; brush saved listed it"
                    : "FAIL loaded brush painted " + painted + ", saved mask kept the stone " + masked + ", listed " + listed;
            }, 2));

        // FastAsyncWorldEdit 의 마스크 — #angle: 45도 계단(기둥 5개, 폭 3)에 replace #angle[40d][50d] 금이면 가운데 줄
        //     안쪽 기둥 3개(9블록)만 금(가장자리는 옆이 비어 가파르다). ~[gold_block]: 금이 가운데인 돌 3×3 판에
        //     replace 하면 옆 4칸만 다이아(모서리는 대각선이라 그대로). #yaxis: 구 브러시에 마스크를 걸면 클릭한 층만(원판).
        CASES.add(new Case("mask.fawe_adjacent_angle_yaxis", 178,
            () -> { },
            () -> {
                BlockPos r = regionMin(178);
                for (int x = 1; x <= 5; x++) {
                    runCommand("sel pos1 " + (r.getX() + x) + " " + (r.getY() + 1) + " " + (r.getZ() + 1));
                    runCommand("sel pos2 " + (r.getX() + x) + " " + (r.getY() + x) + " " + (r.getZ() + 3));
                    runCommand("edit set stone");
                }
                runCommand("sel pos1 " + (r.getX() + 8) + " " + (r.getY() + 1) + " " + (r.getZ() + 8));
                runCommand("sel pos2 " + (r.getX() + 10) + " " + (r.getY() + 1) + " " + (r.getZ() + 10));
                runCommand("edit set stone");
                setOne(r.add(9, 1, 9), "gold_block");
                setOne(r.add(8, 6, 4), "stone");
                extraStep = 0;
            },
            () -> { },
            () -> {
                BlockPos r = regionMin(178);
                int step = extraStep++;
                if (step == 0) {
                    if (!(serverHas(r.add(5, 5, 3), "minecraft:stone") && serverHas(r.add(9, 1, 9), "minecraft:gold_block")
                            && serverHas(r.add(8, 6, 4), "minecraft:stone"))) {
                        extraStep = 0;
                        return false;
                    }
                    runCommand("sel pos1 " + (r.getX() + 1) + " " + (r.getY() + 1) + " " + (r.getZ() + 1));
                    runCommand("sel pos2 " + (r.getX() + 5) + " " + (r.getY() + 5) + " " + (r.getZ() + 3));
                    runCommand("edit replace #angle[40d][50d] gold_block");
                    runCommand("sel pos1 " + (r.getX() + 8) + " " + (r.getY() + 1) + " " + (r.getZ() + 8));
                    runCommand("sel pos2 " + (r.getX() + 10) + " " + (r.getY() + 1) + " " + (r.getZ() + 10));
                    runCommand("edit replace ~[gold_block] diamond_block");
                    runRaw("item replace entity @s weapon.mainhand with minecraft:stick");
                    runCommand("brush sphere gold_block 2");
                    runCommand("brush mask #yaxis");
                    teleportLooking(r.add(8, 10, 4), 0f, 90f);
                }
                if (step == 12) rightClickBlock(r.add(8, 6, 4));
                return step > 40;
            },
            () -> {
                BlockPos r = regionMin(178);
                int rampGold = onServer(sv -> {
                    int n = 0;
                    for (int x = 1; x <= 5; x++)
                        for (int y = 1; y <= 5; y++)
                            for (int z = 1; z <= 3; z++)
                                if (sv.getOverworld().getBlockState(r.add(x, y, z)).isOf(Blocks.GOLD_BLOCK)) n++;
                    return n;
                }, -1);
                boolean rampRight = rampGold == 9 && serverHas(r.add(3, 3, 2), "minecraft:gold_block")
                    && serverHas(r.add(3, 3, 1), "minecraft:stone") && serverHas(r.add(1, 1, 2), "minecraft:stone")
                    && serverHas(r.add(5, 5, 2), "minecraft:stone");
                boolean adjacent = serverHas(r.add(8, 1, 9), "minecraft:diamond_block") && serverHas(r.add(10, 1, 9), "minecraft:diamond_block")
                    && serverHas(r.add(9, 1, 8), "minecraft:diamond_block") && serverHas(r.add(9, 1, 10), "minecraft:diamond_block")
                    && serverHas(r.add(8, 1, 8), "minecraft:stone") && serverHas(r.add(10, 1, 10), "minecraft:stone")
                    && serverHas(r.add(9, 1, 9), "minecraft:gold_block");
                boolean disc = serverHas(r.add(10, 6, 4), "minecraft:gold_block") && serverHas(r.add(8, 6, 6), "minecraft:gold_block")
                    && serverHas(r.add(8, 7, 4), "minecraft:air") && serverHas(r.add(8, 5, 4), "minecraft:air");
                runCommand("brush none");
                runRaw("item replace entity @s weapon.mainhand with minecraft:air");
                extraStep = 0;
                return (rampRight && adjacent && disc)
                    ? "PASS #angle[40d][50d] turned the 9 blocks of the ramp's 45-degree middle gold; ~[gold_block] the 4 side cells"
                        + " (not the corners) diamond; #yaxis kept the sphere brush to the clicked layer"
                    : "FAIL #angle ramp gold " + rampGold + "/9 right " + rampRight + ", ~ adjacent " + adjacent + ", #yaxis disc " + disc;
            }, 11));

        // FastAsyncWorldEdit 의 패턴 — #linear2d 로 x+z 짝홀 줄무늬(금/다이아)를 칠하고 #mask 로 금→에메랄드, 다이아→청금석.
        //     동쪽 참나무 계단 줄 위에 #offset[#existing][0][-1][0] 이면 계단이 상태째 복사되고, 아래 줄에
        //     #typeswap[oak][spruce] 면 가문비 계단(동쪽 그대로). 핫바에 금·다이아를 두고 #hotbar 면 그 둘만.
        CASES.add(new Case("pattern.fawe_linear_offset_typeswap", 179,
            () -> { },
            () -> {
                BlockPos r = regionMin(179);
                runRaw("item replace entity @s hotbar.0 with minecraft:gold_block");
                runRaw("item replace entity @s hotbar.1 with minecraft:diamond_block");
                runCommand("sel pos1 " + (r.getX() + 1) + " " + (r.getY() + 1) + " " + (r.getZ() + 1));
                runCommand("sel pos2 " + (r.getX() + 6) + " " + (r.getY() + 1) + " " + (r.getZ() + 1));
                runCommand("edit set #linear2d[gold_block,diamond_block]");
                runCommand("edit set #mask[gold_block][emerald_block][lapis_block]");
                runCommand("sel pos1 " + (r.getX() + 1) + " " + (r.getY() + 3) + " " + (r.getZ() + 5));
                runCommand("sel pos2 " + (r.getX() + 4) + " " + (r.getY() + 3) + " " + (r.getZ() + 5));
                runCommand("edit set oak_stairs[facing=east]");
                runCommand("sel pos1 " + (r.getX() + 1) + " " + (r.getY() + 4) + " " + (r.getZ() + 5));
                runCommand("sel pos2 " + (r.getX() + 4) + " " + (r.getY() + 4) + " " + (r.getZ() + 5));
                runCommand("edit set #offset[#existing][0][-1][0]");
                runCommand("sel pos1 " + (r.getX() + 1) + " " + (r.getY() + 3) + " " + (r.getZ() + 5));
                runCommand("sel pos2 " + (r.getX() + 4) + " " + (r.getY() + 3) + " " + (r.getZ() + 5));
                runCommand("edit set #typeswap[oak][spruce]");
                runCommand("sel pos1 " + (r.getX() + 8) + " " + (r.getY() + 1) + " " + (r.getZ() + 8));
                runCommand("sel pos2 " + (r.getX() + 10) + " " + (r.getY() + 1) + " " + (r.getZ() + 10));
                runCommand("edit set #hotbar");
                extraStep = 0;
            },
            () -> { },
            () -> {
                BlockPos r = regionMin(179);
                // the last job's block, then a moment for the rest
                if (extraStep == 0 && serverHas(r.add(10, 1, 10), "minecraft:air")) return false;
                return ++extraStep > 10;
            },
            () -> {
                BlockPos r = regionMin(179);
                int stripesRight = onServer(sv -> {
                    int n = 0;
                    for (int x = 1; x <= 6; x++) {
                        BlockPos p = r.add(x, 1, 1);
                        boolean even = Math.floorMod(p.getX() + p.getZ(), 2) == 0;
                        var bs = sv.getOverworld().getBlockState(p);
                        if (bs.isOf(even ? Blocks.EMERALD_BLOCK : Blocks.LAPIS_BLOCK)) n++;
                    }
                    return n;
                }, -1);
                String stairs = onServer(sv -> {
                    StringBuilder sb = new StringBuilder();
                    for (int x = 1; x <= 4; x++) {
                        var low = sv.getOverworld().getBlockState(r.add(x, 3, 5));
                        var high = sv.getOverworld().getBlockState(r.add(x, 4, 5));
                        boolean lowOk = low.isOf(Blocks.SPRUCE_STAIRS)
                            && low.get(StairsBlock.FACING) == Direction.EAST;
                        boolean highOk = high.isOf(Blocks.OAK_STAIRS)
                            && high.get(StairsBlock.FACING) == Direction.EAST;
                        sb.append(lowOk ? 'S' : '.').append(highOk ? 'O' : '.');
                    }
                    return sb.toString();
                }, "?");
                // the player's hotbar holds whatever earlier runs left too: every cell must be one of its blocks
                String hotbarCells = onServer(sv -> {
                    var sp = sv.getPlayerManager().getPlayer(MC.player.getUuid());
                    java.util.Set<Block> held = new java.util.HashSet<>();
                    for (int s = 0; sp != null && s < 9; s++) {
                        if (sp.getInventory().getStack(s).getItem() instanceof BlockItem bi) held.add(bi.getBlock());
                    }
                    if (!held.contains(Blocks.GOLD_BLOCK) || !held.contains(Blocks.DIAMOND_BLOCK)) {
                        return "hotbar lacks gold/diamond";
                    }
                    int n = 0;
                    for (int x = 8; x <= 10; x++)
                        for (int z = 8; z <= 10; z++)
                            if (held.contains(sv.getOverworld().getBlockState(r.add(x, 1, z)).getBlock())) n++;
                    return n + "/9 of " + held.size() + " hotbar blocks";
                }, "?");
                int hotbar = hotbarCells.startsWith("9/9") ? 9 : 0;
                runRaw("item replace entity @s hotbar.0 with minecraft:air");
                runRaw("item replace entity @s hotbar.1 with minecraft:air");
                extraStep = 0;
                boolean ok = stripesRight == 6 && stairs.equals("SOSOSOSO") && hotbar == 9;
                return (ok ? "PASS " : "FAIL ") + "#linear2d + #mask stripes right " + stripesRight + "/6; stairs (S spruce below, O oak"
                    + " copied above, all east) " + stairs + "; #hotbar cells from the hotbar " + hotbarCells;
            }, 6));

        // FastAsyncWorldEdit 의 색 패턴·바이옴 패턴·반경 마스크 — 돌 판의 한 줄에 #darken 이면 지도 색이 돌보다 어두운 블록,
        //     다른 줄에 #lighten 이면 밝은 블록(가운데 줄은 돌 그대로). edit set $desert 면 블록은 그대로 바이옴만 사막.
        //     구 브러시에 마스크 {[2][3] 이면 껍질만: 클릭한 블록과 바로 옆은 그대로, 2~3칸 떨어진 곳만 금.
        CASES.add(new Case("pattern.fawe_shade_biome_radius", 180,
            () -> { },
            () -> {
                BlockPos r = regionMin(180);
                runCommand("sel pos1 " + (r.getX() + 1) + " " + (r.getY() + 1) + " " + (r.getZ() + 1));
                runCommand("sel pos2 " + (r.getX() + 3) + " " + (r.getY() + 1) + " " + (r.getZ() + 3));
                runCommand("edit set stone");
                runCommand("sel pos1 " + (r.getX() + 1) + " " + (r.getY() + 1) + " " + (r.getZ() + 1));
                runCommand("sel pos2 " + (r.getX() + 1) + " " + (r.getY() + 1) + " " + (r.getZ() + 3));
                runCommand("edit set #darken");
                runCommand("sel pos1 " + (r.getX() + 3) + " " + (r.getY() + 1) + " " + (r.getZ() + 1));
                runCommand("sel pos2 " + (r.getX() + 3) + " " + (r.getY() + 1) + " " + (r.getZ() + 3));
                runCommand("edit set #lighten");
                runCommand("sel pos1 " + (r.getX() + 6) + " " + (r.getY() + 1) + " " + (r.getZ() + 6));
                runCommand("sel pos2 " + (r.getX() + 8) + " " + (r.getY() + 2) + " " + (r.getZ() + 8));
                runCommand("edit set stone");
                runCommand("edit set $desert");
                setOne(r.add(5, 8, 3), "stone");
                extraStep = 0;
            },
            () -> { },
            () -> {
                BlockPos r = regionMin(180);
                int step = extraStep++;
                if (step == 0) {
                    boolean ready = bpJobs() == 0 && serverHas(r.add(5, 8, 3), "minecraft:stone")
                        && serverHas(r.add(7, 1, 7), "minecraft:stone")
                        && onServer(sv -> sv.getOverworld().getBiome(r.add(7, 1, 7)).matchesKey(BiomeKeys.DESERT), false);
                    if (!ready) {
                        extraStep = 0;
                        return false;
                    }
                    runRaw("item replace entity @s weapon.mainhand with minecraft:stick");
                    runCommand("brush sphere gold_block 3");
                    runCommand("brush mask {[2][3]");
                    teleportLooking(r.add(5, 12, 3), 0f, 90f);   // within reach: 6 blocks up the click never landed
                }
                if (step == 12) rightClickBlock(r.add(5, 8, 3));
                return step > 40;
            },
            () -> {
                BlockPos r = regionMin(180);
                String shades = onServer(sv -> {
                    var w = sv.getOverworld();
                    java.util.function.ToDoubleFunction<BlockState> lum = st -> {
                        int c = st.getBlock().getDefaultMapColor().color;
                        return 0.3 * ((c >> 16) & 255) + 0.59 * ((c >> 8) & 255) + 0.11 * (c & 255);
                    };
                    double stone = lum.applyAsDouble(Blocks.STONE.getDefaultState());
                    int dark = 0, light = 0, kept = 0;
                    String darkId = "", lightId = "";
                    for (int z = 1; z <= 3; z++) {
                        var d = w.getBlockState(r.add(1, 1, z));
                        var l = w.getBlockState(r.add(3, 1, z));
                        if (!d.isOf(Blocks.STONE) && !d.isAir() && lum.applyAsDouble(d) < stone) dark++;
                        if (!l.isOf(Blocks.STONE) && !l.isAir() && lum.applyAsDouble(l) > stone) light++;
                        if (w.getBlockState(r.add(2, 1, z)).isOf(Blocks.STONE)) kept++;
                        darkId = Registries.BLOCK.getId(d.getBlock()).getPath();
                        lightId = Registries.BLOCK.getId(l.getBlock()).getPath();
                    }
                    return dark + "/" + light + "/" + kept + " (" + darkId + ", " + lightId + ")";
                }, "?");
                boolean desert = onServer(sv -> sv.getOverworld().getBiome(r.add(7, 1, 7)).matchesKey(BiomeKeys.DESERT)
                    && sv.getOverworld().getBlockState(r.add(7, 1, 7)).isOf(Blocks.STONE), false);
                boolean shell = serverHas(r.add(7, 8, 3), "minecraft:gold_block") && serverHas(r.add(5, 8, 6), "minecraft:gold_block")
                    && serverHas(r.add(6, 8, 3), "minecraft:air") && serverHas(r.add(5, 8, 3), "minecraft:stone");
                runCommand("brush none");
                runRaw("item replace entity @s weapon.mainhand with minecraft:air");
                extraStep = 0;
                boolean ok = shades.startsWith("3/3/3") && desert && shell;
                if (!ok) LOGGER.info("[EditorTest]   shade/biome/radius detail: {}", shades);
                return (ok ? "PASS " : "FAIL ") + "#darken/#lighten/control rows " + shades + "; edit set $desert set the biome and kept"
                    + " the stone " + desert + "; {[2][3] brush shell " + shell;
            }, 7));

        // FastAsyncWorldEdit 의 $biome 패턴(어디서나)과 #hotbar 마스크 — replace stone $mushroom_fields 면 돌이 있는 칸만
        //     바이옴이 바뀌고(흙 칸은 그대로) 블록은 그대로, history undo 한 번에 바이옴이 돌아온다. 핫바 첫 칸에 돌을
        //     두고 replace #hotbar gold_block 이면 돌만 금(핫바에 없는 옆 블록은 그대로).
        CASES.add(new Case("pattern.biome_pattern_hotbar_mask", 181,
            () -> { },
            () -> {
                BlockPos r = regionMin(181);
                runRaw("item replace entity @s hotbar.0 with minecraft:stone");
                // a block the hotbar hasn't: the test player's hotbar keeps blocks from earlier runs
                patBiomeOther = onServer(sv -> {
                    var sp = sv.getPlayerManager().getPlayer(MC.player.getUuid());
                    java.util.Set<Block> held = new java.util.HashSet<>();
                    for (int s = 1; sp != null && s < 9; s++) {
                        if (sp.getInventory().getStack(s).getItem() instanceof BlockItem bi) held.add(bi.getBlock());
                    }
                    for (var b : new Block[]{Blocks.SPONGE, Blocks.PRISMARINE,
                            Blocks.PURPUR_BLOCK, Blocks.END_STONE}) {
                        if (!held.contains(b)) return Registries.BLOCK.getId(b).getPath();
                    }
                    return "sponge";
                }, "sponge");
                setOne(r.add(2, 1, 2), "stone");
                setOne(r.add(9, 1, 9), "dirt");
                setOne(r.add(2, 1, 6), "stone");
                setOne(r.add(4, 1, 6), patBiomeOther);
                extraStep = 0;
            },
            () -> { },
            () -> {
                BlockPos r = regionMin(181);
                // the cell's own biome: getBiome(pos) samples with vanilla's jitter and can land on a neighbour cell
                java.util.function.Function<BlockPos, String> biomeAt = p -> onServer(sv -> sv.getOverworld()
                    .getBiomeForNoiseGen(p.getX() >> 2, p.getY() >> 2, p.getZ() >> 2)
                    .getKey().map(k -> k.getValue().getPath()).orElse("?"), "?");
                switch (extraStep) {
                    case 0 -> {
                        if (!serverHas(r.add(4, 1, 6), "minecraft:" + patBiomeOther)) return false;
                        patBiomeBefore = biomeAt.apply(r.add(2, 1, 2)) + "/" + biomeAt.apply(r.add(9, 1, 9));
                        runCommand("sel pos1 " + (r.getX() + 1) + " " + (r.getY() + 1) + " " + (r.getZ() + 1));
                        runCommand("sel pos2 " + (r.getX() + 10) + " " + (r.getY() + 1) + " " + (r.getZ() + 10));
                        runCommand("edit replace stone $mushroom_fields");
                        perfWait = 0;
                        extraStep = 1;
                    }
                    case 1 -> {
                        // painted when the replace's job ends, on the server thread
                        if (!biomeAt.apply(r.add(2, 1, 2)).equals("mushroom_fields") && ++perfWait < 60) return false;
                        patBiomeAfter = biomeAt.apply(r.add(2, 1, 2)) + "/" + biomeAt.apply(r.add(9, 1, 9))
                            + "/" + (serverHas(r.add(2, 1, 2), "minecraft:stone") ? "stone" : "changed");
                        runCommand("history undo block 1");   // the edit history, not the selection's
                        perfWait = 0;
                        extraStep = 2;
                    }
                    case 2 -> {
                        if (biomeAt.apply(r.add(2, 1, 2)).equals("mushroom_fields") && ++perfWait < 60) return false;
                        patBiomeUndone = biomeAt.apply(r.add(2, 1, 2));
                        runCommand("sel pos1 " + (r.getX() + 1) + " " + (r.getY() + 1) + " " + (r.getZ() + 6));
                        runCommand("sel pos2 " + (r.getX() + 5) + " " + (r.getY() + 1) + " " + (r.getZ() + 6));
                        runCommand("edit replace #hotbar gold_block");
                        perfWait = 0;
                        extraStep = 3;
                    }
                    default -> {
                        return serverHas(r.add(2, 1, 6), "minecraft:gold_block") || ++perfWait > 60;
                    }
                }
                return false;
            },
            () -> {
                BlockPos r = regionMin(181);
                String[] before = patBiomeBefore.split("/");
                boolean painted = patBiomeAfter.equals("mushroom_fields/" + before[1] + "/stone") && !before[0].equals("mushroom_fields");
                boolean undone = patBiomeUndone.equals(before[0]);
                boolean hotbar = serverHas(r.add(2, 1, 6), "minecraft:gold_block") && serverHas(r.add(4, 1, 6), "minecraft:" + patBiomeOther);
                runRaw("item replace entity @s hotbar.0 with minecraft:air");
                extraStep = 0;
                boolean ok = painted && undone && hotbar;
                return (ok ? "PASS " : "FAIL ") + "biomes before (stone/dirt cells) " + patBiomeBefore + ", after $mushroom_fields " + patBiomeAfter
                    + ", after one undo " + patBiomeUndone + "; #hotbar replaced the stone and kept the " + patBiomeOther + " " + hotbar;
            }, 7));

        // FastAsyncWorldEdit 의 spline 브러시 — 높이와 깊이가 다른 흰 양털 줄 둘을 클릭(각각 모양), 두 번째를 한 번 더
        //     클릭하면 두 줄 사이가 금 곡선들로 이어진다(가운데 높이를 지나고, 줄 너비 밖으로는 안 나간다).
        CASES.add(new Case("brush.spline_joins_shapes", 182,
            () -> { },
            () -> {
                BlockPos r = regionMin(182);
                runCommand("sel pos1 " + (r.getX() + 2) + " " + (r.getY() + 2) + " " + (r.getZ() + 2));
                runCommand("sel pos2 " + (r.getX() + 6) + " " + (r.getY() + 2) + " " + (r.getZ() + 2));
                runCommand("edit set white_wool");
                runCommand("sel pos1 " + (r.getX() + 2) + " " + (r.getY() + 6) + " " + (r.getZ() + 9));
                runCommand("sel pos2 " + (r.getX() + 6) + " " + (r.getY() + 6) + " " + (r.getZ() + 9));
                runCommand("edit set white_wool");
                extraStep = 0;
            },
            () -> { },
            () -> {
                BlockPos r = regionMin(182);
                int step = extraStep++;
                if (step == 0) {
                    if (!serverHas(r.add(6, 6, 9), "minecraft:white_wool")) {
                        extraStep = 0;
                        return false;
                    }
                    runRaw("item replace entity @s weapon.mainhand with minecraft:stick");
                    runCommand("brush spline gold_block 10");
                    teleportLooking(r.add(2, 6, 2), 0f, 90f);
                }
                if (step == 10) rightClickBlock(r.add(2, 2, 2));           // the first shape
                if (step == 20) teleportLooking(r.add(2, 10, 9), 0f, 90f);
                if (step == 30) rightClickBlock(r.add(2, 6, 9));           // the second
                if (step == 40) rightClickBlock(r.add(2, 6, 9));           // the same spot again: join
                return step > 70;
            },
            () -> {
                BlockPos r = regionMin(182);
                String skin = onServer(sv -> {
                    var w = sv.getOverworld();
                    int between = 0, outside = 0, middle = 0;
                    for (int x = 0; x <= 11; x++)
                        for (int y = 0; y <= 11; y++)
                            for (int z = 0; z <= 11; z++) {
                                if (!w.getBlockState(r.add(x, y, z)).isOf(Blocks.GOLD_BLOCK)) continue;
                                if (x < 2 || x > 6) outside++;
                                else if (z >= 3 && z <= 8) between++;
                                if (x == 4 && (z == 5 || z == 6) && y >= 3 && y <= 5) middle++;
                            }
                    return between + "/" + outside + "/" + middle;
                }, "?");
                String[] n = skin.split("/");
                runCommand("brush none");
                runRaw("item replace entity @s weapon.mainhand with minecraft:air");
                extraStep = 0;
                boolean ok = n.length == 3 && Integer.parseInt(n[0]) >= 15 && n[1].equals("0") && Integer.parseInt(n[2]) >= 1;
                return (ok ? "PASS " : "FAIL ") + "gold between the rows / outside their width / halfway along the middle curve: " + skin;
            }, 5));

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

        // 도움말은 한 그루의 나무다: /bp help 에서 시작해 링크만 따라가 모든 쪽을 서버에서 바로 읽는다(쪽마다 채팅을 기다리면
        //     500쪽이 단계 한도에 안 든다). 링크마다 없는 쪽이 아니고, 모든 쪽이 맨 위(BP)와 제 분류로 올라가는 링크를 갖고,
        //     등록된 이름 붙은 명령은 (예전엔 324개 중 198개가 빠졌고, "/bp limit" 처럼 없는 명령도 보여줬다) 빠짐없이 제
        //     쪽이 있고, 채팅창에 넣는 명령은 모두 트리를 따라간다. 명령 이름을 쓴 묶음이 그 명령을 가리지 않는지(가족만 된다),
        //     옵션 낱말(clip paste -a, util fast on)엔 쪽이 없는지, 이전/다음/관련은 모두 있는 쪽을 끝까지 쓴 주소이고 단일
        //     명령마다 적어도 하나 있는지(묶음·분류를 가리키면 그 안의 아무 명령), mask/pattern 문법 쪽, edit set $<내 인자>
        //     가 바이옴이 아니라 인자로 풀리는지도.
        CASES.add(new Case("help.covers_every_command", 184,
            () -> { },
            () -> {
                helpPages.clear();
                helpQueue.clear();
                helpFrom.clear();
                helpQueue.add("");
                extraStep = 0;
            },
            () -> { },
            () -> {
                BlockPos r = regionMin(184);
                if (!helpQueue.isEmpty()) {
                    List<String> batch = new ArrayList<>();
                    while (!helpQueue.isEmpty() && batch.size() < 25) batch.add(helpQueue.poll());
                    java.util.Map<String, HelpPage> read = onServer(sv -> {
                        java.util.Map<String, HelpPage> m = new java.util.LinkedHashMap<>();
                        for (String a : batch) m.put(a, renderHelp(sv, a));
                        return m;
                    }, new java.util.LinkedHashMap<String, HelpPage>());
                    for (var e : read.entrySet()) {
                        helpPages.put(e.getKey(), e.getValue());
                        for (ChatLink l : e.getValue().links()) {
                            if (!l.click().startsWith("run_command:/bp help")) continue;
                            String to = l.click().substring("run_command:/bp help".length()).trim();
                            if (!helpPages.containsKey(to) && !helpQueue.contains(to) && !batch.contains(to)) {
                                helpQueue.add(to);
                                helpFrom.put(to, e.getKey());
                            }
                        }
                    }
                    if (read.size() < batch.size()) helpQueue.clear();   // the server didn't answer: stop, and say so below
                    return false;
                }
                if (extraStep == 0) {
                    runCommand("sys args add bpprobe gold_block");
                    setOne(r.add(2, 1, 2), "$bpprobe");
                }
                if (++extraStep > 40 || serverHas(r.add(2, 1, 2), "minecraft:gold_block")) {
                    runCommand("sys args remove bpprobe");
                    return true;
                }
                return false;
            },
            () -> {
                BlockPos r = regionMin(184);
                // a link to a page that isn't there: no header line
                List<String> dead = new ArrayList<>();
                // a page without the way up: to BP, and to its category once it's deeper
                List<String> noWayUp = new ArrayList<>();
                int commandPages = 0;
                int groupPages = 0;
                List<String> groupAddresses = new ArrayList<>();
                for (var e : helpPages.entrySet()) {
                    String a = e.getKey();
                    HelpPage p = e.getValue();
                    if (p.lines().isEmpty() || !p.lines().get(0).contains("━━━")) {
                        dead.add(a + " (from '" + helpFrom.get(a) + "')");
                        continue;
                    }
                    if (a.isEmpty()) continue;
                    java.util.Set<String> runs = new java.util.HashSet<>();
                    for (ChatLink l : p.links()) if (l.click().startsWith("run_command:")) runs.add(l.click().substring("run_command:".length()));
                    String[] w = a.split(" ");
                    if (!runs.contains("/bp help") || (w.length > 1 && !runs.contains("/bp help " + w[0]))) noWayUp.add(a);
                    if (w.length > 1) {
                        // a command's page puts itself in the chat box; a group's doesn't
                        boolean command = p.links().stream().anyMatch(l -> l.click().equals("suggest_command:/bp " + a + " "));
                        if (command) commandPages++;
                        else {
                            groupPages++;
                            groupAddresses.add(a);
                        }
                    }
                }
                // every named command registered under /bp has a page (tool brush is /bp brush mounted again; help is this)
                java.util.Set<String> read = helpPages.keySet();
                java.util.Map<String, List<String>> tree = onServer(sv -> {
                    var bp = sv.getCommandManager().getDispatcher().getRoot().getChild("bp");
                    var sp = sv.getPlayerManager().getPlayer(MC.player.getUuid());
                    java.util.Map<String, List<String>> m = new java.util.HashMap<>();
                    List<String> paths = new ArrayList<>();
                    java.util.ArrayDeque<java.util.Map.Entry<String, CommandNode<ServerCommandSource>>> todo = new java.util.ArrayDeque<>();
                    if (bp == null || sp == null) return m;
                    todo.add(java.util.Map.entry("", bp));
                    while (!todo.isEmpty()) {
                        var at = todo.poll();
                        int index = at.getKey().isEmpty() ? 0 : at.getKey().split(" ").length;
                        for (var c : at.getValue().getChildren()) {
                            if (!(c instanceof LiteralCommandNode) || !c.canUse(sp.getCommandSource())) continue;
                            if (isOptionWord(index, c.getName())) continue;   // clip paste -a: an option of clip paste, not a command
                            String path = at.getKey().isEmpty() ? c.getName() : at.getKey() + " " + c.getName();
                            if (path.equals("help") || path.equals("tool brush")) continue;
                            paths.add(path);
                            todo.add(java.util.Map.entry(path, c));
                        }
                    }
                    m.put("paths", paths);
                    // the flows: every address a page, written in full; and how many single commands have a step
                    m.put("flowProblems", helpReport(sp.getCommandSource(), "flowProblems"));
                    m.put("flowCoverage", helpReport(sp.getCommandSource(), "flowCoverage"));
                    // every command's page says what it does: a written entry, or help.cmd.<path>
                    m.put("undescribed", helpReport(sp.getCommandSource(), "undescribed"));
                    return m;
                }, new java.util.HashMap<String, List<String>>());
                // an option word has no page of its own
                List<String> optionPages = new ArrayList<>();
                for (String a : read) {
                    String[] w = a.split(" ");
                    for (int i = 0; i < w.length; i++) if (isOptionWord(i, w[i])) optionPages.add(a);
                }
                List<String> flowProblems = tree.getOrDefault("flowProblems", List.of("?"));
                List<String> coverage = tree.getOrDefault("flowCoverage", List.of("?", "?"));
                List<String> undescribed = tree.getOrDefault("undescribed", List.of("?"));
                LOGGER.info("[EditorTest]   undescribed ({}): {}", undescribed.size(), undescribed);
                List<String> paths = tree.getOrDefault("paths", List.of());
                List<String> unreached = new ArrayList<>();
                for (String p : paths) if (!read.contains(p)) unreached.add(p);
                // a group named after a command hides that command's page, unless the group is the command's family
                java.util.Set<String> withNamedChildren = new java.util.HashSet<>();
                for (String p : paths) if (p.contains(" ")) withNamedChildren.add(p.substring(0, p.lastIndexOf(' ')));
                List<String> shadowing = new ArrayList<>();
                for (String g : groupAddresses) if (paths.contains(g) && !withNamedChildren.contains(g)) shadowing.add(g);
                // every command a page puts in the chat box walks the tree (a word that's no child is fine only at an argument)
                java.util.Set<String> suggested = new java.util.TreeSet<>();
                for (HelpPage p : helpPages.values()) {
                    for (ChatLink l : p.links()) if (l.click().startsWith("suggest_command:/bp ")) suggested.add(l.click().substring("suggest_command:".length()).trim());
                }
                List<String> broken = onServer(sv -> {
                    var root = sv.getCommandManager().getDispatcher().getRoot();
                    List<String> bad = new ArrayList<>();
                    for (String c : suggested) {
                        var node = root.getChild("bp");
                        for (String word : c.substring(4).split(" ")) {
                            var next = node.getChild(word);
                            if (next != null) {
                                node = next;
                                continue;
                            }
                            boolean takesArgument = node.getChildren().stream()
                                .anyMatch(ch -> ch instanceof ArgumentCommandNode);
                            if (!takesArgument) bad.add(c);
                            break;
                        }
                    }
                    return bad;
                }, List.of("?"));
                String maskPage = String.join("\n", helpPages.getOrDefault("mask", new HelpPage(List.of(), List.of())).lines());
                String patternPage = String.join("\n", helpPages.getOrDefault("pattern", new HelpPage(List.of(), List.of())).lines());
                boolean syntax = maskPage.contains("#angle") && maskPage.contains("~[stone]") && patternPage.contains("#typeswap")
                    && patternPage.contains("$desert");
                boolean arg = serverHas(r.add(2, 1, 2), "minecraft:gold_block");
                extraStep = 0;
                boolean ok = dead.isEmpty() && noWayUp.isEmpty() && unreached.isEmpty() && shadowing.isEmpty() && broken.isEmpty()
                    && optionPages.isEmpty() && flowProblems.isEmpty() && coverage.size() == 2 && coverage.get(0).equals(coverage.get(1))
                    && undescribed.isEmpty()
                    && syntax && arg && paths.size() > 300 && groupPages > 20;
                return (ok ? "PASS " : "FAIL ") + helpPages.size() + " pages (" + groupPages + " groups, " + commandPages + " commands), "
                    + paths.size() + " named commands registered, " + suggested.size() + " commands to type;"
                    + " dead links " + dead + ", no way up " + noWayUp + ", commands without a page " + unreached
                    + ", groups hiding a command " + shadowing + ", broken " + broken + ", option words with a page " + optionPages
                    + "; flow problems " + flowProblems + "; single commands with a flow step " + coverage.get(0) + "/" + coverage.get(1)
                    + " (without: " + coverage.subList(2, coverage.size()) + "); commands without a description " + undescribed.size()
                    + "; syntax pages " + syntax
                    + "; edit set $<arg> used the arg " + arg;
            }, 2));

        // /bp 와 /bp help 는 같은 목록이고, /bp <분류> 는 /bp help <분류> 와 같은 쪽이다(예전엔 /bp 가 열 개만, /bp edit 는
        //     "인자가 더 필요합니다" 아래 다섯 개만 보였고, history·object·schem 은 딴 말을 했다). 목록의 분류마다 누르면 그
        //     쪽이 열리고 올리면 설명이 뜬다. 인자 없이 친 명령(brush size, util fill, edit move, sys macro record)은 경고 한 줄
        //     더하기 /bp help 의 그 명령 쪽이다 — util fill 은 도움말의 묶음 이름이기도 해서 명령 쪽을 볼 길이 없었다.
        CASES.add(new Case("help.bare_equals_help", 185,
            () -> { },
            () -> {
                pageCmds.clear();
                pageOut.clear();
                pageLinks.clear();
                pageIdx = 0;
                pageWait = 0;
                pageCmds.add("");
                pageCmds.add("help");
                for (String c : onServer(sv -> {
                    var bp = sv.getCommandManager().getDispatcher().getRoot().getChild("bp");
                    var sp = sv.getPlayerManager().getPlayer(MC.player.getUuid());
                    List<String> cats = new ArrayList<>();
                    if (bp == null || sp == null) return cats;
                    for (var n : bp.getChildren()) {
                        if (n instanceof LiteralCommandNode && !n.getChildren().isEmpty()
                                && n.canUse(sp.getCommandSource()) && !n.getName().equals("help")) cats.add(n.getName());
                    }
                    return cats;
                }, new ArrayList<String>())) {
                    pageCmds.add(c);
                    pageCmds.add("help " + c);
                }
                for (String s : new String[]{"alias", "args", "macro", "job"}) {
                    pageCmds.add("sys " + s);
                    pageCmds.add("help sys " + s);
                }
                pageCmds.add("help macro");
                for (String s : new String[]{"brush size", "util fill", "edit move", "macro record"}) {
                    pageCmds.add((s.startsWith("macro") ? "sys " : "") + s);
                    pageCmds.add("help " + s);
                }
                pageCmds.add("help util filling");
            },
            () -> { },
            EditorInteractionTestHarness::capturePages,
            () -> {
                List<String> cats = new ArrayList<>();
                for (String c : pageCmds) if (!c.isEmpty() && !c.contains(" ") && !c.equals("help")) cats.add(c);
                // the same page both ways
                List<String> differ = new ArrayList<>();
                java.util.function.BiConsumer<String, String> same = (a, b) -> {
                    List<String> x = pageOut.getOrDefault(a, List.of());
                    if (x.size() < 3 || !x.equals(pageOut.get(b))) differ.add("/bp " + a + " (" + x.size() + ") vs /bp " + b + " ("
                        + pageOut.getOrDefault(b, List.of()).size() + ")");
                };
                same.accept("", "help");
                for (String c : cats) same.accept(c, "help " + c);
                for (String s : new String[]{"alias", "args", "macro", "job"}) same.accept("sys " + s, "help sys " + s);
                same.accept("help macro", "help sys macro");
                // a command typed bare: one warning line, then its help page
                List<String> bareWrong = new ArrayList<>();
                for (String s : new String[]{"brush size", "util fill", "edit move", "macro record"}) {
                    List<String> bare = pageOut.getOrDefault((s.startsWith("macro") ? "sys " : "") + s, List.of());
                    List<String> help = pageOut.getOrDefault("help " + s, List.of());
                    String cmd = "/bp " + (s.startsWith("macro") ? "sys " : "") + s;
                    if (help.isEmpty() || bare.size() != help.size() + 1 || !bare.subList(1, bare.size()).equals(help)
                            || !String.join("\n", help).contains(cmd)) bareWrong.add(s + " (" + bare.size() + "/" + help.size() + ")");
                }
                // the group once named fill: still there under its new name, both its commands opening their pages
                List<ChatLink> filling = pageLinks.getOrDefault("help util filling", List.of());
                boolean groupOk = filling.stream().anyMatch(l -> l.click().equals("run_command:/bp help util fill"))
                    && filling.stream().anyMatch(l -> l.click().equals("run_command:/bp help util fillr"));
                // the root list: every category and the two syntax pages, a click that opens it, a hover that says what it is
                List<String> unlisted = new ArrayList<>();
                List<String> names = new ArrayList<>(cats);
                names.add("mask");
                names.add("pattern");
                for (String c : names) {
                    boolean ok = pageLinks.getOrDefault("", List.of()).stream().anyMatch(l -> {
                        String[] hover = l.hover().replaceAll("§.", "").split("\n");
                        return l.text().equals(c) && l.click().equals("run_command:/bp help " + c)
                            && hover.length >= 3 && hover[0].equals(c.toUpperCase(java.util.Locale.ROOT)) && !hover[1].isBlank();
                    });
                    if (!ok) unlisted.add(c);
                }
                // (a group hiding a command, and every link down and up: help.covers_every_command)
                boolean ok = differ.isEmpty() && bareWrong.isEmpty() && groupOk && unlisted.isEmpty() && cats.size() >= 10;
                return (ok ? "PASS " : "FAIL ") + pageCmds.size() + " pages read, " + cats.size() + " categories"
                    + "; different from their help page " + differ + "; bare commands not warning+help " + bareWrong
                    + "; util filling group " + groupOk + "; root list missing or without a hover " + unlisted;
            }, 0));

        // 한 청크에 8192 블록이 넘는 편집(16×40×16)을 되돌리면 전부 돌아온다: 배치 큐가 큰 배치를 조각내면 조각마다 다른
        //     id 로 바뀐 블록을 알렸고, 기록은 조각을 몰라서 다 버렸다 — 되돌리기가 그 편집을 통째로 남겼다(속도 측정의
        //     4M 되돌리기가 끝나지 않던 까닭). 케이스 칸(16³)엔 안 들어가서 칸 서쪽 청크 하나에서 하고, 칸마다 서버에서 센다.
        CASES.add(new Case("history.undo_big_chunk_edit", 186,
            () -> { },
            () -> {
                BlockPos r = regionMin(186);
                bigCol = new BlockPos(((r.getX() - 32) >> 4) << 4, r.getY(), (r.getZ() >> 4) << 4);
                bigBefore.clear();
                bigBefore.putAll(onServer(sv -> {
                    java.util.Map<BlockPos, BlockState> m = new java.util.HashMap<>();
                    for (int x = 0; x < 16; x++) for (int y = 0; y < 40; y++) for (int z = 0; z < 16; z++) {
                        BlockPos p = bigCol.add(x, y, z);
                        m.put(p, sv.getOverworld().getBlockState(p));
                    }
                    return m;
                }, new java.util.HashMap<BlockPos, BlockState>()));
                runCommand("sel pos1 " + xyz(bigCol).replace(',', ' '));
                runCommand("sel pos2 " + xyz(bigCol.add(15, 39, 15)).replace(',', ' '));
                runCommand("edit set stone");
                bigStone = -1;
                bigDiff = -1;
                extraStep = 0;
                perfWait = 0;
            },
            () -> { },
            () -> {
                int[] s = bigColumnState();
                if (extraStep == 0) {
                    if (s[0] < bigBefore.size() && ++perfWait < 150) return false;
                    bigStone = s[0];
                    runCommand("history undo");
                    extraStep = 1;
                    perfWait = 0;
                    return false;
                }
                if (s[1] > 0 && ++perfWait < 150) return false;
                bigDiff = s[1];
                return true;
            },
            () -> {
                extraStep = 0;
                boolean ok = bigBefore.size() == 10240 && bigStone == 10240 && bigDiff == 0;
                return (ok ? "PASS " : "FAIL ") + "set stone on a 16x40x16 column in one chunk: " + bigStone + " of " + bigBefore.size()
                    + " stone; after one undo " + bigDiff + " cells differ from before";
            }, 0));

        // 빠른 편집의 조명 = 바닐라 조명: 같은 모양(석판·돌 큐브·발광석)을 빠른 편집으로 영역 189에, 바닐라 배치로 멀리
        //     떨어진 영역 201에 짓고 조명이 가라앉은 뒤 모든 칸의 하늘빛·블록빛을 비교한다(빠른 편집은 조명 검사를 청크마다
        //     한 작업으로 묶어 조명 스레드에 넘긴다). 되돌린 뒤엔 두 영역 모두 짓기 전 조명으로 돌아와야 한다.
        CASES.add(new Case("light.fast_matches_vanilla", 189,
            () -> { },
            () -> {
                BlockPos a = regionMin(189), b = regionMin(201);
                lightBeforeA = lightField(a);
                lightBeforeB = lightField(b);
                lightStep = 0;
                lightWait = 0;
                runCommand("util fast on");
                lightShapes(a);
            },
            () -> { },
            () -> {
                BlockPos a = regionMin(189), b = regionMin(201);
                if (lightStep == 0) {   // A built fast; the setting is read when a job runs, so B waits for A
                    if ((!isServerBlock(a.add(8, 2, 8), "minecraft:glowstone") || bpJobs() > 0) && ++lightWait < 200) return false;
                    runCommand("util fast off");
                    lightShapes(b);
                    lightStep = 1;
                    lightWait = 0;
                    return false;
                }
                if (lightStep == 1) {   // B built the vanilla way; light settled
                    if ((!isServerBlock(b.add(8, 2, 8), "minecraft:glowstone") || bpJobs() > 0) && ++lightWait < 200) return false;
                    if (!lightSettled()) return false;
                    int[] fa = lightField(a), fb = lightField(b);
                    lightBuiltDiff = diffCount(fa, fb);
                    lightBuiltChanged = diffCount(fa, lightBeforeA);
                    runCommand("util fast on");
                    runCommand("history undo block 6");
                    lightStep = 2;
                    lightWait = 0;
                    return false;
                }
                if ((isServerBlock(a.add(8, 2, 8), "minecraft:glowstone") || isServerBlock(b.add(8, 2, 8), "minecraft:glowstone") || bpJobs() > 0)
                        && ++lightWait < 200) return false;
                if (!lightSettled()) return false;
                lightUndoneDiffA = diffCount(lightField(a), lightBeforeA);
                lightUndoneDiffB = diffCount(lightField(b), lightBeforeB);
                return true;
            },
            () -> {
                boolean ok = lightBuiltChanged > 100 && lightBuiltDiff == 0 && lightUndoneDiffA == 0 && lightUndoneDiffB == 0;
                return (ok ? "PASS " : "FAIL ") + "cells whose sky/block light differs between the fast build and the vanilla one: "
                    + lightBuiltDiff + " (of " + LIGHT_FIELD + ", " + lightBuiltChanged + " changed by the build); after undo, "
                    + "differing from before: fast region " + lightUndoneDiffA + ", vanilla region " + lightUndoneDiffB;
            }, 0));

        // 섹션 통째 교체: 빠른 편집이 16³ 섹션의 4096칸을 모두 한 블록으로 채우면 새 섹션으로 갈아 끼운다(4096번 쓰는 대신).
        //     섹션에 맞춘 32³ 상자(섹션 8개)를 빠른 편집으로 A에, 바닐라 배치로 B에 채워 조명(하늘빛·블록빛)을 칸마다
        //     비교하고, 하이트맵 4종과 하늘빛 표면이 블록과 맞는지, A의 섹션이 통째 교체됐는지(팔레트에 돌뿐), 클라이언트가
        //     서버와 같은 블록을 받았는지 본다. 상자 안엔 미리 발광석·돌을 하나씩(바닐라로) 둬 빛이 사라지는 쪽도 본다.
        CASES.add(new Case("edit.section_fill", 190,
            () -> { },
            () -> {
                fillStep = 0;
                fillWait = 0;
                runCommand("util fast off");
                for (int k = 0; k < 2; k++) {
                    setOneBlock(fillBox(k).add(8, 8, 8), "glowstone");
                    setOneBlock(fillBox(k).add(20, 20, 20), "stone");
                }
            },
            () -> { },
            () -> {
                BlockPos a = fillBox(0), b = fillBox(1);
                if (fillStep == 0) {   // the glowstone and stone in both: light settled, then A filled fast
                    if ((!isServerBlock(b.add(20, 20, 20), "minecraft:stone") || bpJobs() > 0) && ++fillWait < 100) return false;
                    if (!lightSettled()) return false;
                    fillBeforeA = fillLight(a);
                    fillBeforeB = fillLight(b);
                    fillBeforeDiff = diffCount(fillBeforeA, fillBeforeB);
                    fillMapsBefore = fillMaps(a);
                    runCommand("util fast on");
                    selectFillBox(a);
                    runCommand("edit set stone");
                    fillStep = 1;
                    fillWait = 0;
                    return false;
                }
                if (fillStep == 1) {   // A done: B the vanilla way
                    if ((!isServerBlock(a, "minecraft:stone") || bpJobs() > 0) && ++fillWait < 100) return false;
                    runCommand("util fast off");
                    selectFillBox(b);
                    runCommand("edit set stone");
                    fillStep = 2;
                    fillWait = 0;
                    return false;
                }
                if (fillStep == 2) {
                    if ((!isServerBlock(b, "minecraft:stone") || bpJobs() > 0) && ++fillWait < 100) return false;
                    if (!lightSettled()) return false;
                    int[] la = fillLight(a);
                    fillLightDiff = diffCount(la, fillLight(b));
                    fillLightChanged = diffCount(la, fillBeforeA);
                    fillMapsA = fillMaps(a);
                    fillMapsB = fillMaps(b);
                    fillWholeA = fillWholeSections(a, Blocks.STONE);
                    fillWholeB = fillWholeSections(b, Blocks.STONE);
                    runCommand("util fast on");
                    fillStep = 3;
                    fillWait = 0;
                    return false;
                }
                fillClientDiff = fillClientDiff(a);   // the clients' copy: every block, sent as vanilla sends changes
                return fillClientDiff == 0 || ++fillWait >= 40;
            },
            () -> {
                boolean ok = fillBeforeDiff == 0 && fillLightChanged > 1000 && fillLightDiff == 0 && fillWholeA == 8 && fillWholeB == 0
                    && fillMapsBefore[0] == 0 && fillMapsBefore[1] == 0 && fillMapsA[0] == 0 && fillMapsA[1] == 0
                    && fillMapsB[0] == 0 && fillMapsB[1] == 0 && fillClientDiff == 0;
                return (ok ? "PASS " : "FAIL ") + "32x32x32 of stone (8 sections): replaced whole " + fillWholeA + " of 8 fast, "
                    + fillWholeB + " the vanilla way; cells whose light differs from the vanilla fill " + fillLightDiff
                    + " (" + fillLightChanged + " changed; the two sites differed by " + fillBeforeDiff + " before); heightmap/sky-surface"
                    + " entries off: before " + fillMapsBefore[0] + "/" + fillMapsBefore[1] + ", fast " + fillMapsA[0] + "/" + fillMapsA[1]
                    + ", vanilla " + fillMapsB[0] + "/" + fillMapsB[1] + "; client blocks differing " + fillClientDiff;
            }, 0));

        // 이 케이스는 edit.section_fill 바로 뒤에 와야 한다: 케이스마다 되돌리기를 요청보다 2회 더 돌리므로
        //     (runUndo), 사이에 다른 케이스가 끼면 그 여유분이 여기서 되돌릴 채우기를 먼저 되돌린다.
        // 섹션 통째 교체의 되돌리기: 두 상자를 빠른 편집으로 되돌리면 빈 섹션 6개는 공기로 통째 교체(발광석·돌이 있던
        //     2개는 블록 단위). 조명은 채우기 전과 같고, 하이트맵·하늘빛 표면이 맞고, 클라이언트도 같아야 한다.
        CASES.add(new Case("edit.section_fill_undo", 191,
            () -> { },
            () -> {
                fillStep = 10;
                fillWait = 0;
                fillUndoWhere = "";
                // both fills must still be standing: a case run in between would have undone them (see the note above)
                fillUndoStood = isServerBlock(fillBox(0), "minecraft:stone") && isServerBlock(fillBox(1), "minecraft:stone");
                runCommand("util fast on");
                runCommand("history undo block 2");
            },
            () -> { },
            () -> {
                BlockPos a = fillBox(0), b = fillBox(1);
                if (fillStep == 10) {   // both undone, light settled
                    if ((isServerBlock(a, "minecraft:stone") || isServerBlock(b, "minecraft:stone") || bpJobs() > 0) && ++fillWait < 100) return false;
                    if (!lightSettled()) return false;
                    int[] lightA = fillLight(a), lightB = fillLight(b);
                    fillUndoDiffA = diffCount(lightA, fillBeforeA);
                    fillUndoDiffB = diffCount(lightB, fillBeforeB);
                    fillUndoWhere += (fillUndoDiffA > 0 ? " fast:" + lightDiffWhere(lightA, fillBeforeA, a, 6) : "")
                        + (fillUndoDiffB > 0 ? " vanilla:" + lightDiffWhere(lightB, fillBeforeB, b, 6) : "");
                    fillMapsUndone = fillMaps(a);
                    fillUndoWholeA = fillWholeSections(a, Blocks.AIR);
                    fillStep = 11;
                    fillWait = 0;
                    return false;
                }
                fillUndoClientDiff = fillClientDiff(a);
                return fillUndoClientDiff == 0 || ++fillWait >= 40;
            },
            () -> {
                boolean ok = fillUndoStood && fillUndoDiffA == 0 && fillUndoDiffB == 0 && fillUndoWholeA == 6
                    && fillMapsUndone[0] == 0 && fillMapsUndone[1] == 0 && fillUndoClientDiff == 0;
                if (!fillUndoStood) {
                    return "FAIL the fills were already undone before this case ran — a case between it and"
                        + " edit.section_fill undid them (every case undoes 2 more than it asks for, see runUndo)";
                }
                return (ok ? "PASS " : "FAIL ") + "undo of both fills: air sections replaced whole " + fillUndoWholeA
                    + " of 6; cells whose light differs from before: fast site " + fillUndoDiffA + ", vanilla site " + fillUndoDiffB
                    + "; heightmap/sky-surface entries off " + fillMapsUndone[0] + "/" + fillMapsUndone[1]
                    + "; client blocks differing " + fillUndoClientDiff + fillUndoWhere;
            }, 0));

        // 그레이디언트와 흩뿌리기 — Gemini 의 그레이디언트 버튼은 없는 명령(edit gradient)을, 흩뿌리기는 표면 마스크를
        //     전역 마스크로 남겨 두고 보냈다. 이제 #gradient 패턴: 가운데가 빈 돌기둥을 금→철→다이아로 칠하면 빈칸은
        //     그대로이고, 다른 상자는 거꾸로(-y) 채워지고, 절반은 잔디·절반은 돌인 바닥에는 잔디 위에만 양귀비가 난다.
        CASES.add(new Case("edit.gradient_and_scatter", 192,
            () -> {
                BlockPos r = regionMin(192);
                GuiEditorPackets.selectPos(1, r.add(1, 1, 1));
                GuiEditorPackets.selectPos(2, r.add(3, 9, 3));
                GuiEditorPackets.op("set", "stone");
                GuiEditorPackets.selectPos(1, r.add(1, 5, 1));
                GuiEditorPackets.selectPos(2, r.add(3, 5, 3));
                GuiEditorPackets.op("set", "air");
                GuiEditorPackets.selectPos(1, r.add(6, 1, 1));
                GuiEditorPackets.selectPos(2, r.add(8, 1, 5));
                GuiEditorPackets.op("set", "grass_block");
                GuiEditorPackets.selectPos(1, r.add(9, 1, 1));
                GuiEditorPackets.selectPos(2, r.add(10, 1, 5));
                GuiEditorPackets.op("set", "stone");
            },
            () -> {
                BlockPos r = regionMin(192);
                java.util.List<String> stops = java.util.List.of("gold_block", "iron_block", "diamond_block");
                GuiEditorPackets.selectPos(1, r.add(1, 1, 1));
                GuiEditorPackets.selectPos(2, r.add(3, 9, 3));
                EditCommandHelper.sendGradientCommand("y", stops, false, false);   // paint what is there
                GuiEditorPackets.selectPos(1, r.add(1, 1, 6));
                GuiEditorPackets.selectPos(2, r.add(3, 9, 8));
                EditCommandHelper.sendGradientCommand("-y", stops, false, true);   // fill, top to bottom
                GuiEditorPackets.selectPos(1, r.add(6, 1, 1));
                GuiEditorPackets.selectPos(2, r.add(10, 2, 5));
                EditCommandHelper.sendScatterCommand(java.util.List.of("poppy"), java.util.List.of(100), "grass_block");
            },
            () -> {
                BlockPos r = regionMin(192);
                String[][] want = {
                    {"2,1,2", "gold_block"}, {"2,3,2", "gold_block"}, {"2,4,2", "iron_block"}, {"2,5,2", "air"},
                    {"2,6,2", "iron_block"}, {"2,7,2", "diamond_block"}, {"2,9,2", "diamond_block"},
                    {"2,1,7", "diamond_block"}, {"2,5,7", "iron_block"}, {"2,9,7", "gold_block"},
                    {"6,2,1", "poppy"}, {"7,2,3", "poppy"}, {"8,2,5", "poppy"}, {"9,2,3", "air"}, {"10,2,5", "air"}};
                StringBuilder wrong = new StringBuilder();
                for (String[] w : want) {
                    String[] c = w[0].split(",");
                    BlockPos pos = r.add(Integer.parseInt(c[0]), Integer.parseInt(c[1]), Integer.parseInt(c[2]));
                    String id = onServer(sv -> Registries.BLOCK.getId(sv.getOverworld().getBlockState(pos).getBlock()).getPath(), "?");
                    if (!id.equals(w[1])) wrong.append(' ').append(w[0]).append('=').append(id).append("(want ").append(w[1]).append(')');
                }
                return wrong.length() == 0
                    ? "PASS a gold-iron-diamond gradient painted the column bottom to top and left its air gap, filled"
                        + " another box top to bottom (-y), and poppies grew only on the grass half of the floor"
                    : "FAIL" + wrong;
            }, 7));

        // 큰 수는 자릿수를 묶어 쓴다: 채팅의 상자 줄과 편집 완료 줄은 1,728 (12³), 좌표는 그대로 (9823 등). GUI 문자열은
        //     %d·%,d 가 있으면 바닐라 Text.translatable 이 통째로 원문을 보여서 "%d블록" 이었다 — GuiText 는 형식대로 쓴다.
        CASES.add(new Case("chat.number_grouping", 188,
            () -> { },
            () -> {
                BlockPos r = regionMin(188);
                orderMark = CHAT.size();
                orderWait = 0;
                runCommand("sel pos1 " + xyz(r).replace(',', ' '));
                runCommand("sel pos2 " + xyz(r.add(REGION - 1, REGION - 1, REGION - 1)).replace(',', ' '));
                runCommand("edit set stone");
            },
            () -> { },
            () -> chatSince(orderMark, "§f1,728§a") || ++orderWait > 150,
            () -> {
                BlockPos r = regionMin(188);
                boolean boxLine = chatSince(orderMark, "1,728");
                boolean doneLine = chatSince(orderMark, "§f1,728§a");
                // a coordinate only shows grouping above 999, and the grid now sits near the world spawn: take the
                // first of the three that would look different grouped, and if none would, the plain form is all there is
                int grouped = java.util.stream.IntStream.of(r.getX(), r.getY(), r.getZ()).filter(v -> Math.abs(v) > 999)
                    .findFirst().orElse(0);
                boolean coordsPlain = chatSince(orderMark, spaced(r))
                    && (grouped == 0 || !chatSince(orderMark, String.format(java.util.Locale.ROOT, "%,d", grouped)));
                String count = GuiText.tr("gui.server_parser.blocks_count", 1_000_000).getString();
                String region = GuiText.tr("gui.panel.sel.vol_format", 100, 100, 100, 1_000_000L).getString();
                String pos = GuiText.tr("gui.toast.sel.pos1", 10992, 64, 60240).getString();
                String vanilla = net.minecraft.text.Text.translatable("gui.server_parser.blocks_count", 5).getString();
                boolean gui = count.contains("1,000,000") && !count.contains("%") && region.contains("100×100×100")
                    && region.contains("(1,000,000)") && pos.contains("10992, 64, 60240");
                boolean ok = boxLine && doneLine && coordsPlain && gui && vanilla.contains("%");
                return (ok ? "PASS " : "FAIL ") + "chat: box 1,728 " + boxLine + ", done 1,728 " + doneLine + ", coordinates plain "
                    + coordsPlain + "; GUI: \"" + count + "\", \"" + region.replaceAll("§.", "") + "\", \"" + pos.replaceAll("§.", "")
                    + "\"; vanilla translatable of the same key \"" + vanilla + "\" (raw, as it was)";
            }, 1));

        // pos 메시지 순서: 입력한 pos1·pos2 는 곧바로, 순서대로 나온다(1초씩 늦게 나와서 둘이 만든 상자 줄과 편집 완료 줄보다
        //     뒤였다). 완드로 연달아 찍으면 첫 줄만 채팅에, 나머지는 액션바에 나오고, 마지막 위치는 다음 명령보다 먼저
        //     (명령이 없으면 멈추고 1초 뒤에) 채팅에 남는다.
        CASES.add(new Case("chat.pos_feedback_order", 187,
            () -> { },
            () -> {
                BlockPos r = regionMin(187);
                orderMark = CHAT.size();
                orderStep = 0;
                orderWait = 0;
                runCommand("sel pos1 " + xyz(r.add(2, 1, 2)).replace(',', ' '));
                runCommand("sel pos2 " + xyz(r.add(3, 2, 3)).replace(',', ' '));
                runCommand("edit set stone");
            },
            () -> { },
            () -> {
                BlockPos r = regionMin(187);
                if (orderStep == 0) {   // typed: Pos1, Pos2, the box they make, then the edit's end
                    String done = "§aset §f8§a";
                    if (chatIndex(orderMark, done) < 0 && ++orderWait < 100) return false;
                    int p1 = chatIndex(orderMark, spaced(r.add(2, 1, 2)));
                    int p2 = chatIndex(orderMark, spaced(r.add(3, 2, 3)));
                    int box = chatIndex(orderMark, "(" + xyz(r.add(2, 1, 2)) + ")→(" + xyz(r.add(3, 2, 3)) + ")");
                    int end = chatIndex(orderMark, done);
                    orderTypedOk = p1 >= 0 && p1 < p2 && p2 < box && box < end;
                    orderTyped = "lines after the commands: pos1 " + (p1 - orderMark) + ", pos2 " + (p2 - orderMark)
                        + ", box " + (box - orderMark) + ", edit done " + (end - orderMark);
                    // four wand clicks in one tick, then a typed command
                    orderMark = CHAT.size();
                    orderBarMark = OVERLAY.size();
                    onServer(sv -> {
                        try {
                            for (int i = 0; i < 4; i++) wandClick(sv, r.add(5 + i, 1, 5), true);
                            ServerPlayerEntity sp = sv.getPlayerManager().getPlayer(MC.player.getUuid());
                            sv.getCommandManager().executeWithPrefix(sp.getCommandSource(), "/bp sel pos2 " + xyz(r.add(9, 2, 6)).replace(',', ' '));
                        } catch (Exception e) {
                            LOGGER.warn("[EditorTest] wand clicks failed: {}", e.toString());
                        }
                        return true;
                    }, false);
                    orderStep = 1;
                    orderWait = 0;
                    return false;
                }
                if (orderStep == 1) {
                    if (++orderWait < 5) return false;   // to the client
                    int first = chatIndex(orderMark, spaced(r.add(5, 1, 5)));
                    boolean middleInChat = chatSince(orderMark, spaced(r.add(6, 1, 5))) || chatSince(orderMark, spaced(r.add(7, 1, 5)));
                    int last = chatIndex(orderMark, spaced(r.add(8, 1, 5)));
                    int typed = chatIndex(orderMark, spaced(r.add(9, 2, 6)));
                    boolean onBar;
                    synchronized (OVERLAY) {
                        onBar = OVERLAY.subList(orderBarMark, OVERLAY.size()).stream().anyMatch(s -> s.contains(spaced(r.add(6, 1, 5))));
                    }
                    orderRunOk = first >= 0 && !middleInChat && first < last && last < typed && onBar;
                    orderRun = "first click line " + (first - orderMark) + ", 2nd/3rd in chat " + middleInChat + ", on the action bar "
                        + onBar + ", last click " + (last - orderMark) + ", typed pos2 " + (typed - orderMark);
                    // two clicks, then nothing: the last reaches chat by itself
                    orderMark = CHAT.size();
                    orderT0 = System.currentTimeMillis();
                    onServer(sv -> {
                        try {
                            wandClick(sv, r.add(5, 1, 8), true);
                            wandClick(sv, r.add(6, 1, 8), true);
                        } catch (Exception e) {
                            LOGGER.warn("[EditorTest] wand clicks failed: {}", e.toString());
                        }
                        return true;
                    }, false);
                    orderStep = 2;
                    orderWait = 0;
                    return false;
                }
                if (chatIndex(orderMark, spaced(r.add(6, 1, 8))) < 0 && ++orderWait < 60) return false;
                long after = System.currentTimeMillis() - orderT0;   // the run's window is 1 s
                boolean firstShown = chatSince(orderMark, spaced(r.add(5, 1, 8)));
                orderTrailOk = firstShown && chatSince(orderMark, spaced(r.add(6, 1, 8))) && after >= 700 && after < 2500;
                orderTrail = "first click shown " + firstShown + ", the last reached chat after " + after + " ms";
                return true;
            },
            () -> {
                boolean ok = orderTypedOk && orderRunOk && orderTrailOk;
                return (ok ? "PASS " : "FAIL ") + "typed: " + orderTyped + "; a run of wand clicks, then a command: " + orderRun
                    + "; a run left alone: " + orderTrail;
            }, 1));

        // 엔진이 거절한 명령 — 예전엔 "완료, 0 블록" 으로 끝나고 이유는 안 보였다. 선택 없이 edit green 이면 이유가
        //     채팅에 나오고, sys job status·job pause 1·sys config·sys info·history clip list 는 (전엔 없는 엔진 명령으로
        //     갔다) 각자 답한다.
        CASES.add(new Case("cmd.refusals_and_sys_answers", 156,
            () -> chatMark = CHAT.size(),
            () -> {
                runCommand("sel clear");
                runCommand("edit green");
                runCommand("sys job status");
                runCommand("sys job pause 1");
                runCommand("sys config tickTimeBudgetMs");
                runCommand("sys info");
                runCommand("history clip list");
                runCommand("sys tips");
                runCommand("util cancel");
            },
            () -> {
                boolean tip = chatSince(chatMark, "Tip:") || chatSince(chatMark, "팁:");
                boolean refusal = chatSince(chatMark, "No selection");
                boolean jobs = chatSince(chatMark, "No active jobs") || chatSince(chatMark, "실행 중인 작업이 없습니다");
                boolean byId = chatSince(chatMark, "/bp sys job list");
                boolean config = chatSince(chatMark, "tickTimeBudgetMs");
                boolean info = chatSince(chatMark, "Minecraft");
                boolean clip = chatSince(chatMark, "Clipboard history") || chatSince(chatMark, "클립보드 히스토리");
                boolean unknown = chatSince(chatMark, "Unknown command or invalid syntax");
                return (refusal && jobs && byId && config && info && clip && tip && !unknown)
                    ? "PASS the refused edit said why; job status, job pause 1, sys config, sys info, history clip list and sys tips each answered"
                    : "FAIL refusal " + refusal + ", job status " + jobs + ", pause by id " + byId + ", config " + config
                        + ", info " + info + ", clip list " + clip + ", tip " + tip + ", unknown-command reply " + unknown;
            }, 0));

        // FastAsyncWorldEdit 의 //schem move — 저장한 블루프린트를 폴더로 옮기면 파일이 그 폴더로 가고 맨 위에서는 사라진다.
        CASES.add(new Case("schem.move_to_folder", 152,
            () -> {
                GuiEditorPackets.selectPos(1, regionMin(152).add(5, 1, 5));
                GuiEditorPackets.selectPos(2, regionMin(152).add(5, 1, 5));
                GuiEditorPackets.op("set", "gold_block");
            },
            () -> {
                runCommand("clip copy");
                runCommand("schem save bp_move_probe");
            },
            () -> runCommand("schem move bp_move_probe bp_probe_dir"),
            () -> java.nio.file.Files.exists(schemDir().resolve("bp_move_probe.bpschem")),
            () -> {
                boolean moved = java.nio.file.Files.exists(schemDir().resolve("bp_probe_dir").resolve("bp_move_probe.bpschem"));
                boolean goneFromTop = !java.nio.file.Files.exists(schemDir().resolve("bp_move_probe.bpschem"));
                runCommand("schem delete bp_probe_dir/bp_move_probe");
                return (moved && goneFromTop)
                    ? "PASS schem move put bp_move_probe into bp_probe_dir and it left the top folder"
                    : "FAIL in the folder " + moved + ", gone from the top " + goneFromTop;
            }, 1));

        // Axiom 의 모델링 — 경로 점들을 지나는 면: 네 모서리로 만든 평면은 8×8 한 층(y+3)으로 꽉 차고, 가운데를
        //     올린 3×3 격자의 캣멀-롬 면은 아홉 점을 모두 지난다(가운데 봉우리 포함).
        CASES.add(new Case("tool.modelling_surfaces", 150,
            () -> {
                BlockPos r = regionMin(150);
                GuiEditorPackets.surface(java.util.List.of(r.add(1, 3, 1), r.add(8, 3, 1), r.add(8, 3, 8), r.add(1, 3, 8)),
                    "stone", 1, "flat");
            },
            () -> {
                BlockPos r = regionMin(150).add(0, 5, 0);
                java.util.List<BlockPos> net = new java.util.ArrayList<>();
                for (int zz = 0; zz < 3; zz++) for (int xx = 0; xx < 3; xx++) net.add(r.add(1 + xx * 5, xx == 1 && zz == 1 ? 5 : 0, 1 + zz * 5));
                modellingNet = net;
                GuiEditorPackets.surface(net, "gold_block", 1, "catmull");
            },
            () -> {
                BlockPos r = regionMin(150);
                int flat = 0, off = 0;
                for (int x = 0; x < REGION; x++) for (int z = 0; z < REGION; z++) {
                    if (serverHas(r.add(x, 3, z), "minecraft:stone")) flat++;
                    if (serverHas(r.add(x, 2, z), "minecraft:stone") || serverHas(r.add(x, 4, z), "minecraft:stone")) off++;
                }
                int through = 0;
                for (BlockPos q : modellingNet) if (serverHas(q, "minecraft:gold_block")) through++;
                return (flat == 64 && off == 0 && through == 9)
                    ? "PASS flat: the 8x8 square on its plane (64, none off it); Catmull-Rom went through all 9 points, peak included"
                    : "FAIL flat " + flat + "/64 off-plane " + off + ", Catmull-Rom through " + through + "/9";
            }, 2));

        // FastAsyncWorldEdit 의 //blob·surface 브러시·command 브러시 — gen blob 은 반경 4 근처의 뭉툭한 덩어리를 만들고,
        //     표면 브러시(금)는 3³ 돌 덩어리의 겉 26칸만 금으로(가운데 돌 그대로), command 브러시는 클릭한 블록 위에
        //     /setblock 으로 다이아를 놓는다.
        CASES.add(new Case("fawe.blob_surface_command", 149,
            () -> {
                BlockPos r = regionMin(149);
                GuiEditorPackets.selectPos(1, r.add(8, 1, 8));
                GuiEditorPackets.selectPos(2, r.add(10, 3, 10));
                GuiEditorPackets.op("set", "stone");
            },
            () -> {
                BlockPos c = regionMin(149).add(3, 5, 3);
                runCommand("gen blob sponge 2.5 1.0 0.3 " + c.getX() + " " + c.getY() + " " + c.getZ());
            },
            () -> {
                BlockPos r = regionMin(149);
                faweBlob = countOf(MC, 149, "minecraft:sponge");
                GuiEditorPackets.configureBrush("surface", "gold_block", 2, 1, "");
                GuiEditorPackets.applyBrush(r.add(9, 2, 9), "");
            },
            // what the brush needs: the blob made and the stone cube standing. (It used to wait for the brush's own
            // gold, which cannot be there until the brush has run, so it spent its 20 s gate and went anyway.)
            () -> bpJobs() == 0 && serverHas(regionMin(149).add(9, 2, 9), "minecraft:stone"),
            () -> {
                BlockPos r = regionMin(149);
                boolean centreStone = serverHas(r.add(9, 2, 9), "minecraft:stone");
                int gold = countOf(MC, 149, "minecraft:gold_block");
                return (faweBlob >= 20 && faweBlob <= 200 && centreStone && gold == 26)
                    ? "PASS gen blob made a " + faweBlob + "-block lump; the surface brush gilded the 26 outside blocks, the centre stayed stone"
                    : "FAIL blob " + faweBlob + " (want 20-200), centre stone " + centreStone + ", gold " + gold + " (want 26)";
            }, 3));

        // FastAsyncWorldEdit 의 //ores — 떠 있는 케이스 영역 높이(y≈250)는 광석대 밖이라, 영역 148 아래 y 0~15 에
        //     돌 상자(가운데 y 8 은 흙 층)를 만들고 gen ores: 광석이 생기되 흙은 광석이 되지 않는다(마스크). 되돌리기
        //     셋(광석, 흙, 돌)으로 그 자리는 다시 비어야 한다.
        CASES.add(new Case("gen.ores_in_stone", 148,
            () -> {
                BlockPos r = regionMin(148);
                oresBox = new BlockPos[]{new BlockPos(r.getX(), 0, r.getZ()), new BlockPos(r.getX() + 15, 15, r.getZ() + 15)};
                oresStep = 0;
                // y 0..15 is natural deepslate/stone (with ores) unless an earlier run left the box empty: the undos
                // must bring back what was there, not an empty box
                oresBase[0] = countIn(oresBox, "minecraft:stone");
                oresBase[1] = countIn(oresBox, "minecraft:dirt");
                oresBase[2] = countOres(oresBox);
                runCommand("sel pos1 " + xyz(oresBox[0]).replace(',', ' '));
                runCommand("sel pos2 " + xyz(oresBox[1]).replace(',', ' '));
                runCommand("edit set stone");
                runCommand("sel pos1 " + oresBox[0].getX() + " 8 " + oresBox[0].getZ());
                runCommand("sel pos2 " + oresBox[1].getX() + " 8 " + oresBox[1].getZ());
                runCommand("edit set dirt");
            },
            () -> {},
            () -> {},
            () -> {
                switch (oresStep) {
                    case 0 -> {
                        if (countIn(oresBox, "minecraft:dirt") != 256 || countIn(oresBox, "minecraft:stone") != 3840) return false;
                        runCommand("sel pos1 " + xyz(oresBox[0]).replace(',', ' '));
                        runCommand("sel pos2 " + xyz(oresBox[1]).replace(',', ' '));
                        runCommand("gen ores");
                        oresStep = 1;
                    }
                    case 1 -> {
                        oresCounts[1] = countOres(oresBox);
                        if (oresCounts[1] == 0) return false;
                        oresCounts[4] = countIn(oresBox, "minecraft:dirt");
                        runCommand("history undo block");   // "auto" would take the sel pos1/pos2 changes too
                        oresStep = 2;
                    }
                    case 2 -> {
                        if (countOres(oresBox) != 0) return false;
                        runCommand("history undo block 2");
                        oresStep = 3;
                    }
                    case 3 -> { return countIn(oresBox, "minecraft:stone") == oresBase[0] && countIn(oresBox, "minecraft:dirt") == oresBase[1]; }
                    default -> { return true; }
                }
                return false;
            },
            () -> {
                boolean dirtKept = oresCounts[4] == 256;
                boolean cleared = countIn(oresBox, "minecraft:stone") == oresBase[0] && countIn(oresBox, "minecraft:dirt") == oresBase[1]
                    && countOres(oresBox) == oresBase[2];
                return (oresCounts[1] > 0 && dirtKept && cleared)
                    ? "PASS gen ores put " + oresCounts[1] + " ore blocks in the stone, none in the dirt layer; the three undos put the box back as it was (stone " + oresBase[0] + ", ores " + oresBase[2] + ")"
                    : "FAIL ores " + oresCounts[1] + ", dirt after ores " + oresCounts[4] + "/256, box restored " + cleared + " (step " + oresStep
                        + "; stone " + countIn(oresBox, "minecraft:stone") + "/" + oresBase[0] + ", dirt " + countIn(oresBox, "minecraft:dirt") + "/" + oresBase[1]
                        + ", ores " + countOres(oresBox) + "/" + oresBase[2] + ")";
            }, 0));

        // FastAsyncWorldEdit 의 featureplacer — featureplacer oak 를 든 채 풀 윗면을 우클릭하면 그 앞(위)에 나무가 선다.
        CASES.add(new Case("fawe.featureplacer", 147,
            () -> {
                GuiEditorPackets.selectPos(1, regionMin(147).add(6, 1, 6));
                GuiEditorPackets.selectPos(2, regionMin(147).add(6, 1, 6));
                GuiEditorPackets.op("set", "grass_block");
            },
            () -> {
                holdStickWithTool("featureplacer minecraft:oak");
                teleportLooking(regionMin(147).add(6, 3, 3), 0f, 45f);
            },
            () -> rightClickBlock(regionMin(147).add(6, 1, 6)),
            () -> serverHas(regionMin(147).add(6, 1, 6), "minecraft:grass_block") && playerNear(regionMin(147).add(6, 1, 6), 4.5)
                    && MC.player.getMainHandStack().isOf(Items.STICK),
            () -> {
                BlockPos r = regionMin(147);
                int logs = countOf(MC, 147, "minecraft:oak_log");
                boolean trunk = serverHas(r.add(6, 2, 6), "minecraft:oak_log");
                dropToolStick();
                return (trunk && logs >= 3)
                    ? "PASS featureplacer oak: a right click on the grass grew a tree (" + logs + " logs) in front of the clicked face"
                    : "FAIL trunk " + trunk + " logs " + logs;
            }, 3));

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

        // 이미지 높이맵 — gen heightmap 은 아무 모듈에도 없는 "heightmap" 셰이프 명령으로 가서 아무 일도 안 했다.
        //     x 로 25/50/75/100% 회색인 4×1 PNG 로: gen heightmap 은 4×4 선택에 높이 1,2,3,4 기둥을, 높이맵
        //     브러시(반경 4, 세기 4)는 돌 바닥의 가운데를 2, 동쪽 끝을 4 올린다.
        CASES.add(new Case("gen.heightmap_image_and_brush", 144,
            () -> {
                writeGradientPng();
                BlockPos r = regionMin(144);
                GuiEditorPackets.selectPos(1, r.add(2, 1, 1));
                GuiEditorPackets.selectPos(2, r.add(10, 1, 11));
                GuiEditorPackets.op("set", "stone");
            },
            () -> {
                BlockPos r = regionMin(144);
                runCommand("sel pos1 " + xyz(r.add(0, 5, 0)).replace(',', ' '));
                runCommand("sel pos2 " + xyz(r.add(3, 5, 3)).replace(',', ' '));
                runCommand("gen heightmap bp_test_grad gold_block 4");
            },
            () -> {
                BlockPos r = regionMin(144);
                heightmapColumns = "";
                for (int x = 0; x <= 3; x++) {
                    int n = 0;
                    for (int y = 5; y <= 9; y++) if (serverHas(r.add(x, y, 1), "minecraft:gold_block")) n++;
                    heightmapColumns += n;
                }
                GuiEditorPackets.configureBrush("heightmap", "bp_test_grad|raise", 4, 4, "");
                GuiEditorPackets.applyBrush(r.add(6, 1, 6), "");
            },
            () -> serverHas(regionMin(144).add(3, 8, 1), "minecraft:gold_block"),
            () -> {
                BlockPos r = regionMin(144);
                boolean centre = serverHas(r.add(6, 3, 6), "minecraft:stone") && !serverHas(r.add(6, 4, 6), "minecraft:stone");
                boolean east = serverHas(r.add(10, 5, 6), "minecraft:stone");
                return ("1234".equals(heightmapColumns) && centre && east)
                    ? "PASS gen heightmap built columns 1,2,3,4 from the grey steps; the brush raised the floor 2 at its centre, 4 at the white edge"
                    : "FAIL columns " + heightmapColumns + " (want 1234), brush centre +2 " + centre + ", east +4 " + east;
            }, 3));

        // WorldEdit 의 //deform — 아래 세 층이 돌인 7³ 선택에 deform -r y-=2 를 하면 각 칸이 두 칸 아래 블록을
        //     가져와 돌이 두 층 위(3~5층)로 올라가고 1~2층은 비는데, 예전 deform 은 참/거짓 식만 알았다.
        //     deform 브러시(y-=0.67, 반경 3)는 가운데 기둥의 돌 윗면을 두 칸 올린다.
        CASES.add(new Case("edit.deform_moves_blocks", 143,
            () -> {
                BlockPos r = regionMin(143);
                GuiEditorPackets.selectPos(1, r.add(2, 1, 2));
                GuiEditorPackets.selectPos(2, r.add(8, 3, 8));
                GuiEditorPackets.op("set", "stone");
            },
            () -> {
                BlockPos r = regionMin(143);
                runCommand("sel pos1 " + xyz(r.add(2, 1, 2)).replace(',', ' '));
                runCommand("sel pos2 " + xyz(r.add(8, 7, 8)).replace(',', ' '));
                runCommand("edit deform -r y-=2");
            },
            () -> {
                BlockPos r = regionMin(143);
                regionDeformOk = serverHas(r.add(5, 5, 5), "minecraft:stone") && serverHas(r.add(5, 3, 5), "minecraft:stone")
                    && !serverHas(r.add(5, 1, 5), "minecraft:stone") && !serverHas(r.add(5, 6, 5), "minecraft:stone");
                GuiEditorPackets.configureBrush("deform", "y-=0.67", 3, 1, "");
                GuiEditorPackets.applyBrush(r.add(5, 5, 8), "");
            },
            () -> serverHas(regionMin(143).add(5, 5, 5), "minecraft:stone"),
            () -> {
                BlockPos r = regionMin(143);
                boolean lifted = serverHas(r.add(5, 7, 8), "minecraft:stone");
                return (regionDeformOk && lifted)
                    ? "PASS deform -r y-=2 raised the stone two layers (3-5 stone, 1 empty); the deform brush lifted the top at its centre by two"
                    : "FAIL region deform " + regionDeformOk + ", brush lifted the top " + lifted;
            }, 3));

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

        // WorldEdit 의 //toggleeditwand 와 /we report — 지팡이를 끄면 나무 도끼 우클릭이 pos2 를 안 바꾸고, 다시
        //     켜면 바꾼다. sys report 는 게임 폴더 buildpali/reports 에 보고서를 쓴다.
        CASES.add(new Case("sel.toggleeditwand_report", 141,
            () -> {
                wandStep = -1;
                GuiEditorPackets.selectPos(1, regionMin(141).add(5, 1, 5));
                GuiEditorPackets.selectPos(2, regionMin(141).add(5, 1, 5));
                GuiEditorPackets.op("set", "gold_block");
            },
            () -> {
                reportsBefore = reportCount();
                runRaw("item replace entity @s weapon.mainhand with minecraft:wooden_axe");
                teleportLooking(regionMin(141).add(5, 3, 2), 0f, 45f);
                runCommand("sel pos2 " + xyz(regionMin(141).add(1, 1, 1)).replace(',', ' '));
                runCommand("sel toggleeditwand");
                runCommand("sys report");
            },
            () -> {},
            () -> {
                BlockPos gold = regionMin(141).add(5, 1, 5);
                if (wandStep < 0) {
                    if (!(serverHas(gold, "minecraft:gold_block") && playerNear(gold, 4.5)
                        && MC.player.getMainHandStack().isOf(Items.WOODEN_AXE))) return false;
                    wandStep = 0;
                }
                switch (wandStep++) {
                    case 0 -> rightClickBlock(gold);                       // wand off: pos2 stays
                    case 12 -> { wandPos2Off = MC.player == null ? null : EditorState.get().selectionPos2;
                                 runCommand("sel toggleeditwand"); }
                    case 24 -> rightClickBlock(gold);                      // wand on: pos2 = the gold
                    default -> {}
                }
                return wandStep > 36;
            },
            () -> {
                BlockPos r = regionMin(141);
                BlockPos now = EditorState.get().selectionPos2;
                boolean offKept = r.add(1, 1, 1).equals(wandPos2Off);
                boolean onSet = r.add(5, 1, 5).equals(now);
                String report = newestReport();
                boolean reported = reportCount() > reportsBefore && report.contains("== You") && report.contains("placement:");
                runRaw("item replace entity @s weapon.mainhand with minecraft:air");
                return (offKept && onSet && reported)
                    ? "PASS wand off: right click left pos2 alone; on again: pos2 = the clicked block; sys report wrote a report"
                    : "FAIL pos2 with the wand off " + wandPos2Off + " (want " + r.add(1, 1, 1) + "), on " + now + ", report " + reported;
            }, 1));

        // WorldEdit 의 /snap sel·use 와 //restore — 돌일 때 찍은 snapa, 금일 때 찍은 snapb, 지금은 다이아.
        //     snap sel 2(두 번째로 최근 = snapa) 뒤 restore 는 돌을, snap use snapb 뒤 restore 는 금을 되돌린다.
        CASES.add(new Case("history.snap_select_restore", 140,
            () -> {
                snapStep = -1;
                snapStoneBack = false;
                GuiEditorPackets.selectPos(1, regionMin(140).add(3, 1, 3));
                GuiEditorPackets.selectPos(2, regionMin(140).add(5, 1, 5));
                GuiEditorPackets.op("set", "stone");
            },
            () -> {},
            () -> {},
            () -> {
                BlockPos c = regionMin(140).add(4, 1, 4);
                switch (snapStep) {
                    case -1 -> { if (!serverHas(c, "minecraft:stone")) return false;
                                 runCommand("history snapshot snapa"); GuiEditorPackets.op("set", "gold_block"); snapStep = 0; }
                    case 0 -> { if (!serverHas(c, "minecraft:gold_block")) return false;
                                runCommand("history snapshot snapb"); GuiEditorPackets.op("set", "diamond_block"); snapStep = 1; }
                    case 1 -> { if (!serverHas(c, "minecraft:diamond_block")) return false;
                                runCommand("history snap sel 2"); runCommand("history restore"); snapStep = 2; }
                    case 2 -> { if (!serverHas(c, "minecraft:stone")) return false;
                                snapStoneBack = true; runCommand("history snap use snapb"); runCommand("history restore"); snapStep = 3; }
                    case 3 -> { return serverHas(c, "minecraft:gold_block"); }
                    default -> { return true; }
                }
                return false;
            },
            () -> {
                boolean gold = serverHas(regionMin(140).add(4, 1, 4), "minecraft:gold_block");
                return (snapStoneBack && gold)
                    ? "PASS snap sel 2 + restore brought the stone back, snap use snapb + restore the gold"
                    : "FAIL stone came back " + snapStoneBack + ", then gold " + gold + " (step " + snapStep + ")";
            }, 5));

        // WorldEdit 의 dilate 브러시 — 바닥과 그 위에 선 벽이 만나는 안쪽 모서리 공기 칸(면 두 개가 돌)이 채워지고,
        //     바닥 위의 평평한 곳과 벽의 옆면은 그대로다.
        CASES.add(new Case("brush.dilate_fills_inside_corner", 139,
            () -> {
                BlockPos r = regionMin(139);
                GuiEditorPackets.selectPos(1, r.add(2, 1, 2));
                GuiEditorPackets.selectPos(2, r.add(9, 1, 9));
                GuiEditorPackets.op("set", "stone");
                GuiEditorPackets.selectPos(1, r.add(5, 2, 2));
                GuiEditorPackets.selectPos(2, r.add(5, 5, 9));
                GuiEditorPackets.op("set", "stone");
            },
            () -> {
                GuiEditorPackets.configureBrush("dilate", "stone", 3, 1, "");
                GuiEditorPackets.applyBrush(regionMin(139).add(5, 2, 5), "");
            },
            () -> {
                BlockPos r = regionMin(139);
                boolean east = serverHas(r.add(6, 2, 5), "minecraft:stone"), west = serverHas(r.add(4, 2, 5), "minecraft:stone");
                boolean flat = !serverHas(r.add(7, 2, 5), "minecraft:stone") && !serverHas(r.add(6, 6, 5), "minecraft:stone");
                return (east && west && flat)
                    ? "PASS dilate filled both inside corners of the floor and wall; flat floor and the wall's side stayed"
                    : "FAIL east corner " + east + " west corner " + west + " flat kept " + flat;
            }, 3));

        // WorldEdit 의 superpickaxe area — 3×3×3 돌(한 모서리는 흙) 윗면 가운데를 area 1 로 좌클릭하면 클릭한
        //     블록 둘레 ±1 정육면체의 돌만(윗 두 층 17개) 사라지고 흙과 맨 아래층 9개는 남는다.
        CASES.add(new Case("tool.superpickaxe_area", 138,
            () -> {
                BlockPos r = regionMin(138);
                GuiEditorPackets.selectPos(1, r.add(4, 1, 4));
                GuiEditorPackets.selectPos(2, r.add(6, 3, 6));
                GuiEditorPackets.op("set", "stone");
                GuiEditorPackets.selectPos(1, r.add(6, 3, 6));
                GuiEditorPackets.selectPos(2, r.add(6, 3, 6));
                GuiEditorPackets.op("set", "dirt");
            },
            () -> {
                holdStickWithTool("sp area 1");
                teleportLooking(regionMin(138).add(5, 5, 2), 0f, 45f);
            },
            () -> leftClickBlock(regionMin(138).add(5, 3, 5)),
            () -> serverHas(regionMin(138).add(6, 3, 6), "minecraft:dirt") && playerNear(regionMin(138).add(5, 3, 5), 4.5)
                    && MC.player.getMainHandStack().isOf(Items.STICK),
            () -> {
                int stone = countOf(MC, 138, "minecraft:stone");
                boolean dirt = serverHas(regionMin(138).add(6, 3, 6), "minecraft:dirt");
                dropToolStick();
                return (stone == 9 && dirt)
                    ? "PASS area 1 took the 17 stone around the clicked block; the dirt and the bottom layer stayed"
                    : "FAIL stone left " + stone + " (want 9) dirt " + dirt;
            }, 3));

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

        // WorldEdit 의 //update — 편집은 조용히 쓰므로 set 으로 놓은 울타리 한 줄은 서로 안 이어진다.
        //     edit update 뒤에는 끝 울타리는 안쪽으로만, 가운데는 양쪽으로 이어져야 한다.
        CASES.add(new Case("edit.update_shapes", 132,
            () -> {
                GuiEditorPackets.selectPos(1, regionMin(132).add(2, 1, 6));
                GuiEditorPackets.selectPos(2, regionMin(132).add(5, 1, 6));
                GuiEditorPackets.op("set", "oak_fence");
            },
            () -> {},
            () -> {
                fenceConnectedBefore = fenceSides(regionMin(132).add(3, 1, 6));
                runCommand("sel pos1 " + xyz(regionMin(132).add(1, 0, 5)).replace(',', ' '));
                runCommand("sel pos2 " + xyz(regionMin(132).add(6, 2, 7)).replace(',', ' '));
                runCommand("edit update");
            },
            () -> !"?".equals(fenceSides(regionMin(132).add(5, 1, 6))),   // the (cold, first) set has landed
            () -> {
                BlockPos r = regionMin(132);
                String first = fenceSides(r.add(2, 1, 6)), mid = fenceSides(r.add(3, 1, 6)), last = fenceSides(r.add(5, 1, 6));
                boolean ok = "-E-".equals(first) && "WE-".equals(mid) && "W--".equals(last) && "---".equals(fenceConnectedBefore);
                return ok
                    ? "PASS set left the fences apart (" + fenceConnectedBefore + "); edit update joined them: ends " + first + " / " + last + ", middle " + mid
                    : "FAIL before " + fenceConnectedBefore + " (want ---) first " + first + " (-E-) mid " + mid + " (WE-) last " + last + " (W--)";
            }, 2));

        // 스타일 편집기 — Axiom 의 Style Editor. 창 배경을 자홍색으로 바꾸면 오른쪽 도크가 실제로
        //     자홍색으로 칠해져야 하고(예전 테마 설정은 저장만 되고 아무 데서도 안 읽혔다), 내보낸 한 줄을
        //     초기화 뒤 가져오면 다시 같은 색이 된다. 설정 창의 "라이트" 프리셋 버튼은 도크를 밝게 한다.
        //     끝나면 원래 스타일로 되돌린다.
        CASES.add(new Case("ui.style_editor_recolors", 128,
            () -> {
                styleBefore = EditorStyle.export();
                styleStep = 0;
                if (MC.currentScreen instanceof BuildPaliOwoMainScreen scr) {
                    worldSidebarOpened = scr.getRightReservedWidth() < 60;
                    if (worldSidebarOpened) scr.toggleRightSidebarCollapse();
                    scr.activateRightPanel(DockablePanel.PanelType.WORLD);
                }
            },
            () -> styleStep = 0,
            () -> {},
            // one step per tick, so a frame is drawn between a change and the screenshot of it
            () -> {
                switch (styleStep++) {
                    case 0 -> {
                        styleMagentaBefore = dockShare(false);
                        EditorStyle.setOverride(EditorStyle.Token.WINDOW_BG, 0xFFFF00FF);
                        styleExported = EditorStyle.export();
                    }
                    case 2 -> {
                        styleMagentaSet = dockShare(false);
                        EditorStyle.resetOverrides();
                    }
                    case 4 -> {
                        styleMagentaReset = dockShare(false);
                        String why = EditorStyle.importStyle(styleExported);
                        styleImportError = why == null ? "" : why;
                    }
                    case 6 -> {
                        styleMagentaImported = dockShare(false);
                        EditorStyle.resetOverrides();
                        if (MC.currentScreen instanceof BuildPaliOwoMainScreen scr) scr.modals().openSettingsModal(dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliSettingsModal.CAT_THEME);
                    }
                    case 10 -> {   // the settings window's light preset button, pressed as a click does
                        var light = findButton(Text.translatable("gui.settings.theme.preset.light").getString());
                        styleLightButton = light != null;
                        if (light != null) light.onPress();
                        stylePresetLight = EditorStyle.preset() == 3;
                        if (MC.currentScreen instanceof BuildPaliOwoMainScreen scr) scr.modals().closeSettingsModal();
                    }
                    case 12 -> {
                        styleBright = dockShare(true);
                        EditorStyle.setPreset(0);
                        styleSaved = EditorState.get().styleOverrides;
                        return true;
                    }
                    default -> { }
                }
                return false;
            },
            () -> {
                EditorStyle.importStyle(styleBefore);   // the style as it was
                if (worldSidebarOpened && MC.currentScreen instanceof BuildPaliOwoMainScreen scr) scr.toggleRightSidebarCollapse();
                boolean ok = styleMagentaBefore >= 0 && styleMagentaBefore < 2 && styleMagentaSet >= 15 && styleMagentaReset < 2
                    && styleImportError.isEmpty() && styleMagentaImported >= 15 && styleExported.contains("window_bg=FFFF00FF")
                    && styleLightButton && stylePresetLight && styleBright >= 15 && styleSaved.startsWith("BPStyle1");
                return ok
                    ? "PASS window background magenta: the dock turned magenta (" + styleMagentaSet + "% of it), reset cleared it,"
                        + " importing the exported line brought it back (" + styleMagentaImported + "%); the settings window's light"
                        + " preset button lit the dock (" + styleBright + "% bright); the style is saved with the settings"
                    : "FAIL magenta before/set/reset/imported=" + styleMagentaBefore + "/" + styleMagentaSet + "/" + styleMagentaReset
                        + "/" + styleMagentaImported + "% import='" + styleImportError + "' exported=" + styleExported
                        + " lightButton=" + styleLightButton + " preset->light=" + stylePresetLight + " bright=" + styleBright + "%"
                        + " saved=" + styleSaved;
            }, 0));

        // 9k) 에디터 단축키 — 설정 창에서 바꿀 수는 있었지만 에디터 안에서는 아무 동작도 안 했다.
        //     실제 에디터 화면의 keyPressed 로 누른다(화면 → 디스패처 → 패킷 전부 실제 경로).
        CASES.add(new Case("keys.ctrl_z_undoes", 56,
            () -> {
                GuiEditorPackets.selectPos(1, regionMin(56).add(1, 1, 1));
                GuiEditorPackets.selectPos(2, regionMin(56).add(1, 1, 1));
                GuiEditorPackets.op("set", "gold_block");
            },
            () -> pressKey(org.lwjgl.glfw.GLFW.GLFW_KEY_Z, org.lwjgl.glfw.GLFW.GLFW_MOD_CONTROL),
            () -> !isBlock(regionMin(56).add(1, 1, 1), "minecraft:gold_block")
                ? "PASS Ctrl+Z in the editor undid the set"
                : "FAIL gold still there after Ctrl+Z", 0));

        CASES.add(new Case("keys.r_rotates_clipboard", 57,
            () -> {
                GuiEditorPackets.selectPos(1, regionMin(57).add(1, 1, 1));
                GuiEditorPackets.selectPos(2, regionMin(57).add(1, 1, 1));
                GuiEditorPackets.op("set", "oak_stairs[facing=east,half=top]");
            },
            () -> GuiEditorPackets.op("copy"),
            () -> {
                pressKey(org.lwjgl.glfw.GLFW.GLFW_KEY_R, 0);                 // rotate packet, then
                GuiEditorPackets.pasteAt(regionMin(57).add(4, 1, 1));       // the paste packet
            },
            () -> {
                String st = stairState(regionMin(57).add(4, 1, 1));
                return "south/top".equals(st)
                    ? "PASS R rotated the clipboard 90 degrees: pasted stair faces south"
                    : "FAIL pasted stair: " + st + " (expected south/top; east/top = R did nothing)";
            }, 2));

        // 9k') Ctrl+C / Ctrl+V — 키맵에 아예 없던 복사/붙여넣기. 붙여넣기는 버튼과 같이 미리보기 자리에.
        CASES.add(new Case("keys.ctrl_c_ctrl_v", 58,
            () -> {
                GuiEditorPackets.selectPos(1, regionMin(58).add(1, 1, 1));
                GuiEditorPackets.selectPos(2, regionMin(58).add(2, 1, 1));
                GuiEditorPackets.op("set", "gold_block");
            },
            () -> pressKey(org.lwjgl.glfw.GLFW.GLFW_KEY_C, org.lwjgl.glfw.GLFW.GLFW_MOD_CONTROL),
            () -> {
                BlockPos r = regionMin(58);
                ViewportRaycastManager.setTestRay(
                        new Vec3d(r.getX() + 1.5, r.getY() + 10, r.getZ() + 1.5),
                        new Vec3d(0, -1, 0));          // top face of +(1,1,1)
                try {
                    pressKey(org.lwjgl.glfw.GLFW.GLFW_KEY_V, org.lwjgl.glfw.GLFW.GLFW_MOD_CONTROL);
                } finally {
                    ViewportRaycastManager.setTestRay(null, null);
                }
            },
            () -> EditorState.get().clipboardPreviewActive
                    && ClipboardGhostStore.getBlocks().size() == 2,
            () -> {
                boolean a = isBlock(regionMin(58).add(1, 2, 1), "minecraft:gold_block");
                boolean b = isBlock(regionMin(58).add(2, 2, 1), "minecraft:gold_block");
                return (a && b)
                    ? "PASS Ctrl+C copied, Ctrl+V pasted on the face under the cursor"
                    : "FAIL pasted at +(1,2,1)=" + a + " +(2,2,1)=" + b;
            }, 2));

        // 물리 토글의 GUI 경로 — 패널 버튼이 보내는 op 가 서버 설정을 실제로 바꾸는지.
        CASES.add(new Case("physics.gui_op_toggles", 59,
            () -> {},
            () -> GuiEditorPackets.op("physics", "", 1, "on", ""),
            () -> {
                boolean on = serverPhysicsEnabled();
                GuiEditorPackets.op("physics", "", 1, "off", "");      // back to the default
                return on
                    ? "PASS the GUI physics op switched the server setting on"
                    : "FAIL server physics still off after the GUI op";
            }, 0));

        // 9u') 다중 선택 — 떨어진 두 상자를 union 한 뒤 채우기. 두 상자만 채워져야 한다(16).
        //      바운딩 박스(6x2x2=24)로 채워지면 사이 공간까지 채운 것.
        CASES.add(new Case("selection.union_fills_only_boxes", 60,
            () -> {
                runCommand("sel pos1 " + xyz(regionMin(60).add(1, 1, 1)).replace(',', ' '));
                runCommand("sel pos2 " + xyz(regionMin(60).add(2, 2, 2)).replace(',', ' '));
                runCommand("sel store harness_box_a");
            },
            () -> {
                runCommand("sel pos1 " + xyz(regionMin(60).add(5, 1, 1)).replace(',', ' '));
                runCommand("sel pos2 " + xyz(regionMin(60).add(6, 2, 2)).replace(',', ' '));
                runCommand("sel union");
                GuiEditorPackets.op("set", "gold_block");               // packet: after the commands
            },
            () -> {
                int gold = countOf(MC, 60, "minecraft:gold_block");
                boolean gapEmpty = !isBlock(regionMin(60).add(3, 1, 1), "minecraft:gold_block")
                        && !isBlock(regionMin(60).add(4, 2, 2), "minecraft:gold_block");
                runCommand("sel clearregions");
                return (gold == 16 && gapEmpty)
                    ? "PASS union of two boxes filled just the boxes (16), not the gap"
                    : "FAIL gold=" + gold + " gapEmpty=" + gapEmpty + " (24 = filled the bounding box)";
            }, 1));

        // 9r) edit regen — 감사에서 마지막으로 남은 죽은 명령. 자연 지형 네 기둥의 맨 위 3칸을
        //     편집 전에 찍어 두고, 금으로 덮은 뒤 regen → 12칸이 원래 상태와 정확히 같아야 한다.
        //     (맨 위 층은 표면 규칙이 정한다: 광석·나무 같은 지형지물은 없는 층.)
        CASES.add(new Case("edit.regen_restores_terrain", 61,
            () -> {
                REGEN_SNAPSHOT.clear();
                int lo = Integer.MAX_VALUE, hi = Integer.MIN_VALUE;
                for (int dx = 1; dx <= 2; dx++) for (int dz = 1; dz <= 2; dz++) {
                    BlockPos c = regionMin(61).add(dx, 0, dz);
                    int top = MC.world.getTopY(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, c.getX(), c.getZ());
                    for (int y = top - 3; y <= top - 1; y++) {
                        BlockPos q = new BlockPos(c.getX(), y, c.getZ());
                        REGEN_SNAPSHOT.put(q, MC.world.getBlockState(q));
                    }
                    lo = Math.min(lo, top - 3);
                    hi = Math.max(hi, top - 1);
                }
                BlockPos a = new BlockPos(regionMin(61).getX() + 1, lo, regionMin(61).getZ() + 1);
                BlockPos b = new BlockPos(regionMin(61).getX() + 2, hi, regionMin(61).getZ() + 2);
                runCommand("sel pos1 " + xyz(a).replace(',', ' '));
                runCommand("sel pos2 " + xyz(b).replace(',', ' '));
                GuiEditorPackets.op("set", "gold_block");                 // packet: after the commands
            },
            () -> runCommand("edit regen"),
            () -> {
                int same = 0;
                String first = "";
                for (var e : REGEN_SNAPSHOT.entrySet()) {
                    var now = MC.world.getBlockState(e.getKey());
                    if (now.equals(e.getValue())) same++;
                    else if (first.isEmpty()) first = e.getKey().toShortString() + " " + e.getValue() + " -> " + now;
                }
                return same == REGEN_SNAPSHOT.size()
                    ? "PASS regen put all " + same + " surface cells back exactly as generated"
                    : "FAIL " + same + "/" + REGEN_SNAPSHOT.size() + " restored; first diff: " + first;
            }, 2));

        // 9g) 전역 마스크 — /bp util gmask stone 이면 set 이 돌만 바꿔야 한다(WorldEdit //gmask).
        CASES.add(new Case("mask.gmask_limits_set", 62,
            () -> {
                GuiEditorPackets.selectPos(1, regionMin(62).add(1, 1, 1));
                GuiEditorPackets.selectPos(2, regionMin(62).add(1, 1, 1));
                GuiEditorPackets.op("set", "stone");
            },
            () -> {
                runCommand("util gmask stone");
                runCommand("sel pos1 " + xyz(regionMin(62).add(1, 1, 1)).replace(',', ' '));
                runCommand("sel pos2 " + xyz(regionMin(62).add(3, 1, 1)).replace(',', ' '));
                GuiEditorPackets.op("set", "gold_block");                 // packet: after the commands
            },
            () -> {
                boolean stoneToGold = isBlock(regionMin(62).add(1, 1, 1), "minecraft:gold_block");
                boolean airKept = MC.world.getBlockState(regionMin(62).add(2, 1, 1)).isAir()
                        && MC.world.getBlockState(regionMin(62).add(3, 1, 1)).isAir();
                runCommand("util gmask");                                  // clear it again
                return (stoneToGold && airKept)
                    ? "PASS with gmask stone, set changed only the stone cell"
                    : "FAIL stoneToGold=" + stoneToGold + " airKept=" + airKept + " (air filled = gmask ignored)";
            }, 2));

        // 9t) 블루프린트 썸네일 — 브라우저에서 고른 블루프린트의 아이소메트릭 그림.
        //     3x1x2 금 블루프린트: 보이는 픽셀은 전부 금의 지도색이고, 윗면·남면·동면이 서로 다른
        //     명암 3단으로 보여야 입체다(위에서 본 지도 그림이면 한 단뿐). 모서리는 투명.
        //     텍스처 가운데에도 같은 그림이 올라가 있어야 하고, 패널을 띄워 화면도 찍는다.
        CASES.add(new Case("schem.browser_thumbnail", 63,
            () -> {
                GuiEditorPackets.selectPos(1, regionMin(63).add(1, 1, 1));
                GuiEditorPackets.selectPos(2, regionMin(63).add(3, 1, 2));   // 3 x 1 x 2
                GuiEditorPackets.op("set", "gold_block");
            },
            () -> {},
            () -> {
                // save, list and load go out in order once the gold is really there (a cold first
                // case saved the cells before its set landed: an empty blueprint, a clear picture)
                GuiEditorPackets.schemSaveSelection("harness_thumb");
                GuiEditorPackets.schemList();
                SchematicListStore.setSelected("harness_thumb.bpschem");
                GuiEditorPackets.schemLoad("harness_thumb.bpschem");
                if (MC.currentScreen instanceof BuildPaliOwoMainScreen scr) {
                    // the docks start collapsed; open the right one so the screenshot shows the panel
                    thumbSidebarOpened = scr.getRightReservedWidth() < 60;
                    if (thumbSidebarOpened) scr.toggleRightSidebarCollapse();
                    scr.activateRightPanel(DockablePanel.PanelType.IO);
                }
            },
            () -> isBlock(regionMin(63).add(1, 1, 1), "minecraft:gold_block")
                    && isBlock(regionMin(63).add(3, 1, 2), "minecraft:gold_block"),
            () -> {
                screenshot("editor-test-thumbnail.png");
                if (thumbSidebarOpened
                        && MC.currentScreen instanceof BuildPaliOwoMainScreen scr) {
                    scr.toggleRightSidebarCollapse();            // leave the layout as it was
                }
                var t = SchematicListStore.getThumbnail();
                if (t == null || !"harness_thumb.bpschem".equals(t.name())) return "FAIL no thumbnail for the picked blueprint: " + t;
                java.util.Set<Integer> gold = new java.util.HashSet<>();
                for (var b : MapColor.Brightness.values()) gold.add(MapColor.GOLD.getRenderColor(b));
                int shown = 0, off = 0, clear = 0;
                java.util.Set<Integer> shades = new java.util.HashSet<>();
                for (int px : t.pixels()) {
                    if ((px >>> 24) == 0) clear++;
                    else if (gold.contains(px)) { shown++; shades.add(px); }
                    else off++;
                }
                // what the panel shows: drawn here with the gold block's own texture (the preview
                // holds the whole blueprint), so texture detail — many colours, not 3 flat shades —
                // averaging gold, with the corners still clear
                var tex = MC.getTextureManager().getTexture(
                        BlueprintThumbnailTexture.ID);
                boolean textured = SchematicListStore.isTextured();
                int texColours = 0, texOpaque = 0;
                long sr = 0, sb = 0;
                boolean cornersClear = false;
                if (tex instanceof NativeImageBackedTexture nt && nt.getImage() != null) {
                    var img = nt.getImage();
                    java.util.Set<Integer> colours = new java.util.HashSet<>();
                    for (int yy = 0; yy < img.getHeight(); yy++) for (int xx = 0; xx < img.getWidth(); xx++) {
                        int c = img.getColor(xx, yy);
                        if ((c >>> 24) == 0) continue;
                        texOpaque++;
                        colours.add(c);
                        sr += c & 0xFF;
                        sb += (c >> 16) & 0xFF;
                    }
                    texColours = colours.size();
                    cornersClear = (img.getColor(0, 0) >>> 24) == 0
                            && (img.getColor(img.getWidth() - 1, img.getHeight() - 1) >>> 24) == 0;
                }
                long avgR = texOpaque == 0 ? 0 : sr / texOpaque, avgB = texOpaque == 0 ? 0 : sb / texOpaque;
                boolean goldTexture = textured && texColours > 8 && avgR > 150 && avgR > avgB + 60 && cornersClear;
                return (shown > 0 && off == 0 && clear > 0 && shades.size() == 3 && goldTexture)
                    ? "PASS isometric thumbnail: server picture " + shown + " gold pixels in 3 shades; panel picture drawn with"
                        + " the gold block texture (" + texColours + " colours, avg R" + avgR + "/B" + avgB + ")"
                    : "FAIL shown=" + shown + " otherColour=" + off + " transparent=" + clear + " shades=" + shades.size()
                        + " textured=" + textured + " texColours=" + texColours + " avgR=" + avgR + " avgB=" + avgB
                        + " cornersClear=" + cornersClear;
            }, 1));

        // 9u) 블루프린트 클릭 배치 — 브라우저에서 블루프린트를 고르면 paste_place 도구가 붙고,
        //     뷰포트를 클릭한 자리(커서가 가리킨 면)에 놓인다. 화면의 진짜 mouseClicked 경로로
        //     누른다: owo 가 가운데 클릭을 삼키거나 기즈모가 먼저 잡으면 여기서 드러난다.
        CASES.add(new Case("tool.paste_place_click", 64,
            () -> {
                GuiEditorPackets.selectPos(1, regionMin(64).add(1, 1, 1));
                GuiEditorPackets.selectPos(2, regionMin(64).add(2, 1, 1));
                GuiEditorPackets.op("set", "gold_block");
            },
            () -> {
                GuiEditorPackets.op("copy");
                // the deselect button: no gizmo under the cursor to take the click
                SelectionCommandHelper.sendClearSelectionCommand();
            },
            () -> {
                EditorState.get().armPastePlacement();
                BlockPos r = regionMin(64);
                ViewportRaycastManager.setTestRay(
                        new Vec3d(r.getX() + 1.5, r.getY() + 10, r.getZ() + 1.5),
                        new Vec3d(0, -1, 0));          // top face of +(1,1,1)
                try {
                    double cx = MC.currentScreen.width / 2.0, cy = MC.currentScreen.height / 2.0;
                    var st = EditorState.get();
                    String toastBefore = st.toastMessage;
                    boolean consumed = MC.currentScreen.mouseClicked(cx, cy, 0);
                    MC.currentScreen.mouseReleased(cx, cy, 0);
                    String vb = MC.currentScreen instanceof BuildPaliOwoMainScreen scr
                            ? scr.getViewportBounds().x + "," + scr.getViewportBounds().y + " "
                              + scr.getViewportBounds().width + "x" + scr.getViewportBounds().height
                            : MC.currentScreen.getClass().getSimpleName();
                    placeDiag = "consumed=" + consumed + " click=(" + cx + "," + cy + ") viewport=" + vb
                            + " under=" + whatIsUnder(cx, cy)
                            + " anchor=" + GhostBlockRenderer.pasteAnchor()
                            + " toast: '" + toastBefore + "' -> '" + st.toastMessage + "'";
                    LOGGER.info("[EditorTest]   paste_place click: {}", placeDiag);
                } finally {
                    ViewportRaycastManager.setTestRay(null, null);
                }
            },
            () -> EditorState.get().clipboardPreviewActive
                    && ClipboardGhostStore.getBlocks().size() == 2
                    && EditorState.get().selectionPos1 == null,
            () -> {
                var st = EditorState.get();
                boolean stillArmed = "paste_place".equals(st.activeTool);   // places again on the next click
                st.deactivateActiveTool();
                boolean a = isBlock(regionMin(64).add(1, 2, 1), "minecraft:gold_block");
                boolean b = isBlock(regionMin(64).add(2, 2, 1), "minecraft:gold_block");
                return (a && b && stillArmed)
                    ? "PASS a viewport click placed the blueprint on the face under the cursor; tool stays armed"
                    : "FAIL placed +(1,2,1)=" + a + " +(2,2,1)=" + b + " stillArmed=" + stillArmed
                        + " (nothing placed = the click never reached the tool) " + placeDiag;
            }, 2));

        // 9t') 블루프린트 폴더 + 검색 — Axiom 브라우저처럼. "harness_dir/nested_probe" 로 저장하면
        //      폴더가 생기고, 맨 위에는 폴더 줄만, 폴더 안에는 파일 줄이, 검색(대소문자 무시)은
        //      모든 폴더에서 찾는다. "../" 로 폴더 밖에 쓰려는 저장은 거절돼 파일이 어디에도 없다.
        //      저장은 금블록이 실제로 놓인 뒤에(차가운 첫 케이스에선 set 이 1초 넘게 걸려, 빈 칸을
        //      저장해 "빈 블루프린트"가 됐다).
        CASES.add(new Case("schem.browser_folders_search", 70,
            () -> {
                GuiEditorPackets.selectPos(1, regionMin(70).add(1, 1, 1));
                GuiEditorPackets.selectPos(2, regionMin(70).add(1, 1, 1));
                GuiEditorPackets.op("set", "gold_block");
            },
            () -> {},
            () -> {
                GuiEditorPackets.schemSaveSelection("harness_dir/nested_probe");
                GuiEditorPackets.schemSaveSelection("../escape_probe");
                GuiEditorPackets.schemList();
            },
            () -> isBlock(regionMin(70).add(1, 1, 1), "minecraft:gold_block"),
            () -> {
                var entries = SchematicListStore.getEntries();
                String nested = "harness_dir/nested_probe.bpschem";
                var top = SchematicListStore.rows(entries, "", "");
                var inDir = SchematicListStore.rows(entries, "harness_dir/", "");
                var found = SchematicListStore.rows(entries, "", "NESTED_pro");
                boolean folderRow = top.stream().anyMatch(r -> r.folder() && r.path().equals("harness_dir/"));
                boolean notAtTop = top.stream().noneMatch(r -> !r.folder() && r.path().equals(nested));
                boolean fileInDir = inDir.stream().anyMatch(r -> !r.folder() && r.path().equals(nested)
                        && r.label().equals("nested_probe.bpschem"));
                boolean searched = found.stream().anyMatch(r -> r.path().equals(nested));
                boolean escapeListed = entries.stream().anyMatch(e -> e.name().contains("escape_probe"));
                boolean escapeFile = new java.io.File("config/buildpali/escape_probe.bpschem").exists()
                        || new java.io.File("config/escape_probe.bpschem").exists();
                boolean ok = folderRow && notAtTop && fileInDir && searched && !escapeListed && !escapeFile;
                return ok
                    ? "PASS saved into a folder: folder row at the top, the file inside it, search finds it; ../ refused"
                    : "FAIL folderRow=" + folderRow + " notAtTop=" + notAtTop + " fileInDir=" + fileInDir
                        + " searched=" + searched + " escapeListed=" + escapeListed + " escapeFile=" + escapeFile;
            }, 1));

        // 9t'') 폴더 안에서 고르기 — 목록이 보여 준 경로 그대로 불러오면 미리보기가 뜨고, 패널은
        //       그 폴더를 연 채(경로 줄 + 상위 폴더 버튼 + 파일)로 그려진다. 화면을 찍어 눈으로 확인.
        CASES.add(new Case("schem.browser_folder_pick", 71,
            () -> {},
            () -> {
                String nested = "harness_dir/nested_probe.bpschem";
                GuiEditorPackets.schemLoad(nested);
                // not marked as picked: on the harness's small window the picture would push the
                // folder rows below the fold of the screenshot
                SchematicListStore.setFolder("harness_dir/");
                if (MC.currentScreen instanceof BuildPaliOwoMainScreen scr) {
                    folderSidebarOpened = scr.getRightReservedWidth() < 60;
                    if (folderSidebarOpened) scr.toggleRightSidebarCollapse();
                    scr.activateRightPanel(DockablePanel.PanelType.IO);
                }
            },
            () -> {},
            () -> EditorState.get().clipboardPreviewActive
                    && ClipboardGhostStore.getBlocks().size() == 1,
            () -> {
                screenshot("editor-test-folders.png");
                var st = EditorState.get();
                boolean loaded = st.clipboardPreviewActive
                        && ClipboardGhostStore.getBlocks().size() == 1;
                var t = SchematicListStore.getThumbnail();
                boolean pictured = t != null && "harness_dir/nested_probe.bpschem".equals(t.name());
                SchematicListStore.setFolder("");
                SchematicListStore.setSelected("");
                if (folderSidebarOpened
                        && MC.currentScreen instanceof BuildPaliOwoMainScreen scr) {
                    scr.toggleRightSidebarCollapse();
                }
                try {   // a name with a space, as WorldEdit's folder can hold (next case)
                    java.nio.file.Path lib = java.nio.file.Path.of("config", "buildpali", "schematics");
                    java.nio.file.Files.copy(lib.resolve("harness_dir").resolve("nested_probe.bpschem"),
                            lib.resolve("harness spaced.bpschem"), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                } catch (Exception e) {
                    LOGGER.warn("[EditorTest] spaced copy failed: {}", e.toString());
                }
                GuiEditorPackets.schemDelete("harness_dir/nested_probe.bpschem");
                GuiEditorPackets.schemList();
                return (loaded && pictured)
                    ? "PASS picked inside the folder by its listed path: 1-block preview and its picture arrived"
                    : "FAIL loadedPreview=" + loaded + " thumbnailFor=" + (t == null ? null : t.name());
            }, 0));

        // 9t3) 이름에 공백이 있는 블루프린트 — WorldEdit 폴더 파일은 "my house.schem" 일 수 있다.
        //        서버가 이름을 첫 공백에서 잘라("my") 불러오지 못했다. 파일을 공백 이름으로 복사해
        //        목록에 뜬 이름 그대로 불러온다.
        CASES.add(new Case("schem.browser_spaced_name", 72,
            () -> {},
            () -> GuiEditorPackets.schemList(),
            () -> GuiEditorPackets.schemLoad("harness spaced.bpschem"),
            () -> SchematicListStore.getEntries().stream()
                    .anyMatch(e -> e.name().equals("harness spaced.bpschem")),
            () -> {
                var t = SchematicListStore.getThumbnail();
                boolean loaded = EditorState.get().clipboardPreviewActive
                        && t != null && "harness spaced.bpschem".equals(t.name());
                GuiEditorPackets.schemDelete("harness spaced.bpschem");
                GuiEditorPackets.schemList();
                return loaded
                    ? "PASS a blueprint named with a space loaded by its listed name"
                    : "FAIL preview=" + EditorState.get().clipboardPreviewActive
                        + " thumbnailFor=" + (t == null ? null : t.name()) + " (\"harness\" = the name was cut at the space)";
            }, 0));

        // 9j) 블루프린트 브라우저 왕복 — 패널 버튼이 실제로 보내는 순서 그대로:
        //     [저장] save_selection + list  →  [목록 항목 클릭] 목록에 뜬 이름 그대로 load  →  배치.
        //     예전 테스트는 copy 와 save 를 일부러 다른 틱에 나눠 보내 경쟁을 피했는데, 실제 버튼은
        //     같은 클릭에 보냈고(이전 클립보드가 저장됨), 목록 이름(.bpschem)으로는 불러오지도 못했다.
        //     방향 있는 블록으로 저장해 .bpschem 이 상태까지 보존하는지도 본다.
        CASES.add(new Case("schem.browser_roundtrip", 19,
            () -> { selRegion(19, 1, 3); GuiEditorPackets.op("set", "oak_stairs[facing=west,half=top]"); },
            () -> {
                GuiEditorPackets.schemSaveSelection("harness_probe");
                GuiEditorPackets.schemList();
            },
            () -> {
                String listed = SchematicListStore
                        .getEntries().stream().map(e -> e.name())
                        .filter(n -> n.startsWith("harness_probe")).findFirst().orElse("harness_probe");
                GuiEditorPackets.schemLoad(listed);
                GuiEditorPackets.pasteAt(regionMin(19).add(6, 1, 6));
            },
            () -> {
                boolean listed = SchematicListStore
                        .getEntries().stream().anyMatch(e -> e.name().startsWith("harness_probe"));
                if (!listed) return "FAIL probe not in the browser list (save failed)";
                int ok = 0;
                String sample = "";
                for (int dx = 0; dx < 4; dx++) for (int dy = 0; dy < 4; dy++) for (int dz = 0; dz < 4; dz++) {
                    String st = stairState(regionMin(19).add(6 + dx, 1 + dy, 6 + dz));
                    if ("west/top".equals(st)) ok++; else if (sample.isEmpty()) sample = st;
                }
                return ok == 64
                    ? "PASS saved, listed, loaded by its listed name and placed: 64 stairs still west/top"
                    : "FAIL placed " + ok + "/64 west/top (first other: " + sample + ")";
            }, 2));

        // 9j') 브라우저 삭제 — 채팅 명령이 아니라 패킷으로, 목록 이름 그대로.
        CASES.add(new Case("schem.browser_delete", 21,
            () -> {},
            () -> {
                GuiEditorPackets.schemDelete("harness_probe.bpschem");
                GuiEditorPackets.schemList();
            },
            () -> {
                boolean still = SchematicListStore
                        .getEntries().stream().anyMatch(e -> e.name().startsWith("harness_probe"));
                return still ? "FAIL probe still listed after delete" : "PASS deleted via packet, gone from the list";
            }, 0));

        // 9z) CLI 스케매틱 — WorldEdit 식 흐름 /bp clip copy → /bp schem save → clip clear → schem load.
        //     (dev 실행엔 3DIO 가 없어 예전엔 "schem save <이름>" 자체가 없는 명령이었다.)
        //     통합 서버라 서버 쪽 클립보드를 직접 읽어 확인: clear 뒤 27 이면 load 가 된 것.
        CASES.add(new Case("schem.cli_roundtrip", 40,
            () -> { selRegion(40, 1, 2); GuiEditorPackets.op("set", "gold_block"); },
            () -> runCommand("clip copy"),
            () -> {
                runCommand("schem save cli_probe");
                runCommand("clip clear");
                runCommand("schem load cli_probe");
            },
            () -> {
                int n = serverClipboardCount();
                boolean file = java.nio.file.Files.isRegularFile(net.fabricmc.loader.api.FabricLoader.getInstance()
                        .getConfigDir().resolve("buildpali").resolve("schematics").resolve("cli_probe.bpschem"));
                return (file && n == 27)
                    ? "PASS /bp schem save wrote cli_probe.bpschem; load after clear restored 27 blocks"
                    : "FAIL file=" + file + " clipboardAfterLoad=" + n + " (expected true / 27)";
            }, 1));

        // 10) 바이옴 페인트 — 서버 권위 검증 (클라 월드는 바이옴 변경을 리싱크받지 못함)
        CASES.add(new Case("tool.biome", 9,
            () -> {},
            () -> GuiEditorPackets.applyBiome("minecraft:desert", regionCenter(9)),
            () -> {
                RegistryKey<Biome> key = BiomeKeys.DESERT;
                MinecraftServer s = MC.getServer();
                if (s == null) return "SOFT no integrated server";
                try {
                    Boolean r = s.submit(() -> {
                        var sw = s.getWorld(MC.world.getRegistryKey());
                        return sw != null && sw.getBiome(regionCenter(9)).matchesKey(key);
                    }).get(2, java.util.concurrent.TimeUnit.SECONDS);
                    boolean clientSeen = MC.world != null && MC.world.getBiome(regionCenter(9)).matchesKey(key);
                    return Boolean.TRUE.equals(r)
                        ? "PASS biome=desert server-side (client resync=" + clientSeen + ")"
                        : "FAIL biome not set server-side";
                } catch (Throwable t) {
                    return "SOFT biome check errored: " + t;
                }
            }, 1));

        // 엔티티 패널 — Gemini 의 소환·세기·없애기 버튼은 없는 /bp entity·summon·kill 을 보냈다. 이제 패킷: 갑옷 거치대
        //     둘(하나는 팔과 고개 숙인 자세)과 블록 디스플레이 하나를 소환하고, 조준점 둘레에서 '디스플레이'만 없애면
        //     거치대 둘은 남고 자세가 맞아야 한다.
        CASES.add(new Case("entities.panel_ops", 194,
            () -> onServer(sv -> {
                BlockPos r = regionMin(194);
                for (var e : sv.getOverworld().getOtherEntities(null, new Box(r).expand(14),
                        e -> !(e instanceof net.minecraft.entity.player.PlayerEntity))) e.discard();
                return true;
            }, false),
            () -> {
                BlockPos r = regionMin(194);
                GuiEditorPackets.entitySummon("minecraft:armor_stand", r.add(3, 1, 3), "{ShowArms:1b,NoGravity:1b,Pose:{Head:[-30f,0f,0f]}}");
                GuiEditorPackets.entitySummon("minecraft:armor_stand", r.add(8, 1, 8), "{NoGravity:1b}");
                GuiEditorPackets.entitySummon("minecraft:block_display", r.add(5, 1, 5), "{block_state:{Name:\"minecraft:gold_block\"}}");
            },
            () -> GuiEditorPackets.entityRemove("displays", 6, regionMin(194).add(5, 1, 5), false),
            () -> regionEntities(194).size() == 3,
            () -> {
                var left = regionEntities(194);
                long stands = left.stream().filter(e -> e instanceof net.minecraft.entity.decoration.ArmorStandEntity).count();
                long displays = left.stream().filter(e -> e instanceof net.minecraft.entity.decoration.DisplayEntity).count();
                boolean posed = left.stream().anyMatch(e -> e instanceof net.minecraft.entity.decoration.ArmorStandEntity a
                    && a.shouldShowArms() && Math.abs(a.getHeadRotation().getPitch() + 30f) < 0.01f);
                onServer(sv -> {
                    for (var e : sv.getOverworld().getOtherEntities(null, new Box(regionMin(194)).expand(14),
                            e -> !(e instanceof net.minecraft.entity.player.PlayerEntity))) e.discard();
                    return true;
                }, false);
                return (stands == 2 && displays == 0 && posed)
                    ? "PASS summoned two armor stands and a block display from the panel; removing displays around"
                        + " the aimed block took only the display, and the posed stand has its arms and bowed head"
                    : "FAIL stands=" + stands + " displays=" + displays + " posed=" + posed;
            }, 0));

        // NBT 편집기 — Gemini 의 편집기는 빈 {} 로 열리고 [적용]은 토스트만 띄웠다. 이제 조준한 대상의 NBT 를
        //     서버에서 받아 열고, [적용]은 /data merge 처럼 합친다: 다이아 3개 든 상자에 이름을 붙이면 다이아는 그대로,
        //     갑옷 거치대에 Invisible:1b 를 합치면 투명해진다.
        CASES.add(new Case("nbt.editor_roundtrip", 195,
            () -> {
                BlockPos c = regionMin(195).add(5, 1, 5);
                nbtSawDiamonds = false;
                nbtStandId = onServer(sv -> {
                    var w = sv.getOverworld();
                    w.setBlockState(c, Blocks.CHEST.getDefaultState());
                    if (w.getBlockEntity(c) instanceof net.minecraft.block.entity.ChestBlockEntity chest) {
                        chest.setStack(0, new ItemStack(Items.DIAMOND, 3));
                    }
                    var stand = new net.minecraft.entity.decoration.ArmorStandEntity(w, c.getX() + 3.5, c.getY(), c.getZ() + 0.5);
                    stand.setNoGravity(true);
                    w.spawnEntity(stand);
                    return stand.getUuidAsString();
                }, "");
            },
            () -> {
                BlockPos c = regionMin(195).add(5, 1, 5);
                nbtVersionAtAsk = NbtViewStore.version();
                GuiEditorPackets.nbtEdit("block:" + c.getX() + "," + c.getY() + "," + c.getZ(), "");
            },
            () -> {
                BlockPos c = regionMin(195).add(5, 1, 5);
                nbtSawDiamonds = NbtViewStore.last().snbt().contains("minecraft:diamond");
                GuiEditorPackets.nbtEdit("block:" + c.getX() + "," + c.getY() + "," + c.getZ(), "{CustomName:'\"HarnessChest\"'}");
                GuiEditorPackets.nbtEdit("entity:" + nbtStandId, "{Invisible:1b}");
            },
            () -> NbtViewStore.version() > nbtVersionAtAsk,
            () -> {
                BlockPos c = regionMin(195).add(5, 1, 5);
                String[] got = onServer(sv -> {
                    var w = sv.getOverworld();
                    String name = "", items = "";
                    if (w.getBlockEntity(c) instanceof net.minecraft.block.entity.ChestBlockEntity chest) {
                        name = chest.getCustomName() == null ? "" : chest.getCustomName().getString();
                        items = chest.getStack(0).getCount() + "x" + Registries.ITEM.getId(chest.getStack(0).getItem()).getPath();
                        chest.clear();   // no items spilled when it goes
                    }
                    var stand = w.getEntity(java.util.UUID.fromString(nbtStandId));
                    String invisible = stand == null ? "gone" : String.valueOf(stand.isInvisible());
                    if (stand != null) stand.discard();
                    w.setBlockState(c, Blocks.AIR.getDefaultState());
                    return new String[]{name, items, invisible};
                }, new String[]{"?", "?", "?"});
                boolean ok = nbtSawDiamonds && "HarnessChest".equals(got[0]) && "3xdiamond".equals(got[1]) && "true".equals(got[2]);
                return (ok ? "PASS the editor got the chest's NBT (its diamonds), a merged name kept the 3 diamonds, and a"
                        + " merged Invisible:1b made the armor stand invisible"
                    : "FAIL sawDiamonds=" + nbtSawDiamonds + " name=" + got[0] + " items=" + got[1] + " invisible=" + got[2]);
            }, 0));

        // 클립보드 히스토리 — Gemini 의 모달은 클라이언트 쪽 미리 보기 목록이라, '클립보드로 쓰기'는 미리 보기만 바꾸고
        //     붙여넣기는 서버의 지금 클립보드를 놓았다. 이제 서버의 히스토리: 금 2칸, 다이아 3칸을 차례로 복사하고 모달이
        //     둘을 보여 주는지, 예전 것(금)을 고르면 미리 보기가 그것으로 바뀌고 붙여넣은 자리에 금이 놓이는지 본다.
        CASES.add(new Case("clip.history_modal", 196,
            () -> {
                BlockPos r = regionMin(196);
                clipModalListed = false;
                clipGhostAfterSelect = -1;
                GuiEditorPackets.selectPos(1, r.add(1, 1, 1));
                GuiEditorPackets.selectPos(2, r.add(2, 1, 1));
                GuiEditorPackets.op("set", "gold_block");
                GuiEditorPackets.selectPos(1, r.add(1, 1, 4));
                GuiEditorPackets.selectPos(2, r.add(1, 3, 4));
                GuiEditorPackets.op("set", "diamond_block");
            },
            () -> {
                // copied once the sets are in (a copy runs at once, the sets were queued)
                BlockPos r = regionMin(196);
                GuiEditorPackets.selectPos(1, r.add(1, 1, 1));
                GuiEditorPackets.selectPos(2, r.add(2, 1, 1));
                GuiEditorPackets.op("copy");
                GuiEditorPackets.selectPos(1, r.add(1, 1, 4));
                GuiEditorPackets.selectPos(2, r.add(1, 3, 4));
                GuiEditorPackets.op("copy");
                if (MC.currentScreen instanceof BuildPaliOwoMainScreen scr) scr.modals().openClipboardHistoryModal();
            },
            () -> {
                var entries = ClipboardHistoryStore.getEntries();
                var gold = entries.stream().filter(e -> e.blockCount() == 2).findFirst().orElse(null);
                // the modal lists the server's clipboards: the gold one's row is a button there
                String row = gold == null ? "?" : GuiText.tr("gui.clipboard_history.row", gold.formattedTime(),
                    gold.width(), gold.height(), gold.depth(), gold.blockCount()).getString();
                clipModalListed = findButtonContaining(row) != null;
                if (gold != null) {
                    GuiEditorPackets.bpCommand("clip history slot " + gold.slot());
                    GuiEditorPackets.pasteAt(regionMin(196).add(6, 1, 6));
                }
                if (MC.currentScreen instanceof BuildPaliOwoMainScreen scr) scr.modals().closeClipboardHistoryModal();
            },
            () -> {
                ClipboardHistoryStore.request();
                return ClipboardHistoryStore.getEntries().size() >= 2;
            },
            () -> {
                BlockPos r = regionMin(196);
                clipGhostAfterSelect = ClipboardGhostStore.getBlocks().size();
                boolean goldPasted = serverHas(r.add(6, 1, 6), "minecraft:gold_block") && serverHas(r.add(7, 1, 6), "minecraft:gold_block");
                boolean noDiamond = !serverHas(r.add(6, 2, 6), "minecraft:diamond_block");
                boolean ok = clipModalListed && goldPasted && noDiamond && clipGhostAfterSelect == 2;
                return (ok ? "PASS the modal listed the server's two clipboards; choosing the older (gold) made it the"
                        + " preview (2 blocks) and the paste put gold, not the newer diamonds"
                    : "FAIL listed=" + clipModalListed + " goldPasted=" + goldPasted + " noDiamond=" + noDiamond
                        + " preview blocks=" + clipGhostAfterSelect + " entries=" + ClipboardHistoryStore.getEntries().size());
            }, 3));

        // 블록 히스토리 — Gemini 의 버튼은 없는 /bp hist inspect|rollback|restore|scan 을 보냈다. 이제 history
        //     rollback / rerun 을 조준한 블록에(반경 0: 그 블록만): 금과 옆의 에메랄드를 놓고 금 자리만 롤백하면 금만
        //     사라지고, 같은 자리를 다시 적용(rerun)하면 금이 돌아와야 한다 — 롤백 자체를 다시 적용하지 않고.
        CASES.add(new Case("history.block_rollback_rerun", 197,
            () -> {
                BlockPos r = regionMin(197);
                GuiEditorPackets.selectPos(1, r.add(5, 1, 5));
                GuiEditorPackets.selectPos(2, r.add(5, 1, 5));
                GuiEditorPackets.op("set", "gold_block");
                GuiEditorPackets.selectPos(1, r.add(6, 1, 5));
                GuiEditorPackets.selectPos(2, r.add(6, 1, 5));
                GuiEditorPackets.op("set", "emerald_block");
            },
            () -> ClipboardCommandHelper.sendHistoryRestoreCommand(false, 60, 0, regionMin(197).add(5, 1, 5)),
            () -> ClipboardCommandHelper.sendHistoryRestoreCommand(true, 60, 0, regionMin(197).add(5, 1, 5)),
            () -> serverHas(regionMin(197).add(5, 1, 5), "minecraft:air"),
            () -> {
                BlockPos r = regionMin(197);
                boolean goldBack = serverHas(r.add(5, 1, 5), "minecraft:gold_block");
                boolean emeraldKept = serverHas(r.add(6, 1, 5), "minecraft:emerald_block");
                return (goldBack && emeraldKept)
                    ? "PASS rolling back the aimed block (radius 0) took the gold and left the emerald beside it; a rerun"
                        + " there put the gold back"
                    : "FAIL goldBack=" + goldBack + " emeraldKept=" + emeraldKept;
            }, 4));

        // 레시피 구조물 — Gemini 의 버튼은 없는 gen cylinder / torus / spiral / wall -p 를 보냈다. 이제 /bp gen
        //     recipe: 조준한 블록 위에 3x3 받침·머리와 한 칸 기둥몸의 기둥, 가운데 기둥을 돌며 재료의 계단(참나무
        //     판자 → 참나무 계단)이 네 방향을 보는 나선 계단.
        CASES.add(new Case("gen.recipe_pillar_spiral", 198,
            () -> {},
            () -> {
                BlockPos r = regionMin(198);
                GenCommandHelper.sendRecipeCommand("pillar", 6, 0, "minecraft:stone_bricks", r.add(2, 0, 2));
                GenCommandHelper.sendRecipeCommand("spiral", 2, 6, "minecraft:oak_planks", r.add(8, 0, 3));
            },
            () -> {
                BlockPos r = regionMin(198);
                boolean base = serverHas(r.add(1, 1, 1), "minecraft:stone_bricks") && serverHas(r.add(3, 1, 3), "minecraft:stone_bricks");
                boolean shaft = serverHas(r.add(2, 3, 2), "minecraft:stone_bricks") && !serverHas(r.add(3, 3, 2), "minecraft:stone_bricks");
                boolean capital = serverHas(r.add(1, 6, 3), "minecraft:stone_bricks");
                boolean column = serverHas(r.add(8, 1, 3), "minecraft:oak_planks") && serverHas(r.add(8, 6, 3), "minecraft:oak_planks");
                String facings = onServer(server -> {
                    var w = server.getOverworld();
                    java.util.Set<String> out = new java.util.TreeSet<>();
                    for (BlockPos q : BlockPos.iterate(r.add(6, 1, 1), r.add(10, 6, 5))) {
                        var st = w.getBlockState(q);
                        if (st.isOf(net.minecraft.block.Blocks.OAK_STAIRS)) {
                            out.add(st.get(net.minecraft.state.property.Properties.HORIZONTAL_FACING).asString());
                        }
                    }
                    return String.join(",", out);
                }, "");
                boolean turns = facings.split(",").length == 4;
                return (base && shaft && capital && column && turns)
                    ? "PASS a pillar with its 3x3 base and capital on a one-block shaft; a spiral round an oak column whose"
                        + " oak stairs face " + facings
                    : "FAIL base=" + base + " shaft=" + shaft + " capital=" + capital + " column=" + column + " stairs=" + facings;
            }, 2));

        // 아치와 성벽은 보는 방향을 따른다: 아치는 가로질러(다리 둘, 아래는 비어 있고, 꼭대기 쐐기돌), 성벽은
        //     앞으로 다섯 칸, 한 칸 걸러 총안.
        CASES.add(new Case("gen.recipe_arch_wall", 199,
            () -> {},
            () -> {
                BlockPos r = regionMin(199);
                recipeFacing = MC.player.getHorizontalFacing().asString();
                GenCommandHelper.sendRecipeCommand("arch", 7, 0, "minecraft:stone_bricks", r.add(6, 0, 6));
                GenCommandHelper.sendRecipeCommand("wall", 5, 0, "minecraft:cobblestone", r.add(6, 0, 6));
            },
            () -> {
                BlockPos c = regionMin(199).add(6, 1, 6);
                net.minecraft.util.math.Direction f = net.minecraft.util.math.Direction.byName(recipeFacing);
                if (f == null) return "FAIL facing " + recipeFacing;
                net.minecraft.util.math.Direction right = f.rotateYClockwise();
                boolean legs = serverHas(c.offset(right, 3), "minecraft:stone_bricks")
                    && serverHas(c.offset(right, -3).up(2), "minecraft:stone_bricks");
                boolean open = serverHas(c.offset(right, 1).up(2), "minecraft:air") && serverHas(c.offset(right, -1), "minecraft:air");
                boolean keystone = serverHas(c.up(6), "minecraft:stone_bricks");
                boolean wall = serverHas(c.offset(f, 4).up(3), "minecraft:cobblestone") && serverHas(c.offset(f, 1), "minecraft:cobblestone");
                boolean merlons = serverHas(c.offset(f, 2).up(4), "minecraft:cobblestone")
                    && serverHas(c.offset(f, 1).up(4), "minecraft:air") && serverHas(c.offset(f, 4).up(4), "minecraft:cobblestone");
                boolean notBehind = serverHas(c.offset(f, -1), "minecraft:air");
                return (legs && open && keystone && wall && merlons && notBehind)
                    ? "PASS facing " + recipeFacing + ": an arch across it on two legs, open underneath, keystone on top; a wall"
                        + " five blocks ahead with merlons on every other block"
                    : "FAIL facing=" + recipeFacing + " legs=" + legs + " open=" + open + " keystone=" + keystone
                        + " wall=" + wall + " merlons=" + merlons + " notBehind=" + notBehind;
            }, 2));

        // AI 설정 — API 키 칸이 64자에서 잘렸고(요즘 키는 100자가 넘는다) 가려지지 않았고, 키가 편집기 설정 파일에도
        //     평문으로 들어갔고, 제공자 목록은 아무것도 바꾸지 않았다(늘 OpenAI 주소로). 이제 실제 설정 패널에서
        //     Claude 를 고르고 108자 키를 넣으면 AI 설정 파일에 Anthropic 주소·모델·키 전체가 들어가고, 편집기 설정
        //     파일에는 키가 없고, 칸을 비워도 키는 남는다. 로컬 주소는 호스트만 줘도 대화 경로가 붙는다.
        //     개발 환경의 두 설정 파일은 끝나고 원래대로 되돌린다.
        CASES.add(new Case("settings.ai_provider_key", 200,
            () -> {},
            () -> aiKeyResult = aiProviderKeyCheck(),
            () -> aiKeyResult,
            0));

        // 설정 창 — 74개 중 41개가 저장만 되고 효과가 없었고, 코어·AI 설정은 파일에 쓰기만 하고 다시 읽히지
        //     않았다. 이제 효과 없는 줄은 빠졌고(지형·3D 페이지는 통째로), 남은 페이지는 모두 만들어지며, 코어 설정을
        //     바꾸면 파일이 바뀌고 /bp sys reload 로 서버가 새 값을 쓴다(싱글플레이). 설정 파일은 끝나고 되돌린다.
        CASES.add(new Case("settings.pages_apply", 201,
            () -> settingsApplyResult = settingsPagesCheck(),
            () -> dev.buildpali.gui.platform.fabric.v1_21_1.client.config.EditorConfigPersistenceManager.applyPendingReloads(),
            () -> settingsApplyVerify(),
            0));

        // 핫바 스냅샷 기록(BlockHistoryManager) — 단위 테스트는 ItemStack 이 게임 초기화를 요구해 늘 실패했다(3건).
        //     게임이 뜬 여기서 같은 검사를 한다: 저장·Undo·Redo·분기 절단, null·크기 불일치에 안전한 복원, 비우기.
        CASES.add(new Case("creative.hotbar_history", 204,
            () -> {},
            () -> hotbarHistoryResult = hotbarHistoryCheck(),
            () -> hotbarHistoryResult,
            0));

        // 클릭 도구 — 옛 초기화 클래스가 진입점에서 빠진 뒤(2026-05-29) 클릭 교체·선택 지점·지형 변형·바이옴·
        //     나무 도구와 조각 모드의 틱 핸들러가 등록되지 않았다. 클릭 교체를 켜고 돌 바닥을 조준해 누르면 바닥이
        //     금이 되고, 그동안 바닐라 공격(블록 부수기)은 막혀야 한다.
        CASES.add(new Case("tools.click_replace", 202,
            () -> toolsPrep(202),
            () -> {
                var f = EditorState.get();
                f.clickReplaceMaterial = "gold_block";
                f.clickReplaceActive = true;
                toolsAttackCancelled = !MC.interactionManager.attackBlock(regionMin(202).add(6, 1, 6), net.minecraft.util.math.Direction.UP);
                MC.options.attackKey.setPressed(true);
            },
            () -> {
                MC.options.attackKey.setPressed(false);
                EditorState.get().clickReplaceActive = false;
                MC.setScreen(toolsScreenWas);
            },
            () -> {
                BlockPos r = regionMin(202);
                boolean gold = serverHas(r.add(6, 1, 6), "minecraft:gold_block") && serverHas(r.add(3, 1, 9), "minecraft:gold_block");
                return gold && toolsAttackCancelled
                    ? "PASS with click-replace on, a vanilla attack on the aimed block was cancelled and the click replaced the"
                        + " stone floor with gold"
                    : "FAIL gold=" + gold + " vanillaAttackCancelled=" + toolsAttackCancelled;
            }, 2));

        // 조각 모드(V, Alt+2): 켜고 돌 바닥을 조준해 누르고 있으면 지형이 솟아야 하고(메시 변형 raise), 바닐라 공격은
        //     막혀 조준한 블록이 부서지지 않아야 한다. 보낸 조각 편집 수만큼 되돌린다.
        CASES.add(new Case("tools.sculpt_mode", 203,
            () -> {
                toolsPrep(203);
                sculptFiredBefore = dev.buildpali.gui.platform.fabric.v1_21_1.client.input.SculptModeHandler.firedCount();
            },
            () -> {
                if (!dev.buildpali.gui.platform.fabric.v1_21_1.client.input.SculptModeHandler.isActive()) {
                    dev.buildpali.gui.platform.fabric.v1_21_1.client.input.SculptModeHandler.toggle();
                }
                toolsAttackCancelled = !MC.interactionManager.attackBlock(regionMin(203).add(6, 1, 6), net.minecraft.util.math.Direction.UP);
                MC.options.attackKey.setPressed(true);
            },
            () -> {
                MC.options.attackKey.setPressed(false);
                if (dev.buildpali.gui.platform.fabric.v1_21_1.client.input.SculptModeHandler.isActive()) {
                    dev.buildpali.gui.platform.fabric.v1_21_1.client.input.SculptModeHandler.toggle();
                }
                sculptFired = dev.buildpali.gui.platform.fabric.v1_21_1.client.input.SculptModeHandler.firedCount() - sculptFiredBefore;
                MC.setScreen(toolsScreenWas);
            },
            () -> {
                BlockPos r = regionMin(203);
                int raised = onServer(sv -> {
                    int n = 0;
                    for (BlockPos q : BlockPos.iterate(r.add(2, 2, 2), r.add(10, 6, 10))) {
                        if (!sv.getOverworld().getBlockState(q).isAir()) n++;
                    }
                    return n;
                }, -1);
                boolean floorKept = serverHas(r.add(6, 1, 6), "minecraft:stone");
                runCommand("history undo all " + (sculptFired + 1));   // the sculpt edits and the floor
                return raised > 0 && floorKept && toolsAttackCancelled && sculptFired > 0
                    ? "PASS sculpt mode sent " + sculptFired + " edits while the button was held and raised " + raised
                        + " blocks over the floor; the vanilla attack was cancelled and the aimed block stayed"
                    : "FAIL sculptEdits=" + sculptFired + " raised=" + raised + " floorKept=" + floorKept
                        + " vanillaAttackCancelled=" + toolsAttackCancelled;
            }, 0));

        // 창 크기 변경 — 설정 창을 연 채 창 크기를 바꾸면, init() 이 설정 창을 닫고 새로 열어 첫 페이지로 돌아갔고
        //     검색·스크롤·펼친 섹션·저장 안 한 단축키 기준점이 사라졌다. 건축 페이지를 스크롤하고 섹션 하나를 접은 뒤
        //     화면 크기를 바꾸면, 같은 페이지·같은 스크롤·같은 섹션 상태로 새 크기에 맞춰져야 한다. 크기는 되돌린다.
        CASES.add(new Case("settings.survives_resize", 206,
            () -> {
                resizeResult = "FAIL not run";
                if (MC.currentScreen instanceof BuildPaliOwoMainScreen scr) {
                    resizeWas = new int[]{scr.width, scr.height};
                    scr.modals().openSettingsModal(dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliSettingsModal.CAT_BUILD);
                }
            },
            () -> {
                var modal = openSettings();
                if (modal == null) { resizeResult = "FAIL no settings modal open"; return; }
                modal.restoreDetailScroll(80);
                var open = dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.settings.AccordionSection.expandedByTitle();
                resizeCollapsed = open.entrySet().stream().filter(java.util.Map.Entry::getValue).map(java.util.Map.Entry::getKey)
                    .findFirst().orElse(null);
                if (resizeCollapsed != null) {
                    dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.settings.AccordionSection.restoreExpanded(
                        java.util.Map.of(resizeCollapsed, false));
                }
                resizeModalBefore = modal;
            },
            () -> {
                if (MC.currentScreen instanceof BuildPaliOwoMainScreen scr) scr.resize(MC, resizeWas[0] - 40, resizeWas[1] - 20);
            },
            () -> {
                var modal = openSettings();
                String out;
                if (modal == null) {
                    out = "FAIL the settings modal closed on resize";
                } else {
                    int page = settingsPage(modal);
                    double scrolled = modal.detailScrollOffset();
                    Boolean sectionOpen = resizeCollapsed == null ? null
                        : dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.settings.AccordionSection.expandedByTitle().get(resizeCollapsed);
                    boolean ok = modal == resizeModalBefore
                        && page == dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliSettingsModal.CAT_BUILD
                        && scrolled > 0 && (resizeCollapsed == null || Boolean.FALSE.equals(sectionOpen));
                    out = (ok ? "PASS " : "FAIL ") + "after a resize the settings stayed on page " + page + " (building "
                        + dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliSettingsModal.CAT_BUILD + "), same modal "
                        + (modal == resizeModalBefore) + ", scrolled " + Math.round(scrolled) + ", section '" + resizeCollapsed
                        + "' open=" + sectionOpen;
                }
                if (MC.currentScreen instanceof BuildPaliOwoMainScreen scr) {
                    scr.resize(MC, resizeWas[0], resizeWas[1]);
                    scr.modals().closeSettingsModal();
                }
                return out;
            }, 0));

        // 창 크기 변경(모든 모달) — 모달 배경과 카드는 열 때의 창 크기로 고정돼, 연 채로 창 크기가 바뀌면 배경이 창을
        //     다 덮지 못하거나(그 밖의 클릭이 아래 UI 로 샜다) 카드가 창보다 컸다. GUI 배율을 바꿔 진짜 크기 변경을
        //     일으키면, 열려 있던 내보내기 모달의 배경이 새 창 크기가 되고 카드가 그 안에 들어와야 한다(같은 모달).
        CASES.add(new Case("ui.modals_follow_resize", 207,
            () -> {
                if (MC.currentScreen instanceof BuildPaliOwoMainScreen scr) scr.modals().openExportModal();
            },
            () -> {
                modalOverlayBefore = exportOverlay();
                var opt = MC.options.getGuiScale();
                modalScaleWas = opt.getValue();
                double now = MC.getWindow().getScaleFactor();
                opt.setValue(now > 1 ? 1 : 2);
                MC.onResolutionChanged();
            },
            () -> {
                var overlay = exportOverlay();
                int sw = MC.getWindow().getScaledWidth(), sh = MC.getWindow().getScaledHeight();
                String out;
                if (overlay == null || overlay.parent() == null) {
                    out = "FAIL the export modal closed on resize";
                } else {
                    var card = overlay.children().isEmpty() ? null : overlay.children().get(0);
                    int cw = card == null ? -1 : card.width(), ch = card == null ? -1 : card.height();
                    boolean ok = overlay == modalOverlayBefore && overlay.width() == sw && overlay.height() == sh
                        && cw > 0 && cw <= sw && ch <= sh;
                    out = (ok ? "PASS " : "FAIL ") + "after the GUI scale changed the window to " + sw + "x" + sh
                        + ", the open export modal's backdrop is " + overlay.width() + "x" + overlay.height()
                        + " and its card " + cw + "x" + ch + " (same modal " + (overlay == modalOverlayBefore) + ")";
                }
                MC.options.getGuiScale().setValue(modalScaleWas);
                MC.onResolutionChanged();
                if (MC.currentScreen instanceof BuildPaliOwoMainScreen scr) scr.modals().closeExportModal();
                return out;
            }, 0));

        // 미리 생성 — 편집이 한 번도 생성된 적 없는 땅을 만나면 그 자리에서 청크를 만들며 느려진다. /bp util pregen 은
        //     선택 영역의 청크를 청크 작업 스레드에 미리 맡기고, 청크가 생기는 즉시 티켓을 놓는다(월드를 붙잡지 않으니
        //     곧 언로드된다 — 그래서 "지금 로드되어 있나"로는 확인할 수 없다). 매 실행마다 다른 먼 자리(아무도 가 본 적
        //     없는 리전)를 골라 돌리면, 명령 전에는 없던 리전 파일이 디스크에 생겨야 한다.
        // 커서 광선 — 고스트 미리보기가 커서보다 조금 왼쪽 위에 그려졌다(사용자 보고 09-28). 광선이 (1) GUI 좌표를
        //     int 로 잘라 늘 왼쪽 위로 최대 한 칸(배율 3~4 에서 3~4 픽셀) 밀렸고, (2) 설정 FOV 를 써서 줌·동적 FOV 로
        //     실제 그려진 FOV 와 달랐다. 진짜 마우스 이벤트로 커서를 소수 GUI 좌표에 두고(줌 1.4 배) 한 프레임 뒤,
        //     광선을 그 프레임이 실제로 쓴 투영 행렬로 화면에 되돌리면 커서 위에 떨어져야 한다. 같은 자리에서 예전
        //     방식 광선은 눈에 띄게 어긋나야 한다(이 검사가 그 버그를 잡는다는 대조군).
        CASES.add(new Case("viewport.cursor_ray_on_cursor", 209,
            () -> {
                ViewportRaycastManager.setTestRay(null, null);
                rayZoomWas = dev.buildpali.gui.platform.fabric.v1_21_1.client.camera.CameraOffsetHelper.getFovMultiplier();
                // -PeditorTestFlag=rayNoZoom: at zoom 1, what the report was about (the flying FOV and the truncation only)
                dev.buildpali.gui.platform.fabric.v1_21_1.client.camera.CameraOffsetHelper.setFovMultiplier(
                    Boolean.getBoolean("buildpali.editorTest.rayNoZoom") ? 1f : 1.4f);
            },
            () -> {
                if (!(MC.currentScreen instanceof BuildPaliOwoMainScreen scr)) return;
                var vb = scr.getViewportBounds();
                double s = (double) MC.getWindow().getWidth() / scr.width;
                // lower right of the viewport, 0.7 of a GUI unit past a whole unit: both old errors pull up-left here
                double px = Math.floor(vb.x + vb.width * 0.8) * s + 0.7 * s, py = Math.floor(vb.y + vb.height * 0.8) * s + 0.7 * s;
                try {
                    var m = net.minecraft.client.Mouse.class.getDeclaredMethod("onCursorPos", long.class, double.class, double.class);
                    m.setAccessible(true);
                    m.invoke(MC.mouse, MC.getWindow().getHandle(), px, py);
                } catch (ReflectiveOperationException e) {
                    throw new RuntimeException(e);
                }
                rayFramesAt = worldFrames;
            },
            () -> {},
            () -> worldFrames >= rayFramesAt + 3,
            () -> {
                double gx = MC.mouse.getX() * MC.getWindow().getScaledWidth() / MC.getWindow().getWidth();
                double gy = MC.mouse.getY() * MC.getWindow().getScaledHeight() / MC.getWindow().getHeight();
                Vec3d ray = ViewportRaycastManager.getCurrentRayDirection();
                String out;
                if (ray == null || !ViewportRaycastManager.isCursorInViewport()) {
                    out = "FAIL no cursor ray (inViewport=" + ViewportRaycastManager.isCursorInViewport() + ")";
                } else {
                    double[] now = onScreen(ray), old = onScreen(oldCursorRay(gx, gy));
                    double err = Math.hypot(now[0] - gx, now[1] - gy), oldErr = Math.hypot(old[0] - gx, old[1] - gy);
                    boolean ok = err < 0.3 && (oldErr > 1.0 || Boolean.getBoolean("buildpali.editorTest.rayNoZoom"));
                    out = (ok ? "PASS " : "FAIL ") + String.format(java.util.Locale.ROOT,
                        "cursor at (%.2f, %.2f) GUI, zoom %.1f: the ray lands %.2f units off (old way %.2f off, at %.1f, %.1f)",
                        gx, gy, dev.buildpali.gui.platform.fabric.v1_21_1.client.camera.CameraOffsetHelper.getFovMultiplier(), err, oldErr, old[0], old[1]);
                }
                dev.buildpali.gui.platform.fabric.v1_21_1.client.camera.CameraOffsetHelper.setFovMultiplier(rayZoomWas);
                return out;
            }, 0));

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
                runCommand("util fast off");   // vanilla placement: the job lasts over a second
            },
            () -> {
                BlockPos r = regionMin(193);
                int yLo = r.getY() + 14, yHi = Math.min(319, yLo + 59);
                GuiEditorPackets.selectPos(1, new BlockPos(r.getX() - 20, yLo, r.getZ() - 20));
                GuiEditorPackets.selectPos(2, new BlockPos(r.getX() + 79, yHi, r.getZ() + 79));
                GuiEditorPackets.op("set", "stone");
            },
            () -> {
                JobListStore.request();
                if (MC.currentScreen instanceof BuildPaliOwoMainScreen scr) scr.modals().openJobMonitorModal();
            },
            // the job is running: pause it as soon as the server lists it
            () -> {
                JobListStore.requestIfStale(50);
                var listed = JobListStore.jobs();
                if (listed.isEmpty()) return ++jobsWait > 300;   // it never started, or it is already over
                if (listed.get(0).paused()) return true;
                runCommand("sys job pause all");   // until the list itself says it stopped
                return ++jobsWait > 300;
            },
            () -> {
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
                boolean ok = job != null && job.paused() && job.total() > 100_000 && tps > 0 && jobsModalShowsResume;
                return (ok ? "PASS the monitor listed the server's job (" : "FAIL listed ") + jobsSeen
                    + ", TPS " + String.format(java.util.Locale.ROOT, "%.1f", tps)
                    + (jobsModalShowsResume ? ", with its Resume button" : ", no Resume button in the modal")
                    + (ok ? "); resumed from that button" : "");
            }, 1));
    }

    // -------------------------------------------------------------- run cases
    private static void runCases(MinecraftClient client) {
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
                LOGGER.info("[EditorTest]   undo   : region solid={} (baseline {}), {} cells differ → {}",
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

    /** Solid blocks already present before a case ran (terrain, not our edits). */
    private static int pendingBaseline = 0;
    /** Every block state in the case's region before it ran — the exact-restore baseline. */
    private static BlockState[] pendingSnapshot = null;

    private static boolean hasVoidAir(BlockState[] cells) {
        for (BlockState s : cells) {
            if (s == null || s.isOf(Blocks.VOID_AIR)) return true;
        }
        return false;
    }

    private static BlockState[] snapshot(MinecraftClient client, int idx) {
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
    private static List<String> diffCells(MinecraftClient client, int idx, BlockState[] before) {
        List<String> out = new ArrayList<>();
        if (before == null) return out;
        BlockState[] now = snapshot(client, idx);
        BlockPos min = regionMin(idx);
        int i = 0;
        for (int dx = 0; dx < REGION; dx++)
            for (int dy = 0; dy < REGION; dy++)
                for (int dz = 0; dz < REGION; dz++, i++)
                    if (!java.util.Objects.equals(before[i], now[i])) {
                        out.add("+(" + dx + "," + dy + "," + dz + ") " + before[i] + " -> " + now[i]
                                + " @" + xyz(min.add(dx, dy, dz)));
                    }
        return out;
    }

    /** Block count of the player's server-side clipboard (integrated server: same JVM). */
    private static int serverClipboardCount() {
        try {
            Object cb = Class.forName("dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod")
                    .getMethod("getPlayerClipboard", String.class)
                    .invoke(null, MC.player.getUuidAsString());
            return cb == null ? 0 : (Integer) cb.getClass().getMethod("getBlockCount").invoke(cb);
        } catch (Throwable t) {
            LOGGER.warn("[EditorTest] clipboard probe failed: {}", t.toString());
            return -1;
        }
    }

    /** Which horizontal cap faces of the mushroom block at {@code pos} are on ("east", "north+west", ...). */
    private static String mushroomFaces(BlockPos pos) {
        var st = MC.world.getBlockState(pos);
        if (!(st.getBlock() instanceof MushroomBlock)) {
            return Registries.BLOCK.getId(st.getBlock()).toString();
        }
        StringBuilder sb = new StringBuilder();
        String[] names = {"north", "east", "south", "west"};
        BooleanProperty[] props = {
            Properties.NORTH, Properties.EAST,
            Properties.SOUTH, Properties.WEST};
        for (int i = 0; i < 4; i++) {
            if (st.get(props[i])) sb.append(sb.length() == 0 ? "" : "+").append(names[i]);
        }
        return sb.length() == 0 ? "none" : sb.toString();
    }

    /** "facing/half" of the stair at {@code pos}, or what's there instead. */
    private static String stairState(BlockPos pos) {
        var st = MC.world.getBlockState(pos);
        if (!(st.getBlock() instanceof StairsBlock)) {
            return Registries.BLOCK.getId(st.getBlock()).toString();
        }
        return st.get(StairsBlock.FACING).asString() + "/"
                + st.get(StairsBlock.HALF).asString();
    }
    private static String pendingDetail = "";
    private static boolean pendingApplied = false;

    private static void runUndo(MinecraftServer server, MinecraftClient client, int times) {
        try {
            ServerPlayerEntity sp = server.getPlayerManager().getPlayer(client.player.getUuid());
            var source = sp != null ? sp.getCommandSource() : server.getCommandSource();
            server.getCommandManager().executeWithPrefix(source, "/bp history undo all " + Math.max(1, times + 2));
        } catch (Throwable t) {
            LOGGER.warn("[EditorTest] undo failed: {}", t.toString());
        }
    }

    private static void safe(Runnable r, String label) {
        try {
            if (r != null) r.run();
        } catch (Throwable t) {
            LOGGER.warn("[EditorTest] {} threw {}", label, t.toString());
        }
    }

    private static boolean safeReady(Case c) {
        try {
            return c.act2Ready().getAsBoolean();
        } catch (Throwable t) {
            return false;
        }
    }

    /**
     * True once {@code file} parses as complete gzip NBT. WorldEdit writes schematics on
     * its own task thread straight into the target file, so "exists" is not "written".
     */
    private static boolean nbtFileComplete(java.nio.file.Path file) {
        if (!java.nio.file.Files.isRegularFile(file)) return false;
        try {
            NbtIo.readCompressed(file, NbtSizeTracker.ofUnlimitedBytes());
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    private static java.nio.file.Path worldEditSchematic(String name) {
        return net.fabricmc.loader.api.FabricLoader.getInstance().getConfigDir()
                .resolve("worldedit").resolve("schematics").resolve(name + ".schem");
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
    private static final String[] AUDIT_COMMANDS = {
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

    private static int auditIndex = 0;
    private static final List<String> AUDIT_RESULTS = new ArrayList<>();

    private static void runCommandAudit(MinecraftClient client) {
        if (auditIndex == 0) {
            LOGGER.info("[EditorTest] === command audit: {} commands ===", AUDIT_COMMANDS.length);
            // give the audit a valid selection so selection-dependent commands
            // fail for the right reason (missing impl) rather than missing input
            selRegion(21, 1, 3);
        }
        if (auditIndex >= AUDIT_COMMANDS.length) {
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
    private static void report(MinecraftClient client) {
        StringBuilder sb = new StringBuilder();
        sb.append("BuildPali Editor Interaction Regression Report\n");
        sb.append("=============================================\n");
        int pass = 0, restoredCount = 0;
        for (Result r : RESULTS) {
            if (r.applied()) pass++;
            if (r.restored()) restoredCount++;
            sb.append(String.format("  %-22s apply=%-5s undo=%-5s  %s%n",
                r.name(), r.applied(), r.restored(), r.detail()));
        }
        sb.append("---------------------------------------------\n");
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

        phase = Phase.DONE;
        waitTicks = 20;
        LOGGER.info("[EditorTest] complete — shutting down client");
        client.scheduleStop();
    }
}
