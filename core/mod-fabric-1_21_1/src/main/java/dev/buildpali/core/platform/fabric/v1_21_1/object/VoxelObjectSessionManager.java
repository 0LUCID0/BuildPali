package dev.buildpali.core.platform.fabric.v1_21_1.object;

import dev.buildpali.api.clipboard.ClipboardBlockEntry;
import dev.buildpali.api.object.VoxelObject;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.registry.Registries;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.state.property.Property;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;

import java.lang.reflect.Method;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Session manager for recognized and manipulated VoxelObjects per player.
 */
public final class VoxelObjectSessionManager {

    private static final VoxelObjectSessionManager INSTANCE = new VoxelObjectSessionManager();

    // Map: Player UUID -> Map: Object ID -> VoxelObject
    private final Map<String, Map<String, VoxelObject>> playerObjects = new ConcurrentHashMap<>();

    // Map: Player UUID -> Selected Object ID
    private final Map<String, String> selectedObjects = new ConcurrentHashMap<>();

    private VoxelObjectSessionManager() {}

    public static VoxelObjectSessionManager getInstance() {
        return INSTANCE;
    }

    /**
     * Registers a list of segmented objects for a player session.
     */
    public void registerObjects(String playerUuid, List<VoxelObject> objects) {
        Map<String, VoxelObject> map = new LinkedHashMap<>();
        int index = 1;
        for (VoxelObject obj : objects) {
            String key = "obj-" + index++;
            map.put(key, obj);
        }
        playerObjects.put(playerUuid, map);

        if (!map.isEmpty()) {
            selectedObjects.put(playerUuid, map.keySet().iterator().next());
        } else {
            selectedObjects.remove(playerUuid);
        }
    }

    /**
     * Gets all registered objects for the player.
     */
    public Map<String, VoxelObject> getObjects(String playerUuid) {
        Map<String, VoxelObject> map = playerObjects.get(playerUuid);
        return map != null ? Collections.unmodifiableMap(map) : Collections.emptyMap();
    }

    /**
     * Selects an object by key or index.
     */
    public VoxelObject selectObject(String playerUuid, String keyOrIndex) {
        Map<String, VoxelObject> map = playerObjects.get(playerUuid);
        if (map == null || map.isEmpty()) return null;

        // Try direct key
        if (map.containsKey(keyOrIndex)) {
            selectedObjects.put(playerUuid, keyOrIndex);
            return map.get(keyOrIndex);
        }

        // Try numeric index (1-based)
        try {
            int idx = Integer.parseInt(keyOrIndex) - 1;
            List<String> keys = new ArrayList<>(map.keySet());
            if (idx >= 0 && idx < keys.size()) {
                String targetKey = keys.get(idx);
                selectedObjects.put(playerUuid, targetKey);
                return map.get(targetKey);
            }
        } catch (NumberFormatException ignored) {}

        return null;
    }

    /**
     * Gets the currently selected object for the player.
     */
    public VoxelObject getSelectedObject(String playerUuid) {
        String selectedKey = selectedObjects.get(playerUuid);
        if (selectedKey == null) return null;

        Map<String, VoxelObject> map = playerObjects.get(playerUuid);
        return map != null ? map.get(selectedKey) : null;
    }

    public String getSelectedObjectId(String playerUuid) {
        return selectedObjects.get(playerUuid);
    }

    public void deselect(String playerUuid) {
        selectedObjects.remove(playerUuid);
    }

    public Map.Entry<String, VoxelObject> selectNext(String playerUuid) {
        Map<String, VoxelObject> map = playerObjects.get(playerUuid);
        if (map == null || map.isEmpty()) return null;
        List<String> keys = new ArrayList<>(map.keySet());
        String cur = selectedObjects.get(playerUuid);
        int idx = cur != null ? keys.indexOf(cur) : -1;
        int nextIdx = (idx + 1) % keys.size();
        String nextKey = keys.get(nextIdx);
        selectedObjects.put(playerUuid, nextKey);
        return new AbstractMap.SimpleEntry<>(nextKey, map.get(nextKey));
    }

    public Map.Entry<String, VoxelObject> selectPrev(String playerUuid) {
        Map<String, VoxelObject> map = playerObjects.get(playerUuid);
        if (map == null || map.isEmpty()) return null;
        List<String> keys = new ArrayList<>(map.keySet());
        String cur = selectedObjects.get(playerUuid);
        int idx = cur != null ? keys.indexOf(cur) : 0;
        int prevIdx = (idx - 1 + keys.size()) % keys.size();
        String prevKey = keys.get(prevIdx);
        selectedObjects.put(playerUuid, prevKey);
        return new AbstractMap.SimpleEntry<>(prevKey, map.get(prevKey));
    }

    /**
     * Finds which registered object is at or encompasses the given target block position.
     */
    public Map.Entry<String, VoxelObject> findObjectAt(String playerUuid, BlockPos targetPos) {
        Map<String, VoxelObject> map = playerObjects.get(playerUuid);
        if (map == null || map.isEmpty()) return null;

        // 1. Direct block voxel hit
        for (Map.Entry<String, VoxelObject> entry : map.entrySet()) {
            VoxelObject obj = entry.getValue();
            BlockPos3i pivot = obj.pivot();
            BlockPos3i rel = new BlockPos3i(targetPos.getX() - pivot.getX(), targetPos.getY() - pivot.getY(), targetPos.getZ() - pivot.getZ());
            if (obj.blocks().containsKey(rel)) {
                return entry;
            }
        }

        // 2. Bounding box enclosure
        for (Map.Entry<String, VoxelObject> entry : map.entrySet()) {
            VoxelObject obj = entry.getValue();
            BlockPos3i min = obj.minBound();
            BlockPos3i max = obj.maxBound();
            if (targetPos.getX() >= min.getX() && targetPos.getX() <= max.getX() &&
                targetPos.getY() >= min.getY() && targetPos.getY() <= max.getY() &&
                targetPos.getZ() >= min.getZ() && targetPos.getZ() <= max.getZ()) {
                return entry;
            }
        }

        return null;
    }

