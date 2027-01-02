package dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.cases.tools;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.CurrentMaterial;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.cases.ui.MouseCases;
import net.minecraft.block.Blocks;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;

import java.util.List;
import java.util.Map;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.EditorInteractionTestHarness.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessPlayer.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessWorld.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.cases.ui.MouseCases.*;

/** Editor harness cases: the flat path, on the ground, smoothed and with a gradient along it. */
public final class PathCases {

    private PathCases() {}

    private static final int REGION_OF_COMMANDS = 462;
    private static final String PLAIN = "grass_block air air air air air";

    /** The slope's ground (floor at y 1, a plateau at y 4 from x 9), and one step up to y 2 at x 6 to 8, z 0 to 4. */
    private static void ground(BlockPos r) {
        SlopeCases.ground(r);
        onServer(sv -> {
            ServerWorld w = sv.getOverworld();
            for (BlockPos p : BlockPos.iterate(r.add(6, 2, 0), r.add(8, 2, 4))) {
                w.setBlockState(p.down(), Blocks.DIRT.getDefaultState(), 2);
                w.setBlockState(p, Blocks.GRASS_BLOCK.getDefaultState(), 2);
            }
            return true;
        }, false);
    }

    private static String points(BlockPos r, int[]... at) {
        StringBuilder s = new StringBuilder(" points=");
        for (int[] p : at) {
            if (s.charAt(s.length() - 1) != '=') s.append(';');
            s.append(r.getX() + p[0]).append(',').append(r.getY() + p[1]).append(',').append(r.getZ() + p[2]);
        }
        return s.toString();
    }

    /** Checks a column once it reads {@code want}, or after 200 frames: the count is told before the last chunk is written. */
    private static void expect(String label, BlockPos r, int x, int z, String want) {
        stepUntil(2, 100, () -> want.equals(SlopeCases.column(r, x, z)));
        step(1, () -> ObjectCases.check(label, SlopeCases.column(r, x, z), want));
    }

    public static void add(List<Case> CASES) {
        CASES.add(new Case("gen.path_flat_on_ground", REGION_OF_COMMANDS,
            () -> { },
            () -> {
                BlockPos r = regionMin(REGION_OF_COMMANDS);
                begin();
                step(10, () -> {
                    ObjectCases.start();
                    ground(r);
                });
                // at y 2 in the air over the floor: 7 wide at its start, 1 at its end
                ObjectCases.command("generate path line gradient(path,gold_block,bricks) 0.5 0 width=7..1" + points(r, new int[] {0, 3, 8}, new int[] {8, 3, 8}));
                expect("wide_start", r, 0, 11, "grass_block air gold_block air air air");
                expect("middle", r, 0, 8, "grass_block air gold_block air air air");
                expect("end", r, 8, 8, "grass_block air bricks air air air");
                expect("narrow_end", r, 8, 9, PLAIN);
                ObjectCases.command("history undo block");
                expect("undone", r, 0, 8, PLAIN);
                // on the ground: the top block is replaced, the plateau three up is climbed
                ObjectCases.command("generate path line bricks 0.5 0 width=3 ground=true" + points(r, new int[] {1, 2, 9}, new int[] {11, 5, 9}));
                expect("on_floor", r, 3, 10, "bricks air air air air air");
                expect("on_plateau", r, 10, 9, "dirt dirt dirt bricks air air");
                expect("beside", r, 3, 11, PLAIN);
                ObjectCases.command("history undo block");
                ObjectCases.command("generate path line bricks 0.5 0 width=3 ground=true smooth=true" + points(r, new int[] {1, 2, 2}, new int[] {8, 3, 2}));
                step(2, () -> {
                    String step = SlopeCases.column(r, 5, 2) + " " + SlopeCases.column(r, 6, 2);
                    ObjectCases.check("smoothed", step.contains("brick_slab") || step.contains("brick_stairs"), true);
                    ObjectCases.check("level_is_full", SlopeCases.column(r, 2, 2), "bricks air air air air air");
                });
                ObjectCases.command("history undo block");
                ObjectCases.command("generate path line bricks 0.5 0 width=1 mask=air" + points(r, new int[] {1, 2, 6}, new int[] {8, 2, 6}));
                expect("masked", r, 3, 6, "grass_block fern air air air air");
                expect("not_masked", r, 4, 6, "grass_block bricks air air air air");
                ObjectCases.command("history undo block");
                // only a path has a path to run along
                ObjectCases.command("generate sphere gradient(path,gold_block,bricks) 2 at=" + (r.getX() + 4) + "," + (r.getY() + 7) + "," + (r.getZ() + 4));
                step(2, () -> {
                    ObjectCases.check("refused", SlopeCases.column(r, 4, 4), PLAIN);
                    ObjectCases.clear(r);
                });
                step(5, () -> ObjectCases.check("end", true, true));
            },
            () -> { },
            MouseCases::run,
            ObjectCases::result, 0));

        // a path of 1.9 million blocks is worked out beside the game: a cancel gets through meanwhile, and nothing is laid
        CASES.add(new Case("gen.path_cancelled", REGION_OF_COMMANDS,
            () -> { },
            () -> {
                BlockPos r = regionMin(REGION_OF_COMMANDS).up(40);
                begin();
                step(10, () -> {
                    ObjectCases.start();
                    runCommand("generate path line bricks 0 16" + points(r, new int[] {0, 0, 0}, new int[] {1100, 0, 0}, new int[] {1100, 0, 200}, new int[] {0, 0, 200}));
                    runCommand("system job cancel");
                });
                stepUntil(3, 200, () -> bpJobs() == 0);
                step(20, () -> {
                    boolean laid = !MC.world.getBlockState(r).isAir();
                    ObjectCases.check("laid", laid, false);
                    if (laid) runCommand("history undo block");
                });
                ObjectCases.command("generate path line bricks 0 0" + points(r, new int[] {0, 0, 0}, new int[] {4, 0, 0}));
                step(2, () -> ObjectCases.check("the_next_path", MC.world.getBlockState(r).isAir(), false));
                ObjectCases.command("history undo block");
                step(5, () -> ObjectCases.check("end", MC.world.getBlockState(r).isAir(), true));
            },
            () -> { },
            MouseCases::run,
            ObjectCases::result, 0));

        ToolSweepCases.single(CASES, "row.path_flat", "quick.tool.path",
            () -> {
                EditorState st = EditorState.get();
                st.pathFlat = st.pathGround = true;
                st.pathSmooth = false;
                st.pathWidth = 5;
                st.pathEndWidth = 1;
                CurrentMaterial.set("gold_block"); // the floor is stone
            },
            () -> {
                ToolSweepCases.clickTop(ToolSweepCases.C, 2, 1, 6);
                ToolSweepCases.clickTop(ToolSweepCases.C, 9, 1, 6);
                ToolSweepCases.clickButtonText("gui.panel.path.build");
                step(2, () -> {
                    EditorState.get().pathFlat = false;
                    CurrentMaterial.set("stone");
                });
            },
            d -> {
                int start = 0, end = 0, offGround = 0;
                for (Map.Entry<String, String> e : d.entrySet()) {
                    String[] at = e.getKey().split(",");
                    if (!"1".equals(at[1])) offGround++;
                    if ("2".equals(at[0])) start++;
                    if ("9".equals(at[0])) end++;
                }
                return (start == 5 && end == 1 && offGround == 0 ? "PASS " : "FAIL ")
                    + d.size() + " blocks, " + start + " wide at the start and " + end + " at the end, " + offGround + " off the ground";
            }, 1);
    }
}
