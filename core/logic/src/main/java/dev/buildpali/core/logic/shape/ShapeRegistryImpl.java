package dev.buildpali.core.logic.shape;

import dev.buildpali.api.msg.InputException;
import dev.buildpali.api.shape.ShapeRegistry;

import dev.buildpali.core.logic.registry.SimpleStringRegistry;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Locale;

/**
 * Implementation of ShapeRegistry with built-in shape generators.
 */
public class ShapeRegistryImpl implements ShapeRegistry {

    private final SimpleStringRegistry<ShapeGenerator> registry = new SimpleStringRegistry<>();

    public ShapeRegistryImpl() {
        registerDefaultShapes();
    }

    private void registerDefaultShapes() {
        // Sphere
        register("sphere", params -> new SphereShape(
            params.getDouble("radius"),
            params.getBoolean("hollow", false)
        ));

        // Cylinder (axis as a numeric code, as for the circle)
        register("cylinder", params -> new CylinderShape(
            params.getDouble("radius"),
            params.getInt("height"),
            params.getBoolean("hollow", false),
            axisFromCode(params.getInt("axis", 0))
        ));

        // Pyramid
        register("pyramid", params -> new PyramidShape(
            params.getInt("base"),
            params.getInt("height"),
            params.getBoolean("hollow", false)
        ));

        // Cone
        register("cone", params -> new ConeShape(
            params.getDouble("radius"),
            params.getInt("height"),
            params.getBoolean("hollow", false),
            axisFromCode(params.getInt("axis", 0))
        ));

        // Torus
        register("torus", params -> new TorusShape(
            params.getDouble("major"),
            params.getDouble("minor"),
            params.getBoolean("hollow", false)
        ));

        // Cuboid/Cube
        register("cuboid", params -> {
            if (params.has("size")) {
                return new CuboidShape(
                    params.getInt("size"),
                    params.getBoolean("hollow", false)
                );
            } else {
                return new CuboidShape(
                    params.getInt("width"),
                    params.getInt("height"),
                    params.getInt("depth"),
                    params.getBoolean("hollow", false)
                );
            }
        });

        register("cube", params -> new CuboidShape(
            params.getInt("size"),
            params.getBoolean("hollow", false)
        ));

        // Dome (half sphere)
        register("dome", params -> new DomeShape(
            params.getDouble("radius"),
            params.getBoolean("hollow", false),
            facingFromCode(params.getInt("facing", 0))
        ));

        // Ellipsoid
        register("ellipsoid", params -> new EllipsoidShape(
            params.getDouble("rx", params.getDouble("radius", 5)),
            params.getDouble("ry", params.getDouble("radius", 5)),
            params.getDouble("rz", params.getDouble("radius", 5)),
            params.getBoolean("hollow", false)
        ));

        // Circle (with axis support - replaces ring and disc)
        // Note: axis is passed as a numeric code: 0=y, 1=x, 2=z
        register("circle", params -> new CircleShape(
            params.getDouble("radius"),
            axisFromCode(params.getInt("axis", 0)),
            params.getBoolean("hollow", false)
        ));
    }

    private static String axisFromCode(int code) {
        switch (code) {
            case 1: return "x";
            case 2: return "z";
            default: return "y";
        }
    }

    /** The numeric code an {@code axis} parameter takes for {@code axis} (x, y, z). */
    public static int axisCode(String axis) {
        return "x".equals(axis) ? 1 : "z".equals(axis) ? 2 : 0;
    }

    private static final String[] FACINGS = {"up", "down", "north", "south", "east", "west"};

    private static String facingFromCode(int code) {
        return code >= 0 && code < FACINGS.length ? FACINGS[code] : "up";
    }

    /** The numeric code a dome's {@code facing} parameter takes for {@code facing} (up, down, north ...). */
    public static int facingCode(String facing) {
        for (int i = 0; i < FACINGS.length; i++) if (FACINGS[i].equals(facing)) return i;
        return 0;
    }

    @Override
    public void register(String shapeType, ShapeGenerator generator) {
        Objects.requireNonNull(shapeType, "shapeType");
        Objects.requireNonNull(generator, "generator");
        registry.register(normalize(shapeType), generator);
    }

    @Override
    public ShapeGenerator getGenerator(String shapeType) {
        return registry.get(normalize(shapeType));
    }

    @Override
    public boolean hasGenerator(String shapeType) {
        return registry.contains(normalize(shapeType));
    }

    @Override
    public Iterable<String> getShapeTypes() {
        return new ArrayList<>(registry.keys());
    }

    private String normalize(String shapeType) {
        return shapeType == null ? null : shapeType.toLowerCase(Locale.ROOT);
    }

    /**
     * Map 기반의 ShapeParameters 구현체.
     */
    public static class SimpleShapeParameters implements ShapeParameters {
        private final Map<String, Object> params;

        public SimpleShapeParameters() {
            this.params = new HashMap<>();
        }

        public SimpleShapeParameters(Map<String, Object> params) {
            this.params = new HashMap<>(params);
        }

        public SimpleShapeParameters set(String key, Object value) {
            params.put(key, value);
            return this;
        }

        @Override
        public double getDouble(String key) {
            return getNumber(key).doubleValue();
        }

        @Override
        public double getDouble(String key, double defaultValue) {
            return has(key) ? getDouble(key) : defaultValue;
        }

        @Override
        public int getInt(String key) {
            return getNumber(key).intValue();
        }

        @Override
        public int getInt(String key, int defaultValue) {
            return has(key) ? getInt(key) : defaultValue;
        }

        @Override
        public boolean getBoolean(String key) {
            Object value = getRequired(key);
            if (value instanceof Boolean) {
                return (Boolean) value;
            }
            throw new InputException("msg.parse.arg.parameter_not_boolean", "Parameter " + key + " is not a boolean", "key", key);
        }

        @Override
        public boolean getBoolean(String key, boolean defaultValue) {
            return has(key) ? getBoolean(key) : defaultValue;
        }

        @Override
        public boolean has(String key) {
            return params.containsKey(key);
        }

        private Object getRequired(String key) {
            Object value = params.get(key);
            if (value == null) {
                throw new InputException("msg.parse.arg.missing_required_parameter", "Missing required parameter: " + key, "key", key);
            }
            return value;
        }

        private Number getNumber(String key) {
            Object value = getRequired(key);
            if (value instanceof Number) {
                return (Number) value;
            }
            throw new InputException("msg.parse.arg.parameter_not_number", "Parameter " + key + " is not a number", "key", key);
        }
    }
}



