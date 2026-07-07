package dev.buildpali.core.logic.command.worldedit;

import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.command.worldedit.SelectionCommandContext.SelectionBounds;

import java.util.concurrent.CompletableFuture;

/**
 * Deform selection command.
 * Usage: deform <expression>
 */
public class DeformSelectionCommand implements SelectionCommand {

    @Override
    public String getId() {
        return "deform";
    }

    @Override
    public String getPatternString() {
        return "^deform\\s+(.+)$";
    }

    @Override
    public CompletableFuture<CommandResult> execute(SelectionCommandContext context) {
        if (!context.hasSelection()) {
            return CompletableFuture.completedFuture(new CommandResult(false, 
                "No selection! Use /bp pos1 and /bp pos2 to make a selection"));
        }

        String expression = context.getGroup(1).trim();
        SelectionBounds bounds = context.getBounds();
        double cx = (bounds.minX() + bounds.maxX()) / 2.0;
        double cy = (bounds.minY() + bounds.maxY()) / 2.0;
        double cz = (bounds.minZ() + bounds.maxZ()) / 2.0;

        dev.buildpali.core.logic.expression.ExpressionParser parser;
        try {
            parser = new dev.buildpali.core.logic.expression.ExpressionParser(expression);
        } catch (Exception e) {
            return CompletableFuture.completedFuture(new CommandResult(false, "Invalid expression: " + e.getMessage()));
        }

        Block air = context.getBlockProvider().getBlock("minecraft:air");
        int affected = 0;

        for (int x = bounds.minX(); x <= bounds.maxX(); x++) {
            for (int y = bounds.minY(); y <= bounds.maxY(); y++) {
                for (int z = bounds.minZ(); z <= bounds.maxZ(); z++) {
                    double rx = x - cx, ry = y - cy, rz = z - cz;
                    boolean keep;
                    try {
                        keep = parser.evaluateBoolean(rx, ry, rz);
                    } catch (Exception e) {
                        keep = false;
                    }
                    if (!keep && air != null) {
                        Block cur = context.getWorldAccess().getBlock(BlockPos3i.of(x, y, z));
                        if (cur != null && !WorldEditCommandsHelper.isAir(cur)) {
                            WorldEditCommandsHelper.setBlockIfWithin(context.getSession(), context.getWorldAccess(),
                                context.getActiveMask(), context.getGlobalMask(), BlockPos3i.of(x, y, z), air);
                            affected++;
                        }
                    }
                }
            }
        }

        final int count = affected;
        return context.getSession().commit().thenApply(r ->
            new CommandResult(true, String.format("Deform: removed %d blocks using expression '%s'", count, expression))
        );
    }

    @Override
    public String getUsageMessage() {
        return "Usage: deform <expression>\nExample: deform x^2+z^2 < 100";
    }
}
