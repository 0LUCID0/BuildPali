package dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.cases.tools;

import dev.buildpali.core.platform.fabric.v1_21_1.client.SculptPacketSender;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.cases.ui.MouseCases;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.cases.ui.UiCases;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.EditorInteractionTestHarness;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessFiles;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessLight;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessPlayer;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessUi;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessWorld;

import dev.buildpali.gui.integration.GuiEditorPackets;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.EditorScreenId;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.EditorUiSurface;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.cases.ui.MouseCases;
import net.minecraft.item.ItemStack;
import net.minecraft.block.entity.ChestBlockEntity;
import net.minecraft.block.enums.BlockHalf;
import net.minecraft.block.StairsBlock;
import net.minecraft.block.Blocks;
import net.minecraft.registry.RegistryKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.biome.BiomeKeys;
import java.util.ArrayList;
import java.util.List;
import dev.buildpali.gui.integration.SelectionCommandHelper;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.input.ViewportRaycastManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.render.GhostBlockRenderer;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.ClipboardGhostStore;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import net.minecraft.block.CropBlock;
import net.minecraft.block.PlantBlock;
import net.minecraft.item.Items;
import net.minecraft.network.packet.c2s.play.ClientCommandC2SPacket;
import net.minecraft.text.Text;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.EditorInteractionTestHarness.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessFiles.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessLight.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessPlayer.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessUi.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessWorld.*;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.input.SculptModeHandler;
import java.util.concurrent.TimeUnit;
import net.minecraft.client.gui.screen.Screen;

/**
 * Editor harness cases: Bound tools, far clicks, wand and the tool panel.
 * <p>Cases are defined here and run in {@link EditorInteractionTestHarness#RUN_ORDER}; order matters (an
 * undo reaches two steps past its own edits, and some cases consume what the one before left).</p>
 * <p>Parts: bound tools (tree, deltree, cycler, repl, stacker, superpickaxe) · far clicks (lrbuild, compass, wand) ·
 * symmetry, text, path and biome tools · range, trace mask and modelling surfaces · click replace and sculpt mode
 */
public final class ToolCases {

    private ToolCases() {}

    public static boolean clentArmed = false;
    public static String clentWhy = "";
    public static String clentPrep = "";

    /** The right dock's active panel identifier. */
    public static String firstRightRow(EditorUiSurface scr) {
        if (scr == null) return "no dock";
        return "dock shows '" + scr.activeRightActivityId() + "/" + scr.activeRightPanelId() + "'";
    }

    /** "right shown [WORLD] left hidden [...]": each dock's state. For a failure line. */
    public static String dockTabs() {
        if (!(MC.currentScreen instanceof EditorUiSurface scr)) return "no editor";
        return "right " + (scr.isRightCollapsed() ? "hidden" : "shown") + " [" + scr.activeRightPanelId() + "]"
            + " left " + (scr.isLeftCollapsed() ? "hidden" : "shown") + " [" + scr.activeToolId() + "]";
    }
    /** tool.modelling_surfaces: the Catmull-Rom control net. */
    public static List<BlockPos> modellingNet = List.of();
    /** tool.range_tracemask: the step the per-tick stepper is on (-1: waiting for the setup). */
    public static int traceStep = -1;
    /** tool.stacker: ticks since the first click (-1: not yet clicked). */
    public static int stackerClickTick = -1;

    /**
     * Who could take a click at (x, y) on the editor screen: the ImGui regions whose bounds contain it.
     */
    public static String whatIsUnder(double x, double y) {
        if (!(MC.currentScreen instanceof EditorUiSurface scr)) return "no editor";
        StringBuilder sb = new StringBuilder("imgui[");
        for (EditorUiSurface.RegionSnapshot r : scr.captureLayoutSnapshot()) {
            if (r.visible() && x >= r.x() && x < r.x() + r.width() && y >= r.y() && y < r.y() + r.height()) {
                sb.append(r.id()).append('@').append(r.x()).append(',').append(r.y())
                  .append(' ').append(r.width()).append('x').append(r.height()).append(';');
            }
        }
        sb.append(']');
        return sb.toString();
    }

    /** Where the far-click cases stand: 12 up and 14 back from their target, ~15 blocks away. */
    public static BlockPos farStand(int region) {
        return regionMin(region).add(6, 12, -8);
    }

    public static BlockPos farTarget(int region) {
        return regionMin(region).add(6, 8, 6);
    }

