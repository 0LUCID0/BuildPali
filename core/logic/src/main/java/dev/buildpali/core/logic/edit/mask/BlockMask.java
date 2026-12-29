package dev.buildpali.core.logic.edit.mask;
import java.util.Collections;


import dev.buildpali.api.world.BlockPos3i;

import java.util.Arrays;
import java.util.Collection;
import java.util.HashSet;
import java.util.Set;
import java.util.TreeSet;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * A mask that matches specific block types.
 *
 * <p>Examples:</p>
 * <ul>
 *   <li>{@code stone} - matches only stone</li>
 *   <li>{@code stone,dirt,grass_block} - matches any of these blocks</li>
 *   <li>{@code minecraft:*_ore} - matches all ore blocks (if wildcard supported)</li>
 * </ul>
 *
 * @author BuildPali
 */
public class BlockMask implements Mask {

    private static final Pattern COMMA_PATTERN = Pattern.compile(",");
    private final Set<String> allowedBlocks;
    private final boolean normalizeIds;

    /** Returns the sole allowed block ID when this mask matches exactly one block type, else {@code null}. */
    public String singleBlockId() {
        if (allowedBlocks.isEmpty()) return null;
        if (allowedBlocks.size() == 1) return allowedBlocks.iterator().next();
        if (allowedBlocks.size() == 2) {
            for (String id : allowedBlocks) {
                if (id.startsWith("minecraft:") && allowedBlocks.contains(id.substring(10))) {
                    return id;
                }
            }
        }
        return null;
    }

    /**
     * Creates a BlockMask that matches the specified block types.
     *
     * @param blockIds the block IDs to match (e.g., "stone", "minecraft:dirt")
     */
    public BlockMask(String... blockIds) {
        this(Arrays.asList(blockIds));
    }

    /**
     * Creates a BlockMask that matches the specified block types.
     *
     * @param blockIds collection of block IDs to match
     */
    public BlockMask(Collection<String> blockIds) {
        this(blockIds, true);
    }

    /**
     * Creates a BlockMask with optional ID normalization.
     *
     * @param blockIds collection of block IDs to match
     * @param normalizeIds whether to normalize IDs (add minecraft: prefix if missing)
     */
    public BlockMask(Collection<String> blockIds, boolean normalizeIds) {
        this.allowedBlocks = new HashSet<>(blockIds.size() * 2);
        this.normalizeIds = normalizeIds;

        for (String id : blockIds) {
            if (id != null && !id.isEmpty()) {
                String norm = normalizeBlockId(id);
                allowedBlocks.add(norm);
                if (norm.startsWith("minecraft:")) {
                    allowedBlocks.add(norm.substring(10));
                }
            }
        }
    }

    @Override
    public boolean isPositionIndependent() {
        return true;
    }

    @Override
    public boolean test(BlockPos3i pos, String currentBlockId) {
        if (currentBlockId == null) return false;

        // Fast path: direct match without string allocation (handles both namespaced and short IDs)
        if (allowedBlocks.contains(currentBlockId)) return true;
        if (!normalizeIds || isAlreadyNormalized(currentBlockId)) return false;

        String normalizedId = normalizeBlockId(currentBlockId);
        return allowedBlocks.contains(normalizedId);
    }

    private static boolean isAlreadyNormalized(String s) {
        int len = s.length();
        if (len == 0) return false;
        boolean hasColon = false;
        for (int i = 0; i < len; i++) {
            char c = s.charAt(i);
            if (c == ':') {
                hasColon = true;
            } else if (c <= ' ' || (c >= 'A' && c <= 'Z')) {
                return false;
            }
        }
        return hasColon;
    }

    /**
     * Normalizes a block ID by adding the minecraft: prefix if missing.
     */
    private static String normalizeBlockId(String blockId) {
        if (blockId == null) return null;
        blockId = normalizeToken(blockId);

        // Already has namespace
        if (blockId.contains(":")) {
            return blockId;
        }

        // Add default namespace
        return "minecraft:" + blockId;
    }

    private static String normalizeToken(String token) {
        return token == null ? null : token.toLowerCase(Locale.ROOT).trim();
    }

    /**
     * Gets the set of allowed block IDs.
     *
     * @return unmodifiable set of block IDs
     */
    public Set<String> getAllowedBlocks() {
        return Collections.unmodifiableSet(allowedBlocks);
    }

    /**
     * Creates a BlockMask from a comma-separated string.
     *
     * @param blockList comma-separated block IDs (e.g., "stone,dirt,grass_block")
     * @return the created mask
     */
    public static BlockMask fromString(String blockList) {
        if (blockList == null || blockList.isEmpty()) {
            return new BlockMask();
        }

        String[] parts = COMMA_PATTERN.split(blockList);
        return new BlockMask(Arrays.asList(parts));
    }

    @Override
    public String toString() {
        if (allowedBlocks.isEmpty()) return "false";
        Set<String> names = new TreeSet<>();
        for (String id : allowedBlocks) names.add(id.startsWith("minecraft:") ? id.substring("minecraft:".length()) : id);
        return String.join("|", names);
    }
}


