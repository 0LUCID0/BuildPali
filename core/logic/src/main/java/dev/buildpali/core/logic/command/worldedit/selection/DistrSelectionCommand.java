package dev.buildpali.core.logic.command.worldedit.selection;

import dev.buildpali.core.logic.command.worldedit.CommandResult;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import java.util.TreeMap;


import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.command.worldedit.selection.SelectionCommandContext.SelectionBounds;

import java.util.concurrent.CompletableFuture;

/**
 * Reports which block types make up the selection, most common first, with counts out of the total.
 * Usage: distr
 */
public class DistrSelectionCommand implements SelectionCommand {

    @Override
    public String getId() {
        return "distr";
    }

    @Override
    public String getPatternString() {
        return "^distr$";
    }

    @Override
    public CompletableFuture<CommandResult> execute(SelectionCommandContext context) {
        if (!context.hasSelection()) {
            return CompletableFuture.completedFuture(CommandResult.refused("msg.engine.no_selection"));
        }

        SelectionBounds bounds = context.getBounds();
        Map<String, Integer> counts = new TreeMap<>();
        int total = 0;

        for (int x = bounds.minX(); x <= bounds.maxX(); x++) {
            for (int y = bounds.minY(); y <= bounds.maxY(); y++) {
                for (int z = bounds.minZ(); z <= bounds.maxZ(); z++) {
                    Block b = context.getWorldAccess().getBlock(BlockPos3i.of(x, y, z));
                    String id = (b != null) ? b.getId() : "minecraft:air";
                    counts.merge(id, 1, Integer::sum);
                    total++;
                }
            }
        }

        List<Entry<String, Integer>> sorted = new ArrayList<>(counts.entrySet());
        sorted.sort((a, b) -> Integer.compare(b.getValue(), a.getValue()));

        StringBuilder sb = new StringBuilder();
        sb.append(String.format("Distribution (%d total):\n", total));
        int shown = Math.min(10, sorted.size());
        for (int i = 0; i < shown; i++) {
            Entry<String, Integer> e = sorted.get(i);
            sb.append(String.format("  %s: %d (%.1f%%)\n", e.getKey(), e.getValue(), 100.0*e.getValue()/total));
        }
        if (sorted.size() > 10) sb.append("  ... (showing top 10)");
        return CompletableFuture.completedFuture(new CommandResult(true, sb.toString().trim()));
    }

    @Override
    public String getUsageMessage() {
        return "Usage: distr\nExample: distr";
    }
}
