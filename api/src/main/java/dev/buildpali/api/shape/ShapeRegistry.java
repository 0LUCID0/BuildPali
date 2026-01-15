package dev.buildpali.api.shape;

import dev.buildpali.api.annotations.SPI;

/**
 * Registry for shape generators.
 * Platform implementations provide shape generators for various geometric forms.
 */
@SPI
public interface ShapeRegistry {

    /**
     * Registers a shape generator.
     *
     * @param shapeType unique identifier for the shape
     * @param generator shape generator function
     */
    void register(String shapeType, ShapeGenerator generator);

    /**
     * Gets a shape generator by type.
     *
     * @param shapeType shape type identifier
     * @return shape generator, or null if not found
     */
    ShapeGenerator getGenerator(String shapeType);

    /**
     * Checks if a shape type is registered.
     *
     * @param shapeType shape type to check
     * @return true if registered
     */
    boolean hasGenerator(String shapeType);

    /**
     * Gets all registered shape types.
     *
     * @return iterable of shape type identifiers
     */
    Iterable<String> getShapeTypes();

    /**
     * Functional interface for shape generation.
     */
    @FunctionalInterface
    interface ShapeGenerator {
        /**
         * Creates a shape with the given parameters.
         *
         * @param params shape parameters
         * @return generated shape
         */
        Shape generate(ShapeParameters params);
    }

    /**
     * Parameters for shape generation.
     */
    interface ShapeParameters {
        /**
         * Gets a required double parameter.
         */
        double getDouble(String key);

        /**
         * Gets an optional double parameter with default.
         */
        double getDouble(String key, double defaultValue);

        /**
         * Gets a required int parameter.
         */
        int getInt(String key);

        /**
         * Gets an optional int parameter with default.
         */
        int getInt(String key, int defaultValue);

        /**
         * Gets a required boolean parameter.
         */
        boolean getBoolean(String key);

        /**
         * Gets an optional boolean parameter with default.
         */
        boolean getBoolean(String key, boolean defaultValue);

        /**
         * Checks if a parameter exists.
         */
        boolean has(String key);
    }
}

