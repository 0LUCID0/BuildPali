package dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.cases.tools;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.EditorInteractionTestHarness;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessChunks;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessFiles;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessLight;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessPlayer;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessUi;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessWorld;
import dev.buildpali.gui.integration.GenCommandHelper;
import dev.buildpali.gui.integration.GuiEditorPackets;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.EditorScreenId;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliEditorScreen;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.EditorUiSurface;
import net.minecraft.util.math.BlockPos;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.DockablePanel;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import net.minecraft.block.Blocks;
import net.minecraft.client.resource.language.I18n;
import net.minecraft.registry.Registries;
import net.minecraft.state.property.Properties;
import net.minecraft.util.math.Direction;
import java.util.List;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.EditorInteractionTestHarness.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessFiles.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessLight.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessPlayer.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessUi.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessWorld.*;
import dev.buildpali.core.logic.edit.PlatformBlockInfo;
import dev.buildpali.core.logic.shape.maze.MazeBuilder;
import dev.buildpali.gui.integration.SelectionCommandHelper;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.camera.EditorCameraManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.camera.OptimalShotDirector;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.input.ActiveToolExecutionHandler;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.input.ViewportRaycastManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.layout.ViewportBounds;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.render.MazePreview;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.SelectionShapeStore;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.BiFunction;
import java.util.function.IntPredicate;
import net.minecraft.block.BlockState;
import net.minecraft.block.LadderBlock;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.cases.tools.GenCases.*;

/**
 * Editor harness cases: maze generation in shapes, levels and masks, a preview that is the real maze, solution paths
 * and materials.
 * <p>Parts: maze shapes, seeds, doors and levels · masks and round cuts · preview matching the result and built
 * off-thread · solution paths and way picking · server tick cost, panel shot and level materials
 */
public final class GenMazeCases {
    private GenMazeCases() {}
    /** gen.maze_quarters_round_pond: gate polls, to send the teleport again every 40. */
    private static int mazeShotTeleports;

