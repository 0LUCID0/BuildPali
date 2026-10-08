package dev.buildpali.core.logic.command.worldedit.selection;

import dev.buildpali.core.logic.command.worldedit.CommandResult;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

/**
 * Thaw selection command (melts snow and ice).
 * Usage: /bp thaw
 */
public class ThawSelectionCommand implements SelectionCommand {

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

        Map<String, String> remap = new HashMap<>();
        remap.put("snow", "air");
        remap.put("snow_block", "air");
        remap.put("powder_snow", "air");
        remap.put("ice", "water");
        remap.put("packed_ice", "water");
        remap.put("blue_ice", "water");
        remap.put("frosted_ice", "water");

        context.getSession().remapBlocks(remap, context.getSelectionPos1(), context.getSelectionPos2());

        return context.getSession().commit().thenApply(result ->
            new CommandResult(true, String.format("Thawed %d blocks (snow/ice cleared)", result.getSuccessCount()))
        );
    }

    @Override
    public String getUsageMessage() {
        return "Usage: /bp thaw\nExample: /bp thaw";
    }
}
