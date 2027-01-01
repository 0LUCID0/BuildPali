package dev.buildpali.io.platform.fabric.v1_21_1.format;

import dev.buildpali.api.clipboard.Clipboard;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.clipboard.ClipboardEntity;
import dev.buildpali.core.logic.clipboard.ClipboardImpl;
import dev.buildpali.core.logic.clipboard.StoredClipboardData;
import net.minecraft.Bootstrap;
import net.minecraft.SharedConstants;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.StringNbtReader;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** Pins where each schematic format counts its entities and its copy point from, and that they lose their old identity on the way in. */
class SchematicEntitiesTest {

    private static final String STAND = "id:\"minecraft:armor_stand\",UUID:[I;1,2,3,4],NoGravity:1b";

    @BeforeAll
    static void setUp() {
        SharedConstants.createGameVersion();
        Bootstrap.initialize();
    }

    private static ClipboardEntity only(Clipboard c) {
        List<ClipboardEntity> all = ((ClipboardImpl) c).entities();
        assertEquals(1, all.size());
        return all.get(0);
    }

    private static void standsAt(double x, double y, double z, ClipboardEntity e) {
        assertArrayEquals(new double[]{x, y, z}, new double[]{e.x, e.y, e.z}, 1e-9);
        NbtCompound data = (NbtCompound) e.data;
        assertEquals("minecraft:armor_stand", data.getString("id"));
        assertTrue(data.getBoolean("NoGravity"));
        assertFalse(data.contains("UUID"), "a paste is a new entity");
        assertTrue(e.fromFile);
    }

    private static NbtCompound sponge(int version, String offset, String entity) throws Exception {
        String blocks = "Palette:{\"minecraft:stone\":0},";
        return StringNbtReader.parse("{Version:" + version + ",DataVersion:3955,Width:2s,Height:1s,Length:1s," + offset
            + (version == 3 ? "Blocks:{" + blocks + "Data:[B;0b,0b]}," : blocks + "BlockData:[B;0b,0b],")
            + "Entities:[" + entity + "]}");
    }

    @Test
    void spongeCountsFromTheCorner() throws Exception {
        standsAt(1.5, 1, 0.5, only(SpongeSchemIO.read(sponge(3, "Offset:[I;5,6,7],",
            "{Pos:[1.5d,1d,0.5d],Id:\"minecraft:armor_stand\",Data:{" + STAND + "}}"))));
        standsAt(1.5, 1, 0.5, only(SpongeSchemIO.read(sponge(2, "Offset:[I;5,6,7],",
            "{Pos:[1.5d,1d,0.5d],Id:\"minecraft:armor_stand\",Extra:{" + STAND + "}}"))));
    }

    @Test
    void aWriterThatKeptWorldPlacesIsReadThroughTheOffset() throws Exception {
        standsAt(1.5, 1, 0.5, only(SpongeSchemIO.read(sponge(2, "Offset:[I;100,64,-200],",
            "{Pos:[101.5d,65d,-199.5d],Id:\"minecraft:armor_stand\"," + STAND + "}"))));
    }

    @Test
    void anUnknownTypeAndOneFarOutsideAreLeftOut() throws Exception {
        ClipboardImpl c = (ClipboardImpl) SpongeSchemIO.read(sponge(3, "", "{Pos:[1d,0d,0d],Id:\"nomod:thing\",Data:{}},"
            + "{Pos:[90d,0d,0d],Id:\"minecraft:armor_stand\",Data:{}}"));
        assertTrue(c.entities().isEmpty());
    }

    @Test
    void spongeRoundTrip() throws Exception {
        Clipboard first = SpongeSchemIO.read(sponge(3, "", "{Pos:[1.5d,1d,0.5d],Id:\"minecraft:armor_stand\",Data:{" + STAND + "}}"));
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        new SpongeSchemIO().write(new StoredClipboardData("x", first), out);
        standsAt(1.5, 1, 0.5, only(new SpongeSchemIO().read(new ByteArrayInputStream(out.toByteArray())).getClipboard()));
    }

    @Test
    void theCopyPointIsTheOffsetTurnedAround() throws Exception {
        assertEquals(BlockPos3i.of(-5, -6, -7), SpongeSchemIO.read(sponge(3, "Offset:[I;5,6,7],", "")).getCopyPoint());
        assertNull(SpongeSchemIO.read(sponge(2, "Offset:[I;100,64,-200],", "")).getCopyPoint(), "a world place");
        assertEquals(BlockPos3i.of(1, 0, -2), SpongeSchemIO.read(sponge(2,
            "Offset:[I;100,64,-200],Metadata:{WEOffsetX:-1,WEOffsetY:0,WEOffsetZ:2},", "")).getCopyPoint());
    }

    @Test
    void theCopyPointSurvivesTheRoundTrip() throws Exception {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        new SpongeSchemIO().write(new StoredClipboardData("x", SpongeSchemIO.read(sponge(3, "Offset:[I;5,6,7],", ""))), out);
        assertEquals(BlockPos3i.of(-5, -6, -7),
            new SpongeSchemIO().read(new ByteArrayInputStream(out.toByteArray())).getClipboard().getCopyPoint());
    }

    @Test
    void litematicCountsFromTheRegionsPosition() throws Exception {
        // the region runs from (0, 0, 0) towards -x: its lowest corner is (-1, 0, 0)
        NbtCompound root = StringNbtReader.parse("{MinecraftDataVersion:3955,Regions:{a:{Position:{x:0,y:0,z:0},Size:{x:-2,y:1,z:1},"
            + "BlockStatePalette:[{Name:\"minecraft:air\"},{Name:\"minecraft:stone\"}],BlockStates:[L;5L],"
            + "Entities:[{" + STAND + ",Pos:[-0.5d,1d,0.5d]}]}}}");
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        NbtIo.writeCompressed(root, out);
        standsAt(0.5, 1, 0.5, only(new LitematicIO().read(new ByteArrayInputStream(out.toByteArray())).getClipboard()));
    }
}
