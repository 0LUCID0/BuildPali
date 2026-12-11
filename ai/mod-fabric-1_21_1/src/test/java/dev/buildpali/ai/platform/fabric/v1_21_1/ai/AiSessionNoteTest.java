package dev.buildpali.ai.platform.fabric.v1_21_1.ai;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

/** Checks that the command-result note rides on the next user message once, keeping the user/assistant turn order. */
class AiSessionNoteTest {

    @Test
    void theNoteIsPutInFrontOfTheNextUserMessageOnce() {
        AiSession s = new AiSession();
        s.noteForNextTurn("[Results: 0/1]");
        s.addUserMessage("fix it");
        s.addUserMessage("again");
        assertEquals("[Results: 0/1]\n\nfix it", s.snapshot().get(0).content());
        assertEquals("again", s.snapshot().get(1).content());
        assertNull(s.pendingNote());
    }
}
