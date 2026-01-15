// dev/buildpali/api/world/biome/BiomeRef.java
package dev.buildpali.api.world.biome;

/**
 * Immutable reference to a biome.
 *
 * <p>This interface is intentionally minimal.  
 * Implementations may internally wrap platform-native biome handles.</p>
 */
public interface BiomeRef {

    /** Returns the biome’s namespaced identifier (e.g. "minecraft:plains"). */
    String getId();

    /**
     * Implementations should define equals/hashCode by id only.
     * Biomes are treated as value-identities.
     */
    @Override boolean equals(Object o);

    @Override int hashCode();
}