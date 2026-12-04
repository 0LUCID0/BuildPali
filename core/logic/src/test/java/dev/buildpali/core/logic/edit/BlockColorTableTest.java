package dev.buildpali.core.logic.edit;

import dev.buildpali.core.logic.texture.SideKinds;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Pins the block colour table's text form and that a resource-pack table sent by one player recolours only their picks.
 */
class BlockColorTableTest {

    private static final String P = "player-1";

    @AfterEach
    void forgetPlayer() {
        BlockColorTable.forget(P);
    }

    @Test
    void readsAndWritesTheTextForm() {
        String text = "# comment\nminecraft:stone 7E7E7E 7E7E7E 7E7E7E\n\nminecraft:grass_block 486E3E 7E6443 -\n";
        BlockColorTable t = BlockColorTable.parse(text);
        assertEquals(2, t.size());
        assertEquals(0x486E3E, t.top("minecraft:grass_block"));
        assertEquals(0x7E6443, t.face("minecraft:grass_block", BlockColorTable.SIDE));
        assertEquals(-1, t.face("minecraft:grass_block", BlockColorTable.BOTTOM));
        assertEquals(-1, t.top("minecraft:dirt"));
        assertEquals("minecraft:grass_block 486E3E 7E6443 -\nminecraft:stone 7E7E7E 7E7E7E 7E7E7E\n", t.format());
        assertEquals(t.format(), BlockColorTable.parse(t.format()).format());
    }

    @Test
    void keepsHowTheSidesRelate() {
        BlockColorTable t = BlockColorTable.parse("minecraft:furnace 727272 6D6C6C 727272 F\nminecraft:stone 7E7E7E 7E7E7E 7E7E7E\n"
            + "minecraft:odd 7E7E7E 7E7E7E 7E7E7E X\n");
        assertEquals(2, t.size(), "an unknown kind letter skips the line");
        assertEquals(SideKinds.Kind.FRONT, t.sideKind("minecraft:furnace"));
        assertNull(t.sideKind("minecraft:stone"), "an old four-column line says nothing about its sides");
        assertEquals("minecraft:furnace 727272 6D6C6C 727272 F\nminecraft:stone 7E7E7E 7E7E7E 7E7E7E\n", t.format());
        Map<String, int[]> m = new HashMap<String, int[]>();
        m.put("minecraft:x", new int[]{1, 2, 3, SideKinds.Kind.TURNED.ordinal()});
        assertEquals("minecraft:x 000001 000002 000003 T\n", BlockColorTable.of(m).format());
    }

    @Test
    void keepsTheContrast() {
        BlockColorTable t = BlockColorTable.parse("minecraft:stone_bricks 7C7C7C 7C7C7C 7C7C7C S 5.2\n"
            + "minecraft:modded 101010 101010 101010 - 0.3\nminecraft:stone 7E7E7E 7E7E7E 7E7E7E\n"
            + "minecraft:bad 101010 101010 101010 S x\n");
        assertEquals(3, t.size(), "an unreadable contrast skips the line");
        assertEquals(5.2, t.contrast("minecraft:stone_bricks"), 1e-9);
        assertEquals(0.3, t.contrast("minecraft:modded"), 1e-9);
        assertNull(t.sideKind("minecraft:modded"));
        assertEquals(-1, t.contrast("minecraft:stone"), 1e-9);
        assertEquals(t.format(), BlockColorTable.parse(t.format()).format(), "written as read");
        assertTrue(t.format().contains("minecraft:modded 101010 101010 101010 - 0.3\n"));
    }

    @Test
    void skipsLinesItCannotRead() {
        BlockColorTable t = BlockColorTable.parse("stone 7E7E7E 7E7E7E 7E7E7E\nminecraft:a 7E7E7E 7E7E7E\n"
            + "minecraft:b XYZXYZ 000000 000000\nminecraft:c 1234567 000000 000000\nminecraft:ok 010203 040506 070809\n");
        assertEquals(1, t.size(), t.format());
        assertEquals(0x010203, t.top("minecraft:ok"));
    }

