package dev.buildpali.core.logic.clipboard;
import java.util.Arrays;


import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Memory-efficient block storage using palette-based compression with bit packing.
 *
 * <p>This class implements a hybrid compression strategy:
 * <ul>
 *   <li><b>Local Palette</b>: Maps unique global block IDs to compact local indices</li>
 *   <li><b>Bit Packing</b>: Stores local indices in a packed long[] array using minimal bits</li>
 * </ul>
 *
 * <p>For example, a selection with only 5 unique block types needs only 3 bits per block
 * instead of 32 bits, achieving ~10x compression ratio.
 *
 * <p>Similar to Minecraft's {@code BitStorage} / {@code SimpleBitStorage} implementation.
 *
 * @author BuildPali
 */
public class PalettedBlockStorage {

    /** Number of bits in a long */
    private static final int LONG_BITS = 64;

    /** The palette mapping local indices to global block IDs */
    private final List<Integer> palette;

    /** Reverse lookup: global ID -> local index (for fast setBlock) */
    private final Map<Integer, Integer> globalToLocal;

    /** Total number of blocks in this storage */
    private final int size;

    /** Current bits per block (based on palette size) */
    private int bitsPerBlock;

    /** Bit mask for extracting a single block value */
    private long valueMask;

    /** Number of blocks that fit in a single long */
    private int blocksPerLong;

    /** Packed block data */
    private long[] data;

    /**
     * Creates a new PalettedBlockStorage with the specified capacity.
     *
     * @param size the total number of blocks to store
     */
    public PalettedBlockStorage(int size) {
        if (size <= 0) {
            throw new IllegalArgumentException("Size must be positive: " + size);
        }
        this.size = size;
        this.palette = new ArrayList<>();
        this.globalToLocal = new HashMap<>();

        // Initialize with 1 bit (supports 2 values: 0 and 1)
        // Air (0) is implicitly the first palette entry
        this.palette.add(0); // Air
        this.globalToLocal.put(0, 0);

        initBitStorage(1);
    }

    /**
     * Creates a PalettedBlockStorage from existing data (for deserialization).
     *
     * @param size the total number of blocks
     * @param palette the palette list (global IDs)
     * @param data the packed long array
     */
    public PalettedBlockStorage(int size, List<Integer> palette, long[] data) {
        if (size <= 0) {
            throw new IllegalArgumentException("Size must be positive: " + size);
        }
        this.size = size;
        this.palette = new ArrayList<>(palette);
        this.globalToLocal = new HashMap<>();

        for (int i = 0; i < palette.size(); i++) {
            globalToLocal.put(palette.get(i), i);
        }

        this.bitsPerBlock = calculateBitsPerBlock(palette.size());
        this.valueMask = (1L << bitsPerBlock) - 1;
        this.blocksPerLong = LONG_BITS / bitsPerBlock;
        this.data = data;
    }

    /**
     * Initialize or reinitialize the bit storage with new bits per block.
     */
    private void initBitStorage(int newBitsPerBlock) {
        this.bitsPerBlock = Math.max(1, newBitsPerBlock);
        this.valueMask = (1L << bitsPerBlock) - 1;
        this.blocksPerLong = LONG_BITS / bitsPerBlock;

        int requiredLongs = (size + blocksPerLong - 1) / blocksPerLong;
        this.data = new long[requiredLongs];
    }

    /**
     * Calculate minimum bits needed to represent n values.
     * Returns ceil(log2(n)), minimum 1.
     */
    private static int calculateBitsPerBlock(int paletteSize) {
        if (paletteSize <= 1) return 1;
        // ceil(log2(n)) = 32 - numberOfLeadingZeros(n - 1) for n > 1
        return 32 - Integer.numberOfLeadingZeros(paletteSize - 1);
    }

    /**
     * Sets a block at the specified index.
     *
     * @param index the block index (0 to size-1)
     * @param globalId the global block ID
     * @throws IndexOutOfBoundsException if index is out of range
     */
    public void setBlock(int index, int globalId) {
        if (index < 0 || index >= size) {
            throw new IndexOutOfBoundsException("Index: " + index + ", Size: " + size);
        }

        // Get or create local ID for this global ID
        Integer localId = globalToLocal.get(globalId);

        if (localId == null) {
            // New block type - add to palette
            localId = palette.size();
            palette.add(globalId);
            globalToLocal.put(globalId, localId);

            // Check if we need more bits
            int requiredBits = calculateBitsPerBlock(palette.size());
            if (requiredBits > bitsPerBlock) {
                resize(requiredBits);
            }
        }

        // Write local ID to packed data
        setLocalId(index, localId);
    }

    /**
     * Gets the global block ID at the specified index.
     *
     * @param index the block index (0 to size-1)
     * @return the global block ID
     * @throws IndexOutOfBoundsException if index is out of range
     */
    public int getBlock(int index) {
        if (index < 0 || index >= size) {
            throw new IndexOutOfBoundsException("Index: " + index + ", Size: " + size);
        }

        int localId = getLocalId(index);
        return palette.get(localId);
    }

    /**
     * Writes a local ID to the packed data array.
     * Uses bit shifting to pack multiple values into each long.
     */
    private void setLocalId(int index, int localId) {
        int longIndex = index / blocksPerLong;
        int bitOffset = (index % blocksPerLong) * bitsPerBlock;

        // Clear existing bits and set new value
        data[longIndex] = (data[longIndex] & ~(valueMask << bitOffset))
                        | ((long) localId << bitOffset);
    }

