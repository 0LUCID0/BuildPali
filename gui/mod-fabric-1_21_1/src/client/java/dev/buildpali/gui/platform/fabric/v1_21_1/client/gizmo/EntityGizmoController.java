package dev.buildpali.gui.platform.fabric.v1_21_1.client.gizmo;

import dev.buildpali.gui.integration.GuiEditorPackets;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.input.InteractionReach;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.input.ViewportRaycastManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliEditorScreen;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.EditorScreenId;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.EditorUiSurface;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.ClientPermissionStore;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.GuiText;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.entity.Entity;
import net.minecraft.entity.MarkerEntity;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.entity.decoration.DisplayEntity;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;

import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Viewport click-to-select & gizmo drag controller for Display, ArmorStand, and Marker entities (§9.12).
 *
 * <p>Parts:
 * <ul>
 *   <li>selection state for entities and armor stand joints</li>
 *   <li>rotation frames and local/world gizmo layout calculation</li>
 *   <li>raycast hover detection for handles, joints, and entities</li>
 *   <li>click, drag, release, cancel, and wheel interaction handlers</li>
 * </ul>
 */
public final class EntityGizmoController {

    /** The picked ones in the order they were picked; the last is the one whose values are shown. */
    private static final LinkedHashSet<UUID> picked = new LinkedHashSet<>();
    private static Entity hoveredEntity = null;
    private static GizmoLayout.Hit hoveredHit = null;
    private static GizmoLayout.Hit grabbedHit = null;
    private static int selectedJoint = -1;
    private static int hoveredJoint = -1;
    private static net.minecraft.util.math.EulerAngle grabJointStart = null;

    private static Vec3d grabLineOrigin = null;
    private static Vec3d grabLineDir = null;
    private static BlockPos placedAt;
    private static long placedMs;

    private static double grabT0 = Double.NaN;
    private static double ringStartAngle = Double.NaN;

    private static double previewDx = 0.0;
    private static double previewDy = 0.0;
    private static double previewDz = 0.0;
    private static double previewRotDeg = 0.0;
    private static double previewScaleMul = 1.0;

    private EntityGizmoController() {}

    public static boolean isManageable(Entity e) {
        return e instanceof DisplayEntity || e instanceof ArmorStandEntity || e instanceof MarkerEntity;
    }

    public static boolean hasSelection() {
        return getSelectedEntity() != null;
    }

    public static boolean isGrabbing() {
        return grabbedHit != null && !picked.isEmpty();
    }

    public static Entity getHoveredEntity() {
        return hoveredEntity;
    }

    public static GizmoLayout.Hit getHoveredHit() {
        return hoveredHit;
    }

    public static GizmoLayout.Hit getGrabbedHit() {
        return grabbedHit;
    }

    public static int getSelectedJoint() {
        return selectedJoint;
    }

    public static void setSelectedJoint(int joint) {
        selectedJoint = joint >= 0 && joint < ArmorStandJoints.COUNT ? joint : -1;
        resetDrag();
    }

    public static int getHoveredJoint() {
        return hoveredJoint;
    }


    /** The one picked last. */
    public static Entity getSelectedEntity() {
        List<Entity> all = getSelected();
        return all.isEmpty() ? null : all.get(all.size() - 1);
    }

    /** Every picked entity still in the world, in the order they were picked. */
    public static List<Entity> getSelected() {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (picked.isEmpty() || mc == null || mc.world == null) return List.of();
        Map<UUID, Entity> found = new HashMap<>();
        for (Entity e : mc.world.getEntities()) {
            if (picked.contains(e.getUuid())) found.put(e.getUuid(), e);
        }
        if (found.isEmpty()) {
            clear();
            return List.of();
        }
        picked.retainAll(found.keySet());
        return picked.stream().map(found::get).toList();
    }

    public static boolean isSelected(Entity e) {
        return e != null && picked.contains(e.getUuid());
    }

    /** Real world-space rotation of a single {@code BlockDisplayEntity} (yaw, pitch, and {@code left_rotation}). */
    static org.joml.Quaternionf blockDisplayRotation(Entity e) {
        if (!(e instanceof DisplayEntity.BlockDisplayEntity bd)) return null;
        var tr = DisplayEntity.getTransformation(bd.getDataTracker());
        return new org.joml.Quaternionf()
            .rotationYXZ((float) Math.toRadians(-bd.getYaw()), (float) Math.toRadians(bd.getPitch()), 0f)
            .mul(tr.getLeftRotation());
    }