    @Test
    void theShippedTableHasEveryPictureBlock() {
        BlockColorTable v = BlockColorTable.vanilla();
        assertTrue(v.size() > 300, "blocks: " + v.size());
        assertEquals(49, ImagePalette.colors().size(), "every concrete, wool and terracotta has a colour");
        assertEquals(v.top("minecraft:stone"), PlatformBlockInfo.get().colorOf("stone"));
        // a grass block's side is dirt under a green fringe: not its green top
        assertNotEquals(v.top("minecraft:grass_block"), v.face("minecraft:grass_block", BlockColorTable.SIDE));
    }

    @Test
    void aPlayersTableArrivesInPiecesAndReplacesTheirs() {
        assertSame(BlockColorTable.vanilla(), BlockColorTable.forPlayer(P));
        BlockColorTable.receive(P, false, true, "minecraft:red_wool 0000FF 0000FF 0000FF\n");
        assertFalse(BlockColorTable.hasPlayerTable(P), "a piece without its start is dropped");
        BlockColorTable.receive(P, true, false, "minecraft:red_wool 0000FF 0000FF 0000FF\nminecraft:blue_");
        assertFalse(BlockColorTable.hasPlayerTable(P), "not until the last piece");
        BlockColorTable.receive(P, false, true, "wool FF0000 FF0000 FF0000\n");
        assertTrue(BlockColorTable.hasPlayerTable(P));
        assertEquals(0x0000FF, BlockColorTable.forPlayer(P).top("minecraft:red_wool"));
        assertEquals(0xFF0000, BlockColorTable.forPlayer(P).top("minecraft:blue_wool"), "a line split over two pieces");
        assertSame(BlockColorTable.vanilla(), BlockColorTable.forPlayer("someone-else"));
        BlockColorTable.forget(P);
        assertSame(BlockColorTable.vanilla(), BlockColorTable.forPlayer(P));
    }

    @Test
    void anOversizedTableIsDropped() {
        StringBuilder big = new StringBuilder();
        while (big.length() <= BlockColorTable.MAX_TEXT) big.append("minecraft:stone 7E7E7E 7E7E7E 7E7E7E\n");
        BlockColorTable.receive(P, true, true, big.toString());
        assertFalse(BlockColorTable.hasPlayerTable(P));
    }

    @Test
    void picturesAndColourPatternsPickFromThePlayersTable() {
        // the control: with the default colours, blue picks a blue block
        assertTrue(ImagePalette.nearest(0, 0, 255, P).contains("blue"));
        assertTrue(BlockColors.nearest(0x0000FF, null, P).contains("blue"));
        // a pack that draws red wool blue (and blue wool red)
        Map<String, int[]> faces = new HashMap<String, int[]>();
        for (String id : BlockColorTable.vanilla().ids()) {
            faces.put(id, new int[]{BlockColorTable.vanilla().top(id), -1, -1});
        }
        faces.put("minecraft:red_wool", new int[]{0x0000FF, 0x0000FF, 0x0000FF});
        faces.put("minecraft:blue_wool", new int[]{0xFF0000, 0xFF0000, 0xFF0000});
        BlockColorTable.receive(P, true, true, BlockColorTable.of(faces).format());
        assertEquals("minecraft:red_wool", ImagePalette.nearest(0, 0, 255, P));
        assertEquals("minecraft:red_wool", BlockColors.nearest(0x0000FF, null, P));
        assertEquals(0x0000FF, PlatformBlockInfo.get().colorOf("red_wool", P));
        // other players keep the default colours
        assertTrue(ImagePalette.nearest(0, 0, 255, "someone-else").contains("blue"));
        assertEquals(BlockColorTable.vanilla().top("minecraft:red_wool"), PlatformBlockInfo.get().colorOf("red_wool", "someone-else"));
    }
}
