package dev.buildpali.core.logic.command.worldedit.shape;

import dev.buildpali.core.logic.command.worldedit.BlockProvider;
import dev.buildpali.core.logic.command.worldedit.CommandResult;
import dev.buildpali.core.logic.command.worldedit.WorldEditCommandsHelper;
import java.util.Random;


import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.generator.tree.TreeShapeGenerator;

import java.util.concurrent.CompletableFuture;
import java.util.Locale;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Grows a simple tree of a wood type (logs and leaves, or a bamboo stalk) at your position or given x y z.
 * Usage: tree <type> [x y z] [salt]
 */
public class TreeShapeCommand implements ShapeCommand {

    @Override
    public String getId() {
        return "tree";
    }

    @Override
    public String getPatternString() {
        return "^tree\\s+([a-zA-Z0-9_:]+)(?:\\s+(-?\\d+)\\s+(-?\\d+)\\s+(-?\\d+)(?:\\s+(-?\\d+))?)?$";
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

        if (treeType.equalsIgnoreCase("bamboo") || treeType.equalsIgnoreCase("minecraft:bamboo")) {
            Block bamboo = WorldEditCommandsHelper.resolveBlock(bp, "minecraft:bamboo");
            if (bamboo == null) bamboo = WorldEditCommandsHelper.resolveBlock(bp, "bamboo");
            if (bamboo == null) {
                return CompletableFuture.completedFuture(CommandResult.refused("msg.engine.block_missing", "block", "bamboo"));
            }
            int height = 8 + ThreadLocalRandom.current().nextInt(6);
            for (int y = 0; y < height; y++) {
                context.getSession().setBlock(BlockPos3i.of(pos.getX(), pos.getY() + y, pos.getZ()), bamboo);
            }
            return context.getSession().commit().thenApply(r ->
                new CommandResult(true, "Bamboo placed (" + height + " blocks)")
            );
        }

        String raw = treeType.toLowerCase(Locale.ROOT);
        String ns = "minecraft";
        String base = raw;
        if (raw.contains(":")) {
            String[] parts = raw.split(":", 2);
            ns = parts[0];
            base = parts[1];
        }
        if (base.endsWith("_leaves") || base.endsWith("_foliage")) {
            base = base.substring(0, base.lastIndexOf('_'));
        } else if (base.endsWith("_log") || base.endsWith("_stem") || base.endsWith("_wood") || base.endsWith("_hyphae")) {
            base = base.substring(0, base.lastIndexOf('_'));
        }

        // Try dynamic resolution first
        String[] logCandidates = {
            ns + ":" + base + "_log",
            ns + ":" + base + "_stem",
            ns + ":" + base + "_wood",
            ns + ":" + base + "_hyphae",
            ns + ":" + base
        };
        String[] leafCandidates = {
            ns + ":" + base + "_leaves",
            ns + ":" + base + "_foliage",
            ns + ":" + base + "_wart_block",
            ns + ":" + base + "_leaf",
            ns + ":" + base + "_shroomlight"
        };

        Block log = null;
        for (String c : logCandidates) {
            log = WorldEditCommandsHelper.resolveBlock(bp, c);
            if (log != null) break;
        }

        Block leaf = null;
        for (String c : leafCandidates) {
            leaf = WorldEditCommandsHelper.resolveBlock(bp, c);
            if (leaf != null) break;
        }

        if (log == null || leaf == null) {
            String logId, leafId;
            switch (base) {
                case "birch":
                    logId = "minecraft:birch_log"; leafId = "minecraft:birch_leaves"; break;
                case "spruce":
                    logId = "minecraft:spruce_log"; leafId = "minecraft:spruce_leaves"; break;
                case "jungle":
                    logId = "minecraft:jungle_log"; leafId = "minecraft:jungle_leaves"; break;
                case "acacia":
                    logId = "minecraft:acacia_log"; leafId = "minecraft:acacia_leaves"; break;
                case "dark_oak":
                case "darkoak":
                    logId = "minecraft:dark_oak_log"; leafId = "minecraft:dark_oak_leaves"; break;
                case "cherry":
                    logId = "minecraft:cherry_log"; leafId = "minecraft:cherry_leaves"; break;
                case "mangrove":
                    logId = "minecraft:mangrove_log"; leafId = "minecraft:mangrove_leaves"; break;
                case "crimson":
                    logId = "minecraft:crimson_stem"; leafId = "minecraft:nether_wart_block"; break;
                case "warped":
                    logId = "minecraft:warped_stem"; leafId = "minecraft:warped_wart_block"; break;
                default: // oak, generic
                    logId = "minecraft:oak_log"; leafId = "minecraft:oak_leaves"; break;
            }
            if (log == null) log = WorldEditCommandsHelper.resolveBlock(bp, logId);
            if (leaf == null) leaf = WorldEditCommandsHelper.resolveBlock(bp, leafId);
        }

        if (log == null || leaf == null) {
            return CompletableFuture.completedFuture(CommandResult.refused("msg.engine.block_missing", "block", treeType));
        }

        TreeShapeGenerator.Type t = TreeShapeGenerator.Type.from(base);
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
