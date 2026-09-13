package dev.buildpali.core.platform.fabric.v1_21_1.io;
import dev.buildpali.api.world.EntityData;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.logging.Logger;
import net.minecraft.block.Blocks;


import dev.buildpali.api.io.WorldAccess;
import dev.buildpali.core.platform.fabric.v1_21_1.world.FabricBlockStates;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.api.world.impl.SimpleBlock;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Identifier;
import net.minecraft.registry.Registries;
import net.minecraft.block.BlockState;
import net.minecraft.util.math.BlockPos;
import net.minecraft.state.property.Property;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.nbt.NbtList;
import net.minecraft.nbt.NbtElement;
import net.minecraft.nbt.NbtString;

import java.util.Collections;
import java.util.Map;
import java.util.HashMap;
import java.util.Objects;
import dev.buildpali.api.world.BlockPos3i;

/**
 * Minimal WorldAccess adapter for Fabric server worlds.
 * Provides get/set using block resource IDs and preserves state properties where possible.
 */
public class FabricWorldAccess implements WorldAccess {
    private final ServerWorld world;
    /** What placements set off — see SideEffects. Reads don't care. */
    private final dev.buildpali.core.platform.fabric.v1_21_1.util.SideEffects.Settings effects;
    private static final Logger LOGGER = Logger.getLogger(FabricWorldAccess.class.getName());

    /** Physics on: for reading, and for writers with no player to ask. */
    public FabricWorldAccess(ServerWorld world) {
        this(world, true);
    }

    /** false: BuildPali's defaults, nothing around a placed block reacts (see PlacementPhysics). */
    public FabricWorldAccess(ServerWorld world, boolean physics) {
        this(world, physics ? dev.buildpali.core.platform.fabric.v1_21_1.util.SideEffects.ALL_ON
            : dev.buildpali.core.platform.fabric.v1_21_1.util.SideEffects.DEFAULTS);
    }

    /** A player's writer: {@code SideEffects.of(playerId)} as the edit starts. */
    public FabricWorldAccess(ServerWorld world, dev.buildpali.core.platform.fabric.v1_21_1.util.SideEffects.Settings effects) {
        this.world = world;
        this.effects = effects;
    }

    /** The biome at {@code pos}, for biome masks ($plains). */
    @Override
    public String getBiome(BlockPos3i pos) {
        try {
            return world.getBiome(new BlockPos(pos.getX(), pos.getY(), pos.getZ()))
                .getKey().map(k -> k.getValue().toString()).orElse(null);
        } catch (Throwable t) {
            return null;
        }
    }

    @Override
    public dev.buildpali.api.world.Block getBlock(BlockPos3i pos) {
        try {
            BlockPos bp = new BlockPos(pos.getX(), pos.getY(), pos.getZ());
            BlockState st = world.getBlockState(bp);
            Identifier id = Registries.BLOCK.getId(st.getBlock());
            String sid = Objects.toString(id, "minecraft:air");

            // State properties, spelled the way Property.parse reads them back.
            Map<String, String> props = FabricBlockStates.propertiesOf(st);

            // Block-entity data (chest contents, sign text, ...). The old reflective lookup of
            // createNbt()/writeNbt(NbtCompound) matched no 1.21 signature, so this was always
            // null and copy/paste/undo emptied every container and blanked every sign.
            NbtCompound beNbt = null;
            BlockEntity be = world.getBlockEntity(bp);
            if (be != null) {
                beNbt = be.createNbtWithId(world.getRegistryManager());   // id: .schem needs the type
            }

            return new PlatformBlock(sid, Collections.unmodifiableMap(props), beNbt);
        } catch (Throwable t) {
            return new PlatformBlock("minecraft:air", Collections.emptyMap());
        }
    }

    @Override
    public void setBlock(BlockPos3i pos, Block block) {
        if (block == null) return;
        try {
            int bottomY = world.getBottomY();
            int topY = world.getTopY();
            if (pos.getY() < bottomY || pos.getY() >= topY) {
                LOGGER.warning("setBlock out of world bounds: " + pos + " (worldY=" + bottomY + ".." + (topY - 1) + ")");
                return;
            }
            String idStr = block.getId();
            Identifier id = Identifier.tryParse(idStr);
            if (id == null) {
                LOGGER.warning("Invalid block id: " + idStr + " at " + pos);
            }
            net.minecraft.block.Block mcBlock = null;
            if (id != null) {
                mcBlock = Registries.BLOCK.get(id);
            }
            if (mcBlock == null) {
                LOGGER.warning("Block not found in registry: " + idStr + " at " + pos + " (placing air)");
                mcBlock = Blocks.AIR;
            }
            // Properties (facing, axis, half, ...) — without them every paste and undo
            // put stairs/logs/doors back in their default orientation.
            BlockState state = FabricBlockStates.withProperties(mcBlock.getDefaultState(), block.getProperties());

            final BlockPos bp = new BlockPos(pos.getX(), pos.getY(), pos.getZ());
            final NbtCompound beData = FabricBlockStates.blockEntityNbt(block);   // captured, or read from a file
            // Schedule on the server thread when off it; on it, place now. server.execute() alone
            // queues even on the server thread while a task runs (a packet handler, say), so an
            // edit's writes landed after the edit had "finished" — and the next queued edit read
            // the block from before them (two state flips in a row: the second undid the first).
            var srv = world.getServer();
            if (srv != null && !srv.isOnThread()) {
                srv.execute(() -> place(bp, state, beData, idStr));
            } else {
                place(bp, state, beData, idStr);
            }
        } catch (Throwable ignored) {}
    }

