package dev.buildpali.core.platform.fabric.v1_21_1.clipboard;
import java.util.Locale;


import dev.buildpali.api.world.BlockPos3i;

import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.zip.*;
import dev.buildpali.api.world.BlockPos3i;

/**
 * Memory-optimized clipboard manager with palette compression and disk swap.
 *
 * Features:
 * - Palette compression: Block IDs stored as int indices instead of strings
 * - Size limit: Prevents copying too large regions
 * - Disk swap: Large clipboards are stored on disk to save RAM
 */
public class ClipboardManager {

    private static final int DEFAULT_MAX_BLOCKS = 500_000;
    private static final int DEFAULT_DISK_THRESHOLD = 100_000;

    private final Map<String, ClipboardData> clipboards = new ConcurrentHashMap<>();
    /** Named clipboard slots: playerId → (slotName → data) */
    private final Map<String, Map<String, ClipboardData>> namedClipboards = new ConcurrentHashMap<>();
    private final Path swapDirectory;
    private int maxBlocks = DEFAULT_MAX_BLOCKS;
    private int diskThreshold = DEFAULT_DISK_THRESHOLD;

    public ClipboardManager(Path configDir) {
        this.swapDirectory = configDir.resolve("buildpali").resolve("clipboard_swap");
        try {
            Files.createDirectories(swapDirectory);
        } catch (IOException e) {
            e.printStackTrace();
        }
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
            return -1; // Exceeded limit
        }

        // Remove old clipboard to free memory
        ClipboardData old = clipboards.remove(playerId);
        if (old != null) {
            old.cleanup();
        }

        ClipboardData data = new ClipboardData(origin);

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

        // Store positions with palette indices (int instead of String = major memory savings)
        data.positions = new long[blockData.size()];
        data.paletteIndices = new int[blockData.size()];

        int i = 0;
        for (Map.Entry<BlockPos3i, String> entry : blockData.entrySet()) {
            BlockPos3i pos = entry.getKey();
            data.positions[i] = packPosition(pos.getX(), pos.getY(), pos.getZ());
            data.paletteIndices[i] = paletteMap.get(entry.getValue());
            i++;
        }

        // If too large, swap to disk
        if (blockData.size() > diskThreshold) {
            swapToDisk(playerId, data);
            data.swappedToDisk = true;
            data.positions = null;  // Free memory
            data.paletteIndices = null;
        }

