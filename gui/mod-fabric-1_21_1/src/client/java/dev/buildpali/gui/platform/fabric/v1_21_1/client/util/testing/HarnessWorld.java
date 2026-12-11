package dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing;

import net.minecraft.client.MinecraftClient;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.math.BlockPos;
import net.minecraft.block.StairsBlock;
import net.minecraft.entity.ItemEntity;
import net.minecraft.registry.Registries;
import net.minecraft.util.math.Box;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.EditorInteractionTestHarness.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessFiles.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessLight.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessPlayer.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessUi.*;
import java.util.Queue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Function;

/** Editor harness helpers. Reading and writing the integrated server's world for cases: block checks, counts, block entities, jobs. */
public final class HarnessWorld {

    private HarnessWorld() {}

    public static int countIn(BlockPos[] box, String id) {
        return onServer(server -> {
            var world = server.getOverworld();
            int n = 0;
            for (BlockPos p : BlockPos.iterate(box[0], box[1])) {
                if (Registries.BLOCK.getId(world.getBlockState(p).getBlock()).toString().equals(id)) n++;
            }
            return n;
        }, -1);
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

    /** 영역 내 특정 블록 id 를 가진 블록 수. */
    public static int countOf(MinecraftClient client, int idx, String blockId) {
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

    /** Whether the block at {@code pos} has the given id. */
    public static boolean isBlock(BlockPos pos, String blockId) {
        if (MC == null || MC.world == null) return false;
        var id = Registries.BLOCK.getId(MC.world.getBlockState(pos).getBlock());
        return id.toString().equals(blockId);
    }

    /** Item entities lying within 4 blocks of {@code pos} on the server (spilled container contents). */
    public static int droppedItems(BlockPos pos) {
        return onServer(server -> server.getOverworld().getEntitiesByClass(ItemEntity.class,
                new Box(pos).expand(4), e -> true).size(), -1);
    }

    /** Whether the integrated server's world has {@code blockId} at {@code pos}. */
    public static boolean serverHas(BlockPos pos, String blockId) {
        return onServer(server -> Registries.BLOCK.getId(
                server.getOverworld().getBlockState(pos).getBlock()).toString().equals(blockId), false);
    }

    /** One cell set through /bp, as its own edit (one history entry). */
    public static void setOne(BlockPos p, String block) {
        runCommand("selection pos1 " + p.getX() + " " + p.getY() + " " + p.getZ());
        runCommand("selection pos2 " + p.getX() + " " + p.getY() + " " + p.getZ());
        runCommand("edit set " + block);
    }

    /** Evaluates {@code query} on the integrated server's thread and waits (up to 20 s: a loaded runner stalls 8-10 s) for it. */
    public static <T> T onServer(Function<MinecraftServer, T> query, T fallback) {
        MinecraftServer server = MC == null ? null : MC.getServer();
        if (server == null) return fallback;
        try {
            return server.submit(() -> query.apply(server)).get(20, TimeUnit.SECONDS);
        } catch (Exception e) {
            LOGGER.warn("[EditorTest] server query failed: {}", e.toString());
            return fallback;
        }
    }

    /** "facing/half" of the stair at {@code pos}, or what's there instead. */
    public static String stairState(BlockPos pos) {
        var st = MC.world.getBlockState(pos);
        if (!(st.getBlock() instanceof StairsBlock)) {
            return Registries.BLOCK.getId(st.getBlock()).toString();
        }
        return st.get(StairsBlock.FACING).asString() + "/"
                + st.get(StairsBlock.HALF).asString();
    }
}

