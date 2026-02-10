package dev.buildpali.core.logic.clipboard.schematic.test;

import dev.buildpali.api.clipboard.schematic.BlockEntityTransformer;
import dev.buildpali.api.clipboard.impl.SimpleClipboard;
import dev.buildpali.api.world.BlockPos3i;

import java.util.*;

public class SchematicTransformTest {
    public static void main(String[] args) throws Exception {
        System.out.println("Starting schematic transform test (migrated)");

        // Build block id map
        final int width = 3, height = 1, length = 3;
        final int[] offset = new int[] {0, 64, 0};
        Map<BlockPos3i, String> blockIds = new LinkedHashMap<>();
        for (int y = 0; y < height; y++) for (int z = 0; z < length; z++) for (int x = 0; x < width; x++) {
            blockIds.put(new BlockPos3i(x, y, z), "minecraft:air");
        }
        blockIds.put(new BlockPos3i(1,0,1), "minecraft:oak_sign[rotation=4]");
        blockIds.put(new BlockPos3i(2,0,1), "minecraft:chest[facing=north]");

        // Create SimpleClipboard from block ids (origin at offset)
        SimpleClipboard clipboard = SimpleClipboard.fromBlockIds(blockIds, new BlockPos3i(offset[0], offset[1], offset[2]));

        // Prepare in-memory block-entity structures to test rotation utilities
        List<Map<String,Object>> list = new ArrayList<>();
        Map<String,Object> sign = new HashMap<>();
        sign.put("id", "minecraft:sign"); sign.put("x", 1); sign.put("y", 64); sign.put("z", 1); sign.put("Rotation", 4);
        sign.put("Text1", "{\"text\":\"Hello\", \"x\":1, \"y\":64}");
        sign.put("Text2", "{\"text\":\"World\", \"x\":1, \"y\":64}");
        list.add(sign);

        Map<String,Object> chest = new HashMap<>();
        chest.put("id", "minecraft:chest"); chest.put("x", 2); chest.put("y", 64); chest.put("z", 1);
        List<Map<String,Object>> items = new ArrayList<>(); Map<String,Object> item = new HashMap<>();
        item.put("Slot", 0); item.put("id", "minecraft:stone"); item.put("Count", (byte)1); items.add(item);
        chest.put("Items", items);
        list.add(chest);

        // Rotate raw by 90
        Object rotatedRaw90 = BlockEntityTransformer.rotateBlockEntitiesRaw(list, 90, offset[0], offset[1], offset[2], width, length);
        com.google.gson.Gson gson = new com.google.gson.Gson();
        String meta = gson.toJson(list);
        String metaRot90 = BlockEntityTransformer.rotateBlockEntitiesJson(meta, 90, offset[0], offset[1], offset[2], width, length);

        Object rotatedRaw180 = BlockEntityTransformer.rotateBlockEntitiesRaw(list, 180, offset[0], offset[1], offset[2], width, length);
        String metaRot180 = BlockEntityTransformer.rotateBlockEntitiesJson(meta, 180, offset[0], offset[1], offset[2], width, length);

        // Print rotated block-entity JSON for verification
        System.out.println("=== Rotated90 block-entity JSON ===");
        System.out.println(metaRot90);
        System.out.println("=== Rotated90 raw block-entities (JSON) ===");
        System.out.println(gson.toJson(rotatedRaw90));
        System.out.println("=== Rotated180 block-entity JSON ===");
        System.out.println(metaRot180);
        System.out.println("=== Rotated180 raw block-entities (JSON) ===");
        System.out.println(gson.toJson(rotatedRaw180));

        System.out.println("Test complete (migrated)");
    }
}
