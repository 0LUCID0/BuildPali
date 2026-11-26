package dev.buildpali.gui.platform.fabric.v1_21_1.client.ai;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class AiModelDiscoveryClientUnquoteTest {

    @Test
    void commandQuotedNamesLoseTheirQuotes() {
        assertEquals("qwen3.5:9b", AiModelDiscoveryClient.unquote("\"qwen3.5:9b\""));
        assertEquals("gpt-oss:120b-cloud", AiModelDiscoveryClient.unquote("  \"gpt-oss:120b-cloud\" "));
    }

    @Test
    void plainNamesStayAndAreTrimmed() {
        assertEquals("gpt-4o-mini", AiModelDiscoveryClient.unquote("gpt-4o-mini"));
        assertEquals("llama3", AiModelDiscoveryClient.unquote(" llama3 "));
    }

    @Test
    void escapesInsideQuotesAreUndone() {
        assertEquals("a\"b", AiModelDiscoveryClient.unquote("\"a\\\"b\""));
    }

    @Test
    void oddInputIsLeftAlone() {
        assertNull(AiModelDiscoveryClient.unquote(null));
        assertEquals("\"", AiModelDiscoveryClient.unquote("\""));
        assertEquals("\"half", AiModelDiscoveryClient.unquote("\"half"));
    }
}
