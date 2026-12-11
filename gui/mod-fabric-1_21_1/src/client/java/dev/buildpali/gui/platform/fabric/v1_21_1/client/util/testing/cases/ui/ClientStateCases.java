package dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.cases.ui;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.EditorInteractionTestHarness;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessFiles;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessLight;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessPlayer;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessUi;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessWorld;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.GuiText;
import net.minecraft.server.MinecraftServer;
import net.minecraft.block.MushroomBlock;
import net.minecraft.registry.Registries;
import net.minecraft.state.property.BooleanProperty;

import dev.buildpali.gui.integration.GuiEditorPackets;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.math.BlockPos;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.accessor.MinecraftClientAccessor;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.CapabilityState;
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.block.SlabBlock;
import net.minecraft.block.StairsBlock;
import net.minecraft.entity.Entity;
import net.minecraft.entity.FallingBlockEntity;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.MovementType;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.state.property.Properties;
import net.minecraft.text.Text;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import java.util.List;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.EditorInteractionTestHarness.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessFiles.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessLight.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessPlayer.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessUi.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessWorld.*;
import java.util.Locale;
import java.util.stream.IntStream;

/**
 * Editor harness cases: Chat feedback, client-side editor state and the server's capability answers.
 * <p>Cases are defined here and run in {@link EditorInteractionTestHarness#RUN_ORDER}; order matters (an
 * undo reaches two steps past its own edits, and some cases consume what the one before left).</p>
 * <p>Parts: block facing and properties kept through paste, undo, rotate and flip · capability answers (reach,
 * replace, angel, tinker, force place, bulldozer, no-clip, phantom, no updates) · chat number grouping and position
 * feedback order
 */
public final class ClientStateCases {

    private ClientStateCases() {}

    public static double noclipMoved = -1;

    /** chat.pos_feedback_order: where its messages start, its step, and what each step saw. */
    public static int orderMark = 0, orderBarMark = 0, orderStep = 0, orderWait = 0;
    public static long orderT0;
    public static String orderTyped = "", orderRun = "", orderTrail = "";
    public static boolean orderTypedOk, orderRunOk, orderTrailOk;

    /** A wand click setting pos1 ({@code first}) or pos2, the way the wand does it. On the server thread. */
    public static void wandClick(MinecraftServer sv, BlockPos p, boolean first) throws ReflectiveOperationException {
        ServerPlayerEntity sp = sv.getPlayerManager().getPlayer(MC.player.getUuid());
        Class.forName("dev.buildpali.core.platform.fabric.v1_21_1.event.WandEventHandler")
            .getMethod("setPosition", ServerPlayerEntity.class, BlockPos.class, boolean.class).invoke(null, sp, p, first);
    }

    /** A position as "Pos1 set" writes it. */
    public static String spaced(BlockPos p) {
        return p.getX() + ", " + p.getY() + ", " + p.getZ();
    }

    /** capabilities case: the player's block reach before and with Infinite Reach. */
    public static double capReachBefore = -1, capReachOn = -1;

    /** Which horizontal cap faces of the mushroom block at {@code pos} are on ("east", "north+west", ...). */
    public static String mushroomFaces(BlockPos pos) {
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

    public static void add(List<Case> CASES) {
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

        // 큰 수는 자릿수를 묶어 쓴다: 채팅의 상자 줄과 편집 완료 줄은 1,728 (12³), 좌표는 그대로 (9823 등). GUI 문자열은
        //     %d·%,d 가 있으면 바닐라 Text.translatable 이 통째로 원문을 보여서 "%d블록" 이었다 — GuiText 는 형식대로 쓴다.
        CASES.add(new Case("chat.number_grouping", 188,
            () -> { },
            () -> {
                BlockPos r = regionMin(188);
                orderMark = CHAT.size();
                orderWait = 0;
                runCommand("selection pos1 " + xyz(r).replace(',', ' '));
                runCommand("selection pos2 " + xyz(r.add(REGION - 1, REGION - 1, REGION - 1)).replace(',', ' '));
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
                int grouped = IntStream.of(r.getX(), r.getY(), r.getZ()).filter(v -> Math.abs(v) > 999)
                    .findFirst().orElse(0);
                boolean coordsPlain = chatSince(orderMark, spaced(r))
                    && (grouped == 0 || !chatSince(orderMark, String.format(Locale.ROOT, "%,d", grouped)));
                String count = GuiText.tr("gui.server_parser.blocks_count", 1_000_000).getString();
                String region = GuiText.tr("gui.panel.sel.vol_format", 100, 100, 100, 1_000_000L).getString();
                String pos = GuiText.tr("gui.toast.sel.pos1", 10992, 64, 60240).getString();
                String vanilla = Text.translatable("gui.server_parser.blocks_count", 5).getString();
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
                runCommand("selection pos1 " + xyz(r.add(2, 1, 2)).replace(',', ' '));
                runCommand("selection pos2 " + xyz(r.add(3, 2, 3)).replace(',', ' '));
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
                            sv.getCommandManager().executeWithPrefix(sp.getCommandSource(), "/bp selection pos2 " + xyz(r.add(9, 2, 6)).replace(',', ' '));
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
                // the run's window is 1 s; up to 2.5 s with the trip, times -PeditorTestPerfScale on a slow runner (a CI
                // one, its server stalling, sent the line after 6 s). Waited by the clock, not by ticks
                long most = (long) (2500 * EditorInteractionTestHarness.perfScale());
                if (chatIndex(orderMark, spaced(r.add(6, 1, 8))) < 0
                        && System.currentTimeMillis() - orderT0 < most + 1000) return false;
                long after = System.currentTimeMillis() - orderT0;
                boolean firstShown = chatSince(orderMark, spaced(r.add(5, 1, 8)));
                orderTrailOk = firstShown && chatSince(orderMark, spaced(r.add(6, 1, 8))) && after >= 700 && after < most;
                orderTrail = "first click shown " + firstShown + ", the last reached chat after " + after + " ms";
                return true;
            },
            () -> {
                boolean ok = orderTypedOk && orderRunOk && orderTrailOk;
                return (ok ? "PASS " : "FAIL ") + "typed: " + orderTyped + "; a run of wand clicks, then a command: " + orderRun
                    + "; a run left alone: " + orderTrail;
            }, 1));
    }
}

