package dev.buildpali.core.logic.edit.mask;

import dev.buildpali.api.msg.InputException;
import dev.buildpali.api.world.BlockPos3i;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import dev.buildpali.core.logic.edit.PlatformBlockInfo;
import java.util.Locale;

/**
 * Masks that look at block states, WorldEdit's way:
 * <ul>
 *   <li>{@code oak_stairs[facing=north]} — that block, with those properties;</li>
 *   <li>{@code ^[facing=north]} — any block whose listed properties it has match (a block
 *       without the property is not held to it);</li>
 *   <li>{@code ^=[facing=north]} — the same, but a block with none of them fails.</li>
 * </ul>
 * States come from the bound world; without one the mask can't see states and fails.
 */
public final class BlockStateMask implements WorldAwareMask {

    private final String blockId;               // null = any block (the ^ forms)
    private final Map<String, String> wanted;
    private final boolean strict;
    private WorldAccessor world;

    public BlockStateMask(String blockId, Map<String, String> wanted, boolean strict) {
        this.blockId = blockId == null ? null : PlatformBlockInfo.namespaced(blockId);
        this.wanted = Collections.unmodifiableMap(new LinkedHashMap<>(wanted));
        this.strict = strict;
    }

    /** "facing=north,half=top" → ordered map; throws on a malformed pair. */
    public static Map<String, String> parseProperties(String body) {
        Map<String, String> out = new LinkedHashMap<>();
        if (body == null || body.trim().isEmpty()) return out;
        for (String kv : body.split(",")) {
            int eq = kv.indexOf('=');
            if (eq <= 0 || eq == kv.length() - 1) {
                throw new InputException("msg.parse.mask.bad_block_property_want_name_value", "Bad block property '" + kv.trim() + "' (want name=value)", "pair", kv.trim());
            }
            out.put(kv.substring(0, eq).trim().toLowerCase(Locale.ROOT),
                    kv.substring(eq + 1).trim().toLowerCase(Locale.ROOT));
        }
        return out;
    }

    @Override
    public boolean test(BlockPos3i pos, String currentBlockId) {
        if (blockId != null && !blockId.equals(PlatformBlockInfo.namespaced(currentBlockId))) {
            return false;
        }
        if (wanted.isEmpty()) return true;
        Map<String, String> state = world == null ? null : world.getStateAt(pos);
        if (state == null) return false;
        int checked = 0;
        for (Map.Entry<String, String> w : wanted.entrySet()) {
            String have = state.get(w.getKey());
            if (have == null) {
                if (blockId != null) return false;   // a named block must have what it names
                continue;
            }
            checked++;
            if (!have.equalsIgnoreCase(w.getValue())) return false;
        }
        return !(strict && checked == 0);
    }

    @Override
    public void bindWorld(WorldAccessor accessor) {
        this.world = accessor;
    }

    @Override
    public boolean isWorldBound() {
        return world != null;
    }

    @Override
    public String toString() {
        return (blockId == null ? (strict ? "^=" : "^") : blockId) + wanted;
    }
}
