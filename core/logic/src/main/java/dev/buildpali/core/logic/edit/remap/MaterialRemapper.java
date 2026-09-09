package dev.buildpali.core.logic.edit.remap;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Predicate;

/**
 * Smart material remapper for theme-based block substitution.
 *
 * <p>Enables instant theme changes like Oak → Spruce by intelligently
 * remapping all related blocks (logs, stairs, slabs, doors, etc.) while
 * preserving BlockState properties (facing, half, shape, etc.).</p>
 *
 * <h2>Usage Example</h2>
 * <pre>
 * MaterialRemapper remapper = new MaterialRemapper("oak", "spruce", registryChecker);
 *
 * for (BlockPos pos : selection) {
 *     BlockState oldState = world.getBlockState(pos);
 *     RemapResult result = remapper.remap(oldState);
 *     if (result.isRemapped()) {
 *         world.setBlockState(pos, result.getNewState());
 *     }
 * }
 * </pre>
 *
 * <h2>Features</h2>
 * <ul>
 *   <li>String substitution in block registry names</li>
 *   <li>Registry validation (skips invalid targets)</li>
 *   <li>BlockState property preservation (facing, half, shape, waterlogged, etc.)</li>
 *   <li>Statistics tracking (remapped count, skipped count, etc.)</li>
 * </ul>
 *
 * @author BuildPali
 */
public class MaterialRemapper {

    /**
     * Result of a single block remap operation.
     */
    public static final class RemapResult {
        private final boolean remapped;
        private final String originalId;
        private final String targetId;
        private final Map<String, String> preservedProperties;
        private final SkipReason skipReason;

        private RemapResult(boolean remapped, String originalId, String targetId,
                           Map<String, String> preservedProperties, SkipReason skipReason) {
            this.remapped = remapped;
            this.originalId = originalId;
            this.targetId = targetId;
            this.preservedProperties = preservedProperties;
            this.skipReason = skipReason;
        }

        public boolean isRemapped() { return remapped; }
        public String getOriginalId() { return originalId; }
        public String getTargetId() { return targetId; }
        public Map<String, String> getPreservedProperties() {
            return preservedProperties != null ? preservedProperties : Collections.emptyMap();
        }
        public SkipReason getSkipReason() { return skipReason; }

        static RemapResult success(String originalId, String targetId, Map<String, String> properties) {
            return new RemapResult(true, originalId, targetId, properties, null);
        }

        static RemapResult skipped(String originalId, SkipReason reason) {
            return new RemapResult(false, originalId, null, null, reason);
        }
    }

    /**
     * Reasons why a block might be skipped during remapping.
     */
    public enum SkipReason {
        /** Block ID doesn't contain the from_token */
        NO_MATCH,
        /** Target block doesn't exist in registry */
        TARGET_NOT_FOUND,
        /** Target block exists but property transfer failed */
        PROPERTY_MISMATCH,
        /** Block is explicitly excluded */
        EXCLUDED
    }

    /**
     * Statistics from a remap operation.
     */
    public static final class RemapStats {
        private int totalProcessed;
        private int remappedCount;
        private int skippedNoMatch;
        private int skippedTargetNotFound;
        private int skippedPropertyMismatch;
        private int skippedExcluded;
        private final Set<String> uniqueRemappings = new HashSet<>();
        private final Set<String> failedTargets = new HashSet<>();

        public int getTotalProcessed() { return totalProcessed; }
        public int getRemappedCount() { return remappedCount; }
        public int getSkippedNoMatch() { return skippedNoMatch; }
        public int getSkippedTargetNotFound() { return skippedTargetNotFound; }
        public int getSkippedPropertyMismatch() { return skippedPropertyMismatch; }
        public int getSkippedExcluded() { return skippedExcluded; }
        public Set<String> getUniqueRemappings() { return Collections.unmodifiableSet(uniqueRemappings); }
        public Set<String> getFailedTargets() { return Collections.unmodifiableSet(failedTargets); }

        void recordSuccess(String from, String to) {
            totalProcessed++;
            remappedCount++;
            uniqueRemappings.add(from + " → " + to);
        }

        void recordSkip(SkipReason reason, String targetId) {
            totalProcessed++;
            switch (reason) {
                case NO_MATCH: skippedNoMatch++; break;
                case TARGET_NOT_FOUND:
                    skippedTargetNotFound++;
                    if (targetId != null) failedTargets.add(targetId);
                    break;
                case PROPERTY_MISMATCH: skippedPropertyMismatch++; break;
                case EXCLUDED: skippedExcluded++; break;
            }
        }

        @Override
        public String toString() {
            return String.format(
                "RemapStats[total=%d, remapped=%d, noMatch=%d, notFound=%d, propMismatch=%d, excluded=%d]",
                totalProcessed, remappedCount, skippedNoMatch, skippedTargetNotFound,
                skippedPropertyMismatch, skippedExcluded
            );
        }
    }

    // ========================================================================
    // Configuration
    // ========================================================================

