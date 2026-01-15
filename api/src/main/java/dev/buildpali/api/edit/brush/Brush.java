package dev.buildpali.api.edit.brush;

/**
 * Represents a high-level brush tool that performs an editing action
 * based on the given BrushContext. A Brush is stateless and fully reusable.
 *
 * Core and platform modules provide implementations of this interface.
 */
public interface Brush {

    /**
     * Returns the unique identifier of this brush.
     * Example: "sphere", "cylinder", "smooth", "clipboard".
     *
     * @return lowercase, unique brush identifier
     */
    String getId();

    /**
     * Executes the brush logic using the given BrushContext.
     * Implementations may perform region scanning, apply patterns,
     * use masks, and schedule operations on the underlying world.
     *
     * Implementations must respect the capabilities of the world,
     * and must avoid blocking operations on asynchronous threads.
     *
     * @param ctx context of the brush execution
     * @throws Exception any error occurred during the execution
     */
    void apply(BrushContext ctx) throws Exception;

}