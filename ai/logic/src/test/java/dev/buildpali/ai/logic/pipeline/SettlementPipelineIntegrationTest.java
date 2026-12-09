package dev.buildpali.ai.logic.pipeline;

import dev.buildpali.ai.logic.pipeline.artifacts.BuildingFootprint;
import dev.buildpali.ai.logic.pipeline.artifacts.PlotLayout;
import dev.buildpali.ai.logic.pipeline.artifacts.RoadNetwork;
import dev.buildpali.ai.logic.pipeline.artifacts.TerrainProfile;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** Pins the settlement preset running terrain, road, plot layout and building in order, each producing its artifact. */
public class SettlementPipelineIntegrationTest {

    @Test
    public void testFullSettlementPipelineFromZeroTerrain() {
        // 1. settlement 프리셋 모듈 목록 검증
        List<BuildModule> modules = PipelinePresets.resolve("settlement");
        assertNotNull(modules, "Settlement preset must be resolvable");
        assertFalse(modules.isEmpty(), "Settlement preset must contain modules");

        // 순서 검증: terrain -> road -> plotLayout -> building ...
        assertEquals("terrain", modules.get(0).id());
        assertEquals("road", modules.get(1).id());
        assertEquals("plotLayout", modules.get(2).id());
        assertEquals("building", modules.get(3).id());

        // 2. 하드코딩 0 원칙: LLM이 각 모듈 단계에서 자율적으로 도구 호출(Tool Calls)을 방출하는 Mock Chat
        ChatFn mockChat = (system, user, env) -> {
            if (system.contains("Terrain")) {
                String resp = "```json\n{\n  \"tool\": \"sculpt_terrain\",\n  \"parameters\": {\n    \"baseHeight\": 64,\n    \"amplitude\": 12,\n    \"radius\": 25,\n    \"cliffBlock\": \"minecraft:stone\",\n    \"surfaceBlock\": \"minecraft:grass_block\"\n  }\n}\n```";
                return new ChatFn.ChatResult(resp, Collections.<String>emptyList());
            } else if (system.contains("Road")) {
                String resp = "```json\n{\n  \"tool\": \"fill_cuboid\",\n  \"parameters\": {\n    \"minX\": 95, \"minY\": 64, \"minZ\": 85, \"maxX\": 105, \"maxY\": 64, \"maxZ\": 115, \"blockId\": \"minecraft:dirt_path\"\n  }\n}\n```";
                return new ChatFn.ChatResult(resp, Collections.<String>emptyList());
            } else if (system.contains("Building")) {
                String resp = "```json\n{\n  \"tool\": \"fill_cuboid\",\n  \"parameters\": {\n    \"minX\": 92, \"minY\": 65, \"minZ\": 92, \"maxX\": 98, \"maxY\": 70, \"maxZ\": 98, \"blockId\": \"minecraft:oak_planks\", \"hollow\": true\n  }\n}\n```";
                return new ChatFn.ChatResult(resp, Collections.<String>emptyList());
            } else if (system.contains("Decoration")) {
                String resp = "```json\n{\n  \"tool\": \"place_blocks\",\n  \"parameters\": {\n    \"blocks\": [\n      { \"x\": 95, \"y\": 66, \"z\": 91, \"blockId\": \"minecraft:lantern\" }\n    ]\n  }\n}\n```";
                return new ChatFn.ChatResult(resp, Collections.<String>emptyList());
            }
            return new ChatFn.ChatResult("Proceed", Collections.<String>emptyList());
        };

        BuildPipeline pipeline = new BuildPipeline(modules, mockChat);

        // 3. 0지형 (Superflat/Void 캔버스) 컨텍스트 생성
        BuildContext ctx = BuildContext.builder()
                .anchor(100, 64, 100)
                .groundLevel(64)
                .goal("Autonomous procedural mountain-valley settlement from 0-terrain via tool-use")
                .build();

        // 4. 파이프라인 일괄 실행
        BuildPipeline.Run run = pipeline.execute(ctx);

        // 5. 검증
        assertFalse(run.cancelled, "Pipeline should not be cancelled. Failure reason: " + run.failureReason);
        assertEquals(modules.size(), run.results.size(), "All modules must execute successfully");

        // 5-1. TerrainProfile 검증 (3D Heightmap 내장)
        TerrainProfile terrainProfile = (TerrainProfile) run.artifacts.get(TerrainProfile.KEY);
        assertNotNull(terrainProfile, "TerrainProfile must be produced");
        assertNotNull(terrainProfile.heightmap(), "GenerativeHeightmap must be present in profile");

        // 5-2. RoadNetwork 검증 (3D 노드와 세그먼트 생성)
        RoadNetwork roadNetwork = (RoadNetwork) run.artifacts.get(RoadNetwork.KEY);
        assertNotNull(roadNetwork, "RoadNetwork must be produced");

        // 5-3. PlotLayout 검증
        PlotLayout plotLayout = (PlotLayout) run.artifacts.get(PlotLayout.KEY);
        assertNotNull(plotLayout, "PlotLayout must be produced");

        // 5-4. BuildingFootprint 검증 (커맨드 바운드에서 동적 추론)
        BuildingFootprint footprint = (BuildingFootprint) run.artifacts.get(BuildingFootprint.KEY);
        assertNotNull(footprint, "BuildingFootprint must be produced");
        assertEquals(7, footprint.sizeX(), "BuildingFootprint sizeX must match generated bounds");
        assertEquals(6, footprint.sizeY(), "BuildingFootprint sizeY must match generated bounds");
        assertEquals(7, footprint.sizeZ(), "BuildingFootprint sizeZ must match generated bounds");
        assertTrue(footprint.wallMaterial().contains("oak_planks"), "BuildingFootprint wall material must be inferred from commands");

        // 5-5. 최종 방출된 커맨드 검증 (LLM 도구 호출에 의해서만 방출된 순수 명령어들)
        assertFalse(run.commands.isEmpty(), "Pipeline must generate commands from LLM tool calls");

        boolean hasRoadCommand = false;
        boolean hasBuildingCommand = false;
        boolean hasTerrainCommand = false;
        boolean hasDecorationProp = false;

        for (String cmd : run.commands) {
            assertTrue(cmd.startsWith("/bp ") || cmd.startsWith("fill ") || cmd.startsWith("/fill ") ||
                       cmd.startsWith("setblock ") || cmd.startsWith("/setblock "),
                       "All commands must be valid Minecraft or /bp commands: " + cmd);
            if (cmd.contains("dirt_path")) {
                hasRoadCommand = true;
            }
            if (cmd.contains("oak_planks")) {
                hasBuildingCommand = true;
            }
            if (cmd.startsWith("/bp edit set ") && (cmd.contains("grass_block") || cmd.contains("stone"))) {
                String[] halves = cmd.substring(cmd.lastIndexOf(' ') + 1).split("\\.\\.", -1);
                assertEquals(2, halves.length, cmd);
                assertEquals("box=" + halves[1], halves[0], cmd);
                hasTerrainCommand = true;
            }
            if (cmd.contains("lantern")) {
                hasDecorationProp = true;
            }
        }

        assertTrue(hasTerrainCommand, "Should contain terrain commands from LLM sculpt_terrain tool call");
        assertTrue(hasRoadCommand, "Should contain road commands from LLM tool call");
        assertTrue(hasBuildingCommand, "Should contain building commands from LLM tool call");
        assertTrue(hasDecorationProp, "Should contain decoration commands from LLM tool call");
    }
}
