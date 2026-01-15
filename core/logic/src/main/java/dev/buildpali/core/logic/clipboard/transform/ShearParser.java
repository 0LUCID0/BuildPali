package dev.buildpali.core.logic.clipboard.transform;

public final class ShearParser implements TransformParser {
    @Override
    public ITransform parse(String arguments) throws IllegalArgumentException {
        if (arguments == null || arguments.trim().isEmpty()) throw new IllegalArgumentException("shear requires an integer factor");
        try {
            int v = Integer.parseInt(arguments.trim());
            return new ShearTransform(v);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Invalid shear factor: " + arguments);
        }
    }
}

