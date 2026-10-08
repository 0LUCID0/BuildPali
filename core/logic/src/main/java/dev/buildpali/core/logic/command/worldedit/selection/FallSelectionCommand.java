package dev.buildpali.core.logic.command.worldedit.selection;

import dev.buildpali.core.logic.command.worldedit.CommandResult;
import dev.buildpali.core.logic.command.worldedit.WorldEditCommandsHelper;

import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.command.worldedit.selection.SelectionCommandContext.SelectionBounds;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;

/**
 * FastAsyncWorldEdit's //fall: floating blocks in the selection fall — in every column the
 * blocks that aren't air settle, in order, onto whatever is under them, down to the
 * selection's bottom (the gravity brush over a whole selection).
 * Usage: /bp fall
 */
public class FallSelectionCommand implements SelectionCommand {

    @Override
    public String getId() {
        return "fall";
    }

    @Override
    public String getPatternString() {
        return "^(?://|/?bp\\s+)?fall$";
    }

    @Override
    public CompletableFuture<CommandResult> execute(SelectionCommandContext context) {
        if (!context.hasSelection()) {
            return CompletableFuture.completedFuture(CommandResult.refused("msg.engine.no_selection"));
        }
        SelectionBounds b = context.getBounds();
        Block air = context.getBlockProvider().getBlock("minecraft:air");
        int moved = 0;
        for (int x = b.minX(); x <= b.maxX(); x++) {
            for (int z = b.minZ(); z <= b.maxZ(); z++) {
                List<Block> column = new ArrayList<Block>();
                List<Block> before = new ArrayList<Block>();
                for (int y = b.minY(); y <= b.maxY(); y++) {
                    Block cur = context.getWorldAccess().getBlock(BlockPos3i.of(x, y, z));
                    before.add(cur);
                    if (cur != null && !WorldEditCommandsHelper.isAir(cur)) column.add(cur);
                }
                for (int i = 0; i < before.size(); i++) {
                    Block now = i < column.size() ? column.get(i) : air;
                    Block was = before.get(i);
                    boolean wasAir = was == null || WorldEditCommandsHelper.isAir(was);
                    boolean nowAir = now == null || WorldEditCommandsHelper.isAir(now);
                    if (wasAir && nowAir) continue;
                    if (!wasAir && !nowAir && was.getId().equals(now.getId()) && was.getProperties().equals(now.getProperties())) continue;
                    WorldEditCommandsHelper.setBlockIfWithin(context.getSession(), context.getWorldAccess(),
                        context.getActiveMask(), context.getGlobalMask(), BlockPos3i.of(x, b.minY() + i, z), now);
                    moved++;
                }
            }
        }
        final int count = moved;
        return context.getSession().commit().thenApply(r ->
            new CommandResult(true, String.format("Fall: %d blocks settled", count)));
    }

    @Override
    public String getUsageMessage() {
        return "Usage: fall  (floating blocks in the selection fall to what is under them)";
    }
}
