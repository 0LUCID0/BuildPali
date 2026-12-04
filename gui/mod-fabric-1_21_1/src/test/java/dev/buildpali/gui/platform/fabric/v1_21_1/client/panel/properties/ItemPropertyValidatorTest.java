package dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.properties;

import net.minecraft.SharedConstants;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Checks validation of item display names, lore, NBT, count and durability before an item edit is sent.
 */
@DisplayName("ItemPropertyValidator Unit Tests")
class ItemPropertyValidatorTest {

    @BeforeAll
    static void setUp() {
        try {
            SharedConstants.createGameVersion();
        } catch (Throwable ignored) {
        }
    }

    @Test
    @DisplayName("validateDisplayName: 100자 이하 및 null 검증")
    void testValidateDisplayName() {
        assertTrue(ItemPropertyValidator.validateDisplayName("Excalibur"));
        assertTrue(ItemPropertyValidator.validateDisplayName(""));
        assertTrue(ItemPropertyValidator.validateDisplayName("a".repeat(100)));
        assertFalse(ItemPropertyValidator.validateDisplayName("a".repeat(101)));
        assertFalse(ItemPropertyValidator.validateDisplayName(null));
    }

    @Test
    @DisplayName("validateLore: 20줄 이하 및 각 줄 100자 이하 검증")
    void testValidateLore() {
        assertFalse(ItemPropertyValidator.validateLore(null));

        List<String> validLore = List.of("Line 1", "Line 2", "Legendary Sword");
        assertTrue(ItemPropertyValidator.validateLore(validLore));

        List<String> tooManyLines = new ArrayList<>();
        for (int i = 0; i < 21; i++) {
            tooManyLines.add("Line " + i);
        }
        assertFalse(ItemPropertyValidator.validateLore(tooManyLines));

        List<String> tooLongLine = List.of("Normal", "a".repeat(101));
        assertFalse(ItemPropertyValidator.validateLore(tooLongLine));
    }

    @Test
    @DisplayName("validateNbt: 빈 문자열, 빈 복합 태그, 유효/무효 SNBT 검증")
    void testValidateNbt() {
        assertTrue(ItemPropertyValidator.validateNbt(null));
        assertTrue(ItemPropertyValidator.validateNbt(""));
        assertTrue(ItemPropertyValidator.validateNbt("{}"));
        assertTrue(ItemPropertyValidator.validateNbt("{CustomModelData:123,display:{Name:'\"Custom\"'}}"));

        assertFalse(ItemPropertyValidator.validateNbt("{invalid_json_or_nbt:"));
        assertFalse(ItemPropertyValidator.validateNbt("not a bracket"));
    }

    @Test
    @DisplayName("validateCount and validateDurability: null 안전성 검증")
    void testCountAndDurabilityEdgeCases() {
        assertFalse(ItemPropertyValidator.validateCount(null, null));
        assertFalse(ItemPropertyValidator.validateCount("10", null));
        assertFalse(ItemPropertyValidator.validateCount("not_a_number", null));
        assertFalse(ItemPropertyValidator.validateCount("-5", null));

        assertFalse(ItemPropertyValidator.validateDurability(null, null));
        assertFalse(ItemPropertyValidator.validateDurability("100", null));
        assertFalse(ItemPropertyValidator.validateDurability("abc", null));
    }
}
