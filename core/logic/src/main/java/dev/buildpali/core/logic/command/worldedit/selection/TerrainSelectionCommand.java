package dev.buildpali.core.logic.command.worldedit.selection;

import dev.buildpali.api.edit.pattern.Pattern;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.command.worldedit.CommandResult;
import dev.buildpali.core.logic.command.worldedit.selection.SelectionCommandContext.SelectionBounds;
import dev.buildpali.core.logic.edit.pattern.PatternParser;
import dev.buildpali.core.logic.edit.terrain.TerrainArea;
import dev.buildpali.core.logic.edit.terrain.TerrainCells;
import dev.buildpali.core.logic.edit.terrain.TerrainErosion;
import dev.buildpali.core.logic.edit.terrain.TerrainFlatten;
import dev.buildpali.core.logic.edit.terrain.TerrainLayer;
import dev.buildpali.core.logic.edit.terrain.TerrainMorph;
import dev.buildpali.core.logic.edit.terrain.TerrainPaint;
import dev.buildpali.core.logic.edit.terrain.TerrainRaise;
import dev.buildpali.core.logic.edit.terrain.TerrainScatter;
import dev.buildpali.core.logic.edit.terrain.TerrainSplatter;
import java.util.HashMap;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.CompletableFuture;

/**
 * The terrain brushes' operations over the selection ({@code edit raise|lower|flatten|erode|scatter|splatter|layer|
 * morph|dilate}): the same operations the brushes run, on the selection's columns at full height
 * (COMMAND_STRUCTURE_DESIGN 2.9). Engine line: {@code terrain <op> <numbers...> [pattern]}.
 */
public class TerrainSelectionCommand implements SelectionCommand {

    @Override
    public String getId() {
        return "terrain";
    }

    @Override
    public String getPatternString() {
        return "^(?://|/?bp\\s+)?terrain\\s+(raise|flatten|erode|scatter|splatter|layer|morph|dilate)"
            + "((?:\\s+-?\\d+(?:\\.\\d+)?)*)(?:\\s+(\\S+))?$";
    }

    @Override
    public CompletableFuture<CommandResult> execute(SelectionCommandContext context) {
        if (!context.hasSelection()) {
            return CompletableFuture.completedFuture(CommandResult.refused("msg.engine.no_selection"));
        }
        String op = context.getGroup(1);
        String[] words = context.getGroup(2) == null ? new String[0] : context.getGroup(2).trim().split("\\s+");
        double[] n = new double[words.length];
        for (int i = 0; i < words.length; i++) n[i] = words[i].isEmpty() ? 0 : Double.parseDouble(words[i]);
        int needs = numbers(op);
        if ((words.length == 1 && words[0].isEmpty() ? 0 : words.length) != needs) {
            return CompletableFuture.completedFuture(new CommandResult(false, getUsageMessage()));
        }
        TerrainPaint paint = null;
        if (takesPattern(op)) {
            if (context.getGroup(3) == null) return CompletableFuture.completedFuture(new CommandResult(false, getUsageMessage()));
            Pattern pattern;
            try {
                pattern = PatternParser.parse(context.getGroup(3), context.getBlockProvider()::getBlock);
            } catch (IllegalArgumentException e) {
                return CompletableFuture.completedFuture(CommandResult.refused("msg.engine.bad_pattern", "detail", e));
            }
            paint = pos -> context.getSession().setBlockWithPattern(pos, pattern);
        }
        SelectionBounds b = context.getBounds();
        int edge = hasEdge(op) ? (int) n[1] : 0;
        TerrainArea area = TerrainArea.box(b.minX(), b.minY(), b.minZ(), b.maxX(), b.maxY(), b.maxZ(), edge);
        TerrainCells cells = cells(context);
        long seed = context.getSession() != null ? context.getSession().seed() : 0L;
        Random random = seed != 0L ? new Random(seed) : new Random();
        int count;
        switch (op) {
            case "raise": count = TerrainRaise.apply(area, cells, (int) n[0]); break;
            case "flatten": count = TerrainFlatten.apply(area, cells, (int) n[0]); break;
            case "erode": count = TerrainErosion.apply(area, cells, (int) n[0], random); break;
            case "scatter": count = TerrainScatter.apply(area, cells, paint, n[0] / 100.0, random); break;
            case "splatter": count = TerrainSplatter.apply(area, cells, paint, n[0] / 100.0, random); break;
            case "layer": count = TerrainLayer.apply(area, cells, paint, paint, paint, 0, (int) n[0], null); break;
            case "morph": count = TerrainMorph.apply(area, cells, (int) n[0], (int) n[1], (int) n[2], (int) n[3]); break;
            default: count = TerrainMorph.apply(area, cells, 5, 1, 2, 1); break;   // dilate, as the dilate brush
        }
        final int changed = count;
        return context.getSession().commit().thenApply(r ->
            new CommandResult(true, String.format("%s: %d blocks", op, changed)));
    }

