// dev/buildpali/api/materials/MaterialMapping.java
package dev.buildpali.api.materials;
import java.util.ArrayList;
import java.util.Collections;


import java.util.List;
import java.util.Objects;

/**
 * Represents a resolved mapping between a logical MaterialCategory
 * (e.g., WOOL.RED) and one or more actual Minecraft block IDs
 * (e.g., ["minecraft: red_wool", "minecraft: red_carpet"]).
 *
 * This is used by:
 *  • Retexture operations
 *  • Replace operations
 *  • Pattern resolvers
 *  • Any logic requiring category → block resolution
 */
public final class MaterialMapping {

    private final MaterialCategory category;
    private final List<String> blockIds; // immutable

    /**
     * @param category logical material category
     * @param blockIds list of real block IDs (namespaced, e.g. "minecraft: red_wool")
     */
    public MaterialMapping(MaterialCategory category, List<String> blockIds) {
        this.category = Objects.requireNonNull(category, "category");
        Objects.requireNonNull(blockIds, "blockIds");
        this.blockIds = Collections.unmodifiableList(new ArrayList<>(blockIds));
    }

    /** @return logical category (e.g., WOOL.RED) */
    public MaterialCategory getCategory() {
        return category;
    }

    /**
     * @return immutable list of namespaced block IDs
     */
    public List<String> getBlockIds() {
        return blockIds;
    }

    @Override
    public String toString() {
        return "MaterialMapping{" +
                "category=" + category +
                ", blockIds=" + blockIds +
                '}';
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof MaterialMapping)) return false;
        MaterialMapping that = (MaterialMapping) o;
        return category.equals(that.category)
                && blockIds.equals(that.blockIds);
    }

    @Override
    public int hashCode() {
        int result = category.hashCode();
        result = 31 * result + blockIds.hashCode();
        return result;
    }
}