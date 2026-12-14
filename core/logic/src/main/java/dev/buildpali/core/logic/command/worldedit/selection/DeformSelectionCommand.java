package dev.buildpali.core.logic.command.worldedit.selection;

import dev.buildpali.core.logic.command.worldedit.CommandResult;
import dev.buildpali.core.logic.command.worldedit.WorldEditCommandsHelper;
import dev.buildpali.core.logic.expression.DeformExpression;
import dev.buildpali.core.logic.expression.ExpressionParser;


import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.command.worldedit.selection.SelectionCommandContext.SelectionBounds;

import java.util.concurrent.CompletableFuture;
import dev.buildpali.core.logic.expression.ExpressionBudget;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Reshapes the selection by x/y/z expressions: each block takes the block at its moved point, or a true/false test carves.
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
            return CompletableFuture.completedFuture(CommandResult.refused("msg.engine.no_selection"));
        }

        String rawInput = context.getGroup(1).trim();
        boolean raw = false;
        boolean offset = false;
        String expression = rawInput;
        int delim = rawInput.indexOf("-- ");
        if (delim >= 0) {
            String header = rawInput.substring(0, delim).trim();
            boolean validHeader = header.isEmpty();
            if (!validHeader) {
                validHeader = true;
                for (String tok : header.split("\\s+")) {
                    if ("raw=true".equals(tok)) raw = true;
                    else if ("origin=true".equals(tok)) offset = true;
                    else { validHeader = false; break; }
                }
            }
            if (validHeader) {
                expression = rawInput.substring(delim + 3).trim();
            } else {
                raw = false;
                offset = false;
            }
        }
        SelectionBounds bounds = context.getBounds();
        // WorldEdit's deform: statements that move x, y, z ("y-=0.2*sin(x*3)"), then each block
        // takes the block at its moved point. A plain true/false expression still carves.
        if (DeformExpression.isDeform(expression)) {
            return deform(context, bounds, expression, raw, offset);
        }
        if (!ExpressionParser.worldMasks(expression).isEmpty()) {
            // is() has no world here, and the carve below removes every block it can't evaluate
            return CompletableFuture.completedFuture(CommandResult.refused("msg.parse.expr.needs_world", "name", "is"));
        }
        double cx = (bounds.minX() + bounds.maxX()) / 2.0;
        double cy = (bounds.minY() + bounds.maxY()) / 2.0;
        double cz = (bounds.minZ() + bounds.maxZ()) / 2.0;

        RuntimeException exprError = ExpressionParser.validateError(expression);
        if (exprError != null) {
            return CompletableFuture.completedFuture(CommandResult.refused("msg.engine.bad_expression", "detail", exprError));
        }
        ExpressionParser parser = new ExpressionParser(expression);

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
        final String expr = expression;
        return context.getSession().commit().thenApply(r ->
            new CommandResult(true, String.format("Deform: removed %d blocks using expression '%s'", count, expr))
        );
    }

    /**
     * WorldEdit's //deform. Coordinates are the selection's unit cube (-1..1 on each axis, the
     * centre 0) unless {@code raw} (world coordinates) or {@code offset} (blocks from the
     * placement position). Every source is read before anything is written.
     */
    private CompletableFuture<CommandResult> deform(SelectionCommandContext context, SelectionBounds b,
                                                    String source, boolean raw, boolean offset) {
        DeformExpression deform;
        try {
            deform = DeformExpression.parse(source);
        } catch (IllegalArgumentException e) {
            return CompletableFuture.completedFuture(CommandResult.refused("msg.engine.bad_deform", "detail", e));
        }
        double zx, zy, zz, ux, uy, uz;
        if (raw) {
            zx = zy = zz = 0;
            ux = uy = uz = 1;
        } else if (offset && context.getPlacement() != null) {
            BlockPos3i p = context.getPlacement();
            zx = p.getX(); zy = p.getY(); zz = p.getZ();
            ux = uy = uz = 1;
        } else {
            zx = (b.minX() + b.maxX()) / 2.0; zy = (b.minY() + b.maxY()) / 2.0; zz = (b.minZ() + b.maxZ()) / 2.0;
            ux = Math.max(1, b.maxX() - zx); uy = Math.max(1, b.maxY() - zy); uz = Math.max(1, b.maxZ() - zz);
        }
        Map<BlockPos3i, Block> writes = new LinkedHashMap<BlockPos3i, Block>();
        double[] p = new double[3];
        try {
            for (int x = b.minX(); x <= b.maxX(); x++) {
                for (int y = b.minY(); y <= b.maxY(); y++) {
                    ExpressionBudget.check();   // the player's //timeout
                    for (int z = b.minZ(); z <= b.maxZ(); z++) {
                    p[0] = (x - zx) / ux; p[1] = (y - zy) / uy; p[2] = (z - zz) / uz;
                    try {
                        deform.apply(p);
                    } catch (RuntimeException e) {
                        continue;   // leaves that block
                    }
                    BlockPos3i from = BlockPos3i.of((int) Math.round(p[0] * ux + zx), (int) Math.round(p[1] * uy + zy),
                        (int) Math.round(p[2] * uz + zz));
                    BlockPos3i at = BlockPos3i.of(x, y, z);
                    if (from.equals(at)) continue;
                    Block src = context.getWorldAccess().getBlock(from);
                    writes.put(at, src != null ? src : context.getBlockProvider().getBlock("minecraft:air"));
                    }
                }
            }
        } catch (ExpressionBudget.TimeoutException e) {
            return CompletableFuture.completedFuture(CommandResult.refused("msg.engine.deform_timeout", "detail", e));
        }
        for (Map.Entry<BlockPos3i, Block> e : writes.entrySet()) {
            WorldEditCommandsHelper.setBlockIfWithin(context.getSession(), context.getWorldAccess(),
                context.getActiveMask(), context.getGlobalMask(), e.getKey(), e.getValue());
        }
        final int count = writes.size();
        return context.getSession().commit().thenApply(r ->
            new CommandResult(true, String.format("Deform: %d blocks moved by '%s'", count, source)));
    }

    @Override
    public String getUsageMessage() {
        return "Usage: deform <expression> [raw=true] [origin=true|-o] [mask=<mask>] [box=x1,y1,z1..x2,y2,z2]   e.g. deform y-=0.2*sin(x*5)\n"
            + "       deform \"x**2+z**2 < 100\"                                                                carves matching cells";
    }
}
