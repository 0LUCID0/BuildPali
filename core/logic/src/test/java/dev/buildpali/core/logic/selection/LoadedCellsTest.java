package dev.buildpali.core.logic.selection;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Looking at a large, mostly empty selection reads what is there and nothing else. */
class LoadedCellsTest {

    private int read;
    private final List<String> found = new ArrayList<>();

    private static Set<String> blocks(String... at) {
        return new HashSet<>(Arrays.asList(at));
    }

    /** A world with the chunks x 0..loadedTo loaded and a block at each of {@code blocks} ("x,y,z"). */
    private LoadedCells.Chunks<Boolean> world(int loadedTo, Set<String> blocks) {
        return (cx, cz) -> cx < 0 || cx > loadedTo ? null : new LoadedCells.Chunk<Boolean>() {
            @Override
            public boolean isEmpty(int sy) {
                return blocks.stream().map(b -> b.split(",")).noneMatch(b -> Integer.parseInt(b[0]) >> 4 == cx
                    && Integer.parseInt(b[1]) >> 4 == sy && Integer.parseInt(b[2]) >> 4 == cz);
            }

            @Override
            public Boolean at(int x, int y, int z) {
                read++;
                return blocks.contains(x + "," + y + "," + z);
            }
        };
    }

    private boolean look(int[] max, int cap, LoadedCells.Chunks<Boolean> world, int room) {
        return LoadedCells.each(new int[]{0, -64, 0}, max, 20, 20, cap, world, (x, y, z, solid) -> {
            if (solid) found.add(x + "," + y + "," + z);
            return found.size() < room;
        });
    }

    @Test
    void aBlockFarIntoAHundredMillionEmptyCellsIsFoundByReadingOneSection() {
        assertTrue(look(new int[]{511, 319, 511}, 1_000_000, world(40, blocks("500,300,500")), 5000));
        assertEquals(Arrays.asList("500,300,500"), found);
        assertEquals(4096, read);
    }

    @Test
    void whatIsNotLoadedIsLeftOutAndSaid() {
        assertFalse(look(new int[]{511, 319, 511}, 1_000_000, world(10, blocks("5,0,5", "500,0,5")), 5000));
        assertEquals(Arrays.asList("5,0,5"), found);
    }

    @Test
    void neverMoreCellsThanTheCap() {
        assertFalse(look(new int[]{511, 319, 511}, 10_000, world(40, blocks("1,0,1", "20,0,1", "40,0,1")), 5000));
        assertTrue(read <= 10_000, "read " + read);
        assertFalse(found.isEmpty());
    }

    @Test
    void aTakerThatIsFullStopsIt() {
        assertFalse(look(new int[]{511, 319, 511}, 1_000_000, world(40, blocks("1,0,1", "2,0,1")), 1));
        assertEquals(1, found.size());
    }

    @Test
    void theEdgesOfTheBoxAreItsOwn() {
        assertTrue(look(new int[]{15, 16, 15}, 1_000_000, world(40, blocks("15,16,15", "15,17,15")), 5000));
        assertEquals(Arrays.asList("15,16,15"), found);
    }

    @Test
    void aBoxOverTheWholeWorldLooksAroundThePlayerOnly() {
        int[] asked = {0};
        LoadedCells.Chunks<Boolean> none = (cx, cz) -> {
            asked[0]++;
            return null;
        };
        assertFalse(LoadedCells.each(new int[]{-30_000_000, -64, -30_000_000}, new int[]{29_999_999, 319, 29_999_999},
            0, 0, 1_000_000, none, (x, y, z, s) -> true));
        assertEquals(129 * 129, asked[0]);
    }
}