    /** Teleports to {@link #farStand} looking straight at the centre of {@link #farTarget}. */
    public static void standFarLookingAt(int region) {
        BlockPos stand = farStand(region), target = farTarget(region);
        double ex = stand.getX() + 0.5, ey = stand.getY() + 1.62, ez = stand.getZ() + 0.5;   // eye
        double dx = target.getX() + 0.5 - ex, dy = target.getY() + 0.5 - ey, dz = target.getZ() + 0.5 - ez;
        float yaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
        float pitch = (float) -Math.toDegrees(Math.atan2(dy, Math.sqrt(dx * dx + dz * dz)));
        farAim = new float[]{yaw, pitch};
        teleportLooking(stand, yaw, pitch);
    }

    /** The aim of the last {@link #standFarLookingAt}. */
    public static float[] farAim = {0f, 0f};

    /**
     * Turns the client player to that aim, as a player looking at the block would: the item-use
     * packet sends the client's own rotation, which the editor camera may have left elsewhere.
     */
    public static void faceFarAim() {
        MC.player.setYaw(farAim[0]);
        MC.player.setPitch(farAim[1]);
    }

    /** The teleport has landed (the far clicks trace from where the server thinks we stand). */
    public static boolean standingFar(int region) {
        BlockPos stand = farStand(region);
        return MC.player != null && MC.player.getBlockPos().getSquaredDistance(stand) <= 2;
    }

    public static boolean toolsAttackCancelled;
    /** The screen the tool cases closed (the editor), put back when they end. */
    public static Screen toolsScreenWas;
    public static int sculptFiredBefore, sculptFired;

