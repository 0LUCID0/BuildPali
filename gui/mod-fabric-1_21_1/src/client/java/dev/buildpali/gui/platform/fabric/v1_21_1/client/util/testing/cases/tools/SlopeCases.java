package dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.cases.tools;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.render.SlopePreview;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.cases.ui.MouseCases;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.command.argument.BlockArgumentParser;
import net.minecraft.registry.Registries;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.EditorInteractionTestHarness.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessPlayer.teleportLooking;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessWorld.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.cases.ui.MouseCases.*;

/** Editor harness cases: the slope between two points, by its command and with the mouse. */
public final class SlopeCases {

    private SlopeCases() {}

    /** The tool case: what the preview said the click would change, and how many blocks its ghost drew. */
    private static final Map<String, String> previewed = new TreeMap<>();
    private static int drawn;

    /** Grass floor at y 1, a grass plateau at y 4 from x 9 on, a stone post up to y 6 at x 5 and a fern at x 3. */
    private static void ground(BlockPos r) {
        onServer(sv -> {
            ServerWorld w = sv.getOverworld();
            for (BlockPos p : BlockPos.iterate(r, r.add(11, 11, 11))) {
                int x = p.getX() - r.getX(), y = p.getY() - r.getY(), z = p.getZ() - r.getZ();
                int top = x >= 9 ? 4 : 1;
                BlockState s = y < top ? Blocks.DIRT.getDefaultState() : y == top ? Blocks.GRASS_BLOCK.getDefaultState()
                    : x == 5 && z == 6 && y <= 6 ? Blocks.STONE.getDefaultState()
                    : x == 3 && z == 6 && y == 2 ? Blocks.FERN.getDefaultState() : Blocks.AIR.getDefaultState();
                w.setBlockState(p, s, 2);
            }
            return true;
        }, false);
        teleportLooking(r.add(0, 7, 0), 0f, 0f);
    }

    /** The blocks of a column, y 1 to 6. */
    private static String column(BlockPos r, int x, int z) {
        return onServer(sv -> {
            List<String> ids = new ArrayList<>();
            for (int y = 1; y <= 6; y++) ids.add(Registries.BLOCK.getId(sv.getOverworld().getBlockState(r.add(x, y, z)).getBlock()).getPath());
            return String.join(" ", ids);
        }, "?");
    }

