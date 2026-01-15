package dev.buildpali.core.logic.clipboard.transform;

/**
 * Mirror parser: arguments may be axis 'x' or 'z' (default 'x')
 */
public final class MirrorParser implements TransformParser {
    @Override
    public ITransform parse(String arguments) throws IllegalArgumentException {
        String axis = "x";
        if (arguments != null && !arguments.trim().isEmpty()) {
            String a = arguments.trim().toLowerCase();
            if (!a.equals("x") && !a.equals("z")) {
                throw new IllegalArgumentException("Invalid mirror axis: " + a + " (allowed: x,z)");
            }
            axis = a;
        }
        return new MirrorTransform(axis);
    }
}

