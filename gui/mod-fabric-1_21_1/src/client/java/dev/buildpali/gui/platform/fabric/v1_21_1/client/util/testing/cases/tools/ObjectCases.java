package dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.cases.tools;

import dev.buildpali.gui.integration.GuiEditorPackets;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliEditorScreen;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.cases.ui.MouseCases;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.LeavesBlock;
import net.minecraft.registry.Registries;
import net.minecraft.registry.RegistryKey;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.EditorInteractionTestHarness.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessPlayer.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessWorld.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.cases.ui.MouseCases.*;

/**
 * Editor harness cases: what an object command must leave alone, in another dimension and where the world changed.
 */
public final class ObjectCases {

    private ObjectCases() {}

    private static final List<String> problems = new ArrayList<>();
    private static final StringBuilder checks = new StringBuilder();

    /** Forgets the checks of the case before. */
    static void start() {
        problems.clear();
        checks.setLength(0);
    }

    static void check(String label, Object got, Object want) {
        checks.append(' ').append(label).append('=').append(got);
        if (!want.equals(got)) problems.add(label + " is " + got + ", not " + want);
    }

    /** How often each block of {@code ids} stands in the 12x12x12 cells from {@code r}. */
    private static String count(RegistryKey<World> in, BlockPos r, String... ids) {
        return onServer(sv -> {
            Map<String, Integer> n = new TreeMap<>();
            for (String id : ids) n.put(id, 0);
            ServerWorld w = sv.getWorld(in);
            for (BlockPos p : BlockPos.iterate(r, r.add(11, 11, 11))) {
                n.computeIfPresent(Registries.BLOCK.getId(w.getBlockState(p).getBlock()).getPath(), (id, c) -> c + 1);
            }
            return n.toString();
        }, "?");
    }

    /** A strip of the same land out past what a scan reads round its selection: land that ends there is no ground. */
    private static Iterable<BlockPos> strip(BlockPos r) {
        return BlockPos.iterate(r.add(-10, 0, 11), r.add(-1, 1, 11));
    }

    /** Grass with a grown oak (5 logs, 26 leaves) and eight bricks beside it. */
    private static void build(BlockPos r) {
        onServer(sv -> {
            ServerWorld w = sv.getOverworld();
            for (BlockPos p : BlockPos.iterate(r, r.add(11, 1, 11))) {
                w.setBlockState(p, (p.getY() == r.getY() ? Blocks.DIRT : Blocks.GRASS_BLOCK).getDefaultState());
            }
            for (BlockPos p : strip(r)) w.setBlockState(p, (p.getY() == r.getY() ? Blocks.DIRT : Blocks.GRASS_BLOCK).getDefaultState());
            BlockState leaves = Blocks.OAK_LEAVES.getDefaultState().with(LeavesBlock.DISTANCE, 1);
            for (int y = 2; y < 7; y++) w.setBlockState(r.add(3, y, 3), Blocks.OAK_LOG.getDefaultState());
            for (BlockPos p : BlockPos.iterate(r.add(2, 5, 2), r.add(4, 7, 4))) if (w.isAir(p)) w.setBlockState(p, leaves);
            for (BlockPos p : BlockPos.iterate(r.add(9, 2, 9), r.add(10, 3, 10))) w.setBlockState(p, Blocks.BRICKS.getDefaultState());
            return true;
        }, false);
        teleportLooking(r.add(0, 2, 5), 0f, 0f);
        GuiEditorPackets.selectPos(1, r);
        GuiEditorPackets.selectPos(2, r.add(11, 11, 11));
    }

    static void command(String line) {
        step(12, () -> runCommand(line));
        stepUntil(3, 200, () -> bpJobs() == 0);
        step(6, () -> { });   // the client hears of it
    }

    static void clear(BlockPos r) {
        onServer(sv -> {
            for (BlockPos p : BlockPos.iterate(r, r.add(11, 11, 11))) sv.getOverworld().setBlockState(p, Blocks.AIR.getDefaultState());
            for (BlockPos p : strip(r)) sv.getOverworld().setBlockState(p, Blocks.AIR.getDefaultState());
            return true;
        }, false);
    }

    static String result() {
        String steps = MouseCases.seen.toString();
        if (steps.contains("threw")) problems.add("a step threw:" + steps);
        if (!checks.toString().contains("end=")) problems.add("the checks did not all run");
        return (problems.isEmpty() ? "PASS" : "FAIL " + problems) + " ||" + checks;
    }

