package dev.buildpali.core.logic.command.worldedit.selection;

import dev.buildpali.core.logic.command.worldedit.CommandResult;
import dev.buildpali.api.world.Block;
import dev.buildpali.core.logic.edit.pattern.PatternParser;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;


import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.command.worldedit.selection.SelectionCommandContext.SelectionBounds;

import java.util.concurrent.CompletableFuture;
import dev.buildpali.api.edit.pattern.Pattern;

/**
 * Fills height bands of the selection with given blocks, one block per y range, for strata and layered terrain.
 * Usage: layers <spec>
 */
public class LayersSelectionCommand implements SelectionCommand {

    @Override
    public String getId() {
        return "layers";
    }

    @Override
    public String getPatternString() {
        return "^layers\\s+(.+)$";
    }

    private static final java.util.regex.Pattern LAYER_SPEC_PATTERN =
            java.util.regex.Pattern.compile("(?:y\\s*=\\s*)?(\\d+)-(\\d+)\\s*:\\s*(.+)");

    private static final java.util.regex.Pattern COMMA_PATTERN = java.util.regex.Pattern.compile(",");

    @Override
    public CompletableFuture<CommandResult> execute(SelectionCommandContext context) {
        if (!context.hasSelection()) {
            return CompletableFuture.completedFuture(CommandResult.refused("msg.engine.no_selection"));
        }

        String spec = context.getGroup(1).trim();
        List<int[]> ranges = new ArrayList<>();
        List<Pattern> patterns = new ArrayList<>();

        for (String part : COMMA_PATTERN.split(spec)) {
            part = part.trim();
            Matcher m = LAYER_SPEC_PATTERN.matcher(part);
            if (!m.matches()) {
                return CompletableFuture.completedFuture(
                    CommandResult.refused("msg.engine.bad_layer", "spec", part)
                );
            }
            int lo = Integer.parseInt(m.group(1));
            int hi = Integer.parseInt(m.group(2));
            String blockStr = m.group(3).trim();
            try {
                Pattern p =
                        PatternParser.parse(blockStr, context.getBlockProvider()::getBlock);
                ranges.add(new int[]{lo, hi});
                patterns.add(p);
            } catch (Exception e) {
                return CompletableFuture.completedFuture(
                    CommandResult.refused("msg.engine.bad_block", "block", blockStr, "detail", e)
                );
            }
        }

        SelectionBounds bounds = context.getBounds();
        int placed = 0;

        for (int x = bounds.minX(); x <= bounds.maxX(); x++) {
            for (int y = bounds.minY(); y <= bounds.maxY(); y++) {
                for (int z = bounds.minZ(); z <= bounds.maxZ(); z++) {
                    for (int i = 0; i < ranges.size(); i++) {
                        int lo = ranges.get(i)[0], hi = ranges.get(i)[1];
                        if (y >= lo && y <= hi) {
                            if (context.getActiveMask() != null || context.getGlobalMask() != null) {
                                BlockPos3i pos = BlockPos3i.of(x, y, z);
                                Block cur = context.getWorldAccess().getBlock(pos);
                                String curId = cur != null ? cur.getId() : "minecraft:air";
                                if (context.getActiveMask() != null && !context.getActiveMask().test(pos, curId)) continue;
                                if (context.getGlobalMask() != null && !context.getGlobalMask().test(pos, curId)) continue;
                            }
                            context.getSession().setBlockWithPattern(BlockPos3i.of(x, y, z), patterns.get(i));
                            placed++;
                            break;
                        }
                    }
                }
            }
        }

        final int count = placed;
        return context.getSession().commit().thenApply(r ->
            new CommandResult(true, String.format("Layers applied: %d blocks", count))
        );
    }

    @Override
    public String getUsageMessage() {
        return "Usage: layers y=start-end:block,y=start-end:block,...\nExample: layers y=0-10:stone,y=11-20:grass_block";
    }
}
