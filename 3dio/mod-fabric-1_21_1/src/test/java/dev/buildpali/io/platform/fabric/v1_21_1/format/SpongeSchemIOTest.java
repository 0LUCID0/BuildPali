package dev.buildpali.io.platform.fabric.v1_21_1.format;

import dev.buildpali.api.clipboard.Clipboard;
import net.minecraft.SharedConstants;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtList;
import net.minecraft.nbt.StringNbtReader;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** Pins that block-entity data read from a schematic carries the file's data version, and none when it is current. */
class SpongeSchemIOTest {

    @BeforeAll
    static void setUp() {
        SharedConstants.createGameVersion();
    }

    private static NbtCompound chestSchematic(Integer dataVersion) throws Exception {
        NbtCompound schem = StringNbtReader.parse("{Version:2,Width:1s,Height:1s,Length:1s,"
            + "Palette:{\"minecraft:chest\":0},BlockData:[B;0b],"
            + "BlockEntities:[{Pos:[I;0,0,0],Id:\"minecraft:chest\",Items:[{Slot:0b,id:\"minecraft:stone\",Count:5b}]}]}");
        if (dataVersion != null) schem.putInt("DataVersion", dataVersion);
        return schem;
    }

    private static NbtCompound chestData(Clipboard clipboard) {
        String snbt = clipboard.streamBlocks().findFirst().orElseThrow().block().getDataKey();
        try {
            return StringNbtReader.parse(snbt);
        } catch (Exception e) {
            throw new AssertionError(snbt, e);
        }
    }

    @Test
    void blockEntitiesCarryTheFileVersion() throws Exception {
        assertEquals(3700, chestData(SpongeSchemIO.read(chestSchematic(3700))).getInt("DataVersion"));
    }

    @Test
    void aFileWithoutVersionCountsAs1204() throws Exception {
        assertEquals(3837, chestData(SpongeSchemIO.read(chestSchematic(null))).getInt("DataVersion"));
    }

    @Test
    void aCurrentFileLeavesTheDataUnstamped() throws Exception {
        int current = SharedConstants.getGameVersion().getSaveVersion().getId();
        assertFalse(chestData(SpongeSchemIO.read(chestSchematic(current))).contains("DataVersion"));
    }
}