    /**
     * Applies an object modification to the Minecraft world and updates the session.
     */
    public int applyModification(ServerPlayerEntity player, ServerWorld world,
                                 VoxelObject oldObj, VoxelObject newObj, boolean isCopy) {
        String playerUuid = player.getUuidAsString();

        // 1. Calculate positions to clear if not copying
        if (!isCopy && oldObj != null) {
            BlockPos3i oldPivot = oldObj.pivot();
            BlockPos3i newPivot = newObj.pivot();

            Set<BlockPos> newWorldPositions = new HashSet<>();
            for (BlockPos3i rel : newObj.blocks().keySet()) {
                newWorldPositions.add(new BlockPos(newPivot.getX() + rel.getX(), newPivot.getY() + rel.getY(), newPivot.getZ() + rel.getZ()));
            }

            for (BlockPos3i rel : oldObj.blocks().keySet()) {
                BlockPos oldPos = new BlockPos(oldPivot.getX() + rel.getX(), oldPivot.getY() + rel.getY(), oldPivot.getZ() + rel.getZ());
                if (!newWorldPositions.contains(oldPos)) {
                    world.setBlockState(oldPos, Blocks.AIR.getDefaultState(), net.minecraft.block.Block.NOTIFY_ALL);
                }
            }
        }

        // 2. Place new blocks in world
        BlockPos3i newPivot = newObj.pivot();
        int placedCount = 0;
        BlockPos.Mutable mutablePos = new BlockPos.Mutable();

        for (Map.Entry<BlockPos3i, ClipboardBlockEntry> entry : newObj.blocks().entrySet()) {
            BlockPos3i rel = entry.getKey();
            mutablePos.set(newPivot.getX() + rel.getX(), newPivot.getY() + rel.getY(), newPivot.getZ() + rel.getZ());

            BlockState state = toBlockState(entry.getValue().block());
            if (state != null) {
                world.setBlockState(mutablePos, state, net.minecraft.block.Block.NOTIFY_ALL);
                placedCount++;
            }
        }

        // 3. Update player session registry
        Map<String, VoxelObject> map = playerObjects.computeIfAbsent(playerUuid, k -> new LinkedHashMap<>());
        String selectedKey = selectedObjects.get(playerUuid);

        if (isCopy) {
            String newKey = "obj-" + (map.size() + 1);
            map.put(newKey, newObj);
            selectedObjects.put(playerUuid, newKey);
        } else if (selectedKey != null && map.containsKey(selectedKey)) {
            map.put(selectedKey, newObj);
        } else {
            String newKey = "obj-" + (map.size() + 1);
            map.put(newKey, newObj);
            selectedObjects.put(playerUuid, newKey);
        }

        return placedCount;
    }

    /**
     * Deletes an object: removes blocks from world and unregisters it.
     */
    public int deleteObject(ServerPlayerEntity player, ServerWorld world, VoxelObject obj) {
        String playerUuid = player.getUuidAsString();
        BlockPos3i pivot = obj.pivot();
        int cleared = 0;
        BlockPos.Mutable mutablePos = new BlockPos.Mutable();

        for (BlockPos3i rel : obj.blocks().keySet()) {
            mutablePos.set(pivot.getX() + rel.getX(), pivot.getY() + rel.getY(), pivot.getZ() + rel.getZ());
            world.setBlockState(mutablePos, Blocks.AIR.getDefaultState(), net.minecraft.block.Block.NOTIFY_ALL);
            cleared++;
        }

        Map<String, VoxelObject> map = playerObjects.get(playerUuid);
        if (map != null) {
            String selectedKey = selectedObjects.get(playerUuid);
            if (selectedKey != null) {
                map.remove(selectedKey);
                selectedObjects.remove(playerUuid);
            }
        }

        return cleared;
    }

    private static BlockState toBlockState(Block block) {
        if (block == null) return Blocks.AIR.getDefaultState();
        String idStr = block.getId();
        if (idStr == null || idStr.isEmpty()) return Blocks.AIR.getDefaultState();

        Identifier id = Identifier.tryParse(idStr.contains(":") ? idStr : "minecraft:" + idStr);
        if (id == null) return Blocks.AIR.getDefaultState();

        net.minecraft.block.Block mcBlock = Registries.BLOCK.get(id);
        if (mcBlock == Blocks.AIR) return Blocks.AIR.getDefaultState();

        BlockState state = mcBlock.getDefaultState();
        Map<String, String> props = block.getProperties();
        if (props != null && !props.isEmpty()) {
            for (Map.Entry<String, String> e : props.entrySet()) {
                Property<?> prop = mcBlock.getStateManager().getProperty(e.getKey());
                if (prop == null) continue;
                Optional<?> parsed = prop.parse(e.getValue());
                if (parsed.isPresent()) {
                    try {
                        Method withMethod = BlockState.class.getMethod("with", Property.class, Comparable.class);
                        state = (BlockState) withMethod.invoke(state, prop, parsed.get());
                    } catch (Throwable ignored) {}
                }
            }
        }
        return state;
    }
}
