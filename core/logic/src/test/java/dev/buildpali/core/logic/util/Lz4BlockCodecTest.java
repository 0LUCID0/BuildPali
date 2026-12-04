package dev.buildpali.core.logic.util;

import dev.buildpali.core.logic.util.Lz4BlockCodec.FastByteReader;
import dev.buildpali.core.logic.util.Lz4BlockCodec.FastByteWriter;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Pins that the LZ4 frame codec round-trips overlapping matches, stores random data raw, and rejects corrupt or cut frames.
 */
class Lz4BlockCodecTest {

    @Test
    void roundTripsEmptyAndTinyInputs() throws IOException {
        for (int len = 0; len <= 20; len++) {
            byte[] src = new byte[len];
            for (int i = 0; i < len; i++) {
                src[i] = (byte) (i * 17 + 3);
            }
            byte[] block = Lz4BlockCodec.compressBlock(src, 0, src.length);
            byte[] backBlock = Lz4BlockCodec.decompressBlock(block, 0, block.length, src.length);
            assertArrayEquals(src, backBlock, "block len=" + len);

            byte[] frame = Lz4BlockCodec.compressFrame(src, src.length);
            assertTrue(Lz4BlockCodec.isFrame(frame));
            byte[] backFrame = Lz4BlockCodec.decompressFrame(frame);
            assertArrayEquals(src, backFrame, "frame len=" + len);
        }
    }

    @Test
    void roundTripsOverlappingAndSingleByteRleMatches() throws IOException {
        byte[] same = new byte[8192];
        Arrays.fill(same, (byte) 0x5A);
        byte[] frameSame = Lz4BlockCodec.compressFrame(same, same.length);
        assertTrue(frameSame.length < 100, "RLE run should compress tightly: " + frameSame.length);
        assertArrayEquals(same, Lz4BlockCodec.decompressFrame(frameSame));

        // Period-3 overlapping match (< 4) and period-5 pattern
        byte[] pattern = new byte[12000];
        for (int i = 0; i < pattern.length; i++) {
            pattern[i] = (byte) ((i % 3) + 1);
        }
        byte[] compressed = Lz4BlockCodec.compressBlock(pattern, 0, pattern.length);
        assertTrue(compressed.length < 200);
        assertArrayEquals(pattern, Lz4BlockCodec.decompressBlock(compressed, 0, compressed.length, pattern.length));
    }

    @Test
    void fallsBackToRawCodecForIncompressibleRandomData() throws IOException {
        byte[] random = new byte[16384];
        new Random(42L).nextBytes(random);

        byte[] frame = Lz4BlockCodec.compressFrame(random, random.length);
        // Header is 9 bytes; incompressible payload must never expand beyond raw + 9 bytes
        assertEquals(random.length + 9, frame.length);
        assertEquals(0, frame[4]); // CODEC_NONE
        assertArrayEquals(random, Lz4BlockCodec.decompressFrame(frame));
    }

    @Test
    void rejectsCorruptFramesAndTruncatedBlocks() {
        byte[] garbage = new byte[]{1, 2, 3, 4, 5};
        assertFalse(Lz4BlockCodec.isFrame(garbage));
        assertThrows(IOException.class, () -> Lz4BlockCodec.decompressFrame(garbage));

        byte[] sample = "minecraft:stone_bricks minecraft:stone_bricks minecraft:stone_bricks".getBytes(StandardCharsets.UTF_8);
        byte[] valid = Lz4BlockCodec.compressFrame(sample, sample.length);
        byte[] truncated = Arrays.copyOf(valid, valid.length - 3);
        assertThrows(IOException.class, () -> Lz4BlockCodec.decompressFrame(truncated));
    }

    @Test
    void roundTripsVarIntsZigZagAndUtf8Strings() throws IOException {
        FastByteWriter w = new FastByteWriter(32);
        int[] ints = {0, 1, -1, 127, -128, 65535, -65536, Integer.MAX_VALUE, Integer.MIN_VALUE};
        for (int v : ints) {
            w.writeZigZagVarInt(v);
        }
        long[] longs = {0L, 1L, -1L, 1L << 38, -(1L << 38), Long.MAX_VALUE, Long.MIN_VALUE};
        for (long v : longs) {
            w.writeZigZagVarLong(v);
        }
        w.writeString("");
        w.writeString("minecraft:oak_stairs[facing=north,half=bottom]");
        w.writeString("한글 블록 이름 테스트");

        byte[] raw = Lz4BlockCodec.decompressFrame(w.toFramedBytes());
        FastByteReader r = new FastByteReader(raw);
        for (int expected : ints) {
            assertEquals(expected, r.readZigZagVarInt());
        }
        for (long expected : longs) {
            assertEquals(expected, r.readZigZagVarLong());
        }
        assertEquals("", r.readString());
        assertEquals("minecraft:oak_stairs[facing=north,half=bottom]", r.readString());
        assertEquals("한글 블록 이름 테스트", r.readString());
    }
}
