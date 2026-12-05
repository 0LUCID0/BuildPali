package dev.buildpali.core.logic.shape;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Block mask and protection filter for sculpt operations.
 */
public class MeshDeformMaskFilter {

    private static final Set<String> NATURAL_BLOCKS = new HashSet<String>(Arrays.asList(
        "stone", "granite", "diorite", "andesite", "deepslate", "tuff", "dirt", "coarse_dirt",
        "rooted_dirt", "grass_block", "podzol", "mycelium", "sand", "red_sand", "gravel",
        "clay", "mud", "sandstone", "red_sandstone", "calcite", "dripstone_block", "ice",
        "packed_ice", "blue_ice", "snow_block", "moss_block", "netherrack", "blackstone",
        "basalt", "end_stone"
    ));
    private static final Pattern COMMA_PATTERN = Pattern.compile("[,|]");

    private final String rawMask;
    private final boolean onlyNatural;
    private final Set<String> targetIds;
    private final boolean invert;

    public MeshDeformMaskFilter(String mask) {
        if (mask == null || mask.trim().isEmpty()) {
            this.rawMask = "";
            this.onlyNatural = false;
            this.targetIds = null;
            this.invert = false;
        } else {
            String m = mask.trim().toLowerCase(Locale.ROOT);
            if (m.startsWith("!")) {
                this.invert = true;
                m = m.substring(1).trim();
            } else {
                this.invert = false;
            }
            this.rawMask = m;
            if (m.equals("natural()") || m.equals("#natural")) {
                this.onlyNatural = true;
                this.targetIds = null;
            } else {
                this.onlyNatural = false;
                this.targetIds = new HashSet<String>();
                for (String token : COMMA_PATTERN.split(m)) {
                    String id = token.trim();
                    if (id.startsWith("minecraft:")) id = id.substring(10);
                    if (!id.isEmpty()) this.targetIds.add(id);
                }
            }
        }
    }

    public boolean allows(String blockId) {
        if (rawMask.isEmpty()) return true;
        if (blockId == null || blockId.isEmpty()) return true;

        String baseId = blockId.contains(":") ? blockId.substring(blockId.indexOf(':') + 1) : blockId;
        boolean match;
        if (onlyNatural) {
            match = NATURAL_BLOCKS.contains(baseId);
        } else if (targetIds != null) {
            match = targetIds.contains(baseId);
        } else {
            match = true;
        }
        return invert ? !match : match;
    }
}
