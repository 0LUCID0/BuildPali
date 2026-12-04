package dev.buildpali.ai.logic.analysis;

import dev.buildpali.ai.logic.tools.support.BuildContextInspector;
import dev.buildpali.ai.logic.tools.CalculateStairwellVoidTool;
import dev.buildpali.ai.logic.tools.PartitionFloorplanGraphTool;
import dev.buildpali.ai.logic.tools.PlaceOpeningTool;
import dev.buildpali.ai.logic.tools.SynthesizeParametricFormTool;
import dev.buildpali.ai.logic.tools.ToolContext;
import dev.buildpali.ai.logic.tools.ToolExecutionResult;
import dev.buildpali.ai.logic.tools.ToolRegistry;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/** Pins block variant names derived from naming rules, and tools that refuse empty context instead of defaulting to oak/stone. */
@DisplayName("BlockVariantDeriver & Zero-Hardcoding Tool Contract Tests")
class BlockVariantDeriverAndInspectorTest {

    @Test
    @DisplayName("BlockVariantDeriver computes stairs, slabs, walls, fences, doors, and pillars from naming rules")
    void testBlockVariantDerivation() {
        assertEquals("minecraft:spruce_stairs", BlockVariantDeriver.derive("minecraft:spruce_planks", BlockVariantDeriver.Shape.STAIRS));
        assertEquals("minecraft:spruce_fence", BlockVariantDeriver.derive("minecraft:spruce_planks", BlockVariantDeriver.Shape.FENCE));
        assertEquals("minecraft:spruce_door", BlockVariantDeriver.derive("minecraft:spruce_planks", BlockVariantDeriver.Shape.DOOR));
        assertEquals("minecraft:spruce_log", BlockVariantDeriver.derive("minecraft:spruce_planks", BlockVariantDeriver.Shape.PILLAR));

        assertEquals("minecraft:crimson_stem", BlockVariantDeriver.derive("crimson_planks", BlockVariantDeriver.Shape.PILLAR));
        assertEquals("minecraft:bamboo_block", BlockVariantDeriver.derive("minecraft:bamboo_planks", BlockVariantDeriver.Shape.PILLAR));

        assertEquals("minecraft:deepslate_brick_stairs", BlockVariantDeriver.derive("minecraft:deepslate_bricks", BlockVariantDeriver.Shape.STAIRS));
        assertEquals("minecraft:deepslate_brick_wall", BlockVariantDeriver.derive("minecraft:deepslate_bricks", BlockVariantDeriver.Shape.WALL));
        assertNull(BlockVariantDeriver.derive("minecraft:deepslate_bricks", BlockVariantDeriver.Shape.DOOR));

        assertEquals("minecraft:copper_door", BlockVariantDeriver.derive("minecraft:cut_copper", BlockVariantDeriver.Shape.DOOR));
    }

    @Test
    @DisplayName("Tools fail cleanly on empty context without silent oak/stone defaults, and inherit materials from built structure")
    void testToolsInferFromBuiltContextWithZeroHardcodedDefaults() {
        ToolContext emptyCtx = new ToolContext(100, 64, 200, 64);

        // 1. Empty context + missing material must not silently emit oak_stairs/oak_door/stone_bricks
        assertFalse(new CalculateStairwellVoidTool().execute(Collections.<String, Object>emptyMap(), emptyCtx).isSuccess());
        Map<String, Object> southDoor = new HashMap<String, Object>();
        southDoor.put("face", "south");
        southDoor.put("type", "door");
        assertFalse(new PlaceOpeningTool().execute(southDoor, emptyCtx).isSuccess());
        assertFalse(new PartitionFloorplanGraphTool().execute(Collections.<String, Object>emptyMap(), emptyCtx).isSuccess());
        Map<String, Object> formArgs = new HashMap<String, Object>();
        formArgs.put("formType", "CATENARY_SPAN");
        formArgs.put("originX", 100);
        formArgs.put("originY", 64);
        formArgs.put("originZ", 200);
        assertFalse(new SynthesizeParametricFormTool().execute(formArgs, emptyCtx).isSuccess());

        // 2. Seed context with an explicit cherry wood shell (never oak/stone)
        ToolContext birchCtx = new ToolContext(100, 64, 200, 64);
        Map<String, Object> fillArgs = new HashMap<String, Object>();
        fillArgs.put("minX", 94); fillArgs.put("minY", 64); fillArgs.put("minZ", 194);
        fillArgs.put("maxX", 106); fillArgs.put("maxY", 72); fillArgs.put("maxZ", 206);
        fillArgs.put("blockId", "minecraft:cherry_planks");
        fillArgs.put("hollow", true);
        ToolExecutionResult fillRes = ToolRegistry.createDefault().get("fill_cuboid").execute(fillArgs, birchCtx);
        assertTrue(fillRes.isSuccess());
        birchCtx.setProperty("commands", fillRes.getGeneratedCommands());

        assertEquals("minecraft:cherry_planks", BuildContextInspector.dominantStructuralMaterial(birchCtx));

        // Omitting materials now derives cherry_door / cherry_stairs / cherry_fence automatically
        ToolExecutionResult doorRes = new PlaceOpeningTool().execute(southDoor, birchCtx);
        assertTrue(doorRes.isSuccess());
        assertTrue(doorRes.getGeneratedCommands().stream().anyMatch(c -> c.contains("minecraft:cherry_door")));
        assertFalse(doorRes.getGeneratedCommands().stream().anyMatch(c -> c.contains("oak_door")));

        Map<String, Object> stairArgs = new HashMap<String, Object>();
        stairArgs.put("startX", 98); stairArgs.put("startY", 65); stairArgs.put("startZ", 198);
        stairArgs.put("targetFloorY", 69);
        ToolExecutionResult stairRes = new CalculateStairwellVoidTool().execute(stairArgs, birchCtx);
        assertTrue(stairRes.isSuccess());
        assertTrue(stairRes.getGeneratedCommands().stream().anyMatch(c -> c.contains("minecraft:cherry_stairs")));
        assertTrue(stairRes.getGeneratedCommands().stream().anyMatch(c -> c.contains("minecraft:cherry_fence")));

        ToolExecutionResult formRes = new SynthesizeParametricFormTool().execute(formArgs, birchCtx);
        assertTrue(formRes.isSuccess());
        assertTrue(formRes.getGeneratedCommands().stream().anyMatch(c -> c.contains("minecraft:cherry_planks")));
    }
}