    private final String fromToken;
    private final String toToken;
    private final String searchToken;
    private final Predicate<String> registryChecker;
    private final Function<String, Set<String>> propertyGetter;
    private final Set<String> excludedBlocks;
    private final boolean caseSensitive;
    private final RemapStats stats;

    /**
     * Creates a new MaterialRemapper.
     *
     * @param fromToken the token to replace (e.g., "oak")
     * @param toToken the replacement token (e.g., "spruce")
     * @param registryChecker predicate to check if a block ID exists in the registry
     */
    public MaterialRemapper(String fromToken, String toToken, Predicate<String> registryChecker) {
        this(fromToken, toToken, registryChecker, null, Collections.emptySet(), false);
    }

    /**
     * Creates a new MaterialRemapper with full configuration.
     *
     * @param fromToken the token to replace
     * @param toToken the replacement token
     * @param registryChecker predicate to check if a block ID exists
     * @param propertyGetter function to get valid properties for a block ID (optional)
     * @param excludedBlocks set of block IDs to skip
     * @param caseSensitive whether token matching is case-sensitive
     */
    public MaterialRemapper(String fromToken, String toToken,
                           Predicate<String> registryChecker,
                           Function<String, Set<String>> propertyGetter,
                           Set<String> excludedBlocks,
                           boolean caseSensitive) {
        this.fromToken = fromToken;
        this.toToken = toToken;
        this.searchToken = caseSensitive ? fromToken : (fromToken != null ? fromToken.toLowerCase(Locale.ROOT) : "");
        this.registryChecker = registryChecker;
        this.propertyGetter = propertyGetter;
        this.excludedBlocks = excludedBlocks != null ? excludedBlocks : Collections.emptySet();
        this.caseSensitive = caseSensitive;
        this.stats = new RemapStats();
    }

    // ========================================================================
    // Core Remapping Logic
    // ========================================================================

    /**
     * Attempts to remap a block state.
     *
     * @param blockId the original block ID (e.g., "minecraft:oak_stairs")
     * @param properties the original block properties (e.g., {"facing": "north", "half": "bottom"})
     * @return the remap result containing new ID and preserved properties
     */
    public RemapResult remap(String blockId, Map<String, String> properties) {
        // Check exclusions
        if (excludedBlocks.contains(blockId)) {
            stats.recordSkip(SkipReason.EXCLUDED, null);
            return RemapResult.skipped(blockId, SkipReason.EXCLUDED);
        }

        // Check if block ID contains the from_token
        String idToCheck = caseSensitive ? blockId : blockId.toLowerCase(Locale.ROOT);

        if (!idToCheck.contains(searchToken)) {
            stats.recordSkip(SkipReason.NO_MATCH, null);
            return RemapResult.skipped(blockId, SkipReason.NO_MATCH);
        }

        // Perform string substitution
        String targetId = performSubstitution(blockId);

        // Validate target exists in registry
        if (!registryChecker.test(targetId)) {
            stats.recordSkip(SkipReason.TARGET_NOT_FOUND, targetId);
            return RemapResult.skipped(blockId, SkipReason.TARGET_NOT_FOUND);
        }

        // Preserve properties
        Map<String, String> newProperties = preserveProperties(blockId, targetId, properties);

        stats.recordSuccess(blockId, targetId);
        return RemapResult.success(blockId, targetId, newProperties);
    }

    /**
     * Performs token substitution in the block ID.
     */
    private String performSubstitution(String blockId) {
        if (caseSensitive) {
            return blockId.replace(fromToken, toToken);
        } else {
            // Case-insensitive replacement while preserving namespace case
            return replaceIgnoreCase(blockId, fromToken, toToken);
        }
    }

    /**
     * Case-insensitive string replacement.
     */
    private static String replaceIgnoreCase(String source, String target, String replacement) {
        StringBuilder result = new StringBuilder();
        String lowerSource = source.toLowerCase(Locale.ROOT);
        String lowerTarget = target.toLowerCase(Locale.ROOT);

        int lastEnd = 0;
        int index;

        while ((index = lowerSource.indexOf(lowerTarget, lastEnd)) != -1) {
            result.append(source, lastEnd, index);
            result.append(replacement);
            lastEnd = index + target.length();
        }

        result.append(source.substring(lastEnd));
        return result.toString();
    }

    /**
     * Preserves compatible properties from source to target block.
     *
     * <p>This is CRITICAL for maintaining block orientation, waterlogging,
     * and other state properties when remapping.</p>
     */
    private Map<String, String> preserveProperties(String sourceId, String targetId,
                                                    Map<String, String> sourceProperties) {
        if (sourceProperties == null || sourceProperties.isEmpty()) {
            return Collections.emptyMap();
        }

        // If we have a property getter, validate which properties are compatible
        if (propertyGetter != null) {
            Set<String> validTargetProperties = propertyGetter.apply(targetId);
            if (validTargetProperties == null) {
                validTargetProperties = Collections.emptySet();
            }

            Map<String, String> preserved = new HashMap<>();
            for (Map.Entry<String, String> entry : sourceProperties.entrySet()) {
                String key = entry.getKey();
                // Only preserve if target block supports this property
                if (validTargetProperties.contains(key)) {
                    preserved.put(key, entry.getValue());
                }
            }
            return preserved;
        } else {
            // Without property validation, assume all properties transfer
            // (Minecraft will ignore invalid ones)
            return new HashMap<>(sourceProperties);
        }
    }

