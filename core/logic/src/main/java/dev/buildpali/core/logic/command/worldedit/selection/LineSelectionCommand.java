package dev.buildpali.core.logic.command.worldedit.selection;

import dev.buildpali.core.logic.command.worldedit.CommandResult;

import dev.buildpali.api.edit.pattern.Pattern;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.edit.pattern.PatternParser;
import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.CompletableFuture;

/**
 * Line command - a straight line from the selection's first corner to its second.
 * Usage: /bp line <block> [thickness]
 *
 * <p>"edit line" and the editor's line tool sent this word, and nothing answered it ("Unknown command").</p>
 */
public class LineSelectionCommand implements SelectionCommand {

    @Override
    public String getId() {
        return "line";
    }

    @Override
    public String getPatternString() {
        return "^(?://|/?bp\\s+)?line\\s+(\\S+)(?:\\s+(\\d+))?$";
    }

    @Override
    public CompletableFuture<CommandResult> execute(SelectionCommandContext context) {
        BlockPos3i a = context.getSelectionPos1(), b = context.getSelectionPos2();
        if (!context.hasSelection() || a == null || b == null) {
            return CompletableFuture.completedFuture(
                CommandResult.refused("msg.engine.no_selection")
            );
        }
        Pattern pattern;
        try {
            pattern = PatternParser.parse(context.getGroup(1), context.getBlockProvider()::getBlock);
        } catch (IllegalArgumentException e) {
            return CompletableFuture.completedFuture(CommandResult.refused("msg.engine.bad_pattern", "detail", e));
        }
        String t = context.getGroup(2);
        int thickness = t == null ? 0 : Math.min(10, Integer.parseInt(t));

        Set<Long> done = new HashSet<Long>();
        int dx = b.getX() - a.getX(), dy = b.getY() - a.getY(), dz = b.getZ() - a.getZ();
        int steps = Math.max(Math.abs(dx), Math.max(Math.abs(dy), Math.abs(dz)));
        for (int i = 0; i <= steps; i++) {
            double f = steps == 0 ? 0 : (double) i / steps;
            int x = (int) Math.round(a.getX() + dx * f);
            int y = (int) Math.round(a.getY() + dy * f);
            int z = (int) Math.round(a.getZ() + dz * f);
            for (int ox = -thickness; ox <= thickness; ox++) {
                for (int oy = -thickness; oy <= thickness; oy++) {
                    for (int oz = -thickness; oz <= thickness; oz++) {
                        if (ox * ox + oy * oy + oz * oz > thickness * thickness) continue;
                        int px = x + ox, py = y + oy, pz = z + oz;
                        long key = ((long) px & 0x3FFFFFFL) << 38 | ((long) pz & 0x3FFFFFFL) << 12 | ((long) py & 0xFFFL);
                        if (done.add(key)) context.getSession().setBlockWithPattern(BlockPos3i.of(px, py, pz), pattern);
                    }
                }
            }
        }
        final int count = done.size();
        return context.getSession().commit().thenApply(result ->
            new CommandResult(true, String.format("Drew a line of %d blocks", count)));
    }

    @Override
    public String getUsageMessage() {
        return "Usage: /bp line <block> [thickness]\n" +
                "A straight line from the selection's first corner to its second.\n" +
                "Example: /bp line stone";
    }
}