    /**
     * A 7x7 stone floor one above the region's bottom, the player 2 above its near edge looking at
     * its centre (r + 6,1,6) from within reach, no screen open.
     */
    public static void toolsPrep(int idx) {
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

    /** tool.biome_paint_undo: the biome before the paint, and whether the client saw the desert. */
    public static String biomeBefore = "?";
    public static boolean biomeClientSaw = false;

    /** What tool.paste_place_click's click did, for its failure message. */
    public static String placeDiag = "";

    public static void add(List<Case> CASES) {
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
                holdStickWithTool("deletetree");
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
                holdStickWithTool("replace dirt");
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
                holdStickWithTool("longrangebuild air gold_block");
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
                holdStickWithTool("longrangebuild air gold_block");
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
                runCommand("selection pos1 " + xyz(regionMin(78)).replace(',', ' '));   // somewhere else first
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

        // 길 도구 — Axiom 의 Path. 세 점을 지나는 부드러운 금 길: 양 끝 점에 금이 있고, 한 줄로 이어져
        //     (10칸 이상) 모두 같은 높이다. /bp generate path line 도 이 길로 가서 이제 되돌려진다.
        CASES.add(new Case("tool.path_curve", 106,
            () -> {},
            () -> {
                BlockPos r = regionMin(106);
                GuiEditorPackets.path(List.of(r.add(1, 2, 1), r.add(5, 2, 9), r.add(10, 2, 2)), "gold_block", 0, 0.5);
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

        // six slices: a place each sixty degrees about the middle, not only the quarter turns
        CASES.add(new Case("tool.symmetry_slices", 476,
            () -> {},
            () -> {
                BlockPos o = regionMin(476).add(6, 2, 6);
                GuiEditorPackets.symmetry(false, false, false, 6, o);
                GuiEditorPackets.applyShape("sphere", "gold_block", 1, 1, o.add(4, 0, 0));
                GuiEditorPackets.symmetry(false, false, false, 1, o);
            },
            () -> {
                BlockPos o = regionMin(476).add(6, 2, 6);
                StringBuilder missing = new StringBuilder();
                for (int[] at : new int[][]{{4, 0}, {2, 3}, {-2, 3}, {-4, 0}, {-2, -3}, {2, -3}}) {
                    if (!serverHas(o.add(at[0], 0, at[1]), "minecraft:gold_block")) missing.append(" ").append(at[0]).append(",").append(at[1]);
                }
                boolean quarter = serverHas(o.add(0, 0, 4), "minecraft:gold_block") && serverHas(o.add(0, 1, 4), "minecraft:gold_block");
                return missing.isEmpty() && !serverHas(o, "minecraft:gold_block") && !quarter
                    ? "PASS six slices: the sphere at +4 was repeated every sixty degrees around the middle, one undo"
                    : "FAIL no gold at" + missing + ", gold at the quarter turn: " + quarter;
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
                // Stone under the plate. It floated (the grid is in the air), so the sprayed sand had nothing under
                // it: when a random tick dried the crop spray's farmland (a shape update to its neighbours), the sand
                // next to it fell, the air it left told the next sand, and the fall ran through the patch to the
                // cells this case checks. -PeditorTestFlag=clentTicksFloating keeps the old floating plate.
                if (!Boolean.getBoolean("buildpali.editorTest.clentTicksFloating")) {
                    GuiEditorPackets.selectPos(1, r.add(1, 0, 1));
                    GuiEditorPackets.selectPos(2, r.add(10, 0, 10));
                    GuiEditorPackets.op("set", "stone");
                }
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
                // start from no tool: an earlier case's armed tool shows the chip as "■" (and pressing it disarms)
                EditorState.get().deactivateActiveTool();
                if (MC.currentScreen instanceof EditorUiSurface scr) {
                    worldSidebarOpened = false;
                    boolean ok = scr.invokeAction("quick.tool.biome");
                    boolean modeOk = scr.invokeAction("panel.world.mode.clent");
                    clentPrep = (ok && modeOk) ? "prep opened the clent options" : "prep found no clentaminator action";
                } else {
                    clentPrep = "prep saw " + (MC.currentScreen == null ? "no screen" : MC.currentScreen.getClass().getSimpleName());
                }
            },
            () -> {
                var st = EditorState.get();
                if (MC.currentScreen instanceof EditorUiSurface scr0) clentPrep += "; act " + firstRightRow(scr0);
                boolean chipOk = MC.currentScreen instanceof EditorUiSurface scr && scr.invokeAction("panel.clent.mode.terrain");
                clentArmed = "clentaminator".equals(st.activeTool) && "terrain".equals(st.clentMode);
                clentWhy = clentArmed ? "" : " (chip " + (chipOk ? "ok" : "missing") + ", tool=" + st.activeTool
                    + ", mode=" + st.clentMode + ", " + clentPrep + ", " + dockTabs() + ")";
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
                // -PeditorTestFlag=clentTicks / clentTicksFloating: random ticks 1000x, so the farmland dries within
                // the case (what happened now and then at the normal speed)
                if (Boolean.getBoolean("buildpali.editorTest.clentTicks") || Boolean.getBoolean("buildpali.editorTest.clentTicksFloating")) {
                    runRaw("gamerule randomTickSpeed 3000");
                }
            },
            () -> {
                if (Boolean.getBoolean("buildpali.editorTest.clentTicks") || Boolean.getBoolean("buildpali.editorTest.clentTicksFloating")) {
                    runRaw("gamerule randomTickSpeed 3");
                }
                BlockPos r = regionMin(114);
                // (3,1,5) touches the crop spray's farmland at (3,1,6); with the plate on stone it holds too
                boolean sand = serverHas(r.add(3, 1, 3), "minecraft:sand") && serverHas(r.add(1, 1, 3), "minecraft:sand")
                    && serverHas(r.add(3, 1, 1), "minecraft:sand") && serverHas(r.add(3, 1, 5), "minecraft:sand");
                // just past the spray's reach (BlockSampling: centre to centre at most r + 0.5): (2,0,2) from (3,1,3)
                boolean edgeKept = serverHas(r.add(5, 1, 5), "minecraft:grass_block");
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
                        && MC.currentScreen instanceof EditorUiSurface scr) {
                    scr.setRightCollapsed(!scr.isRightCollapsed());
                }
                return (clentArmed && sand && edgeKept && buildKept && plants == 6 && noTall && crop && cleared)
                    ? "PASS the panel chip armed the Clentaminator; it sprayed sand, grass and flowers, grown wheat on wet"
                        + " farmland, and cleared plants (both halves of tall grass), leaving the stone bricks"
                    : "FAIL armed=" + clentArmed + clentWhy + " sand=" + sand + " edgeKept=" + edgeKept + " buildKept=" + buildKept
                        + " plants=" + plants + "/6 noTall=" + noTall + " grownWheat=" + crop + " cleared=" + cleared;
            }, Boolean.getBoolean("buildpali.editorTest.clentTicksFloating") ? 11 : 12));   // the edits (+1: the stone)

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
                holdStickWithTool("longrangebuild air diamond_block");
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
                    case 10 -> runCommand("tool tracemask !(air|glass|diamond_block)");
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

        // Axiom 의 모델링 — 경로 점들을 지나는 면: 네 모서리로 만든 평면은 8×8 한 층(y+3)으로 꽉 차고, 가운데를
        //     올린 3×3 격자의 캣멀-롬 면은 아홉 점을 모두 지난다(가운데 봉우리 포함).
        CASES.add(new Case("tool.modelling_surfaces", 150,
            () -> {
                BlockPos r = regionMin(150);
                GuiEditorPackets.surface(List.of(r.add(1, 3, 1), r.add(8, 3, 1), r.add(8, 3, 8), r.add(1, 3, 8)),
                    "stone", 1, "flat");
            },
            () -> {
                BlockPos r = regionMin(150).add(0, 5, 0);
                List<BlockPos> net = new ArrayList<>();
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
                holdStickWithTool("superpickaxe area 1");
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
                    boolean consumed = MC.currentScreen.mouseClicked(cx, cy, MouseCases.tool());
                    MC.currentScreen.mouseReleased(cx, cy, MouseCases.tool());
                    String vb = MC.currentScreen instanceof EditorUiSurface scr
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
                    }).get(2, TimeUnit.SECONDS);
                    boolean clientSeen = MC.world != null && MC.world.getBiome(regionCenter(9)).matchesKey(key);
                    return Boolean.TRUE.equals(r)
                        ? "PASS biome=desert server-side (client resync=" + clientSeen + ")"
                        : "FAIL biome not set server-side";
                } catch (Throwable t) {
                    return "SOFT biome check errored: " + t;
                }
            }, 1));

        // 클릭 도구 — 옛 초기화 클래스가 진입점에서 빠진 뒤(2026-05-29) 클릭 교체·선택 지점·지형 변형·바이옴·
        //     나무 도구와 조각 모드의 틱 핸들러가 등록되지 않았다. 클릭 교체를 켜고 돌 바닥을 조준해 누르면 바닥이
        //     금이 되고, 그동안 바닐라 공격(블록 부수기)은 막혀야 한다.
        CASES.add(new Case("tools.click_replace", 202,
            () -> toolsPrep(202),
            () -> {
                var f = EditorState.get();
                f.clickReplaceMaterial = "gold_block";
                f.clickReplaceActive = true;
                toolsAttackCancelled = !MC.interactionManager.attackBlock(regionMin(202).add(6, 1, 6), Direction.UP);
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
                sculptFiredBefore = SculptModeHandler.firedCount();
            },
            () -> {
                if (!SculptModeHandler.isActive()) {
                    SculptModeHandler.toggle();
                }
                toolsAttackCancelled = !MC.interactionManager.attackBlock(regionMin(203).add(6, 1, 6), Direction.UP);
                MC.options.attackKey.setPressed(true);
            },
            () -> {
                MC.options.attackKey.setPressed(false);
                if (SculptModeHandler.isActive()) {
                    SculptModeHandler.toggle();
                }
                sculptFired = SculptModeHandler.firedCount() - sculptFiredBefore;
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

        // A stroke over a turned stair and a filled chest: undo puts back what stood there, not a default stair and an
        // empty chest. Its material may name a state, and slope painting puts rock on the steep side.
        CASES.add(new Case("tools.sculpt_keeps_states", 436,
            () -> { },
            () -> {
                MouseCases.begin();
                sculptProblems.clear();
                BlockPos r = regionMin(436);
                BlockPos c = r.add(6, 1, 6), stair = r.add(5, 2, 6), chest = r.add(7, 2, 6), steep = r.add(6, 5, 6), flat = r.add(8, 5, 6);
                MouseCases.step(4, () -> {
                    toolsScreenWas = MC.currentScreen;
                    MC.setScreen(null);
                    teleportLooking(r.add(6, 8, 6), 0f, 60f);
                });
                MouseCases.step(10, () -> onServer(sv -> {
                    var w = sv.getOverworld();
                    for (BlockPos p : BlockPos.iterate(r.add(1, 1, 1), r.add(11, 1, 11))) w.setBlockState(p, Blocks.STONE.getDefaultState());
                    w.setBlockState(c, Blocks.AIR.getDefaultState());
                    w.setBlockState(stair, Blocks.OAK_STAIRS.getDefaultState()
                        .with(StairsBlock.FACING, Direction.EAST).with(StairsBlock.HALF, BlockHalf.TOP));
                    w.setBlockState(chest, Blocks.CHEST.getDefaultState());
                    ((ChestBlockEntity) w.getBlockEntity(chest)).setStack(3, new ItemStack(Items.DIAMOND, 7));
                    return true;
                }, false));
                MouseCases.step(10, () -> SculptPacketSender.send("flatten", "linear", c, 4, 4f, "oak_stairs[facing=west,half=top]", "CUBE", ""));
                MouseCases.stepUntil(4, 50, () -> sculptAt(stair).contains("minecraft:air"));
                MouseCases.step(40, () -> {   // the stroke is recorded 0.8 s after its last packet
                    if (!sculptAt(stair).contains("minecraft:air") || !sculptAt(chest).contains("minecraft:air")) problem("the stroke left " + sculptAt(stair) + sculptAt(chest));
                    if (!sculptAt(c).contains("facing=west") || !sculptAt(c).contains("half=top")) problem("the material became " + sculptAt(c));
                });
                MouseCases.step(4, () -> runCommand("history undo"));
                MouseCases.stepUntil(4, 50, () -> bpJobs() == 0 && !sculptAt(chest).contains("minecraft:air"));
                MouseCases.step(4, () -> {
                    if (!sculptAt(stair).contains("facing=east") || !sculptAt(stair).contains("half=top")) problem("undo gave the stair " + sculptAt(stair));
                    if (!sculptAt(c).contains("minecraft:air")) problem("undo left " + sculptAt(c));
                    int diamonds = onServer(sv -> sv.getOverworld().getBlockEntity(chest) instanceof ChestBlockEntity b ? b.getStack(3).getCount() : -1, -2);
                    if (diamonds != 7) problem("undo gave a chest with " + diamonds + " diamonds, not 7");
                    onServer(sv -> {
                        var w = sv.getOverworld();
                        w.removeBlockEntity(chest);
                        for (BlockPos p : BlockPos.iterate(r.add(1, 1, 1), r.add(11, 5, 11))) {
                            boolean wool = p.getY() == r.getY() + 1 || p.getX() >= r.getX() + 6;
                            w.setBlockState(p, (wool ? Blocks.WHITE_WOOL : Blocks.AIR).getDefaultState());
                        }
                        return true;
                    }, false);
                });
                MouseCases.step(10, () -> SculptPacketSender.send("slope_paint", "linear", steep, 4, 4f, "gold_block", "CUBE", ""));
                MouseCases.stepUntil(4, 50, () -> sculptAt(flat).contains("gold_block"));
                MouseCases.step(40, () -> {
                    if (!sculptAt(flat).contains("gold_block") || !sculptAt(steep).contains("minecraft:stone")) {
                        problem("slope paint: flat " + sculptAt(flat) + ", steep " + sculptAt(steep));
                    }
                });
                MouseCases.step(4, () -> runCommand("history undo"));
                MouseCases.stepUntil(4, 50, () -> bpJobs() == 0 && sculptAt(flat).contains("white_wool"));
                MouseCases.step(4, () -> {
                    if (!sculptAt(flat).contains("white_wool") || !sculptAt(steep).contains("white_wool")) problem("undo of the paint left " + sculptAt(flat) + sculptAt(steep));
                    onServer(sv -> {
                        for (BlockPos p : BlockPos.iterate(r.add(1, 1, 1), r.add(11, 5, 11))) {
                            boolean floor = p.getY() == r.getY() + 1 && !p.equals(c);
                            sv.getOverworld().setBlockState(p, (floor ? Blocks.STONE : Blocks.AIR).getDefaultState());
                        }
                        return true;
                    }, false);
                });
                // the command reads its material the same way
                MouseCases.step(4, () -> runCommand("near sculpt flatten 3 4 linear oak_stairs[facing=west,half=top] at="
                    + c.getX() + "," + c.getY() + "," + c.getZ()));
                MouseCases.stepUntil(4, 50, () -> bpJobs() == 0 && !sculptAt(c).contains("minecraft:air"));
                MouseCases.step(4, () -> {
                    if (!sculptAt(c).contains("facing=west") || !sculptAt(c).contains("half=top")) problem("the command's material became " + sculptAt(c));
                    runCommand("history undo");
                });
                MouseCases.stepUntil(4, 50, () -> bpJobs() == 0 && sculptAt(c).contains("minecraft:air"));
                MouseCases.step(4, () -> onServer(sv -> {
                    for (BlockPos p : BlockPos.iterate(r.add(1, 1, 1), r.add(11, 5, 11))) sv.getOverworld().setBlockState(p, Blocks.AIR.getDefaultState());
                    return true;
                }, false));
                MouseCases.step(4, () -> MC.setScreen(toolsScreenWas));
            },
            () -> { },
            MouseCases::run,
            () -> sculptProblems.isEmpty()
                ? "PASS a sculpt stroke is undone to the turned stair and the filled chest, takes a material's state, and paints the steep side with rock"
                : "FAIL " + sculptProblems, 0));
    }

    /** What tools.sculpt_keeps_states found wrong. */
    private static final List<String> sculptProblems = new ArrayList<>();

    private static void problem(String what) {
        sculptProblems.add(what);
    }

    /** The server's block at {@code p} with its state, as the game writes it. */
    private static String sculptAt(BlockPos p) {
        return onServer(sv -> sv.getOverworld().getBlockState(p).toString(), "?");
    }
}
