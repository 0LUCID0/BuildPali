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
import dev.buildpali.core.logic.edit.PlatformBlockInfo;
import java.util.function.Function;

/**
 * Changes material or form across a selection while retaining unmatched blocks.
 */
public class RemapSelectionCommand implements SelectionCommand {

    @Override
    public String getId() {
        return "remap";
    }

    @Override
    public String getPatternString() {
        return "^(?://|/?bp\\s+)?remap\\s+(?:(form)\\s+|(?:material\\s+)?)([a-zA-Z0-9_:]+)(?:\\s+|\\s*>\\s*)([a-zA-Z0-9_:]+)$";
    }

    @Override
    public CompletableFuture<CommandResult> execute(SelectionCommandContext context) {
        if (!context.hasSelection()) {
            return CompletableFuture.completedFuture(
                CommandResult.refused("msg.engine.no_selection")
            );
        }

        String rawFrom = context.getGroup(2);
        String rawTo = context.getGroup(3);
        if (context.getGroup(1) != null) {
            return applyRemap(context, rawFrom, rawTo, id -> {
                String target = PlatformBlockInfo.get().formVariant(id, rawFrom, rawTo);
                return safeGetBlock(context.getBlockProvider(), target);
            }, false);
        }

        String fromMaterial = materialName(rawFrom);
        String toMaterial = materialName(rawTo);

        if (fromMaterial.isEmpty()) fromMaterial = rawFrom;
        if (toMaterial.isEmpty()) toMaterial = rawTo;

        return executeRemap(context, fromMaterial, toMaterial);
    }

    @Override
    public String getUsageMessage() {
        return "/bp edit remap material <from> <to>\n/bp edit remap form <from> <to>";
    }

    private static String materialName(String input) {
        return PlatformBlockInfo.get().blockExists(PlatformBlockInfo.namespaced(input))
            ? input : MaterialRemapper.normalizeToken(input);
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

        return applyRemap(context, fromMaterial, toMaterial, lowerId -> {
            int colon = lowerId.indexOf(':');
            String blockNs = colon >= 0 ? lowerId.substring(0, colon) : "minecraft";
            String blockPath = colon >= 0 ? lowerId.substring(colon + 1) : lowerId;

            // If fromMaterial specified a namespace, verify it matches
            if (finalFNs != null && !blockNs.equalsIgnoreCase(finalFNs)) {
                return null;
            }

            String targetNs = finalTNs != null ? finalTNs : blockNs;
            String counterpart = PlatformBlockInfo.get().materialVariant(lowerId,
                blockNs + ":" + finalFToken, targetNs + ":" + finalTToken);
            if (counterpart != null) return safeGetBlock(context.getBlockProvider(), counterpart);

            // Unregistered roles such as logs, leaves and signs use a whole material prefix.
            String prefix = blockPath.startsWith("stripped_") ? "stripped_" : blockPath.startsWith("potted_") ? "potted_" : "";
            String role = blockPath.substring(prefix.length());
            if (!role.equals(finalFToken) && !role.startsWith(finalFToken + "_")) return null;
            String suffix = role.substring(finalFToken.length());
            if (suffix.equals("_log") || suffix.equals("_stem")) {
                suffix = finalTToken.equals("warped") || finalTToken.equals("crimson") ? "_stem" : "_log";
            } else if (suffix.equals("_wood") || suffix.equals("_hyphae")) {
                suffix = finalTToken.equals("warped") || finalTToken.equals("crimson") ? "_hyphae" : "_wood";
            } else if (suffix.equals("_sapling") || suffix.equals("_propagule")) {
                suffix = finalTToken.equals("mangrove") ? "_propagule" : "_sapling";
            }
            String newPath = prefix + finalTToken + suffix;
            String candidate1 = targetNs + ":" + newPath;
            if (PlatformBlockInfo.get().blockExists(candidate1)) return safeGetBlock(context.getBlockProvider(), candidate1);
            String fallback = "minecraft:" + newPath;
            if (finalTNs == null && !targetNs.equals("minecraft") && PlatformBlockInfo.get().blockExists(fallback)) {
                return safeGetBlock(context.getBlockProvider(), fallback);
            }
            return null;
        }, true);
    }

    private CompletableFuture<CommandResult> applyRemap(SelectionCommandContext context, String fromMaterial,
            String toMaterial, Function<String, Block> resolve, boolean preserveProperties) {
        SelectionCommandContext.SelectionBounds bounds = context.getBounds();
        Map<String, Block> targets = new HashMap<>();
        int remappedCount = 0;
        for (int x = bounds.minX(); x <= bounds.maxX(); x++) {
            for (int y = bounds.minY(); y <= bounds.maxY(); y++) {
                for (int z = bounds.minZ(); z <= bounds.maxZ(); z++) {
                    BlockPos3i pos = BlockPos3i.of(x, y, z);
                    Block current = context.getWorldAccess().getBlock(pos);
                    if (current == null || current.getId() == null || Block.isAirId(current.getId())) continue;
                    String id = current.getId().toLowerCase(Locale.ROOT);
                    if (!targets.containsKey(id)) targets.put(id, resolve.apply(id));
                    Block target = targets.get(id);
                    if (target == null) continue;
                    context.getSession().setBlock(pos, preserveProperties ? applyProperties(target, current.getProperties()) : target);
                    remappedCount++;
                }
            }
        }

        if (remappedCount == 0) {
            return CompletableFuture.completedFuture(
                CommandResult.refused("msg.engine.remap_none", "from", fromMaterial, "to", toMaterial)
            );
        }

        final int count = remappedCount;
        final long uniqueTypes = targets.values().stream().filter(java.util.Objects::nonNull).count();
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
