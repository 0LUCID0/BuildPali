package dev.buildpali.core.platform.fabric.v1_21_1.service;

import dev.buildpali.api.clipboard.Clipboard;
import dev.buildpali.api.io.WorldAccess;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.clipboard.ClipboardImpl;
import dev.buildpali.core.logic.clipboard.ClipboardIOImpl;
import dev.buildpali.core.logic.clipboard.transform.ClipboardTransform;
import dev.buildpali.core.logic.clipboard.transform.ClipboardTransformAdapters;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.command.executor.SessionEditRunner;
import dev.buildpali.core.platform.fabric.v1_21_1.io.FabricWorldAccess;
import dev.buildpali.core.platform.fabric.v1_21_1.world.FabricBlockImpl;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;

import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Real clipboard copy / cut / paste.
 *
 * <p>The surrounding scaffolding ({@link ClipboardImpl}, {@code ServerClipboardHandler},
 * the {@code /bp clip} command tree) existed, but nothing ever read the world into a
 * clipboard: {@code copyToClipboard} only reported the block count of whatever was
 * already stored. This is the missing engine.</p>
 *
 * <p><b>Coordinate convention:</b> blocks are stored relative to the selection's
 * minimum corner, and {@link #paste} places that minimum corner at the target. This
 * matches the convention the ghost-block preview already uses, so what the preview
 * draws and what paste writes line up.</p>
 *
 * <p>Writes go through {@link SessionEditRunner}, so cut and paste land in the undo
 * history like every other edit.</p>
 */
public final class ClipboardEngine {

    private static final Logger LOGGER = Logger.getLogger(ClipboardEngine.class.getName());
    private static final int DEFAULT_MAX_VOLUME = 200_000;

    private ClipboardEngine() {}

    /** Result of a copy/cut: block count, or a negative code for failure. */
    public static final int ERR_NO_SELECTION = -1;
    public static final int ERR_TOO_LARGE    = -2;

    /**
     * Reads the player's selection into their clipboard.
     *
     * @param cut when true, the source region is cleared to air afterwards
     * @return blocks captured, or a negative {@code ERR_*} code
     */
    public static int copy(ServerPlayerEntity player, boolean cut) {
        if (player == null) return ERR_NO_SELECTION;

        SelectionService sel = BuildPaliCoreFabricMod.getPlayerSelection(player.getUuidAsString());
        if (sel == null || !sel.isComplete()) return ERR_NO_SELECTION;

        BlockPos3i min = sel.getMin();
        BlockPos3i max = sel.getMax();
        long volume = volumeOf(min, max);
        if (volume > maxVolume()) return ERR_TOO_LARGE;

        ServerWorld world = (ServerWorld) player.getWorld();
        WorldAccess access = new FabricWorldAccess(world);

        ClipboardImpl clipboard = new ClipboardImpl(new ClipboardIOImpl.ClipboardMetadataImpl());
        int captured = 0;
        for (int x = min.getX(); x <= max.getX(); x++) {
            for (int y = min.getY(); y <= max.getY(); y++) {
                for (int z = min.getZ(); z <= max.getZ(); z++) {
                    Block block = access.getBlock(BlockPos3i.of(x, y, z));
                    if (block == null) continue;
                    // Air is stored too: pasting must be able to carve holes the
                    // original had, otherwise a copied room comes back solid.
                    clipboard.set(
                        BlockPos3i.of(x - min.getX(), y - min.getY(), z - min.getZ()),
                        block, null);
                    captured++;
                }
            }
        }

        BuildPaliCoreFabricMod.setPlayerClipboard(player.getUuidAsString(), clipboard);

        if (cut) {
            final BlockPos3i cmin = min, cmax = max;
            SessionEditRunner.apply(player, session -> {
                Block air = new FabricBlockImpl("minecraft:air");
                for (int x = cmin.getX(); x <= cmax.getX(); x++)
                    for (int y = cmin.getY(); y <= cmax.getY(); y++)
                        for (int z = cmin.getZ(); z <= cmax.getZ(); z++)
                            session.setBlock(BlockPos3i.of(x, y, z), air);
            });
        }
        return captured;
    }

    /**
     * Writes the player's clipboard into the world with its minimum corner at
     * {@code target}.
     *
     * @param ignoreAir when true, air cells in the clipboard are skipped so the
     *                  paste blends into existing terrain instead of cutting it out
     * @return blocks queued, or a negative {@code ERR_*} code
     */
    public static int paste(ServerPlayerEntity player, BlockPos3i target, boolean ignoreAir) {
        if (player == null || target == null) return ERR_NO_SELECTION;

        Clipboard clipboard = BuildPaliCoreFabricMod.getPlayerClipboard(player.getUuidAsString());
        if (clipboard == null || clipboard.getBlockCount() == 0) return ERR_NO_SELECTION;
        if (clipboard.getBlockCount() > maxVolume()) return ERR_TOO_LARGE;

        final int[] placed = {0};
        SessionEditRunner.apply(player, session ->
            clipboard.streamBlocks().forEach(entry -> {
                BlockPos3i rel = entry.position();
                Block block = entry.block();
                if (rel == null || block == null) return;
                if (ignoreAir && isAir(block)) return;
                session.setBlock(
                    BlockPos3i.of(target.getX() + rel.getX(),
                                  target.getY() + rel.getY(),
                                  target.getZ() + rel.getZ()),
                    block);
                placed[0]++;
            }));
        return placed[0];
    }

    /**
     * Rotates the held clipboard about the Y axis.
     *
     * <p>{@link dev.buildpali.core.logic.clipboard.transform.ClipboardTransform}
     * already implemented this, including block-state rotation for stairs, logs
     * and signs — it was simply never called by anything.</p>
     *
     * @param degrees 90 / 180 / 270 (other values are snapped)
     * @return blocks in the rotated clipboard, or a negative {@code ERR_*} code
     */
    public static int rotate(ServerPlayerEntity player, int degrees) {
        return transform(player, degrees, null);
    }

    /** Flips the held clipboard across {@code axis} ("x", "y" or "z"). */
    public static int flip(ServerPlayerEntity player, String axis) {
        return transform(player, 0, axis == null ? "x" : axis);
    }

    private static int transform(ServerPlayerEntity player, int degrees, String flipAxis) {
        if (player == null) return ERR_NO_SELECTION;
        Clipboard current = BuildPaliCoreFabricMod.getPlayerClipboard(player.getUuidAsString());
        if (current == null || current.getBlockCount() == 0) return ERR_NO_SELECTION;

        try {
            ClipboardTransformAdapters.ApiClipboardData source =
                new ClipboardTransformAdapters.ApiClipboardData(current);

            ClipboardTransform.ClipboardData result;
            if (flipAxis != null) {
                result = ClipboardTransform.flip(source, parseFlipAxis(flipAxis));
            } else {
                result = ClipboardTransform.rotate(source, ClipboardTransform.Rotation.fromDegrees(degrees));
            }

            ClipboardImpl out = new ClipboardImpl(new ClipboardIOImpl.ClipboardMetadataImpl());
            int n = 0;
            for (int y = 0; y < result.getHeight(); y++) {
                for (int z = 0; z < result.getLength(); z++) {
                    for (int x = 0; x < result.getWidth(); x++) {
                        String state = result.getBlock(x, y, z);
                        if (state == null) continue;
                        ClipboardTransformAdapters.ParsedState parsed =
                            ClipboardTransformAdapters.parseBlockState(state);
                        out.set(BlockPos3i.of(x, y, z),
                                new FabricBlockImpl(parsed.id, parsed.properties), null);
                        n++;
                    }
                }
            }
            BuildPaliCoreFabricMod.setPlayerClipboard(player.getUuidAsString(), out);
            return n;
        } catch (Exception e) {
            LOGGER.log(Level.WARNING, "clipboard transform failed", e);
            return ERR_NO_SELECTION;
        }
    }

    /**
     * Rotates the <em>selection itself</em> in the world, about its own centre —
     * what a rotation gizmo does, as opposed to {@link #rotate}, which only
     * transforms the clipboard. The player's clipboard is left as it was.
     *
     * @return blocks written, or a negative {@code ERR_*} code
     */
    public static int rotateSelectionInPlace(ServerPlayerEntity player, int degrees) {
        return transformSelectionInPlace(player, degrees, null);
    }

    /** Mirrors the selection in place across {@code axis} ("x", "y" or "z"). */
    public static int flipSelectionInPlace(ServerPlayerEntity player, String axis) {
        return transformSelectionInPlace(player, 0, axis == null ? "x" : axis);
    }

    private static int transformSelectionInPlace(ServerPlayerEntity player, int degrees, String flipAxis) {
        if (player == null) return ERR_NO_SELECTION;
        String id = player.getUuidAsString();
        SelectionService sel = BuildPaliCoreFabricMod.getPlayerSelection(id);
        if (sel == null || !sel.isComplete()) return ERR_NO_SELECTION;
        BlockPos3i min = sel.getMin();
        BlockPos3i max = sel.getMax();

        // Reuse copy + the tested ClipboardTransform, but don't leave the
        // player's clipboard clobbered by a gizmo gesture.
        Clipboard previous = BuildPaliCoreFabricMod.getPlayerClipboard(id);
        Clipboard transformed;
        try {
            int captured = copy(player, false);
            if (captured < 0) return captured;
            int t = transform(player, degrees, flipAxis);
            if (t < 0) return t;
            transformed = BuildPaliCoreFabricMod.getPlayerClipboard(id);
        } finally {
            BuildPaliCoreFabricMod.setPlayerClipboard(id, previous);
        }
        if (transformed == null) return ERR_NO_SELECTION;

        // Extents of the result (rotating 90/270 swaps the X and Z sizes).
        int[] ext = {0, 0, 0};
        transformed.streamBlocks().forEach(e -> {
            BlockPos3i p = e.position();
            if (p == null) return;
            ext[0] = Math.max(ext[0], p.getX());
            ext[1] = Math.max(ext[1], p.getY());
            ext[2] = Math.max(ext[2], p.getZ());
        });
        int srcW = max.getX() - min.getX(), srcL = max.getZ() - min.getZ();
        // Keep the centre fixed: shift the new min by half the change in extent.
        BlockPos3i newMin = BlockPos3i.of(
                min.getX() + Math.floorDiv(srcW - ext[0], 2),
                min.getY(),
                min.getZ() + Math.floorDiv(srcL - ext[2], 2));

        // Final state per cell: the old footprint becomes air, then the result
        // overwrites wherever it lands. One write per cell, so there is no
        // dependency on the edit buffer's flush order, and undo records a
        // single change per position.
        java.util.Map<BlockPos3i, Block> finalState = new java.util.LinkedHashMap<>();
        Block air = new FabricBlockImpl("minecraft:air");
        for (int x = min.getX(); x <= max.getX(); x++)
            for (int y = min.getY(); y <= max.getY(); y++)
                for (int z = min.getZ(); z <= max.getZ(); z++)
                    finalState.put(BlockPos3i.of(x, y, z), air);
        transformed.streamBlocks().forEach(e -> {
            BlockPos3i rel = e.position();
            if (rel == null || e.block() == null) return;
            finalState.put(BlockPos3i.of(newMin.getX() + rel.getX(),
                                         newMin.getY() + rel.getY(),
                                         newMin.getZ() + rel.getZ()), e.block());
        });
        SessionEditRunner.apply(player, session -> finalState.forEach(session::setBlock));

        // Move the selection box onto the result so the gizmo stays on the object.
        BuildPaliCoreFabricMod.setPlayerPos1(id, newMin);
        BuildPaliCoreFabricMod.setPlayerPos2(id, BlockPos3i.of(
                newMin.getX() + ext[0], newMin.getY() + ext[1], newMin.getZ() + ext[2]));
        return finalState.size();
    }

    private static ClipboardTransform.FlipAxis parseFlipAxis(String axis) {
        switch (axis.toLowerCase(java.util.Locale.ROOT)) {
            case "y": case "up": case "down":            return ClipboardTransform.FlipAxis.Y;
            case "z": case "north": case "south":        return ClipboardTransform.FlipAxis.Z;
            default:                                     return ClipboardTransform.FlipAxis.X;
        }
    }

    /** Block count currently held, 0 when empty. */
    public static int size(ServerPlayerEntity player) {
        if (player == null) return 0;
        Clipboard cb = BuildPaliCoreFabricMod.getPlayerClipboard(player.getUuidAsString());
        return cb == null ? 0 : cb.getBlockCount();
    }

    private static boolean isAir(Block block) {
        String id = block.getId();
        return id == null || id.contains("air");
    }

    private static long volumeOf(BlockPos3i min, BlockPos3i max) {
        return (long) (max.getX() - min.getX() + 1)
             * (max.getY() - min.getY() + 1)
             * (max.getZ() - min.getZ() + 1);
    }

    private static int maxVolume() {
        try {
            var cfg = BuildPaliCoreFabricMod.getConfig();
            if (cfg != null) return cfg.getMaxSelectionVolume();
        } catch (Exception e) {
            LOGGER.log(Level.FINE, "config unavailable, using default clipboard cap");
        }
        return DEFAULT_MAX_VOLUME;
    }
}
