package dev.buildpali.core.platform.fabric.v1_21_1.world;

import net.minecraft.block.BlockEntityProvider;
import net.minecraft.block.BlockState;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.fluid.Fluid;
import net.minecraft.fluid.FluidState;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.registry.DynamicRegistryManager;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.resource.featuretoggle.FeatureSet;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.util.TypeFilter;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.Heightmap;
import net.minecraft.world.LocalDifficulty;
import net.minecraft.world.StructureWorldAccess;
import net.minecraft.world.WorldProperties;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.biome.source.BiomeAccess;
import net.minecraft.world.border.WorldBorder;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.ChunkManager;
import net.minecraft.world.chunk.ChunkStatus;
import net.minecraft.world.chunk.light.LightingProvider;
import net.minecraft.world.dimension.DimensionType;
import net.minecraft.world.event.GameEvent;
import net.minecraft.world.tick.QueryableTickScheduler;

import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import net.minecraft.block.Block;

/**
 * A world for vanilla features and structures to generate into without touching the real
 * one: reads see the real world under whatever was written, and every write stays in this
 * overlay. The caller copies {@link #states()} into an edit session, which is what makes a
 * placed feature or structure undoable (WorldEdit's /feature and /structure do the same
 * through their EditSession).
 *
 * <p>Block entities placed here are world-less, as they are during world generation.
 * Entities (a structure's villagers, armour stands) are not spawned: nothing could undo
 * them. Features that write chunk sections directly (ores) bypass any world view and must
 * not be run through this.</p>
 */
public final class OverlayStructureWorld implements StructureWorldAccess {

    private final ServerWorld world;
    private final Map<BlockPos, BlockState> states = new LinkedHashMap<>();
    private final Map<BlockPos, BlockEntity> blockEntities = new HashMap<>();

    public OverlayStructureWorld(ServerWorld world) {
        this.world = world;
    }

    /** Every cell written, in the order first written, with the state it ended with. */
    public Map<BlockPos, BlockState> states() {
        return Collections.unmodifiableMap(states);
    }

    /** The block entity data (with its id) a written cell ends with, or null. */
    public NbtCompound blockEntityNbt(BlockPos pos) {
        BlockEntity be = blockEntities.get(pos);
        return be == null ? null : be.createNbtWithId(world.getRegistryManager());
    }

    // ---- blocks: the overlay over the world ----

    @Override
    public BlockState getBlockState(BlockPos pos) {
        BlockState s = states.get(pos);
        return s != null ? s : world.getBlockState(pos);
    }

    @Override
    public FluidState getFluidState(BlockPos pos) {
        BlockState s = states.get(pos);
        return s != null ? s.getFluidState() : world.getFluidState(pos);
    }

    @Override
    public BlockEntity getBlockEntity(BlockPos pos) {
        if (states.containsKey(pos)) return blockEntities.get(pos);
        // one already in the world: hand out a copy, written back with the rest
        BlockEntity real = world.getBlockEntity(pos);
        if (real == null) return null;
        BlockPos key = pos.toImmutable();
        BlockEntity copy = BlockEntity.createFromNbt(key, real.getCachedState(),
                real.createNbtWithIdentifyingData(world.getRegistryManager()), world.getRegistryManager());
        if (copy == null) return null;
        states.put(key, real.getCachedState());
        blockEntities.put(key, copy);
        return copy;
    }

    @Override
    public boolean setBlockState(BlockPos pos, BlockState state, int flags, int maxUpdateDepth) {
        if (isOutOfHeightLimit(pos)) return false;
        BlockPos key = pos.toImmutable();
        states.put(key, state);
        blockEntities.remove(key);
        if (state.hasBlockEntity() && state.getBlock() instanceof BlockEntityProvider provider) {
            BlockEntity be = provider.createBlockEntity(key, state);
            if (be != null) blockEntities.put(key, be);
        }
        return true;
    }

    @Override
    public boolean removeBlock(BlockPos pos, boolean move) {
        return setBlockState(pos, getFluidState(pos).getBlockState(), 3);
    }

