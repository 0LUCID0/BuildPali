package dev.buildpali.ai.platform.fabric.v1_21_1.mcp;

import dev.buildpali.api.io.WorldAccess;
import dev.buildpali.api.msg.InputException;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import dev.buildpali.ai.logic.mcp.InMemoryMcpWorldAccess;
import dev.buildpali.ai.logic.mcp.McpWorldAccess;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.api.world.impl.SimpleBlock;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.registry.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.state.property.Property;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;

/**
 * Fabric {@link McpWorldAccess} adapter backed by the active {@link ServerWorld},
 * falling back to an in-memory world when no server world is active (e.g., headless tests).
 */
public class FabricMcpWorldAccess implements McpWorldAccess {

    private static final long SERVER_THREAD_TIMEOUT_SECONDS = 5L;

    private final Supplier<ServerWorld> worldSupplier;
    private final McpWorldAccess fallback;

    public FabricMcpWorldAccess(Supplier<ServerWorld> worldSupplier) {
        this(worldSupplier, new InMemoryMcpWorldAccess("fabric-fallback", -64, 319));
    }

    public FabricMcpWorldAccess(Supplier<ServerWorld> worldSupplier, McpWorldAccess fallback) {
        this.worldSupplier = worldSupplier;
        this.fallback = Objects.requireNonNull(fallback, "fallback");
    }

    @Override
    public String getBlockId(BlockPos3i pos) {
        return getBlock(pos).getId();
    }

    @Override
    public void setBlockId(BlockPos3i pos, String blockId) {
        setBlock(pos, SimpleBlock.of(InMemoryMcpWorldAccess.normalizeBlockId(blockId)));
    }

    @Override
    public Block getBlock(BlockPos3i pos) {
        if (pos == null) {
            return SimpleBlock.of("minecraft:air");
        }
        ServerWorld world = currentWorld();
        if (world == null) {
            return fallback.getBlock(pos);
        }
        BlockPos bp = new BlockPos(pos.getX(), pos.getY(), pos.getZ());
        BlockState state = supplyOnServerThread(world, () -> world.getBlockState(bp));
        if (state == null) {
            return SimpleBlock.of("minecraft:air");
        }
        String id = Objects.toString(Registries.BLOCK.getId(state.getBlock()), "minecraft:air");
        Map<String, String> props = propertiesOf(state);
        return props.isEmpty() ? SimpleBlock.of(id) : SimpleBlock.of(id, props);
    }

    @Override
    public void setBlock(BlockPos3i pos, Block block) {
        if (pos == null || block == null) {
            return;
        }
        ServerWorld world = currentWorld();
        if (world == null) {
            fallback.setBlock(pos, block);
            return;
        }
        if (pos.getY() < world.getBottomY() || pos.getY() >= world.getTopY()) {
            return;
        }
        String normalized = InMemoryMcpWorldAccess.normalizeBlockId(block.getId());
        Identifier id = Identifier.tryParse(normalized);
        net.minecraft.block.Block mcBlock = id != null ? Registries.BLOCK.get(id) : Blocks.AIR;
        if (mcBlock == null) {
            mcBlock = Blocks.AIR;
        }
        BlockState state = withProperties(mcBlock.getDefaultState(), block.getProperties());
        BlockPos bp = new BlockPos(pos.getX(), pos.getY(), pos.getZ());
        runOnServerThread(world, () -> world.setBlockState(bp, state, net.minecraft.block.Block.NOTIFY_ALL));
    }

    /** The world an undone edit was made in: the active one follows who used /bp ai mcp last. */
    @Override
    public WorldAccess in(String worldName) {
        ServerWorld now = currentWorld();
        Identifier id = Identifier.tryParse(worldName);
        ServerWorld there = now == null || id == null ? null : now.getServer().getWorld(RegistryKey.of(RegistryKeys.WORLD, id));
        if (there == null) throw new InputException("msg.history.world_gone", "The world of this edit is not there: " + worldName, "world", worldName);
        return new FabricMcpWorldAccess(() -> there);
    }

    @Override
    public String getWorldName() {
        ServerWorld world = currentWorld();
        return world != null ? world.getRegistryKey().getValue().toString() : fallback.getWorldName();
    }

    @Override
    public int getMinY() {
        ServerWorld world = currentWorld();
        return world != null ? world.getBottomY() : fallback.getMinY();
    }

    @Override
    public int getMaxY() {
        ServerWorld world = currentWorld();
        return world != null ? world.getTopY() - 1 : fallback.getMaxY();
    }

    @Override
    public void flush() {
        ServerWorld world = currentWorld();
        if (world == null) {
            fallback.flush();
            return;
        }
        MinecraftServer server = world.getServer();
        if (server != null && !server.isOnThread() && !server.isStopped()) {
            CompletableFuture<Void> barrier = new CompletableFuture<>();
            server.execute(() -> barrier.complete(null));
            await(barrier, null);
        }
    }

    private ServerWorld currentWorld() {
        return worldSupplier != null ? worldSupplier.get() : null;
    }

    private static <T> T supplyOnServerThread(ServerWorld world, Supplier<T> action) {
        MinecraftServer server = world.getServer();
        if (server == null || server.isOnThread()) {
            return action.get();
        }
        if (server.isStopped()) {
            return null;
        }
        CompletableFuture<T> future = CompletableFuture.supplyAsync(action, server);
        return await(future, null);
    }

    private static void runOnServerThread(ServerWorld world, Runnable action) {
        MinecraftServer server = world.getServer();
        if (server == null || server.isOnThread()) {
            action.run();
            return;
        }
        if (server.isStopped()) {
            return;
        }
        CompletableFuture<Void> future = CompletableFuture.runAsync(action, server);
        await(future, null);
    }

    private static <T> T await(CompletableFuture<T> future, T defaultValue) {
        try {
            return future.get(SERVER_THREAD_TIMEOUT_SECONDS, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return defaultValue;
        } catch (Exception e) {
            return defaultValue;
        }
    }

    private static Map<String, String> propertiesOf(BlockState state) {
        if (state == null || state.getProperties().isEmpty()) {
            return Collections.emptyMap();
        }
        Map<String, String> props = new LinkedHashMap<>();
        for (Property<?> property : state.getProperties()) {
            props.put(property.getName(), propertyValueName(state, property));
        }
        return Collections.unmodifiableMap(props);
    }

    private static <T extends Comparable<T>> String propertyValueName(BlockState state, Property<T> property) {
        return property.name(state.get(property));
    }

    private static BlockState withProperties(BlockState base, Map<String, String> props) {
        if (base == null || props == null || props.isEmpty()) {
            return base;
        }
        BlockState state = base;
        for (Map.Entry<String, String> entry : props.entrySet()) {
            Property<?> prop = state.getBlock().getStateManager().getProperty(entry.getKey());
            if (prop != null && entry.getValue() != null) {
                state = applyProperty(state, prop, entry.getValue());
            }
        }
        return state;
    }

    private static <T extends Comparable<T>> BlockState applyProperty(BlockState state, Property<T> prop, String value) {
        Optional<T> parsed = prop.parse(value);
        return parsed.isPresent() ? state.with(prop, parsed.get()) : state;
    }
}
