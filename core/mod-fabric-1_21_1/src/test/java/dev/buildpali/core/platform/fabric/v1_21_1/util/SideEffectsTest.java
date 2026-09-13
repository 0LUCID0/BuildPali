package dev.buildpali.core.platform.fabric.v1_21_1.util;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** WorldEdit's //perf side effects as BuildPali keeps them per player. */
class SideEffectsTest {

    @Test
    void defaultsAreAxiomStyleAndPhysicsIsThreeOfThem() {
        String p = "defaults-" + System.nanoTime();
        assertEquals("lighting=on neighbors=off update=off validation=off entity_ai=on", SideEffects.of(p).describe());
        assertFalse(PlacementPhysics.isEnabled(p));
        PlacementPhysics.setEnabled(p, true);
        assertEquals("lighting=on neighbors=on update=on validation=on entity_ai=on", SideEffects.of(p).describe());
        assertTrue(PlacementPhysics.isEnabled(p));
        SideEffects.set(p, SideEffects.Effect.UPDATE, SideEffects.State.OFF);
        assertFalse(PlacementPhysics.isEnabled(p), "physics is all three");
        PlacementPhysics.setEnabled(p, false);
        assertEquals(SideEffects.DEFAULTS.describe(), SideEffects.of(p).describe());
    }

    @Test
    void onlyLightingCanBeDelayedAndAllDelayedLeavesTheRestOn() {
        assertTrue(SideEffects.Effect.LIGHTING.canDelay);
        assertFalse(SideEffects.Effect.NEIGHBORS.canDelay);
        String p = "delayed-" + System.nanoTime();
        SideEffects.setAll(p, SideEffects.State.DELAYED);
        assertEquals("lighting=delayed neighbors=on update=on validation=on entity_ai=on", SideEffects.of(p).describe());
        SideEffects.setAll(p, SideEffects.State.OFF);
        assertEquals("lighting=off neighbors=off update=off validation=off entity_ai=off", SideEffects.of(p).describe());
    }

    @Test
    void namesParseLikeWorldEditsAndSettingsAreImmutable() {
        assertEquals(SideEffects.Effect.ENTITY_AI, SideEffects.Effect.parse("entity-ai"));
        assertEquals(SideEffects.Effect.NEIGHBORS, SideEffects.Effect.parse("NEIGHBOURS"));
        assertNull(SideEffects.Effect.parse("events"), "not a Fabric side effect in WorldEdit either");
        assertEquals(SideEffects.State.DELAYED, SideEffects.State.parse("Delayed"));
        SideEffects.Settings before = SideEffects.of("immutable-" + System.nanoTime());
        before.with(SideEffects.Effect.LIGHTING, SideEffects.State.OFF);
        assertEquals(SideEffects.State.ON, before.get(SideEffects.Effect.LIGHTING));
        assertEquals(SideEffects.State.ON, SideEffects.of(null).get(SideEffects.Effect.LIGHTING));
    }
}
