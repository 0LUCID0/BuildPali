package dev.buildpali.gui.platform.fabric.v1_21_1.client.state;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.util.math.BlockPos;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * Animated Rebuild (Axiom's window): the selection seems to build itself block by block —
 * bottom up, from the centre out, or at random — for recording a build. Only the picture on
 * this client changes: nothing is sent, the server's world stays as it is, so a run that is cut
 * short loses nothing ({@link #stop()} or the next chunk load shows the real blocks again).
 */
public final class AnimatedRebuild {

    public enum Order { BOTTOM_UP, CENTER_OUT, RANDOM }

    /** Most blocks one run hides. */
    public static final int MAX_BLOCKS = 250_000;
    /** Blocks per tick the World panel starts a run with (its slider). */
    public static int speed = 20;
    /** Client-only writes: redraw, but no neighbour shape updates. */
    private static final int FLAGS = Block.NOTIFY_LISTENERS | Block.FORCE_STATE;

    private static ClientWorld world;
    private static List<BlockPos> queue = List.of();
    private static final Map<BlockPos, BlockState> REAL = new HashMap<>();
    private static final Map<BlockPos, NbtCompound> REAL_DATA = new HashMap<>();
    private static int next;
    private static int perTick = 20;

    private AnimatedRebuild() {}

    public static boolean running() {
        return world != null && next < queue.size();
    }

    /** Blocks still hidden. */
    public static int remaining() {
        return running() ? queue.size() - next : 0;
    }

    /**
     * Hides the box's blocks on this client and brings them back {@code blocksPerTick} at a time.
     * @return blocks hidden, or -1 if the box holds more than {@link #MAX_BLOCKS}
     */
    public static int start(BlockPos a, BlockPos b, Order order, int blocksPerTick) {
        stop();
        ClientWorld w = MinecraftClient.getInstance().world;
        if (w == null || a == null || b == null) return 0;
        BlockPos min = BlockPos.min(a, b), max = BlockPos.max(a, b);
        List<BlockPos> blocks = new ArrayList<>();
        for (BlockPos p : BlockPos.iterate(min, max)) {
            BlockState st = w.getBlockState(p);
            if (st.isAir()) continue;
            if (blocks.size() >= MAX_BLOCKS) return -1;
            blocks.add(p.toImmutable());
        }
        double cx = (min.getX() + max.getX()) / 2.0, cy = (min.getY() + max.getY()) / 2.0, cz = (min.getZ() + max.getZ()) / 2.0;
        switch (order == null ? Order.BOTTOM_UP : order) {
            case CENTER_OUT -> blocks.sort(Comparator.comparingDouble(p -> sq(p.getX() - cx) + sq(p.getY() - cy) + sq(p.getZ() - cz)));
            case RANDOM -> Collections.shuffle(blocks, new Random(min.asLong() ^ max.asLong()));
            default -> blocks.sort(Comparator.<BlockPos>comparingInt(BlockPos::getY)
                .thenComparingDouble(p -> sq(p.getX() - cx) + sq(p.getZ() - cz)));
        }
        var registries = w.getRegistryManager();
        for (BlockPos p : blocks) {
            REAL.put(p, w.getBlockState(p));
            BlockEntity be = w.getBlockEntity(p);
            if (be != null) REAL_DATA.put(p, be.createNbtWithIdentifyingData(registries));
        }
        for (BlockPos p : blocks) w.setBlockState(p, Blocks.AIR.getDefaultState(), FLAGS);
        world = w;
        queue = blocks;
        next = 0;
        perTick = Math.max(1, blocksPerTick);
        return blocks.size();
    }

    /** Shows every hidden block at once. */
    public static void stop() {
        if (world != null && world == MinecraftClient.getInstance().world) {
            while (next < queue.size()) restore(queue.get(next++));
        }
        reset();
    }

    /** Called every client tick. */
    public static void tick() {
        if (world == null) return;
        if (world != MinecraftClient.getInstance().world) {   // left the world: its blocks went with it
            reset();
            return;
        }
        for (int i = 0; i < perTick && next < queue.size(); i++) restore(queue.get(next++));
        if (next >= queue.size()) reset();
    }

    private static void restore(BlockPos p) {
        BlockState real = REAL.get(p);
        // the server may have changed this spot meanwhile: its update wins over our copy
        if (real == null || !world.getBlockState(p).isAir()) return;
        world.setBlockState(p, real, FLAGS);
        NbtCompound data = REAL_DATA.get(p);
        BlockEntity be = data == null ? null : world.getBlockEntity(p);
        if (be != null) be.read(data, world.getRegistryManager());
    }

    private static void reset() {
        world = null;
        queue = List.of();
        next = 0;
        REAL.clear();
        REAL_DATA.clear();
    }

    private static double sq(double v) {
        return v * v;
    }
}
