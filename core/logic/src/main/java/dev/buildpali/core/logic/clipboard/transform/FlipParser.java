package dev.buildpali.core.logic.clipboard.transform;

public final class FlipParser implements TransformParser {
    @Override
    public ITransform parse(String arguments) throws IllegalArgumentException {
        // arguments ignored for flip
        return new FlipTransform();
    }
}

