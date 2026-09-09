package dev.buildpali.core.logic.clipboard;
import java.util.HashMap;
import java.util.LinkedHashMap;


import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.objects.Object2IntMap;
import it.unimi.dsi.fastutil.objects.Object2IntOpenHashMap;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Function;

/**
 * High-performance runtime registry for BlockState to int ID mapping.
 *
 * <p>This singleton provides bidirectional mapping between BlockState objects
 * and compact integer IDs for memory-efficient storage in Clipboards and History.
 *
 * <h2>Design Goals</h2>
 * <ul>
 *   <li><b>No Hardcoded IDs</b>: Dynamic runtime assignment, not saved to disk</li>
 *   <li><b>Grouped IDs</b>: States of the same block type get sequential IDs for better compression</li>
 *   <li><b>High Performance</b>: Uses fastutil primitive collections</li>
 *   <li><b>Version Compatibility</b>: Supports both modern (1.13+) and legacy (1.7.10) Minecraft</li>
 * </ul>
 *
 * <h2>ID Assignment Strategy</h2>
 * <pre>
 * Block Type    | States                | Assigned IDs
 * --------------|----------------------|-------------
 * minecraft:air | [air]                | 0
 * minecraft:stone | [stone]            | 1
 * minecraft:dirt | [dirt]              | 2
 * minecraft:oak_log | [axis=y, axis=x, axis=z] | 3, 4, 5
 * ...
 * </pre>
 *
 * <p>This grouping improves compression because similar blocks (same type, different states)
 * will have close IDs, making palette-based compression more efficient.
 *
 * @author BuildPali
 */
public final class BlockStateRegistry {

    /** Singleton instance */
    private static final BlockStateRegistry INSTANCE = new BlockStateRegistry();

    /** Air block ID is always 0 */
    public static final int AIR_ID = 0;

    /** ID for unknown/invalid states */
    public static final int INVALID_ID = -1;

    /** Forward mapping: BlockState -> int ID (using fastutil for performance) */
    private final Object2IntMap<BlockState> stateToId;

    /** Reverse mapping: int ID -> BlockState (using fastutil for performance) */
    private final Int2ObjectMap<BlockState> idToState;

    /** Next available ID for assignment */
    private int nextId;

    /** Flag to track if registry has been initialized */
    private final AtomicBoolean initialized;

    /** Statistics: number of block types registered */
    private int blockTypeCount;

    /**
     * Private constructor for singleton pattern.
     */
    private BlockStateRegistry() {
        // Use fastutil's high-performance primitive maps
        this.stateToId = new Object2IntOpenHashMap<>();
        this.idToState = new Int2ObjectOpenHashMap<>();

        // Configure default return value for missing keys
        this.stateToId.defaultReturnValue(INVALID_ID);

        this.nextId = 0;
        this.initialized = new AtomicBoolean(false);
        this.blockTypeCount = 0;
    }

    /**
     * Gets the singleton instance.
     *
     * @return the BlockStateRegistry instance
     */
    public static BlockStateRegistry getInstance() {
        return INSTANCE;
    }

    /**
     * Initializes the registry by iterating through all block types and their states.
     * Should be called once at startup.
     *
     * @param blockTypeProvider provides all block types in the game
     * @param stateProvider provides all valid states for a given block type
     * @param <B> the block type class
     */
    public <B> void init(
            Iterable<B> blockTypeProvider,
            Function<B, Collection<BlockState>> stateProvider) {

        if (!initialized.compareAndSet(false, true)) {
            throw new IllegalStateException("BlockStateRegistry already initialized");
        }

        // Register air first (ID = 0)
        BlockState airState = BlockState.AIR;
        registerState(airState);

        // Iterate through all block types
        for (B blockType : blockTypeProvider) {
            Collection<BlockState> states = stateProvider.apply(blockType);

            if (states == null || states.isEmpty()) {
                continue;
            }

            // Register all states for this block type sequentially
            for (BlockState state : states) {
                // Skip air (already registered)
                if (state.isAir()) {
                    continue;
                }
                registerState(state);
            }

            blockTypeCount++;
        }
    }

