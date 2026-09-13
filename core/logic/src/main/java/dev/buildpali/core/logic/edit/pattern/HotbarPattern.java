package dev.buildpali.core.logic.edit.pattern;

import dev.buildpali.api.edit.pattern.Pattern;
import dev.buildpali.api.edit.pattern.PatternContext;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * FastAsyncWorldEdit's {@code #hotbar}: a random one of the blocks in the player's hotbar. The
 * platform binds each player's hotbar before an edit (as {@link HandPattern}'s hand); an empty
 * hotbar keeps every block as it is.
 */
public class HotbarPattern implements Pattern {

    private static final Map<String, List<String>> HOTBARS = new ConcurrentHashMap<>();

    private final PatternParser.BlockResolver resolver;
    private final Map<String, Block> resolved = new ConcurrentHashMap<>();

    public HotbarPattern(PatternParser.BlockResolver resolver) {
        this.resolver = resolver;
    }

    /** The block ids in {@code playerId}'s hotbar (blocks only; empty slots and items left out). */
    public static void bind(String playerId, List<String> blockIds) {
        if (playerId == null) return;
        if (blockIds == null || blockIds.isEmpty()) HOTBARS.remove(playerId);
        else HOTBARS.put(playerId, Collections.unmodifiableList(new ArrayList<>(blockIds)));
    }

    @Override
    public String getId() {
        return "hotbar";
    }

    @Override
    public Block apply(PatternContext ctx, BlockPos3i pos, Block currentBlock) {
        if (ctx == null || ctx.getPlayer() == null) return null;
        List<String> ids = HOTBARS.get(ctx.getPlayer().getUniqueId().toString());
        if (ids == null || ids.isEmpty()) return null;
        java.util.Random r = ctx.getRandom() != null ? ctx.getRandom() : java.util.concurrent.ThreadLocalRandom.current();
        String id = ids.get(r.nextInt(ids.size()));
        Block b = resolved.get(id);
        if (b == null) {
            try {
                b = resolver.resolve(id);
            } catch (RuntimeException e) {
                return null;
            }
            if (b == null) return null;
            resolved.put(id, b);
        }
        return b;
    }

    @Override
    public String toString() {
        return "#hotbar";
    }
}