    public static void add(List<Case> CASES) {
        CASES.add(new Case("gen.slope_fills_and_cuts", 454,
            () -> { },
            () -> {
                BlockPos r = regionMin(454);
                String post = "grass_block stone stone stone stone stone", plain = "grass_block air air air air air";
                String built = "dirt grass_block air air air air";
                begin();
                step(10, () -> {
                    ObjectCases.start();
                    ground(r);
                });
                ObjectCases.command("selection pos1 " + xyz(r, 2, 1, 6));
                ObjectCases.command("selection pos2 " + xyz(r, 9, 4, 6));
                ObjectCases.command("generate slope 3");
                step(2, () -> {
                    ObjectCases.check("filled", column(r, 4, 6), built);
                    ObjectCases.check("higher", column(r, 6, 6), "dirt dirt grass_block air air air");
                    ObjectCases.check("post_cut", column(r, 5, 6).substring(column(r, 5, 6).length() - 15), "air air air air");
                    ObjectCases.check("bank", column(r, 6, 8), built);
                    ObjectCases.check("past_the_bank", column(r, 6, 11), plain);
                });
                ObjectCases.command("history undo block");
                step(2, () -> {
                    ObjectCases.check("undone", column(r, 4, 6), plain);
                    ObjectCases.check("post_back", column(r, 5, 6), post);
                });
                ObjectCases.command("generate slope 3 fill=false");
                step(2, () -> {
                    ObjectCases.check("not_filled", column(r, 4, 6), plain);
                    ObjectCases.check("still_cut", column(r, 5, 6).endsWith("air air air air"), true);
                });
                ObjectCases.command("history undo block");
                ObjectCases.command("generate slope 3 cut=false");
                step(2, () -> {
                    ObjectCases.check("filled_only", column(r, 4, 6), built);
                    ObjectCases.check("post_kept", column(r, 5, 6).endsWith("stone stone stone"), true);
                });
                ObjectCases.command("history undo block");
                ObjectCases.command("generate slope 3 bricks sides=0 smooth=true");
                step(2, () -> {
                    StringBuilder top = new StringBuilder();
                    for (int x = 2; x <= 9; x++) top.append(column(r, x, 6)).append(' ');
                    ObjectCases.check("smoothed", top.indexOf("brick_slab") >= 0 || top.indexOf("brick_stairs") >= 0, true);
                    ObjectCases.check("upright_side", column(r, 6, 8), plain);
                });
                ObjectCases.command("history undo block");
                ObjectCases.command("generate slope 3 points=" + xyz(r, 2, 1, 2).replace(' ', ',') + ";" + xyz(r, 9, 4, 2).replace(' ', ',') + " mask=air");
                step(2, () -> {
                    ObjectCases.check("at_points", column(r, 6, 2), "grass_block dirt grass_block air air air");
                    ObjectCases.check("pos_left", column(r, 6, 6), plain);
                    ObjectCases.clear(r);
                });
                step(5, () -> ObjectCases.check("end", true, true));
            },
            () -> { },
            MouseCases::run,
            ObjectCases::result, 0));

        ToolSweepCases.single(CASES, "row.slope", "quick.tool.slope",
            () -> {
                previewed.clear();
                drawn = -1;
                ToolSweepCases.set(ToolSweepCases.C, 9, 2, 0, 11, 4, 11, "stone");
                ToolSweepCases.set(ToolSweepCases.C, 5, 2, 6, 5, 5, 6, "stone");
                EditorState st = EditorState.get();
                st.slopeWidth = 3;
                st.slopeSides = 1;
                st.slopeFill = st.slopeCut = st.slopeSmooth = true;
                st.slopeMaterial = false;
            },
            () -> {
                BlockPos c = regionMin(ToolSweepCases.C), from = c.add(2, 1, 6), to = c.add(9, 4, 6);
                ToolSweepCases.clickTop(ToolSweepCases.C, 2, 1, 6);
                step(3, () -> cursorAt(Vec3d.of(to).add(0.5, 0.98, 0.5)));
                step(20, () -> {
                    drawn = SlopePreview.drawnCells();
                    EditorState st = EditorState.get();
                    if (!from.equals(st.slopeStart)) return;
                    SlopePreview.cells(st, from, to, MC.world).forEach((rel, s) -> {
                        BlockPos p = rel.add(from).subtract(c);
                        previewed.put(p.getX() + "," + p.getY() + "," + p.getZ(),
                            BlockArgumentParser.stringifyBlockState(s).replace("minecraft:", ""));
                    });
                });
                ToolSweepCases.clickTop(ToolSweepCases.C, 9, 4, 6);
            },
            d -> {
                Map<String, String> now = new TreeMap<>();
                d.forEach((at, v) -> now.put(at, v.substring(v.indexOf('>') + 1)));
                boolean shaped = now.values().stream().anyMatch(v -> v.contains("slab") || v.contains("stairs"));
                boolean cut = "air".equals(now.get("5,5,6"));
                return (now.equals(previewed) && drawn == now.size() && shaped && cut ? "PASS " : "FAIL ")
                    + "the click changed " + now.size() + " blocks, the preview drew " + drawn + " and named " + previewed.size()
                    + ", slabs or stairs " + shaped + ", the post cut " + cut
                    + (now.equals(previewed) ? "" : "; " + ToolSweepCases.mismatch(now, previewed));
            }, 3);
    }

    private static String xyz(BlockPos r, int x, int y, int z) {
        return (r.getX() + x) + " " + (r.getY() + y) + " " + (r.getZ() + z);
    }
}
