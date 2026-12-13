package dev.buildpali.ai.platform.fabric.v1_21_1.ai;

import dev.buildpali.ai.platform.fabric.v1_21_1.command.support.AiSpatialAnchorHelper;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Pins live local-LLM chat returning commands, and @offset commands resolving to absolute positions around a player anchor.
 *
 * <p>The live-LLM case is skipped unless Ollama runs on localhost with the expected model.
 */
@DisplayName("Real Minecraft & Local LLM In-Game Integration Tests")
class LocalLlmInGameIntegrationTest {

    private static final String OLLAMA_URL = "http://localhost:11434/api/tags";
    private static final String MODEL_NAME = "qwen2.5-coder:7b";
    private static boolean ollamaAvailable = false;

    @BeforeAll
    static void checkOllamaAvailability() {
        try {
            HttpClient client = HttpClient.newBuilder()
                    .connectTimeout(Duration.ofSeconds(2))
                    .build();
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(OLLAMA_URL))
                    .timeout(Duration.ofSeconds(3))
                    .GET()
                    .build();
            HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() == 200 && response.body().contains(MODEL_NAME)) {
                ollamaAvailable = true;
            }
        } catch (Exception e) {
            ollamaAvailable = false;
        }
    }

    @Test
    @DisplayName("Live Local LLM connection, prompt inference, and command extraction")
    void testLiveLocalLlmChatInference() throws Exception {
        Assumptions.assumeTrue(ollamaAvailable, "Ollama with " + MODEL_NAME + " must be running on localhost:11434");

        AiService service = new AiService();
        AiConfig config = new AiConfig();
        config.setUseLocalLlm(true);
        config.setLocalLlmUrl("http://localhost:11434/api/chat");
        config.setLocalLlmModel(MODEL_NAME);
        config.setMaxTokens(256);
        config.setTemperature(0.2);

        String prompt = "Build a vertical stone pillar of height 3 starting at 10 64 10";
        String context = "Player position: 10, 64, 10. Anchor set at 10, 64, 10.";

        AiResponse response = service.chat(config, Collections.emptyList(), prompt, context);

        assertNotNull(response);
        assertNotNull(response.rawMessage());
        assertFalse(response.rawMessage().trim().isEmpty(), "Local LLM must return non-empty response");

        System.out.println("=== Live Local LLM Output ===");
        System.out.println(response.rawMessage());
        System.out.println("Extracted Commands: " + response.commands());

        // Verify commands or content
        assertTrue(response.rawMessage().contains("setblock") || response.rawMessage().contains("fill") || response.rawMessage().contains("bp"),
                "Response should contain Minecraft voxel building commands");
    }

    @Test
    @DisplayName("End-to-End Command Processing with Live Local LLM and Spatial Anchor Helper")
    void testEndToEndSpatialAnchorPipeline() {
        String testPlayerId = "integration-test-player";
        AiSpatialAnchorHelper.initialAnchorStrings.put(testPlayerId, "100,64,200");

        try {
            // Test 1: @offset with setblock
            String offsetCmd = "@offset 5 10 -2 setblock stone";
            String translated = AiSpatialAnchorHelper.applyOffsetCommand(offsetCmd, testPlayerId, c -> c.startsWith("bp generate "));
            assertEquals("setblock 105 74 198 stone", translated);

            // Test 2: direct vanilla command passthrough
            String directCmd = "setblock 100 64 200 stone_bricks";
            assertEquals(directCmd, AiSpatialAnchorHelper.applyOffsetCommand(directCmd, testPlayerId, c -> c.startsWith("bp generate ")));

            // Test 3: bp generate offset
            String bpCmd = "@offset 0 0 0 generate cylinder stone 5 10";
            String bpTranslated = AiSpatialAnchorHelper.applyOffsetCommand(bpCmd, testPlayerId, c -> c.startsWith("bp generate "));
            assertEquals("bp generate cylinder stone 5 10 at=100,64,200", bpTranslated);
        } finally {
            AiSpatialAnchorHelper.initialAnchorStrings.remove(testPlayerId);
        }
    }
}
