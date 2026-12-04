package dev.buildpali.gui.platform.fabric.v1_21_1.client.tutorial;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.ClientPermissionStore;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorSettingsState;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Checks tutorial parts, steps and lang keys, progress and reset, and world changes that respect permissions.
 */
class EditorTutorialManagerTest {

    private ClientPermissionStore.Snapshot savedPerms;

    @BeforeEach
    void setup() {
        savedPerms = ClientPermissionStore.snapshot();
        ClientPermissionStore.reset();
        EditorTutorialManager.resetForTest();
    }

    @AfterEach
    void teardown() {
        EditorTutorialManager.resetForTest();
        ClientPermissionStore.restore(savedPerms);
    }

    @Test
    void definesAllPartsWithStepsAndLangKeys() {
        List<EditorTutorialManager.Part> parts = EditorTutorialManager.parts();
        assertEquals(7, parts.size());
        assertEquals(
            List.of("select", "shape", "brush", "material", "clipboard", "commands", "axiom"),
            parts.stream().map(EditorTutorialManager.Part::id).toList()
        );
        for (EditorTutorialManager.Part part : parts) {
            assertFalse(part.titleKey().isBlank());
            assertFalse(part.descKey().isBlank());
            assertTrue(part.steps().size() >= 2, () -> "Expected >= 2 steps for " + part.id());
            for (EditorTutorialManager.Step step : part.steps()) {
                assertFalse(step.titleKey().isBlank());
                assertFalse(step.bodyKey().isBlank());
                assertNotNull(step.highlightRegionId());
            }
        }
    }

    @Test
    void progressionMarksPartCompletedAndSupportsPrevAndReset() {
        EditorSettingsState st = new EditorSettingsState();
        EditorTutorialManager.openPartList();
        assertTrue(EditorTutorialManager.isOpen());
        assertEquals(EditorTutorialManager.Mode.PART_LIST, EditorTutorialManager.mode());

        EditorTutorialManager.startPart("select");
        assertEquals(EditorTutorialManager.Mode.ACTIVE_STEP, EditorTutorialManager.mode());
        assertEquals(0, EditorTutorialManager.stepIndex());
        assertFalse(EditorTutorialManager.isLastStep());

        EditorTutorialManager.nextStep(st);
        assertEquals(1, EditorTutorialManager.stepIndex());
        assertTrue(EditorTutorialManager.isLastStep());

        EditorTutorialManager.prevStep();
        assertEquals(0, EditorTutorialManager.stepIndex());

        EditorTutorialManager.nextStep(st);
        EditorTutorialManager.nextStep(st);
        assertEquals(EditorTutorialManager.Mode.PART_LIST, EditorTutorialManager.mode());
        assertTrue(EditorTutorialManager.isPartCompleted(st, "select"));
        assertEquals(1, EditorTutorialManager.completedCount(st));

        EditorTutorialManager.resetProgress(st);
        assertFalse(EditorTutorialManager.isPartCompleted(st, "select"));
        assertEquals(0, EditorTutorialManager.completedCount(st));

        EditorTutorialManager.close();
        assertFalse(EditorTutorialManager.isOpen());
    }

    @Test
    void worldApplyFollowsPermissionAndLandProtectionContract() {
        ClientPermissionStore.set(Map.of("buildpali.editor", true, "buildpali.tutorial.apply", false), false, false);
        assertFalse(EditorTutorialManager.canApplyInWorld());

        ClientPermissionStore.set(Map.of("buildpali.editor", true, "buildpali.tutorial.apply", true), false, false);
        assertTrue(EditorTutorialManager.canApplyInWorld());

        ClientPermissionStore.set(Map.of("buildpali.editor", true, "buildpali.tutorial.apply", false), true, false);
        assertTrue(EditorTutorialManager.canApplyInWorld());

        ClientPermissionStore.set(Map.of("buildpali.editor", true, "buildpali.tutorial.apply", false), false, true);
        assertTrue(EditorTutorialManager.canApplyInWorld());
    }
}
