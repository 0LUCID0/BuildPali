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

import java.util.Optional;
import java.util.UUID;

/**
 * Viewport click-to-select & gizmo drag controller for Display, ArmorStand, and Marker entities (§9.12).
 */
public final class EntityGizmoController {

    private static UUID selectedEntityId = null;
    private static Entity hoveredEntity = null;
    private static GizmoLayout.Hit hoveredHit = null;
    private static GizmoLayout.Hit grabbedHit = null;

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
        return grabbedHit != null && selectedEntityId != null;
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

    public static double getPreviewDx() { return previewDx; }
    public static double getPreviewDy() { return previewDy; }
    public static double getPreviewDz() { return previewDz; }
    public static double getPreviewRotDeg() { return previewRotDeg; }

    public static Entity getSelectedEntity() {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (selectedEntityId == null || mc == null || mc.world == null) return null;
        for (Entity e : mc.world.getEntities()) {
            if (selectedEntityId.equals(e.getUuid())) {
                return e;
            }
        }
        clear();
        return null;
    }

    public static Box entityBox(Entity e) {
        if (e instanceof MarkerEntity) {
            return new Box(e.getX() - 0.35, e.getY() - 0.35, e.getZ() - 0.35,
                e.getX() + 0.35, e.getY() + 0.35, e.getZ() + 0.35);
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

    public static GizmoLayout currentLayout(Entity e, Vec3d cam) {
        Box b = entityBox(e);
        return GizmoLayout.ofBox(
            b.minX + previewDx, b.minY + previewDy, b.minZ + previewDz,
            b.maxX + previewDx, b.maxY + previewDy, b.maxZ + previewDz,
            cam);
    }

    public static void select(Entity e) {
        if (e == null || !isManageable(e)) return;
        selectedEntityId = e.getUuid();
    }

    public static void deselect() {
        clear();
    }

    public static void clear() {
        selectedEntityId = null;
        hoveredEntity = null;
        hoveredHit = null;
        resetDrag();
    }

    private static void resetDrag() {
        grabbedHit = null;
        grabLineOrigin = null;
        grabLineDir = null;
        grabT0 = Double.NaN;
        ringStartAngle = Double.NaN;
        previewDx = 0.0;
        previewDy = 0.0;
        previewDz = 0.0;
        previewRotDeg = 0.0;
        previewScaleMul = 1.0;
    }

    public static void tick() {
        if (isGrabbing()) return;
        MinecraftClient mc = MinecraftClient.getInstance();
        hoveredEntity = null;
        hoveredHit = null;
        if (mc == null || mc.world == null || !(mc.currentScreen instanceof EditorUiSurface)) return;
        pickPlaced();
        Vec3d[] ray = SelectionGrabRayHelper.currentRay();
        if (ray == null) return;
        double reach = ViewportRaycastManager.isCursorInViewport()
            ? InteractionReach.reach() : GizmoLayout.REACH_OUTSIDE;

        Entity selected = getSelectedEntity();
        if (selected != null) {
            GizmoLayout lay = currentLayout(selected, ray[0]);
            GizmoLayout.Hit hit = lay.hit(ray[0], ray[1], true, true, reach);
            if (hit != null && (!"face".equals(hit.kind()) || selected instanceof DisplayEntity)) {
                hoveredHit = hit;
            }
        }
        hoveredEntity = pickEntity(ray[0], ray[1], reach);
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
        if (selected != null && hoveredHit != null) {
            if (!ClientPermissionStore.has("buildpali.edit")) {
                ClientPermissionStore.notifyDenied("buildpali.edit");
                return true;
            }
            Vec3d[] ray = SelectionGrabRayHelper.currentRay();
            if (ray == null) return false;
            grabbedHit = hoveredHit;
            GizmoLayout lay = currentLayout(selected, ray[0]);
            if ("ring".equals(grabbedHit.kind())) {
                ringStartAngle = lay.ringAngle(grabbedHit.axis(), ray[0], ray[1]);
                previewRotDeg = 0.0;
            } else {
                SelectionGrabHandler.Axis ax = GizmoLayout.axisOf(grabbedHit.axis());
                grabLineOrigin = new Vec3d(lay.center[0], lay.center[1], lay.center[2]);
                grabLineDir = SelectionGrabRayHelper.axisUnit(ax);
                grabT0 = SelectionGrabRayHelper.closestParamOnLine(grabLineOrigin, grabLineDir, ray[0], ray[1]);
                previewDx = previewDy = previewDz = 0.0;
                previewScaleMul = 1.0;
            }
            return true;
        }
        String tool = EditorState.get().activeTool;
        boolean noTool = tool == null || tool.isBlank();
        if (noTool && hoveredEntity != null) {
            show(hoveredEntity, false);
            EditorState.get().showToast(
                GuiText.tr("gui.entity.gizmo.selected", hoveredEntity.getName().getString()).getString(), false);
            return true;
        }
        if (noTool && selected != null && !SelectionGrabHandler.onHandle()) {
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
            if (isManageable(e) && e.age < 60 && e.getBlockPos().equals(placedAt) && !e.getUuid().equals(selectedEntityId)) {
                placedAt = null;
                show(e, false);
                return;
            }
        }
    }

    /** Picks {@code e} and turns the right dock to its values; {@code open}: also when that dock is closed. */
    public static void show(Entity e, boolean open) {
        select(e);
        if (!(MinecraftClient.getInstance().currentScreen instanceof BuildPaliEditorScreen editor)) return;
        if (open || EditorState.get().entityWorkspace) editor.openEntityEditorFor(e);
        else editor.followPick(EditorScreenId.ENTITY_MANAGER);
    }

    /** Picks an entity from the list. */
    public static void pick(UUID id) {
        for (Entity e : MinecraftClient.getInstance().world.getEntities()) {
            if (e.getUuid().equals(id)) {
                show(e, false);
                return;
            }
        }
    }

    public static boolean onMouseDrag() {
        if (!isGrabbing() || grabbedHit == null) return false;
        Vec3d[] ray = SelectionGrabRayHelper.currentRay();
        Entity selected = getSelectedEntity();
        if (ray == null || selected == null) return false;

        boolean ctrl = Screen.hasControlDown();
        boolean shift = Screen.hasShiftDown();

        if ("ring".equals(grabbedHit.kind())) {
            GizmoLayout lay = currentLayout(selected, ray[0]);
            double cur = lay.ringAngle(grabbedHit.axis(), ray[0], ray[1]);
            if (!Double.isNaN(cur) && !Double.isNaN(ringStartAngle)) {
                previewRotDeg = EntityGizmoMath.snapAngle(cur - ringStartAngle, shift);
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
            double snapped = EntityGizmoMath.snapValue(delta, EntityGizmoMath.snapMoveStep(ctrl, shift));
            previewDx = grabbedHit.axis() == 0 ? snapped : 0.0;
            previewDy = grabbedHit.axis() == 1 ? snapped : 0.0;
            previewDz = grabbedHit.axis() == 2 ? snapped : 0.0;
        } else if ("face".equals(grabbedHit.kind())) {
            double signed = delta * (grabbedHit.sign() == 0 ? 1 : grabbedHit.sign());
            previewScaleMul = EntityGizmoMath.snapScale(1.0 + signed * 0.5, shift);
        }
        return true;
    }

    public static boolean onMouseRelease() {
        if (!isGrabbing()) return false;
        Entity selected = getSelectedEntity();
        GizmoLayout.Hit hit = grabbedHit;
        if (selected != null && hit != null) {
            if ("axis".equals(hit.kind())
                    && (Math.abs(previewDx) > 1e-5 || Math.abs(previewDy) > 1e-5 || Math.abs(previewDz) > 1e-5)) {
                GuiEditorPackets.entityTransform(selected.getUuid(),
                    EntityGizmoMath.formatMoveDeltaSpec(previewDx, previewDy, previewDz));
            } else if ("ring".equals(hit.kind()) && Math.abs(previewRotDeg) > 1e-4) {
                GuiEditorPackets.entityTransform(selected.getUuid(),
                    EntityGizmoMath.formatRotateDeltaSpec(hit.axis(), previewRotDeg));
            } else if ("face".equals(hit.kind()) && Math.abs(previewScaleMul - 1.0) > 1e-4) {
                GuiEditorPackets.entityTransform(selected.getUuid(),
                    EntityGizmoMath.formatUniformScaleSpec(previewScaleMul));
            }
        }
        resetDrag();
        return true;
    }

    public static void cancelGrab() {
        resetDrag();
    }

    public static boolean onRightClick(double mouseX, double mouseY, EditorUiSurface surface) {
        if (isGrabbing()) {
            cancelGrab();
            return true;
        }
        tick();
        Entity target = hoveredEntity != null ? hoveredEntity : (hoveredHit != null ? getSelectedEntity() : null);
        if (target == null) return false;
        show(target, true);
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
        double step = EntityGizmoMath.snapWheelStep(Screen.hasControlDown(), Screen.hasShiftDown());
        double delta = (vertical > 0 ? 1.0 : -1.0) * step * (hit.sign() == 0 ? 1 : hit.sign());
        double dx = hit.axis() == 0 ? delta : 0.0;
        double dy = hit.axis() == 1 ? delta : 0.0;
        double dz = hit.axis() == 2 ? delta : 0.0;
        GuiEditorPackets.entityTransform(selected.getUuid(),
            EntityGizmoMath.formatMoveDeltaSpec(dx, dy, dz));
        return true;
    }

    public static void rotateSelected(double degrees) {
        Entity selected = getSelectedEntity();
        if (selected == null) return;
        if (!ClientPermissionStore.has("buildpali.edit")) {
            ClientPermissionStore.notifyDenied("buildpali.edit");
            return;
        }
        GuiEditorPackets.entityTransform(selected.getUuid(), EntityGizmoMath.formatRotateDeltaSpec(1, degrees));
    }

    public static void deleteSelected() {
        Entity selected = getSelectedEntity();
        if (selected == null) return;
        if (!ClientPermissionStore.has("buildpali.edit")) {
            ClientPermissionStore.notifyDenied("buildpali.edit");
            return;
        }
        GuiEditorPackets.entityDelete(selected.getUuid());
        EditorState.get().showToast(GuiText.tr("gui.entity.gizmo.deleted").getString(), false);
        clear();
    }
}
