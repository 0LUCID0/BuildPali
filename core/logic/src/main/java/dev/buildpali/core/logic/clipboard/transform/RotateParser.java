package dev.buildpali.core.logic.clipboard.transform;

/**
 * Parse examples:
 *  - "90" -> rotate 90
 *  - "" or null -> rotate 90 (default)
 */
public final class RotateParser implements TransformParser {
    @Override
    public ITransform parse(String arguments) throws IllegalArgumentException {
        if (TransformParseUtils.isBlank(arguments)) {
            return new RotateTransform(90);
        }
        int deg = TransformParseUtils.parseInt("rotate", arguments, "Invalid rotate degrees: " + arguments);
        return new RotateTransform(deg);
    }
}



