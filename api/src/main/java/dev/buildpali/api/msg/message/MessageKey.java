package dev.buildpali.api.msg.message;

import java.util.Objects;

/**
 * Represents a message key for internationalization.
 * Message keys are used to look up localized strings.
 */
public final class MessageKey {
    private final String key;

    public MessageKey(String key) {
        this.key = key;
    }

    public String key() {
        return key;
    }

    /**
     * Create a message key from a string.
     */
    public static MessageKey of(String key) {
        return new MessageKey(key);
    }

    @Override
    public String toString() {
        return key;
    }

    @Override
    public boolean equals(Object obj) {
        if (this == obj) return true;
        if (!(obj instanceof MessageKey)) return false;
        MessageKey other = (MessageKey) obj;
        return Objects.equals(key, other.key);
    }

    @Override
    public int hashCode() {
        return key != null ? key.hashCode() : 0;
    }
}

