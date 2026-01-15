package dev.buildpali.core.logic.clipboard.schematic.test;

import dev.buildpali.core.logic.clipboard.schematic.SchematicWriter;
import dev.buildpali.core.logic.clipboard.schematic.SchematicReader;
import dev.buildpali.core.logic.clipboard.schematic.BlockEntityTransformer;

import java.io.File;
import java.util.*;

public class SchematicTransformTest {
    public static void main(String[] args) throws Exception {
        System.out.println("Starting schematic transform test");
        File outDir = new File("core/logic/build/tmp/test_schematics");
        outDir.mkdirs();

        File original = new File(outDir, "sample_original.schem");
        File rotated90 = new File(outDir, "sample_rot90.schem");
        File rotated180 = new File(outDir, "sample_rot180.schem");

        // Create a simple clipboard data with one sign and one chest block entity
        SchematicWriter.ClipboardData sample = new SchematicWriter.ClipboardData() {
            private final int width = 3, height = 1, length = 3;
            private final int[] offset = new int[] {0, 64, 0};
            private final Map<String,String> blocks = new HashMap<>();
            {
                // Place a sign at (1,0,1) and chest at (2,0,1)
                for (int y=0;y<height;y++) for (int z=0;z<length;z++) for (int x=0;x<width;x++) blocks.put(x+","+y+","+z, "minecraft:air");
                blocks.put("1,0,1", "minecraft:oak_sign[rotation=4]");
                blocks.put("2,0,1", "minecraft:chest[facing=north]");
            }

            @Override public int getWidth() { return width; }
            @Override public int getHeight() { return height; }
            @Override public int getLength() { return length; }
            @Override public int[] getOffset() { return offset; }
            @Override public String getBlock(int x, int y, int z) { return blocks.getOrDefault(x+","+y+","+z, "minecraft:air"); }

            @Override
            public Object getBlockEntitiesRaw() {
                List<Map<String,Object>> list = new ArrayList<>();

                Map<String,Object> sign = new HashMap<>();
                sign.put("id", "minecraft:sign");
                sign.put("x", 1); sign.put("y", 64); sign.put("z", 1);
                sign.put("Rotation", 4);
                // Add Text components as JSON strings that include x/y offsets (simulated)
                sign.put("Text1", "{\"text\":\"Hello\", \"x\":1, \"y\":64}");
                sign.put("Text2", "{\"text\":\"World\", \"x\":1, \"y\":64}");
                list.add(sign);

                Map<String,Object> chest = new HashMap<>();
                chest.put("id", "minecraft:chest");
                chest.put("x", 2); chest.put("y", 64); chest.put("z", 1);
                List<Map<String,Object>> items = new ArrayList<>();
                Map<String,Object> item = new HashMap<>();
                item.put("Slot", 0);
                item.put("id", "minecraft:stone");
                item.put("Count", (byte)1);
                items.add(item);
                chest.put("Items", items);

                list.add(chest);
                return list;
            }

            @Override
            public String getBlockEntitiesJson() {
                // A readable JSON representing the same
                return "[ { \"id\": \"minecraft:sign\", \"x\": 1, \"y\": 64, \"z\": 1, \"Rotation\": 4, \"Text1\": \"{\\\"text\\\":\\\"Hello\\\", \\\"x\\\":1, \\\"y\\\":64}\" },{ \"id\": \"minecraft:chest\", \"x\":2, \"y\":64, \"z\":1, \"Items\":[ { \"Slot\":0, \"id\":\"minecraft:stone\", \"Count\":1 } ] } ]";
            }
        };

        SchematicWriter writer = new SchematicWriter();
        writer.save(sample, original);
        System.out.println("Original schematic written: " + original.getAbsolutePath());

        // Read and print metadata and blockEntities
        SchematicReader reader = new SchematicReader();
        SchematicReader.SchematicData data = reader.load(original);
        System.out.println("=== Original metadata BP_BLOCK_ENTITIES ===");
        System.out.println(data.getMetadata(SchematicWriter.META_BP_BLOCK_ENTITIES));
        System.out.println("=== Original raw blockEntities ===");
        System.out.println(data.getBlockEntities());

        // Rotate raw by 90 around offset origin
        Object raw = data.getBlockEntities();
        Object rotatedRaw90 = BlockEntityTransformer.rotateBlockEntitiesRaw(raw, 90, data.getOffset()[0], data.getOffset()[1], data.getOffset()[2], data.getWidth(), data.getLength());
        // Also rotate JSON metadata
        String meta = data.getMetadata(SchematicWriter.META_BP_BLOCK_ENTITIES);
        String metaRot90 = BlockEntityTransformer.rotateBlockEntitiesJson(meta, 90, data.getOffset()[0], data.getOffset()[1], data.getOffset()[2], data.getWidth(), data.getLength());

        // Save rotated 90
        SchematicWriter.ClipboardData adapter90 = new SchematicWriter.ClipboardData() {
            @Override public int getWidth() { return sample.getWidth(); }
            @Override public int getHeight() { return sample.getHeight(); }
            @Override public int getLength() { return sample.getLength(); }
            @Override public int[] getOffset() { return sample.getOffset(); }
            @Override public String getBlock(int x, int y, int z) { return sample.getBlock(x,y,z); }
            @Override public Object getBlockEntitiesRaw() { return rotatedRaw90; }
            @Override public String getBlockEntitiesJson() { return metaRot90; }
        };
        writer.save(adapter90, rotated90);
        System.out.println("Rotated90 schematic written: " + rotated90.getAbsolutePath());

        SchematicReader.SchematicData data90 = reader.load(rotated90);
        System.out.println("=== Rotated90 metadata BP_BLOCK_ENTITIES ===");
        System.out.println(data90.getMetadata(SchematicWriter.META_BP_BLOCK_ENTITIES));
        System.out.println("=== Rotated90 raw blockEntities ===");
        System.out.println(data90.getBlockEntities());

        // Rotate raw by 180 and save
        Object rotatedRaw180 = BlockEntityTransformer.rotateBlockEntitiesRaw(raw, 180, data.getOffset()[0], data.getOffset()[1], data.getOffset()[2], data.getWidth(), data.getLength());
        String metaRot180 = BlockEntityTransformer.rotateBlockEntitiesJson(meta, 180, data.getOffset()[0], data.getOffset()[1], data.getOffset()[2], data.getWidth(), data.getLength());
        SchematicWriter.ClipboardData adapter180 = new SchematicWriter.ClipboardData() {
            @Override public int getWidth() { return sample.getWidth(); }
            @Override public int getHeight() { return sample.getHeight(); }
            @Override public int getLength() { return sample.getLength(); }
            @Override public int[] getOffset() { return sample.getOffset(); }
            @Override public String getBlock(int x, int y, int z) { return sample.getBlock(x,y,z); }
            @Override public Object getBlockEntitiesRaw() { return rotatedRaw180; }
            @Override public String getBlockEntitiesJson() { return metaRot180; }
        };
        writer.save(adapter180, rotated180);
        System.out.println("Rotated180 schematic written: " + rotated180.getAbsolutePath());

        SchematicReader.SchematicData data180 = reader.load(rotated180);
        System.out.println("=== Rotated180 metadata BP_BLOCK_ENTITIES ===");
        System.out.println(data180.getMetadata(SchematicWriter.META_BP_BLOCK_ENTITIES));
        System.out.println("=== Rotated180 raw blockEntities ===");
        System.out.println(data180.getBlockEntities());

        System.out.println("Test complete");
    }
}

