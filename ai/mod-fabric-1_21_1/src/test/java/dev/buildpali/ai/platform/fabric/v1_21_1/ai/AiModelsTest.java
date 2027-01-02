package dev.buildpali.ai.platform.fabric.v1_21_1.ai;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** Checks where the model list is asked for and which model a request takes when none is chosen. */
class AiModelsTest {

    @Test
    void theListIsAskedOfTheServerRequestsGoTo() {
        assertEquals("http://localhost:11434/v1/models", AiModels.listUrl("http://localhost:11434/api/chat"));
        assertEquals("http://localhost:1234/v1/models", AiModels.listUrl("http://localhost:1234/v1/chat/completions"));
        assertEquals("https://host/v1beta/openai/models", AiModels.listUrl("https://host/v1beta/openai/chat/completions"));
        assertEquals("https://api.openai.com/v1/models", AiModels.listUrl(" "));
    }

    @Test
    void namesComeFromTheAnswerSorted() {
        assertEquals(List.of("a:1b", "B"), AiModels.parse("{\"data\":[{\"id\":\"B\"},{\"id\":\" a:1b \"},{\"id\":\"\"},{}]}"));
        assertEquals(List.of(), AiModels.parse("{}"));
    }

    @Test
    void aChosenModelIsKeptAndTheOnlyLocalOneIsTaken() {
        assertEquals("mine", AiModels.pick("mine", true, List.of("other")));
        assertEquals("only", AiModels.pick("", true, List.of("only")));
    }

    @Test
    void severalOrNoModelsAreLeftToThePlayer() {
        var several = assertThrows(AiModelMissingException.class, () -> AiModels.pick("", true, List.of("a", "b")));
        assertEquals(List.of("a", "b"), several.installed());
        assertThrows(AiModelMissingException.class, () -> AiModels.pick(null, true, List.of()));
        assertThrows(AiModelMissingException.class, () -> AiModels.pick(" ", false, List.of()));
    }

    @Test
    void noModelIsBuiltIn() {
        AiConfig fresh = new AiConfig();
        assertEquals("", fresh.getModel());
        assertEquals("", fresh.getLocalLlmModel());
    }
}
