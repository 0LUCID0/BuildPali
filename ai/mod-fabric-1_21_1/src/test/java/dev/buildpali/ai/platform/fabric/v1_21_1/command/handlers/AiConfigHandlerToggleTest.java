package dev.buildpali.ai.platform.fabric.v1_21_1.command.handlers;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** Pins that AI toggle parsing accepts canonical on/off and legacy true/false while rejecting invalid values. */
class AiConfigHandlerToggleTest {

    @Test
    void parseToggleAcceptsOnOffAndTrueFalseAndRejectsOthers() {
        assertEquals(Boolean.TRUE, AiConfigHandler.parseToggle("on"));
        assertEquals(Boolean.TRUE, AiConfigHandler.parseToggle("ON"));
        assertEquals(Boolean.TRUE, AiConfigHandler.parseToggle(" true "));
        assertEquals(Boolean.FALSE, AiConfigHandler.parseToggle("off"));
        assertEquals(Boolean.FALSE, AiConfigHandler.parseToggle("OFF"));
        assertEquals(Boolean.FALSE, AiConfigHandler.parseToggle(" false "));
        assertNull(AiConfigHandler.parseToggle("yes"));
        assertNull(AiConfigHandler.parseToggle(""));
        assertNull(AiConfigHandler.parseToggle(null));
    }
}
