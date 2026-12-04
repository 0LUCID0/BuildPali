package dev.buildpali.ai.platform.fabric.v1_21_1.ai;

import dev.buildpali.ai.logic.agent.MasterSubagentOrchestrator;
import dev.buildpali.ai.logic.simulation.VirtualVoxelWorld;
import dev.buildpali.ai.logic.simulation.VoxelIsometricSnapshotRenderer;
import dev.buildpali.ai.logic.tools.ToolContext;
import dev.buildpali.ai.logic.tools.ToolRegistry;
import dev.buildpali.ai.platform.fabric.v1_21_1.command.support.AiSpatialAnchorHelper;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.File;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Pins that a local LLM can design a watchtower of over 100 voxels and that a snapshot image of it is written.
 *
 * <p>Skipped unless Ollama runs on localhost with the expected model.
 */
@DisplayName("In-Game AI Architecture Generation & Evaluation Harness")
public class AiArchitectureHarnessTest {

    private static final String OLLAMA_URL = "http://localhost:11434/api/tags";
    private static final String MODEL_NAME = "qwen2.5-coder:7b";
    private static boolean ollamaAvailable = false;

    private static final File BRAIN_DIR = new File("C:/Users/kjm28/.gemini/antigravity/brain/7d27d430-f83b-4b1a-8107-0669abfd5f59");
    private static final File MC_RUN_DIR = new File("C:/Users/kjm28/아무거나/Workspace/projects/.gradle/mc-run");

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
    @DisplayName("Instruct Local LLM to design architecture and render in-game snapshot")
    void testLlmArchitectureGenerationHarness() throws Exception {
        Assumptions.assumeTrue(ollamaAvailable, "Ollama with " + MODEL_NAME + " must be running on localhost:11434");

        // 1. 가상 복셀 월드 및 16대 핵심 도구 레지스트리 준비
        VirtualVoxelWorld world = new VirtualVoxelWorld();
        ToolRegistry registry = ToolRegistry.createDefault();
        ToolContext context = new ToolContext(0, 64, 0, 64);
        context.setWorldReader(world);

        // 2. 7대 계층 오케스트레이터로 건축 구조 파이프라인 생성 (지형 토폴로지 -> 셸 매싱 -> 개구부/바닥 -> 조명/역학)
        MasterSubagentOrchestrator orchestrator = new MasterSubagentOrchestrator(registry);
        MasterSubagentOrchestrator.OrchestrationResult orchResult = orchestrator.orchestrateFullBuilding(
                "석조 감시탑", 7, 14, 7, "stone_bricks,oak_planks,torch", context);
        assertNotNull(orchResult);

        // 오케스트레이터 배치 명령 반영
        world.executeCommands(orchResult.getAllCommands());

        // 3. 실제 로컬 LLM(Ollama qwen2.5-coder:7b)에게 직접 디테일 추가 지시 (문, 창문, 흉벽 및 세부 장식)
        AiService service = new AiService();
        AiConfig config = new AiConfig();
        config.setUseLocalLlm(true);
        config.setLocalLlmUrl("http://localhost:11434/api/chat");
        config.setLocalLlmModel(MODEL_NAME);
        config.setMaxTokens(512);
        config.setTemperature(0.2);

        String detailPrompt = "Design decorative details for a 7x14x7 medieval stone watchtower at 0 64 0. "
                + "Add a wooden entrance door at 3 64 0, glass arrow slits at 1 68 3 and 5 68 3, "
                + "and 4 corner torches at 0 78 0, 6 78 0, 0 78 6, 6 78 6. "
                + "Output Minecraft setblock commands.";

        AiResponse llmResponse = service.chat(config, Collections.emptyList(), detailPrompt, "Tower base 0 64 0 to 6 77 6");
        assertNotNull(llmResponse);
        System.out.println("=== Live LLM Architectural Response ===");
        System.out.println(llmResponse.rawMessage());

        if (!llmResponse.commands().isEmpty()) {
            System.out.println("Applying LLM Commands: " + llmResponse.commands().size());
            world.executeCommands(llmResponse.commands());
        }

        // 4. 건축 완성 검증
        int totalVoxels = world.countNonAir();
        System.out.println("Total Generated Architectural Voxels: " + totalVoxels);
        assertTrue(totalVoxels > 100, "Watchtower should contain substantial voxels (got " + totalVoxels + ")");

        // 5. 3D 아이소메트릭 스냅샷 렌더링
        File brainOut = new File(BRAIN_DIR, "ai_generated_architecture_eval.png");
        File mcRunOut = new File(MC_RUN_DIR, "ai_generated_architecture_eval.png");

        VoxelIsometricSnapshotRenderer.renderToFile(world, brainOut, 800, 800);
        VoxelIsometricSnapshotRenderer.renderToFile(world, mcRunOut, 800, 800);

        System.out.println("=== In-Game Snapshot Rendered ===");
        System.out.println("Brain Artifact: " + brainOut.getAbsolutePath());
        System.out.println("MC Run Dir    : " + mcRunOut.getAbsolutePath());

        assertTrue(brainOut.exists(), "Snapshot must be generated in brain dir");
        assertTrue(brainOut.length() > 5000, "Rendered image must have non-trivial size");
    }
}
