package dev.buildpali.core.logic.edit.pattern;

import dev.buildpali.api.edit.pattern.Pattern;
import dev.buildpali.api.edit.pattern.PatternContext;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.edit.PlayerEditState;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * FastAsyncWorldEdit's {@code #hotbar}: one of the blocks in the player's hotbar, picked from position and seed. The
 * platform binds each player's hotbar before an edit ({@link PlayerEditState}); an empty hotbar
 * keeps every block as it is.
 */
public class HotbarPattern implements Pattern {

    private static final long SALT = PositionRandom.salt("hotbar", "");

    private final PatternParser.BlockResolver resolver;
    private final Map<String, Block> resolved = new ConcurrentHashMap<>();

    public HotbarPattern(PatternParser.BlockResolver resolver) {
        this.resolver = resolver;
    }

    /** The block ids in {@code playerId}'s hotbar (blocks only; empty slots and items left out). */
    public static void bind(String playerId, List<String> blockIds) {
        PlayerEditState.bindHotbar(playerId, blockIds);
    }

    @Override
    public String getId() {
        return "hotbar";
    }

    @Override
    public Block apply(PatternContext ctx, BlockPos3i pos, Block currentBlock) {
        if (ctx == null || ctx.getPlayer() == null) return null;
        List<String> ids = PlayerEditState.hotbar(ctx.getPlayer().getUniqueId().toString());
        if (ids.isEmpty()) return null;
        String id = ids.get(PositionRandom.nextInt(PositionRandom.hash(ctx, SALT, pos), ids.size()));
        Block b = resolved.get(id);
        if (b == null) {
            try {
                b = PatternParser.placed(resolver.resolve(id), id);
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