    public static void add(List<Case> CASES) {
        // the delete wrote air at the tree's coordinates in the Nether, and the overworld kept a tree nobody knew of
        CASES.add(new Case("object.other_dimension", 452,
            () -> { },
            () -> {
                BlockPos r = regionMin(452), foot = r.add(3, 2, 3);
                String in = "execute in minecraft:the_nether run ";
                String column = foot.getX() + " " + foot.getY() + " " + foot.getZ() + " " + foot.getX() + " " + (foot.getY() + 3) + " " + foot.getZ();
                begin();
                step(10, () -> {
                    problems.clear();
                    checks.setLength(0);
                    build(r);
                    runRaw(in + "forceload add " + r.getX() + " " + r.getZ() + " " + (r.getX() + 11) + " " + (r.getZ() + 11));
                });
                stepUntil(5, 200, () -> {
                    runRaw(in + "fill " + column + " minecraft:obsidian");
                    return count(World.NETHER, r, "obsidian").equals("{obsidian=4}");
                });
                command("object scan");
                step(5, () -> runRaw(in + "tp @s " + r.getX() + " 120 " + r.getZ()));
                stepUntil(5, 400, () -> MC.world != null && MC.world.getRegistryKey() == World.NETHER);
                command("object delete tree");
                step(2, () -> {
                    check("nether_after_delete", count(World.NETHER, r, "obsidian"), "{obsidian=4}");
                    check("overworld_after_delete", count(World.OVERWORLD, r, "oak_log"), "{oak_log=5}");
                });
                command("object use obj-1");
                command("object move 0 1 0");
                step(2, () -> {
                    check("nether_after_move", count(World.NETHER, r, "obsidian", "oak_log", "bricks"), "{bricks=0, oak_log=0, obsidian=4}");
                    runRaw(in + "fill " + column + " minecraft:air");
                    runRaw(in + "forceload remove " + r.getX() + " " + r.getZ() + " " + (r.getX() + 11) + " " + (r.getZ() + 11));
                    runRaw("execute in minecraft:overworld run tp @s " + r.getX() + " " + (r.getY() + 4) + " " + r.getZ());
                });
                stepUntil(5, 400, () -> MC.world != null && MC.world.getRegistryKey() == World.OVERWORLD);
                command("object delete tree");
                step(2, () -> {
                    check("back_home_deleted", count(World.OVERWORLD, r, "oak_log", "oak_leaves", "bricks"), "{bricks=8, oak_leaves=0, oak_log=0}");
                    clear(r);
                    MC.setScreen(new BuildPaliEditorScreen());   // changing dimension closed it, and later cases use it
                });
                step(5, () -> check("end", true, true));
            },
            () -> { },
            MouseCases::run,
            ObjectCases::result, 0));

        // cells changed after the scan were deleted with the object
        CASES.add(new Case("object.delete_leaves_changed_cells", 453,
            () -> { },
            () -> {
                BlockPos r = regionMin(453);
                begin();
                step(10, () -> {
                    problems.clear();
                    checks.setLength(0);
                    build(r);
                });
                command("object scan");
                step(5, () -> onServer(sv -> {
                    ServerWorld w = sv.getOverworld();
                    w.setBlockState(r.add(3, 4, 3), Blocks.GOLD_BLOCK.getDefaultState());
                    w.setBlockState(r.add(2, 5, 2), Blocks.GLASS.getDefaultState());
                    w.setBlockState(r.add(9, 3, 9), Blocks.DIAMOND_BLOCK.getDefaultState());
                    w.setBlockState(r.add(4, 7, 4), Blocks.AIR.getDefaultState());
                    return true;
                }, false));
                String[] seen = {"oak_log", "oak_leaves", "gold_block", "glass", "bricks", "diamond_block"};
                String[] start = {""};
                step(2, () -> start[0] = count(World.OVERWORLD, r, seen));
                command("object delete tree");
                step(2, () -> check("deleted", count(World.OVERWORLD, r, seen),
                    "{bricks=7, diamond_block=1, glass=1, gold_block=1, oak_leaves=0, oak_log=0}"));
                command("history undo block");
                step(2, () -> check("undone", count(World.OVERWORLD, r, seen), start[0]));
                command("object keep tree");
                step(2, () -> check("kept", count(World.OVERWORLD, r, seen).replaceAll("oak_leaves=\\d+", "leaves"),
                    "{bricks=0, diamond_block=1, glass=1, gold_block=1, leaves, oak_log=4}"));
                command("history undo block");
                step(2, () -> {
                    check("undone_again", count(World.OVERWORLD, r, seen), start[0]);
                    clear(r);
                });
                step(5, () -> check("end", true, true));
            },
            () -> { },
            MouseCases::run,
            ObjectCases::result, 0));
    }
}
