package dev.buildpali.api.annotations;

import java.lang.annotation.*;

/**
 * Internal API annotation.
 * Marks classes, methods, or fields that are internal to the implementation
 * and should not be used by external code.
 */
@Documented
@Retention(RetentionPolicy.SOURCE)
@Target({ElementType.TYPE, ElementType.METHOD, ElementType.FIELD, ElementType.CONSTRUCTOR})
public @interface Internal {
}