    /**
     * Sets the state, then restores block-entity data if the block carried any.
     * Inventories are emptied before a replace: vanilla scatters a replaced chest's
     * items on the ground, and now that undo restores contents, that would duplicate
     * them (WorldEdit clears Clearable block entities the same way).
     */
    private void place(BlockPos bp, BlockState state, NbtCompound beData, String idStr) {
        // Side effects as flags where vanilla has one (neighbors, validation, the listener
        // call that re-paths mobs); the rest are dropped inside the placement's scope. With
        // BuildPali's defaults: exact state, nothing around it reacts (see PlacementPhysics).
        boolean ai = effects.on(dev.buildpali.core.platform.fabric.v1_21_1.util.SideEffects.Effect.ENTITY_AI);
        int flags = (effects.on(dev.buildpali.core.platform.fabric.v1_21_1.util.SideEffects.Effect.NEIGHBORS) ? net.minecraft.block.Block.NOTIFY_NEIGHBORS : 0)
            | (ai ? net.minecraft.block.Block.NOTIFY_LISTENERS : 0)
            | (effects.on(dev.buildpali.core.platform.fabric.v1_21_1.util.SideEffects.Effect.VALIDATION) ? 0 : net.minecraft.block.Block.FORCE_STATE);
        dev.buildpali.core.platform.fabric.v1_21_1.util.PlacementPhysics.placing(bp, effects,
            () -> placeNow(bp, state, beData, idStr, flags));
        // entity AI off: no listener call, but clients still need the block
        if (!ai) world.getChunkManager().markForUpdate(bp);
        if (effects.get(dev.buildpali.core.platform.fabric.v1_21_1.util.SideEffects.Effect.LIGHTING)
                == dev.buildpali.core.platform.fabric.v1_21_1.util.SideEffects.State.DELAYED) {
            dev.buildpali.core.platform.fabric.v1_21_1.util.DeferredLighting.add(world, bp);
        }
    }

    private void placeNow(BlockPos bp, BlockState state, NbtCompound beData, String idStr, int flags) {
        try {
            net.minecraft.util.Clearable.clear(world.getBlockEntity(bp));
            if (!world.setBlockState(bp, state, flags)) {
                LOGGER.warning("setBlockState returned false at " + bp + " for " + idStr);
            }
            if (beData != null && !beData.isEmpty()) {
                BlockEntity be = world.getBlockEntity(bp);
                if (be != null) {
                    be.read(beData, world.getRegistryManager());
                    be.markDirty();
                    // clients render signs, banners, heads... from the synced block entity
                    world.updateListeners(bp, state, state, net.minecraft.block.Block.NOTIFY_LISTENERS);
                }
            }
        } catch (Throwable t) {
            LOGGER.warning("setBlock failed at " + bp + " for " + idStr + ": " + t.getMessage());
        }
    }

    @Override
    public void setBlockPacked(long packedPos, int blockId) {
        // Unpack coordinates from packed format
        try {
            int x = (int) ((packedPos >>> 38) & ((1L << 26) - 1L));
            int z = (int) ((packedPos >>> 12) & ((1L << 26) - 1L));
            int y = (int) (packedPos & ((1L << 12) - 1L));

            BlockPos3i pos = new BlockPos3i(x, y, z);
            BlockPos mcPos = new BlockPos(x, y, z);

            // Try GlobalBlockPalette first to get Block object
            Block block = null;
            try {
                Class<?> paletteClass = Class.forName("dev.buildpali.core.logic.palette.GlobalBlockPalette");
                Object blockObj = paletteClass.getMethod("getBlock", int.class).invoke(null, blockId);
                if (blockObj instanceof Block) {
                    block = (Block) blockObj;
                }
            } catch (Exception ignored) {}

            if (block != null) {
                // GlobalBlockPalette에서 가져온 블록 사용
                setBlock(pos, block);
                return;
            }

            // GlobalBlockPalette 없이도 작동하도록 fallback 추가
            // blockId로부터 블록을 재구성할 수 없으므로 적어도 돌(stone)이라도 배치
            // 더 나은 방법: 캐시된 블록 정보를 사용
            try {
                Class<?> paletteClass = Class.forName("dev.buildpali.core.logic.palette.GlobalBlockPalette");
                String canonical = (String) paletteClass.getMethod("getCanonical", int.class).invoke(null, blockId);
                if (canonical != null && !canonical.isEmpty()) {
                    // 정확한 블록 ID 획득
                    Identifier id = Identifier.tryParse(canonical);
                    if (id != null) {
                        net.minecraft.block.Block mcBlock = Registries.BLOCK.get(id);
                        if (mcBlock != null) {
                            BlockState state = mcBlock.getDefaultState();
                            var srv = world.getServer();
                            if (srv != null) {
                                srv.execute(() -> world.setBlockState(mcPos, state, 3));
                            } else {
                                world.setBlockState(mcPos, state, 3);
                            }
                            return;
                        }
                    }
                }
            } catch (Exception ignored) {}

            // 최후의 수단: setBlock with AIR (안전한 fallback)
            setBlock(pos, new SimpleBlock("minecraft:air", Collections.emptyMap()));
        } catch (Throwable t) {
            // Silent fail
        }
    }

    @Override
    public String getWorldName() {
        try {
            return world.getRegistryKey().getValue().toString();
        } catch (Throwable t) {
            return "unknown";
        }
    }

    @Override
    public void flush() { /* no-op */ }

    @Override
    public void spawnEntity(EntityData entity) { /* no-op */ }

    @Override
    public void removeEntity(EntityData entity) { /* no-op */ }

    @Override
    public void modifyEntity(EntityData before, EntityData after) { /* no-op */ }
}
