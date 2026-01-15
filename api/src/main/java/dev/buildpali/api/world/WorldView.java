// dev/buildpali/api/world/WorldView.java
package dev.buildpali.api.world;

/**
 * Immutable lightweight reference to a world.
 *
 * <p>This does NOT provide block-access methods (WorldAccess does that).  
 * A WorldView only identifies the world and allows higher-level APIs to know
 * “which world” is being referenced without giving write access.</p>
 */
public interface WorldView {

    /** Unique world identifier (e.g., "world", "nether", UUID, etc.) */
    String getId();

    /** Display name of the world (may equal id or be user-friendly). */
    String getName();

    /** True if the world is loaded and available for editing. */
    boolean isLoaded();

    /**
     * Implementations must define equals/hashCode based ONLY on getId().
     * Consumers rely on the guarantee that different world instances with
     * the same ID compare equal.
     */
    @Override boolean equals(Object o);

    @Override int hashCode();
}