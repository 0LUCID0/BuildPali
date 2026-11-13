package dev.buildpali.core.logic.command.worldedit.selection;

import dev.buildpali.core.logic.command.worldedit.BlockProvider;
import dev.buildpali.core.logic.command.worldedit.CommandResult;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;


import java.util.concurrent.CompletableFuture;
import dev.buildpali.core.logic.edit.remap.MaterialRemapper;
import java.util.LinkedHashMap;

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
        return "^(?://|/?bp\\s+)?remap\\s+([a-zA-Z0-9_:]+)(?:\\s+|>|\\s*>\\s*)([a-zA-Z0-9_:]+)$";
    }

    @Override
    public CompletableFuture<CommandResult> execute(SelectionCommandContext context) {
        if (!context.hasSelection()) {
            return CompletableFuture.completedFuture(
                CommandResult.refused("msg.engine.no_selection")
            );
        }

        String rawFrom = context.getGroup(1);
        String rawTo = context.getGroup(2);

        String fromMaterial = MaterialRemapper.normalizeToken(rawFrom);
        String toMaterial = MaterialRemapper.normalizeToken(rawTo);

        if (fromMaterial.isEmpty()) fromMaterial = rawFrom;
        if (toMaterial.isEmpty()) toMaterial = rawTo;

        return executeRemap(context, fromMaterial, toMaterial);
    }

    @Override
    public String getUsageMessage() {
        return "Usage: /bp remap <material1> <material2> or /bp remap <material1>><material2>\n" +
                "Replaces material-based block variants (vanilla & modded).\n" +
                "Example: /bp remap oaks>birches\n" +
                "  Replaces: oak_log→birch_log, oak_planks→birch_planks, oak_stairs→birch_stairs, etc.\n" +
                "Example: /bp remap biomesoplenty:fir biomesoplenty:redwood\n" +
                "Example: /bp remap reds>blues\n" +
                "  Replaces: red_wool→blue_wool, red_concrete→blue_concrete, red_terracotta→blue_terracotta, etc.\n" +
                "Example: /bp remap stone deepslate\n" +
                "Note: Requires a selection (use /bp pos1 and /bp pos2)";
    }

    private static Block safeGetBlock(BlockProvider provider, String blockName) {
        if (provider == null || blockName == null || blockName.isEmpty()) return null;
        try {
            return provider.getBlock(blockName);
        } catch (Exception ignored) {
            return null;
        }
    }

    private CompletableFuture<CommandResult> executeRemap(
            SelectionCommandContext context,
            String fromMaterial,
            String toMaterial) {

        SelectionCommandContext.SelectionBounds bounds = context.getBounds();

        // Parse namespaces and tokens
        String fNs = null;
        String fToken = fromMaterial;
        int fCol = fromMaterial.indexOf(':');
        if (fCol >= 0) {
            fNs = fromMaterial.substring(0, fCol);
            fToken = fromMaterial.substring(fCol + 1);
        }

        String tNs = null;
        String tToken = toMaterial;
        int tCol = toMaterial.indexOf(':');
        if (tCol >= 0) {
            tNs = toMaterial.substring(0, tCol);
            tToken = toMaterial.substring(tCol + 1);
        }

        final String finalFNs = fNs;
        final String finalFToken = fToken.toLowerCase(Locale.ROOT);
        final String finalTNs = tNs;
        final String finalTToken = tToken.toLowerCase(Locale.ROOT);

        // Dynamic resolution cache: originalId -> target Block (or null if not remappable)
        Map<String, Block> resolvedCache = new HashMap<>();
        Map<String, String> mappedSummary = new LinkedHashMap<>();

        int remappedCount = 0;

        for (int x = bounds.minX(); x <= bounds.maxX(); x++) {
            for (int y = bounds.minY(); y <= bounds.maxY(); y++) {
                for (int z = bounds.minZ(); z <= bounds.maxZ(); z++) {
                    BlockPos3i pos = BlockPos3i.of(x, y, z);
                    Block currentBlock = context.getWorldAccess().getBlock(pos);

                    if (currentBlock == null) continue;
                    String blockId = currentBlock.getId();
                    if (blockId == null || Block.isAirId(blockId)) continue;

                    String lowerId = blockId.toLowerCase(Locale.ROOT);

                    // Check if already resolved
                    if (resolvedCache.containsKey(lowerId)) {
                        Block targetTemplate = resolvedCache.get(lowerId);
                        if (targetTemplate != null) {
                            Block placed = applyProperties(targetTemplate, currentBlock.getProperties());
                            context.getSession().setBlock(pos, placed);
                            remappedCount++;
                        }
                        continue;
                    }

                    // Dynamically resolve target block for this ID
                    int colon = lowerId.indexOf(':');
                    String blockNs = colon >= 0 ? lowerId.substring(0, colon) : "minecraft";
                    String blockPath = colon >= 0 ? lowerId.substring(colon + 1) : lowerId;

                    // If fromMaterial specified a namespace, verify it matches
                    if (finalFNs != null && !blockNs.equalsIgnoreCase(finalFNs)) {
                        resolvedCache.put(lowerId, null);
                        continue;
                    }

                    // Check if blockPath contains fromToken
                    int idx = blockPath.indexOf(finalFToken);
                    if (idx < 0) {
                        resolvedCache.put(lowerId, null);
                        continue;
                    }

                    // Dynamically compute target candidate IDs
                    String newPath = blockPath.substring(0, idx) + finalTToken + blockPath.substring(idx + finalFToken.length());

                    String targetNs = finalTNs != null ? finalTNs : (finalFNs != null && !finalFNs.equals("minecraft") ? "minecraft" : blockNs);
                    String candidate1 = targetNs + ":" + newPath;
                    String candidate2 = newPath;

                    Block targetBlock = safeGetBlock(context.getBlockProvider(), candidate1);
                    if (targetBlock == null && !candidate1.equals(candidate2)) {
                        targetBlock = safeGetBlock(context.getBlockProvider(), candidate2);
                    }
                    if (targetBlock == null && finalTNs == null && !targetNs.equals("minecraft")) {
                        targetBlock = safeGetBlock(context.getBlockProvider(), "minecraft:" + newPath);
                    }

                    if (targetBlock != null) {
                        resolvedCache.put(lowerId, targetBlock);
                        mappedSummary.put(blockId, targetBlock.getId());
                        Block placed = applyProperties(targetBlock, currentBlock.getProperties());
                        context.getSession().setBlock(pos, placed);
                        remappedCount++;
                    } else {
                        resolvedCache.put(lowerId, null);
                    }
                }
            }
        }

        if (mappedSummary.isEmpty()) {
            return CompletableFuture.completedFuture(
                CommandResult.refused("msg.engine.remap_none", "from", fromMaterial, "to", toMaterial)
            );
        }

        final int count = remappedCount;
        final int uniqueTypes = mappedSummary.size();
        return context.getSession().commit().thenApply(result ->
            new CommandResult(true, String.format(
                "Dynamically remapped %s → %s (%d block types, %d blocks replaced)",
                fromMaterial, toMaterial, uniqueTypes, count
            ))
        );
    }

    private static Block applyProperties(Block target, Map<String, String> properties) {
        if (properties == null || properties.isEmpty()) return target;
        Block current = target;
        for (Map.Entry<String, String> entry : properties.entrySet()) {
            try {
                current = current.withProperty(entry.getKey(), entry.getValue());
            } catch (Exception ignored) {
            }
        }
        return current;
    }
}
