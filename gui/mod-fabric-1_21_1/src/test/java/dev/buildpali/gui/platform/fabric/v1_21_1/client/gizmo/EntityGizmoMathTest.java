package dev.buildpali.gui.platform.fabric.v1_21_1.client.gizmo;

import org.junit.jupiter.api.Test;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.gizmo.EntityGizmoMath.Marks.*;
import static org.junit.jupiter.api.Assertions.*;

/**
 * Checks entity gizmo steps under modifier keys, snapping of positions and angles, and locale-independent number
 * formatting.
 */
class EntityGizmoMathTest {

    @Test
    void aDragRestsOnEachMarkWithoutJumping() {
        assertEquals(0.25, EntityGizmoMath.take(0.29, 0.25, 1, REST), 1e-9);
        assertEquals(0.25, EntityGizmoMath.take(0.21, 0.25, 1, REST), 1e-9);
        // a whole block holds where a quarter has let go
        assertEquals(1.0, EntityGizmoMath.take(1.08, 0.25, 1, REST), 1e-9);
        assertTrue(EntityGizmoMath.take(0.33, 0.25, 1, REST) > 0.25);
        assertEquals(0.375, EntityGizmoMath.take(0.375, 0.25, 1, REST), 1e-9);
        double last = EntityGizmoMath.take(-1, 0.25, 1, REST);
        for (double raw = -1; raw <= 1; raw += 0.001) {
            double now = EntityGizmoMath.take(raw, 0.25, 1, REST);
            assertTrue(now >= last - 1e-9 && now - last < 0.004, raw + ": " + last + " to " + now);
            last = now;
        }
        assertEquals(-28.7, EntityGizmoMath.takeAngle(331.3, 15, NONE), 1e-9);
        assertEquals(1.5, EntityGizmoMath.takeScale(1.4, 0.25, EXACT), 1e-9);
        assertEquals(0.05, EntityGizmoMath.takeScale(0.1, 0.25, EXACT), 1e-9);
    }

    @Test
    void severalTurnAndGrowAboutTheirMiddle() {
        var pivot = new net.minecraft.util.math.Vec3d(10, 5, 10);
        // yaw 90 takes east (+x) to south (+z)
        var at = EntityGizmoMath.about(new net.minecraft.util.math.Vec3d(12, 6, 10), pivot, EntityGizmoMath.worldTurn(1, 90), 1.5);
        assertTrue(at.distanceTo(new net.minecraft.util.math.Vec3d(10, 6.5, 13)) < 1e-4, at.toString());
    }

    @Test
    void theWheelStepGivesWayToModifiers() {
        assertEquals(0.25, EntityGizmoMath.wheelStep(0.25, false, false), 1e-9);
        assertEquals(1.0, EntityGizmoMath.wheelStep(0.25, true, false), 1e-9);
        assertEquals(0.01, EntityGizmoMath.wheelStep(0.25, false, true), 1e-9);
    }

    @Test
    void snapValueAndAngleQuantizePredictably() {
        assertEquals(0.125, EntityGizmoMath.snapValue(0.13, 0.0625), 1e-9);
        assertEquals(2.0, EntityGizmoMath.snapValue(1.7, 1.0), 1e-9);

        assertEquals(15.0, EntityGizmoMath.takeAngle(14.0, 15.0, EXACT), 1e-9);
        assertEquals(-30.0, EntityGizmoMath.takeAngle(331.0, 15.0, EXACT), 1e-9);
        assertEquals(14.0, EntityGizmoMath.takeAngle(14.2, 1.0, EXACT), 1e-9);
    }

    @Test
    void formatSpecsUseRootLocale() {
        assertEquals("pos=0.0625,-1.0000,0.2500", EntityGizmoMath.formatMoveDeltaSpec(0.0625, -1.0, 0.25));
        assertEquals("rot=0.00,90.00,0.00", EntityGizmoMath.formatRotateDeltaSpec(1, 90.0));
        assertEquals(";pivot=1.0000,-2.5000,3.0000", EntityGizmoMath.formatPivot(new net.minecraft.util.math.Vec3d(1, -2.5, 3)));
        assertEquals("scale=1.5000,1.5000,1.5000", EntityGizmoMath.formatUniformScaleSpec(1.5));
    }

    @Test
    void aDisplaysTurnReadsBackAsTyped() {
        org.joml.Quaternionf typed = new org.joml.Quaternionf()
            .rotateY((float) Math.toRadians(-40)).rotateX((float) Math.toRadians(25)).rotateZ((float) Math.toRadians(-10));
        assertTrue(new org.joml.Vector3f(25, 40, -10).distance(EntityGizmoMath.turnDegrees(0f, 0f, typed)) < 0.01f);
        // the entity's own yaw is part of the turn
        assertTrue(new org.joml.Vector3f(0, 90, 0).distance(EntityGizmoMath.turnDegrees(90f, 0f, new org.joml.Quaternionf())) < 0.01f);
    }
}
