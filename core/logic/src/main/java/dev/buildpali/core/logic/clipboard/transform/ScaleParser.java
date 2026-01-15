package dev.buildpali.core.logic.clipboard.transform;

public final class ScaleParser implements TransformParser {
    @Override
    public ITransform parse(String arguments) throws IllegalArgumentException {
        if (arguments == null || arguments.trim().isEmpty()) {
            throw new IllegalArgumentException("Scale requires an integer factor, e.g. #scale[2]");
        }
        try {
            int f = Integer.parseInt(arguments.trim());
            if (f < 1) throw new IllegalArgumentException("Scale factor must be >= 1");
            return new ScaleTransform(f);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Invalid scale factor: " + arguments);
        }
    }
}

