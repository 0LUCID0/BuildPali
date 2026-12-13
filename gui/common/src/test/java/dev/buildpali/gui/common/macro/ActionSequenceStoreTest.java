package dev.buildpali.gui.common.macro;

import dev.buildpali.gui.common.macro.ActionSequenceStore.ActionCard;
import dev.buildpali.gui.common.macro.ActionSequenceStore.ActionCategory;
import dev.buildpali.gui.common.macro.ActionSequenceStore.ActionSequence;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Checks macro sequences: creating, editing and reordering cards, recording, and replay that does not record itself.
 */
class ActionSequenceStoreTest {

    @BeforeEach
    void setUp() {
        ActionSequenceStore.initDefaultPresets();
    }

    @Test
    void testInitialSequenceLoaded() {
        List<ActionSequence> sequences = ActionSequenceStore.getSequences();
        assertNotNull(sequences);
        assertEquals(1, sequences.size(), "Initial sequence list should contain a clean user sequence");

        ActionSequence active = ActionSequenceStore.getActiveSequence();
        assertNotNull(active);
        assertEquals("user_seq_1", active.getId());
        assertEquals("gui.action_studio.my_seq", active.getName());
    }

    @Test
    void testCreateAndSelectSequence() {
        ActionSequence custom = ActionSequenceStore.createNewSequence("테스트 시퀀스");
        assertNotNull(custom);
        assertEquals("테스트 시퀀스", custom.getName());
        assertEquals(custom.getId(), ActionSequenceStore.getActiveSequence().getId());

        ActionSequenceStore.setActiveSequenceId(custom.getId());
        assertEquals(custom.getId(), ActionSequenceStore.getActiveSequence().getId());

        ActionSequenceStore.deleteSequence(custom.getId());
        assertFalse(ActionSequenceStore.getSequences().contains(custom));
    }


    @Test
    void testActionCardAddRemoveAndReorder() {
        ActionSequence seq = new ActionSequence("test_seq", "테스트", "설명");
        ActionCard c1 = new ActionCard("1", ActionCategory.CLIPBOARD, "복사", "상세1", "/bp clipboard copy", true);
        ActionCard c2 = new ActionCard("2", ActionCategory.TRANSFORM, "회전", "상세2", "/bp clipboard rotate 90", true);
        ActionCard c3 = new ActionCard("3", ActionCategory.BLOCK_EDIT, "채우기", "상세3", "/bp edit set stone", true);

        seq.addAction(c1);
        seq.addAction(c2);
        seq.addAction(c3);
        assertEquals(3, seq.getActions().size());

        // move c1 down
        seq.moveDown(0);
        assertEquals("2", seq.getActions().get(0).getId());
        assertEquals("1", seq.getActions().get(1).getId());

        // move c1 up
        seq.moveUp(1);
        assertEquals("1", seq.getActions().get(0).getId());
        assertEquals("2", seq.getActions().get(1).getId());

        // remove c2
        seq.removeAction(1);
        assertEquals(2, seq.getActions().size());
        assertEquals("3", seq.getActions().get(1).getId());
    }

    @Test
    void testRecordingMode() {
        ActionSequenceStore.setRecording(false);
        ActionSequenceStore.recordAction(ActionCategory.CUSTOM, "무시됨", "상세", "/bp test");
        // Should not record when isRecording is false
        for (ActionSequence s : ActionSequenceStore.getSequences()) {
            for (ActionCard c : s.getActions()) {
                assertNotEquals("/bp test", c.getCommand());
            }
        }

        ActionSequenceStore.setRecording(true);
        assertTrue(ActionSequenceStore.isRecording());

        ActionSequenceStore.recordAction(ActionCategory.CUSTOM, "녹화 액션", "상세", "/bp test recorded");
        ActionSequence active = ActionSequenceStore.getActiveSequence();
        assertNotNull(active);
        ActionCard last = active.getActions().get(active.getActions().size() - 1);
        assertEquals("/bp test recorded", last.getCommand());
        assertEquals("녹화 액션", last.getTitle());

        ActionSequenceStore.setRecording(false);
        assertFalse(ActionSequenceStore.isRecording());
    }

    @Test
    void testExecuteStepAndExecuteAll() {
        ActionSequence seq = new ActionSequence("exec_test", "실행 테스트", "설명");
        seq.addAction(new ActionCard("1", ActionCategory.CLIPBOARD, "1", "", "/bp cmd1", true));
        seq.addAction(new ActionCard("2", ActionCategory.CLIPBOARD, "2", "", "/bp cmd2", false)); // disabled
        seq.addAction(new ActionCard("3", ActionCategory.CLIPBOARD, "3", "", "/bp cmd3", true));

        List<String> executed = new ArrayList<>();

        // execute step 0
        boolean s0 = ActionSequenceStore.executeStep(seq, 0, executed::add);
        assertTrue(s0);
        assertEquals(List.of("/bp cmd1"), executed);

        // execute disabled step 1
        boolean s1 = ActionSequenceStore.executeStep(seq, 1, executed::add);
        assertFalse(s1);
        assertEquals(1, executed.size());

        // execute out-of-bounds step
        boolean sInvalid = ActionSequenceStore.executeStep(seq, 99, executed::add);
        assertFalse(sInvalid);

        // execute all (should execute 1 and 3, skip 2)
        executed.clear();
        int count = ActionSequenceStore.executeAll(seq, executed::add);
        assertEquals(2, count);
        assertEquals(List.of("/bp cmd1", "/bp cmd3"), executed);
    }

    @Test
    void testStepCursorAndLiveOpRecordingWithoutSelfReplay() {
        ActionSequence seq = ActionSequenceStore.createNewSequence("Live Record Test");
        ActionSequenceStore.setRecording(true);

        ActionSequenceStore.recordEditorOp("set", "stone", 1, "", "");
        ActionSequenceStore.recordEditorOp("rotate", "", 90, "", "");
        ActionSequenceStore.recordBpCommand("selection expand 5 north");
        // Internal queries must be ignored during recording
        ActionSequenceStore.recordBpCommand("job list");

        assertEquals(3, seq.getActions().size());
        assertEquals("/bp edit set stone", seq.getActions().get(0).getCommand());
        assertEquals("/bp clipboard rotate 90", seq.getActions().get(1).getCommand());
        assertEquals("/bp selection expand 5 north", seq.getActions().get(2).getCommand());

        // Step cursor advances 0 -> 1 -> 2 -> wraps to 0
        assertEquals(0, seq.advanceStepCursor());
        assertEquals(1, seq.advanceStepCursor());
        assertEquals(2, seq.advanceStepCursor());
        assertEquals(0, seq.advanceStepCursor());

        // Executing while recording is ON must NOT recursively record the replayed steps
        ActionSequenceStore.executeAll(seq, ActionSequenceStore::recordBpCommand);
        assertEquals(3, seq.getActions().size(), "Replaying must not record itself");
        ActionSequenceStore.setRecording(false);
    }
}
