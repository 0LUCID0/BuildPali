package dev.buildpali.core.logic.command.worldedit;
import java.util.Random;


import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.generator.tree.TreeShapeGenerator;

import java.util.concurrent.CompletableFuture;

/**
 * Tree shape command.
 * Usage: tree <type> [x y z] [salt]
 */
public class TreeShapeCommand implements ShapeCommand {

    @Override
    public String getId() {
        return "tree";
    }

    @Override
    public String getPatternString() {
        return "^tree\\s+(\\w+)(?:\\s+(-?\\d+)\\s+(-?\\d+)\\s+(-?\\d+)(?:\\s+(-?\\d+))?)?$";
    }

    @Override
    public CompletableFuture<CommandResult> execute(ShapeCommandContext context) {
        String treeType = context.getGroup(1);
        BlockPos3i pos = context.getCurrentPosition();

        if (context.getGroup(2) != null) {
            pos = BlockPos3i.of(
                    Integer.parseInt(context.getGroup(2)),
                    Integer.parseInt(context.getGroup(3)),
                    Integer.parseInt(context.getGroup(4)));
        }

        long salt = context.getGroup(5) != null
                ? Long.parseLong(context.getGroup(5))
                : 0L;

        BlockProvider bp = context.getBlockProvider();

        if (treeType.equalsIgnoreCase("bamboo")) {
            Block bamboo = WorldEditCommandsHelper.resolveBlock(bp, "minecraft:bamboo");
            if (bamboo == null) bamboo = WorldEditCommandsHelper.resolveBlock(bp, "bamboo");
            if (bamboo == null) {
                return CompletableFuture.completedFuture(new CommandResult(false, "bamboo block not found"));
            }
            int height = 8 + java.util.concurrent.ThreadLocalRandom.current().nextInt(6);
            for (int y = 0; y < height; y++) {
                context.getSession().setBlock(BlockPos3i.of(pos.getX(), pos.getY() + y, pos.getZ()), bamboo);
            }
            return context.getSession().commit().thenApply(r ->
                new CommandResult(true, "Bamboo placed (" + height + " blocks)")
            );
        }

        String logId, leafId;
        int height;
        switch (treeType.toLowerCase(java.util.Locale.ROOT)) {
            case "birch":
                logId = "minecraft:birch_log"; leafId = "minecraft:birch_leaves"; height = 6; break;
            case "spruce":
                logId = "minecraft:spruce_log"; leafId = "minecraft:spruce_leaves"; height = 9; break;
            case "jungle":
                logId = "minecraft:jungle_log"; leafId = "minecraft:jungle_leaves"; height = 12; break;
            case "acacia":
                logId = "minecraft:acacia_log"; leafId = "minecraft:acacia_leaves"; height = 5; break;
            case "dark_oak":
                logId = "minecraft:dark_oak_log"; leafId = "minecraft:dark_oak_leaves"; height = 6; break;
            case "cherry":
                logId = "minecraft:cherry_log"; leafId = "minecraft:cherry_leaves"; height = 5; break;
            default: // oak, generic
                logId = "minecraft:oak_log"; leafId = "minecraft:oak_leaves"; height = 5; break;
        }

        Block log = WorldEditCommandsHelper.resolveBlock(bp, logId);
        Block leaf = WorldEditCommandsHelper.resolveBlock(bp, leafId);

        if (log == null || leaf == null) {
            return CompletableFuture.completedFuture(new CommandResult(false, "Missing blocks for tree type: " + treeType));
        }

        TreeShapeGenerator.Type t = TreeShapeGenerator.Type.from(treeType);
        TreeShapeGenerator.Shape shape = TreeShapeGenerator.generate(t, pos.getX(), pos.getY(), pos.getZ(), salt);

        int placed = 0;
        for (int[] p : shape.trunk) {
            WorldEditCommandsHelper.setBlockIfWithin(context.getSession(), context.getWorldAccess(),
                context.getActiveMask(), context.getGlobalMask(), BlockPos3i.of(p[0], p[1], p[2]), log);
            placed++;
        }
        for (int[] p : shape.leaves) {
            WorldEditCommandsHelper.setBlockIfWithin(context.getSession(), context.getWorldAccess(),
                context.getActiveMask(), context.getGlobalMask(), BlockPos3i.of(p[0], p[1], p[2]), leaf);
            placed++;
        }

        final int total = placed;
        final String finalType = treeType;
        final BlockPos3i finalPos = pos;
        return context.getSession().commit().thenApply(r ->
            new CommandResult(true, "Tree '" + finalType + "' placed at " + finalPos.getX() + "," + finalPos.getY() + "," + finalPos.getZ())
        );
    }

    @Override
    public String getUsageMessage() {
        return "Usage: tree <type> [x y z] [salt]\nExample: tree oak 0 0 0 12345";
    }
}
