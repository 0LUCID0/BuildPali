package dev.buildpali.core.platform.fabric.v1_21_1.clipboard;

import dev.buildpali.api.world.BlockPos3i;

import java.nio.file.Path;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Memory-optimized clipboard manager with palette compression, transformation, and disk swap.
 * Coordinates between in-memory records, disk swap storage, and named slot management.
 */
public class ClipboardManager {

    private static final int DEFAULT_MAX_BLOCKS = 500_000;
    private static final int DEFAULT_DISK_THRESHOLD = 100_000;

    private final Map<String, PlayerClipboardRecord> clipboards = new ConcurrentHashMap<>();
    private final NamedClipboardSlotManager namedSlotManager = new NamedClipboardSlotManager();
    private final ClipboardDiskSwap diskSwap;

    private int maxBlocks = DEFAULT_MAX_BLOCKS;
    private int diskThreshold = DEFAULT_DISK_THRESHOLD;

    public ClipboardManager(Path configDir) {
        this.diskSwap = new ClipboardDiskSwap(configDir.resolve("buildpali").resolve("clipboard_swap"));
    }

    public void setMaxBlocks(int max) {
        this.maxBlocks = Math.max(1000, max);
    }

    public void setDiskThreshold(int threshold) {
        this.diskThreshold = Math.max(10000, threshold);
    }

    /**
     * Store clipboard data with palette compression.
     *
     * @return number of blocks stored, or -1 if exceeded limit
     */
    public int setClipboard(String playerId, Map<BlockPos3i, String> blockData, BlockPos3i origin) {
        if (blockData.size() > maxBlocks) {
            return -1;
        }

        PlayerClipboardRecord old = clipboards.remove(playerId);
        if (old != null) {
            old.cleanup();
        }

        PlayerClipboardRecord data = new PlayerClipboardRecord(origin);

        // Build palette (unique block IDs)
        Map<String, Integer> paletteMap = new HashMap<>();
        List<String> palette = new ArrayList<>();

        for (String blockId : blockData.values()) {
            if (!paletteMap.containsKey(blockId)) {
                paletteMap.put(blockId, palette.size());
                palette.add(blockId);
            }
        }

        data.palette = palette.toArray(new String[0]);
        data.positions = new long[blockData.size()];
        data.paletteIndices = new int[blockData.size()];

        int i = 0;
        for (Map.Entry<BlockPos3i, String> entry : blockData.entrySet()) {
            BlockPos3i pos = entry.getKey();
            data.positions[i] = PackedBlockPos.pack(pos.getX(), pos.getY(), pos.getZ());
            data.paletteIndices[i] = paletteMap.get(entry.getValue());
            i++;
        }

        if (blockData.size() > diskThreshold) {
            diskSwap.swapToDisk(playerId, data);
            data.swappedToDisk = true;
            data.positions = null;
            data.paletteIndices = null;
        }

        clipboards.put(playerId, data);
        return blockData.size();
    }

    /**
     * Get clipboard data, loading from disk if necessary.
     */
    public Map<BlockPos3i, String> getClipboard(String playerId) {
        PlayerClipboardRecord data = clipboards.get(playerId);
        if (data == null) {
            return null;
        }

        if (data.swappedToDisk) {
            diskSwap.loadFromDisk(playerId, data);
        }

        if (data.positions == null || data.paletteIndices == null) {
            return Collections.emptyMap();
        }

        Map<BlockPos3i, String> result = new LinkedHashMap<>(data.positions.length);
        for (int i = 0; i < data.positions.length; i++) {
            long packed = data.positions[i];
            int x = PackedBlockPos.unpackX(packed);
            int y = PackedBlockPos.unpackY(packed);
            int z = PackedBlockPos.unpackZ(packed);
            String blockId = data.palette[data.paletteIndices[i]];
            result.put(BlockPos3i.of(x, y, z), blockId);
        }

        return result;
    }

    public BlockPos3i getOrigin(String playerId) {
        PlayerClipboardRecord data = clipboards.get(playerId);
        return data != null ? data.origin : null;
    }

    public int getSize(String playerId) {
        PlayerClipboardRecord data = clipboards.get(playerId);
        if (data == null) return 0;
        if (data.swappedToDisk) {
            return data.blockCount;
        }
        return data.positions != null ? data.positions.length : 0;
    }

    public boolean isEmpty(String playerId) {
        return getSize(playerId) == 0;
    }

    public void rotate(String playerId, int angle) {
        PlayerClipboardRecord data = clipboards.get(playerId);
        if (data == null) return;

        if (data.swappedToDisk) {
            diskSwap.loadFromDisk(playerId, data);
        }

        ClipboardTransformer.rotate(data, angle);

        if (data.swappedToDisk) {
            diskSwap.swapToDisk(playerId, data);
        }
    }

    public void flip(String playerId, String direction) {
        PlayerClipboardRecord data = clipboards.get(playerId);
        if (data == null) return;

        if (data.swappedToDisk) {
            diskSwap.loadFromDisk(playerId, data);
        }

        ClipboardTransformer.flip(data, direction);

        if (data.swappedToDisk) {
            diskSwap.swapToDisk(playerId, data);
        }
    }

    public void clear(String playerId) {
        PlayerClipboardRecord data = clipboards.remove(playerId);
        if (data != null) {
            data.cleanup();
            diskSwap.deleteSwapFile(playerId);
        }
    }

    // ========== Named Clipboard Slots Delegations ==========

    public int saveNamedClipboard(String playerId, String slotName) {
        PlayerClipboardRecord src = clipboards.get(playerId);
        if (src == null) return -1;

        if (src.swappedToDisk) diskSwap.loadFromDisk(playerId, src);
        return namedSlotManager.saveSlot(playerId, slotName, src);
    }

    public int loadNamedClipboard(String playerId, String slotName) {
        PlayerClipboardRecord copy = namedSlotManager.loadSlot(playerId, slotName);
        if (copy == null) return -1;

        clear(playerId);
        clipboards.put(playerId, copy);
        return copy.positions != null ? copy.positions.length : copy.blockCount;
    }

    public List<String> listNamedClipboards(String playerId) {
        return namedSlotManager.listSlots(playerId);
    }

    public boolean deleteNamedClipboard(String playerId, String slotName) {
        return namedSlotManager.deleteSlot(playerId, slotName);
    }

    public int getNamedClipboardSize(String playerId, String slotName) {
        return namedSlotManager.getSlotSize(playerId, slotName);
    }

    /**
     * Backward-compatibility alias for internal data representation.
     */
    public static class ClipboardData extends PlayerClipboardRecord {
        public ClipboardData(BlockPos3i origin) {
            super(origin);
        }
    }
}