    /** Real world-space transformed corners of a {@code BlockDisplayEntity} (follows rotation & per-axis scale). */
    static Vec3d[] blockDisplayCorners(Entity e) {
        if (!(e instanceof DisplayEntity.BlockDisplayEntity bd)) return null;
        var tr = DisplayEntity.getTransformation(bd.getDataTracker());
        var t = tr.getTranslation();
        var l = tr.getLeftRotation();
        var s = tr.getScale();
        var r = tr.getRightRotation();
        Vec3d[] out = new Vec3d[8];
        org.joml.Vector3f v = new org.joml.Vector3f();
        org.joml.Quaternionf facing = new org.joml.Quaternionf()
            .rotationYXZ((float) Math.toRadians(-bd.getYaw()), (float) Math.toRadians(bd.getPitch()), 0f);
        int i = 0;
        for (int cx = 0; cx <= 1; cx++) {
            for (int cy = 0; cy <= 1; cy++) {
                for (int cz = 0; cz <= 1; cz++) {
                    v.set(cx, cy, cz);
                    r.transform(v);
                    v.mul(s);
                    l.transform(v);
                    v.add(t);
                    facing.transform(v);
                    out[i++] = new Vec3d(bd.getX() + v.x, bd.getY() + v.y, bd.getZ() + v.z);
                }
            }
        }
        return out;
    }

    public static Box entityBox(Entity e) {
        if (e instanceof MarkerEntity) {
            return new Box(e.getX() - 0.35, e.getY() - 0.35, e.getZ() - 0.35,
                e.getX() + 0.35, e.getY() + 0.35, e.getZ() + 0.35);
        }
        Vec3d[] corners = blockDisplayCorners(e);
        if (corners != null) {
            double minX = Double.POSITIVE_INFINITY, minY = Double.POSITIVE_INFINITY, minZ = Double.POSITIVE_INFINITY;
            double maxX = Double.NEGATIVE_INFINITY, maxY = Double.NEGATIVE_INFINITY, maxZ = Double.NEGATIVE_INFINITY;
            for (Vec3d c : corners) {
                if (c.x < minX) minX = c.x;
                if (c.y < minY) minY = c.y;
                if (c.z < minZ) minZ = c.z;
                if (c.x > maxX) maxX = c.x;
                if (c.y > maxY) maxY = c.y;
                if (c.z > maxZ) maxZ = c.z;
            }
            return new Box(minX, minY, minZ, maxX, maxY, maxZ).expand(0.04);
        }
        Box b = e.getBoundingBox();
        double minW = Math.max(b.getLengthX(), Math.max(b.getLengthY(), b.getLengthZ()));
        if (minW < 0.7) {
            double cx = (b.minX + b.maxX) * 0.5;
            double cy = (b.minY + b.maxY) * 0.5;
            double cz = (b.minZ + b.maxZ) * 0.5;
            double halfX = Math.max(0.35, b.getLengthX() * 0.5);
            double halfY = Math.max(0.35, b.getLengthY() * 0.5);
            double halfZ = Math.max(0.35, b.getLengthZ() * 0.5);
            return new Box(cx - halfX, cy - halfY, cz - halfZ, cx + halfX, cy + halfY, cz + halfZ);
        }
        return b.expand(0.08);
    }

    /** The entity's box where it is drawn; while it is turned or resized the box stays, as the gizmo it is dragged by. */
    static Box shownBox(Entity e) {
        boolean still = grabbedHit != null && !"axis".equals(grabbedHit.kind());
        return still ? entityBox(e) : entityBox(e).offset(EntityGizmoPreview.offset(e));
    }

    /** Active rotation frame for move arrows and rotation rings: entity local rotation in Local mode, null in World mode. */
    static org.joml.Quaternionf activeGizmoRotation(List<Entity> all) {
        if (EditorState.get().gizmoWorldSpace || all.size() != 1) return null;
        return blockDisplayRotation(all.get(0));
    }

