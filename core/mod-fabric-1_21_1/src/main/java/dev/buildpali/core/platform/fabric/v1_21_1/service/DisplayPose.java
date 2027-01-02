package dev.buildpali.core.platform.fabric.v1_21_1.service;

import dev.buildpali.core.logic.clipboard.transform.ClipboardTransform;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;
import net.minecraft.nbt.NbtFloat;
import net.minecraft.nbt.NbtList;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.Locale;

/**
 * A display entity's {@code transformation}: turns, sizes and mirrors its model about the entity's own point.
 *
 * <p>The game draws a model point p at {@code translation + left * (scale * (right * p))}, turned by the entity's yaw
 * and pitch. A block's model starts at its corner, so a turn that left the translation alone would swing it off its
 * place.</p>
 */
public record DisplayPose(Vector3f translation, Quaternionf left, Vector3f scale, Quaternionf right) {

    private static final float MIN_SCALE = 0.05f, MAX_SCALE = 16f;

    /**
     * No turn (the entity's yaw turns it) and a uniform {@code size}. A block is shifted to sit centred on its point,
     * an item sits half its size up, text stays at the point.
     */
    public static DisplayPose upright(float size, String kind) {
        float s = Math.clamp(size, MIN_SCALE, MAX_SCALE);
        Vector3f shift = switch (kind) {
            case "block" -> new Vector3f(-s / 2f, -s / 2f, -s / 2f);
            case "item" -> new Vector3f(0f, s / 2f, 0f);
            default -> new Vector3f();
        };
        return new DisplayPose(shift, new Quaternionf(), new Vector3f(s), new Quaternionf());
    }

    /** The pose saved in an entity's data; without one, the game's own default (no shift, no turn, size 1). */
    public static DisplayPose of(NbtCompound entity) {
        NbtCompound t = entity.getCompound("transformation");
        return new DisplayPose(vector(t, "translation", 0f), quaternion(t, "left_rotation"),
            vector(t, "scale", 1f), quaternion(t, "right_rotation"));
    }

    public void writeTo(NbtCompound entity) {
        NbtCompound t = new NbtCompound();
        t.put("translation", floats(translation.x, translation.y, translation.z));
        t.put("left_rotation", floats(left.x, left.y, left.z, left.w));
        t.put("scale", floats(scale.x, scale.y, scale.z));
        t.put("right_rotation", floats(right.x, right.y, right.z, right.w));
        entity.put("transformation", t);
    }

    /** Turned by {@code by} about the entity's point. */
    public DisplayPose turned(Quaternionf by) {
        return new DisplayPose(by.transform(new Vector3f(translation)), new Quaternionf(by).mul(left).normalize(), scale, right);
    }

    /** Sized by a factor along each of the model's own axes, about the entity's point. */
    public DisplayPose sized(float fx, float fy, float fz) {
        return sized(fx, fy, fz, -1, 0, 0f);
    }

    /**
     * Sized by a factor along each of the model's own axes while keeping {@code entity.pos} fixed.
     * When {@code anchorAxis} is 0/1/2 and {@code anchorSign} is +1/-1, the opposite face stays fixed (one-way scale)
     * of a model one block long that starts at {@code modelStart} ({@link #modelStart}).
     */
    public DisplayPose sized(float fx, float fy, float fz, int anchorAxis, int anchorSign, float modelStart) {
        Vector3f size = new Vector3f(Math.clamp(scale.x * fx, MIN_SCALE, MAX_SCALE),
            Math.clamp(scale.y * fy, MIN_SCALE, MAX_SCALE), Math.clamp(scale.z * fz, MIN_SCALE, MAX_SCALE));
        Vector3f shift = new Quaternionf(left).conjugate().transform(new Vector3f(translation));
        if (anchorAxis >= 0 && anchorAxis <= 2 && anchorSign != 0) {
            float oldS = scale.get(anchorAxis);
            float newS = size.get(anchorAxis);
            float delta = newS - oldS;
            // the face across from the dragged one: what it grows by is taken back
            float staying = anchorSign > 0 ? modelStart : modelStart + 1f;
            shift.setComponent(anchorAxis, shift.get(anchorAxis) - delta * staying);
            // Other two axes still scale proportionally around their center.
            for (int k = 0; k < 3; k++) {
                if (k != anchorAxis) shift.setComponent(k, shift.get(k) * ratio(size.get(k), scale.get(k)));
            }
        } else {
            shift.mul(ratio(size.x, scale.x), ratio(size.y, scale.y), ratio(size.z, scale.z));
        }
        return new DisplayPose(left.transform(shift), left, size, right);
    }

