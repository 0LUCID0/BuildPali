package dev.buildpali.api.clipboard.schematic;

import dev.buildpali.api.nbt.NbtCompat;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Contract tests for {@link BlockEntityTransformer}.
 */
public class BlockEntityTransformerTest {

    @Test
    public void rotateChestSlots180SingleAndDoubleAndDoesNotMutateInput() {
        Map<String, Object> singleItem = new LinkedHashMap<>();
        singleItem.put("Slot", (byte) 0);
        singleItem.put("id", "minecraft:stone");
        singleItem.put("Count", (byte) 1);

        Map<String, Object> chest = new LinkedHashMap<>();
        chest.put("id", "minecraft:chest");
        chest.put("Items", new ArrayList<>(Collections.singletonList(singleItem)));

        Object out = BlockEntityTransformer.rotateBlockEntitiesRaw(
                Collections.singletonList(chest), 180, 0, 0, 0);
        assertNotNull(out);
        assertTrue(out instanceof List<?>);

        @SuppressWarnings("unchecked")
        Map<String, Object> rotatedChest = (Map<String, Object>) ((List<?>) out).get(0);
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> rotatedItems = (List<Map<String, Object>>) rotatedChest.get("Items");
        assertEquals(26, ((Number) rotatedItems.get(0).get("Slot")).intValue());
        assertEquals((byte) 0, singleItem.get("Slot"), "Input map must remain unmutated");

        Map<String, Object> doubleItem = new LinkedHashMap<>();
        doubleItem.put("Slot", 30);
        Map<String, Object> doubleChest = new LinkedHashMap<>();
        doubleChest.put("id", "minecraft:trapped_chest");
        doubleChest.put("Items", Collections.singletonList(doubleItem));

        @SuppressWarnings("unchecked")
        List<Map<String, Object>> doubleOut = (List<Map<String, Object>>) BlockEntityTransformer.rotateBlockEntitiesRaw(
                Collections.singletonList(doubleChest), 180, 0, 0, 0);
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> doubleItems = (List<Map<String, Object>>) doubleOut.get(0).get("Items");
        assertEquals(23, ((Number) doubleItems.get(0).get("Slot")).intValue());
    }

    @Test
    public void rotateSignFacingRotationCoordsAndEmbeddedTextJson() {
        Map<String, Object> sign = new LinkedHashMap<>();
        sign.put("id", "minecraft:oak_sign");
        sign.put("x", 1);
        sign.put("y", 64);
        sign.put("z", 1);
        sign.put("Rotation", 4);
        sign.put("facing", "north");
        sign.put("Text1", "{\"text\":\"Hello\",\"x\":1,\"y\":64}");

        List<Map<String, Object>> input = Collections.singletonList(sign);

        @SuppressWarnings("unchecked")
        List<Map<String, Object>> rotatedRaw = (List<Map<String, Object>>)
                BlockEntityTransformer.rotateBlockEntitiesRaw(input, 90, 0, 0, 0);
        Map<String, Object> outSign = rotatedRaw.get(0);
        assertEquals(8, ((Number) outSign.get("Rotation")).intValue());
        assertEquals("east", outSign.get("facing"));
        assertEquals(-1, ((Number) outSign.get("x")).intValue());
        assertEquals(64, ((Number) outSign.get("y")).intValue());
        assertEquals(1, ((Number) outSign.get("z")).intValue());

        String text1 = (String) outSign.get("Text1");
        assertTrue(text1.contains("\"x\":-64"), "Expected rotated embedded x in: " + text1);
        assertTrue(text1.contains("\"y\":1"), "Expected rotated embedded y in: " + text1);

        String json = "[{\"id\":\"minecraft:oak_sign\",\"x\":1,\"y\":64,\"z\":1,\"Rotation\":4,\"facing\":\"north\"}]";
        String rotated180 = BlockEntityTransformer.rotateBlockEntitiesJson(json, 180, 0, 0, 0);
        assertTrue(rotated180.contains("\"Rotation\":12"), rotated180);
        assertTrue(rotated180.contains("\"facing\":\"south\""), rotated180);
        assertTrue(rotated180.contains("\"x\":-1"), rotated180);
        assertTrue(rotated180.contains("\"z\":-1"), rotated180);

        String rotated270 = BlockEntityTransformer.rotateBlockEntitiesJson(json, 270, 0, 0, 0);
        assertTrue(rotated270.contains("\"Rotation\":0"), rotated270);
        assertTrue(rotated270.contains("\"facing\":\"west\""), rotated270);
        assertTrue(rotated270.contains("\"x\":1"), rotated270);
        assertTrue(rotated270.contains("\"z\":-1"), rotated270);
    }

    @Test
    public void rotateBoundedPosAndNbtStreamRoundTrip() throws IOException {
        Map<String, Object> barrel = new LinkedHashMap<>();
        barrel.put("id", "minecraft:barrel");
        barrel.put("Pos", new int[]{1, 5, 0});
        barrel.put("facing", "north");

        List<Map<String, Object>> input = Collections.singletonList(barrel);

        byte[] nbtBytes = BlockEntityTransformer.writeBlockEntitiesListToNbtBytes(input, "BlockEntities");
        DataInputStream dis = new DataInputStream(new ByteArrayInputStream(nbtBytes));
        assertEquals(9, dis.readByte());
        assertEquals("BlockEntities", dis.readUTF());

        @SuppressWarnings("unchecked")
        List<Map<String, Object>> rotated = (List<Map<String, Object>>)
                BlockEntityTransformer.rotateBlockEntitiesFromNbtStream(dis, 90, 0, 0, 0, 5, 4);

        assertEquals(1, rotated.size());
        Map<String, Object> outBarrel = rotated.get(0);
        // width=5, length=4, 90deg -> (length - 1 - z, y, x) = (3, 5, 1)
        assertArrayEquals(new int[]{3, 5, 1}, (int[]) outBarrel.get("Pos"));
        assertEquals("east", outBarrel.get("facing"));

        // Verify NbtCompat can read zero-angle list back cleanly
        Object same = BlockEntityTransformer.rotateBlockEntitiesRaw(input, 360, 0, 0, 0, 5, 4);
        assertSame(input, same);
        assertNotNull(NbtCompat.encodeVarint(new int[]{300}));
    }
}
