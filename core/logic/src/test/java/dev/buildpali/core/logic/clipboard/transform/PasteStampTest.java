package dev.buildpali.core.logic.clipboard.transform;

import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.api.world.impl.SimpleBlock;
import dev.buildpali.core.logic.brush.ClipboardBrush;
import dev.buildpali.core.logic.command.EditorOpLine;
import dev.buildpali.core.logic.edit.terrain.GroundColumn;
import org.junit.jupiter.api.Test;

import java.util.HashSet;

import static org.junit.jupiter.api.Assertions.*;

/** Checks first contact, support materials, repeatable stamp choices and the editor's paste packet. */
class PasteStampTest {
    @Test void firstContactUsesOccupiedColumnsAndTheirOwnFloorHeights() {
        PasteStamp.Floor floor = new PasteStamp.Floor();
        floor.include(0, 0, 0);
        floor.include(2, 3, 0);
        floor.include(2, 1, 0);
        floor.include(3, 0, 0);
        SimpleBlock sand = new SimpleBlock("minecraft:sand");
        SimpleBlock rock = new SimpleBlock("minecraft:stone");
        GroundColumn.Blocks world = (x, y, z) -> {
            if (x == 13) return null;
            if (x == 11 || x == 10 && y <= 6) return rock;
            if (y <= 3) return sand;
            return new SimpleBlock(y == 8 ? "minecraft:short_grass" : "minecraft:water");
        };
        for (int aim : new int[]{2, 10}) {
            PasteStamp.Landing hit = floor.land(BlockPos3i.of(10, aim, 4), world, 0, 12, true);
            assertEquals(BlockPos3i.of(10, 7, 4), hit.corner());
            assertFalse(hit.clears(2, 0, 0));
            assertTrue(hit.clears(2, 2, 0));
            assertEquals(1, hit.supports().size());
            PasteStamp.Support gap = hit.supports().get(0);
            assertEquals(2, gap.x());
            assertEquals(0, gap.z());
            assertEquals(4, gap.from());
            assertEquals(8, gap.until());
            assertSame(sand, gap.material());
            assertTrue(floor.land(BlockPos3i.of(10, aim, 4), world, 0, 12, false).supports().isEmpty());
        }
        assertNull(floor.land(BlockPos3i.ORIGIN, (x, y, z) -> null, 0, 12, true));
    }

    @Test void partialSampleTurnsInsideTheFullCopy() {
        PasteStamp.Box box = new PasteStamp.Box(BlockPos3i.of(3, 4, 8), BlockPos3i.of(9, 6, 12));
        PasteStamp.Layout layout = new PasteStamp.Layout(box, new PasteStamp(false, false, true, true, 2));
        // The only received cell is one east and two south of the minimum, not a one-cell clipboard.
        assertEquals(BlockPos3i.of(2, 1, 5), layout.position(4, 5, 10));
        assertEquals(BlockPos3i.of(4, 5, 10), new PasteStamp.Layout(box, PasteStamp.NONE).position(4, 5, 10));
    }

    @Test void missingColumnsStillSetFirstContactAfterRotation() {
        PasteStamp.Box box = new PasteStamp.Box(BlockPos3i.of(3, 4, 8), BlockPos3i.of(9, 6, 12));
        int[] heights = box.newHeights();
        box.include(heights, 4, 5, 10);
        box.include(heights, 9, 6, 12);
        box.include(heights, 9, 4, 12);
        PasteStamp.Floor floor = new PasteStamp.Layout(box, new PasteStamp(true, true, true, true, 2)).floor(heights);
        SimpleBlock stone = new SimpleBlock("minecraft:stone");
        PasteStamp.Landing hit = floor.land(BlockPos3i.of(10, 20, 30), (x, y, z) ->
            y <= (x == 10 && z == 30 ? 9 : x == 12 && z == 35 ? 4 : 15) ? stone : null, 0, 30, true);
        assertEquals(10, hit.corner().getY());
        assertEquals(1, hit.supports().size());
        assertEquals(5, hit.supports().get(0).from());
        assertEquals(11, hit.supports().get(0).until());
        assertEquals(65536, new PasteStamp.Box(BlockPos3i.ORIGIN, BlockPos3i.of(255, 0, 255)).newHeights().length);
        assertNull(new PasteStamp.Box(BlockPos3i.ORIGIN, BlockPos3i.of(256, 0, 255)).newHeights());
    }

    @Test void stampSequenceAndPacketAreReproducible() {
        PasteStamp stamp = new PasteStamp(true, true, true, true, 2);
        assertEquals(ClipboardTransform.Rotation.CW_90, stamp.rotation());
        assertEquals(ClipboardTransform.FlipAxis.Z, stamp.flip());
        HashSet<ClipboardTransform.Rotation> turns = new HashSet<ClipboardTransform.Rotation>();
        HashSet<ClipboardTransform.FlipAxis> flips = new HashSet<ClipboardTransform.FlipAxis>();
        for (int i = 0; i < 64; i++) {
            PasteStamp dab = stamp.dab(i);
            assertEquals(dab, new PasteStamp(true, true, true, true, 2).dab(i));
            turns.add(dab.rotation());
            flips.add(dab.flip());
        }
        ClipboardBrush brush = new ClipboardBrush(null, "test");
        brush.setStamp(stamp);
        assertEquals(stamp, brush.nextStamp());
        ClipboardBrush copied = (ClipboardBrush) brush.copy();
        assertEquals(stamp.dab(1), copied.nextStamp());
        assertEquals(stamp.dab(1), brush.nextStamp());
        assertNotEquals(stamp, brush.nextStamp());
        assertEquals(4, turns.size());
        assertEquals(3, flips.size());
        assertEquals("clipboard paste at=1,2,3 held=true ground=true fillgap=true randomrotate=true randomflip=true seed=2",
            EditorOpLine.of("paste_at", stamp.options(), "", "", 1, 1, BlockPos3i.of(1, 2, 3)));
        assertEquals("", new PasteStamp(false, true, false, false, 2).options());
        assertEquals(ClipboardTransform.Rotation.NONE, PasteStamp.NONE.rotation());
        assertNull(PasteStamp.NONE.flip());
    }
}
