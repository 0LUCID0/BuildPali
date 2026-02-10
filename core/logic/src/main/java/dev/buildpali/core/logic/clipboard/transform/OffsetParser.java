package dev.buildpali.core.logic.clipboard.transform;

public final class OffsetParser implements TransformParser {
    @Override
    public ITransform parse(String arguments) throws IllegalArgumentException {
        int[] values = TransformParseUtils.parseOffset(arguments);
        return new OffsetTransform(values[0], values[1], values[2]);
    }
}


