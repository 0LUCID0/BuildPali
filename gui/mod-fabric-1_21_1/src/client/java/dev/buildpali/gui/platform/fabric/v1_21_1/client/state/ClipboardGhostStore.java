package dev.buildpali.gui.platform.fabric.v1_21_1.client.state;

import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.clipboard.transform.PasteStamp;
import dev.buildpali.core.platform.fabric.v1_21_1.network.SelectionCustomPayloads.GhostPacketPayload;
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
    private static volatile GhostPacketPayload snapshot = new GhostPacketPayload(Map.of());

    /** The sample and its coordinate frame must change together, including when the sample is empty. */
    public static GhostPacketPayload snapshot() { return snapshot; }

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
        setClipboardBlocks(new GhostPacketPayload(map));
    }

    public static void setClipboardBlocks(GhostPacketPayload ghost) {
        var map = Map.copyOf(ghost.blocks());
        var visible = new java.util.HashMap<>(map);
        visible.values().removeIf(id -> id == 0);
        BLOCKS.set(Map.copyOf(visible));
        PasteStamp.Box box = ghost.box();
        if (box == null && !map.isEmpty()) {
            // Local snapshots have no packet metadata and contain the complete set.
            int x0 = Integer.MAX_VALUE, y0 = x0, z0 = x0, x1 = Integer.MIN_VALUE, y1 = x1, z1 = x1;
            for (BlockPos p : map.keySet()) {
                x0 = Math.min(x0, p.getX()); y0 = Math.min(y0, p.getY()); z0 = Math.min(z0, p.getZ());
                x1 = Math.max(x1, p.getX()); y1 = Math.max(y1, p.getY()); z1 = Math.max(z1, p.getZ());
            }
            box = new PasteStamp.Box(BlockPos3i.of(x0, y0, z0), BlockPos3i.of(x1, y1, z1));
        }
        snapshot = new GhostPacketPayload(map, true, ghost.whole(), box, ghost.heights(), ghost.implicitAir());
        int fw = box == null ? 0 : Math.max(box.max.getX() + 1, box.width);
        int fh = box == null ? 0 : Math.max(box.max.getY() + 1, box.height);
        int fd = box == null ? 0 : Math.max(box.max.getZ() + 1, box.depth);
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
        snapshot = new GhostPacketPayload(Map.of());
        BLOCKS.set(Collections.emptyMap());
        DRAG.set(Collections.emptyMap());
    }
}
