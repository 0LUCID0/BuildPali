package dev.buildpali.ai.platform.fabric.v1_21_1.ai;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Pins that an AI session stores user messages with their base64 images and reports which messages carry one. */
class MultimodalSessionTest {

    @Test
    @DisplayName("AiSession correctly captures multimodal user messages with base64 images")
    void testMultimodalSessionMessages() {
        AiSession session = new AiSession();
        session.addUserMessage("Build a medieval house", "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mNk+M9QDwADhgGAWjR9awAAAABJRU5ErkJggg==");

        List<AiSessionMessage> snapshot = session.snapshot();
        assertEquals(1, snapshot.size());

        AiSessionMessage msg = snapshot.get(0);
        assertEquals("user", msg.role());
        assertEquals("Build a medieval house", msg.content());
        assertTrue(msg.hasImage());
        assertNotNull(msg.base64Image());
        assertTrue(msg.base64Image().startsWith("iVBORw0"));

        session.addAssistantMessage("/bp generate box stone @0,0,0 5,5,5");
        assertEquals(2, session.snapshot().size());
        assertFalse(session.snapshot().get(1).hasImage());
    }
}
