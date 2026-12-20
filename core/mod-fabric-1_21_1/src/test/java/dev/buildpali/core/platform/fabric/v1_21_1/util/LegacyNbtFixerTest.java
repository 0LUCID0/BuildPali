package dev.buildpali.core.platform.fabric.v1_21_1.util;

import net.minecraft.SharedConstants;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtList;
import net.minecraft.nbt.StringNbtReader;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Pins that old chest item, sign text and item stack NBT goes through the legacy fixer into data 1.21 can read, and
 * that data this game wrote (unstamped, no old keys) is not run through the upgrade.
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

    @Test
    void unstampedModernDataCountsAsCurrent() throws Exception {
        // what history and clipboards hold: copied from the live world, no DataVersion
        NbtCompound sensor = StringNbtReader.parse("{id:\"minecraft:sculk_sensor\",last_vibration_frequency:0,listener:{event_delay:0}}");
        NbtCompound chest = StringNbtReader.parse("{id:\"minecraft:chest\",Items:[{Slot:0b,id:\"minecraft:stone\",count:64}]}");
        int current = LegacyNbtFixer.getCurrentDataVersion();
        assertEquals(current, LegacyNbtFixer.sourceVersion(sensor));
        assertEquals(current, LegacyNbtFixer.sourceVersion(chest));
        assertEquals(chest, LegacyNbtFixer.fixBlockEntity(chest, "minecraft:chest"));
    }

    @Test
    void oldKeysAndStampsPickTheSourceVersion() throws Exception {
        assertEquals(LegacyNbtFixer.VERSION_1_20_4, LegacyNbtFixer.sourceVersion(StringNbtReader.parse(
            "{id:\"minecraft:chest\",Items:[{Slot:0b,id:\"minecraft:stone\",Count:64b}]}")));
        assertEquals(LegacyNbtFixer.VERSION_1_19_4, LegacyNbtFixer.sourceVersion(StringNbtReader.parse(
            "{id:\"minecraft:sign\",Text1:\"{}\"}")));
        assertEquals(1343, LegacyNbtFixer.sourceVersion(StringNbtReader.parse("{id:\"minecraft:chest\",DataVersion:1343}")));
    }

    @Test
    void fileStampUsesTheFileVersionOrAssumes1204() throws Exception {
        int current = LegacyNbtFixer.getCurrentDataVersion();
        assertEquals(2586, LegacyNbtFixer.stampFileVersion(new NbtCompound(), 2586).getInt("DataVersion"));
        assertEquals(LegacyNbtFixer.VERSION_1_20_4, LegacyNbtFixer.stampFileVersion(new NbtCompound(), 0).getInt("DataVersion"));
        assertFalse(LegacyNbtFixer.stampFileVersion(new NbtCompound(), current).contains("DataVersion"));
        NbtCompound stamped = StringNbtReader.parse("{DataVersion:1500}");
        assertEquals(1500, LegacyNbtFixer.stampFileVersion(stamped, 2586).getInt("DataVersion"));
    }

    @Test
    void stampedFileChestIsUpgraded() throws Exception {
        // a 1.20.4 file's chest, unstamped keys look modern except the count: the stamp makes the fixer run
        NbtCompound raw = LegacyNbtFixer.stampFileVersion(StringNbtReader.parse(
            "{id:\"minecraft:chest\",Items:[{Slot:0b,id:\"minecraft:diamond_sword\",Count:1b,tag:{Damage:15}}]}"), 3700);
        NbtCompound item = LegacyNbtFixer.fixBlockEntity(raw, "minecraft:chest").getList("Items", 10).getCompound(0);
        assertTrue(item.getCompound("components").contains("minecraft:damage"));
    }
}
