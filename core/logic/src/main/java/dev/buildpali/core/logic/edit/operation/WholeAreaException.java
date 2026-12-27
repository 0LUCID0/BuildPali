package dev.buildpali.core.logic.edit.operation;

import dev.buildpali.api.msg.InputException;

/**
 * Refuses an edit whose pattern counts its cells ({@code exact(...)}) where the count cannot be kept: too many cells, or
 * writes that go to other places than the cells counted.
 */
public final class WholeAreaException extends InputException {

    private WholeAreaException(String key, String english, Object... args) {
        super(key, english, args);
    }

    static WholeAreaException tooLarge(int limit) {
        return new WholeAreaException("msg.engine.exact_too_large",
            "exact(...) counts its cells before it places any, at most " + limit + " of them. Edit a smaller area.",
            "limit", limit);
    }

    static WholeAreaException transformed() {
        return new WholeAreaException("msg.engine.exact_transform",
            "exact(...) cannot keep its counts while an edit transform moves or repeats the blocks. Turn the transform off first.");
    }
}
