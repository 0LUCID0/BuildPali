package dev.buildpali.core.logic.edit.pattern;

import dev.buildpali.api.edit.pattern.Pattern;
import dev.buildpali.api.edit.pattern.PatternContext;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.api.world.impl.SimpleBlock;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.ConcurrentHashMap;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

/**
 * Random patterns pick from the cell's position and the seed: the same seed repeats a result, and threads or the
 * order cells are processed in do not change it (docs/ROADMAP.md item 1, 결정성).
 */
class PatternDeterminismTest {

    private static final String PLAYER = "11111111-2222-3333-4444-777777777777";
    private static final PatternParser.BlockResolver RESOLVER =
        name -> new SimpleBlock(name.contains(":") ? name : "minecraft:" + name);
    private static final List<BlockPos3i> CELLS = new ArrayList<>();

    static {
        for (int x = 0; x < 12; x++)
            for (int y = 0; y < 12; y++)
                for (int z = 0; z < 12; z++) CELLS.add(BlockPos3i.of(x, y, z));
    }

    @BeforeEach
    void bindHotbar() {
        HotbarPattern.bind(PLAYER, Arrays.asList("minecraft:stone", "minecraft:dirt", "minecraft:gold_block"));
    }

    @AfterEach
    void unbindHotbar() {
        HotbarPattern.bind(PLAYER, null);
    }

    private static PatternContext ctx(long seed) {
        return SessionPatternContext.of(null, PLAYER, seed);
    }

    private static String id(Pattern p, PatternContext c, BlockPos3i pos) {
        Block b = p.apply(c, pos, null);
        return b == null ? "keep" : b.getId();
    }

    private static Map<BlockPos3i, String> run(Pattern p, PatternContext c, List<BlockPos3i> order) {
        Map<BlockPos3i, String> out = new HashMap<>();
        for (BlockPos3i pos : order) out.put(pos, id(p, c, pos));
        return out;
    }

    @ParameterizedTest
    @ValueSource(strings = {"stone,dirt,gold_block", "weight(70,stone),dirt", "scatter(0.5,stone)", "spaced(2,stone)", "spaced2d(2,stone)",
        "spread(2,2,2,(stone,dirt))", "hotbar()", "(stone,dirt),(gold_block,(iron_block,diamond_block))"})
    void theSameSeedRepeatsTheResultAndAnotherSeedDoesNot(String spec) {
        Map<BlockPos3i, String> first = run(PatternParser.parse(spec, RESOLVER), ctx(42), CELLS);
        Map<BlockPos3i, String> again = run(PatternParser.parse(spec, RESOLVER), ctx(42), CELLS);
        assertEquals(first, again, "a fresh parse with the same seed gives the same blocks");
        assertNotEquals(first, run(PatternParser.parse(spec, RESOLVER), ctx(43), CELLS), "another seed, another result");
    }

    @ParameterizedTest
    @ValueSource(strings = {"stone,dirt,gold_block", "weight(70,stone),dirt", "scatter(0.5,stone)", "spaced(2,stone)", "spaced2d(2,stone)",
        "spread(2,2,2,(stone,dirt))", "linear(stone,dirt,gold_block)", "hotbar()"})
    void parallelAndSerialRunsMatch(String spec) {
        Pattern p = PatternParser.parse(spec, RESOLVER);
        PatternContext c = ctx(7);
        Map<BlockPos3i, String> serial = run(p, c, CELLS);
        Map<BlockPos3i, String> parallel = new ConcurrentHashMap<>();
        for (int round = 0; round < 4; round++) {
            CELLS.parallelStream().forEach(pos -> parallel.put(pos, id(p, c, pos)));
            assertEquals(serial, new HashMap<>(parallel), "one pattern and context shared by several threads");
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"stone,dirt,gold_block", "weight(70,stone),dirt", "scatter(0.5,stone)", "spaced(2,stone)", "spaced2d(2,stone)",
        "spread(2,2,2,(stone,dirt))", "linear(stone,dirt,gold_block)", "hotbar()"})
    void aShuffledProcessingOrderGivesTheSameResult(String spec) {
        Pattern p = PatternParser.parse(spec, RESOLVER);
        PatternContext c = ctx(7);
        Map<BlockPos3i, String> inOrder = run(p, c, CELLS);
        List<BlockPos3i> shuffled = new ArrayList<>(CELLS);
        Collections.shuffle(shuffled, new Random(1));
        assertEquals(inOrder, run(p, c, shuffled));
        Collections.reverse(shuffled);
        assertEquals(inOrder, run(p, c, shuffled));
    }
}
