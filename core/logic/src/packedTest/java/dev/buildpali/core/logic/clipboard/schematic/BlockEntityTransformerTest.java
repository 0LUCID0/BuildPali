package dev.buildpali.core.logic.clipboard.schematic;
import java.lang.reflect.Type;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;


import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;

import java.util.*;

import dev.buildpali.api.clipboard.schematic.BlockEntityTransformer;

/**
 * Checks that rotating raw schematic block entities remaps chest slots and turns signs' rotation and position.
 */
public class BlockEntityTransformerTest {

    @Test
    public void testChestSlotMapping180() {
        List<Map<String,Object>> list = new ArrayList<>();
        Map<String,Object> chest = new HashMap<>();
        chest.put("id","minecraft:chest");
        List<Object> items = new ArrayList<>();
        Map<String,Object> item = new HashMap<>();
        item.put("Slot", 0);
        item.put("id","minecraft:stone");
        item.put("Count", 1);
        items.add(item);
        chest.put("Items", items);
        list.add(chest);

        Object out = BlockEntityTransformer.rotateBlockEntitiesRaw(list, 180, 0, 0, 0);
        assertNotNull(out);
        assertTrue(out instanceof List);
        @SuppressWarnings("unchecked")
        Map<String,Object> outChest = (Map<String,Object>)((List)out).get(0);
        @SuppressWarnings("unchecked")
        List<Map<String,Object>> outItems = (List) outChest.get("Items");
        assertNotNull(outItems);
        Map<String,Object> outItem = outItems.get(0);
        Object slotObj = outItem.get("Slot");
        assertTrue(slotObj instanceof Number);
        int slot = ((Number)slotObj).intValue();
        // With one-slot chest, inference falls back to size=27, so 0 -> 26
        assertEquals(26, slot);
    }

    @Test
    public void testSignRotationAndTextComponent() {
        Gson gson = new Gson();
        List<Map<String,Object>> list = new ArrayList<>();
        Map<String,Object> sign = new HashMap<>();
        sign.put("id","minecraft:sign");
        sign.put("x", 1);
        sign.put("y", 64);
        sign.put("z", 1);
        sign.put("Rotation", 4);
        // embedded JSON text component
        sign.put("Text1", "{\"text\":\"Hello\", \"x\":1, \"y\":64}");
        list.add(sign);

        Object outRaw = BlockEntityTransformer.rotateBlockEntitiesRaw(list, 90, 0, 0, 0);
        assertNotNull(outRaw);
        @SuppressWarnings("unchecked")
        Map<String,Object> outSign = (Map<String,Object>)((List)outRaw).get(0);
        // Rotation numeric should be increased by 4 units (90deg)
        Object rotObj = outSign.get("Rotation");
        assertTrue(rotObj instanceof Number);
        assertEquals(8, ((Number)rotObj).intValue());
        // Coordinates rotated: x,z -> (-1,1)
        Object xObj = outSign.get("x");
        Object zObj = outSign.get("z");
        assertTrue(xObj instanceof Number);
        assertTrue(zObj instanceof Number);
        assertEquals(-1, ((Number)xObj).intValue());
        assertEquals(1, ((Number)zObj).intValue());

        // Now test JSON path: serialize original list and call rotateBlockEntitiesJson
        String json = gson.toJson(list);
        String outJson = BlockEntityTransformer.rotateBlockEntitiesJson(json, 90, 0, 0, 0);
        Type listType = new TypeToken<List<Map<String,Object>>>(){}.getType();
        List<Map<String,Object>> parsed = gson.fromJson(outJson, listType);
        assertNotNull(parsed);
        Map<String,Object> parsedSign = parsed.get(0);
        // rotation should match
        Object jrot = parsedSign.get("Rotation");
        assertTrue(jrot instanceof Number);
        assertEquals(8, ((Number)jrot).intValue());
        // Text1 should be a string that contains rotated component
        Object text1 = parsedSign.get("Text1");
        assertTrue(text1 instanceof String);
        String txt = (String)text1;
        // Parse embedded JSON and assert x/y changed
        try {
            Map parsedComp = gson.fromJson(txt, Map.class);
            assertNotNull(parsedComp);
            Object compX = parsedComp.get("x");
            Object compY = parsedComp.get("y");
            assertTrue(compX instanceof Number);
            assertTrue(compY instanceof Number);
            // For rotation 90, embedded x=1,y=64 => treated as x/y fallback -> rotated: new x = (rotation) -> -64, new y = 1
            assertEquals(-64, ((Number)compX).intValue());
            assertEquals(1, ((Number)compY).intValue());
        } catch (Exception ex) {
            fail("Failed to parse embedded Text1 JSON: " + ex.getMessage());
        }
    }
}
