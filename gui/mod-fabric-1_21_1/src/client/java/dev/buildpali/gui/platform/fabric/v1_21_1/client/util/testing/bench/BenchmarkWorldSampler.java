package dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.bench;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.bench.EditSpeedBenchmarkReport.Box;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.registry.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;

import java.util.Map;
import java.util.Queue;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Handles sampling and block verification in the world during edit speed benchmarks.
 */
public final class BenchmarkWorldSampler {

    private BenchmarkWorldSampler() {}

    public static String id(ServerWorld w, BlockPos p) {
        return Registries.BLOCK.getId(w.getBlockState(p).getBlock()).toString();
    }

    /** No BuildPali job left, and every sample point the block the step expects. On the server thread. */
    public static boolean isDone(MinecraftServer server, EditSpeedBenchmark.Step s, Map<BlockPos, String> original) {
        if (bpJobs() > 0) return false;
        ServerWorld w = server.getOverworld();
        for (BlockPos p : s.box().samples()) {
            String want = s.expect() != null ? s.expect() : original.getOrDefault(p, "minecraft:air");
            if (!id(w, p).equals(want)) return false;
        }
        return true;
    }

    /**
     * Blocks in the step's box that aren't what it should have left.
     */
    public static long wrongBlocks(ServerWorld w, EditSpeedBenchmark.Step s, Map<Box, int[]> beforeMap) {
        Block want = s.expect() != null ? Registries.BLOCK.get(Identifier.of(s.expect())) : null;
        int[] before = beforeMap.get(s.box());
        Box b = s.box();
        BlockPos.Mutable p = new BlockPos.Mutable();
        long wrong = 0;
        int i = 0;
        for (int x = b.x1(); x <= b.x2(); x++) {
            for (int y = b.y1(); y <= b.y2(); y++) {
                for (int z = b.z1(); z <= b.z2(); z++, i++) {
                    BlockState st = w.getBlockState(p.set(x, y, z));
                    boolean ok = want != null ? st.getBlock() == want
                        : before != null ? Block.getRawIdFromState(st) == before[i] : st.isAir();
                    if (!ok) wrong++;
                }
            }
        }
        return wrong;
    }

    /** A box's block states, x then y then z. */
    public static int[] states(ServerWorld w, Box b) {
        int[] out = new int[(int) b.volume()];
        BlockPos.Mutable p = new BlockPos.Mutable();
        int i = 0;
        for (int x = b.x1(); x <= b.x2(); x++) {
            for (int y = b.y1(); y <= b.y2(); y++) {
                for (int z = b.z1(); z <= b.z2(); z++) out[i++] = Block.getRawIdFromState(w.getBlockState(p.set(x, y, z)));
            }
        }
        return out;
    }

    /** BuildPali's running and waiting jobs, server-wide. */
    public static int bpJobs() {
        try {
            Class<?> q = Class.forName("dev.buildpali.core.platform.fabric.v1_21_1.command.PlayerWorkQueue");
            int active = ((AtomicInteger) q.getMethod("getServerActiveJobs").invoke(null)).get();
            int waiting = ((Queue<?>) q.getMethod("getServerWaitingQueue").invoke(null)).size();
            return active + waiting;
        } catch (ReflectiveOperationException e) {
            return 0;
        }
    }
}