    /**
     * Reads a local ID from the packed data array.
     * Uses bit shifting and masking to extract the value.
     */
    private int getLocalId(int index) {
        int longIndex = index / blocksPerLong;
        int bitOffset = (index % blocksPerLong) * bitsPerBlock;

        return (int) ((data[longIndex] >> bitOffset) & valueMask);
    }

    /**
     * Resizes the storage to accommodate more bits per block.
     * This repacks all existing data into the new format.
     */
    private void resize(int newBitsPerBlock) {
        long[] oldData = this.data;
        int oldBlocksPerLong = this.blocksPerLong;
        int oldBitsPerBlock = this.bitsPerBlock;
        long oldValueMask = this.valueMask;

        // Reinitialize with new bit count
        initBitStorage(newBitsPerBlock);

        // Repack all values directly without intermediate int[] allocation
        int oldLongIdx = 0;
        int oldBlockCount = 0;
        long oldPacked = (oldData != null && oldData.length > 0) ? oldData[0] : 0L;

        for (int i = 0; i < size; i++) {
            int localId = (int) ((oldPacked >> (oldBlockCount * oldBitsPerBlock)) & oldValueMask);
            setLocalId(i, localId);

            oldBlockCount++;
            if (oldBlockCount == oldBlocksPerLong) {
                oldBlockCount = 0;
                oldLongIdx++;
                if (oldLongIdx < oldData.length) {
                    oldPacked = oldData[oldLongIdx];
                }
            }
        }
    }

    /**
     * Returns the number of unique block types in this storage.
     *
     * @return palette size
     */
    public int getPaletteSize() {
        return palette.size();
    }

    /**
     * Returns the current bits used per block.
     *
     * @return bits per block
     */
    public int getBitsPerBlock() {
        return bitsPerBlock;
    }

    /**
     * Returns the total number of blocks this storage can hold.
     *
     * @return storage size
     */
    public int getSize() {
        return size;
    }

    /**
     * Returns a copy of the palette for serialization.
     *
     * @return list of global IDs in palette order
     */
    public List<Integer> getPalette() {
        return new ArrayList<>(palette);
    }

    /**
     * Returns the raw packed data for serialization.
     *
     * @return the long array containing packed block data
     */
    public long[] getData() {
        return data.clone();
    }

    /**
     * Calculates the memory usage of this storage in bytes.
     *
     * @return approximate memory usage in bytes
     */
    public long getMemoryUsage() {
        // Object overhead + fields
        long overhead = 48;
        // Palette: ArrayList overhead + Integer objects
        long paletteMemory = 48 + (long) palette.size() * 16;
        // HashMap: approximate
        long mapMemory = 48 + (long) globalToLocal.size() * 48;
        // Data array
        long dataMemory = 16 + (long) data.length * 8;

        return overhead + paletteMemory + mapMemory + dataMemory;
    }

    /**
     * Calculates compression ratio compared to raw int[] storage.
     *
     * @return compression ratio (e.g., 10.0 means 10x smaller)
     */
    public double getCompressionRatio() {
        long rawSize = (long) size * 4; // int = 4 bytes per block
        long compressedSize = getMemoryUsage();
        return (double) rawSize / compressedSize;
    }

    /**
     * Fills all blocks with the specified global ID.
     *
     * @param globalId the global block ID to fill with
     */
    public void fill(int globalId) {
        // Ensure the ID is in palette
        Integer localId = globalToLocal.get(globalId);
        if (localId == null) {
            localId = palette.size();
            palette.add(globalId);
            globalToLocal.put(globalId, localId);

            int requiredBits = calculateBitsPerBlock(palette.size());
            if (requiredBits > bitsPerBlock) {
                initBitStorage(requiredBits);
            }
        }

        if (localId == 0) {
            // Optimization: filling with 0 means all zeros
            Arrays.fill(data, 0L);
        } else {
            // Fill each block position
            for (int i = 0; i < size; i++) {
                setLocalId(i, localId);
            }
        }
    }

    /**
     * Creates a compact copy with optimized palette (removes unused entries).
     *
     * @return a new PalettedBlockStorage with optimized palette
     */
    public PalettedBlockStorage compact() {
        // Count which palette entries are actually used
        boolean[] used = new boolean[palette.size()];
        for (int i = 0; i < size; i++) {
            used[getLocalId(i)] = true;
        }

        // Build new palette with only used entries
        List<Integer> newPalette = new ArrayList<>();
        int[] oldToNew = new int[palette.size()];

        for (int i = 0; i < palette.size(); i++) {
            if (used[i]) {
                oldToNew[i] = newPalette.size();
                newPalette.add(palette.get(i));
            }
        }

        // If nothing changed, return this
        if (newPalette.size() == palette.size()) {
            return this;
        }

        // Create new storage with compacted palette
        PalettedBlockStorage compacted = new PalettedBlockStorage(size);
        compacted.palette.clear();
        compacted.globalToLocal.clear();

        for (int i = 0; i < newPalette.size(); i++) {
            int globalId = newPalette.get(i);
            compacted.palette.add(globalId);
            compacted.globalToLocal.put(globalId, i);
        }

        compacted.initBitStorage(calculateBitsPerBlock(newPalette.size()));

        // Copy data with remapped local IDs
        for (int i = 0; i < size; i++) {
            int oldLocalId = getLocalId(i);
            compacted.setLocalId(i, oldToNew[oldLocalId]);
        }

        return compacted;
    }

    @Override
    public String toString() {
        return String.format("PalettedBlockStorage[size=%d, palette=%d, bits=%d, compression=%.2fx]",
            size, palette.size(), bitsPerBlock, getCompressionRatio());
    }
}

