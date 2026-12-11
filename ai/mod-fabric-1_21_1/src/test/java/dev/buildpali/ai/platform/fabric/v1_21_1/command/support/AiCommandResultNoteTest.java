package dev.buildpali.ai.platform.fabric.v1_21_1.command.support;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Checks the note that tells the model which of its commands failed, with each command's own message. */
class AiCommandResultNoteTest {

    @Test
    void failuresAreListedWithTheCommandsOwnMessage() {
        String note = AiCommandRunner.resultNote(1, 2, List.of("/bp edit set foo -> Unknown block: foo"));
        assertEquals("[Results of your last commands: 1/2 succeeded. Failed:\n- /bp edit set foo -> Unknown block: foo]", note);
        assertEquals("[Results of your last commands: all 3 succeeded.]", AiCommandRunner.resultNote(3, 3, List.of()));
    }

    @Test
    void longFailureListsAreCut() {
        List<String> many = new ArrayList<>();
        for (int i = 0; i < 13; i++) many.add("/bp x" + i + " -> no");
        String note = AiCommandRunner.resultNote(0, 13, many);
        assertTrue(note.contains("- /bp x9 -> no") && !note.contains("x10"), note);
        assertTrue(note.contains("... and 3 more"), note);
    }

}