    // ========================================================================
    // Batch Operations
    // ========================================================================

    /**
     * Remaps multiple blocks at once.
     *
     * @param blocks list of block entries (ID + properties)
     * @return list of remap results in the same order
     */
    public List<RemapResult> remapBatch(List<BlockEntry> blocks) {
        List<RemapResult> results = new ArrayList<>(blocks.size());
        for (BlockEntry block : blocks) {
            results.add(remap(block.id, block.properties));
        }
        return results;
    }

    /**
     * Simple container for block ID and properties.
     */
    public static final class BlockEntry {
        public final String id;
        public final Map<String, String> properties;

        public BlockEntry(String id, Map<String, String> properties) {
            this.id = id;
            this.properties = properties;
        }

        public BlockEntry(String id) {
            this(id, Collections.emptyMap());
        }
    }

    // ========================================================================
    // Statistics & Info
    // ========================================================================

    /**
     * Gets the current statistics for this remapper.
     */
    public RemapStats getStats() {
        return stats;
    }

    /**
     * Resets the statistics counter.
     */
    public void resetStats() {
        stats.totalProcessed = 0;
        stats.remappedCount = 0;
        stats.skippedNoMatch = 0;
        stats.skippedTargetNotFound = 0;
        stats.skippedPropertyMismatch = 0;
        stats.skippedExcluded = 0;
        stats.uniqueRemappings.clear();
        stats.failedTargets.clear();
    }

    /**
     * Gets the from token.
     */
    public String getFromToken() {
        return fromToken;
    }

    /**
     * Gets the to token.
     */
    public String getToToken() {
        return toToken;
    }

    @Override
    public String toString() {
        return String.format("MaterialRemapper[\"%s\" → \"%s\", stats=%s]",
            fromToken, toToken, stats);
    }

    // ========================================================================
    // Builder for complex configuration
    // ========================================================================

    /**
     * Creates a new builder for MaterialRemapper.
     */
    public static Builder builder(String fromToken, String toToken) {
        return new Builder(fromToken, toToken);
    }

    /**
     * Builder for MaterialRemapper with fluent API.
     */
    public static final class Builder {
        private final String fromToken;
        private final String toToken;
        private Predicate<String> registryChecker = id -> true; // Default: all valid
        private Function<String, Set<String>> propertyGetter = null;
        private Set<String> excludedBlocks = new HashSet<>();
        private boolean caseSensitive = false;

        private Builder(String fromToken, String toToken) {
            this.fromToken = fromToken;
            this.toToken = toToken;
        }

        /**
         * Sets the registry checker predicate.
         */
        public Builder registryChecker(Predicate<String> checker) {
            this.registryChecker = checker;
            return this;
        }

        /**
         * Sets the property getter function.
         */
        public Builder propertyGetter(Function<String, Set<String>> getter) {
            this.propertyGetter = getter;
            return this;
        }

        /**
         * Adds blocks to exclude from remapping.
         */
        public Builder exclude(String... blockIds) {
            Collections.addAll(this.excludedBlocks, blockIds);
            return this;
        }

        /**
         * Sets whether matching is case-sensitive.
         */
        public Builder caseSensitive(boolean sensitive) {
            this.caseSensitive = sensitive;
            return this;
        }

        /**
         * Builds the MaterialRemapper.
         */
        public MaterialRemapper build() {
            return new MaterialRemapper(fromToken, toToken, registryChecker,
                propertyGetter, excludedBlocks, caseSensitive);
        }
    }

    // ========================================================================
    // Common Wood Type Mappings (Convenience)
    // ========================================================================

    /** All vanilla wood types for easy remapping */
    public static final String[] WOOD_TYPES = {
        "oak", "spruce", "birch", "jungle", "acacia", "dark_oak",
        "mangrove", "cherry", "bamboo", "crimson", "warped"
    };

    /** All vanilla stone types */
    public static final String[] STONE_TYPES = {
        "stone", "cobblestone", "mossy_cobblestone", "granite", "polished_granite",
        "diorite", "polished_diorite", "andesite", "polished_andesite",
        "deepslate", "cobbled_deepslate", "polished_deepslate",
        "blackstone", "polished_blackstone"
    };

    /** Common block suffixes that should have properties preserved */
    public static final String[] STATEFUL_SUFFIXES = {
        "_stairs", "_slab", "_door", "_trapdoor", "_fence_gate",
        "_button", "_pressure_plate", "_sign", "_wall_sign",
        "_fence", "_wall", "_log", "_wood"
    };

    /**
     * Checks if a block ID likely has state properties that need preservation.
     */
    public static boolean hasStateProperties(String blockId) {
        String lower = blockId.toLowerCase(Locale.ROOT);
        for (String suffix : STATEFUL_SUFFIXES) {
            if (lower.endsWith(suffix)) {
                return true;
            }
        }
        return false;
    }
}