    /**
     * Initializes with a simple list of block states (for testing or simple use cases).
     *
     * @param states collection of all block states
     */
    public void initSimple(Collection<BlockState> states) {
        if (!initialized.compareAndSet(false, true)) {
            throw new IllegalStateException("BlockStateRegistry already initialized");
        }

        // Register air first
        registerState(BlockState.AIR);

        // Group states by block type for optimal ID assignment
        Map<String, List<BlockState>> grouped = new LinkedHashMap<>();

        for (BlockState state : states) {
            if (state.isAir()) continue;

            String blockType = state.getBlockType();
            grouped.computeIfAbsent(blockType, k -> new ArrayList<>()).add(state);
        }

        // Register grouped states sequentially
        for (Map.Entry<String, List<BlockState>> entry : grouped.entrySet()) {
            for (BlockState state : entry.getValue()) {
                registerState(state);
            }
            blockTypeCount++;
        }
    }

    /**
     * Registers a single state and assigns the next sequential ID.
     */
    private void registerState(BlockState state) {
        if (stateToId.containsKey(state)) {
            return; // Already registered
        }

        int id = nextId++;
        stateToId.put(state, id);
        idToState.put(id, state);
    }

    /**
     * Gets the ID for a given block state.
     * If the state is not registered, registers it dynamically.
     *
     * @param state the block state
     * @return the integer ID (0 or positive), or INVALID_ID if state is null
     */
    public int getId(BlockState state) {
        if (state == null) {
            return INVALID_ID;
        }

        int id = stateToId.getInt(state);

        if (id == INVALID_ID) {
            // Dynamic registration for states not seen during init
            // This handles edge cases and modded blocks
            synchronized (this) {
                // Double-check after acquiring lock
                id = stateToId.getInt(state);
                if (id == INVALID_ID) {
                    id = nextId++;
                    stateToId.put(state, id);
                    idToState.put(id, state);
                }
            }
        }

        return id;
    }

    /**
     * Gets the block state for a given ID.
     *
     * @param id the integer ID
     * @return the BlockState, or null if ID is invalid
     */
    public BlockState getState(int id) {
        if (id < 0 || id >= nextId) {
            return null;
        }
        return idToState.get(id);
    }

    /**
     * Checks if the registry has been initialized.
     *
     * @return true if initialized
     */
    public boolean isInitialized() {
        return initialized.get();
    }

    /**
     * Gets the total number of registered states.
     *
     * @return state count
     */
    public int getStateCount() {
        return nextId;
    }

    /**
     * Gets the number of block types registered.
     *
     * @return block type count
     */
    public int getBlockTypeCount() {
        return blockTypeCount;
    }

    /**
     * Estimates memory usage of this registry in bytes.
     *
     * @return approximate memory usage
     */
    public long getMemoryUsage() {
        // Object overhead
        long overhead = 48;
        // Object2IntOpenHashMap: ~56 bytes + 4 bytes per entry (int value) + object refs
        long forwardMap = 56 + (long) stateToId.size() * 40;
        // Int2ObjectOpenHashMap: ~56 bytes + 4 bytes per key + object refs
        long reverseMap = 56 + (long) idToState.size() * 40;

        return overhead + forwardMap + reverseMap;
    }

    /**
     * Resets the registry (for testing purposes only).
     * WARNING: This should never be called in production!
     */
    void resetForTesting() {
        stateToId.clear();
        idToState.clear();
        nextId = 0;
        blockTypeCount = 0;
        initialized.set(false);
    }

    @Override
    public String toString() {
        return String.format("BlockStateRegistry[states=%d, blockTypes=%d, initialized=%s]",
            getStateCount(), blockTypeCount, initialized.get());
    }

    // ========================================================================
    // Inner class: BlockState abstraction
    // ========================================================================

    /**
     * Represents a block state with its type and properties.
     * This is a platform-agnostic representation that can wrap both
     * modern (1.13+) and legacy (1.7.10) block states.
     */
    public static final class BlockState {

        /** Singleton air state */
        public static final BlockState AIR = new BlockState("minecraft:air", Collections.emptyMap());

        /** Block type identifier (e.g., "minecraft:oak_log") */
        private final String blockType;

        /** Block properties (e.g., {"axis": "y"}) */
        private final Map<String, String> properties;

        /** Cached hash code for performance */
        private final int hashCode;

        /**
         * Creates a new BlockState.
         *
         * @param blockType the block type identifier
         * @param properties the block properties (can be empty, not null)
         */
        public BlockState(String blockType, Map<String, String> properties) {
            this.blockType = blockType;
            this.properties = properties == null ? Collections.emptyMap() :
                              Collections.unmodifiableMap(new HashMap<>(properties));

            // Pre-compute hash for performance
            int hash = blockType.hashCode();
            hash = 31 * hash + this.properties.hashCode();
            this.hashCode = hash;
        }

