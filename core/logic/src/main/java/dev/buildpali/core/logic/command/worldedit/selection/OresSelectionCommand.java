package dev.buildpali.core.logic.command.worldedit.selection;

import dev.buildpali.core.logic.command.worldedit.CommandResult;
import dev.buildpali.core.logic.command.worldedit.WorldEditCommandsHelper;

import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.command.worldedit.selection.SelectionCommandContext.SelectionBounds;
import dev.buildpali.core.logic.edit.mask.Mask;
import dev.buildpali.core.logic.edit.mask.MaskBinding;
import dev.buildpali.core.logic.edit.mask.MaskParser;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.CompletableFuture;
import java.util.HashMap;

/**
 * FastAsyncWorldEdit's //ores: the overworld's ores through the selection, about as the world
 * generator spreads them — per 16×16 column, in each ore's height band, in veins that grow
 * through the blocks the mask allows (stone and its kin by default; anything else, like the
 * dirt and wood BuildPali's single-ore command replaced, is left alone). Where the vein runs
 * through deepslate or tuff the ore is its deepslate variant.
 * Usage: ores [mask]
 */
public class OresSelectionCommand implements SelectionCommand {

    public static final String DEFAULT_MASK = "stone|deepslate|tuff|granite|diorite|andesite";

    /** name, vein size, veins per 16×16 column, lowest y, highest y (Minecraft 1.18+, simplified). */
    private static final Object[][] ORES = {
        {"coal", 17, 20, 0, 192}, {"iron", 9, 20, -64, 72}, {"copper", 10, 16, -16, 112},
        {"gold", 9, 4, -64, 32}, {"redstone", 8, 8, -64, 16}, {"lapis", 7, 2, -64, 64},
        {"diamond", 8, 1, -64, 16}, {"emerald", 3, 1, -16, 320},
    };

    @Override
    public String getId() {
        return "ores";
    }

    @Override
    public String getPatternString() {
        return "^(?://|/?bp\\s+)?ores(?:\\s+(\\S+))?$";
    }

    @Override
    public CompletableFuture<CommandResult> execute(SelectionCommandContext context) {
        if (!context.hasSelection()) {
            return CompletableFuture.completedFuture(CommandResult.refused("msg.engine.no_selection"));
        }
        String maskText = context.getGroup(1) != null ? context.getGroup(1) : DEFAULT_MASK;
        Mask mask;
        try {
            mask = MaskBinding.bind(MaskParser.parse(maskText), context.getWorldAccess(),
                context.getSelectionPos1(), context.getSelectionPos2(), context.getSelectionPos1(),
                context.getSession() != null ? context.getSession().getSourceId() : null,
                context.getSession() != null ? context.getSession().seed() : 0L);
        } catch (RuntimeException e) {
            return CompletableFuture.completedFuture(CommandResult.refused("msg.engine.bad_mask", "detail", e));
        }
        SelectionBounds b = context.getBounds();
        double columns = (double) (b.maxX() - b.minX() + 1) * (b.maxZ() - b.minZ() + 1) / 256.0;
        Random rng = new Random(context.getSession().seed());
        Map<String, Integer> placed = new LinkedHashMap<String, Integer>();
        Map<BlockPos3i, Boolean> taken = new HashMap<BlockPos3i, Boolean>();
        int total = 0;
        for (Object[] ore : ORES) {
            String name = (String) ore[0];
            int size = (Integer) ore[1], perColumn = (Integer) ore[2], lo = (Integer) ore[3], hi = (Integer) ore[4];
            int y0 = Math.max(lo, b.minY()), y1 = Math.min(hi, b.maxY());
            if (y0 > y1) continue;
            double share = (double) (y1 - y0 + 1) / (hi - lo + 1);
            double expected = perColumn * columns * share;
            int veins = (int) expected + (rng.nextDouble() < expected - (int) expected ? 1 : 0);
            int n = 0;
            for (int v = 0; v < veins; v++) {
                int x = b.minX() + rng.nextInt(b.maxX() - b.minX() + 1);
                int y = y0 + rng.nextInt(y1 - y0 + 1);
                int z = b.minZ() + rng.nextInt(b.maxZ() - b.minZ() + 1);
                for (int s = 0; s < size; s++) {
                    if (x >= b.minX() && x <= b.maxX() && y >= b.minY() && y <= b.maxY() && z >= b.minZ() && z <= b.maxZ()) {
                        BlockPos3i p = BlockPos3i.of(x, y, z);
                        if (!taken.containsKey(p)) {
                            Block cur = context.getWorldAccess().getBlock(p);
                            String id = cur != null ? cur.getId() : "minecraft:air";
                            if (mask.test(p, id)) {
                                boolean deep = id.endsWith(":deepslate") || id.endsWith(":tuff");
                                Block oreBlock = context.getBlockProvider().getBlock(
                                    "minecraft:" + (deep ? "deepslate_" : "") + name + "_ore");
                                if (oreBlock != null) {
                                    WorldEditCommandsHelper.setBlockIfWithin(context.getSession(), context.getWorldAccess(),
                                        context.getActiveMask(), context.getGlobalMask(), p, oreBlock);
                                    taken.put(p, Boolean.TRUE);
                                    n++;
                                }
                            }
                        }
                    }
                    // the vein wanders a block at a time
                    switch (rng.nextInt(6)) {
                        case 0: x++; break;
                        case 1: x--; break;
                        case 2: y++; break;
                        case 3: y--; break;
                        case 4: z++; break;
                        default: z--;
                    }
                }
            }
            if (n > 0) placed.put(name, n);
            total += n;
        }
        final int count = total;
        final String detail = placed.toString();
        return context.getSession().commit().thenApply(r ->
            new CommandResult(true, String.format("Ores: %d blocks %s", count, detail)));
    }

    @Override
    public String getUsageMessage() {
        return "Usage: ores [mask]  (the overworld's ores through the selection; stone and its kin by default)";
    }
}