    /** Where the model of a display of {@code kind} starts on each axis: a block's at its corner, an item's half a block before its middle. */
    public static float modelStart(String kind) {
        return "item".equals(kind) ? -0.5f : 0f;
    }

    private static float ratio(float now, float was) {
        return was == 0f ? 1f : now / was;
    }

    /**
     * Mirrored across {@code axis} through the entity's point. A model that starts at its corner ({@code cornerModel}: a
     * block, 0 to 1 on each axis) is shifted by its own length, as its mirrored state is drawn from that corner again.
     */
    public DisplayPose mirrored(ClipboardTransform.FlipAxis axis, boolean cornerModel) {
        Vector3f across = switch (axis) {
            case X -> new Vector3f(1, 0, 0);
            case Y -> new Vector3f(0, 1, 0);
            case Z -> new Vector3f(0, 0, 1);
        };
        Quaternionf l = mirrored(left, across), r = mirrored(right, across);
        Vector3f shift = new Vector3f(translation).sub(new Vector3f(across).mul(2 * translation.dot(across)));
        if (cornerModel) shift.sub(l.transform(r.transform(new Vector3f(across)).mul(scale)));
        return new DisplayPose(shift, l, scale, r);
    }

    /** The same turn seen in the mirror: about the mirrored axis, the other way round. */
    private static Quaternionf mirrored(Quaternionf q, Vector3f across) {
        float along = 2 * (q.x * across.x + q.y * across.y + q.z * across.z);
        return new Quaternionf(along * across.x - q.x, along * across.y - q.y, along * across.z - q.z, q.w);
    }

    /** The largest of its three sizes. */
    public float size() {
        return Math.max(scale.x, Math.max(scale.y, scale.z));
    }

    /** The turn the entity's yaw and pitch give its model. */
    public static Quaternionf facing(float yaw, float pitch) {
        return new Quaternionf().rotationYXZ((float) Math.toRadians(-yaw), (float) Math.toRadians(pitch), 0f);
    }

    /** The turn of {@code degrees} about {@code axis} ("x", "y" or "z"), in the block rotation's sense. */
    public static Quaternionf turn(String axis, double degrees) {
        float r = (float) Math.toRadians(degrees);
        return switch (axis == null ? "y" : axis.trim().toLowerCase(Locale.ROOT)) {
            case "x" -> new Quaternionf().rotateX(r);
            case "z" -> new Quaternionf().rotateZ(r);
            default -> new Quaternionf().rotateY(-r);   // JOML turns east towards north about +Y
        };
    }

    private static Vector3f vector(NbtCompound t, String key, float missing) {
        NbtList l = t.getList(key, NbtElement.FLOAT_TYPE);
        return l.size() < 3 ? new Vector3f(missing) : new Vector3f(l.getFloat(0), l.getFloat(1), l.getFloat(2));
    }

    private static Quaternionf quaternion(NbtCompound t, String key) {
        NbtList l = t.getList(key, NbtElement.FLOAT_TYPE);
        return l.size() < 4 ? new Quaternionf() : new Quaternionf(l.getFloat(0), l.getFloat(1), l.getFloat(2), l.getFloat(3));
    }

    static NbtList floats(float... values) {
        NbtList l = new NbtList();
        for (float f : values) l.add(NbtFloat.of(f));
        return l;
    }
}
