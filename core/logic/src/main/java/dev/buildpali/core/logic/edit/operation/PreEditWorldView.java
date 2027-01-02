package dev.buildpali.core.logic.edit.operation;

import dev.buildpali.api.world.EntityData;
import dev.buildpali.api.io.WorldAccess;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;

/**
 * The world as an edit's masks and patterns must read it: cells the edit already handed to the queue answer with their
 * pre-edit block ({@link PreEditValues}), every other read and every write goes to the real world unchanged.
 * <p>
 * A read takes the world's block first and then looks for a remembered one, so a write landing in between is still
 * answered with the old block: the old block is remembered before the change is handed over.
 */
public final class PreEditWorldView implements WorldAccess {

    private final WorldAccess world;
    private final PreEditValues before;
    private final Runnable onLightRead;

    public PreEditWorldView(WorldAccess world, PreEditValues before) {
        this(world, before, () -> {});
    }

    /** {@code onLightRead} runs at every light read: no old light is kept, so the edit must not have written yet. */
    PreEditWorldView(WorldAccess world, PreEditValues before, Runnable onLightRead) {
        this.world = world;
        this.before = before;
        this.onLightRead = onLightRead;
    }

    /** The real world behind the view. */
    public WorldAccess world() {
        return world;
    }

    @Override
    public Block getBlock(BlockPos3i pos) {
        Block now = world.getBlock(pos);
        return before.has(pos) ? before.before(pos) : now;
    }

    @Override public String getBiome(BlockPos3i pos) { return world.getBiome(pos); }
    @Override public int lowestY() { return world.lowestY(); }
    @Override public int getBlockLight(BlockPos3i pos) { onLightRead.run(); return world.getBlockLight(pos); }
    @Override public int getSkyLight(BlockPos3i pos) { onLightRead.run(); return world.getSkyLight(pos); }
    @Override public void setBlock(BlockPos3i pos, Block block) { world.setBlock(pos, block); }
    @Override public int fillBox(int minX, int minY, int minZ, int maxX, int maxY, int maxZ, Block block) {
        return world.fillBox(minX, minY, minZ, maxX, maxY, maxZ, block);
    }
    @Override public String getWorldName() { return world.getWorldName(); }
    @Override public void flush() { world.flush(); }
    @Override public void prefetch(int minX, int minY, int minZ, int maxX, int maxY, int maxZ) {
        world.prefetch(minX, minY, minZ, maxX, maxY, maxZ);
    }

    @Override public void prefetch(int minX, int minY, int minZ, int maxX, int maxY, int maxZ, boolean includeBlockEntities) {
        world.prefetch(minX, minY, minZ, maxX, maxY, maxZ, includeBlockEntities);
    }

    @Override public void readBox(int x0, int y0, int z0, int nx, int ny, int nz, Block[] out) {
        world.readBox(x0, y0, z0, nx, ny, nz, out);
    }
    @Override public void spawnEntity(EntityData entity) { world.spawnEntity(entity); }
    @Override public void removeEntity(EntityData entity) { world.removeEntity(entity); }
    @Override public void modifyEntity(EntityData before, EntityData after) { world.modifyEntity(before, after); }
}
