package dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.cases.core;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessCommandAudit;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.cases.ui.MouseCases;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.EditorInteractionTestHarness;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessFiles;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessLight;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessPlayer;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessUi;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessWorld;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.SnowBlock;
import net.minecraft.world.LightType;

import dev.buildpali.gui.integration.EditCommandHelper;
import dev.buildpali.gui.integration.GuiEditorPackets;
import net.minecraft.util.math.BlockPos;
import java.util.List;
import net.minecraft.block.Blocks;
import net.minecraft.block.entity.SignBlockEntity;
import net.minecraft.registry.Registries;
import net.minecraft.state.property.Properties;
import net.minecraft.world.Heightmap;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.EditorInteractionTestHarness.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessFiles.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessLight.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessPlayer.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessUi.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessWorld.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.cases.ui.MouseCases.*;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Editor harness cases: Region edits (set, replace, fills, paste order), shapes, physics and light.
 * <p>Cases are defined here and run in {@link EditorInteractionTestHarness#RUN_ORDER}; order matters (an
 * undo reaches two steps past its own edits, and some cases consume what the one before left).</p>
 * <p>Parts: shapes (sphere, cylinder, hollow sphere, torus) · block physics toggles · job order, slot release and
 * paste waiting · region edits (replace, autoshade, palette replace, distort, shatter, snow smooth, gradient, deform,
 * update shapes) · regen
 */
public final class EditCases {

    private EditCases() {}

    /** Snow layers at {@code pos} on the server (0: not snow). */
    public static int snowLayers(BlockPos pos) {
        return onServer(server -> {
            var st = server.getOverworld().getBlockState(pos);
            return st.isOf(Blocks.SNOW) ? st.get(SnowBlock.LAYERS) : 0;
        }, 0);
    }

    /** edit.deform_moves_blocks: the region deform's check, taken before the brush dab. */
    public static boolean regionDeformOk = false;
    /** edit.update_shapes: a middle fence's sides before the update. */
    public static String fenceConnectedBefore = "?";

    /** A fence's west/east/north connections on the server, e.g. "WE-", "-E-"; "?" if not a fence. */
    public static String fenceSides(BlockPos pos) {
        return onServer(server -> {
            var st = server.getOverworld().getBlockState(pos);
            if (!st.contains(Properties.EAST)) return "?";
            return (st.get(Properties.WEST) ? "W" : "-")
                + (st.get(Properties.EAST) ? "E" : "-")
                + (st.get(Properties.NORTH) ? "N" : "-");
        }, "?");
    }

    /** edit.paste_waits_for_set's big box: 40^3, 30 blocks above region 79 (clear of every region). */
    public static BlockPos bigBoxMin() {
        return regionMin(79).add(-14, 30, -14);
    }

    /** The server-side physics setting for this player (PlacementPhysics, integrated server). */
    public static boolean serverPhysicsEnabled() {
        try {
            return (Boolean) Class.forName("dev.buildpali.core.platform.fabric.v1_21_1.util.PlacementPhysics")
                    .getMethod("isEnabled", String.class).invoke(null, MC.player.getUuidAsString());
        } catch (Throwable t) {
            LOGGER.warn("[EditorTest] physics probe failed: {}", t.toString());
            return false;
        }
    }

