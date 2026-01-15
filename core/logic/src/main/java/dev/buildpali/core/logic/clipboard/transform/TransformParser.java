package dev.buildpali.core.logic.clipboard.transform;

/**
 * Functional interface to parse a transform from a string representation.
 */
@FunctionalInterface
public interface TransformParser {
    ITransform parse(String arguments) throws IllegalArgumentException;
}