        /**
         * Creates a BlockState without properties (simple block).
         *
         * @param blockType the block type identifier
         */
        public BlockState(String blockType) {
            this(blockType, Collections.emptyMap());
        }

        /**
         * Creates a legacy block state (for 1.7.10 compatibility).
         *
         * @param blockType the block type identifier
         * @param metadata the legacy metadata value (0-15)
         * @return a BlockState representing the legacy state
         */
        public static BlockState legacy(String blockType, int metadata) {
            if (metadata == 0) {
                return new BlockState(blockType);
            }
            Map<String, String> props = Collections.singletonMap("meta", String.valueOf(metadata));
            return new BlockState(blockType, props);
        }

        /**
         * Gets the block type identifier.
         *
         * @return block type (e.g., "minecraft:oak_log")
         */
        public String getBlockType() {
            return blockType;
        }

        /**
         * Gets the block properties.
         *
         * @return unmodifiable map of properties
         */
        public Map<String, String> getProperties() {
            return properties;
        }

        /**
         * Checks if this is an air block.
         *
         * @return true if this is air
         */
        public boolean isAir() {
            return "minecraft:air".equals(blockType) ||
                   "air".equals(blockType) ||
                   blockType.endsWith(":air");
        }

        /**
         * Gets a property value.
         *
         * @param key the property key
         * @return the property value, or null if not present
         */
        public String getProperty(String key) {
            return properties.get(key);
        }

        /**
         * Creates a copy with a modified property.
         *
         * @param key the property key
         * @param value the new value
         * @return a new BlockState with the modified property
         */
        public BlockState withProperty(String key, String value) {
            Map<String, String> newProps = new HashMap<>(properties);
            newProps.put(key, value);
            return new BlockState(blockType, newProps);
        }

        /**
         * Returns a canonical string representation for serialization.
         *
         * @return canonical string (e.g., "minecraft:oak_log[axis=y]")
         */
        public String toCanonicalString() {
            if (properties.isEmpty()) {
                return blockType;
            }

            StringBuilder sb = new StringBuilder(blockType);
            sb.append('[');

            boolean first = true;
            for (Map.Entry<String, String> entry : properties.entrySet()) {
                if (!first) sb.append(',');
                sb.append(entry.getKey()).append('=').append(entry.getValue());
                first = false;
            }

            sb.append(']');
            return sb.toString();
        }

        /**
         * Parses a canonical string back to a BlockState.
         *
         * @param canonical the canonical string
         * @return the parsed BlockState
         */
        public static BlockState fromCanonicalString(String canonical) {
            if (canonical == null || canonical.isEmpty()) {
                return AIR;
            }

            int bracketStart = canonical.indexOf('[');
            if (bracketStart < 0) {
                // No properties
                return new BlockState(canonical);
            }

            String blockType = canonical.substring(0, bracketStart);
            int bracketEnd = canonical.indexOf(']', bracketStart);
            if (bracketEnd < 0) bracketEnd = canonical.length();

            String propsStr = canonical.substring(bracketStart + 1, bracketEnd);
            Map<String, String> props = new HashMap<>();

            if (!propsStr.isEmpty()) {
                int start = 0;
                int len = propsStr.length();
                while (start < len) {
                    int comma = propsStr.indexOf(',', start);
                    if (comma < 0) comma = len;
                    int eq = propsStr.indexOf('=', start);
                    if (eq > start && eq < comma) {
                        props.put(propsStr.substring(start, eq).trim(), propsStr.substring(eq + 1, comma).trim());
                    }
                    start = comma + 1;
                }
            }

            return new BlockState(blockType, props);
        }

        @Override
        public int hashCode() {
            return hashCode;
        }

        @Override
        public boolean equals(Object obj) {
            if (this == obj) return true;
            if (!(obj instanceof BlockState)) return false;

            BlockState other = (BlockState) obj;

            // Fast path: check hash first
            if (this.hashCode != other.hashCode) return false;

            return this.blockType.equals(other.blockType) &&
                   this.properties.equals(other.properties);
        }

        @Override
        public String toString() {
            return toCanonicalString();
        }
    }
}

