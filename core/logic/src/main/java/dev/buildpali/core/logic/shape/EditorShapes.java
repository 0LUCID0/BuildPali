package dev.buildpali.core.logic.shape;

import dev.buildpali.api.shape.Shape;
import dev.buildpali.api.world.BlockPos3i;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;

/**
 * The editor's shape tool's shapes, one place for both sides: the server places them
 * ({@code EditorBrushActionDispatcher.applyShape}) and the client's ghost previews them from the same
 * call, so the ghost is the shape that will be placed - not a hand-drawn approximation of it.
 * <p>
 * A type is one of {@link #KEYS}, or one with an {@code h} in front ("hsphere") for its hollow form.
 * The radius and the height are clamped as the server clamps them.
 */
public final class EditorShapes {

    public static final Set<String> KEYS = Collections.unmodifiableSet(new HashSet<>(Arrays.asList(
        "sphere", "dome", "cylinder", "cone", "pyramid", "ellipsoid", "torus", "cuboid", "circle")));
    public static final int MAX_RADIUS = 64, MAX_HEIGHT = 128;

    private EditorShapes() {
    }

    /** Whether {@code type} is a hollow form ("h" and a key). */
    public static boolean hollow(String type) {
        return type != null && type.length() > 1 && type.charAt(0) == 'h' && KEYS.contains(type.substring(1));
    }

    /**
     * The shape {@code type} of radius {@code r} and height {@code h} at {@code pos}; {@code flippedY}: mirrored upside
     * down (a dome opening downwards, under a Y mirror).
     */
    public static Shape at(String type, int r, int h, BlockPos3i pos, boolean flippedY) {
        String t = type == null ? "sphere" : type;
        boolean hollow = hollow(t);
        String base = hollow ? t.substring(1) : t;
        int radius = Math.max(1, Math.min(MAX_RADIUS, r));
        int height = Math.max(1, Math.min(MAX_HEIGHT, h));
        switch (base) {
            case "dome":
                return new DomeShape(radius, hollow, flippedY ? "down" : "up", pos);
            case "cylinder":
                return new CylinderShape(radius, height, hollow, pos);
            case "cone":
                return new ConeShape(radius, height, hollow, pos);
            case "pyramid":
                return new PyramidShape(radius, radius, hollow, pos);
            case "ellipsoid":
                return new EllipsoidShape(radius, radius, radius, hollow, pos);
            case "torus":
                return new TorusShape(radius, Math.max(1, radius / 3.0), hollow, pos);
            case "cuboid":
                return new CuboidShape(radius * 2, height, radius * 2, hollow, pos);
            case "circle":
                return new CircleShape(radius, "y", hollow, pos);
            default:
                return new SphereShape(radius, hollow, pos);
        }
    }
}
