package dev.buildpali.ai.logic.synthesis;

public final class SynthesisException extends RuntimeException {
    public SynthesisException(String message) {
        super(message);
    }
    public SynthesisException(String message, Throwable cause) {
        super(message, cause);
    }
}
