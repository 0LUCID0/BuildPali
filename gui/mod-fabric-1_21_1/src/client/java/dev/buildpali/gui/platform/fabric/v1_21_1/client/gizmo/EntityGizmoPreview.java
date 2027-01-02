package dev.buildpali.gui.platform.fabric.v1_21_1.client.gizmo;

import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import net.minecraft.entity.decoration.DisplayEntity;
import net.minecraft.util.math.Vec3d;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Draws the picked entities where the gizmo is taking them, during a drag and until the server's answer arrives.
 */
public final class EntityGizmoPreview {

    /** How long a sent change is shown without the server's answer. */
    private static final long WAIT_MS = 1500;

    /** One entity's way: to {@code target}, turned and scaled about its center; {@code was}: its values before. */
    private record Way(Vec3d target, Quaternionf turn, float sx, float sy, float sz,
                       int anchorAxis, int anchorSign, float localShift, EntityValues was, long until) {
        boolean unitScale() { return sx == 1f && sy == 1f && sz == 1f; }
    }

    private static final Map<UUID, Way> ways = new HashMap<>();
    private static boolean pushed;

    private EntityGizmoPreview() {}

    /** Shows {@code all} moved, turned about {@code axis} and scaled ({@code scaleAxis}: 0/1/2 for one axis, -1 uniform). */
    static void show(List<Entity> all, Vec3d move, int axis, double degrees, double scale, int scaleAxis, Vec3d pivot, boolean sent) {
        show(all, move, axis, degrees, scale, scaleAxis, 0, pivot, sent);
    }

    /** As {@link #show(List, Vec3d, int, double, double, int, Vec3d, boolean)}, with optional one-way {@code anchorSign} (+1/-1). */
    static void show(List<Entity> all, Vec3d move, int axis, double degrees, double scale, int scaleAxis, int anchorSign, Vec3d pivot, boolean sent) {
        Quaternionf frameRot = EntityGizmoController.activeGizmoRotation(all);
        Quaternionf turn = EntityGizmoMath.localDeltaTurn(axis, degrees, frameRot);
        long until = sent ? System.currentTimeMillis() + WAIT_MS : Long.MAX_VALUE;
        for (Entity e : all) {
            boolean model = e instanceof DisplayEntity;
            float sx = 1f, sy = 1f, sz = 1f;
            float localShift = 0f;
            if (model) {
                float fx = scaleAxis == -1 || scaleAxis == 0 ? (float) scale : 1f;
                float fy = scaleAxis == -1 || scaleAxis == 1 ? (float) scale : 1f;
                float fz = scaleAxis == -1 || scaleAxis == 2 ? (float) scale : 1f;
                DisplayEntity d = (DisplayEntity) e;
                var pose = DisplayEntity.getTransformation(d.getDataTracker());
                var cur = pose.getScale();
                sx = clampedFactor(cur.x, fx);
                sy = clampedFactor(cur.y, fy);
                sz = clampedFactor(cur.z, fz);
                if (scaleAxis >= 0 && scaleAxis <= 2 && anchorSign != 0) {
                    float factor = scaleAxis == 0 ? sx : (scaleAxis == 1 ? sy : sz);
                    Vector3f shift = new Quaternionf(pose.getLeftRotation()).conjugate().transform(new Vector3f(pose.getTranslation()));
                    localShift = DisplayModelBox.of(d).moved(scaleAxis, anchorSign, shift.get(scaleAxis),
                        cur.get(scaleAxis), cur.get(scaleAxis) * factor);
                }
            }
            Vec3d target = pivot == null ? e.getPos() : EntityGizmoMath.about(e.getPos(), pivot, turn, scale);
            ways.put(e.getUuid(), new Way(target.add(move), model || axis == 1 ? turn : new Quaternionf(),
                sx, sy, sz, scaleAxis, anchorSign, localShift, sent ? EntityValues.of(e) : null, until));
        }
    }

    private static float clampedFactor(float cur, float factor) {
        if (cur <= 0f) return factor;
        return Math.max(0.05f, Math.min(16f, cur * factor)) / cur;
    }

    static void clear() {
        ways.clear();
    }

    /** How far from its place in the world {@code e} is drawn. */
    static Vec3d offset(Entity e) {
        Way way = ways.get(e.getUuid());
        return way == null ? Vec3d.ZERO : way.target().subtract(e.getPos());
    }

    /** Where the entity is on its way to, for tests; null when it is on none. */
    public static Vec3d target(UUID id) {
        Way way = ways.get(id);
        return way == null ? null : way.target();
    }

    /** Ends the ways the server has answered, or has not in time; each tick, as an entity out of sight is not drawn. */
    static void tick(ClientWorld world) {
        if (ways.isEmpty()) return;
        Map<UUID, Entity> there = new HashMap<>();
        for (Entity e : world.getEntities()) if (ways.containsKey(e.getUuid())) there.put(e.getUuid(), e);
        ways.entrySet().removeIf(entry -> {
            Way way = entry.getValue();
            Entity e = there.get(entry.getKey());
            if (e == null || System.currentTimeMillis() > way.until()) return true;
            if (way.was() == null) return false;
            boolean turned = way.unitScale() && Math.abs(way.turn().w) > 0.999999f || arrived(way.was(), EntityValues.of(e));
            return turned && way.target().squaredDistanceTo(e.getPos()) < 1e-5;
        });
    }

    /** Before the world draws {@code e}: its matrix takes it along its way. {@link #after} undoes that. */
    public static void before(Entity e, double cameraX, double cameraY, double cameraZ, float tickDelta, MatrixStack matrices) {
        pushed = false;
        Way way = ways.isEmpty() ? null : ways.get(e.getUuid());
        if (way == null) return;
        boolean arrived = way.was() != null && arrived(way.was(), EntityValues.of(e));
        Vec3d at = e.getLerpedPos(tickDelta), left = way.target().subtract(at);
        float x = (float) (at.x - cameraX), y = (float) (at.y - cameraY), z = (float) (at.z - cameraZ);
        matrices.push();
        pushed = true;
        matrices.translate(x + left.x, y + left.y, z + left.z);
        if (!arrived) {
            if (e instanceof DisplayEntity && !way.unitScale()) {
                Quaternionf localRot = EntityGizmoController.ownRotation(e);
                matrices.multiply(localRot);
                if (way.localShift() != 0f) {
                    float ox = way.anchorAxis() == 0 ? way.localShift() : 0f;
                    float oy = way.anchorAxis() == 1 ? way.localShift() : 0f;
                    float oz = way.anchorAxis() == 2 ? way.localShift() : 0f;
                    matrices.translate(ox, oy, oz);
                }
                matrices.scale(way.sx(), way.sy(), way.sz());
                matrices.multiply(new Quaternionf(localRot).conjugate());
            } else {
                matrices.multiply(way.turn());
                matrices.scale(way.sx(), way.sy(), way.sz());
            }
        }
        matrices.translate(-x, -y, -z);
    }

    public static void after(MatrixStack matrices) {
        if (pushed) matrices.pop();
        pushed = false;
    }

    private static boolean arrived(EntityValues was, EntityValues now) {
        return !was.turn().equals(now.turn(), 1e-3f) || was.size() != null && now.size() != null && !was.size().equals(now.size(), 1e-4f);
    }
}
