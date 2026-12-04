package dev.buildpali.core.logic.clipboard.transform;

/**
 * Parses the integer factor of the shear clipboard transform token into a {@link ShearTransform}.
 */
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