    /** The gizmo box matching the entity's own local extents (for wireframe and face scale plates). */
    static GizmoLayout localLayout(List<Entity> all, Vec3d cam) {
        if (all.size() == 1 && all.get(0) instanceof DisplayEntity.BlockDisplayEntity bd) {
            Vec3d[] obb = blockDisplayCorners(bd);
            if (obb != null) {
                double cx = 0, cy = 0, cz = 0;
                for (Vec3d c : obb) { cx += c.x; cy += c.y; cz += c.z; }
                cx /= 8.0; cy /= 8.0; cz /= 8.0;
                var s = DisplayEntity.getTransformation(bd.getDataTracker()).getScale();
                double hx = Math.max(0.25, Math.abs(s.x) * 0.5);
                double hy = Math.max(0.25, Math.abs(s.y) * 0.5);
                double hz = Math.max(0.25, Math.abs(s.z) * 0.5);
                boolean still = grabbedHit != null && !"axis".equals(grabbedHit.kind());
                Vec3d off = still ? Vec3d.ZERO : EntityGizmoPreview.offset(bd);
                return GizmoLayout.ofBox(
                    cx + off.x - hx, cy + off.y - hy, cz + off.z - hz,
                    cx + off.x + hx, cy + off.y + hy, cz + off.z + hz, cam);
            }
        }
        Box b = shownBox(all.get(0));
        for (Entity e : all) b = b.union(shownBox(e));
        return GizmoLayout.ofBox(b.minX, b.minY, b.minZ, b.maxX, b.maxY, b.maxZ, cam);
    }

    /** The gizmo about everything picked (local extents in Local mode; world AABB in World mode or multi-selection). */
    public static GizmoLayout currentLayout(List<Entity> all, Vec3d cam) {
        if (!EditorState.get().gizmoWorldSpace && all.size() == 1) {
            return localLayout(all, cam);
        }
        Box b = shownBox(all.get(0));
        for (Entity e : all) b = b.union(shownBox(e));
        return GizmoLayout.ofBox(b.minX, b.minY, b.minZ, b.maxX, b.maxY, b.maxZ, cam);
    }

    public static void select(Entity e) {
        if (e == null || !isManageable(e)) return;
        if (!picked.contains(e.getUuid()) || picked.size() != 1) {
            selectedJoint = -1;
            hoveredJoint = -1;
        }
        picked.clear();
        picked.add(e.getUuid());
    }

    /** Adds {@code e} to the picked ones, or takes it out again. */
    public static void toggle(Entity e) {
        if (e == null || !isManageable(e) || picked.remove(e.getUuid())) return;
        if (picked.size() < GuiEditorPackets.MAX_ENTITIES) picked.add(e.getUuid());
        else EditorState.get().showToast(GuiText.tr("gui.entity.gizmo.too_many", GuiEditorPackets.MAX_ENTITIES).getString(), true);
    }

    public static void deselect() {
        clear();
    }

    public static void clear() {
        picked.clear();
        EntityGizmoPreview.clear();
        hoveredEntity = null;
        hoveredHit = null;
        selectedJoint = -1;
        hoveredJoint = -1;
        resetDrag();
    }

    private static void resetDrag() {
        grabbedHit = null;
        grabLineOrigin = null;
        grabLineDir = null;
        grabJointStart = null;
        grabT0 = Double.NaN;
        ringStartAngle = Double.NaN;
        previewDx = 0.0;
        previewDy = 0.0;
        previewDz = 0.0;
        previewRotDeg = 0.0;
        previewScaleMul = 1.0;
    }

    /** Transforms a world ray into the gizmo's rotated local frame around {@code lay.center}. */
    private static Vec3d[] localRay(Vec3d[] ray, GizmoLayout lay, org.joml.Quaternionf localRot) {
        if (localRot == null) return ray;
        org.joml.Quaternionf inv = new org.joml.Quaternionf(localRot).conjugate();
        Vec3d center = new Vec3d(lay.center[0], lay.center[1], lay.center[2]);
        org.joml.Vector3f rel = inv.transform(new org.joml.Vector3f(
            (float) (ray[0].x - center.x), (float) (ray[0].y - center.y), (float) (ray[0].z - center.z)));
        org.joml.Vector3f d = inv.transform(new org.joml.Vector3f((float) ray[1].x, (float) ray[1].y, (float) ray[1].z));
        return new Vec3d[]{center.add(rel.x, rel.y, rel.z), new Vec3d(d.x, d.y, d.z)};
    }

