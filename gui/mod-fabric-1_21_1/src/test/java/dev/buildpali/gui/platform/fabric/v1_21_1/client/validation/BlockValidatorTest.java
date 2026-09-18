package dev.buildpali.gui.platform.fabric.v1_21_1.client.validation;

import net.minecraft.SharedConstants;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("BlockValidator Unit Tests")
class BlockValidatorTest {

    @BeforeAll
    static void setUp() {
        try {
            SharedConstants.createGameVersion();
        } catch (Throwable ignored) {
        }
    }

    @Test
    @DisplayName("isValid: 유효한 shorthand 및 namespace 블록 ID 검증")
    void testIsValidValidInputs() {
        assertTrue(BlockValidator.isValid("stone"));
        assertTrue(BlockValidator.isValid("oak_planks"));
        assertTrue(BlockValidator.isValid("deepslate_tile_wall"));
        assertTrue(BlockValidator.isValid("minecraft:stone"));
        assertTrue(BlockValidator.isValid("minecraft:dirt"));
        assertTrue(BlockValidator.isValid("create:andesite_casing"));
    }

    @Test
    @DisplayName("isValid: null, 빈 문자열, 특수문자 등 무효 입력 검증")
    void testIsValidInvalidInputs() {
        assertFalse(BlockValidator.isValid(null));
        assertFalse(BlockValidator.isValid(""));
        assertFalse(BlockValidator.isValid("   "));
        assertFalse(BlockValidator.isValid("stone!slab"));
        assertFalse(BlockValidator.isValid("invalid namespace:stone"));
        assertFalse(BlockValidator.isValid("minecraft:stone#state"));
        assertFalse(BlockValidator.isValid("minecraft:"));
        assertFalse(BlockValidator.isValid(":stone"));
    }

    @Test
    @DisplayName("normalize: 네임스페이스 자동 보정 및 기본값 검증")
    void testNormalize() {
        assertEquals("minecraft:stone", BlockValidator.normalize(null));
        assertEquals("minecraft:stone", BlockValidator.normalize(""));
        assertEquals("minecraft:stone", BlockValidator.normalize("   "));
        assertEquals("minecraft:stone", BlockValidator.normalize("stone"));
        assertEquals("minecraft:dirt", BlockValidator.normalize("dirt"));
        assertEquals("custom:special_block", BlockValidator.normalize("custom:special_block"));
    }

    @Test
    @DisplayName("shortName: short name 추출 및 null 안전성 검증")
    void testShortName() {
        assertEquals("stone", BlockValidator.shortName("minecraft:stone"));
        assertEquals("dirt", BlockValidator.shortName("dirt"));
        assertEquals("gear", BlockValidator.shortName("create:gear"));
        assertEquals("?", BlockValidator.shortName(null));
    }
}
