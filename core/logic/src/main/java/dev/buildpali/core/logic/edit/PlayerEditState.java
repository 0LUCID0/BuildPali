package dev.buildpali.core.logic.edit;

import dev.buildpali.api.world.BlockPos3i;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Per-player things patterns and masks read or leave behind during an edit, kept by player id
 * (the platform fills and drains them):
 * <ul>
 *   <li>the blocks in the player's hotbar, for FAWE's {@code #hotbar} pattern and mask — bound
 *       before each edit;</li>
 *   <li>the biomes FAWE's {@code $biome} pattern set, which only the platform can write — it
 *       takes them when the player's edit ends and paints them as one undoable step.</li>
 * </ul>
 */
public final class PlayerEditState {

    private static final Map<String, List<String>> HOTBARS = new ConcurrentHashMap<>();
    private static final Map<String, Map<BlockPos3i, String>> BIOMES = new ConcurrentHashMap<>();

    private PlayerEditState() {}

    /** The block ids in {@code playerId}'s hotbar (blocks only). */
    public static void bindHotbar(String playerId, List<String> blockIds) {
        if (playerId == null) return;
        if (blockIds == null || blockIds.isEmpty()) HOTBARS.remove(playerId);
        else HOTBARS.put(playerId, Collections.unmodifiableList(new ArrayList<>(blockIds)));
    }

    /** {@code playerId}'s hotbar blocks, empty when none are bound. */
    public static List<String> hotbar(String playerId) {
        List<String> ids = playerId == null ? null : HOTBARS.get(playerId);
        return ids != null ? ids : Collections.<String>emptyList();
    }

    /** A $biome pattern set {@code biomeId} at {@code pos} during {@code playerId}'s edit. */
    public static void setBiome(String playerId, BlockPos3i pos, String biomeId) {
        if (playerId == null || pos == null || biomeId == null) return;
        BIOMES.computeIfAbsent(playerId, k -> new ConcurrentHashMap<>())
            .put(BlockPos3i.of(pos.getX(), pos.getY(), pos.getZ()), biomeId);
    }

    /** Takes what {@code playerId}'s edit left to paint (empty when nothing). */
    public static Map<BlockPos3i, String> takeBiomes(String playerId) {
        Map<BlockPos3i, String> m = playerId == null ? null : BIOMES.remove(playerId);
        return m != null ? m : Collections.<BlockPos3i, String>emptyMap();
    }
}
