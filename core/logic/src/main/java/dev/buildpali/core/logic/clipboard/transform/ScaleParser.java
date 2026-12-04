package dev.buildpali.core.logic.clipboard.transform;

/**
 * Parses the integer factor of the scale clipboard transform token (for example {@code #scale[2]}) into a {@link ScaleTransform}.
 */
public final class ScaleParser implements TransformParser {
    @Override
    public ITransform parse(String arguments) throws IllegalArgumentException {
        int factor = TransformParseUtils.parseRequiredPositiveInt(
            "scale",
            arguments,
            1,
            "Scale requires an integer factor, e.g. #scale[2]",
            "Scale factor must be >= 1"
        );
        return new ScaleTransform(factor);
    }
}



