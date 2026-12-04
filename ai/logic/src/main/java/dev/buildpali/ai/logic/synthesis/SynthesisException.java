package dev.buildpali.ai.logic.synthesis;

/** Thrown when synthesis cannot go on: a schema fails design-first validation or a required mod has no isolation policy. */
public final class SynthesisException extends RuntimeException {
    public SynthesisException(String message) {
        super(message);
    }
    public SynthesisException(String message, Throwable cause) {
        super(message, cause);
    }
}
