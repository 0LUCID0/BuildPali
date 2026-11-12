package dev.buildpali.ai.platform.fabric.v1_21_1.command.support;

import dev.buildpali.api.world.WorldVoxelReader;
import net.minecraft.block.BlockState;
import net.minecraft.registry.Registries;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.chunk.WorldChunk;

import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Thread-safe and chunk-safe Fabric {@link ServerWorld} implementation of {@link WorldVoxelReader}.
 *
 * <p>Uses {@code world.getChunkManager().getWorldChunk(cx, cz)} instead of {@code world.isChunkLoaded}
 * so off-thread agent tool loops never trigger main-thread synchronous chunk loading or block-state
 * race stalls, and caches resolved block IDs in a bounded concurrent map.</p>
 */
public final class FabricWorldVoxelReader implements WorldVoxelReader {

    private static final int MAX_CACHE_ENTRIES = 65_536;
    private static final String AIR_ID = "minecraft:air";

    private final ServerWorld world;
    private final int bottomY;
    private final int topY;
    private final ConcurrentHashMap<Long, String> blockIdCache = new ConcurrentHashMap<>();

    public FabricWorldVoxelReader(ServerWorld world) {
        this.world = Objects.requireNonNull(world, "world must not be null");
        this.bottomY = world.getBottomY();
        this.topY = world.getTopY();
    }

    @Override
    public String getBlockId(int x, int y, int z) {
        if (y < bottomY || y >= topY) {
            return AIR_ID;
        }
        long packed = BlockPos.asLong(x, y, z);
        String cached = blockIdCache.get(packed);
        if (cached != null) {
            return cached;
        }

        String resolved = readLoadedChunkBlockId(x, y, z);
        if (blockIdCache.size() < MAX_CACHE_ENTRIES) {
            blockIdCache.put(packed, resolved);
        }
        return resolved;
    }

    @Override
    public boolean isAir(int x, int y, int z) {
        String id = getBlockId(x, y, z);
        return AIR_ID.equals(id) || "minecraft:cave_air".equals(id) || "minecraft:void_air".equals(id);
    }

    private String readLoadedChunkBlockId(int x, int y, int z) {
        try {
            WorldChunk chunk = world.getChunkManager().getWorldChunk(x >> 4, z >> 4);
            if (chunk == null) {
                return AIR_ID;
            }
            BlockState state = chunk.getBlockState(new BlockPos(x, y, z));
            if (state == null || state.isAir()) {
                return AIR_ID;
            }
            return Registries.BLOCK.getId(state.getBlock()).toString();
        } catch (Exception ignored) {
            return AIR_ID;
        }
    }
}
