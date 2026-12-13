package dev.buildpali.core.logic.command.worldedit.selection;

import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.command.worldedit.CommandResult;
import dev.buildpali.core.logic.command.worldedit.selection.SelectionCommandContext.SelectionBounds;
import dev.buildpali.core.logic.edit.terrain.TerrainArea;
import dev.buildpali.core.logic.edit.terrain.TerrainCells;
import dev.buildpali.core.logic.edit.terrain.TerrainRaise;
import java.util.concurrent.CompletableFuture;

/**
 * {@code edit raise|lower} over the selection: every column's ground goes up or down by the amount, the same
 * operation the raise and lower brushes run ({@link TerrainRaise}), fading over {@code edge} border columns.
 * Usage: terrainraise &lt;amount&gt; [edge] (negative amount lowers).
 */
public class TerrainRaiseSelectionCommand implements SelectionCommand {

    @Override
    public String getId() {
        return "terrainraise";
    }

    @Override
    public String getPatternString() {
        return "^(?://|/?bp\\s+)?terrainraise\\s+(-?\\d+)(?:\\s+(\\d+))?$";
    }

    @Override
    public CompletableFuture<CommandResult> execute(SelectionCommandContext context) {
        if (!context.hasSelection()) {
            return CompletableFuture.completedFuture(CommandResult.refused("msg.engine.no_selection"));
        }
        int amount = Integer.parseInt(context.getGroup(1));
        int edge = context.getGroup(2) == null ? 0 : Integer.parseInt(context.getGroup(2));
        SelectionBounds b = context.getBounds();
        Block air = context.getBlockProvider().getBlock("minecraft:air");
        TerrainArea area = TerrainArea.box(b.minX(), b.maxX(), b.minZ(), b.maxZ(), b.maxY(), b.minY(), edge);
        int changed = TerrainRaise.apply(area, new TerrainCells() {
            @Override public Block get(BlockPos3i pos) { return context.getWorldAccess().getBlock(pos); }
            @Override public void set(BlockPos3i pos, Block block) { context.getSession().setBlock(pos, block == null ? air : block); }
            @Override public boolean inBounds(BlockPos3i pos) { return true; }   // the session keeps writes to the selection and mask
        }, amount);
        final int count = changed;
        return context.getSession().commit().thenApply(r ->
            new CommandResult(true, String.format("%s: %d blocks", amount > 0 ? "Raised" : "Lowered", count)));
    }

    @Override
    public String getUsageMessage() {
        return "Usage: terrainraise <amount> [edge]  (negative amount lowers)";
    }
}
