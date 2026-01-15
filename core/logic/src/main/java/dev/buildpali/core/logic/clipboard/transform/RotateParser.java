package dev.buildpali.core.logic.clipboard.transform;

/**
 * Parse examples:
 *  - "90" -> rotate 90
 *  - "" or null -> rotate 90 (default)
 */
public final class RotateParser implements TransformParser {
    @Override
    public ITransform parse(String arguments) throws IllegalArgumentException {
        if (arguments == null || arguments.trim().isEmpty()) {
            return new RotateTransform(90);
        }
        String a = arguments.trim();
        try {
            int deg = Integer.parseInt(a);
            return new RotateTransform(deg);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Invalid rotate degrees: " + a);
        }
    }
}