    /** How many numbers each operation's line carries (an edge counts as one). */
    static int numbers(String op) {
        switch (op) {
            case "raise": case "flatten": case "erode": case "scatter": case "splatter": return 2;
            case "layer": return 1;
            case "morph": return 4;
            default: return 0;
        }
    }

    private static boolean hasEdge(String op) {
        return numbers(op) == 2;
    }

    private static boolean takesPattern(String op) {
        return op.equals("scatter") || op.equals("splatter") || op.equals("layer");
    }

    /**
     * The selection as terrain cells: reads see this edit's own earlier writes (an erosion pass sees the pass before),
     * writes go through the session, which keeps them to the selection and the masks.
     */
    static TerrainCells cells(SelectionCommandContext context) {
        Block air = context.getBlockProvider().getBlock("minecraft:air");
        Map<BlockPos3i, Block> written = new HashMap<BlockPos3i, Block>();
        return new TerrainCells() {
            @Override public Block get(BlockPos3i pos) {
                if (!written.isEmpty()) {
                    Block w = written.get(pos);
                    if (w != null) return w;
                }
                return context.getWorldAccess().getBlockSnapshot(pos.getX(), pos.getY(), pos.getZ());
            }
            @Override public Block get(int x, int y, int z) {
                if (!written.isEmpty()) {
                    Block w = written.get(BlockPos3i.of(x, y, z));
                    if (w != null) return w;
                }
                return context.getWorldAccess().getBlockSnapshot(x, y, z);
            }
            @Override public void set(BlockPos3i pos, Block block) {
                Block now = block == null ? air : block;
                written.put(pos, now);
                context.getSession().setBlock(pos, now);
            }
            @Override public boolean inBounds(BlockPos3i pos) { return true; }
            @Override public boolean inBounds(int x, int y, int z) { return true; }
            @Override public void readBox(int x0, int y0, int z0, int nx, int ny, int nz, Block[] out) {
                context.getWorldAccess().readBox(x0, y0, z0, nx, ny, nz, out);
                if (!written.isEmpty()) {
                    int nyNz = ny * nz;
                    for (Map.Entry<BlockPos3i, Block> e : written.entrySet()) {
                        BlockPos3i p = e.getKey();
                        int lx = p.getX() - x0, ly = p.getY() - y0, lz = p.getZ() - z0;
                        if (lx >= 0 && lx < nx && ly >= 0 && ly < ny && lz >= 0 && lz < nz) {
                            out[lx * nyNz + ly * nz + lz] = e.getValue();
                        }
                    }
                }
            }
        };
    }

    @Override
    public String getUsageMessage() {
        return "Usage: terrain raise|flatten|erode <n> <edge> | scatter|splatter <percent> <edge> <pattern>"
            + " | layer <depth> <pattern> | morph <erodeFaces> <erodePasses> <dilateFaces> <dilatePasses> | dilate";
    }
}
