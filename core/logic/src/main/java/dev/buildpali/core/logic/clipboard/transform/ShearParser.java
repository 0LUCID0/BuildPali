package dev.buildpali.core.logic.clipboard.transform;

public final class ShearParser implements TransformParser {
    @Override
    public ITransform parse(String arguments) throws IllegalArgumentException {
        int factor = TransformParseUtils.parseRequiredInt(
            "shear",
            arguments,
            "shear requires an integer factor",
            "Invalid shear factor: " + arguments
        );
        return new ShearTransform(factor);
    }
}



