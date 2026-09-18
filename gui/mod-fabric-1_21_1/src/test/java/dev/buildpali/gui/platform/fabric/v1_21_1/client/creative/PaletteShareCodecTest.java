package dev.buildpali.gui.platform.fabric.v1_21_1.client.creative;

import net.minecraft.SharedConstants;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("PaletteShareCodec Unit Tests")
class PaletteShareCodecTest {

    @BeforeAll
    static void setUp() {
        try {
            SharedConstants.createGameVersion();
        } catch (Throwable ignored) {
        }
    }

    @Test
    @DisplayName("encode: null 또는 빈 리스트 입력 시 빈 문자열 반환")
    void testEncodeEmpty() {
        assertEquals("", PaletteShareCodec.encode(null));
        assertEquals("", PaletteShareCodec.encode(Collections.emptyList()));
        assertEquals("", PaletteShareCodec.encodeCompressed(null));
        assertEquals("", PaletteShareCodec.encodeCompressed(Collections.emptyList()));
        assertEquals("", PaletteShareCodec.encodeItemStacks(null));
        assertEquals("", PaletteShareCodec.encodeCollection(null));
    }

    @Test
    @DisplayName("isValidCode: 형식 및 Base64 무결성 검증")
    void testIsValidCode() {
        assertFalse(PaletteShareCodec.isValidCode(null));
        assertFalse(PaletteShareCodec.isValidCode(""));
        assertFalse(PaletteShareCodec.isValidCode("   "));
        assertFalse(PaletteShareCodec.isValidCode("INVALID:code"));
        assertFalse(PaletteShareCodec.isValidCode("BPPAL:@@@not_base64@@@"));

        // 유효한 기본 Base64 코드
        String dummyBase64 = java.util.Base64.getEncoder().encodeToString("{\"version\":\"v1\",\"blocks\":[]}".getBytes());
        assertTrue(PaletteShareCodec.isValidCode("BPPAL:" + dummyBase64));

        // 유효한 압축 Base64 코드
        String dummyCompBase64 = java.util.Base64.getEncoder().encodeToString("{\"v\":\"v1\",\"d\":[],\"i\":[]}".getBytes());
        assertTrue(PaletteShareCodec.isValidCode("BPPALC:" + dummyCompBase64));
    }

    @Test
    @DisplayName("decode: 잘못되거나 손상된 코드 디코딩 시 안전하게 빈 리스트 반환")
    void testDecodeCorrupt() {
        assertTrue(PaletteShareCodec.decode(null).isEmpty());
        assertTrue(PaletteShareCodec.decode("").isEmpty());
        assertTrue(PaletteShareCodec.decode("BPPAL:").isEmpty());
        assertTrue(PaletteShareCodec.decode("INVALID:not_bppal").isEmpty());
        assertTrue(PaletteShareCodec.decode("BPPAL:invalid_base64_payload").isEmpty());

        assertTrue(PaletteShareCodec.decodeCompressed(null).isEmpty());
        assertTrue(PaletteShareCodec.decodeCompressed("").isEmpty());
        assertTrue(PaletteShareCodec.decodeCompressed("BPPALC:not_valid_json").isEmpty());

        assertTrue(PaletteShareCodec.decodeAuto(null).isEmpty());
        assertTrue(PaletteShareCodec.decodeAuto("").isEmpty());
        assertTrue(PaletteShareCodec.decodeAuto("RANDOM").isEmpty());
    }

    @Test
    @DisplayName("decode: 알 수 없는 블록 ID가 포함된 JSON도 안전하게 무시")
    void testDecodeUnknownBlocks() {
        String json = "{\"version\":\"v1\",\"blocks\":[\"nonexistent:block_foo\",\"another:bogus\"]}";
        String base64 = java.util.Base64.getEncoder().encodeToString(json.getBytes());
        List<?> blocks = PaletteShareCodec.decode("BPPAL:" + base64);
        assertNotNull(blocks);
    }
}
