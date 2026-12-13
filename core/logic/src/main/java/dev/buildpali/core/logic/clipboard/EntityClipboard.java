package dev.buildpali.core.logic.clipboard;

import dev.buildpali.api.world.BlockPos3i;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Per-player entity clipboard — stores entity NBT snapshots captured during
 * {@code /bp clipboard copy -e} and replays them on {@code /bp clipboard paste}.
 *
 * <p>Each entry is a {@link EntityEntry} containing:</p>
 * <ul>
 *   <li>Entity type ID (e.g. {@code "minecraft:armor_stand"})</li>
 *   <li>Relative position from the clipboard origin</li>
 *   <li>Raw NBT compound as a {@code Map<String,Object>} (platform-agnostic)</li>
 * </ul>
 *
 * <p>The actual Fabric-side serialisation/deserialisation is handled by
 * the platform adapter in the Fabric command handler — this class only stores
 * the data.</p>
 *
 * @author BuildPali
 * @since 0.6.0
 */
public final class EntityClipboard {

    private static final Map<String, List<EntityEntry>> STORE = new ConcurrentHashMap<>();

    private EntityClipboard() {}

    // =========================================================================

    /**
     * Stores entity entries for a player, replacing any existing entries.
     *
     * @param playerId player UUID string
     * @param entries  entity records (may be empty)
     */
    public static void set(String playerId, List<EntityEntry> entries) {
        if (entries == null || entries.isEmpty()) {
            STORE.remove(playerId);
        } else {
            STORE.put(playerId, new ArrayList<>(entries));
        }
    }

    /**
     * Returns the entity entries for a player, or an empty list.
     */
    public static List<EntityEntry> get(String playerId) {
        List<EntityEntry> list = STORE.get(playerId);
        return list != null ? Collections.unmodifiableList(list) : Collections.emptyList();
    }

    /** Clears entity clipboard for a player. */
    public static void clear(String playerId) {
        STORE.remove(playerId);
    }

    /** Returns the number of entities stored for a player. */
    public static int size(String playerId) {
        List<EntityEntry> list = STORE.get(playerId);
        return list != null ? list.size() : 0;
    }

    // =========================================================================

    /**
     * Platform-agnostic entity record.
     * The {@code nbtData} map holds raw NBT values as produced by
     * {@link dev.buildpali.api.nbt.NbtCompat}.
     */
    public static final class EntityEntry {
        /** Entity type ID, e.g. {@code "minecraft:armor_stand"}. */
        public final String typeId;
        /** Position relative to the clipboard origin. */
        public final BlockPos3i relativePos;
        /** Sub-block offset within the block (0.0–1.0 per axis). */
        public final double offsetX, offsetY, offsetZ;
        /** Raw NBT data (keys → values). May be empty but never null. */
        public final Map<String, Object> nbtData;

        public EntityEntry(String typeId, BlockPos3i relativePos,
                           double offsetX, double offsetY, double offsetZ,
                           Map<String, Object> nbtData) {
            this.typeId      = typeId;
            this.relativePos = relativePos;
            this.offsetX     = offsetX;
            this.offsetY     = offsetY;
            this.offsetZ     = offsetZ;
            this.nbtData     = nbtData != null
                ? Collections.unmodifiableMap(new LinkedHashMap<>(nbtData))
                : Collections.emptyMap();
        }

        @Override
        public String toString() {
            return "EntityEntry{type=" + typeId + ", rel=" + relativePos + "}";
        }
    }
}

