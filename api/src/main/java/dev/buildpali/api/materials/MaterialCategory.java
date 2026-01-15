// dev/buildpali/api/materials/MaterialCategory.java
package dev.buildpali.api.materials;

import java.util.Objects;

/**
 * Represents a logical material category.
 *
 * Examples:
 *   WOOL.RED
 *   CONCRETE.BLUE
 *   WOOD.OAK
 *   STONE.ANDESITE
 *
 * Categories are NOT block IDs — they are abstract groups used by
 * Retexture, Replace, Pattern resolution, etc.
 */
public final class MaterialCategory {

    /** Canonical ID such as "WOOL.RED" or "STONE.ANDESITE". */
    private final String id;

    /** Optional human-readable label ("Red Wool", "Oak Wood"). */
    private final String label;

    /**
     * @param id    canonical unique ID
     * @param label optional display label, may be null
     */
    public MaterialCategory(String id, String label) {
        this.id = Objects.requireNonNull(id, "id");
        this.label = label;
    }

    /** @return canonical category ID such as "WOOL.RED". */
    public String getId() {
        return id;
    }

    /** @return human-readable label or null. */
    public String getLabel() {
        return label;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof MaterialCategory)) return false;
        MaterialCategory that = (MaterialCategory) o;
        return id.equals(that.id);
    }

    @Override
    public int hashCode() {
        return id.hashCode();
    }

    @Override
    public String toString() {
        return label != null ? id + " (" + label + ")" : id;
    }
}