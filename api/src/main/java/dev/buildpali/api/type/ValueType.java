package dev.buildpali.api.type;

import java.util.Collections;
import java.util.List;

/**
 * One entry of the type registry: which words it takes, the value a word means, completions and its parent type.
 *
 * <p>{@link #accepts} looks only at the shape of the text, so it is cheap enough to run per keystroke and while slots
 * are being assigned; checks that need the world (a block exists, a player is online) happen once, at execution.
 */
public interface ValueType {

    /** The registry name, an unabbreviated English word such as {@code integer}. */
    String name();

    /** The more general type this one narrows ({@code integer} narrows {@code number}); null for a root. */
    ValueType parent();

    /** Whether the text has this type's shape. Never throws. */
    boolean accepts(String text);

    /**
     * The value the text means. Throws {@link IllegalArgumentException} with a reason when the text is not accepted,
     * so {@code accepts(t)} is true exactly when {@code parse(t)} returns.
     */
    Object parse(String text);

    /** Words to offer for the typed prefix; empty when the type has no fixed words. */
    default List<String> suggestions(String prefix) {
        return Collections.emptyList();
    }

    /** The default written in a declaration ({@code integer(default=5)}), or null when the slot is required. */
    default String defaultText() {
        return null;
    }

    /** The type of each item when a value is several joined by commas ({@code list(pattern)}), else null. */
    default ValueType element() {
        return null;
    }

    /** How many parents lie above this type: a deeper type is more specific and is tried first. */
    default int depth() {
        int d = 0;
        for (ValueType p = parent(); p != null; p = p.parent()) d++;
        return d;
    }

    /** Whether this type is {@code other} or narrows it. */
    default boolean isA(ValueType other) {
        for (ValueType t = this; t != null; t = t.parent()) if (t.name().equals(other.name())) return true;
        return false;
    }
}
