package dev.buildpali.core.logic.clipboard.transform;

/**
 * Turns the flip clipboard transform token into a vertical {@link FlipTransform}; any arguments are ignored.
 */
public final class FlipParser implements TransformParser {
    @Override
    public ITransform parse(String arguments) throws IllegalArgumentException {
        // arguments ignored for flip
        return new FlipTransform();
    }
}

