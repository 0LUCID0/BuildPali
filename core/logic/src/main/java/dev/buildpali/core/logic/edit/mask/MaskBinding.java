package dev.buildpali.core.logic.edit.mask;

import dev.buildpali.api.io.WorldAccess;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;

import java.util.Map;
import java.util.function.Function;
import java.util.function.LongSupplier;

/**
 * Connects a parsed mask to the world it will be tested in and the player's selection:
 * neighbour masks (#surface, &gt;stone, #offset), state masks, biome masks and #region read
 * through it. Every place that tests a mask against the world binds it here first — before
 * this, nothing did, and those masks passed everything on their unbound default.
 */
public final class MaskBinding {

    /**
     * What a mask reads below the world's lowest layer, where the game answers air: nobody sees the underside of the
     * bedrock, so it must not count as open. Above the highest layer the game's own air stands: that is open sky.
     */
    static final String BELOW_WORLD = "buildpali:below_world";

    private MaskBinding() {}

    private static volatile Function<String, Function<BlockPos3i, Block>> clipboards = id -> null;

    /** Resolves the current clipboard once per clipboard mask, including masks nested in other expressions. */
    public static void installClipboards(Function<String, Function<BlockPos3i, Block>> provider) {
        clipboards = provider == null ? id -> null : provider;
    }

    static Function<BlockPos3i, Block> clipboard(String playerId) {
        return playerId == null ? null : clipboards.apply(playerId);
    }

    /** A world accessor over {@code world}, with {@code pos1}/{@code pos2} as the selection (either may be null). */
    public static WorldAwareMask.WorldAccessor accessor(final WorldAccess world, BlockPos3i pos1, BlockPos3i pos2) {
        return accessor(world, pos1, pos2, pos1);
    }

    /** The same, with {@code origin} as where the edit starts (a brush's clicked block). */
    public static WorldAwareMask.WorldAccessor accessor(final WorldAccess world, BlockPos3i pos1, BlockPos3i pos2,
                                                        final BlockPos3i origin) {
        return accessor(world, pos1, pos2, origin, null);
    }

    /** The same, for {@code playerId}'s edit (FAWE's #hotbar mask reads their hotbar). */
    public static WorldAwareMask.WorldAccessor accessor(final WorldAccess world, BlockPos3i pos1, BlockPos3i pos2,
                                                        final BlockPos3i origin, final String playerId) {
        return accessor(world, pos1, pos2, origin, playerId, 0L);
    }

    /** The same, with {@code seed} as the edit's seed (what a %50 mask hashes cells with). */
    public static WorldAwareMask.WorldAccessor accessor(final WorldAccess world, BlockPos3i pos1, BlockPos3i pos2,
                                                        final BlockPos3i origin, final String playerId, final long seed) {
        return accessor(world, pos1, pos2, origin, playerId, () -> seed);
    }

    private static WorldAwareMask.WorldAccessor accessor(WorldAccess world, BlockPos3i pos1, BlockPos3i pos2,
                                                         BlockPos3i origin, String playerId, LongSupplier seed) {
        final BlockPos3i min = pos1 == null || pos2 == null ? null : BlockPos3i.of(
            Math.min(pos1.getX(), pos2.getX()), Math.min(pos1.getY(), pos2.getY()), Math.min(pos1.getZ(), pos2.getZ()));
        final BlockPos3i max = pos1 == null || pos2 == null ? null : BlockPos3i.of(
            Math.max(pos1.getX(), pos2.getX()), Math.max(pos1.getY(), pos2.getY()), Math.max(pos1.getZ(), pos2.getZ()));
        return new WorldAwareMask.WorldAccessor() {
            @Override
            public String getBlockAt(BlockPos3i pos) {
                if (world != null && pos.getY() < world.lowestY()) return BELOW_WORLD;
                Block b = world == null ? null : world.getBlock(pos);
                return b == null ? "minecraft:air" : b.getId();
            }

            @Override
            public Map<String, String> getStateAt(BlockPos3i pos) {
                Block b = world == null ? null : world.getBlock(pos);
                return b == null ? null : b.getProperties();
            }

            @Override
            public String getBiomeAt(BlockPos3i pos) {
                return world == null ? null : world.getBiome(pos);
            }

            @Override
            public int getBlockLight(BlockPos3i pos) {
                return world == null ? -1 : world.getBlockLight(pos);
            }

            @Override
            public int getSkyLight(BlockPos3i pos) {
                return world == null ? -1 : world.getSkyLight(pos);
            }

            @Override
            public BlockPos3i selectionMin() {
                return min;
            }

            @Override
            public BlockPos3i selectionMax() {
                return max;
            }

            @Override
            public BlockPos3i origin() {
                return origin;
            }

            @Override
            public String playerId() {
                return playerId;
            }

            @Override
            public long seed() {
                return seed.getAsLong();
            }
        };
    }

    /** Binds {@code mask} (and every mask inside it) to {@code world} and the selection; returns it. */
    public static Mask bind(Mask mask, WorldAccess world, BlockPos3i pos1, BlockPos3i pos2) {
        if (mask == null) return null;
        return WorldAwareMask.bindIfAware(mask, accessor(world, pos1, pos2));
    }

    /** The same, with {@code origin} as where the edit starts (a brush's clicked block). */
    public static Mask bind(Mask mask, WorldAccess world, BlockPos3i pos1, BlockPos3i pos2, BlockPos3i origin) {
        if (mask == null) return null;
        return WorldAwareMask.bindIfAware(mask, accessor(world, pos1, pos2, origin));
    }

    /** The same, for {@code playerId}'s edit. */
    public static Mask bind(Mask mask, WorldAccess world, BlockPos3i pos1, BlockPos3i pos2, BlockPos3i origin, String playerId) {
        if (mask == null) return null;
        return WorldAwareMask.bindIfAware(mask, accessor(world, pos1, pos2, origin, playerId));
    }

    /** The same, with the edit's {@code seed} (a %50 mask picks its cells with it, so seed= repeats them). */
    public static Mask bind(Mask mask, WorldAccess world, BlockPos3i pos1, BlockPos3i pos2, BlockPos3i origin,
                            String playerId, long seed) {
        return bind(mask, world, pos1, pos2, origin, playerId, () -> seed);
    }

    /** Resolves the seed only for masks that use it. */
    public static Mask bind(Mask mask, WorldAccess world, BlockPos3i pos1, BlockPos3i pos2, BlockPos3i origin,
                            String playerId, LongSupplier seed) {
        if (mask == null) return null;
        return WorldAwareMask.bindIfAware(mask, accessor(world, pos1, pos2, origin, playerId, seed));
    }
}
