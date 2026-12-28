package dev.buildpali.gui.platform.fabric.v1_21_1.client.gizmo;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Checks entity gizmo steps under modifier keys, snapping of positions and angles, and locale-independent number
 * formatting.
 */
class EntityGizmoMathTest {

    @Test
    void moveAndWheelStepsFollowModifiers() {
        assertEquals(0.0625, EntityGizmoMath.snapMoveStep(false, false), 1e-9);
        assertEquals(1.0, EntityGizmoMath.snapMoveStep(true, false), 1e-9);
        assertEquals(0.01, EntityGizmoMath.snapMoveStep(false, true), 1e-9);

        assertEquals(0.0625, EntityGizmoMath.snapWheelStep(false, false), 1e-9);
        assertEquals(1.0, EntityGizmoMath.snapWheelStep(true, false), 1e-9);
        assertEquals(0.25, EntityGizmoMath.snapWheelStep(false, true), 1e-9);
    }

    @Test
    void snapValueAndAngleQuantizePredictably() {
        assertEquals(0.125, EntityGizmoMath.snapValue(0.13, 0.0625), 1e-9);
        assertEquals(2.0, EntityGizmoMath.snapValue(1.7, 1.0), 1e-9);

        assertEquals(15.0, EntityGizmoMath.snapAngle(14.0, false), 1e-9);
        assertEquals(-30.0, EntityGizmoMath.snapAngle(331.0, false), 1e-9);
        assertEquals(14.0, EntityGizmoMath.snapAngle(14.2, true), 1e-9);
    }

    @Test
    void formatSpecsUseRootLocale() {
        assertEquals("pos=0.0625,-1.0000,0.2500", EntityGizmoMath.formatMoveDeltaSpec(0.0625, -1.0, 0.25));
        assertEquals("rot=0.00,90.00,0.00", EntityGizmoMath.formatRotateDeltaSpec(1, 90.0));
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
