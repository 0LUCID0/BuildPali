package dev.buildpali.gui.platform.fabric.v1_21_1.client.gizmo;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.entity.decoration.DisplayEntity;
import net.minecraft.util.math.Vec3d;
import org.joml.Vector3f;

/**
 * The box a display's model fills before it is sized and turned: what the gizmo's face plates lie on.
 *
 * @param lo     its lowest corner, in the model's own blocks
 * @param hi     its highest corner
 * @param pinned whether the face across from a dragged one stays (the server does not know how wide a text is)
 */
record DisplayModelBox(Vector3f lo, Vector3f hi, boolean pinned) {

    /** A text's pixel in blocks, as the game draws it. */
    private static final float PIXEL = 0.025f;

    static DisplayModelBox of(DisplayEntity d) {
        if (d instanceof DisplayEntity.ItemDisplayEntity) return new DisplayModelBox(new Vector3f(-0.5f), new Vector3f(0.5f), true);
        if (!(d instanceof DisplayEntity.TextDisplayEntity text)) return new DisplayModelBox(new Vector3f(), new Vector3f(1f), true);
        var data = text.getData();
        int wide = 1, lines = 1;
        if (data != null) {
            TextRenderer font = MinecraftClient.getInstance().textRenderer;
            var wrapped = font.wrapLines(data.text(), data.lineWidth());
            lines = Math.max(1, wrapped.size());
            for (var line : wrapped) wide = Math.max(wide, font.getWidth(line));
        }
        return ofText(wide, lines);
    }

    /** A text that wide (pixels) and that many lines high stands on its point, in the middle of it. */
    static DisplayModelBox ofText(int wide, int lines) {
        float half = wide * PIXEL / 2f;
        return new DisplayModelBox(new Vector3f(-half, 0f, 0f), new Vector3f(half, lines * 10 * PIXEL, 0f), false);
    }

    /** How long the sized model is along its own {@code axis}, in blocks. */
    double length(DisplayEntity d, int axis) {
        return Math.abs(DisplayEntity.getTransformation(d.getDataTracker()).getScale().get(axis)) * (hi.get(axis) - lo.get(axis));
    }

    /** The middle of the drawn model in the world. */
    Vec3d middle(DisplayEntity d) {
        var pose = DisplayEntity.getTransformation(d.getDataTracker());
        Vector3f mid = pose.getRightRotation().transform(new Vector3f(lo).add(hi).mul(0.5f)).mul(pose.getScale());
        EntityGizmoController.ownRotation(d).transform(mid);
        Vector3f shift = new org.joml.Quaternionf()
            .rotationYXZ((float) Math.toRadians(-d.getYaw()), (float) Math.toRadians(d.getPitch()), 0f)
            .transform(new Vector3f(pose.getTranslation()));
        return d.getPos().add(mid.x + shift.x, mid.y + shift.y, mid.z + shift.z);
    }

    /** How far it is, in the model's own blocks, from the point that stays to the face dragged on that side. */
    double growing(int axis, int sign) {
        return pinned ? hi.get(axis) - lo.get(axis) : sign > 0 ? hi.get(axis) : -lo.get(axis);
    }

    /** How far along its own axis the model moves beside growing about the entity's point, so that the other face stays. */
    float moved(int axis, int sign, float shift, float was, float now) {
        if (!pinned || was == 0f) return 0f;
        float staying = sign > 0 ? lo.get(axis) : hi.get(axis);
        return -(now - was) * staying - shift * (now / was - 1f);
    }
}