    /** Natural terrain captured before edit.regen_restores_terrain edits it. */
    public static final Map<BlockPos, BlockState> REGEN_SNAPSHOT = new LinkedHashMap<>();
    public static void add(List<Case> CASES) {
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

        // 9g) 속 빈 도형 — "h" 접두사 파싱 + hollow 플래그가 실제로 먹는지.
        //     같은 반경의 꽉 찬 구(shape.sphere)가 739, 껍질은 278 이므로 확실히 적어야 한다.
        CASES.add(new Case("shape.hollow_sphere", 16,
            () -> {},
            () -> GuiEditorPackets.applyShape("hsphere", "stone", 5, 0, regionCenter(16)),
            () -> {
                int solid = solidCount(MC, 16);
                return (solid >= 100 && solid <= 400)
                    ? "PASS solid=" + solid + " (shell only; solid r5 = 739)"
                    : "FAIL solid=" + solid + " (expected 100..400)";
            }, 1));

        // 9i) dir= 과 scale= — 원기둥을 동쪽으로 눕히고, 구를 세로로 세 배 늘인다(CMD-SHAPE-05, 06).
        //     dir 이 먹지 않으면 원기둥이 위로 서고, scale 이 먹지 않으면 구가 위아래 한 칸에서 끝난다.
        CASES.add(new Case("shape.dir_and_scale", 295,
            () -> {},
            () -> {
                BlockPos r = regionMin(295);
                runCommand("generate cylinder gold_block 1 6 at=" + xyz(r.add(6, 5, 12)) + " dir=east");
                runCommand("generate sphere emerald_block 1 at=" + xyz(r.add(4, 7, 4)) + " scale=1,3,1");
            },
            () -> { },
            // both shapes are jobs: checked once the queue is empty and both have blocks down
            () -> bpJobs() == 0 && serverHas(regionMin(295).add(6, 5, 12), "minecraft:gold_block")
                && serverHas(regionMin(295).add(4, 7, 4), "minecraft:emerald_block"),
            () -> {
                BlockPos c = regionMin(295).add(6, 5, 12);
                boolean lying = true;
                for (int i = 0; i < 6; i++) lying &= serverHas(c.east(i), "minecraft:gold_block");
                boolean notStanding = !serverHas(c.up(3), "minecraft:gold_block") && !serverHas(c.east(6), "minecraft:gold_block");
                BlockPos s = regionMin(295).add(4, 7, 4);
                boolean tall = serverHas(s.up(4), "minecraft:emerald_block") && serverHas(s.down(4), "minecraft:emerald_block")
                    && !serverHas(s.up(5), "minecraft:emerald_block");
                boolean notWide = !serverHas(s.east(2), "minecraft:emerald_block");
                return (lying && notStanding && tall && notWide)
                    ? "PASS the cylinder lies east (6 long) and the sphere is 9 tall, 3 wide"
                    : "FAIL lying " + lying + " notStanding " + notStanding + " tall " + tall + " notWide " + notWide;
            }, 2));

        // 9h) 토러스 — core/logic 에 있었지만 에디터에 노출돼 있지 않던 도형
        CASES.add(new Case("shape.torus", 17,
            () -> {},
            () -> GuiEditorPackets.applyShape("torus", "stone", 5, 0, regionCenter(17)),
            () -> {
                int solid = solidCount(MC, 17);
                return (solid >= 50) ? "PASS solid=" + solid
                                     : "FAIL solid=" + solid + " (expected >=50)";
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

        // 짝 케이스 — /bp system configuration physics on 이면 같은 모래가 떨어져야 한다(토글이 실제로 동작하는지).
        // 떨어진 모래는 히스토리 밖이라 확인 뒤 직접 치우고 설정도 되돌린다.
        CASES.add(new Case("physics.toggle_on_falls", 55,
            () -> {
                runCommand("system configuration physics on");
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
                runCommand("system configuration physics off");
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

        // 편집 순서 — WorldEdit 처럼 보낸 순서대로. 큰 set(1000칸) 뒤에 그 안의 작은 set(8칸)을
        //     보내면 작은 쪽이 남아야 한다. 예전엔 한 플레이어 작업이 3개까지 동시에 돌아, 먼저 끝난
        //     작은 set 을 늦게 끝난 큰 set 이 덮어썼다(금 0).
        CASES.add(new Case("edit.jobs_apply_in_order", 73,
            () -> {},
            () -> {
                BlockPos r = regionMin(73);
                runCommand("selection pos1 " + xyz(r.add(1, 1, 1)).replace(',', ' '));
                runCommand("selection pos2 " + xyz(r.add(10, 10, 10)).replace(',', ' '));
                runCommand("edit set stone");
                runCommand("selection pos1 " + xyz(r.add(4, 4, 4)).replace(',', ' '));
                runCommand("selection pos2 " + xyz(r.add(5, 5, 5)).replace(',', ' '));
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
                runCommand("edit biome set harness_no_such_biome");
                runCommand("edit biome set harness_no_such_biome");
                runCommand("edit biome set harness_no_such_biome");
                runCommand("selection pos1 " + xyz(r.add(1, 1, 1)).replace(',', ' '));
                runCommand("selection pos2 " + xyz(r.add(1, 1, 1)).replace(',', ' '));
                runCommand("edit set gold_block");
            },
            () -> isBlock(regionMin(74).add(1, 1, 1), "minecraft:gold_block")
                    ? "PASS after three failed biome commands the next edit still ran"
                    : "FAIL the edit after three failed biome commands never ran (job slots leaked)",
            1));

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
                GuiEditorPackets.op("replace", "keep(spruce_stairs)", 1, "", "oak_stairs");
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
        //     dirt>coarse_dirt; oak_stairs>keep(spruce_stairs)" 를 한 번에: 셋 다 바뀌고 계단은 동쪽 그대로.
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
                GuiEditorPackets.paletteReplace("stone>andesite; dirt>coarse_dirt; oak_stairs>keep(spruce_stairs)");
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
                runCommand("selection pos1 " + xyz(r).replace(',', ' '));
                runCommand("selection pos2 " + xyz(r.add(8, 6, 8)).replace(',', ' '));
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
                List<String> stops = List.of("gold_block", "iron_block", "diamond_block");
                GuiEditorPackets.selectPos(1, r.add(1, 1, 1));
                GuiEditorPackets.selectPos(2, r.add(3, 9, 3));
                EditCommandHelper.sendGradientCommand("y", stops, false, false);   // paint what is there
                GuiEditorPackets.selectPos(1, r.add(1, 1, 6));
                GuiEditorPackets.selectPos(2, r.add(3, 9, 8));
                EditCommandHelper.sendGradientCommand("-y", stops, false, true);   // fill, top to bottom
                GuiEditorPackets.selectPos(1, r.add(6, 1, 1));
                GuiEditorPackets.selectPos(2, r.add(10, 2, 5));
                EditCommandHelper.sendScatterCommand(List.of("poppy"), List.of(100), "grass_block");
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

                // WorldEdit 의 //deform — 아래 세 층이 돌인 7³ 선택에 deform y-=2 raw=true 를 하면 각 칸이 두 칸 아래 블록을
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
                runCommand("selection pos1 " + xyz(r.add(2, 1, 2)).replace(',', ' '));
                runCommand("selection pos2 " + xyz(r.add(8, 7, 8)).replace(',', ' '));
                runCommand("edit deform y-=2 raw=true");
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
                    ? "PASS deform y-=2 raw=true raised the stone two layers (3-5 stone, 1 empty); the deform brush lifted the top at its centre by two"
                    : "FAIL region deform " + regionDeformOk + ", brush lifted the top " + lifted;
            }, 3));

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
                runCommand("selection pos1 " + xyz(regionMin(132).add(1, 0, 5)).replace(',', ' '));
                runCommand("selection pos2 " + xyz(regionMin(132).add(6, 2, 7)).replace(',', ' '));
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

        // 9r) edit regenerate — 감사에서 마지막으로 남은 죽은 명령. 자연 지형 네 기둥의 맨 위 3칸을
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
                runCommand("selection pos1 " + xyz(a).replace(',', ' '));
                runCommand("selection pos2 " + xyz(b).replace(',', ' '));
                GuiEditorPackets.op("set", "gold_block");                 // packet: after the commands
            },
            () -> runCommand("edit regenerate"),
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

        // 9s) edit rotate <angle> [axis], edit flip [direction], box=x1,y1,z1..x2,y2,z2 & at=x,y,z
        CASES.add(new Case("edit.rotate_flip_and_box_override", 366,
            () -> {},
            () -> {
                begin();
                BlockPos r = regionMin(366);
                StringBuilder log = new StringBuilder();
                step(2, () -> {
                    HarnessCommandAudit.clearBox(r.add(0, 0, 0), r.add(10, 6, 10));
                    // 1x3x1 vertical gold pillar at (1, 1..3, 2)
                    runCommand("selection pos1 " + xyz(r.add(1, 1, 2)).replace(',', ' '));
                    runCommand("selection pos2 " + xyz(r.add(1, 3, 2)).replace(',', ' '));
                    runCommand("edit set gold_block");
                });
                stepUntil(2, 60, () -> bpJobs() == 0);
                step(2, () -> {
                    // Rotate 90 about X axis: 1x3x1 becomes 1x1x3 along Z around y=2, z=1..3
                    runCommand("edit rotate 90 x");
                });
                // the command runs on the server a tick later, so "no jobs" can hold before its job starts: wait for
                // the turned pillar itself to reach the client (or give up and report what is there)
                stepUntil(2, 100, () -> bpJobs() == 0 && isBlock(r.add(1, 2, 1), "minecraft:gold_block")
                    && isBlock(r.add(1, 2, 3), "minecraft:gold_block"));
                step(4, () -> {
                    int goldAfterRot = countOf(MC, 366, "minecraft:gold_block");
                    boolean zMid = isBlock(r.add(1, 2, 1), "minecraft:gold_block")
                        && isBlock(r.add(1, 2, 2), "minecraft:gold_block")
                        && isBlock(r.add(1, 2, 3), "minecraft:gold_block");
                    log.append("rotGold=").append(goldAfterRot).append(" rotZ=").append(zMid);
                    // Setup asymmetric block at (2, 1, 5) inside (2,1,5)..(2,1,6), look south -> flip defaults to me (Z)
                    HarnessCommandAudit.clearBox(r.add(0, 0, 0), r.add(10, 6, 10));
                    teleportLooking(r.add(2, 2, 3), 0f, 0f);
                    runCommand("selection pos1 " + xyz(r.add(2, 1, 5)).replace(',', ' '));
                    runCommand("selection pos2 " + xyz(r.add(2, 1, 5)).replace(',', ' '));
                    runCommand("edit set diamond_block");
                });
                stepUntil(2, 60, () -> bpJobs() == 0);
                step(2, () -> {
                    runCommand("selection pos1 " + xyz(r.add(2, 1, 5)).replace(',', ' '));
                    runCommand("selection pos2 " + xyz(r.add(2, 1, 6)).replace(',', ' '));
                    runCommand("edit flip");
                });
                stepUntil(2, 100, () -> bpJobs() == 0 && isBlock(r.add(2, 1, 6), "minecraft:diamond_block"));
                step(4, () -> {
                    boolean flippedOld = isBlock(r.add(2, 1, 5), "minecraft:diamond_block");
                    boolean flippedNew = isBlock(r.add(2, 1, 6), "minecraft:diamond_block");
                    log.append(" flipOld=").append(flippedOld).append(" flipNew=").append(flippedNew);
                    // Active selection stays at (2,1,5)..(2,1,6); apply box= at (5,1,5)..(6,1,6)
                    BlockPos b1 = r.add(5, 1, 5), b2 = r.add(6, 1, 6);
                    runCommand("edit set emerald_block box="
                        + b1.getX() + "," + b1.getY() + "," + b1.getZ() + ".."
                        + b2.getX() + "," + b2.getY() + "," + b2.getZ());
                });
                stepUntil(2, 60, () -> bpJobs() == 0);
                step(2, () -> {
                    BlockPos b1 = r.add(5, 1, 5), b2 = r.add(6, 1, 6);
                    runCommand("edit overlay snow box="
                        + b1.getX() + "," + b1.getY() + "," + b1.getZ() + ".."
                        + b2.getX() + "," + b2.getY() + "," + b2.getZ());
                });
                stepUntil(2, 60, () -> bpJobs() == 0);
                step(2, () -> {
                    BlockPos sAt = r.add(8, 2, 8);
                    runCommand("generate sphere obsidian 1 at=" + xyz(sAt));
                });
                stepUntil(2, 60, () -> bpJobs() == 0);
                step(2, () -> {
                    BlockPos sAt = r.add(8, 2, 8);
                    runCommand("near replace obsidian lapis_block 1 at=" + xyz(sAt));
                });
                stepUntil(2, 60, () -> bpJobs() == 0);
                step(2, () -> {
                    int emerald = countIn(new BlockPos[]{r.add(5, 1, 5), r.add(6, 1, 6)}, "minecraft:emerald_block");
                    int snow = countIn(new BlockPos[]{r.add(5, 2, 5), r.add(6, 2, 6)}, "minecraft:snow");
                    boolean lapis = isBlock(r.add(8, 2, 8), "minecraft:lapis_block");
                    boolean activeUnchanged = onServer(sv -> {
                        try {
                            Object sel = Class.forName("dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod")
                                .getMethod("getPlayerSelection", String.class).invoke(null, MC.player.getUuidAsString());
                            if (sel == null || !(Boolean) sel.getClass().getMethod("isComplete").invoke(sel)) return false;
                            Object min = sel.getClass().getMethod("getMin").invoke(sel);
                            Object max = sel.getClass().getMethod("getMax").invoke(sel);
                            return min.equals(dev.buildpali.api.world.BlockPos3i.of(
                                r.getX() + 2, r.getY() + 1, r.getZ() + 5))
                                && max.equals(dev.buildpali.api.world.BlockPos3i.of(
                                r.getX() + 2, r.getY() + 1, r.getZ() + 6));
                        } catch (Throwable t) {
                            LOGGER.warn("[EditorTest] selection probe failed: {}", t.toString());
                            return false;
                        }
                    }, false);
                    rotateFlipBoxLog = log + " emerald=" + emerald + " snow=" + snow + " lapisAt=" + lapis + " selKept=" + activeUnchanged;
                    rotateFlipBoxOk = log.toString().equals("rotGold=3 rotZ=true flipOld=false flipNew=true")
                        && emerald == 4 && snow == 4 && lapis && activeUnchanged;
                });
            },
            () -> {},
            MouseCases::run,
            () -> rotateFlipBoxOk
                ? "PASS " + rotateFlipBoxLog
                : "FAIL " + rotateFlipBoxLog, 8));

        // Edits that read the world, each issued in the same tick as the set before it: they must read after the set
        // has written (read when the command arrived, they saw the cells from before the set).
        CASES.add(new Case("edit.reads_after_earlier_edits", 379,
            () -> {},
            () -> {
                begin();
                BlockPos r = regionMin(379);
                step(2, () -> HarnessCommandAudit.clearBox(r.add(0, 0, 0), r.add(12, 8, 12)));
                step(2, () -> {
                    // extrude: a gold cell, then the cell pulled up two
                    runCommand("selection pos1 " + xyz(r.add(1, 1, 1)).replace(',', ' '));
                    runCommand("selection pos2 " + xyz(r.add(1, 1, 1)).replace(',', ' '));
                    runCommand("edit set gold_block");
                    runCommand("edit extrude 2 up");
                    // copy, then paste the copy elsewhere
                    runCommand("selection pos1 " + xyz(r.add(4, 1, 1)).replace(',', ' '));
                    runCommand("selection pos2 " + xyz(r.add(4, 1, 1)).replace(',', ' '));
                    runCommand("edit set emerald_block");
                    runCommand("clipboard copy");
                    runCommand("clipboard paste at=" + xyz(r.add(7, 1, 1)));
                    // a lapis cell, then everything above its floor removed
                    runCommand("selection pos1 " + xyz(r.add(10, 2, 1)).replace(',', ' '));
                    runCommand("selection pos2 " + xyz(r.add(10, 2, 1)).replace(',', ' '));
                    runCommand("edit set lapis_block");
                    runCommand("near remove above 1 3 at=" + xyz(r.add(10, 1, 1)));
                });
                stepUntil(2, 150, () -> bpJobs() == 0 && readsAfterEarlierOk(r));
                step(2, () -> readsAfterLog = "extruded=" + isBlock(r.add(1, 3, 1), "minecraft:gold_block")
                    + " pasted=" + isBlock(r.add(7, 1, 1), "minecraft:emerald_block")
                    + " removed=" + isBlock(r.add(10, 2, 1), "minecraft:air"));
            },
            () -> {},
            MouseCases::run,
            () -> readsAfterLog.equals("extruded=true pasted=true removed=true")
                ? "PASS " + readsAfterLog
                : "FAIL " + readsAfterLog, 8));
    }

    private static boolean readsAfterEarlierOk(BlockPos r) {
        return isBlock(r.add(1, 2, 1), "minecraft:gold_block") && isBlock(r.add(1, 3, 1), "minecraft:gold_block")
            && isBlock(r.add(7, 1, 1), "minecraft:emerald_block") && isBlock(r.add(10, 2, 1), "minecraft:air");
    }

    private static String readsAfterLog = "did not run";

    private static boolean rotateFlipBoxOk = false;
    private static String rotateFlipBoxLog = "did not run";
}

