package dev.buildpali.core.logic.edit.operation;

import dev.buildpali.api.edit.operation.BatchOperation;
import dev.buildpali.api.edit.operation.BatchQueue;
import dev.buildpali.api.edit.pattern.Pattern;
import dev.buildpali.api.msg.InputException;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.clipboard.StoredBlock;
import dev.buildpali.core.logic.edit.pattern.PatternParser;
import dev.buildpali.core.logic.edit.pattern.SessionPatternContext;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Proves exact(...) gives every entry its exact number of cells, whatever order the cells come in and whatever masks leave out. */
class ExactPatternTest {

    private final Map<BlockPos3i, Block> world = new HashMap<>();

    private final BatchQueue queue = new BatchQueue() {
        @Override public CompletableFuture<BatchResult> submit(BatchOperation batch) {
            int n = 0;
            for (BatchOperation.BlockChange c : batch.getBlockChanges()) {
                world.put(c.getPosition(), c.getBlock());
                n++;
            }
            return CompletableFuture.completedFuture(new BatchResultImpl(batch.getBatchId(), n, 0, 0, false));
        }
        @Override public int cancelAllForSource(String sourceId) { return 0; }
        @Override public int stopAllForSource(String sourceId) { return 0; }
        @Override public boolean cancelBatch(String batchId) { return false; }
        @Override public int getQueueSize() { return 0; }
        @Override public int getActiveCount() { return 0; }
        @Override public BatchStats getStatsForSource(String sourceId) { return null; }
        @Override public void setMaxConcurrent(int maxConcurrent) { }
        @Override public void setRateLimit(int blocksPerSecond) { }
    };

    private static Block block(String text) {
        int brace = text.indexOf('{');
        String state = brace < 0 ? text : text.substring(0, brace);
        return StoredBlock.parse(state.contains(":") ? state : "minecraft:" + state, brace < 0 ? null : text.substring(brace));
    }

    private static Pattern parse(String text) {
        return PatternParser.parse(text, ExactPatternTest::block);
    }

    private AsyncEditSession session(long seed) {
        return new AsyncEditSession("p", queue).setBufferSize(100)
            .setPatternEnvironment(world::get, SessionPatternContext.of(null, null, seed));
    }

    private static List<BlockPos3i> row(int cells) {
        List<BlockPos3i> out = new ArrayList<>();
        for (int i = 0; i < cells; i++) out.add(BlockPos3i.of(i % 37 - 18, i / 370, i / 37 % 10));
        return out;
    }

    private Map<BlockPos3i, Block> edit(String pattern, long seed, List<BlockPos3i> cells, Consumer<AsyncEditSession> before) {
        world.clear();
        AsyncEditSession session = session(seed);
        before.accept(session);
        Pattern p = parse(pattern);
        for (BlockPos3i pos : cells) session.setBlockWithPattern(pos, p);
        session.commit().join();
        return new HashMap<>(world);
    }

    private static Map<String, Integer> counts(Map<BlockPos3i, Block> placed) {
        Map<String, Integer> out = new HashMap<>();
        for (Block b : placed.values()) out.merge(b.getDataKey() != null ? b.getDataKey() : b.getId().substring(10), 1, Integer::sum);
        return out;
    }

    private static Map<String, Integer> map(Object... pairs) {
        Map<String, Integer> out = new HashMap<>();
        for (int i = 0; i < pairs.length; i += 2) out.put((String) pairs[i], (Integer) pairs[i + 1]);
        return out;
    }

    private Map<String, Integer> counts(String pattern, int cells) {
        return counts(edit(pattern, 5, row(cells), s -> { }));
    }

    @Test
    void theCountsAreExact() {
        assertEquals(map("stone", 4, "dirt", 3, "sand", 3), counts("exact(stone,dirt,sand)", 10));
        assertEquals(map("stone", 3, "dirt", 7), counts("exact(weight(0.3,stone),weight(0.7,dirt))", 10));
        assertEquals(map("stone", 750, "dirt", 250), counts("exact(weight(3,stone),dirt)", 1000));
        assertEquals(map("stone", 1), counts("exact(stone,dirt)", 1));
        for (int cells = 1; cells < 60; cells++) {
            Map<String, Integer> got = counts("exact(weight(5,stone),weight(2,dirt),weight(0.1,sand))", cells);
            assertEquals(cells, got.values().stream().mapToInt(i -> i).sum());
            assertTrue(Math.abs(got.getOrDefault("stone", 0) - cells * 5 / 7.1) < 1, cells + ": " + got);
            assertTrue(Math.abs(got.getOrDefault("dirt", 0) - cells * 2 / 7.1) < 1, cells + ": " + got);
        }
    }

    @Test
    void theOrderOfTheCellsChangesNothing() {
        String pattern = "exact(stone,weight(2,dirt),existing())";
        List<BlockPos3i> cells = row(5000);
        Map<BlockPos3i, Block> forward = edit(pattern, 9, cells, s -> { });
        for (int run = 0; run < 3; run++) {
            Collections.shuffle(cells, new Random(run));
            assertEquals(ids(forward), ids(edit(pattern, 9, cells, s -> { })));
        }
        assertEquals(map("stone", 1250, "dirt", 2500), counts(forward));
        assertNotEquals(ids(forward), ids(edit(pattern, 10, cells, s -> { })), "another seed shares the cells out anew");
    }