    public static void add(List<Case> CASES) {
        // 원형·사분원 미로 - 가운데 연못을 두고 네 방향에 나뭇잎(persistent) 사분원 미로. 각 사분원의 모서리가 연못을
        //     향하고(조준점 = 연못 가운데), 바깥 호에서 연못 반대쪽으로 난 입구(-e ne 등)로 들어가 중심 방을 지나
        //     연못 쪽 모서리 출구(in)로 나올 수 있어야 한다:
        //     잎 기둥은 사분원 안에만 서고, 상자 바깥 모서리(사분원 밖)의 등불은 그대로이며(원형 미로는 자기 기둥만
        //     비운다), 빈 칸은 모두 이어지고(막힌 방 없음), 중심 방까지의 걸음은 직선 거리보다 길다(벽이 길을 꺾는다).
        CASES.add(new Case("gen.maze_quarters_round_pond", 264,
            () -> {
                BlockPos c = mazeCentre();
                runCommand("selection pos1 " + xyz(c.add(-24, 0, -24)).replace(',', ' '));
                runCommand("selection pos2 " + xyz(c.add(24, 0, 24)).replace(',', ' '));
                runCommand("edit set grass_block");
                runCommand("selection pos1 " + xyz(c.add(-3, -1, -3)).replace(',', ' '));
                runCommand("selection pos2 " + xyz(c.add(3, -1, 3)).replace(',', ' '));
                runCommand("edit set sand");
                // a round pond: 5 x 5 with a 3-wide strip on each side
                int[][] water = {{-2, -2, 2, 2}, {-1, -3, 1, -3}, {-1, 3, 1, 3}, {-3, -1, -3, 1}, {3, -1, 3, 1}};
                for (int[] w : water) {
                    runCommand("selection pos1 " + xyz(c.add(w[0], 0, w[1])).replace(',', ' '));
                    runCommand("selection pos2 " + xyz(c.add(w[2], 0, w[3])).replace(',', ' '));
                    runCommand("edit set water");
                }
                // a lantern on each box's far corner: outside the quarter, so the maze must leave it
                for (int[] b : mazeBoxes()) {
                    int fx = b[4] > 0 ? b[2] : b[0], fz = b[5] > 0 ? b[3] : b[1];
                    setOne(c.add(fx, 1, fz), "lantern");
                }
            },
            () -> {
                BlockPos c = mazeCentre();
                String aim = xyz(c.add(0, 1, 0)).replace(',', ' ');
                // each quarter's way in faces away from the pond; the north-east one at a given block on its outer wall
                // (the ring there is 18-19 blocks out from the corner at (4, -3); this block's middle is 18.7 out)
                BlockPos door = c.add(19, 1, -14);
                String[] away = {door.getX() + "/" + door.getZ(), "nw", "se", "sw"};
                int[][] boxes = mazeBoxes();
                for (int i = 0; i < boxes.length; i++) {
                    int[] b = boxes[i];
                    runCommand("selection pos1 " + xyz(c.add(b[0], 1, b[1])).replace(',', ' '));
                    runCommand("selection pos2 " + xyz(c.add(b[2], 3, b[3])).replace(',', ' '));
                    // fixed seeds: unseeded quarters this small sometimes all run nearly straight (160 for 152 once)
                    runCommand("edit maze oak_leaves[persistent=true] 2 1 algo=dfs shape=quarter entrances=" + away[i] + ",in seed=" + (11 + i) + " facing=" + aim.trim().replace(' ', ','));
                }
                // the picture: the selection off the scene, the editor closed (reopened after), the player south of the
                // pond and high up, looking north and down
                runCommand("selection pos1 " + xyz(c.add(0, -40, 0)).replace(',', ' '));
                runCommand("selection pos2 " + xyz(c.add(0, -40, 0)).replace(',', ' '));
                MC.setScreen(null);
                MC.options.hudHidden = true;
                mazeShotWait = 0;
                mazeShotTeleports = 0;
                teleportLooking(c.add(0, 30, 24), 180f, 52f);
            },
            () -> { },
            () -> {
                // closing the editor puts the player where its camera was (teleportPlayerToCamera), after the teleport
                // above: sent again until the player is there (the case waited out its whole 10-minute gate before)
                BlockPos spot = mazeCentre().add(0, 30, 24);
                if (!playerNear(spot, 2.5)) {
                    if (++mazeShotTeleports % 40 == 1) teleportLooking(spot, 180f, 52f);
                    return false;
                }
                return ++mazeShotWait > 60;
            },
            () -> {
                BlockPos c = mazeCentre();
                screenshot("maze-quarters-pond.png");
                MC.options.hudHidden = false;
                MC.setScreen(new BuildPaliEditorScreen());
                StringBuilder fails = new StringBuilder(), info = new StringBuilder();
                String[] names = {"NE", "NW", "SE", "SW"};
                int[][] boxes = mazeBoxes();
                int walked = 0, straight = 0;
                for (int i = 0; i < boxes.length; i++) {
                    int[] b = boxes[i];
                    int[] walk = walkQuarter(c, b);
                    int px = b[4] > 0 ? b[0] : b[2], pz = b[5] > 0 ? b[1] : b[3];      // the pond corner
                    int fx = b[4] > 0 ? b[2] : b[0], fz = b[5] > 0 ? b[3] : b[1];      // the far corner
                    boolean cornerOpen = serverHas(c.add(px, 1, pz), "minecraft:air");
                    // the corner beside it along the pond side is still the quarter's straight wall
                    boolean sideLeaf = serverHas(c.add(px + 3 * b[4], 1, pz), "minecraft:oak_leaves");
                    boolean lantern = serverHas(c.add(fx, 1, fz), "minecraft:lantern");
                    boolean persistent = onServer(server -> {
                        var st = server.getOverworld().getBlockState(c.add(px + 3 * b[4], 2, pz));
                        return st.isOf(Blocks.OAK_LEAVES) && st.get(Properties.PERSISTENT);
                    }, false);
                    info.append(' ').append(names[i]).append(" leaves ").append(walk[0]).append(" sealed ").append(walk[1])
                        .append(" steps ").append(walk[2]).append('/').append(walk[3]);
                    if (walk[0] < 100) fails.append(' ').append(names[i]).append(": only ").append(walk[0]).append(" leaf columns");
                    if (walk[1] != 0) fails.append(' ').append(names[i]).append(": ").append(walk[1]).append(" open cells walled off");
                    if (walk[2] < 0) fails.append(' ').append(names[i]).append(": no way through to the pond corner");
                    else { walked += walk[2]; straight += walk[3]; }
                    if (!cornerOpen) fails.append(' ').append(names[i]).append(": the pond corner is not open (in missing or wrong way round)");
                    if (!sideLeaf) fails.append(' ').append(names[i]).append(": the straight wall along the pond is missing");
                    if (!lantern) fails.append(' ').append(names[i]).append(": the far-corner lantern was cleared");
                    if (!persistent) fails.append(' ').append(names[i]).append(": leaves not persistent");
                }
                // the walls bend the way: one quarter's random entrance can sit near the straight line, all four cannot
                if (walked <= straight + 8) fails.append(" no detour: ").append(walked).append(" steps for ").append(straight).append(" straight");
                // a lane in a snowy biome freezes some of the pond: ice counts as pond
                BlockPos[] pondBox = {c.add(-3, 0, -3), c.add(3, 0, 3)};
                int pond = countIn(pondBox, "minecraft:water") + countIn(pondBox, "minecraft:ice");
                // the north-east way in opened at the block asked for, with outer wall still standing to either side of it
                BlockPos door = c.add(19, 1, -14);
                if (!serverHas(door, "minecraft:air")) fails.append(" NE: the block asked for (").append(xyz(door)).append(") is not open");
                if (!serverHas(c.add(7, 1, -22), "minecraft:oak_leaves"))   // the same outer wall, in its first cell
                    fails.append(" NE: the outer wall far from the door is open too");
                if (pond != 37) fails.append(" pond ").append(pond).append("/37 water or ice");
                mazeReport = info.toString().trim();
                return fails.length() == 0
                    ? "PASS four leaf quarter mazes face the pond; in from the far side, out at the pond corner by a detour; every open cell joins;" + info
                    : "FAIL" + fails + " |" + info;
            }, 17));

        // 선택 영역 모양 미로 - 원기둥 선택(sel cyl)에서 상자 미로를 만들면 원기둥 모양을 따른다: 벽은 모두 원기둥 안,
        //     상자 모서리(원기둥 밖)의 등불은 그대로(상자 전체를 비우지 않음), 안쪽 빈 칸은 모두 바깥과 이어지고,
        //     원기둥 가장자리가 열린 곳은 -e n 으로 연 북쪽 입구뿐이다.
        CASES.add(new Case("gen.maze_in_cylinder_selection", 282,
            () -> {
                BlockPos c = cylMazeCentre();
                runCommand("selection wand mode cuboid");
                runCommand("selection pos1 " + xyz(c.add(-18, 0, -18)).replace(',', ' '));
                runCommand("selection pos2 " + xyz(c.add(18, 0, 18)).replace(',', ' '));
                runCommand("edit set grass_block");
                setOne(c.add(-17, 1, -17), "lantern");   // a box corner outside the cylinder
            },
            () -> {
                BlockPos c = cylMazeCentre();
                runCommand("selection cylinder " + CYL_R + " 3 at=" + xyz(c.up()));
                runCommand("edit maze stone 2 1 entrances=n");
            },
            () -> {
                BlockPos c = cylMazeCentre();
                int[] w = walkCylinder(c);
                boolean lantern = serverHas(c.add(-17, 1, -17), "minecraft:lantern");
                String info = "stone in " + w[4] + " out " + w[0] + ", sealed " + w[1] + ", maze reached via north " + w[2] + " via south " + w[3];
                StringBuilder fails = new StringBuilder();
                if (w[4] < 150) fails.append(" too little maze");
                if (w[0] != 0) fails.append(" walls outside the cylinder");
                if (w[1] != 0) fails.append(" open cells walled off");
                if (w[2] == 0) fails.append(" no way in on the north side");
                if (w[3] != 0) fails.append(" a way in on the south side (the edge should be closed there)");
                if (!lantern) fails.append(" the box corner outside the cylinder was cleared");
                return fails.length() == 0
                    ? "PASS the maze follows the cylinder: walls only inside, one way in on the north, every cell reached; " + info
                    : "FAIL" + fails + " | " + info;
            }, 5));

        // 입체 미로 - 21x9x21 상자에 -l 3: 층마다 높이 3(걸을 두 칸 + 위층 바닥), 층 사이는 비계 기둥. 바닥 판은 구멍(비계)
        //     말고는 막혀 있고, 비계는 아래층 바닥부터 구멍까지 서 있으며(떨어지지 않음), 남쪽 입구로 들어가 세 층의 설 수
        //     있는 곳 모두에 닿는다. 대조: 오르내리지 않으면 위층에는 하나도 닿지 않는다.
        CASES.add(new Case("gen.maze_three_levels", 294,
            () -> {
                BlockPos m = levelMazeMin();
                runCommand("selection wand mode cuboid");
                runCommand("selection pos1 " + xyz(m.add(-2, -1, -2)).replace(',', ' '));
                runCommand("selection pos2 " + xyz(m.add(22, -1, 22)).replace(',', ' '));
                runCommand("edit set grass_block");
            },
            () -> {
                BlockPos m = levelMazeMin();
                runCommand("selection pos1 " + xyz(m).replace(',', ' '));
                runCommand("selection pos2 " + xyz(m.add(20, 8, 20)).replace(',', ' '));
                runCommand("edit maze stone_bricks 2 1 levels=3 entrances=s");
            },
            () -> {
                int[] w = walkLevels(levelMazeMin());
                String info = "spots " + w[2] + ", unreached " + w[3] + ", upper reached without climbing " + w[4]
                    + ", scaffolding " + w[5] + ", open slab " + w[0] + ", short scaffolding " + w[1];
                StringBuilder fails = new StringBuilder();
                if (w[5] < 6) fails.append(" too little scaffolding");
                if (w[0] != 0) fails.append(" holes in a slab with no scaffolding");
                if (w[1] != 0) fails.append(" scaffolding not reaching its floor (fell?)");
                if (w[2] < 200) fails.append(" too few spots");
                if (w[3] != 0) fails.append(" spots not reached");
                if (w[4] != 0) fails.append(" upper levels reached without climbing");
                return fails.length() == 0
                    ? "PASS three levels joined by scaffolding: every spot on every level reached from the south door, none upstairs without climbing; " + info
                    : "FAIL" + fails + " | " + info;
            }, 4));

        // 미로 시드와 문 너비 - 같은 명령에 같은 시드(-r 42)면 같은 미로, 다른 시드(-r 43)면 다른 미로(대조).
        //     -w 3 이면 북쪽 입구가 정확히 3칸 열린다(나머지 북쪽 벽은 막힘).
        CASES.add(new Case("gen.maze_seed_and_doors", 306,
            () -> {
                runCommand("selection wand mode cuboid");
                runCommand("selection pos1 " + xyz(regionMin(306)).replace(',', ' '));
                runCommand("selection pos2 " + xyz(regionMin(308).add(16, 0, 16)).replace(',', ' '));
                runCommand("edit set grass_block");
            },
            () -> {
                int[] regions = {306, 307, 308};
                String[] seeds = {"42", "42", "43"};
                for (int i = 0; i < 3; i++) {
                    BlockPos m = regionMin(regions[i]).add(1, 1, 1);
                    runCommand("selection pos1 " + xyz(m).replace(',', ' '));
                    runCommand("selection pos2 " + xyz(m.add(12, 2, 12)).replace(',', ' '));
                    runCommand("edit maze stone 3 1 width=3 entrances=n seed=" + seeds[i]);
                }
            },
            () -> {
                String a = mazePattern(regionMin(306).add(1, 1, 1));
                String b = mazePattern(regionMin(307).add(1, 1, 1));
                String c = mazePattern(regionMin(308).add(1, 1, 1));
                String north = a.isEmpty() ? "" : a.substring(0, 13);
                int open = 0, runs = 0;
                for (int x = 0; x < 13; x++) {
                    if (north.charAt(x) == '.') { open++; if (x == 0 || north.charAt(x - 1) != '.') runs++; }
                }
                StringBuilder fails = new StringBuilder();
                if (a.isEmpty() || a.indexOf('#') < 0) fails.append(" no maze");
                if (!a.equals(b)) fails.append(" the same seed gave another maze");
                if (a.equals(c)) fails.append(" another seed gave the same maze");
                if (open != 3 || runs != 1) fails.append(" north edge ").append(north).append(" (want one gap 3 wide)");
                return fails.length() == 0
                    ? "PASS seed 42 twice gives the same maze, 43 another; the north way in is 3 wide; north edge " + north
                    : "FAIL" + fails;
            }, 6));

        // 마스크 아래 미로 - 가운데 돌기둥(3x3x3)이 있는 두 상자에 마스크 "air"(공기만 바꿈)로 미로. 미로는 마스크가 허락한 곳에
        //     맞춰져 기둥을 피하고, 기둥은 그대로이며, 입구 없이(-e 0) 만든 쪽은 바깥에서 미로 안으로 하나도 못 들어간다
        //     (마스크가 벽을 빼서 생긴 틈이 없음). 대조: 남쪽 입구(-e s)를 낸 쪽은 들어간다.
        CASES.add(new Case("gen.maze_under_mask", 309,
            () -> {
                runCommand("selection wand mode cuboid");
                runCommand("mask set none");
                runCommand("selection pos1 " + xyz(regionMin(309)).replace(',', ' '));
                runCommand("selection pos2 " + xyz(regionMin(310).add(22, 0, 22)).replace(',', ' '));
                runCommand("edit set grass_block");
                for (int r : new int[]{309, 310}) {
                    BlockPos m = regionMin(r).add(1, 1, 1);
                    runCommand("selection pos1 " + xyz(m.add(9, 0, 9)).replace(',', ' '));
                    runCommand("selection pos2 " + xyz(m.add(11, 2, 11)).replace(',', ' '));
                    runCommand("edit set stone");
                }
            },
            () -> {
                runCommand("mask set air");
                String[] ways = {"0", "s"};
                int[] regions = {309, 310};
                for (int i = 0; i < 2; i++) {
                    BlockPos m = regionMin(regions[i]).add(1, 1, 1);
                    runCommand("selection pos1 " + xyz(m).replace(',', ' '));
                    runCommand("selection pos2 " + xyz(m.add(20, 2, 20)).replace(',', ' '));
                    runCommand("edit maze stone_bricks 3 1 entrances=" + ways[i] + " seed=5");
                }
                runCommand("mask set none");
            },
            () -> {
                int[] closed = maskMazeWalk(regionMin(309).add(1, 1, 1));
                int[] open = maskMazeWalk(regionMin(310).add(1, 1, 1));
                String info = "closed: reached " + closed[0] + "/" + closed[1] + " pillar " + closed[2]
                    + "; open: reached " + open[0] + "/" + open[1] + " pillar " + open[2];
                StringBuilder fails = new StringBuilder();
                if (closed[1] < 50 || open[1] < 50) fails.append(" too little maze");
                if (closed[0] != 0) fails.append(" the closed maze leaks");
                if (open[0] == 0) fails.append(" the open maze cannot be entered");
                if (closed[2] != 27 || open[2] != 27) fails.append(" the pillar was touched");
                return fails.length() == 0
                    ? "PASS under the mask the maze fits round the pillar: closed is sealed, open is entered, pillar whole; " + info
                    : "FAIL" + fails + " | " + info;
            }, 7));

        // 미로 미리보기 = 결과 - 패널 설정으로 미리보기를 먼저 만들고(서버와 같은 빌더, 같은 시드), 같은 설정으로 생성
        //     버튼의 명령을 보낸 뒤 미리보기의 모든 칸(벽 재질, 비계)이 세계와 같아야 한다. 상자 미로(prim)와 2층 원형 미로.
        //     대조: 다른 시드의 미리보기는 세계와 다르다.
        CASES.add(new Case("gen.maze_preview_is_the_maze", 312,
            () -> {
                runCommand("selection wand mode cuboid");
                runCommand("mask set none");
                runCommand("selection pos1 " + xyz(regionMin(312)).replace(',', ' '));
                runCommand("selection pos2 " + xyz(regionMin(313).add(22, 0, 22)).replace(',', ' '));
                runCommand("edit set grass_block");
            },
            () -> {
                Object[][] runs = {{312, "rect", 1, 2}, {313, "circle", 2, 5}};
                for (Object[] r : runs) {
                    int region = (Integer) r[0];
                    BlockPos min = regionMin(region).add(1, 1, 1), max = min.add(20, (Integer) r[3], 20);
                    previewSettings((String) r[1], (Integer) r[2], "778");
                    mazePreviewsOther.put(region, MazePreview.cells(min, max, null));
                    previewSettings((String) r[1], (Integer) r[2], "777");
                    mazePreviews.put(region, MazePreview.cells(min, max, null));
                    runCommand("selection pos1 " + xyz(min).replace(',', ' '));
                    runCommand("selection pos2 " + xyz(max).replace(',', ' '));
                    // the Generate button's own command line, run in order after the selection (its packet path can
                    // overtake the selection commands)
                    runCommand(GenCommandHelper.mazeCommand(MazePreview.settings.material,
                        MazePreview.settings.room,
                        MazePreview.settings.wall,
                        MazePreview.options()));
                }
                previewSettings("rect", 1, "");
                MazePreview.settings.material = null;   // back to the shared material
            },
            () -> {
                StringBuilder info = new StringBuilder(), fails = new StringBuilder();
                for (int region : new int[]{312, 313}) {
                    BlockPos min = regionMin(region).add(1, 1, 1);
                    var cells = mazePreviews.get(region);
                    var other = mazePreviewsOther.get(region);
                    if (cells == null || other == null) { fails.append(" region ").append(region).append(": no preview"); continue; }
                    int[] same = previewAgainstWorld(min, cells), diff = previewAgainstWorld(min, other);
                    long scaffold = cells.values().stream().filter(st -> st.isOf(Blocks.SCAFFOLDING)).count();
                    info.append(" ").append(region).append(": ").append(same[0]).append("/").append(same[1])
                        .append(" off (scaffolding ").append(scaffold).append("), other seed ").append(diff[0]).append("/").append(diff[1]).append(" off;");
                    if (same[1] < 50) fails.append(" region ").append(region).append(": preview too small");
                    if (same[0] != 0) fails.append(" region ").append(region).append(": the maze differs from its preview");
                    if (diff[0] == 0) fails.append(" region ").append(region).append(": another seed's preview matches too");
                    if (region == 313 && scaffold == 0) fails.append(" no scaffolding in the 2-level preview");
                }
                return fails.length() == 0 ? "PASS each maze is its preview, cell for cell;" + info : "FAIL" + fails + " |" + info;
            }, 5));

        // 어려운 입체 미로 - 21x9x21 상자에 -d hard -c ladder -g gold_block -e s,top:n. 사다리는 모두 동쪽을 보고 서쪽
        //     돌벽돌에 붙어 있고, 금 블록(목표)이 하나, 맨 위층 북쪽 벽이 뚫려 있으며, 세 층의 설 수 있는 곳 모두 남쪽 입구에서
        //     사다리로 닿는다. 대조: 오르내리지 않으면 위층에는 하나도 닿지 않는다.
        CASES.add(new Case("gen.maze_hard_ladders_goal", 318,
            () -> {
                BlockPos m = regionMin(318).add(1, 1, 1);
                runCommand("selection wand mode cuboid");
                runCommand("mask set none");
                runCommand("selection pos1 " + xyz(m.add(-2, -1, -2)).replace(',', ' '));
                runCommand("selection pos2 " + xyz(m.add(22, -1, 22)).replace(',', ' '));
                runCommand("edit set grass_block");
            },
            () -> {
                BlockPos m = regionMin(318).add(1, 1, 1);
                runCommand("selection pos1 " + xyz(m).replace(',', ' '));
                runCommand("selection pos2 " + xyz(m.add(20, 8, 20)).replace(',', ' '));
                runCommand("edit maze stone_bricks 2 1 levels=3 difficulty=hard climb=ladder goal=gold_block entrances=s,top:n seed=9");
            },
            () -> {
                BlockPos m = regionMin(318).add(1, 1, 1);
                int[] w = walkLevels(m);
                int[] lg = laddersAndGoal(m);
                String info = "spots " + w[2] + ", unreached " + w[3] + ", upper without climbing " + w[4] + ", ladders " + lg[0]
                    + " (loose " + lg[1] + "), gold " + lg[2] + ", top north gap " + lg[3] + ", open slab " + w[0];
                StringBuilder fails = new StringBuilder();
                // hard is 1% ways up: one per level boundary; a room whose west wall is all doorway takes scaffolding
                // instead, so at least one whole ladder column (3 high)
                if (lg[0] < 3 || lg[0] % 3 != 0) fails.append(" want whole ladder columns");
                if (lg[1] != 0) fails.append(" ladders not against a wall facing east");
                if (lg[2] != 1) fails.append(" want one goal block");
                if (lg[3] < 1) fails.append(" no way in on the top level's north side");
                if (w[0] != 0) fails.append(" holes in a slab");
                if (w[3] != 0) fails.append(" spots not reached");
                if (w[4] != 0) fails.append(" upper levels reached without climbing");
                return fails.length() == 0 ? "PASS a hard 3-level maze climbed by ladders, a goal and a top way in; " + info : "FAIL" + fails + " | " + info;
            }, 4));

        // 미로 도구 사진 - 왼쪽 도구 줄의 미로 도구를 들고(설정은 도구 칸, 미리보기는 선택 영역 위) 찍는다. 패널이 넘치거나
        //     겹치는지 눈으로 보는 용도이고, 미리보기가 그려졌는지만 확인한다.
        CASES.add(new Case("bench.maze_panel_shot", 330,
            () -> {
                BlockPos m = regionMin(330).add(1, 1, 1);
                runCommand("selection wand mode cuboid");
                runCommand("selection pos1 " + xyz(m).replace(',', ' '));
                runCommand("selection pos2 " + xyz(m.add(16, 2, 16)).replace(',', ' '));
                teleportLooking(m.add(8, 14, 26), 180f, 40f);
            },
            () -> {
                // a 1920 x 1080 window (a usual screen; the harness's own is small), the groups folded
                mazeShotSize = new int[]{MC.getWindow().getWidth(), MC.getWindow().getHeight()};
                MC.getWindow().setWindowedSize(1920, 1080);
                invokeAction("maze.section.-1");
                // the maze tool in hand: its options in the tool column, its preview on the selection
                MazePreview.settings.levels = 1;
                MazePreview.settings.on = true;
                EditorState.get().activateMazeTool();
                openScreen(EditorScreenId.QUICK_MAZE.id);
                // the editor's own camera too, looking at the selection
                EditorCameraManager.setView(
                    Vec3d.ofCenter(regionMin(330).add(9, 15, 27)), 180f, 40f);
                mazeShotWait = 0;
            },
            () -> {
                // folded first, then the biggest group (ways in, goal, path) open for the second picture
                screenshot("maze-panel.png");
                invokeAction("maze.section.2");
                openScreen(EditorScreenId.QUICK_MAZE.id);
            },
            () -> playerNear(regionMin(330).add(9, 15, 27), 2.5) && ++mazeShotWait > 60,
            () -> {
                screenshot("maze-panel-details.png");
                invokeAction("maze.section.-1");
                if (mazeShotSize != null) MC.getWindow().setWindowedSize(mazeShotSize[0], mazeShotSize[1]);
                int drawn = MazePreview.drawn();
                EditorState.get().deactivateActiveTool();
                MazePreview.settings.seed = "";
                return drawn > 0 ? "PASS maze tool shots at 1920x1080 (maze-panel.png folded, maze-panel-details.png with the ways group open), preview drew " + drawn + " cells"
                    : "FAIL the preview drew nothing (" + drawn + ", " + MazePreview.refusal() + ")";
            }, 2));

        // 패턴 재질 미로 - 모든 도구가 쓰는 재질처럼 벽도 패턴: 50%stone,50%andesite 로 만들면 벽은 돌과 안산암만이고
        //     각각 30~70%, 남쪽 입구로 미로 안 모든 칸에 닿는다(벽이 패턴이어도 막힌 곳은 막힘). 미리보기도 같은 섞임을 보인다.
        CASES.add(new Case("gen.maze_pattern_walls", 336,
            () -> {
                runCommand("selection wand mode cuboid");
                runCommand("mask set none");
                runCommand("selection pos1 " + xyz(regionMin(336)).replace(',', ' '));
                runCommand("selection pos2 " + xyz(regionMin(336).add(22, 0, 22)).replace(',', ' '));
                runCommand("edit set grass_block");
            },
            () -> {
                BlockPos m = regionMin(336).add(1, 1, 1);
                runCommand("selection pos1 " + xyz(m).replace(',', ' '));
                runCommand("selection pos2 " + xyz(m.add(20, 2, 20)).replace(',', ' '));
                runCommand("edit maze weight(50,stone),weight(50,andesite) 2 1 entrances=s seed=3");
            },
            () -> {
                int[] c = patternMazeCounts(regionMin(336).add(1, 1, 1));
                // the preview of the same material shows both blocks
                MazePreview.settings.material = "weight(50,stone),weight(50,andesite)";
                BlockPos m = regionMin(336).add(1, 1, 1);
                var cells = MazePreview.cells(m, m.add(20, 2, 20), null);
                MazePreview.settings.material = null;
                long pStone = cells == null ? 0 : cells.values().stream().filter(st -> st.isOf(Blocks.STONE)).count();
                long pAndesite = cells == null ? 0 : cells.values().stream().filter(st -> st.isOf(Blocks.ANDESITE)).count();
                int walls = c[0] + c[1];
                String info = "stone " + c[0] + ", andesite " + c[1] + ", other " + c[2] + ", reached " + c[3] + "/" + c[4]
                    + "; preview stone " + pStone + ", andesite " + pAndesite;
                StringBuilder fails = new StringBuilder();
                if (walls < 100) fails.append(" too few walls");
                if (c[2] != 0) fails.append(" other blocks in the walls");
                if (walls > 0 && (c[0] < walls * 0.3 || c[1] < walls * 0.3)) fails.append(" the mix is off");
                if (c[3] != c[4] || c[4] < 50) fails.append(" not every maze spot reached from the way in");
                if (pStone == 0 || pAndesite == 0) fails.append(" the preview does not show the mix");
                return fails.length() == 0 ? "PASS the walls take the pattern; " + info : "FAIL" + fails + " | " + info;
            }, 4));

        // 마스크에 잘린 원형 미로 - 가운데 돌기둥(3x3x3)이 있는 두 상자에 마스크 "air"로 원형 미로. 전에는 거절했지만 이제
        //     잘린 방을 빼고 만든다: 기둥은 그대로, 입구 없이(-e 0) 만든 쪽은 바깥에서 하나도 못 들어가고(빠진 방 둘레에도 벽),
        //     대조로 남쪽 입구(-e s)를 낸 쪽은 들어간다.
        CASES.add(new Case("gen.maze_round_cut_by_mask", 340,
            () -> {
                runCommand("selection wand mode cuboid");
                runCommand("mask set none");
                runCommand("selection pos1 " + xyz(regionMin(340)).replace(',', ' '));
                runCommand("selection pos2 " + xyz(regionMin(341).add(22, 0, 22)).replace(',', ' '));
                runCommand("edit set grass_block");
                for (int r : new int[]{340, 341}) {
                    BlockPos m = regionMin(r).add(1, 1, 1);
                    runCommand("selection pos1 " + xyz(m.add(9, 0, 9)).replace(',', ' '));
                    runCommand("selection pos2 " + xyz(m.add(11, 2, 11)).replace(',', ' '));
                    runCommand("edit set stone");
                }
            },
            () -> {
                runCommand("mask set air");
                String[] ways = {"0", "s"};
                int[] regions = {340, 341};
                for (int i = 0; i < 2; i++) {
                    BlockPos m = regionMin(regions[i]).add(1, 1, 1);
                    runCommand("selection pos1 " + xyz(m).replace(',', ' '));
                    runCommand("selection pos2 " + xyz(m.add(20, 2, 20)).replace(',', ' '));
                    runCommand("edit maze stone_bricks 2 1 shape=circle entrances=" + ways[i] + " seed=5");
                }
                runCommand("mask set none");
            },
            () -> {
                int[] closed = maskMazeWalk(regionMin(340).add(1, 1, 1));
                int[] open = maskMazeWalk(regionMin(341).add(1, 1, 1));
                String info = "closed: reached " + closed[0] + "/" + closed[1] + " pillar " + closed[2]
                    + "; open: reached " + open[0] + "/" + open[1] + " pillar " + open[2];
                StringBuilder fails = new StringBuilder();
                if (closed[1] < 30 || open[1] < 30) fails.append(" too little maze (refused?)");
                if (closed[0] != 0) fails.append(" the closed maze leaks");
                if (open[0] == 0) fails.append(" the open maze cannot be entered");
                if (closed[2] != 27 || open[2] != 27) fails.append(" the pillar was touched");
                return fails.length() == 0
                    ? "PASS the round maze leaves the cut rooms out: closed is sealed, open is entered, pillar whole; " + info
                    : "FAIL" + fails + " | " + info;
            }, 7));

        // 선택 모양을 따르는 미리보기 - 반지름 10 원기둥 선택에 상자 미로(원기둥 모양을 따름). 서버가 보낸 선택 모양으로
        //     미리보기를 만들고(같은 빌더), 생성한 세계와 칸마다 같아야 한다. 대조: 선택 모양을 모르는 미리보기(상자 기준)는
        //     세계와 다르다. (같은 폭의 원기둥에 원형 미로는 이미 다 들어가서 모양이 아무것도 바꾸지 않아 대조가 안 됨)
        CASES.add(new Case("gen.maze_preview_cut_shape", 342,
            () -> {
                BlockPos c = regionMin(342).add(11, 1, 11);
                runCommand("selection wand mode cuboid");
                runCommand("mask set none");
                runCommand("selection pos1 " + xyz(c.add(-11, -1, -11)).replace(',', ' '));
                runCommand("selection pos2 " + xyz(c.add(11, -1, 11)).replace(',', ' '));
                runCommand("edit set grass_block");
                runCommand("selection cylinder 10 3 at=" + xyz(c));
            },
            () -> {
                BlockPos c = regionMin(342).add(11, 1, 11);
                BlockPos min = c.add(-10, 0, -10), max = c.add(10, 2, 10);
                var sr = SelectionShapeStore.region();
                int shapeCount = 0;
                if (sr != null) {
                    for (var ignored : sr.positions()) shapeCount++;
                }
                mazeShapeKnown = shapeCount;
                previewSettings("rect", 1, "901");
                MazePreview.useShape = false;
                mazePreviewsOther.put(342, MazePreview.cells(min, max, null));
                MazePreview.useShape = true;
                mazePreviews.put(342, MazePreview.cells(min, max, null));
                runCommand(GenCommandHelper.mazeCommand(MazePreview.settings.material, MazePreview.settings.room, MazePreview.settings.wall, MazePreview.options()));
                previewSettings("rect", 1, "");
                MazePreview.settings.material = null;
            },
            () -> {
                BlockPos min = regionMin(342).add(1, 1, 1);
                var cells = mazePreviews.get(342);
                var box = mazePreviewsOther.get(342);
                if (cells == null || box == null) return "FAIL no preview (shape blocks " + mazeShapeKnown + ")";
                int[] same = previewAgainstWorld(min, cells), diff = previewAgainstWorld(min, box);
                String info = "shape blocks " + mazeShapeKnown + "; preview " + same[0] + "/" + same[1] + " off, box-only preview "
                    + diff[0] + "/" + diff[1] + " off";
                StringBuilder fails = new StringBuilder();
                if (mazeShapeKnown == 0) fails.append(" the client had no selection shape");
                if (same[1] < 50) fails.append(" preview too small");
                if (same[0] != 0) fails.append(" the maze differs from its preview");
                if (diff[0] == 0) fails.append(" the box-only preview matches too (the shape changed nothing)");
                return fails.length() == 0 ? "PASS the preview follows the cylinder selection, cell for cell; " + info : "FAIL" + fails + " | " + info;
            }, 3));

        // 정답 길 - 21x3x21 상자에 -g gold_block -p red_carpet -e s. 빨간 카펫이 금 블록 옆에서 시작해 끊김 없이(옆으로 한 칸씩)
        //     남쪽 입구 줄까지 이어진다. 대조: 입구 없이(-e 0) 만들면 카펫이 하나도 없다(금 블록은 있다).
        CASES.add(new Case("gen.maze_solution_path", 344,
            () -> {
                runCommand("selection wand mode cuboid");
                runCommand("mask set none");
                runCommand("selection pos1 " + xyz(regionMin(344)).replace(',', ' '));
                runCommand("selection pos2 " + xyz(regionMin(345).add(22, 0, 22)).replace(',', ' '));
                runCommand("edit set grass_block");
            },
            () -> {
                String[] ways = {"s", "0"};
                int[] regions = {344, 345};
                for (int i = 0; i < 2; i++) {
                    BlockPos m = regionMin(regions[i]).add(1, 1, 1);
                    runCommand("selection pos1 " + xyz(m).replace(',', ' '));
                    runCommand("selection pos2 " + xyz(m.add(20, 2, 20)).replace(',', ' '));
                    runCommand("edit maze stone_bricks 3 1 goal=gold_block path=red_carpet entrances=" + ways[i] + " seed=9");
                }
            },
            () -> {
                int[] open = pathWalk(regionMin(344).add(1, 1, 1));
                int[] closed = pathWalk(regionMin(345).add(1, 1, 1));
                String info = "open: carpets " + open[0] + ", joined to the goal " + open[1] + ", on the south row " + open[2]
                    + ", gold " + open[3] + "; closed: carpets " + closed[0] + ", gold " + closed[3];
                StringBuilder fails = new StringBuilder();
                if (open[3] != 1 || closed[3] != 1) fails.append(" not one gold block each");
                if (open[0] < 8) fails.append(" too short a path");
                if (open[1] != open[0]) fails.append(" the path is broken");
                if (open[2] == 0) fails.append(" the path does not reach the way in");
                if (closed[0] != 0) fails.append(" a closed maze got a path");
                // how high a path block stands, as the server's warning and the panel's note read it
                double[] h = onServer(server -> new double[]{
                    PlatformBlockInfo.get().collisionHeight("minecraft:red_carpet"),
                    PlatformBlockInfo.get().collisionHeight("minecraft:stone"),
                    PlatformBlockInfo.get().collisionHeight("minecraft:poppy")}, new double[]{-1, -1, -1});
                double carpetHere = MazePreview.pathHeight("red_carpet"), stoneHere = MazePreview.pathHeight("stone");
                info += String.format(Locale.ROOT, "; heights carpet %.4f stone %.1f poppy %.1f (panel %.4f, %.1f)",
                    h[0], h[1], h[2], carpetHere, stoneHere);
                if (!(h[0] > 0 && h[0] <= 0.2 && h[1] == 1.0 && h[2] == 0.0 && carpetHere == h[0] && stoneHere == h[1])) {
                    fails.append(" path block heights off");
                }
                return fails.length() == 0 ? "PASS the carpet runs from the goal to the way in; " + info : "FAIL" + fails + " | " + info;
            }, 4));

        // 입체 정답 길 - 21x9x21 상자, 3층, -g gold_block -p red_carpet -e s. 카펫·비계·금 블록을 위아래 옆으로 이어 보면
        //     카펫이 모두 금 블록에 닿고, 카펫이 두 층 이상에 있으며, 1층 남쪽 줄에 카펫이 있다. 대조: -p 없이 같은 시드면
        //     카펫이 없다.
        CASES.add(new Case("gen.maze_solution_path_levels", 347,
            () -> {
                runCommand("selection wand mode cuboid");
                runCommand("mask set none");
                runCommand("selection pos1 " + xyz(regionMin(347)).replace(',', ' '));
                runCommand("selection pos2 " + xyz(regionMin(348).add(22, 0, 22)).replace(',', ' '));
                runCommand("edit set grass_block");
            },
            () -> {
                String[] path = {" path=red_carpet", ""};
                int[] regions = {347, 348};
                for (int i = 0; i < 2; i++) {
                    BlockPos m = regionMin(regions[i]).add(1, 1, 1);
                    runCommand("selection pos1 " + xyz(m).replace(',', ' '));
                    runCommand("selection pos2 " + xyz(m.add(20, 8, 20)).replace(',', ' '));
                    runCommand("edit maze stone_bricks 3 1 levels=3 up=5 goal=gold_block entrances=s seed=21" + path[i]);
                }
            },
            () -> {
                int[] with = pathWalk3d(regionMin(347).add(1, 1, 1));
                int[] without = pathWalk3d(regionMin(348).add(1, 1, 1));
                String info = "carpets " + with[0] + ", joined to the goal " + with[1] + ", layers " + with[2] + ", south row " + with[3]
                    + ", gold " + with[4] + "; without -p: carpets " + without[0] + ", gold " + without[4];
                StringBuilder fails = new StringBuilder();
                if (with[4] != 1 || without[4] != 1) fails.append(" not one gold block each");
                if (with[0] < 8) fails.append(" too short a path");
                if (with[1] != with[0]) fails.append(" the path is broken");
                if (with[2] < 2) fails.append(" the path stays on one level");
                if (with[3] == 0) fails.append(" the path does not reach the ground's way in");
                if (without[0] != 0) fails.append(" carpets without -p");
                return fails.length() == 0 ? "PASS the carpet climbs from the goal down to the way in; " + info : "FAIL" + fails + " | " + info;
            }, 4));

        // 미리보기는 렌더 스레드 밖에서 - 150x3x150 선택에 어려운 원형 미로(가장 무거운 미리보기). 미로 계산은 수십 ms가
        //     걸리지만 렌더 한 번이 20 ms를 넘는 프레임은 많아야 하나다(계산과 그림 준비는 다른 스레드, GPU에는 1500블록씩).
        //     너무 넓은 선택이면 도구 칸에 그 이유가 나온다. 선택만 하고 세계는 바꾸지 않는다.
        CASES.add(new Case("gen.maze_preview_off_thread", 349,
            () -> {
                BlockPos m = regionMin(349).add(1, 1, 1);
                runCommand("selection wand mode cuboid");
                runCommand("selection pos1 " + xyz(m).replace(',', ' '));
                runCommand("selection pos2 " + xyz(m.add(149, 2, 149)).replace(',', ' '));
                teleportLooking(m.add(75, 40, 160), 180f, 40f);
            },
            () -> {
                mazeOffThreadSaved = new Object[]{MazePreview.settings.shape, MazePreview.settings.difficulty, MazePreview.settings.room, MazePreview.settings.on, MazePreview.settings.seed};
                MazePreview.settings.shape = "circle";
                MazePreview.settings.difficulty = "hard";
                MazePreview.settings.room = 2;
                MazePreview.settings.on = true;
                MazePreview.settings.seed = "55";
                MazePreview.slowestRenderNanos = 0;
                MazePreview.slowestUploadNanos = 0;
                MazePreview.slowestOtherNanos = 0;
                MazePreview.slowFrames = 0;
                MazePreview.slowFrameNanos = (long) (20_000_000L * EditorInteractionTestHarness.perfScale());
                MazePreview.lastBuildNanos = 0;
                EditorState.get().activateMazeTool();
                mazeShotWait = 0;
            },
            () -> { },
            () -> MazePreview.drawn() > 0 && MazePreview.lastBuildNanos > 0 && ++mazeShotWait > 20,
            () -> {
                long build = MazePreview.lastBuildNanos / 1_000_000, render = MazePreview.slowestRenderNanos / 1_000_000;
                long slowMs = MazePreview.slowFrameNanos / 1_000_000;
                MazePreview.slowFrameNanos = 20_000_000L;
                int drawn = MazePreview.drawn();
                // a selection too wide for a preview: the panel says so (control: the note before was not that)
                String before = MazePreview.notice();
                BlockPos m0 = regionMin(349).add(1, 1, 1);
                var none = MazePreview.cells(m0, m0.add(449, 2, 449), null);
                String after = MazePreview.notice();
                String tooBig = Text.translatable("gui.panel.gen.maze_note_too_big", "400", "400").getString();
                EditorState.get().deactivateActiveTool();
                Object[] o = mazeOffThreadSaved;
                MazePreview.settings.shape = (String) o[0];
                MazePreview.settings.difficulty = (String) o[1];
                MazePreview.settings.room = (Integer) o[2];
                MazePreview.settings.on = (Boolean) o[3];
                MazePreview.settings.seed = (String) o[4];
                String info = "build " + build + " ms, slowest render call " + render + " ms (slowest upload "
                    + MazePreview.slowestUploadNanos / 1_000_000 + " ms, slowest without one "
                    + MazePreview.slowestOtherNanos / 1_000_000 + " ms, over " + slowMs + " ms " + MazePreview.slowFrames + "), cells " + drawn
                    + "; too wide: \"" + after + "\"";
                if (build < 15) return "FAIL the build was too quick to tell (" + info + ")";
                if (none != null || !after.equals(tooBig) || before.equals(tooBig)) return "FAIL the too-wide note (" + info + ")";
                // the build takes tens of ms; on the render thread every rebuild would drop frames. One slow frame is allowed
                // (a garbage collection can land on any frame)
                return MazePreview.slowFrames <= 1 ? "PASS the maze is worked out off the render thread; " + info
                    : "FAIL render calls over " + slowMs + " ms; " + info;
            }, 0));

        // 큰 미로 중 서버 틱 - 200x9x200 상자에 3층·어려움·목표·정답 길 미로. 같은 계산을 클라이언트에서 재 보면 수백 ms인데,
        //     명령이 도는 동안 서버 틱 하나는 그보다 훨씬 짧다(계산이 서버 스레드 밖에서, 블록은 틱마다 나눠 씀).
        // the 200 x 200 maze reaches far past its region: its chunks are made before the cases, or generating them
        // stalls ticks for as long as the maze takes (a CI run: one 1011 ms tick against an 896 ms maze)
        HarnessChunks.alsoHold("gen.maze_big_server_ticks",
            () -> new BlockPos[]{regionMin(600).add(0, 1, 0), regionMin(600).add(199, 9, 199)});
        CASES.add(new Case("gen.maze_big_server_ticks", 600,
            () -> {
                BlockPos m = regionMin(600).add(0, 1, 0);
                runCommand("selection wand mode cuboid");
                runCommand("mask set none");
                runCommand("selection pos1 " + xyz(m).replace(',', ' '));
                runCommand("selection pos2 " + xyz(m.add(199, 8, 199)).replace(',', ' '));
                teleportLooking(m.add(100, 40, 100), 180f, 60f);
            },
            () -> {
                BlockPos m = regionMin(600).add(0, 1, 0);
                Map<Character, String> o = new HashMap<>();
                o.put('l', "3"); o.put('d', "hard"); o.put('g', "gold_block"); o.put('p', "red_carpet"); o.put('e', "s"); o.put('r', "77");
                long t0 = System.nanoTime();
                var b = MazeBuilder.build(m.getX(), m.getY(), m.getZ(), m.getX() + 199,
                    m.getY() + 8, m.getZ() + 199, 3, 1, o, null, Double.NaN, Double.NaN, 1);
                bigMazeComputeMs = (System.nanoTime() - t0) / 1_000_000;
                bigMazeGoal = new BlockPos(b.goal.getX(), b.goal.getY(), b.goal.getZ());
                var w0 = b.walls.get(0);   // the same seed's maze as the command's: one of its walls
                bigMazeWall = new BlockPos(w0.getX(), w0.getY(), w0.getZ());
                // first 4 idle seconds (the chunks round the teleport loading): what the server does without the maze
                watchServerTicks(true);
                bigMazeSent = false;
                bigMazeDeadline = System.nanoTime() + 4_000_000_000L;
            },
            () -> { },
            () -> {
                if (!bigMazeSent) {
                    if (System.nanoTime() < bigMazeDeadline) return false;
                    bigMazeIdle = new long[]{slowestServerTickNanos / 1_000_000, slowTicks};
                    watchServerTicks(true);
                    bigMazeSent = true;
                    bigMazeDeadline = System.nanoTime() + 120_000_000_000L;
                    bigMazeBeforeBlocksMs = -1;
                    runCommand("edit maze stone_bricks 3 1 levels=3 difficulty=hard goal=gold_block path=red_carpet entrances=s seed=77");
                    return false;
                }
                // the slowest tick until the maze's blocks are on the server (one of its walls): worked out on the server
                // thread, that tick comes before any block; placing and lighting 360k blocks comes after
                if (bigMazeBeforeBlocksMs < 0 && serverHas(bigMazeWall, "minecraft:stone_bricks")) {
                    bigMazeBeforeBlocksMs = slowestServerTickNanos / 1_000_000;
                }
                return serverHas(bigMazeGoal, "minecraft:gold_block") || System.nanoTime() > bigMazeDeadline;
            },
            () -> {
                watchServerTicks(false);
                boolean done = serverHas(bigMazeGoal, "minecraft:gold_block");
                long slowest = slowestServerTickNanos / 1_000_000;
                long beforeBlocks = bigMazeBeforeBlocksMs;
                String info = "maze worked out in " + bigMazeComputeMs + " ms; slowest server tick before its first block "
                    + beforeBlocks + " ms, while it was built " + slowest + " ms (" + slowTicks + " ticks over 50 ms of " + watchedTicks + "); idle before it: slowest " + bigMazeIdle[0]
                    + " ms, " + bigMazeIdle[1] + " over 50 ms";
                if (!done) return "FAIL the maze did not finish in 2 minutes; " + info;
                if (bigMazeComputeMs < 200) return "FAIL the maze was too quick to tell; " + info;
                // a selection this big previews its outline (outer walls, path, goal): those cells are the world's
                var saved = MazePreview.settings.copy();
                MazePreview.settings.material = "stone_bricks"; MazePreview.settings.room = 3; MazePreview.settings.wall = 1; MazePreview.settings.levels = 3; MazePreview.settings.difficulty = "hard";
                MazePreview.settings.goal = "gold_block"; MazePreview.settings.path = "red_carpet"; MazePreview.settings.pathFirst = false; MazePreview.settings.ways = "s"; MazePreview.settings.seed = "77";
                MazePreview.settings.shape = "rect"; MazePreview.settings.braid = 0; MazePreview.settings.door = 2; MazePreview.settings.levelMaterials = ""; MazePreview.settings.climb = "scaffolding"; MazePreview.settings.on = true;
                BlockPos m0 = regionMin(600).add(0, 1, 0);
                var outline = MazePreview.cells(m0, m0.add(199, 8, 199), null);
                String note = MazePreview.notice();
                MazePreview.settings.set(saved);
                if (outline == null) return "FAIL no outline preview; " + info;
                int[] off = previewAgainstWorld(m0, outline);
                long carpets = outline.values().stream().filter(st -> st.isOf(Blocks.RED_CARPET)).count();
                info += "; outline preview " + off[0] + "/" + off[1] + " off (carpets " + carpets + ")";
                String outlineNote = Text.translatable("gui.panel.gen.maze_note_outline").getString();
                if (off[0] != 0 || off[1] < 500 || carpets == 0 || !note.startsWith(outlineNote)) return "FAIL the outline preview; " + info;
                // worked out on the server thread, one tick before the first block would last the whole maze; half of it
                // is the margin. (The whole edit's slowest tick was the measure: a CI runner stalls ticks for a second
                // while it places and lights the blocks, and failed a maze worked out off the thread.)
                if (beforeBlocks < 0) return "FAIL the maze's wall at " + xyz(bigMazeWall) + " never showed on the server; " + info;
                return beforeBlocks * 2 < bigMazeComputeMs ? "PASS the server kept ticking while the big maze was worked out; " + info
                    : "FAIL a server tick took as long as the maze; " + info;
            }, 1));

        // 클릭으로 입구 고르기 - 미로 도구로 "입구 고르기"를 켜고 상자 동쪽 변 가운데 땅을 클릭(진짜 도구 클릭, 시험 광선).
        //     입구 칸에 그 X/Z가 들어가고, 고르기는 꺼지고, 미로는 만들어지지 않으며, 미리보기는 그 자리 벽이 뚫린다.
        //     대조: 입구 없음(-e 0) 미리보기에는 그 자리에 벽이 있다. 고르기를 안 켠 상태의 pickWayAt은 아무것도 안 한다.
        CASES.add(new Case("gen.maze_pick_way", 362,
            () -> {
                runCommand("selection wand mode cuboid");
                runCommand("mask set none");
                runCommand("selection pos1 " + xyz(regionMin(362)).replace(',', ' '));
                runCommand("selection pos2 " + xyz(regionMin(362).add(22, 0, 22)).replace(',', ' '));
                runCommand("edit set grass_block");
                BlockPos m = regionMin(362).add(1, 1, 1);
                runCommand("selection pos1 " + xyz(m).replace(',', ' '));
                runCommand("selection pos2 " + xyz(m.add(20, 2, 20)).replace(',', ' '));
                teleportLooking(m.add(10, 12, 10), 0f, 60f);
            },
            () -> {
                BlockPos m = regionMin(362).add(1, 1, 1);
                previewSettings("rect", 1, "606");
                MazePreview.settings.ways = "0";
                BlockPos min = m, max = m.add(20, 2, 20);
                mazePickClosed = MazePreview.cells(min, max, null);
                boolean idle = MazePreview.pickWayAt(m.add(20, -1, 10));
                mazePickIdle = !idle && MazePreview.settings.ways.equals("0");
                MazePreview.pickingWay = true;
                EditorState.get().activateMazeTool();
                // the floor block under the east wall's middle, clicked through the tool as the mouse would
                Vec3d eye = MC.player.getEyePos();
                Vec3d target = Vec3d.ofCenter(m.add(20, -1, 10)).add(0, 0.5, 0);
                ViewportRaycastManager.setTestRay(eye, target.subtract(eye).normalize());
                mazePickClicked = new ActiveToolExecutionHandler(MC)
                    .handleActiveToolClick(50, 50, new ViewportBounds(0, 0, 100, 100));
                ViewportRaycastManager.setTestRay(null, null);
                mazePickWays = MazePreview.settings.ways;
                mazePickStillArmed = MazePreview.pickingWay;
                mazePickOpen = MazePreview.cells(min, max, null);
            },
            () -> {
                BlockPos m = regionMin(362).add(1, 1, 1);
                String want = (m.getX() + 20) + "/" + (m.getZ() + 10);
                // the east wall by the block clicked (x 19: the maze is centred in the 21-wide box; z 6..14: a door slides
                // into the room beside it), relative to the low corner
                int closedWallCells = 0, openWallCells = 0;
                for (int z = 6; z <= 14; z++) {
                    BlockPos c = new BlockPos(19, 0, z);
                    if (mazePickClosed != null && mazePickClosed.containsKey(c)) closedWallCells++;
                    if (mazePickOpen != null && mazePickOpen.containsKey(c)) openWallCells++;
                }
                boolean closedWall = closedWallCells == 9;
                boolean openWall = openWallCells == 9;
                boolean built = serverHas(m.add(20, 0, 0), "minecraft:stone_bricks") || serverHas(m.add(0, 0, 0), "minecraft:stone_bricks");
                // with levels, a picked way opens on the level chosen ("3:x/z"); the path chip asks for the first way in
                var keep = MazePreview.settings.copy();
                MazePreview.settings.levels = 3; MazePreview.settings.pickLevel = 2; MazePreview.settings.ways = ""; MazePreview.pickingWay = true;
                MazePreview.pickWayAt(m.add(20, -1, 10));
                String leveled = MazePreview.settings.ways;
                MazePreview.settings.path = "red_carpet"; MazePreview.settings.pathFirst = true;
                String pathOpt = MazePreview.settings.options().get('p');
                MazePreview.settings.set(keep);
                boolean levelOk = ("3:" + want).equals(leveled), pathOk = "red_carpet,first".equals(pathOpt);
                EditorState.get().deactivateActiveTool();
                MazePreview.pickingWay = false;
                previewSettings("rect", 1, "");
                MazePreview.settings.ways = "";
                MazePreview.settings.material = null;
                String info = "clicked " + mazePickClicked + ", ways \"" + mazePickWays + "\" (want " + want + "), still armed "
                    + mazePickStillArmed + ", wall there closed " + closedWall + " picked " + openWall + ", maze made " + built
                    + ", unarmed pick did nothing " + mazePickIdle + ", on level 3 \"" + leveled + "\", path option " + pathOpt;
                StringBuilder fails = new StringBuilder();
                if (!mazePickClicked) fails.append(" the click was not taken");
                if (!want.equals(mazePickWays)) fails.append(" the way in is not the block clicked");
                if (mazePickStillArmed) fails.append(" still picking");
                if (built) fails.append(" the click made the maze");
                if (!closedWall) fails.append(" control: no wall there in the closed preview");
                if (openWall) fails.append(" the preview did not open the wall there");
                if (!mazePickIdle) fails.append(" an unarmed pick changed the ways in");
                if (!levelOk) fails.append(" the level prefix");
                if (!pathOk) fails.append(" the path's first-way-in option");
                return fails.length() == 0 ? "PASS a click picked the way in and the preview opened the wall there; " + info
                    : "FAIL" + fails + " | " + info;
            }, 1));

        // 층마다 재질 - 21x9x21 상자, 3층, -m stone_bricks/mossy_stone_bricks/cracked_stone_bricks (기본 재질 stone).
        //     층마다 걷는 층의 벽이 그 층 재질뿐이고 기본 재질(stone)은 하나도 없다. 같은 설정의 미리보기는 세계와 칸마다 같다.
        CASES.add(new Case("gen.maze_level_materials", 364,
            () -> {
                runCommand("selection wand mode cuboid");
                runCommand("mask set none");
                runCommand("selection pos1 " + xyz(regionMin(364)).replace(',', ' '));
                runCommand("selection pos2 " + xyz(regionMin(364).add(22, 0, 22)).replace(',', ' '));
                runCommand("edit set grass_block");
            },
            () -> {
                BlockPos m = regionMin(364).add(1, 1, 1);
                previewSettings("rect", 3, "31");
                MazePreview.settings.material = "stone";
                MazePreview.settings.levelMaterials = "stone_bricks/mossy_stone_bricks/cracked_stone_bricks";
                mazePreviews.put(364, MazePreview.cells(m, m.add(20, 8, 20), null));
                runCommand("selection pos1 " + xyz(m).replace(',', ' '));
                runCommand("selection pos2 " + xyz(m.add(20, 8, 20)).replace(',', ' '));
                runCommand(GenCommandHelper.mazeCommand(MazePreview.settings.material, MazePreview.settings.room, MazePreview.settings.wall, MazePreview.settings.options()));
                MazePreview.settings.levelMaterials = "";
                previewSettings("rect", 1, "");
                MazePreview.settings.material = null;
            },
            () -> {
                BlockPos m = regionMin(364).add(1, 1, 1);
                String[] want = {"minecraft:stone_bricks", "minecraft:mossy_stone_bricks", "minecraft:cracked_stone_bricks"};
                int[][] counts = onServer(server -> {
                    var world = server.getOverworld();
                    int[][] c = new int[3][4];   // per level: its own, the others', stone, cells
                    for (int l = 0; l < 3; l++) for (int x = 0; x < 21; x++) for (int z = 0; z < 21; z++) {
                        var st = world.getBlockState(m.add(x, 3 * l, z));
                        String id = Registries.BLOCK.getId(st.getBlock()).toString();
                        if (id.equals(want[l])) c[l][0]++;
                        else if (Arrays.asList(want).contains(id)) c[l][1]++;
                        else if (id.equals("minecraft:stone")) c[l][2]++;
                    }
                    return c;
                }, new int[3][4]);
                var cells = mazePreviews.get(364);
                int[] same = cells == null ? new int[]{-1, -1} : previewAgainstWorld(m, cells);
                StringBuilder info = new StringBuilder(), fails = new StringBuilder();
                for (int l = 0; l < 3; l++) {
                    info.append(" level ").append(l + 1).append(": own ").append(counts[l][0]).append(", others ").append(counts[l][1])
                        .append(", stone ").append(counts[l][2]).append(';');
                    if (counts[l][0] < 50) fails.append(" level ").append(l + 1).append(" lacks its material");
                    if (counts[l][1] != 0 || counts[l][2] != 0) fails.append(" level ").append(l + 1).append(" has another material");
                }
                info.append(" preview ").append(same[0]).append("/").append(same[1]).append(" off");
                if (same[0] != 0 || same[1] < 100) fails.append(" the preview differs");
                return fails.length() == 0 ? "PASS each level has its own walls, and the preview shows them;" + info : "FAIL" + fails + " |" + info;
            }, 1));
    }
}
