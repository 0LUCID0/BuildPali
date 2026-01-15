// dev/buildpali/api/capabilities/EditCapabilities.java
package dev.buildpali.api.capabilities;

/**
 * Describes what kind of edit operations are supported for a given world.
 *
 * Platform implementations should return an immutable instance per-world
 * (or per-dimension) that reflects actual engine limits and features.
 */
public interface EditCapabilities {

    /**
     * @return true if this world is safe to edit from asynchronous threads.
     *         If false, all edits must be funneled through the main thread.
     */
    boolean isAsyncSafe();

    /**
     * @return minimum build height (inclusive) supported by this world.
     *         Typically, something like -64 or 0 depending on a version.
     */
    int getMinY();

    /**
     * @return maximum build height (exclusive or inclusive depending on
     *         platform contract; document in platform implementation).
     *         Typically, something like 320 or 256.
     */
    int getMaxY();

    /**
     * @return true if block light (emitted light) can be edited directly.
     */
    boolean supportsBlockLightEdit();

    /**
     * @return true if skylight can be edited directly.
     */
    boolean supportsSkyLightEdit();

    /**
     * @return true if biome data can be edited in this world.
     */
    boolean supportsBiomeEdit();

    /**
     * @return true if entities (spawn/remove/move) can be edited
     *         via the WorldAccess/entity APIs.
     */
    boolean supportsEntityEdit();

    /**
     * @return true if world snapshots (for undo/rollback) are supported
     *         by the platform for this world.
     */
    boolean supportsSnapshots();
}