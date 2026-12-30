package dev.buildpali.core.logic.history;

import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.impl.SimpleBlock;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.BiPredicate;

/**
 * Whether a cell still holds the block an edit left there: what a person changed counts, what the game changes by itself
 * (a fence's arms, a lamp going on) does not.
 */
public final class LiveBlocks {

    /** Block states the game sets from the surroundings, from power or with time. */
    private static final Set<String> GAME_SET = Collections.unmodifiableSet(new HashSet<>(Arrays.asList(
        "north", "south", "east", "west", "up", "down", "shape", "in_wall", "bottom", "distance", "snowy",
        "power", "powered", "lit", "open", "extended", "triggered", "locked", "enabled", "attached", "disarmed",
        "age", "stage", "moisture", "occupied")));

    private static final Block AIR = SimpleBlock.of("minecraft:air");

    /** Whether the live block's data is what the game makes of the recorded block's (it adds empty lists and counters). */
    private static volatile BiPredicate<Block, Block> sameData = (recorded, live) -> false;

    private LiveBlocks() {}

    /** The platform's comparison of block-entity data, asked only when the two data keys differ. */
    public static void setSameData(BiPredicate<Block, Block> comparison) {
        sameData = comparison;
    }

    /** Whether {@code live} is still {@code recorded} (null: air). */
    static boolean same(Block recorded, Block live) {
        Block a = recorded != null ? recorded : AIR, b = live != null ? live : AIR;
        if (a == b) return true;
        if (!Objects.equals(a.getId(), b.getId())) return false;
        if (!Objects.equals(a.getProperties(), b.getProperties()) && !chosen(a).equals(chosen(b))) return false;
        return Objects.equals(a.getDataKey(), b.getDataKey()) || sameData.test(a, b);
    }

    private static Map<String, String> chosen(Block block) {
        Map<String, String> properties = new HashMap<>(block.getProperties());
        properties.keySet().removeAll(GAME_SET);
        return properties;
    }
}