    private static Map<BlockPos3i, String> ids(Map<BlockPos3i, Block> placed) {
        Map<BlockPos3i, String> out = new HashMap<>();
        placed.forEach((pos, b) -> out.put(pos, b.getId()));
        return out;
    }

    @Test
    void theCellsAreSpreadAtRandom() {
        Map<BlockPos3i, Block> placed = edit("exact(stone,dirt)", 1, row(3700), s -> { });
        int west = 0;
        for (Map.Entry<BlockPos3i, Block> e : placed.entrySet()) {
            if (e.getValue().getId().endsWith("stone") && e.getKey().getX() < 0) west++;
        }
        assertTrue(west > 800 && west < 1000, "about half of the 1800 western cells: " + west);
    }

    @Test
    void onlyCellsThatAreWrittenCount() {
        Map<BlockPos3i, Block> masked = edit("exact(stone,dirt)", 3, row(1000), s -> s.setWriteFilter(p -> p.getX() % 3 == 0));
        Map<String, Integer> got = counts(masked);
        int half = masked.size() / 2;
        assertEquals(half, got.get("dirt"));
        assertEquals(masked.size() - half, got.get("stone"));

        List<BlockPos3i> twice = row(10);
        twice.addAll(row(10));
        assertEquals(map("stone", 5, "dirt", 5), counts(edit("exact(stone,dirt)", 3, twice, s -> { })));
    }

    @Test
    void aBlockWrittenOverACellLaterTakesItOutOfTheCount() {
        AsyncEditSession session = session(3);
        Pattern p = parse("exact(stone,dirt)");
        for (BlockPos3i pos : row(12)) session.setBlockWithPattern(pos, p);
        session.setBlock(row(12).get(0), block("glass"));
        session.setBlocks(Collections.singletonMap(row(12).get(1), block("glass")));
        session.commit().join();
        assertEquals(map("glass", 2, "stone", 5, "dirt", 5), counts(world));
    }

    @Test
    void insideAnotherPatternItCountsItsOwnCells() {
        assertEquals(map("sand", 20, "stone", 5, "dirt", 5), bands());
        Map<String, Integer> mixed = counts("glass,exact(stone,dirt)", 1000);
        assertTrue(Math.abs(mixed.get("stone") - mixed.get("dirt")) <= 1, String.valueOf(mixed));
        assertEquals(1000, mixed.values().stream().mapToInt(i -> i).sum());
    }

    private Map<String, Integer> bands() {
        List<BlockPos3i> cells = new ArrayList<>();
        for (int i = 0; i < 30; i++) cells.add(BlockPos3i.of(i % 10, i / 10, 0));
        return counts(edit("height(0..0,exact(stone,dirt),1..2,sand)", 4, cells, s -> { }));
    }

    @Test
    void everyValueOfARangeGoesToExactlyOneCell() {
        Map<BlockPos3i, Block> placed = edit("exact(nbt(oak_sign,'{n:$i}',i=1..20))", 7, row(20), s -> { });
        Map<String, Integer> once = new HashMap<>();
        for (int i = 1; i <= 20; i++) once.put("{n:" + i + "}", 1);
        assertEquals(once, counts(placed));
        List<String> inRow = new ArrayList<>();
        for (BlockPos3i pos : row(20)) inRow.add(placed.get(pos).getDataKey());
        List<String> sorted = new ArrayList<>();
        for (int i = 1; i <= 20; i++) sorted.add("{n:" + i + "}");
        assertNotEquals(sorted, inRow, "at random places");
    }

    @Test
    void theTextReadsBack() {
        for (String text : Arrays.asList("exact(minecraft:stone,weight(3,minecraft:dirt),(minecraft:sand,minecraft:glass))",
                "exact(minecraft:oak_sign[rotation=4],nbt(minecraft:chest,'{Lock:\"it''s $$5\"}'))")) {
            assertEquals(text, parse(text).toString());
        }
    }

    @Test
    void refusedWhereItsCellsCannotBeCounted() {
        for (String text : Arrays.asList("spread(2,exact(stone,dirt))", "surfacespread(2,exact(stone,dirt))",
                "buffer(exact(stone,dirt))", "noaxis(y,exact(stone,dirt))", "exact(stone,exact(dirt,sand))",
                "buffer((stone,exact(dirt,sand)))")) {
            InputException e = assertThrows(InputException.class, () -> parse(text), text);
            assertEquals("msg.parse.pattern.exact_inside", e.getKey(), text);
        }
        InputException brush = assertThrows(InputException.class,
            () -> PatternParser.parsePerCell("stone,exact(dirt,sand)", ExactPatternTest::block));
        assertEquals("msg.parse.pattern.exact_per_cell", brush.getKey());
        assertThrows(InputException.class, () -> parse("exact(stone,dirt)").apply(null, BlockPos3i.of(0, 0, 0), null));

        AsyncEditSession small = session(1).setHeldWritesLimit(10);
        Pattern p = parse("exact(stone,dirt)");
        WholeAreaException tooLarge = assertThrows(WholeAreaException.class,
            () -> row(11).forEach(pos -> small.setBlockWithPattern(pos, p)));
        assertEquals("msg.engine.exact_too_large", tooLarge.getKey());
        AsyncEditSession moved = session(1);
        moved.setWriteTransform(Collections::singletonList);
        assertEquals("msg.engine.exact_transform",
            assertThrows(WholeAreaException.class, () -> moved.setBlockWithPattern(row(1).get(0), p)).getKey());
        assertTrue(new HashSet<>(world.values()).isEmpty(), "nothing was written");
    }
}
