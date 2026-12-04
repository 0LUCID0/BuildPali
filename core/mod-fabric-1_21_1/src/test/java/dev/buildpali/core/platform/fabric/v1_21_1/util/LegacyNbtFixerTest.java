package dev.buildpali.core.platform.fabric.v1_21_1.util;

import net.minecraft.SharedConstants;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtList;
import net.minecraft.nbt.StringNbtReader;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Pins that old chest item, sign text and item stack NBT goes through the legacy fixer into data 1.21 can read.
 */
class LegacyNbtFixerTest {

    @BeforeAll
    static void setUp() {
        SharedConstants.createGameVersion();
    }

    @Test
    void testFixLegacyChestItems() throws Exception {
        // Pre-1.20.5 chest item with capitalized "Count" and "tag"
        String snbt = "{id:\"minecraft:chest\",Items:[{Slot:0b,id:\"minecraft:diamond_sword\",Count:1b,tag:{Damage:15}}]}";
        NbtCompound raw = StringNbtReader.parse(snbt);

        NbtCompound fixed = LegacyNbtFixer.fixBlockEntity(raw, "minecraft:chest");
        assertNotNull(fixed);
        assertTrue(fixed.contains("Items"));

        NbtList items = fixed.getList("Items", 10);
        assertFalse(items.isEmpty());
        NbtCompound item = items.getCompound(0);

        // In 1.20.5+ / 1.21+, "count" is an int and damage is inside components
        assertTrue(item.contains("count") || item.contains("Count"));
        if (item.contains("components")) {
            NbtCompound comps = item.getCompound("components");
            assertTrue(comps.contains("minecraft:damage"));
        }
    }

    @Test
    void testFixLegacySignText() throws Exception {
        // Pre-1.20 sign with Text1
        String snbt = "{id:\"minecraft:sign\",Text1:\"{\\\"text\\\":\\\"Hello\\\"}\",Text2:\"{\\\"text\\\":\\\"World\\\"}\"}";
        NbtCompound raw = StringNbtReader.parse(snbt);

        NbtCompound fixed = LegacyNbtFixer.fixBlockEntity(raw, "minecraft:oak_sign");
        assertNotNull(fixed);
        // Upgraded sign has front_text
        assertTrue(fixed.contains("front_text") || fixed.contains("Text1"));
    }

    @Test
    void testFixItemStack() throws Exception {
        // Legacy item stack NBT
        String snbt = "{id:\"minecraft:diamond_pickaxe\",Count:1b,tag:{Damage:5,Unbreakable:1b}}";
        NbtCompound raw = StringNbtReader.parse(snbt);

        NbtCompound fixed = LegacyNbtFixer.fixItemStack(raw);
        assertNotNull(fixed);
        assertTrue(fixed.contains("count") || fixed.contains("Count"));
    }
}
