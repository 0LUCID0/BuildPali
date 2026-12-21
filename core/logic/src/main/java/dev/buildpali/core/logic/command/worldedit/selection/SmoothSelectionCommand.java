package dev.buildpali.core.logic.command.worldedit.selection;

import dev.buildpali.core.logic.command.worldedit.CommandResult;
import dev.buildpali.core.logic.command.worldedit.selection.SelectionCommandContext.SelectionBounds;
import dev.buildpali.core.logic.edit.terrain.SurfaceSmoothing;
import dev.buildpali.core.logic.edit.terrain.TerrainArea;

import java.util.concurrent.CompletableFuture;

/**
 * {@code edit smooth [passes 1-10] [auto|height|3d]}: removes small surface defects in the selection without shrinking
 * it, by the same {@link SurfaceSmoothing} rule as the smooth brush.
 */
public class SmoothSelectionCommand implements SelectionCommand {

    @Override
    public String getId() {
        return "smooth";
    }

    @Override
    public String getPatternString() {
        return "^(?://|/?bp\\s+)?smooth(?:\\s+(\\d+))?(?:\\s+(auto|height|3d))?$";
    }

    @Override
    public CompletableFuture<CommandResult> execute(SelectionCommandContext context) {
        if (!context.hasSelection()) {
            return CompletableFuture.completedFuture(CommandResult.refused("msg.engine.no_selection"));
        }
        int passes = context.getGroup(1) != null ? Math.max(1, Math.min(10, Integer.parseInt(context.getGroup(1)))) : 1;
        SurfaceSmoothing.Mode mode = context.getGroup(2) != null ? SurfaceSmoothing.Mode.parse(context.getGroup(2))
            : SurfaceSmoothing.Mode.AUTO;
        SelectionBounds b = context.getBounds();
        if (context.getWorldAccess() != null) {
            context.getWorldAccess().flush();
            // smoothing also reads a halo past the selection; unfetched cells cost a server-thread trip each
            int h = SurfaceSmoothing.HALO;
            context.getWorldAccess().prefetch(b.minX() - h, b.minY() - h, b.minZ() - h,
                b.maxX() + h, b.maxY() + h, b.maxZ() + h);
        }
        TerrainArea area = TerrainArea.box(b.minX(), b.minY(), b.minZ(), b.maxX(), b.maxY(), b.maxZ(), 0);
        int changed = SurfaceSmoothing.apply(area, TerrainSelectionCommand.cells(context), mode, passes);
        if (changed < 0) {
            return CompletableFuture.completedFuture(CommandResult.refused("msg.engine.smooth_too_large",
                "max", SurfaceSmoothing.MAX_3D_CELLS));
        }
        return context.getSession().commit().thenApply(result ->
            new CommandResult(true, String.format("Smoothed terrain (%d passes at most), %d blocks updated", passes, changed)));
    }

    @Override
    public String getUsageMessage() {
        return "Usage: /bp smooth [passes 1-10] [auto|height|3d]\nExample: /bp smooth 3";
    }
}
