package dev.buildpali.core.platform.fabric.v1_21_1.object;

import dev.buildpali.api.object.classify.ObjectScene;
import dev.buildpali.core.platform.fabric.v1_21_1.concurrency.FabricScheduler;
import dev.buildpali.core.platform.fabric.v1_21_1.io.PlatformBlock;
import dev.buildpali.core.platform.fabric.v1_21_1.world.FabricBlockStates;
import net.minecraft.block.BlockState;
import net.minecraft.registry.Registries;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.ChunkSectionPos;
import net.minecraft.world.Heightmap;
import net.minecraft.world.chunk.ChunkSection;
import net.minecraft.world.chunk.PalettedContainer;
import net.minecraft.world.chunk.WorldChunk;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;

/**
 * Reads a box of the world for the object scan without holding the server up.
 *
 * <p>The server thread only copies the packed sections, a few milliseconds a tick, and skips the empty ones; they are
 * decoded on a worker. Chunks that are not loaded are left as air, never loaded for this.
 */
final class ObjectSceneReader {

    /** What the copying may take of one tick. */
    private static final long TICK_NANOS = 4_000_000;
    /** How far under the lowest surface to look: far enough for roots and the ground a trunk stands on. */
    private static final int BELOW_SURFACE = 8;

    /** One section copied from the world. */
    private record Section(int x, int y, int z, PalettedContainer<BlockState> states) {}

    /** The copied sections of a box, and the box they were taken for: x0, y0, z0, x1, y1, z1, inclusive. */
    record Copy(int[] box, List<Section> sections) {}

    private final ServerWorld world;
    private final int[] box;
    private final List<Section> sections = new ArrayList<>();
    private final CompletableFuture<Copy> done = new CompletableFuture<>();
    private int chunkX, chunkZ;

    private ObjectSceneReader(ServerWorld world, int[] box) {
        this.world = world;
        this.box = box;
        this.chunkX = box[0] >> 4;
        this.chunkZ = box[2] >> 4;
    }

    /** Copies the sections of {@code box}; call on the server thread, the future completes on it too. */
    static CompletableFuture<Copy> copy(ServerWorld world, int[] box) {
        ObjectSceneReader reader = new ObjectSceneReader(world, box);
        reader.copySome();
        return reader.done;
    }

    private void copySome() {
        try {
            long until = System.nanoTime() + TICK_NANOS;
            while (chunkX <= box[3] >> 4) {
                copyChunk(world.getChunkManager().getWorldChunk(chunkX, chunkZ));
                if (++chunkZ > box[5] >> 4) {
                    chunkZ = box[2] >> 4;
                    chunkX++;
                }
                if (System.nanoTime() > until && chunkX <= box[3] >> 4) {
                    new FabricScheduler(world.getServer()).runLater(this::copySome, 1);
                    return;
                }
            }
            done.complete(new Copy(box, sections));
        } catch (Throwable t) {
            done.completeExceptionally(t);
        }
    }

    private void copyChunk(WorldChunk chunk) {
        if (chunk == null) return;
        ChunkSection[] all = chunk.getSectionArray();
        for (int i = 0; i < all.length; i++) {
            int y = chunk.sectionIndexToCoord(i);
            if (y < box[1] >> 4 || y > box[4] >> 4 || all[i].isEmpty()) continue;
            sections.add(new Section(chunkX, y, chunkZ, all[i].getBlockStateContainer().copy()));
        }
    }

    /**
     * The lowest height worth reading for a scan of the open: a little under the lowest surface in {@code box}, or
     * under {@code fromY} when that is lower (somebody scanning in a cave). Caves far below hold nothing asked for.
     */
    static int floor(ServerWorld world, int[] box, int fromY) {
        int lowest = fromY;
        for (int cx = box[0] >> 4; cx <= box[3] >> 4; cx++) {
            for (int cz = box[2] >> 4; cz <= box[5] >> 4; cz++) {
                WorldChunk chunk = world.getChunkManager().getWorldChunk(cx, cz);
                if (chunk == null) continue;
                Heightmap surface = chunk.getHeightmap(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES);
                for (int x = 0; x < 16; x++) for (int z = 0; z < 16; z++) {
                    int top = surface.get(x, z);
                    if (top > world.getBottomY()) lowest = Math.min(lowest, top);   // an empty column has no surface
                }
            }
        }
        return Math.max(box[1], lowest - BELOW_SURFACE);
    }

    /** The highest height of {@code box} worth reading: over it the loaded chunks are empty. */
    static int ceiling(ServerWorld world, int[] box) {
        int highest = box[1];
        for (int cx = box[0] >> 4; cx <= box[3] >> 4; cx++) {
            for (int cz = box[2] >> 4; cz <= box[5] >> 4; cz++) {
                WorldChunk chunk = world.getChunkManager().getWorldChunk(cx, cz);
                if (chunk == null) continue;
                ChunkSection[] all = chunk.getSectionArray();
                int i = all.length - 1;
                while (i >= 0 && all[i].isEmpty()) i--;
                if (i >= 0) highest = Math.max(highest, (chunk.sectionIndexToCoord(i) << 4) + 16);
            }
        }
        return Math.min(box[4], highest);
    }

    /** The scene of a copy, cut to the heights that hold blocks; runs on any thread. Null when all of it is air. */
    static ObjectScene decode(Copy copy) {
        int[] b = copy.box();
        int low = Integer.MAX_VALUE, high = Integer.MIN_VALUE;
        for (Section s : copy.sections()) {
            low = Math.min(low, s.y() << 4);
            high = Math.max(high, (s.y() << 4) + 15);
        }
        if (low > high) return null;
        // one layer of air is kept where the blocks end, so what floats there does not lie on the edge
        int y0 = Math.max(b[1], low - 1), y1 = Math.min(b[4], high + 1);
        ObjectScene scene = new ObjectScene(b[0], y0, b[2], b[3] - b[0] + 1, y1 - y0 + 1, b[5] - b[2] + 1);
        Map<BlockState, Integer> numbers = new IdentityHashMap<>();
        for (Section s : copy.sections()) {
            int sx = ChunkSectionPos.getBlockCoord(s.x()), sy = s.y() << 4, sz = ChunkSectionPos.getBlockCoord(s.z());
            BlockState first = s.states().get(0, 0, 0);
            boolean uniform = !s.states().hasAny(st -> st != first);   // asks the palette, not the blocks
            int number = numbers.computeIfAbsent(first, st -> add(scene, st));
            for (int y = Math.max(y0, sy); y <= Math.min(y1, sy + 15); y++) {
                for (int z = Math.max(b[2], sz); z <= Math.min(b[5], sz + 15); z++) {
                    int row = scene.cellAt(Math.max(b[0], sx), y, z);
                    for (int x = Math.max(b[0], sx); x <= Math.min(b[3], sx + 15); x++, row++) {
                        if (!uniform) number = numbers.computeIfAbsent(s.states().get(x & 15, y & 15, z & 15), st -> add(scene, st));
                        scene.set(row, number);
                    }
                }
            }
        }
        return scene;
    }

    private static int add(ObjectScene scene, BlockState state) {
        Set<String> tags = new HashSet<>();
        state.streamTags().forEach(t -> tags.add(t.id().toString()));
        return scene.addState(new PlatformBlock(Registries.BLOCK.getId(state.getBlock()).toString(),
            FabricBlockStates.propertiesOf(state)), tags);
    }
}