        clipboards.put(playerId, data);
        return blockData.size();
    }

    /**
     * Get clipboard data, loading from disk if necessary.
     */
    public Map<BlockPos3i, String> getClipboard(String playerId) {
        ClipboardData data = clipboards.get(playerId);
        if (data == null) {
            return null;
        }

        // Load from disk if swapped
        if (data.swappedToDisk) {
            loadFromDisk(playerId, data);
        }

        if (data.positions == null || data.paletteIndices == null) {
            return Collections.emptyMap();
        }

        // Reconstruct map
        Map<BlockPos3i, String> result = new LinkedHashMap<>(data.positions.length);
        for (int i = 0; i < data.positions.length; i++) {
            long packed = data.positions[i];
            int x = unpackX(packed);
            int y = unpackY(packed);
            int z = unpackZ(packed);
            String blockId = data.palette[data.paletteIndices[i]];
            result.put(BlockPos3i.of(x, y, z), blockId);
        }

        return result;
    }

    public BlockPos3i getOrigin(String playerId) {
        ClipboardData data = clipboards.get(playerId);
        return data != null ? data.origin : null;
    }

    public int getSize(String playerId) {
        ClipboardData data = clipboards.get(playerId);
        if (data == null) return 0;
        if (data.swappedToDisk) {
            return data.blockCount;
        }
        return data.positions != null ? data.positions.length : 0;
    }

    public boolean isEmpty(String playerId) {
        return getSize(playerId) == 0;
    }

    /**
     * Rotate clipboard in memory (90 degree increments).
     * Also transforms block states (facing, axis, rotation, etc.)
     */
    public void rotate(String playerId, int angle) {
        ClipboardData data = clipboards.get(playerId);
        if (data == null) return;

        if (data.swappedToDisk) {
            loadFromDisk(playerId, data);
        }

        if (data.positions == null) return;

        angle = ((angle % 360) + 360) % 360;
        if (angle == 0) return;

        // Rotate positions
        for (int i = 0; i < data.positions.length; i++) {
            long packed = data.positions[i];
            int x = unpackX(packed);
            int y = unpackY(packed);
            int z = unpackZ(packed);

            int newX = x, newZ = z;
            switch (angle) {
                case 90:  newX = -z; newZ = x; break;
                case 180: newX = -x; newZ = -z; break;
                case 270: newX = z;  newZ = -x; break;
            }

            data.positions[i] = packPosition(newX, y, newZ);
        }

        // Transform block states in palette
        if (data.palette != null) {
            for (int i = 0; i < data.palette.length; i++) {
                data.palette[i] = BlockStateTransformer.rotateBlockState(data.palette[i], angle);
            }
        }

        // If was on disk, re-save
        if (data.swappedToDisk) {
            swapToDisk(playerId, data);
        }
    }

    /**
     * Flip clipboard along an axis.
     * Also transforms block states (facing, hinge, shape, etc.)
     */
    public void flip(String playerId, String direction) {
        ClipboardData data = clipboards.get(playerId);
        if (data == null) return;

        if (data.swappedToDisk) {
            loadFromDisk(playerId, data);
        }

        if (data.positions == null) return;

        final String dirLower = direction != null ? direction.toLowerCase(Locale.ROOT) : "";
        final boolean flipZ = dirLower.equals("north") || dirLower.equals("south");
        final boolean flipX = dirLower.equals("east") || dirLower.equals("west");
        final boolean flipY = dirLower.equals("up") || dirLower.equals("down");

        // Flip positions
        for (int i = 0; i < data.positions.length; i++) {
            long packed = data.positions[i];
            int x = unpackX(packed);
            int y = unpackY(packed);
            int z = unpackZ(packed);

            if (flipZ) z = -z;
            else if (flipX) x = -x;
            else if (flipY) y = -y;

            data.positions[i] = packPosition(x, y, z);
        }

        // Transform block states in palette
        if (data.palette != null) {
            for (int i = 0; i < data.palette.length; i++) {
                data.palette[i] = BlockStateTransformer.flipBlockState(data.palette[i], direction);
            }
        }

        if (data.swappedToDisk) {
            swapToDisk(playerId, data);
        }
    }

    public void clear(String playerId) {
        ClipboardData data = clipboards.remove(playerId);
        if (data != null) {
            data.cleanup();
            // Delete swap file
            try {
                Files.deleteIfExists(getSwapFile(playerId));
            } catch (IOException ignored) {}
        }
    }

    // ========== Named Clipboard Slots ==========

    /**
     * Saves the current player clipboard under {@code slotName}.
     * The current clipboard data is deep-copied so subsequent edits
     * to the live clipboard do not affect the saved slot.
     *
     * @param playerId player UUID string
     * @param slotName name of the slot (case-insensitive)
     * @return number of blocks saved, 0 if the clipboard is empty, -1 if not found
     */
    public int saveNamedClipboard(String playerId, String slotName) {
        ClipboardData src = clipboards.get(playerId);
        if (src == null) return -1;

        // Ensure in-memory for copying
        if (src.swappedToDisk) loadFromDisk(playerId, src);
        if (src.positions == null) return 0;

        String key = slotName.toLowerCase(Locale.ROOT);
        Map<String, ClipboardData> playerSlots =
                namedClipboards.computeIfAbsent(playerId, k -> new ConcurrentHashMap<>());

        // Discard old slot
        ClipboardData old = playerSlots.remove(key);
        if (old != null) old.cleanup();

        // Deep copy
        ClipboardData copy = new ClipboardData(src.origin);
        copy.palette = Arrays.copyOf(src.palette, src.palette.length);
        copy.positions = Arrays.copyOf(src.positions, src.positions.length);
        copy.paletteIndices = Arrays.copyOf(src.paletteIndices, src.paletteIndices.length);

        playerSlots.put(key, copy);
        return copy.positions.length;
    }

    /**
     * Loads a previously saved named clipboard into the player's active clipboard.
     *
     * @param playerId player UUID string
     * @param slotName slot name (case-insensitive)
     * @return number of blocks loaded, or -1 if the slot does not exist
     */
    public int loadNamedClipboard(String playerId, String slotName) {
        String key = slotName.toLowerCase(Locale.ROOT);
        Map<String, ClipboardData> playerSlots = namedClipboards.get(playerId);
        if (playerSlots == null) return -1;

        ClipboardData src = playerSlots.get(key);
        if (src == null) return -1;

        // Remove old active clipboard
        ClipboardData old = clipboards.remove(playerId);
        if (old != null) {
            old.cleanup();
            try { Files.deleteIfExists(getSwapFile(playerId)); } catch (IOException ignored) {}
        }

        // Deep copy into active slot
        ClipboardData copy = new ClipboardData(src.origin);
        copy.palette = Arrays.copyOf(src.palette, src.palette.length);
        copy.positions = Arrays.copyOf(src.positions, src.positions.length);
        copy.paletteIndices = Arrays.copyOf(src.paletteIndices, src.paletteIndices.length);

        clipboards.put(playerId, copy);
        return copy.positions.length;
    }

    /**
     * Returns an immutable list of named slot names for the given player,
     * sorted alphabetically.
     *
     * @param playerId player UUID string
     * @return sorted list of slot names (never null, may be empty)
     */
    public List<String> listNamedClipboards(String playerId) {
        Map<String, ClipboardData> playerSlots = namedClipboards.get(playerId);
        if (playerSlots == null || playerSlots.isEmpty()) return Collections.emptyList();
        List<String> names = new ArrayList<>(playerSlots.keySet());
        Collections.sort(names);
        return Collections.unmodifiableList(names);
    }

    /**
     * Deletes a named clipboard slot.
     *
     * @param playerId player UUID string
     * @param slotName slot name (case-insensitive)
     * @return {@code true} if a slot was removed, {@code false} if not found
     */
    public boolean deleteNamedClipboard(String playerId, String slotName) {
        String key = slotName.toLowerCase(Locale.ROOT);
        Map<String, ClipboardData> playerSlots = namedClipboards.get(playerId);
        if (playerSlots == null) return false;
        ClipboardData removed = playerSlots.remove(key);
        if (removed != null) {
            removed.cleanup();
            return true;
        }
        return false;
    }

    /**
     * Returns the block count for a named slot without loading it, or -1 if absent.
     */
    public int getNamedClipboardSize(String playerId, String slotName) {
        String key = slotName.toLowerCase(Locale.ROOT);
        Map<String, ClipboardData> playerSlots = namedClipboards.get(playerId);
        if (playerSlots == null) return -1;
        ClipboardData data = playerSlots.get(key);
        if (data == null) return -1;
        return data.positions != null ? data.positions.length : data.blockCount;
    }

    // ========== Disk Swap ==========

    private Path getSwapFile(String playerId) {
        return swapDirectory.resolve(playerId + ".clip.gz");
    }

    private void swapToDisk(String playerId, ClipboardData data) {
        try (DataOutputStream dos = new DataOutputStream(
                new GZIPOutputStream(Files.newOutputStream(getSwapFile(playerId))))) {

            // Write palette
            dos.writeInt(data.palette.length);
            for (String s : data.palette) {
                dos.writeUTF(s);
            }

            // Write positions and indices
            dos.writeInt(data.positions.length);
            for (int i = 0; i < data.positions.length; i++) {
                dos.writeLong(data.positions[i]);
                dos.writeInt(data.paletteIndices[i]);
            }

            data.blockCount = data.positions.length;

        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    private void loadFromDisk(String playerId, ClipboardData data) {
        Path file = getSwapFile(playerId);
        if (!Files.exists(file)) return;

        try (DataInputStream dis = new DataInputStream(
                new GZIPInputStream(Files.newInputStream(file)))) {

            // Read palette
            int paletteSize = dis.readInt();
            data.palette = new String[paletteSize];
            for (int i = 0; i < paletteSize; i++) {
                data.palette[i] = dis.readUTF();
            }

            // Read positions and indices
            int count = dis.readInt();
            data.positions = new long[count];
            data.paletteIndices = new int[count];
            for (int i = 0; i < count; i++) {
                data.positions[i] = dis.readLong();
                data.paletteIndices[i] = dis.readInt();
            }

        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    // ========== Position Packing ==========
    // Pack 3 ints into 1 long: X (21 bits) + Y (21 bits) + Z (21 bits) = 63 bits

    private static long packPosition(int x, int y, int z) {
        return ((long)(x & 0x1FFFFF) << 42) | ((long)(y & 0x1FFFFF) << 21) | (z & 0x1FFFFF);
    }

    private static int unpackX(long packed) {
        int val = (int)((packed >> 42) & 0x1FFFFF);
        return (val & 0x100000) != 0 ? val | 0xFFE00000 : val; // Sign extend
    }

    private static int unpackY(long packed) {
        int val = (int)((packed >> 21) & 0x1FFFFF);
        return (val & 0x100000) != 0 ? val | 0xFFE00000 : val;
    }

    private static int unpackZ(long packed) {
        int val = (int)(packed & 0x1FFFFF);
        return (val & 0x100000) != 0 ? val | 0xFFE00000 : val;
    }

    // ========== Internal Data Structure ==========

    private static class ClipboardData {
        BlockPos3i origin;
        String[] palette;          // Unique block IDs
        long[] positions;          // Packed positions
        int[] paletteIndices;      // Index into palette for each position
        boolean swappedToDisk = false;
        int blockCount = 0;        // For swapped clipboards

        ClipboardData(BlockPos3i origin) {
            this.origin = origin;
        }

        void cleanup() {
            palette = null;
            positions = null;
            paletteIndices = null;
        }
    }
}



