package dev.buildpali.api.math;

import dev.buildpali.api.world.Vector3f;

import java.util.Objects;

/**
 * Represents a 3D transformation (translation, rotation, scale).
 */
public final class Transform3f {
    private final Vector3f translation;
    private final Vector3f rotation;  // Euler angles in degrees
    private final Vector3f scale;

    public Transform3f(Vector3f translation, Vector3f rotation, Vector3f scale) {
        this.translation = translation != null ? translation : new Vector3f(0, 0, 0);
        this.rotation = rotation != null ? rotation : new Vector3f(0, 0, 0);
        this.scale = scale != null ? scale : new Vector3f(1, 1, 1);
    }

    /**
     * Create an identity transform (no translation, rotation, or scaling).
     */
    public static Transform3f identity() {
        return new Transform3f(
            new Vector3f(0, 0, 0),
            new Vector3f(0, 0, 0),
            new Vector3f(1, 1, 1)
        );
    }

    /**
     * Create a transform with only translation.
     */
    public static Transform3f translate(Vector3f translation) {
        return new Transform3f(translation, new Vector3f(0, 0, 0), new Vector3f(1, 1, 1));
    }

    /**
     * Create a transform with only rotation.
     */
    public static Transform3f rotate(Vector3f rotation) {
        return new Transform3f(new Vector3f(0, 0, 0), rotation, new Vector3f(1, 1, 1));
    }

    /**
     * Create a transform with only scale.
     */
    public static Transform3f scale(Vector3f scale) {
        return new Transform3f(new Vector3f(0, 0, 0), new Vector3f(0, 0, 0), scale);
    }

    public Vector3f getTranslation() {
        return translation;
    }

    public Vector3f getRotation() {
        return rotation;
    }

    public Vector3f getScale() {
        return scale;
    }

    /**
     * Combine this transform with another.
     */
    public Transform3f combine(Transform3f other) {
        return new Transform3f(
            this.translation.add(other.translation),
            this.rotation.add(other.rotation),
            new Vector3f(
                this.scale.getX() * other.scale.getX(),
                this.scale.getY() * other.scale.getY(),
                this.scale.getZ() * other.scale.getZ()
            )
        );
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Transform3f)) return false;
        Transform3f that = (Transform3f) o;
        return Objects.equals(translation, that.translation) &&
               Objects.equals(rotation, that.rotation) &&
               Objects.equals(scale, that.scale);
    }

    @Override
    public int hashCode() {
        int result = translation != null ? translation.hashCode() : 0;
        result = 31 * result + (rotation != null ? rotation.hashCode() : 0);
        result = 31 * result + (scale != null ? scale.hashCode() : 0);
        return result;
    }

    @Override
    public String toString() {
        return "Transform3f{" +
               "translation=" + translation +
               ", rotation=" + rotation +
               ", scale=" + scale +
               '}';
    }
}

