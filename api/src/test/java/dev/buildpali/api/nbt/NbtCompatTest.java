package dev.buildpali.api.nbt;

import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Contract tests for {@link NbtCompat}.
 */
public class NbtCompatTest {

    @Test
    public void listAndCompoundRoundTripPreservesTypes() throws IOException {
        Map<String, Object> inner = new LinkedHashMap<>();
        inner.put("id", "minecraft:chest");
        inner.put("count", (byte) 16);
        inner.put("slot", (short) 4);
        inner.put("x", 12);
        inner.put("time", 1234567890123L);
        inner.put("scale", 1.5f);
        inner.put("weight", 2.75d);
        inner.put("flags", new byte[]{1, 2, 3});
        inner.put("pos", new int[]{10, 64, -5});
        inner.put("longs", new long[]{7L, 8L});

        List<Object> inputList = new ArrayList<>();
        inputList.add(inner);

        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        DataOutputStream dos = new DataOutputStream(baos);
        NbtCompat.writeList(dos, "BlockEntities", inputList);
        dos.flush();

        DataInputStream dis = new DataInputStream(new ByteArrayInputStream(baos.toByteArray()));
        byte tagType = dis.readByte();
        String tagName = dis.readUTF();
        assertEquals(9, tagType);
        assertEquals("BlockEntities", tagName);

        @SuppressWarnings("unchecked")
        List<Object> decoded = (List<Object>) NbtCompat.readNbtValue(dis, tagType);
        assertNotNull(decoded);
        assertEquals(1, decoded.size());

        @SuppressWarnings("unchecked")
        Map<String, Object> decodedMap = (Map<String, Object>) decoded.get(0);
        assertEquals("minecraft:chest", decodedMap.get("id"));
        assertEquals((byte) 16, decodedMap.get("count"));
        assertEquals((short) 4, decodedMap.get("slot"));
        assertEquals(12, decodedMap.get("x"));
        assertEquals(1234567890123L, decodedMap.get("time"));
        assertEquals(1.5f, (Float) decodedMap.get("scale"), 1e-6f);
        assertEquals(2.75d, (Double) decodedMap.get("weight"), 1e-9d);
        assertArrayEquals(new byte[]{1, 2, 3}, (byte[]) decodedMap.get("flags"));
        assertArrayEquals(new int[]{10, 64, -5}, (int[]) decodedMap.get("pos"));
        assertArrayEquals(new long[]{7L, 8L}, (long[]) decodedMap.get("longs"));
    }

    @Test
    public void varintEncodeDecodeSupportsLargePaletteIndices() {
        int[] paletteIndices = new int[]{0, 1, 127, 128, 255, 256, 4095, 16384};
        byte[] encoded = NbtCompat.encodeVarint(paletteIndices);
        int[] decoded = NbtCompat.decodeVarint(encoded, paletteIndices.length);
        assertArrayEquals(paletteIndices, decoded);

        byte[] singleByteValues = new byte[]{0, 42, (byte) 200};
        byte[] encodedBytes = NbtCompat.encodeVarint(singleByteValues);
        int[] decodedBytes = NbtCompat.decodeVarint(encodedBytes, singleByteValues.length);
        assertArrayEquals(new int[]{0, 42, 200}, decodedBytes);
    }
}
