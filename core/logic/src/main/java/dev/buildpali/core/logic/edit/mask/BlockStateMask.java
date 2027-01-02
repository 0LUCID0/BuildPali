package dev.buildpali.core.logic.edit.mask;

import dev.buildpali.api.msg.InputException;
import dev.buildpali.api.world.BlockPos3i;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import dev.buildpali.core.logic.edit.PlatformBlockInfo;
import java.util.Locale;

/**
 * Masks that look at block states, written the way Minecraft writes them, so a state test reads like a block id.
 * <ul>
 *   <li>{@code oak_stairs[facing=north]} — that block, with those properties;</li>
 *   <li>{@code [facing=north]} — any block that has those properties with those values;</li>
 *   <li>{@code [waterlogged]} — any block that has the property at all (a name without a value).</li>
 * </ul>
 * Every listed property must be there. WorldEdit's looser {@code ^[..]} becomes {@code ([a=b]|![a])} through
 * {@link WorldEditMasks}. States come from the bound world; without one the mask can't see states and fails.
 */
public final class BlockStateMask implements WorldAwareMask {

    private final String blockId;               // null = any block
    private final Map<String, String> wanted;   // a null value = "has the property"
    private WorldAccessor world;

    public BlockStateMask(String blockId, Map<String, String> wanted) {
        this.blockId = blockId == null ? null : PlatformBlockInfo.namespaced(blockId);
        this.wanted = Collections.unmodifiableMap(new LinkedHashMap<>(wanted));
    }

    /** "facing=north,waterlogged" → ordered map (a bare name maps to null); throws on a malformed entry. */
    public static Map<String, String> parseProperties(String body) {
        Map<String, String> out = new LinkedHashMap<>();
        if (body == null || body.trim().isEmpty()) return out;
        for (String kv : body.split(",", -1)) {
            String entry = kv.trim();
            int eq = entry.indexOf('=');
            if (entry.isEmpty() || eq == 0 || eq == entry.length() - 1) {
                throw new InputException("msg.parse.mask.bad_block_property_want_name_value", "Bad block property '" + entry + "' (want name=value or name)", "pair", entry);
            }
            if (eq < 0) {
                out.put(entry.toLowerCase(Locale.ROOT), null);
            } else {
                out.put(entry.substring(0, eq).trim().toLowerCase(Locale.ROOT),
                        entry.substring(eq + 1).trim().toLowerCase(Locale.ROOT));
            }
        }
        return out;
    }

    @Override
    public boolean needsOnlyTheBlockId() {
        return wanted.isEmpty();   // the state is read from the world
    }

    @Override
    public boolean isPositionIndependent() {
        return true;
    }

    @Override
    public boolean test(BlockPos3i pos, String currentBlockId) {
        if (blockId != null && !blockId.equals(PlatformBlockInfo.namespaced(currentBlockId))) {
            return false;
        }
        if (wanted.isEmpty()) return true;
        Map<String, String> state = world == null ? null : world.getStateAt(pos);
        if (state == null) return false;
        for (Map.Entry<String, String> w : wanted.entrySet()) {
            String have = state.get(w.getKey());
            if (have == null) return false;
            if (w.getValue() != null && !have.equalsIgnoreCase(w.getValue())) return false;
        }
        return true;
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
        StringBuilder sb = new StringBuilder(blockId == null ? "" : blockId).append('[');
        boolean first = true;
        for (Map.Entry<String, String> w : wanted.entrySet()) {
            if (!first) sb.append(',');
            first = false;
            sb.append(w.getKey());
            if (w.getValue() != null) sb.append('=').append(w.getValue());
        }
        return sb.append(']').toString();
    }
}
