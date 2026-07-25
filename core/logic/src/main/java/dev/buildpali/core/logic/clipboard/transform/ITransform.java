package dev.buildpali.core.logic.clipboard.transform;
import dev.buildpali.api.clipboard.Clipboard;


/**
 * Marker interface for block/transforms that can be applied to clipboard data.
 */
public interface ITransform {
    /**
     * A human-readable id for the transform (e.g., "rotate").
     */
    String id();

    /**
     * Apply this transform to an API Clipboard and return a new transformed Clipboard.
     */
    Clipboard apply(Clipboard clipboard);
}
