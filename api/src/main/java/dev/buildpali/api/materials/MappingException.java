package dev.buildpali.api.materials;

/** Thrown by a material mapper when a legacy block value cannot be mapped and its policy is to fail rather than return null. */
public class MappingException extends Exception {
    public MappingException(String message) { super(message); }
    public MappingException(String message, Throwable cause) { super(message, cause); }
}

