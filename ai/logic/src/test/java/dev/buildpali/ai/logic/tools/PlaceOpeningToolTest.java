package dev.buildpali.ai.logic.tools;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/** Pins the opening tool carving a wall gap and placing a correctly facing two-half door or a glass pane window. */
@DisplayName("PlaceOpeningTool Semantic Placement Tests")
class PlaceOpeningToolTest {

    @Test
    @DisplayName("Place opening on south wall carves air and places properly facing door with lower/upper halves")
    void testPlaceSouthDoor() {
        PlaceOpeningTool tool = new PlaceOpeningTool();
        ToolContext ctx = new ToolContext(100, 64, 200, 64);
        ctx.recordStructureBounds(90, 64, 190, 110, 80, 210);

        Map<String, Object> args = new HashMap<>();
        args.put("face", "south");
        args.put("type", "door");
        args.put("blockId", "minecraft:oak_door");
        args.put("yOffset", 0);

        ToolExecutionResult result = tool.execute(args, ctx);
        assertTrue(result.isSuccess());
        assertFalse(result.getGeneratedCommands().isEmpty());

        // Must carve air at door location
        assertTrue(result.getGeneratedCommands().contains("setblock 100 64 210 minecraft:air"));
        assertTrue(result.getGeneratedCommands().contains("setblock 100 65 210 minecraft:air"));

        // Must place lower and upper halves facing south
        assertTrue(result.getGeneratedCommands().contains("setblock 100 64 210 minecraft:oak_door[facing=south,half=lower]"));
        assertTrue(result.getGeneratedCommands().contains("setblock 100 65 210 minecraft:oak_door[facing=south,half=upper]"));
    }

    @Test
    @DisplayName("Place window on north wall carves air and places glass pane")
    void testPlaceNorthWindow() {
        PlaceOpeningTool tool = new PlaceOpeningTool();
        ToolContext ctx = new ToolContext(100, 64, 200, 64);
        ctx.recordStructureBounds(90, 64, 190, 110, 80, 210);

        Map<String, Object> args = new HashMap<>();
        args.put("face", "north");
        args.put("type", "window");
        args.put("blockId", "minecraft:glass_pane");
        args.put("yOffset", 4);

        ToolExecutionResult result = tool.execute(args, ctx);
        assertTrue(result.isSuccess());
        assertTrue(result.getGeneratedCommands().contains("setblock 100 68 190 minecraft:air"));
        assertTrue(result.getGeneratedCommands().contains("setblock 100 68 190 minecraft:glass_pane"));
    }
}
