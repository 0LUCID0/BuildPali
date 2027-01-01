package dev.buildpali.gui.platform.fabric.v1_21_1.client.state;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.math.BlockPos;

import java.util.Collections;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Thread-safe store for the ghost-block maps the server sends.
 *
 * <p>Two kinds arrive on the same packet and are kept apart: the player's
 * <em>clipboard</em> (copy, blueprint load, rotate/flip, history step — drives the
 * paste preview) and a <em>drag snapshot</em> of the selection taken when a move/clone
 * grab starts. They used to share one map, so a drag replaced what the paste preview
 * showed. The network receiver (in the core client initialiser) calls
 * {@link #setBlocks(Map, boolean)}; renderers read {@link #getBlocks()} /
 * {@link #getDragBlocks()} each frame.</p>
 *
 * <p>Block positions are offsets from the minimum corner, so the renderer can
 * translate them to the paste position.</p>
 */
public final class ClipboardGhostStore {

    private static final AtomicReference<Map<BlockPos, Integer>> BLOCKS =
            new AtomicReference<>(Collections.emptyMap());
    private static final AtomicReference<Map<BlockPos, Integer>> DRAG =
            new AtomicReference<>(Collections.emptyMap());

    private static volatile boolean dragWhole = true;

    private ClipboardGhostStore() {}

    /** A snapshot for a drag; {@code whole} is false when the server left blocks out. */
    public static void setDragBlocks(Map<BlockPos, Integer> blocks, boolean whole) {
        dragWhole = whole;
        setBlocks(blocks, false);
    }

    /** Whether the drag's ghost shows a part of the blocks. */
    public static boolean isDragPartial() {
        return !dragWhole && !DRAG.get().isEmpty();
    }

    /** Whether {@link #getDragBlocks()} is the whole selection: else its box has to show where the rest lands. */
    public static boolean isDragWhole() {
        return dragWhole && !DRAG.get().isEmpty();
    }

    /** Clipboard contents (older senders without the flag). */
    public static void setBlocks(Map<BlockPos, Integer> blocks) {
        setBlocks(blocks, true);
    }

    /**
     * Called from the network receiver thread when a ghost-block packet arrives.
     *
     * @param clipboard true for the clipboard (also switches the paste preview on, sized
     *                  to the blocks, or off when empty); false for a drag snapshot
     */
    public static void setBlocks(Map<BlockPos, Integer> blocks, boolean clipboard) {
        Map<BlockPos, Integer> map = (blocks != null && !blocks.isEmpty())
                ? Map.copyOf(blocks)
                : Collections.emptyMap();
        if (!clipboard) {
            DRAG.set(map);
            return;
        }
        BLOCKS.set(map);
        // The preview used to switch on only after a GUI copy (which knew the selection's
        // size), so a loaded blueprint or a CLI copy never showed; the map is the truth.
        int minX = Integer.MAX_VALUE, minY = Integer.MAX_VALUE, minZ = Integer.MAX_VALUE;
        int maxX = Integer.MIN_VALUE, maxY = Integer.MIN_VALUE, maxZ = Integer.MIN_VALUE;
        for (BlockPos p : map.keySet()) {
            minX = Math.min(minX, p.getX());
            minY = Math.min(minY, p.getY());
            minZ = Math.min(minZ, p.getZ());
            maxX = Math.max(maxX, p.getX());
            maxY = Math.max(maxY, p.getY());
            maxZ = Math.max(maxZ, p.getZ());
        }
        int w = map.isEmpty() ? 0 : Math.max(maxX + 1, maxX - minX + 1);
        int h = map.isEmpty() ? 0 : Math.max(maxY + 1, maxY - minY + 1);
        int d = map.isEmpty() ? 0 : Math.max(maxZ + 1, maxZ - minZ + 1);
        final int fw = w, fh = h, fd = d;
        Runnable apply = () -> {
            try {
                if (fw > 0) EditorState.get().setClipboard(fw, fh, fd);
                else EditorState.get().clearClipboard();
            } catch (Throwable ignored) {}
        };
        try {
            MinecraftClient mc = MinecraftClient.getInstance();
            if (mc != null) mc.execute(apply); else apply.run();
        } catch (Throwable ignored) {}
    }

    /** Returns the current clipboard ghost-block map (never null; may be empty). */
    public static Map<BlockPos, Integer> getBlocks() {
        return BLOCKS.get();
    }

    /** The selection snapshot for an in-progress move/clone drag (never null; may be empty). */
    public static Map<BlockPos, Integer> getDragBlocks() {
        return DRAG.get();
    }

    /** Returns true if the store has at least one clipboard block entry. */
    public static boolean hasBlocks() {
        return !BLOCKS.get().isEmpty();
    }

    /**
     * Resolves a raw block-state ID to a {@link BlockState}.
     * Returns {@code null} if the ID is invalid (e.g. {@code 0} = air).
     */
    public static BlockState resolveState(int rawId) {
        BlockState state = Block.STATE_IDS.get(rawId);
        return (state == null || state.isAir()) ? null : state;
    }

    /** Clears the store (e.g. on disconnect or new session). */
    public static void clear() {
        BLOCKS.set(Collections.emptyMap());
        DRAG.set(Collections.emptyMap());
    }
}
