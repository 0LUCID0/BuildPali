package dev.buildpali.core.logic.edit.pattern;

import dev.buildpali.api.edit.pattern.Pattern;
import dev.buildpali.api.edit.pattern.PatternContext;
import dev.buildpali.api.world.Block;
import dev.buildpali.core.logic.edit.paint.PaintPhysics;
import dev.buildpali.api.world.BlockPos3i;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * One block the player already has: {@code hand()}, {@code offhand()} or {@code pos1()} (the block at the first
 * corner, with its state and data), with states written over it ({@code hand([facing=east])}).
 *
 * <p>The platform binds the blocks before each edit; one that is not there keeps every block as it is.</p>
 */
public final class HandPattern implements Pattern {

    /** Where the block comes from; its lower-case name is the function's. */
    public enum Source { HAND, OFFHAND, POS1, SLOT }

    /** The inventory slots {@code slot(n)} knows, numbered as the game does: 0 to 8 the hotbar, 9 to 35 the rows above. */
    public static final int SLOTS = 36;

    private static final Map<String, Map<Source, Block>> BOUND = new ConcurrentHashMap<>();
    private static final Map<String, BlockPos3i> CORNERS = new ConcurrentHashMap<>();
    private static final Map<String, Map<Integer, Block>> INVENTORIES = new ConcurrentHashMap<>();

    private final Source source;
    private final int slot;
    private final Map<String, String> states;

    public HandPattern(Source source, Map<String, String> states) {
        this(source, -1, states);
    }

    /** {@code slot(n)}: the block in the player's inventory slot {@code slot}. */
    public HandPattern(int slot, Map<String, String> states) {
        this(Source.SLOT, slot, states);
    }

    private HandPattern(Source source, int slot, Map<String, String> states) {
        this.source = source;
        this.slot = slot;
        this.states = Collections.unmodifiableMap(new LinkedHashMap<>(states));
    }

    /** What {@code playerId}'s functions give from now on; a source left out keeps the blocks. */
    public static void bind(String playerId, Map<Source, Block> blocks) {
        if (blocks == null || blocks.isEmpty()) BOUND.remove(playerId);
        else BOUND.put(playerId, blocks);
    }

    /** The blocks in {@code playerId}'s inventory by slot number, for {@code slot(n)}; a slot left out keeps the blocks. */
    public static void bindSlots(String playerId, Map<Integer, Block> blocks) {
        if (blocks == null || blocks.isEmpty()) INVENTORIES.remove(playerId);
        else INVENTORIES.put(playerId, blocks);
    }

    /** Where {@code playerId}'s {@code pos1()} reads its block (null: no corner, the blocks stay). */
    public static void bindCorner(String playerId, BlockPos3i corner) {
        if (corner == null) CORNERS.remove(playerId);
        else CORNERS.put(playerId, corner);
    }

    /** {@code pos1()} reads the first corner as it was before the edit, however far from the cell it fills. */
    @Override
    public int readDistance() {
        return source == Source.POS1 ? UNBOUNDED_READS : 0;
    }

    // -------------------------------------------------------------------------

    @Override
    public String getId() {
        return source.name().toLowerCase(java.util.Locale.ROOT);
    }

    @Override
    public Block apply(PatternContext ctx, BlockPos3i pos, Block currentBlock) {
        if (ctx == null || ctx.getPlayer() == null) return currentBlock;
        String player = ctx.getPlayer().getUniqueId().toString();
        Block block;
        if (source == Source.POS1) {
            BlockPos3i corner = CORNERS.get(player);
            block = corner == null || ctx.getWorld() == null ? null : ctx.getWorld().getBlock(corner);
        } else if (source == Source.SLOT) {
            Map<Integer, Block> held = INVENTORIES.get(player);
            block = held == null ? null : held.get(slot);
        } else {
            Map<Source, Block> bound = BOUND.get(player);
            block = bound == null ? null : bound.get(source);
        }
        if (block == null) return currentBlock;
        // leaves from an item are placed ones and stay; those of the corner keep the state they have there
        if (source != Source.POS1 && PaintPhysics.keepsPersistent(block.getId())) block = block.withProperty("persistent", "true");
        for (Map.Entry<String, String> state : states.entrySet()) block = block.withProperty(state.getKey(), state.getValue());
        return block;
    }

    @Override
    public String toString() {
        StringBuilder out = new StringBuilder(getId()).append('(');
        if (source == Source.SLOT) out.append(slot).append(states.isEmpty() ? "" : ",");
        boolean first = true;
        for (Map.Entry<String, String> state : states.entrySet()) {
            out.append(first ? "[" : ",").append(state.getKey()).append('=').append(state.getValue());
            first = false;
        }
        return out.append(states.isEmpty() ? ")" : "])").toString();
    }
}
