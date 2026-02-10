package dev.buildpali.core.logic.clipboard.transform;

/**
 * Mirror parser: arguments may be axis 'x' or 'z' (default 'x')
 */
public final class MirrorParser implements TransformParser {
    @Override
    public ITransform parse(String arguments) throws IllegalArgumentException {
        String axis = TransformParseUtils.parseAxis(arguments, "x", "x", "z");
        return new MirrorTransform(axis);
    }
}


