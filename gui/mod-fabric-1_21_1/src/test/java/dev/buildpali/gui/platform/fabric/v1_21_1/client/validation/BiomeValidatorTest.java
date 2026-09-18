package dev.buildpali.gui.platform.fabric.v1_21_1.client.validation;

import net.minecraft.SharedConstants;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("BiomeValidator Unit Tests")
class BiomeValidatorTest {

    @BeforeAll
    static void setUp() {
        try {
            SharedConstants.createGameVersion();
        } catch (Throwable ignored) {
        }
    }

    @Test
    @DisplayName("isValid: 유효한 shorthand 및 namespace 바이옴 ID 검증")
    void testIsValidValidInputs() {
        assertTrue(BiomeValidator.isValid("plains"));
        assertTrue(BiomeValidator.isValid("desert"));
        assertTrue(BiomeValidator.isValid("snowy_slopes"));
        assertTrue(BiomeValidator.isValid("minecraft:plains"));
        assertTrue(BiomeValidator.isValid("minecraft:cherry_grove"));
        assertTrue(BiomeValidator.isValid("bop:origin_valley"));
    }

    @Test
    @DisplayName("isValid: null, 빈 문자열, 비허용 특수문자 등 무효 입력 검증")
    void testIsValidInvalidInputs() {
        assertFalse(BiomeValidator.isValid(null));
        assertFalse(BiomeValidator.isValid(""));
        assertFalse(BiomeValidator.isValid("   "));
        assertFalse(BiomeValidator.isValid("plains!snow"));
        assertFalse(BiomeValidator.isValid("invalid namespace:plains"));
        assertFalse(BiomeValidator.isValid("minecraft:invalid path#"));
        assertFalse(BiomeValidator.isValid("minecraft:"));
        assertFalse(BiomeValidator.isValid(":plains"));
    }

    @Test
    @DisplayName("normalize: 네임스페이스 자동 보정 및 기본값 검증")
    void testNormalize() {
        assertEquals("minecraft:plains", BiomeValidator.normalize(null));
        assertEquals("minecraft:plains", BiomeValidator.normalize(""));
        assertEquals("minecraft:plains", BiomeValidator.normalize("   "));
        assertEquals("minecraft:plains", BiomeValidator.normalize("plains"));
        assertEquals("minecraft:desert", BiomeValidator.normalize("desert"));
        assertEquals("bop:coniferous_forest", BiomeValidator.normalize("bop:coniferous_forest"));
    }

    @Test
    @DisplayName("shortName and namespace: 분리 파싱 및 null 안전성 검증")
    void testShortNameAndNamespace() {
        assertEquals("plains", BiomeValidator.shortName("minecraft:plains"));
        assertEquals("desert", BiomeValidator.shortName("desert"));
        assertEquals("?", BiomeValidator.shortName(null));

        assertEquals("minecraft", BiomeValidator.namespace("minecraft:plains"));
        assertEquals("bop", BiomeValidator.namespace("bop:origin_valley"));
        assertEquals("minecraft", BiomeValidator.namespace("plains"));
        assertEquals("minecraft", BiomeValidator.namespace(null));
    }
}
