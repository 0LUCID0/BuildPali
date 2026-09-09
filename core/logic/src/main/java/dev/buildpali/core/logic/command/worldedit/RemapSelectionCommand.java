package dev.buildpali.core.logic.command.worldedit;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;


import java.util.concurrent.CompletableFuture;

/**
 * Remap command - replaces material-based block variants.
 * Usage: /bp remap <material1> <material2>
 * Example: /bp remap oak spruce (replaces oak_log, oak_planks, etc. with spruce variants)
 */
public class RemapSelectionCommand implements SelectionCommand {

    @Override
    public String getId() {
        return "remap";
    }

    @Override
    public String getPatternString() {
        return "^(?://|/?bp\\s+)?remap\\s+(\\w+)\\s+(\\w+)$";
    }

    @Override
    public CompletableFuture<CommandResult> execute(SelectionCommandContext context) {
        if (!context.hasSelection()) {
            return CompletableFuture.completedFuture(
                new CommandResult(false, "No selection! Use /bp pos1 and /bp pos2 to make a selection")
            );
        }

        String fromMaterial = context.getGroup(1);
        String toMaterial = context.getGroup(2);

        return executeRemap(context, fromMaterial, toMaterial);
    }

    @Override
    public String getUsageMessage() {
        return "Usage: /bp remap <material1> <material2>\n" +
                "Replaces material-based block variants (e.g., oak_log → spruce_log).\n" +
                "Example: /bp remap oak spruce\n" +
                "  Replaces: oak_log→spruce_log, oak_planks→spruce_planks, etc.\n" +
                "Example: /bp remap stone deepslate\n" +
                "Note: Requires a selection (use /bp pos1 and /bp pos2)";
    }

    private CompletableFuture<CommandResult> executeRemap(
            SelectionCommandContext context,
            String fromMaterial,
            String toMaterial) {

        SelectionCommandContext.SelectionBounds bounds = context.getBounds();

        // Common suffixes for material variants
        String[] suffixes = {
            "", "_log", "_wood", "_planks", "_slab", "_stairs", "_fence", "_fence_gate",
            "_door", "_trapdoor", "_button", "_pressure_plate", "_sign", "_wall_sign",
            "_hanging_sign", "_wall_hanging_sign", "_boat", "_chest_boat",
            "_leaves", "_sapling", "_bark", "_wall", "_bricks", "_brick_slab",
            "_brick_stairs", "_brick_wall", "_tiles", "_tile_slab", "_tile_stairs",
            "_tile_wall", "_pillar", "_chiseled"
        };

        // Build remap table
        Map<String, Block> remapTable = new HashMap<>();
        int mappingCount = 0;

        for (String suffix : suffixes) {
            String fromBlock = fromMaterial + suffix;
            String toBlock = toMaterial + suffix;

            Block fromBlockObj = context.getBlockProvider().getBlock(fromBlock);
            Block toBlockObj = context.getBlockProvider().getBlock(toBlock);

            if (fromBlockObj != null && toBlockObj != null) {
                remapTable.put(fromBlock.toLowerCase(Locale.ROOT), toBlockObj);
                mappingCount++;
            }
        }

        if (remapTable.isEmpty()) {
            return CompletableFuture.completedFuture(
                new CommandResult(false, "No valid block mappings found for " + fromMaterial + " → " + toMaterial)
            );
        }

        // Apply remap
        int remappedCount = 0;
        for (int x = bounds.minX(); x <= bounds.maxX(); x++) {
            for (int y = bounds.minY(); y <= bounds.maxY(); y++) {
                for (int z = bounds.minZ(); z <= bounds.maxZ(); z++) {
                    BlockPos3i pos = BlockPos3i.of(x, y, z);
                    Block currentBlock = context.getWorldAccess().getBlock(pos);

                    if (currentBlock != null) {
                        String blockId = currentBlock.getId().toLowerCase(Locale.ROOT);
                        Block target = remapTable.get(blockId);
                        if (target != null) {
                            context.getSession().setBlock(pos, target);
                            remappedCount++;
                        }
                    }
                }
            }
        }

        final int count = remappedCount;
        final int mappings = mappingCount;
        return context.getSession().commit().thenApply(result ->
            new CommandResult(true, String.format(
                "Remapped %s → %s (%d mappings, %d blocks remapped)",
                fromMaterial, toMaterial, mappings, count
            ))
        );
    }
}
