package dev.buildpali.core.logic.command.worldedit.selection;

import dev.buildpali.core.logic.command.worldedit.CommandResult;
import dev.buildpali.core.logic.command.worldedit.WorldEditCommandsHelper;

import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.command.worldedit.selection.SelectionCommandContext.SelectionBounds;

import java.util.Random;
import java.util.concurrent.CompletableFuture;

/**
 * WorldEdit's //flora [density]: plants on the ground of {@code density}% of the selection's
 * columns — on a grass block short grass, now and then a poppy or a dandelion; on sand a dead
 * bush or a cactus, though most sand stays bare. A column's ground is its highest block that
 * isn't air, so a column that already has a plant on top is left alone.
 * {@code flora <radius> <density>} does the same in a cylinder around the player
 * (BuildPali's /bp generate flora); it needs no selection.
 */
public class FloraSelectionCommand implements SelectionCommand {

    private final Random random;

    public FloraSelectionCommand() {
        this(new Random());
    }

    FloraSelectionCommand(Random random) {
        this.random = random;
    }

    @Override
    public String getId() {
        return "flora";
    }

    @Override
    public String getPatternString() {
        return "^(?://|/?bp\\s+)?flora(?:\\s+(\\d+(?:\\.\\d+)?))?(?:\\s+(\\d+(?:\\.\\d+)?))?(?:\\s+(-?\\d+)\\s+(-?\\d+)\\s+(-?\\d+))?$";
    }

    @Override
    public CompletableFuture<CommandResult> execute(SelectionCommandContext context) {
        String first = context.getGroup(1), second = context.getGroup(2);
        boolean around = second != null;
        double density = Math.max(0, Math.min(100, Double.parseDouble(around ? second : first != null ? first : "5")));
        int minX, maxX, minY, maxY, minZ, maxZ, radius = 0;
        BlockPos3i centre = context.getPlacement();
        if (context.getGroup(3) != null) {
            centre = BlockPos3i.of(
                Integer.parseInt(context.getGroup(3)),
                Integer.parseInt(context.getGroup(4)),
                Integer.parseInt(context.getGroup(5)));
        }
        if (around) {
            if (centre == null) {
                return CompletableFuture.completedFuture(CommandResult.refused("msg.engine.flora_needs_position"));
            }
            radius = Math.max(1, Math.min(100, (int) Double.parseDouble(first)));
            minX = centre.getX() - radius; maxX = centre.getX() + radius;
            minY = centre.getY() - radius; maxY = centre.getY() + radius;
            minZ = centre.getZ() - radius; maxZ = centre.getZ() + radius;
            // the selection doesn't bound a flora around the player
            context.getSession().setWriteFilter(null);
        } else {
            if (!context.hasSelection()) {
                return CompletableFuture.completedFuture(CommandResult.refused("msg.engine.no_selection"));
            }
            SelectionBounds b = context.getBounds();
            minX = b.minX(); maxX = b.maxX(); minY = b.minY(); maxY = b.maxY(); minZ = b.minZ(); maxZ = b.maxZ();
        }

        int planted = 0;
        for (int x = minX; x <= maxX; x++) {
            for (int z = minZ; z <= maxZ; z++) {
                if (around) {
                    int dx = x - centre.getX(), dz = z - centre.getZ();
                    if (dx * dx + dz * dz > radius * radius) continue;
                }
                if (random.nextDouble() * 100 >= density) continue;
                int top = WorldEditCommandsHelper.findTopSolidY(context.getWorldAccess(), x, z, minY, maxY);
                if (top < minY) continue;
                Block ground = context.getWorldAccess().getBlock(BlockPos3i.of(x, top, z));
                String plant = plantFor(ground == null ? null : ground.getId(), random.nextDouble());
                if (plant == null) continue;
                BlockPos3i above = BlockPos3i.of(x, top + 1, z);
                if (!WorldEditCommandsHelper.isAir(context.getWorldAccess().getBlock(above))) continue;
                Block block = WorldEditCommandsHelper.resolveBlock(context.getBlockProvider(), plant);
                if (block == null) continue;
                WorldEditCommandsHelper.setBlockIfWithin(context.getSession(), context.getWorldAccess(),
                    context.getActiveMask(), context.getGlobalMask(), above, block);
                planted++;
            }
        }
        final int count = planted;
        return context.getSession().commit().thenApply(r ->
            new CommandResult(true, String.format("Flora: %d plants", count)));
    }

    /**
     * What //flora grows on {@code groundId}, {@code roll} in [0, 1) picking by weight, or null
     * for nothing: WorldEdit's temperate pattern on grass (short grass 300, poppy 5, dandelion 5)
     * and its desert pattern on sand (dead bush 30, cactus 20, nothing 300).
     */
    static String plantFor(String groundId, double roll) {
        if (groundId == null) return null;
        String name = groundId.indexOf(':') >= 0 ? groundId.substring(groundId.indexOf(':') + 1) : groundId;
        if (name.equals("grass_block") || name.endsWith("grass_block") || name.equals("dirt") || name.equals("podzol") || name.equals("moss_block")) {
            double w = roll * 310;
            return w < 300 ? "minecraft:short_grass" : w < 305 ? "minecraft:poppy" : "minecraft:dandelion";
        }
        if (name.equals("sand") || name.equals("red_sand") || name.endsWith("sand")) {
            double w = roll * 350;
            return w < 30 ? "minecraft:dead_bush" : w < 50 ? "minecraft:cactus" : null;
        }
        if (name.equals("mycelium") || name.endsWith("mycelium")) {
            return roll < 0.5 ? "minecraft:brown_mushroom" : "minecraft:red_mushroom";
        }
        if (name.equals("crimson_nylium") || name.endsWith("crimson_nylium")) {
            return roll < 0.7 ? "minecraft:crimson_roots" : "minecraft:crimson_fungus";
        }
        if (name.equals("warped_nylium") || name.endsWith("warped_nylium")) {
            return roll < 0.7 ? "minecraft:warped_roots" : "minecraft:warped_fungus";
        }
        return null;
    }

    @Override
    public String getUsageMessage() {
        return "Usage: flora [density]  or  flora <radius> <density>\nExample: flora 10";
    }
}
