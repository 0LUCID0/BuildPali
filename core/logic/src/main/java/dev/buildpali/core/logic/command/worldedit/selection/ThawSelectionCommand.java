package dev.buildpali.core.logic.command.worldedit.selection;

import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.command.worldedit.BlockProvider;
import dev.buildpali.core.logic.command.worldedit.CommandResult;
import dev.buildpali.core.logic.command.worldedit.WorldEditCommandsHelper;
import dev.buildpali.core.logic.command.worldedit.selection.SelectionCommandContext.SelectionBounds;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

/**
 * Thaw selection command (melts snow and ice).
 * Usage: /bp thaw
 *
 * <p>Snow becomes air and ice becomes water; every other block is left as it is. It used to queue a
 * remap change per position with no block, which the batch packer wrote as palette id 0 everywhere.</p>
 */
public class ThawSelectionCommand implements SelectionCommand {

    private static final Map<String, String> THAW_TABLE = new HashMap<>();
    static {
        THAW_TABLE.put("snow", "air");
        THAW_TABLE.put("snow_block", "air");
        THAW_TABLE.put("powder_snow", "air");
        THAW_TABLE.put("ice", "water");
        THAW_TABLE.put("packed_ice", "water");
        THAW_TABLE.put("blue_ice", "water");
        THAW_TABLE.put("frosted_ice", "water");
    }

    @Override
    public String getId() {
        return "thaw";
    }

    @Override
    public String getPatternString() {
        return "^(?://|/?bp\\s+)?thaw$";
    }

    @Override
    public CompletableFuture<CommandResult> execute(SelectionCommandContext context) {
        if (!context.hasSelection()) {
            return CompletableFuture.completedFuture(CommandResult.refused("msg.engine.no_selection"));
        }

        Map<String, Block> resolved = new HashMap<>();
        SelectionBounds bounds = context.getBounds();
        for (int x = bounds.minX(); x <= bounds.maxX(); x++) {
            for (int y = bounds.minY(); y <= bounds.maxY(); y++) {
                for (int z = bounds.minZ(); z <= bounds.maxZ(); z++) {
                    BlockPos3i pos = BlockPos3i.of(x, y, z);
                    Block current = context.getWorldAccess().getBlock(pos);
                    String targetName = targetFor(current);
                    if (targetName == null) continue;
                    Block target = resolved.computeIfAbsent(targetName,
                        n -> resolve(context.getBlockProvider(), n));
                    if (target == null) continue;
                    WorldEditCommandsHelper.setBlockIfWithin(context.getSession(), context.getWorldAccess(),
                        context.getActiveMask(), context.getGlobalMask(), pos, target);
                }
            }
        }

        return context.getSession().commit().thenApply(result ->
            new CommandResult(true, String.format("Thawed %d blocks (snow/ice cleared)", result.getSuccessCount()))
        );
    }

    /** The bare name a block thaws into, or null when it does not thaw. */
    static String targetFor(Block block) {
        if (block == null || block.getId() == null) return null;
        String id = block.getId().toLowerCase(Locale.ROOT);
        int colon = id.indexOf(':');
        String path = colon >= 0 ? id.substring(colon + 1) : id;
        return THAW_TABLE.get(path);
    }

    private static Block resolve(BlockProvider provider, String name) {
        if (provider == null) return null;
        Block b = provider.getBlock("minecraft:" + name);
        return b != null ? b : provider.getBlock(name);
    }

    @Override
    public String getUsageMessage() {
        return "Usage: /bp thaw\nExample: /bp thaw";
    }
}