    public static void tick() {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc != null && mc.world != null) EntityGizmoPreview.tick(mc.world);
        if (isGrabbing()) return;
        hoveredEntity = null;
        hoveredHit = null;
        hoveredJoint = -1;
        if (mc == null || mc.world == null || !(mc.currentScreen instanceof EditorUiSurface)) return;
        pickPlaced();
        Vec3d[] ray = SelectionGrabRayHelper.currentRay();
        if (ray == null) return;
        double reach = ViewportRaycastManager.isCursorInViewport()
            ? InteractionReach.reach() : GizmoLayout.REACH_OUTSIDE;

        List<Entity> selected = getSelected();
        if (!selected.isEmpty()) {
            if (selected.size() == 1 && selected.get(0) instanceof ArmorStandEntity stand) {
                hoveredJoint = ArmorStandJoints.hitJoint(stand, ray[0], ray[1], reach);
                if (selectedJoint >= 0) {
                    GizmoLayout jLay = ArmorStandJoints.jointLayout(stand, selectedJoint, ray[0]);
                    org.joml.Quaternionf jRot = ArmorStandJoints.facing(stand);
                    Vec3d[] jr = localRay(ray, jLay, jRot);
                    hoveredHit = jLay.hit(jr[0], jr[1], true, false, false, reach);
                } else {
                    GizmoLayout lay = currentLayout(selected, ray[0]);
                    GizmoLayout.Hit hit = lay.hit(ray[0], ray[1], true, true, false, reach);
                    // Armor stands only visually rotate about Y; ignore X/Z body rings.
                    if (hit != null && "ring".equals(hit.kind()) && hit.axis() != 1) hit = null;
                    hoveredHit = hit;
                }
            } else {
                GizmoLayout frameLay = currentLayout(selected, ray[0]);
                org.joml.Quaternionf frameRot = activeGizmoRotation(selected);
                Vec3d[] fr = localRay(ray, frameLay, frameRot);
                GizmoLayout.Hit frameHit = frameLay.hit(fr[0], fr[1], true, true, false, reach);

                GizmoLayout.Hit faceHit = null;
                if (canResize(selected)) {
                    GizmoLayout localLay = localLayout(selected, ray[0]);
                    org.joml.Quaternionf localRot = selected.size() == 1 ? blockDisplayRotation(selected.get(0)) : null;
                    Vec3d[] lr = localRay(ray, localLay, localRot);
                    faceHit = localLay.hit(lr[0], lr[1], false, false, true, reach);
                }
                if (faceHit != null && (frameHit == null || "axis".equals(frameHit.kind()) || faceHit.t() < frameHit.t())) {
                    hoveredHit = faceHit;
                } else {
                    hoveredHit = frameHit;
                }
            }
        }
        hoveredEntity = pickEntity(ray[0], ray[1], reach);
    }

    public static boolean canResize(List<Entity> all) {
        return all.stream().anyMatch(e -> e instanceof DisplayEntity);
    }

    private static Entity pickEntity(Vec3d origin, Vec3d dir, double reach) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc == null || mc.world == null || origin == null || dir == null) return null;
        Vec3d end = origin.add(dir.multiply(reach));
        Entity best = null;
        double bestDistSq = reach * reach;
        for (Entity e : mc.world.getEntities()) {
            if (!isManageable(e)) continue;
            Box box = entityBox(e);
            if (box.contains(origin)) return e;
            Optional<Vec3d> hit = box.raycast(origin, end);
            if (hit.isPresent()) {
                double d2 = hit.get().squaredDistanceTo(origin);
                if (d2 < bestDistSq) {
                    bestDistSq = d2;
                    best = e;
                }
            }
        }
        return best;
    }

    public static boolean onLeftClick(double mouseX, double mouseY) {
        tick();
        Entity selected = getSelectedEntity();
        if (selected instanceof ArmorStandEntity stand && getSelected().size() == 1
                && hoveredJoint >= 0 && (hoveredHit == null || selectedJoint < 0)) {
            selectedJoint = hoveredJoint;
            return true;
        }
        if (selected != null && hoveredHit != null) {
            if (!ClientPermissionStore.has("buildpali.edit")) {
                ClientPermissionStore.notifyDenied("buildpali.edit");
                return true;
            }
            Vec3d[] ray = SelectionGrabRayHelper.currentRay();
            if (ray == null) return false;
            grabbedHit = hoveredHit;
            List<Entity> selectedList = getSelected();
            if (selectedList.size() == 1 && selected instanceof ArmorStandEntity stand
                    && selectedJoint >= 0 && "ring".equals(grabbedHit.kind())) {
                GizmoLayout jLay = ArmorStandJoints.jointLayout(stand, selectedJoint, ray[0]);
                org.joml.Quaternionf jRot = ArmorStandJoints.facing(stand);
                Vec3d[] jr = localRay(ray, jLay, jRot);
                ringStartAngle = jLay.ringAngle(grabbedHit.axis(), jr[0], jr[1]);
                grabJointStart = ArmorStandJoints.get(stand, selectedJoint);
                previewRotDeg = 0.0;
                return true;
            }
            boolean isFace = "face".equals(grabbedHit.kind());
            GizmoLayout lay = isFace ? localLayout(selectedList, ray[0]) : currentLayout(selectedList, ray[0]);
            org.joml.Quaternionf frameRot = isFace
                ? (selectedList.size() == 1 ? blockDisplayRotation(selected) : null)
                : activeGizmoRotation(selectedList);
            if ("ring".equals(grabbedHit.kind())) {
                Vec3d[] rr = localRay(ray, lay, frameRot);
                ringStartAngle = lay.ringAngle(grabbedHit.axis(), rr[0], rr[1]);
                previewRotDeg = 0.0;
            } else {
                SelectionGrabHandler.Axis ax = GizmoLayout.axisOf(grabbedHit.axis());
                grabLineOrigin = new Vec3d(lay.center[0], lay.center[1], lay.center[2]);
                Vec3d baseDir = SelectionGrabRayHelper.axisUnit(ax);
                if (frameRot != null) {
                    org.joml.Vector3f d = frameRot.transform(new org.joml.Vector3f((float) baseDir.x, (float) baseDir.y, (float) baseDir.z));
                    grabLineDir = new Vec3d(d.x, d.y, d.z);
                } else {
                    grabLineDir = baseDir;
                }
                grabT0 = SelectionGrabRayHelper.closestParamOnLine(grabLineOrigin, grabLineDir, ray[0], ray[1]);
                previewDx = previewDy = previewDz = 0.0;
                previewScaleMul = 1.0;
            }
            return true;
        }
        String tool = EditorState.get().activeTool;
        boolean noTool = tool == null || tool.isBlank();
        boolean adding = Screen.hasShiftDown();
        boolean placing = EditorState.get().entityWorkspace && EditorState.get().entityPlacing;
        if (noTool && hoveredEntity != null && adding) {
            add(hoveredEntity);
            return true;
        }
        if (noTool && hoveredEntity != null && !placing) {
            show(hoveredEntity, false);
            EditorState.get().showToast(
                GuiText.tr("gui.entity.gizmo.selected", hoveredEntity.getName().getString()).getString(), false);
            return true;
        }
        if (noTool && selected != null && !adding && !placing && !SelectionGrabHandler.onHandle()) {
            deselect();
        }
        if (!noTool) return false;
        if (!EditorState.get().entityWorkspace) {
            var hit = ViewportRaycastManager.getCurrentHit();
            if (hit != null && hit.getType() == HitResult.Type.BLOCK
                && MinecraftClient.getInstance().currentScreen instanceof BuildPaliEditorScreen editor) editor.pickBlock(hit.getBlockPos());
            return false;
        }
        placeAtPointer();
        return true;   // in the entity workspace a click is about entities only
    }

    private static void placeAtPointer() {
        EditorState st = EditorState.get();
        var hit = ViewportRaycastManager.getCurrentHit();
        if (!st.entityPlacing || hit == null || hit.getType() != HitResult.Type.BLOCK) return;
        if (!ClientPermissionStore.has("buildpali.edit")) {
            ClientPermissionStore.notifyDenied("buildpali.edit");
            return;
        }
        if (!(MinecraftClient.getInstance().currentScreen instanceof BuildPaliEditorScreen editor)) return;
        placedAt = hit.getBlockPos().offset(hit.getSide());
        placedMs = System.currentTimeMillis();
        editor.entityPanels().place(st, placedAt);
    }

    /** The entity just placed is picked when the server has sent it. */
    private static void pickPlaced() {
        if (placedAt == null) return;
        if (System.currentTimeMillis() - placedMs > 3000) {
            placedAt = null;
            return;
        }
        for (Entity e : MinecraftClient.getInstance().world.getEntities()) {
            if (isManageable(e) && e.age < 60 && e.getBlockPos().equals(placedAt) && !isSelected(e)) {
                placedAt = null;
                show(e, false);
                return;
            }
        }
    }

    /** Adds {@code e} to the picked ones (or takes it out) and turns the right dock to them. */
    public static void add(Entity e) {
        toggle(e);
        Entity last = getSelectedEntity();
        if (last != null) reveal(last, false);
    }

    /** Picks {@code e} and turns the right dock to its values; {@code open}: also when that dock is closed. */
    public static void show(Entity e, boolean open) {
        select(e);
        reveal(e, open);
    }

    private static void reveal(Entity e, boolean open) {
        if (!(MinecraftClient.getInstance().currentScreen instanceof BuildPaliEditorScreen editor)) return;
        if (open || EditorState.get().entityWorkspace) editor.openEntityEditorFor(e);
        else editor.followPick(EditorScreenId.ENTITY_MANAGER);
    }

    /** Picks an entity from the list; {@code adding}: beside those already picked. */
    public static void pick(UUID id, boolean adding) {
        for (Entity e : MinecraftClient.getInstance().world.getEntities()) {
            if (e.getUuid().equals(id)) {
                if (adding) add(e);
                else show(e, false);
                return;
            }
        }
    }

    public static boolean onMouseDrag() {
        if (!isGrabbing() || grabbedHit == null) return false;
        Vec3d[] ray = SelectionGrabRayHelper.currentRay();
        List<Entity> selected = getSelected();
        if (ray == null || selected.isEmpty()) return false;
        EditorState st = EditorState.get();

        EntityGizmoMath.Marks marks = Screen.hasControlDown() ? EntityGizmoMath.Marks.EXACT
            : st.gizmoRests ? EntityGizmoMath.Marks.REST : EntityGizmoMath.Marks.NONE;

        if ("ring".equals(grabbedHit.kind())) {
            if (selected.size() == 1 && selected.get(0) instanceof ArmorStandEntity stand
                    && selectedJoint >= 0 && grabJointStart != null) {
                GizmoLayout jLay = ArmorStandJoints.jointLayout(stand, selectedJoint, ray[0]);
                org.joml.Quaternionf jRot = ArmorStandJoints.facing(stand);
                Vec3d[] jr = localRay(ray, jLay, jRot);
                double cur = jLay.ringAngle(grabbedHit.axis(), jr[0], jr[1]);
                if (!Double.isNaN(cur) && !Double.isNaN(ringStartAngle)) {
                    previewRotDeg = EntityGizmoMath.takeAngle(cur - ringStartAngle, st.gizmoTurnStep, marks);
                    ArmorStandJoints.set(stand, selectedJoint,
                        ArmorStandJoints.rotated(grabJointStart, grabbedHit.axis(), previewRotDeg));
                }
                return true;
            }
            GizmoLayout lay = currentLayout(selected, ray[0]);
            org.joml.Quaternionf frameRot = activeGizmoRotation(selected);
            Vec3d[] rr = localRay(ray, lay, frameRot);
            double cur = lay.ringAngle(grabbedHit.axis(), rr[0], rr[1]);
            if (!Double.isNaN(cur) && !Double.isNaN(ringStartAngle)) {
                previewRotDeg = EntityGizmoMath.takeAngle(cur - ringStartAngle, st.gizmoTurnStep, marks);
                preview(selected, false);
            }
            return true;
        }
        if (grabLineOrigin == null || grabLineDir == null) return false;
        double t = SelectionGrabRayHelper.closestParamOnLine(grabLineOrigin, grabLineDir, ray[0], ray[1]);
        if (Double.isNaN(t)) return true;
        if (Double.isNaN(grabT0)) {
            grabT0 = t;
            return true;
        }
        double delta = t - grabT0;
        if ("axis".equals(grabbedHit.kind())) {
            double snapped = EntityGizmoMath.take(delta, st.gizmoMoveStep, 1, marks);
            previewDx = grabLineDir.x * snapped;
            previewDy = grabLineDir.y * snapped;
            previewDz = grabLineDir.z * snapped;
        } else if ("face".equals(grabbedHit.kind())) {
            double signed = delta * (grabbedHit.sign() == 0 ? 1 : grabbedHit.sign());
            if (selected.size() == 1 && !Screen.hasShiftDown()
                    && selected.get(0) instanceof DisplayEntity.BlockDisplayEntity bd) {
                var sc = DisplayEntity.getTransformation(bd.getDataTracker()).getScale();
                double cur = grabbedHit.axis() == 0 ? sc.x : (grabbedHit.axis() == 1 ? sc.y : sc.z);
                if (cur > 1e-4) {
                    // One-way face drag keeps the opposite face fixed, so dragging by `signed` changes size by `signed`.
                    double target = EntityGizmoMath.takeScale(cur + signed, st.gizmoSizeStep, marks);
                    previewScaleMul = target / cur;
                } else {
                    previewScaleMul = EntityGizmoMath.takeScale(1.0 + signed * 0.5, st.gizmoSizeStep, marks);
                }
            } else {
                previewScaleMul = EntityGizmoMath.takeScale(1.0 + signed * 0.5, st.gizmoSizeStep, marks);
            }
        }
        preview(selected, false);
        return true;
    }

    public static boolean onMouseRelease() {
        if (!isGrabbing()) return false;
        Entity selected = getSelectedEntity();
        GizmoLayout.Hit hit = grabbedHit;
        if (selected != null && hit != null) {
            if (getSelected().size() == 1 && selected instanceof ArmorStandEntity stand
                    && selectedJoint >= 0 && grabJointStart != null && "ring".equals(hit.kind())) {
                if (Math.abs(previewRotDeg) > 1e-4) {
                    var updated = ArmorStandJoints.rotated(grabJointStart, hit.axis(), previewRotDeg);
                    ArmorStandJoints.set(stand, selectedJoint, updated);
                    GuiEditorPackets.entityPose(stand.getUuid(), ArmorStandJoints.poseSnbt(stand, selectedJoint, updated));
                }
                resetDrag();
                return true;
            }
            if ("axis".equals(hit.kind())
                    && (Math.abs(previewDx) > 1e-5 || Math.abs(previewDy) > 1e-5 || Math.abs(previewDz) > 1e-5)) {
                send(EntityGizmoMath.formatMoveDeltaSpec(previewDx, previewDy, previewDz));
            } else if ("ring".equals(hit.kind()) && Math.abs(previewRotDeg) > 1e-4) {
                org.joml.Quaternionf frameRot = activeGizmoRotation(getSelected());
                if (frameRot != null) {
                    org.joml.Quaternionf target = new org.joml.Quaternionf(frameRot)
                        .mul(EntityGizmoMath.worldTurn(hit.axis(), previewRotDeg));
                    sendAbout(EntityGizmoMath.formatAbsTurnSpec(target));
                } else {
                    sendAbout(EntityGizmoMath.formatRotateDeltaSpec(hit.axis(), previewRotDeg));
                }
            } else if ("face".equals(hit.kind()) && Math.abs(previewScaleMul - 1.0) > 1e-4) {
                boolean uniform = Screen.hasShiftDown() || getSelected().size() > 1;
                int anchorSign = uniform ? 0 : hit.sign();
                sendAbout(uniform
                    ? EntityGizmoMath.formatUniformScaleSpec(previewScaleMul)
                    : EntityGizmoMath.formatAxisScaleSpec(hit.axis(), previewScaleMul, anchorSign));
            }
        }
        List<Entity> all = getSelected();
        if (!all.isEmpty()) preview(all, true);
        resetDrag();
        return true;
    }

    private static void preview(List<Entity> all, boolean sent) {
        int scaleAxis = "face".equals(grabbedHit.kind()) && !Screen.hasShiftDown() && all.size() == 1
            ? grabbedHit.axis() : -1;
        int anchorSign = scaleAxis >= 0 ? grabbedHit.sign() : 0;
        EntityGizmoPreview.show(all, new Vec3d(previewDx, previewDy, previewDz), "ring".equals(grabbedHit.kind()) ? grabbedHit.axis() : 1,
            previewRotDeg, previewScaleMul, scaleAxis, anchorSign, pivot(all), sent);
    }

    /** What a turn or a size change also moves the entities about: the gizmo's centre; null for one, which stays in its place. */
    private static Vec3d pivot(List<Entity> all) {
        if (all.size() < 2) return null;
        double[] c = currentLayout(all, Vec3d.ZERO).center;
        return new Vec3d(c[0], c[1], c[2]);
    }

    private static List<UUID> ids() {
        return getSelected().stream().map(Entity::getUuid).toList();
    }

    private static void send(String spec) {
        GuiEditorPackets.entitiesTransform(ids(), spec);
    }

    private static void sendAbout(String spec) {
        Vec3d pivot = pivot(getSelected());
        send(pivot == null ? spec : spec + EntityGizmoMath.formatPivot(pivot));
    }

    public static void cancelGrab() {
        Entity selected = getSelectedEntity();
        if (selected instanceof ArmorStandEntity stand && selectedJoint >= 0 && grabJointStart != null) {
            ArmorStandJoints.set(stand, selectedJoint, grabJointStart);
        }
        EntityGizmoPreview.clear();
        resetDrag();
    }

    public static boolean onRightClick(double mouseX, double mouseY, EditorUiSurface surface) {
        if (isGrabbing()) {
            cancelGrab();
            return true;
        }
        if (selectedJoint >= 0) {
            selectedJoint = -1;
            return true;
        }
        tick();
        Entity target = hoveredEntity != null ? hoveredEntity : (hoveredHit != null ? getSelectedEntity() : null);
        if (target == null) return false;
        if (isSelected(target)) reveal(target, true);
        else show(target, true);
        return surface instanceof BuildPaliEditorScreen;
    }

    public static boolean onScroll(double vertical) {
        Entity selected = getSelectedEntity();
        if (selected == null || vertical == 0.0) return false;
        tick();
        GizmoLayout.Hit hit = isGrabbing() ? grabbedHit : hoveredHit;
        if (hit == null || !"axis".equals(hit.kind())) return false;
        if (!ClientPermissionStore.has("buildpali.edit")) {
            ClientPermissionStore.notifyDenied("buildpali.edit");
            return true;
        }
        double step = EntityGizmoMath.wheelStep(EditorState.get().gizmoMoveStep, Screen.hasControlDown(), Screen.hasShiftDown());
        double delta = (vertical > 0 ? 1.0 : -1.0) * step * (hit.sign() == 0 ? 1 : hit.sign());
        double dx = hit.axis() == 0 ? delta : 0.0;
        double dy = hit.axis() == 1 ? delta : 0.0;
        double dz = hit.axis() == 2 ? delta : 0.0;
        org.joml.Quaternionf frameRot = activeGizmoRotation(getSelected());
        if (frameRot != null) {
            org.joml.Vector3f d = frameRot.transform(new org.joml.Vector3f((float) dx, (float) dy, (float) dz));
            dx = d.x;
            dy = d.y;
            dz = d.z;
        }
        send(EntityGizmoMath.formatMoveDeltaSpec(dx, dy, dz));
        return true;
    }

    public static void rotateSelected(double degrees) {
        Entity selected = getSelectedEntity();
        if (selected == null) return;
        if (!ClientPermissionStore.has("buildpali.edit")) {
            ClientPermissionStore.notifyDenied("buildpali.edit");
            return;
        }
        sendAbout(EntityGizmoMath.formatRotateDeltaSpec(1, degrees));
        List<Entity> all = getSelected();
        EntityGizmoPreview.show(all, Vec3d.ZERO, 1, degrees, 1.0, -1, pivot(all), true);
    }

    public static void duplicateSelected() {
        GuiEditorPackets.entitiesDuplicate(ids());
    }

    public static void deleteSelected() {
        Entity selected = getSelectedEntity();
        if (selected == null) return;
        if (!ClientPermissionStore.has("buildpali.edit")) {
            ClientPermissionStore.notifyDenied("buildpali.edit");
            return;
        }
        GuiEditorPackets.entitiesDelete(ids());
        EditorState.get().showToast(GuiText.tr("gui.entity.gizmo.deleted").getString(), false);
        clear();
    }
}