    @Override
    public boolean breakBlock(BlockPos pos, boolean drop, Entity breakingEntity, int maxUpdateDepth) {
        if (getBlockState(pos).isAir()) return false;
        return setBlockState(pos, getFluidState(pos).getBlockState(), 3, maxUpdateDepth);
    }

    @Override
    public boolean testBlockState(BlockPos pos, Predicate<BlockState> state) {
        return state.test(getBlockState(pos));
    }

    @Override
    public boolean testFluidState(BlockPos pos, Predicate<FluidState> state) {
        return state.test(getFluidState(pos));
    }

    // ---- no effects for blocks that aren't placed yet ----

    @Override
    public void playSound(PlayerEntity source, BlockPos pos, SoundEvent sound, SoundCategory category, float volume, float pitch) {}

    @Override
    public void addParticle(ParticleEffect parameters, double x, double y, double z, double velocityX, double velocityY, double velocityZ) {}

    @Override
    public void syncWorldEvent(PlayerEntity player, int eventId, BlockPos pos, int data) {}

    @Override
    public void emitGameEvent(RegistryEntry<GameEvent> event, Vec3d emitterPos, GameEvent.Emitter emitter) {}

    // ---- everything else is the real world's ----

    @Override
    public ServerWorld toServerWorld() {
        return world;
    }

    @Override
    public long getSeed() {
        return world.getSeed();
    }

    @Override
    public float getBrightness(Direction direction, boolean shaded) {
        return world.getBrightness(direction, shaded);
    }

    @Override
    public LightingProvider getLightingProvider() {
        return world.getLightingProvider();
    }

    @Override
    public WorldBorder getWorldBorder() {
        return world.getWorldBorder();
    }

    @Override
    public List<Entity> getOtherEntities(Entity except, Box box, Predicate<? super Entity> predicate) {
        return world.getOtherEntities(except, box, predicate);
    }

    @Override
    public <T extends Entity> List<T> getEntitiesByType(TypeFilter<Entity, T> filter, Box box, Predicate<? super T> predicate) {
        return world.getEntitiesByType(filter, box, predicate);
    }

    @Override
    public List<? extends PlayerEntity> getPlayers() {
        return world.getPlayers();
    }

    @Override
    public long getTickOrder() {
        return world.getTickOrder();
    }

    // ticks land in the real world: a spring or lake starts flowing once the session writes it
    @Override
    public QueryableTickScheduler<Block> getBlockTickScheduler() {
        return world.getBlockTickScheduler();
    }

    @Override
    public QueryableTickScheduler<Fluid> getFluidTickScheduler() {
        return world.getFluidTickScheduler();
    }

    @Override
    public WorldProperties getLevelProperties() {
        return world.getLevelProperties();
    }

    @Override
    public LocalDifficulty getLocalDifficulty(BlockPos pos) {
        return world.getLocalDifficulty(pos);
    }

    @Override
    public MinecraftServer getServer() {
        return world.getServer();
    }

    @Override
    public ChunkManager getChunkManager() {
        return world.getChunkManager();
    }

    @Override
    public Random getRandom() {
        return world.getRandom();
    }

    @Override
    public Chunk getChunk(int chunkX, int chunkZ, ChunkStatus leastStatus, boolean create) {
        return world.getChunk(chunkX, chunkZ, leastStatus, create);
    }

    @Override
    public int getTopY(Heightmap.Type heightmap, int x, int z) {
        return world.getTopY(heightmap, x, z);
    }

    @Override
    public int getAmbientDarkness() {
        return world.getAmbientDarkness();
    }

    @Override
    public BiomeAccess getBiomeAccess() {
        return world.getBiomeAccess();
    }

    @Override
    public RegistryEntry<Biome> getGeneratorStoredBiome(int biomeX, int biomeY, int biomeZ) {
        return world.getGeneratorStoredBiome(biomeX, biomeY, biomeZ);
    }

    @Override
    public boolean isClient() {
        return false;
    }

    @Override
    public int getSeaLevel() {
        return world.getSeaLevel();
    }

    @Override
    public DimensionType getDimension() {
        return world.getDimension();
    }

    @Override
    public DynamicRegistryManager getRegistryManager() {
        return world.getRegistryManager();
    }

    @Override
    public FeatureSet getEnabledFeatures() {
        return world.getEnabledFeatures();
    }
}
