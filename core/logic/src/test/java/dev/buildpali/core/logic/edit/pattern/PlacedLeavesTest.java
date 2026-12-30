package dev.buildpali.core.logic.edit.pattern;

import dev.buildpali.api.edit.pattern.Pattern;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.api.world.impl.SimpleBlock;
import dev.buildpali.core.logic.edit.PlatformBlockInfo;
import org.junit.jupiter.api.Test;

import java.util.Collections;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

/** Leaves an edit places do not wither, unless natural ones were asked for or the pattern keeps the state there was. */
class PlacedLeavesTest {

    private static String persistent(String pattern, Block there) {
        Pattern p = PatternParser.parse(pattern, text -> SimpleBlock.parse(PlatformBlockInfo.namespaced(text)));
        return p.apply(null, BlockPos3i.of(0, 0, 0), there).getProperties().get("persistent");
    }

    private static String onStone(String pattern) { return persistent(pattern, SimpleBlock.of("minecraft:stone")); }

    @Test
    void placedLeavesArePersistent() {
        assertEquals("true", onStone("oak_leaves"));
        assertEquals("true", onStone("oak_leaves[waterlogged=true]"));
        assertEquals("true", onStone("weight(1,birch_leaves)"));
        assertEquals("true", onStone("keep(oak_leaves)"));
        assertNull(onStone("oak_log"));
    }

    @Test
    void naturalLeavesWrittenOutAreObeyed() {
        assertEquals("false", onStone("oak_leaves[persistent=false]"));
    }

    @Test
    void aChangeOfKindKeepsTheStateThereWas() {
        Block natural = SimpleBlock.of("minecraft:oak_leaves", Collections.singletonMap("persistent", "false"));
        assertEquals("false", persistent("keep(spruce_leaves)", natural));
    }
}
