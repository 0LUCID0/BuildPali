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

    static final Logger LOGGER = LoggerFactory.getLogger("buildpali-editor-test");

    private EditorInteractionTestHarness() {}

    // ------------------------------------------------------------------ state
    enum Phase { WAIT_WORLD, SETTLE, READY, OPEN_EDITOR, RUN, AUDIT, REPORT, BENCH, DONE }

    static Phase phase = Phase.WAIT_WORLD;
    static int timer = 0;
    /** The case grid sits in one of LANES lanes around the world spawn, each LANE_DEPTH deep (the grid needs ~630). */
    static final int LANES = 8;
    static final int LANE_DEPTH = 768;

    /** Ticks waited in READY for the world's own light to settle, and the most worth waiting (~30 s). */
    static int readyTicks = 0;
    static final int READY_TIMEOUT_TICKS = 600;
    static int waitTicks = 0;
    static int rulesPressed = 0;
    static String jobsSeen = "";
    static int jobsWait;
    static boolean jobsModalShowsResume = false;
    static long nbtVersionAtAsk = 0;
    static String nbtStandId = "";
    static boolean nbtSawDiamonds = false;
    static boolean clipModalListed = false;
    static int clipGhostAfterSelect = -1;
    static long rulesVersionAtAct = 0;
    /** world.block_rules: each World-panel lever's label key and the side it is flipped to. */
    static final String[][] RULE_LEVERS = {
        {"gui.panel.world.rule.drops", "false"}, {"gui.panel.world.rule.gravity", "false"},
        {"gui.panel.world.rule.trample", "false"}, {"gui.panel.world.rule.invulnerable", "true"}};
    /** Why the run stopped early, if it did (shown in the report). */
    static String harnessError = null;
    static boolean clentArmed = false;
    static double noclipMoved = -1;
    static String weBiomeHere = "?";
    static int fluidWaterMid = -1;
    static boolean fluidLoggedMid = false;
    static String styleBefore = "", styleExported = "", styleImportError = "";
    /** sel.trim_to_blocks: the client selection after the first trim. */
    static double[] trimFirst;
    /** gen.vanilla_structure: snow blocks around the chunk before and after the igloo. */
    static final int[] iglooSnow = new int[2];
    /** Snow layers at {@code pos} on the server (0: not snow). */
    static int snowLayers(BlockPos pos) {
        return onServer(server -> {
            var st = server.getOverworld().getBlockState(pos);
            return st.isOf(Blocks.SNOW) ? st.get(SnowBlock.LAYERS) : 0;
        }, 0);
    }

    /** brush.gravity_clipboard_fall: the stepper's tick. */
    static int gravityStep = 0;

    /** BuildPali's blueprint library in the run's config folder. */
    static java.nio.file.Path schemDir() {
        return net.fabricmc.loader.api.FabricLoader.getInstance().getConfigDir().resolve("buildpali").resolve("schematics");
    }

    /** fawe.target_stencil_pull: the stepper's tick; gold the stencil laid {white side, black side}. */
    static int faweStep = 0;
    static int[] faweStencil = new int[2];
    /** tool.modelling_surfaces: the Catmull-Rom control net. */
    static java.util.List<BlockPos> modellingNet = java.util.List.of();
    /** fawe.blob_surface_command: the blob's size. */
    static int faweBlob = 0;
    /** gen.ores_in_stone: the box under region 148, and ore/dirt counts before, after, after undo. */
    static BlockPos[] oresBox = null;
    static final int[] oresCounts = new int[5];
    static int oresStep = 0;
    /** gen.ores_in_stone: stone, dirt and ore cells in its box before the case (natural terrain in a new world). */
    static final int[] oresBase = new int[3];

    static int countOres(BlockPos[] box) {
        return onServer(server -> {
            var world = server.getOverworld();
            int n = 0;
            for (BlockPos p : BlockPos.iterate(box[0], box[1])) {
                if (Registries.BLOCK.getId(world.getBlockState(p).getBlock()).getPath().endsWith("_ore")) n++;
            }
            return n;
        }, -1);
    }

    static int countIn(BlockPos[] box, String id) {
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
    static boolean faweLay = false, faweRecursive = false;
    /** util.timeout_stops_generate: gold after the timed-out generate. */
    static int timeoutGoldBefore = -1;
    /** gen.heightmap_image_and_brush: the generated column heights, west to east. */
    static String heightmapColumns = "";

    /** A 4x1 PNG, 25/50/75/100% grey from west to east, as buildpali/heightmaps/bp_test_grad.png. */
    static void writeGradientPng() {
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
    static int extraStep = 0;

    /** help.covers_every_command: the pages read (by address), the ones still to read, and the page that first linked each. */
    static final java.util.Map<String, HelpPage> helpPages = new java.util.LinkedHashMap<>();
    static final java.util.ArrayDeque<String> helpQueue = new java.util.ArrayDeque<>();
    static final java.util.Map<String, String> helpFrom = new java.util.HashMap<>();

    /** history.undo_big_chunk_edit: the column's corner, its states before, and what the set and the undo left. */
    static BlockPos bigCol = BlockPos.ORIGIN;
    static final java.util.Map<BlockPos, BlockState> bigBefore = new java.util.HashMap<>();
    static int bigStone = -1;
    static int bigDiff = -1;

    /** Cells of the 16×40×16 column at {@link #bigCol} that are stone, and that differ from {@link #bigBefore}. */
    static int[] bigColumnState() {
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
    static final List<String> pageCmds = new ArrayList<>();
    static final java.util.Map<String, List<String>> pageOut = new java.util.LinkedHashMap<>();
    static final java.util.Map<String, List<ChatLink>> pageLinks = new java.util.LinkedHashMap<>();
    static int pageIdx = 0;
    static int pageMark = 0;
    static int pageSeen = 0;
    static int pageWait = 0;

    /**
     * One step of reading pages: runs the next of {@link #pageCmds}, and once its lines have stopped coming (or after
     * 12 polls) keeps them in {@link #pageOut} and their links in {@link #pageLinks}. True when every one is in.
     */
    static boolean capturePages() {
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
    static String lightBefore = "?/?";
    static String lightSet = "?";
    static String lightUndone = "?";
    static String lightRemoved = "?";
    static String lightRestored = "?";

    /** pattern.biome_pattern_hotbar_mask: a block not in the hotbar, and the biomes at each stage. */
    static String patBiomeOther = "sponge";
    static String patBiomeBefore = "?/?";
    static String patBiomeAfter = "?";
    static String patBiomeUndone = "?";

    /** util.perf_side_effects: the stepper, ticks waited in a stage, and the two light readings. */
    static int perfStep = 0;
    static int perfWait = 0;
    static int perfLightOff = -1;
    static int perfLightDelayed = -1;

    /** brush.scroll_size: the stepper, and the hotbar slot after the two wheel-ups. */
    static int scrollStep = 0;
    static int scrollSlotAfter = -1;

    /** schem.code_install: the stepper, and whether the code went out. */
    static int installStep = 0;
    static boolean installSent = false;
    /** The last click-to-copy value a chat line carried. */
    static String copiedCode = "";

    /** brush.item_hoe_tills: ticks since the click. */
    static int itemStep = 0;

    /** brush.secondary_left_click: ticks since the left click. */
    static int leftStep = 0;

    /** clip.lazycopy_reads_at_paste: the stepper. */
    static int lazyStep = 0;

    /** clipboard.copy_paste: ticks since the copy (0 = not yet copied). */
    static int copyStep = 0;

    /** schem.loadall_random_paste: the stepper's tick. */
    static int poolStep = 0;

    /** util.confirm_over_limit: the stepper, and whether the set was held before the confirm. */
    static int confirmStep = 0;
    static boolean confirmHeld = false;

    /** The two-click brushes' stepper: ticks since their dabs began. */
    static int dabStep = 0;

    /**
     * One GUI brush dab at each of {@code at}, every other tick (the server drops dabs closer
     * than 40 ms apart); true a few ticks after the last.
     */
    static boolean dabs(BlockPos... at) {
        int step = dabStep++;
        if (step % 2 == 0 && step / 2 < at.length) GuiEditorPackets.applyBrush(at[step / 2], "");
        return step >= at.length * 2 + 4;
    }

    /** gen.image_in_blocks: a 2×2 picture — red, blue / white, see-through. */
    static void writeColourPng() {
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
    static boolean regionDeformOk = false;
    /** sel.toggleeditwand_report: stepper step, pos2 after the wand-off click, reports before. */
    static int wandStep = -1;
    static BlockPos wandPos2Off = null;
    static int reportsBefore = 0;

    static java.nio.file.Path reportDir() {
        return net.fabricmc.loader.api.FabricLoader.getInstance().getGameDir().resolve("buildpali").resolve("reports");
    }

    static int reportCount() {
        try (var files = java.nio.file.Files.list(reportDir())) {
            return (int) files.count();
        } catch (Exception e) {
            return 0;
        }
    }

    static String newestReport() {
        try (var files = java.nio.file.Files.list(reportDir())) {
            var newest = files.max(java.util.Comparator.comparing(p -> p.getFileName().toString()));
            return newest.isPresent() ? java.nio.file.Files.readString(newest.get()) : "";
        } catch (Exception e) {
            return "";
        }
    }

    /** history.snapshot_keeps_state: the snapshot has been taken. */
    static boolean snapProbeTaken = false;
    /** history.snap_select_restore: the stepper's step, and whether the first restore brought the stone back. */
    static int snapStep = -1;
    static boolean snapStoneBack = false;
    /** tool.range_tracemask: the step the per-tick stepper is on (-1: waiting for the setup). */
    static int traceStep = -1;
    /** tool.stacker: ticks since the first click (-1: not yet clicked). */
    static int stackerClickTick = -1;
    /** edit.update_shapes: a middle fence's sides before the update. */
    static String fenceConnectedBefore = "?";

    /** A fence's west/east/north connections on the server, e.g. "WE-", "-E-"; "?" if not a fence. */
    static String fenceSides(BlockPos pos) {
        return onServer(server -> {
            var st = server.getOverworld().getBlockState(pos);
            if (!st.contains(Properties.EAST)) return "?";
            return (st.get(Properties.WEST) ? "W" : "-")
                + (st.get(Properties.EAST) ? "E" : "-")
                + (st.get(Properties.NORTH) ? "N" : "-");
        }, "?");
    }

    /** Snow blocks (server side) in the 3×3 chunks around {@code pos}'s chunk, full height. */
    static int snowAroundChunk(BlockPos pos) {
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
    static int styleMagentaBefore = -1, styleMagentaSet = -1, styleMagentaReset = -1, styleMagentaImported = -1;
    static int styleStep = 0, styleBright = -1;
    static boolean styleLightButton = false, stylePresetLight = false;
    static String styleSaved = "";
    static int rebuildStarted = -1, rebuildMidClient = -1, rebuildMidServer = -1;
    static boolean rebuildTopHidden = false;
    static boolean rulesInvulnBefore = true;
    static int rulesDrops = -1;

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
    static final List<String> CHAT = java.util.Collections.synchronizedList(new ArrayList<>());
    /** Action-bar messages the client got, oldest first. */
    static final List<String> OVERLAY = java.util.Collections.synchronizedList(new ArrayList<>());
    /** A clickable or hoverable part of a game message: what it says, "run_command:/bp help sel", and its hover text. */
    record ChatLink(String text, String click, String hover) {}
    /** Each game message's links, at the same index as {@link #CHAT} (added under its lock). */
    static final List<List<ChatLink>> CHAT_LINKS = java.util.Collections.synchronizedList(new ArrayList<>());

    /** The parts of a message that do something on click or hover. */
    static List<ChatLink> linksOf(Text message) {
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
    static boolean isOptionWord(int index, String word) {
        try {
            return (Boolean) Class.forName("dev.buildpali.core.platform.fabric.v1_21_1.command.categories.HelpCommands")
                .getMethod("isOptionWord", int.class, String.class).invoke(null, index, word);
        } catch (ReflectiveOperationException e) {
            return index >= 2 && (word.startsWith("-") || java.util.Set.of("on", "off", "all", "confirm", "reset", "unlimited").contains(word));
        }
    }

    /** One of core's help reports (flowProblems, flowCoverage) for {@code source}; on the server thread. */
    @SuppressWarnings("unchecked")
    static List<String> helpReport(ServerCommandSource source, String method) {
        try {
            return (List<String>) Class.forName("dev.buildpali.core.platform.fabric.v1_21_1.command.categories.HelpCommands")
                .getMethod(method, ServerCommandSource.class).invoke(null, source);
        } catch (ReflectiveOperationException e) {
            return List.of("? " + method + ": " + e);
        }
    }

    /** One help page as the player would get it: its lines and links. */
    record HelpPage(List<String> lines, List<ChatLink> links) {}

    /** /bp help {@code address}, run for the player on the server with its answer kept here instead of sent. */
    static HelpPage renderHelp(MinecraftServer server, String address) {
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
    static int chatMark = 0;

    /** Whether a game message after the first {@code mark} contains {@code text}. */
    static boolean chatSince(int mark, String text) {
        return chatIndex(mark, text) >= 0;
    }

    /** The first game message after the first {@code mark} that contains {@code text}; -1 for none. */
    static int chatIndex(int mark, String text) {
        synchronized (CHAT) {
            for (int i = mark; i < CHAT.size(); i++) {
                if (CHAT.get(i).contains(text)) return i;
            }
        }
        return -1;
    }

    /** light.fast_matches_vanilla: its step, and each region's light before, built and undone. */
    static int lightStep = 0, lightWait = 0, lightQuiet = 0;
    static int lightBuiltDiff = -1, lightBuiltChanged = -1, lightUndoneDiffA = -1, lightUndoneDiffB = -1;
    static int[] lightBeforeA = new int[0], lightBeforeB = new int[0];
    /** The light field: the region and 3 blocks around it, 3 below and 2 above. */
    static final int LIGHT_FIELD = (REGION + 6) * (REGION + 5) * (REGION + 6);

    /** A stone slab over the region, a stone cube in it and a glowstone: shade, and a light source. */
    static void lightShapes(BlockPos r) {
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
    static int[] lightField(BlockPos r) {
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
    static String lightDiffWhere(int[] now, int[] before, BlockPos c, int max) {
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

    static int diffCount(int[] a, int[] b) {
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
    static boolean lightSettled() {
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
    static boolean lightTasksQueued(net.minecraft.world.chunk.light.LightingProvider light) {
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
    static int deferredLightCells(ServerWorld w) {
        try {
            return (int) Class.forName("dev.buildpali.core.platform.fabric.v1_21_1.util.DeferredLighting")
                .getMethod("pending", ServerWorld.class).invoke(null, w);
        } catch (ReflectiveOperationException e) {
            return 0;
        }
    }

    /** edit.section_fill / edit.section_fill_undo: their step, and what each step saw. */
    static int fillStep = 0, fillWait = 0;
    static int fillBeforeDiff = -1, fillLightDiff = -1, fillLightChanged = -1, fillWholeA = -1, fillWholeB = -1;
    static int fillClientDiff = -1, fillUndoDiffA = -1, fillUndoDiffB = -1, fillUndoWholeA = -1, fillUndoClientDiff = -1;
    /** Where the undone sites' light differs from before, when it does (a few cells of it). */
    static String fillUndoWhere = "";
    /** Both fills were still standing when edit.section_fill_undo began. */
    static boolean fillUndoStood = false;
    static int[] fillMapsBefore = {-1, -1}, fillMapsA = {-1, -1}, fillMapsB = {-1, -1}, fillMapsUndone = {-1, -1};
    static int[] fillBeforeA = new int[0], fillBeforeB = new int[0];
    /** A side of the section-aligned fill box: 2 sections. */
    static final int FILL = 32;

    /**
     * Corner of fill box {@code which} (0: fast, 1: vanilla): section-aligned, east of the case grid and above it (open
     * air around both alike), 48 blocks apart.
     */
    static BlockPos fillBox(int which) {
        int x = (anchor.getX() + PER_ROW * SPACING + 32 + 15) & ~15;
        int y = (anchor.getY() + 20 + 15) & ~15;
        int z = (regionMin(190).getZ() + 15) & ~15;
        return new BlockPos(x, y, z + which * 48);
    }

    static void selectFillBox(BlockPos c) {
        runCommand("sel pos1 " + xyz(c).replace(',', ' '));
        runCommand("sel pos2 " + xyz(c.add(FILL - 1, FILL - 1, FILL - 1)).replace(',', ' '));
    }

    static void setOneBlock(BlockPos p, String id) {
        runCommand("sel pos1 " + xyz(p).replace(',', ' '));
        runCommand("sel pos2 " + xyz(p).replace(',', ' '));
        runCommand("edit set " + id);
    }

    /** Sky light × 16 + block light for the fill box and 3 blocks around it. */
    static int[] fillLight(BlockPos c) {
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
    static int[] fillMaps(BlockPos c) {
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
    static int fillWholeSections(BlockPos c, Block only) {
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
    static int fillClientDiff(BlockPos c) {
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
    static boolean isServerBlock(BlockPos p, String id) {
        return onServer(sv -> net.minecraft.registry.Registries.BLOCK.getId(sv.getOverworld().getBlockState(p).getBlock()).toString(), "")
            .equals(id);
    }

    /** BuildPali's running and waiting jobs, server-wide. */
    static int bpJobs() {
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
    static int orderMark = 0, orderBarMark = 0, orderStep = 0, orderWait = 0;
    static long orderT0;
    static String orderTyped = "", orderRun = "", orderTrail = "";
    static boolean orderTypedOk, orderRunOk, orderTrailOk;

    /** A wand click setting pos1 ({@code first}) or pos2, the way the wand does it. On the server thread. */
    static void wandClick(MinecraftServer sv, BlockPos p, boolean first) throws ReflectiveOperationException {
        ServerPlayerEntity sp = sv.getPlayerManager().getPlayer(MC.player.getUuid());
        Class.forName("dev.buildpali.core.platform.fabric.v1_21_1.event.WandEventHandler")
            .getMethod("setPosition", ServerPlayerEntity.class, BlockPos.class, boolean.class).invoke(null, sp, p, first);
    }

    /** A position as "Pos1 set" writes it. */
    static String spaced(BlockPos p) {
        return p.getX() + ", " + p.getY() + ", " + p.getZ();
    }

    // ---------------------------------------------------------------- main loop
    static void tick(MinecraftClient client) {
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
    record Case(String name, int region, Runnable prep, Runnable act, Runnable act2,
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
    static final int ACT2_GATE_TIMEOUT = 400;
    static int gateTicks = 0;
    /** Polls of the undo check (2 ticks apart) before a region counts as not restored: ~5 s. */
    static final int RESTORE_TIMEOUT_TICKS = 50;
    static int restoreWaitTicks = 0;

    record Result(String name, boolean applied, boolean restored, String detail) {}

    /** The way the player looked when gen.recipe_arch_wall built (arches and walls follow it). */
    static String recipeFacing = "north";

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

    /** 영역 내 특정 블록 id 를 가진 블록 수. */
    static int countOf(MinecraftClient client, int idx, String blockId) {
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
    static boolean simulateHandleDrag(boolean faceHandle, Vec3d handle,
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
    static String whatIsUnder(double x, double y) {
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
    static BlockPos farStand(int region) {
        return regionMin(region).add(6, 12, -8);
    }

    static BlockPos farTarget(int region) {
        return regionMin(region).add(6, 8, 6);
    }

    /** Teleports to {@link #farStand} looking straight at the centre of {@link #farTarget}. */
    static void standFarLookingAt(int region) {
        BlockPos stand = farStand(region), target = farTarget(region);
        double ex = stand.getX() + 0.5, ey = stand.getY() + 1.62, ez = stand.getZ() + 0.5;   // eye
        double dx = target.getX() + 0.5 - ex, dy = target.getY() + 0.5 - ey, dz = target.getZ() + 0.5 - ez;
        float yaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
        float pitch = (float) -Math.toDegrees(Math.atan2(dy, Math.sqrt(dx * dx + dz * dz)));
        farAim = new float[]{yaw, pitch};
        teleportLooking(stand, yaw, pitch);
    }

    /** The aim of the last {@link #standFarLookingAt}. */
    static float[] farAim = {0f, 0f};

    /**
     * Turns the client player to that aim, as a player looking at the block would: the item-use
     * packet sends the client's own rotation, which the editor camera may have left elsewhere.
     */
    static void faceFarAim() {
        MC.player.setYaw(farAim[0]);
        MC.player.setPitch(farAim[1]);
    }

    /** The teleport has landed (the far clicks trace from where the server thinks we stand). */
    static boolean standingFar(int region) {
        BlockPos stand = farStand(region);
        return MC.player != null && MC.player.getBlockPos().getSquaredDistance(stand) <= 2;
    }

    /** edit.paste_waits_for_set's big box: 40^3, 30 blocks above region 79 (clear of every region). */
    static BlockPos bigBoxMin() {
        return regionMin(79).add(-14, 30, -14);
    }

    // ------------------------------------------------ item tools (/bp tool)
    /** Puts a stick in the main hand and binds {@code /bp tool <tool>} to it (FIFO, as the player). */
    static void holdStickWithTool(String tool) {
        runRaw("item replace entity @s weapon.mainhand with minecraft:stick");
        runCommand("tool " + tool);
    }

    /** Unbinds the stick and empties the hand again. */
    static void dropToolStick() {
        runCommand("tool none");
        runRaw("item replace entity @s weapon.mainhand with minecraft:air");
    }

    /** A real left click on {@code pos}, as the client sends it (creative: START_DESTROY_BLOCK). */
    static void leftClickBlock(BlockPos pos) {
        MC.interactionManager.attackBlock(pos, Direction.UP);
    }

    /** A real right click on {@code pos}'s top face. */
    static void rightClickBlock(BlockPos pos) {
        MC.interactionManager.interactBlock(MC.player, Hand.MAIN_HAND,
                new BlockHitResult(Vec3d.ofCenter(pos).add(0, 0.5, 0),
                        Direction.UP, pos, false));
    }

    /** Whether the player stands within {@code dist} blocks of {@code pos} (reach for tool clicks). */
    static boolean playerNear(BlockPos pos, double dist) {
        return MC.player != null && MC.player.getPos().distanceTo(Vec3d.ofCenter(pos)) < dist;
    }

    /** The non-player entities in and around region {@code idx}, read on the server. */
    static java.util.List<net.minecraft.entity.Entity> regionEntities(int idx) {
        return onServer(sv -> new java.util.ArrayList<>(sv.getOverworld().getOtherEntities(null,
            new Box(regionMin(idx)).expand(14), e -> !(e instanceof net.minecraft.entity.player.PlayerEntity))),
            java.util.List.<net.minecraft.entity.Entity>of());
    }

    static String aiKeyResult = "FAIL not run";

    /** Every component under {@code root}. */
    static java.util.List<io.wispforest.owo.ui.core.Component> descendants(io.wispforest.owo.ui.core.Component root) {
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

    static io.wispforest.owo.ui.component.ButtonComponent buttonUnder(io.wispforest.owo.ui.core.Component root, String part) {
        for (var c : descendants(root)) {
            if (c instanceof io.wispforest.owo.ui.component.ButtonComponent b && b.getMessage().getString().contains(part)) return b;
        }
        return null;
    }

    static byte[] readOrNull(java.nio.file.Path f) {
        try {
            return java.nio.file.Files.exists(f) ? java.nio.file.Files.readAllBytes(f) : null;
        } catch (java.io.IOException e) {
            return null;
        }
    }

    static void putBack(java.nio.file.Path f, byte[] was) {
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
    static String aiProviderKeyCheck() {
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

    static String settingsApplyResult = "";
    static byte[] coreConfigWas;
    static int historyMaxWas;

    /**
     * settings.pages_apply, first step: every settings page builds; the building page's history
     * limit is changed through the same sync the page uses (the file is put back in the verify).
     */
    static String settingsPagesCheck() {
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
    static String settingsApplyVerify() {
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

    static String hotbarHistoryResult = "FAIL not run";

    /** creative.hotbar_history: BlockHistoryManager's hotbar snapshots, with the game loaded. */
    static String hotbarHistoryCheck() {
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

    static boolean toolsAttackCancelled;
    static double camSpeedWas = 1.0;
    static int camWait;
    /** The screen the tool cases closed (the editor), put back when they end. */
    static net.minecraft.client.gui.screen.Screen toolsScreenWas;
    static int sculptFiredBefore, sculptFired;

    /**
     * A 7x7 stone floor one above the region's bottom, the player 2 above its near edge looking at
     * its centre (r + 6,1,6) from within reach, no screen open.
     */
    static void toolsPrep(int idx) {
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

    static boolean annotCamWas;
    static String resizeResult = "";
    static int[] resizeWas = {0, 0};
    static String resizeCollapsed;
    static Object resizeModalBefore;

    /** The settings modal open on the editor screen, or null. */
    static dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliSettingsModal openSettings() {
        if (!(MC.currentScreen instanceof BuildPaliOwoMainScreen scr)) return null;
        return scr.getModalCoordinator().getSettingsModal();
    }

    static int settingsPage(dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliSettingsModal modal) {
        return modal == null ? -1 : modal.selectedCategory();
    }

    static Object modalOverlayBefore;

    /** Projection and view matrices of the last world frame, and how many frames have been drawn. */
    static final org.joml.Matrix4f worldProj = new org.joml.Matrix4f(), worldView = new org.joml.Matrix4f();
    static int worldFrames = 0, rayFramesAt = 0;
    static float rayZoomWas = 1f;

    /** Where a camera-relative direction lands on screen in the last world frame, in GUI units ({x, y}). */
    static double[] onScreen(Vec3d dir) {
        org.joml.Vector4f v = new org.joml.Vector4f((float) dir.x, (float) dir.y, (float) dir.z, 1f);
        worldView.transform(v);
        worldProj.transform(v);
        double ndcX = v.x / v.w, ndcY = v.y / v.w;
        int sw = MC.getWindow().getScaledWidth(), sh = MC.getWindow().getScaledHeight();
        return new double[]{(ndcX + 1) / 2 * sw, (1 - ndcY) / 2 * sh};
    }

    /** The cursor ray the way it was made before 09-28: the FOV setting and the int GUI coordinates. */
    static Vec3d oldCursorRay(double guiX, double guiY) {
        int sw = MC.getWindow().getScaledWidth(), sh = MC.getWindow().getScaledHeight();
        double ndcX = 2.0 * Math.floor(guiX) / sw - 1.0, ndcY = 1.0 - 2.0 * Math.floor(guiY) / sh;
        double tan = Math.tan(Math.toRadians(MC.options.getFov().getValue() * 0.5));
        org.joml.Vector3f d = new org.joml.Vector3f((float) (ndcX * tan * sw / sh), (float) (ndcY * tan), -1f);
        MC.gameRenderer.getCamera().getRotation().transform(d);
        d.normalize();
        return new Vec3d(d.x, d.y, d.z);
    }
    static int modalScaleWas;

    /** The export modal's backdrop on the editor screen, or null. */
    static io.wispforest.owo.ui.container.FlowLayout exportOverlay() {
        if (!(MC.currentScreen instanceof BuildPaliOwoMainScreen scr)) return null;
        // through the getters, not reflection: a private-field lookup found nothing once the coordinator was split
        // (the overlay had moved to another coordinator) and the case reported the modal "closed"
        return scr.getModalCoordinator().tools().getExportOverlay();
    }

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

    /** An owo button on the editor screen whose label contains {@code part}, or null. */
    static io.wispforest.owo.ui.component.ButtonComponent findButtonContaining(String part) {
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
    static boolean ruleOn(MinecraftServer sv, String name) {
        return sv.getOverworld().getGameRules().getBoolean(
            new GameRules.Key<>(name, GameRules.Category.MISC));
    }

    static io.wispforest.owo.ui.component.ButtonComponent findButton(String label) {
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

    /** Block-bounds extents of the client's selection: {minX,minY,minZ,maxX+1,maxY+1,maxZ+1}. */
    static double[] selBounds() {
        var st = EditorState.get();
        if (st.selectionPos1 == null || st.selectionPos2 == null) return null;
        BlockPos a = st.selectionPos1, b = st.selectionPos2;
        return new double[]{
            Math.min(a.getX(), b.getX()), Math.min(a.getY(), b.getY()), Math.min(a.getZ(), b.getZ()),
            Math.max(a.getX(), b.getX()) + 1.0, Math.max(a.getY(), b.getY()) + 1.0, Math.max(a.getZ(), b.getZ()) + 1.0};
    }

    /** Runs a raw command (no "/bp " prefix) as the player — e.g. WorldEdit's "//copy". FIFO like runCommand. */
    static void runRaw(String cmd) {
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

    static String xyz(BlockPos p) {
        return p.getX() + "," + p.getY() + "," + p.getZ();
    }

    /** Whether the block at {@code pos} has the given id. */
    static boolean isBlock(BlockPos pos, String blockId) {
        if (MC == null || MC.world == null) return false;
        var id = Registries.BLOCK.getId(MC.world.getBlockState(pos).getBlock());
        return id.toString().equals(blockId);
    }

    static void selRegion(int idx, int inset, int sizeMinusOne) {
        BlockPos a = regionMin(idx).add(inset, inset, inset);
        BlockPos b = a.add(sizeMinusOne, sizeMinusOne, sizeMinusOne);
        GuiEditorPackets.selectPos(1, a);
        GuiEditorPackets.selectPos(2, b);
    }

    static MinecraftClient MC;

    /** Moves the player to {@code pos}; util edits work relative to where they stand. */
    static void teleportTo(BlockPos pos) {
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
    static String serverSlot0(BlockPos pos) {
        return onServer(server -> {
            var be = server.getOverworld().getBlockEntity(pos);
            if (!(be instanceof Inventory inv)) return "no container (" + be + ")";
            var stack = inv.getStack(0);
            return stack.isEmpty() ? "empty"
                    : Registries.ITEM.getId(stack.getItem()) + " x" + stack.getCount();
        }, "no server");
    }

    /** Item entities lying within 4 blocks of {@code pos} on the server (spilled container contents). */
    static int droppedItems(BlockPos pos) {
        return onServer(server -> server.getOverworld().getEntitiesByClass(ItemEntity.class,
                new Box(pos).expand(4), e -> true).size(), -1);
    }

    /** Puts 5 diamonds in slot 0 of the container at {@code pos} (vanilla /item, FIFO like runCommand). */
    static void fillChest(BlockPos pos) {
        runRaw("item replace block " + xyz(pos).replace(',', ' ') + " container.0 with minecraft:diamond 5");
    }

    /** Whether the integrated server's world has {@code blockId} at {@code pos}. */
    static boolean serverHas(BlockPos pos, String blockId) {
        return onServer(server -> Registries.BLOCK.getId(
                server.getOverworld().getBlockState(pos).getBlock()).toString().equals(blockId), false);
    }

    /** One cell set through /bp, as its own edit (one history entry). */
    static void setOne(BlockPos p, String block) {
        runCommand("sel pos1 " + p.getX() + " " + p.getY() + " " + p.getZ());
        runCommand("sel pos2 " + p.getX() + " " + p.getY() + " " + p.getZ());
        runCommand("edit set " + block);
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

    /** The server-side physics setting for this player (PlacementPhysics, integrated server). */
    static boolean serverPhysicsEnabled() {
        try {
            return (Boolean) Class.forName("dev.buildpali.core.platform.fabric.v1_21_1.util.PlacementPhysics")
                    .getMethod("isEnabled", String.class).invoke(null, MC.player.getUuidAsString());
        } catch (Throwable t) {
            LOGGER.warn("[EditorTest] physics probe failed: {}", t.toString());
            return false;
        }
    }

    /** Evaluates {@code query} on the integrated server's thread and waits (up to 2 s) for it. */
    static <T> T onServer(java.util.function.Function<MinecraftServer, T> query, T fallback) {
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

    static boolean folderSidebarOpened = false;

    /** Where the player stood when camera.editor_cam_moves_view switched the free camera on. */
    static Vec3d camPlayerStart = Vec3d.ZERO;

    /** camera.t_teleports_player: where 'T' should put the player. */
    static Vec3d camTpTarget = Vec3d.ZERO;
    /** views.saved_view_round_trip: 0 = going to A, 1 = saved and going to B, 2 = at B. */
    static int viewPhase = 0;
    static boolean viewSaved = false;

    /** tool.biome_paint_undo: the biome before the paint, and whether the client saw the desert. */
    static String biomeBefore = "?";
    static boolean biomeClientSaw = false;

    /** history.timeline_jump: its step, the store version it waits past, the rows before the jump. */
    static int histPhase = 0;
    static long histVersion = 0;
    static java.util.List<String> histRowsBefore = new java.util.ArrayList<>();

    /** annotations.pin_and_draw: the frame with the note showing; the cloud setting it turned off. */
    static int[] annotShot = null;
    static CloudRenderMode cloudsBefore = CloudRenderMode.FANCY;

    /** The current frame's pixels (ABGR), optionally saved as {@code file}; null if it failed. */
    /**
     * The share (percent) of the right dock's background showing magenta, or (bright) near-white —
     * sampled from a screenshot, below the header and above the status bar. Magenta has red and
     * blue high and green low, so the pixel byte order doesn't matter.
     */
    static int dockShare(boolean bright) {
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

    static int[] grabPixels(String file) {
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
    static int dispPhase = 0;
    static java.util.UUID dispId = null;

    /** capabilities case: the player's block reach before and with Infinite Reach. */
    static double capReachBefore = -1, capReachOn = -1;

    /** world.properties_panel: the time before it, and whether it opened the right dock. */
    static long worldTimeBefore = 0L;
    static boolean worldSidebarOpened = false;

    /** Only some cases were asked for (-PeditorTestOnly): the command audit is skipped. */
    static boolean filtered = false;

    /** What tool.paste_place_click's click did, for its failure message. */
    static String placeDiag = "";

    /** Whether schem.browser_thumbnail expanded the right sidebar (and must collapse it again). */
    static boolean thumbSidebarOpened = false;

    /** Natural terrain captured before edit.regen_restores_terrain edits it. */
    static final java.util.Map<BlockPos, BlockState> REGEN_SNAPSHOT = new java.util.LinkedHashMap<>();

    /** Presses a key on the open editor screen, as the keyboard would. */
    static void pressKey(int keyCode, int modifiers) {
        if (MC.currentScreen == null) {
            LOGGER.warn("[EditorTest] no screen open for key {}", keyCode);
            return;
        }
        MC.currentScreen.keyPressed(keyCode, 0, modifiers);
    }

    /** Teleports the player (flying, so the view holds still) facing yaw/pitch. */
    static void teleportLooking(BlockPos pos, float yaw, float pitch) {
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
    static void screenshot(String name) {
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
    static void runCommand(String cmd) {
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
        "gizmo.drag_extrude",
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
        "blockentity.bpschem_keeps_chest",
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
        "selection.magic_select_exact",
        "world.properties_panel",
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
        "tool.symmetry_rotate4",
        "capabilities.reach_replace_angel_tinker",
        "capabilities.force_place",
        "world.block_rules",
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
        "settings.ai_provider_key",
        "settings.pages_apply",
        "creative.hotbar_history",
        "tools.click_replace",
        "tools.sculpt_mode",
        "settings.survives_resize",
        "ui.modals_follow_resize",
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
        java.util.Map<String, Case> byName = new java.util.HashMap<>();
        for (Case c : defined) {
            if (byName.put(c.name(), c) != null) throw new IllegalStateException("case defined twice: " + c.name());
        }
        for (String n : RUN_ORDER) {
            Case c = byName.remove(n);
            if (c == null) throw new IllegalStateException("RUN_ORDER names a case nobody defines: " + n);
            CASES.add(c);
        }
        if (!byName.isEmpty()) throw new IllegalStateException("cases missing from RUN_ORDER: " + byName.keySet());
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
                    if (!java.util.Objects.equals(before[i], now[i])) {
                        out.add("+(" + dx + "," + dy + "," + dz + ") " + before[i] + " -> " + now[i]
                                + " @" + xyz(min.add(dx, dy, dz)));
                    }
        return out;
    }

    /** Block count of the player's server-side clipboard (integrated server: same JVM). */
    static int serverClipboardCount() {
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
    static String mushroomFaces(BlockPos pos) {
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
    static String stairState(BlockPos pos) {
        var st = MC.world.getBlockState(pos);
        if (!(st.getBlock() instanceof StairsBlock)) {
            return Registries.BLOCK.getId(st.getBlock()).toString();
        }
        return st.get(StairsBlock.FACING).asString() + "/"
                + st.get(StairsBlock.HALF).asString();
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

    /**
     * True once {@code file} parses as complete gzip NBT. WorldEdit writes schematics on
     * its own task thread straight into the target file, so "exists" is not "written".
     */
    static boolean nbtFileComplete(java.nio.file.Path file) {
        if (!java.nio.file.Files.isRegularFile(file)) return false;
        try {
            NbtIo.readCompressed(file, NbtSizeTracker.ofUnlimitedBytes());
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    static java.nio.file.Path worldEditSchematic(String name) {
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

    static void runCommandAudit(MinecraftClient client) {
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
    static void report(MinecraftClient client) {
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
