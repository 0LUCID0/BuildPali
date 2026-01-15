package dev.buildpali.api.annotations;

import java.lang.annotation.*;

/**
 * Service Provider Interface annotation.
 * Marks interfaces that are designed to be implemented by service providers.
 */
@Documented
@Retention(RetentionPolicy.RUNTIME)
@Target({ElementType.TYPE})
public @interface SPI {
    /**
     * The default implementation class name (optional).
     */
    String value() default "";
}
