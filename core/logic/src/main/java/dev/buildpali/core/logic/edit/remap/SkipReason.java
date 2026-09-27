package dev.buildpali.core.logic.edit.remap;

/**
 * Reasons why a block might be skipped during remapping.
 */
public enum SkipReason {
    /** Block ID doesn't contain the from_token */
    NO_MATCH,
    /** Target block doesn't exist in registry */
    TARGET_NOT_FOUND,
    /** Target block exists but property transfer failed */
    PROPERTY_MISMATCH,
    /** Block is explicitly excluded */
    EXCLUDED
}
