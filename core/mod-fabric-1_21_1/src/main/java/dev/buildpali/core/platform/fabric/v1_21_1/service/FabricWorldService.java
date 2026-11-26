package dev.buildpali.core.platform.fabric.v1_21_1.service;
import java.util.Optional;
import net.minecraft.block.BlockState;
import net.minecraft.registry.Registries;
import net.minecraft.util.Identifier;


import dev.buildpali.api.io.WorldAccess;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.api.world.impl.SimpleBlock;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.state.property.Property;
import net.minecraft.util.math.BlockPos;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.platform.fabric.v1_21_1.command.categories.UtilCommands;
import dev.buildpali.core.platform.fabric.v1_21_1.util.DeferredLighting;
import dev.buildpali.core.platform.fabric.v1_21_1.util.PlacementPhysics;

/**
 * Fabric 월드 접근 서비스
 */
public class FabricWorldService implements WorldAccess {

    private static final Logger LOGGER = LoggerFactory.getLogger("buildpali-core");

    private final ServerWorld world;
    /** Player UUID string — used for fast-mode check. May be null for non-player operations. */
    private String playerId = null;

    public FabricWorldService(ServerWorld world) {
        this.world = Objects.requireNonNull(world);
    }

    /** Sets the acting player ID for fast-mode checking. */
    public FabricWorldService withPlayer(String playerId) {
        this.playerId = playerId;
        return this;
    }

    /**
     * 주어진 위치의 블록 가져오기 (모든 속성 포함)
     */
    @Override
    public Block getBlock(BlockPos3i pos) {
        try {
            BlockPos mcPos = new BlockPos(pos.getX(), pos.getY(), pos.getZ());
            BlockState state = world.getBlockState(mcPos);
            String blockId = Registries.BLOCK
                .getId(state.getBlock()).toString();

            // 모든 블록 속성 캡처 (facing, axis, half, open 등)
            Map<String, String> properties = new HashMap<>();
            for (Property<?> property : state.getProperties()) {
                properties.put(property.getName(), getPropertyValueString(state, property));
            }

            return SimpleBlock.of(blockId, properties);
        } catch (Exception e) {
            LOGGER.error("Failed to get block at {}", pos, e);
            throw new RuntimeException(e);
        }
    }

    @SuppressWarnings("unchecked")
    private static <T extends Comparable<T>> String getPropertyValueString(
            BlockState state, Property<T> property) {
        return property.name(state.get(property));
    }

    /**
     * 주어진 위치에 블록 설정 (모든 블록 및 속성 지원)
     */
    @Override
    public void setBlock(BlockPos3i pos, Block block) {
        try {
            BlockPos mcPos = new BlockPos(pos.getX(), pos.getY(), pos.getZ());

            String blockId = block.getId();
            Identifier identifier = Identifier.tryParse(blockId);
            if (identifier == null) {
                LOGGER.warn("Invalid block ID: {}", blockId);
                return;
            }

            net.minecraft.block.Block mcBlock = Registries.BLOCK.get(identifier);

            if (mcBlock == null) {
                LOGGER.warn("Block not found in registry: {}", blockId);
                return;
            }

            // 기본 상태로 시작
            BlockState state = mcBlock.getDefaultState();

            // 블록 속성 적용 (facing, axis, half, open 등)
            Map<String, String> properties = block.getProperties();
            if (properties != null && !properties.isEmpty()) {
                for (Map.Entry<String, String> entry : properties.entrySet()) {
                    state = applyProperty(state, entry.getKey(), entry.getValue());
                }
            }

            // ── Fast mode: skip neighbour updates for speed ──────────────────
            // Normal:  flags = NOTIFY_LISTENERS(2) only (block updates fire normally)
            // Fast:    flags = NOTIFY_LISTENERS(2) | SKIP_DROPS(4) | NO_REDRAW(32)
            //          This suppresses: neighbour block updates, redstone, lighting recalc
            //          Trade-off: running //fast off afterwards re-enables everything.
            boolean fastMode = playerId != null &&
                UtilCommands
                    .isFastMode(playerId);
            int flags = fastMode
                ? (net.minecraft.block.Block.NOTIFY_LISTENERS   // 2: sync to clients
                 | net.minecraft.block.Block.SKIP_DROPS         // 4: no item drops
                 | net.minecraft.block.Block.FORCE_STATE)       // 16: skip neighbor updates
                : (net.minecraft.block.Block.NOTIFY_LISTENERS
                 | net.minecraft.block.Block.FORCE_STATE);

            PlacementPhysics.clearBlockEntityForReplace(world, mcPos, state);
            world.setBlockState(mcPos, state, flags);
            if (!fastMode) {
                DeferredLighting.add(world, mcPos);
            }
        } catch (Exception e) {
            LOGGER.error("Failed to set block at {}", pos, e);
        }
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static BlockState applyProperty(
            BlockState state, String propertyName, String value) {
        for (Property<?> property : state.getProperties()) {
            if (property.getName().equals(propertyName)) {
                Optional<?> optional = property.parse(value);
                if (optional.isPresent()) {
                    return state.with((Property) property, (Comparable) optional.get());
                }
            }
        }
        return state;
    }

    @Override
    public String getWorldName() {
        return world.getRegistryKey().getValue().toString();
    }

    @Override
    public void flush() {
        // Fabric는 즉시 적용하므로 flush 불필요
    }
}


