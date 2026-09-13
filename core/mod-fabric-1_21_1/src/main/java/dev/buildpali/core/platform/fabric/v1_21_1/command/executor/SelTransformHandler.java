package dev.buildpali.core.platform.fabric.v1_21_1.command.executor;

import com.mojang.brigadier.context.CommandContext;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.edit.FuzzySelector;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.service.SelectionOperations;
import dev.buildpali.core.platform.fabric.v1_21_1.service.SelectionService;
import net.minecraft.block.BlockState;
import net.minecraft.registry.Registries;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;

import java.util.function.Function;

/**
 * 선택 영역 변형(Expand, Contract, Shift, Inset, Outset, Grow, Fuzzy, Chunk) 전담 핸들러.
 */
public final class SelTransformHandler {

    private SelTransformHandler() {}

    public static int executeChunk(CommandContext<ServerCommandSource> ctx) {
        ServerPlayerEntity player = SelCommandExecutor.requirePlayer(ctx);
        if (player == null) return 0;
        String playerId = player.getUuidAsString();
        SelCommandExecutor.recordSelectionHistory(playerId);

        BlockPos pos = player.getBlockPos();
        int chunkX = pos.getX() >> 4;
        int chunkZ = pos.getZ() >> 4;
        int minX = chunkX << 4;
        int minZ = chunkZ << 4;
        int maxX = minX + 15;
        int maxZ = minZ + 15;
        int minY = player.getWorld().getBottomY();
        int maxY = player.getWorld().getTopY() - 1;

        BuildPaliCoreFabricMod.setPlayerPos1(playerId, new BlockPos3i(minX, minY, minZ));
        BuildPaliCoreFabricMod.setPlayerPos2(playerId, new BlockPos3i(maxX, maxY, maxZ));

        player.sendMessage(BuildPaliCoreFabricMod.msg("msg.chunk.selected",
            "x1", String.valueOf(minX), "z1", String.valueOf(minZ),
            "x2", String.valueOf(maxX), "z2", String.valueOf(maxZ)), false);
        return 1;
    }

    public static int executeChunkExpand(CommandContext<ServerCommandSource> ctx) {
        ServerPlayerEntity player = SelCommandExecutor.requirePlayer(ctx);
        if (player == null) return 0;
        String playerId = player.getUuidAsString();

        SelectionService sel = BuildPaliCoreFabricMod.getPlayerSelection(playerId);
        if (sel == null || !sel.isComplete()) {
            player.sendMessage(BuildPaliCoreFabricMod.msg("error.no_selection"), false);
            return 0;
        }

        SelCommandExecutor.recordSelectionHistory(playerId);

        BlockPos3i min = sel.getMin();
        BlockPos3i max = sel.getMax();

        int chunkMinX = (min.getX() >> 4) << 4;
        int chunkMinZ = (min.getZ() >> 4) << 4;
        int chunkMaxX = ((max.getX() >> 4) << 4) + 15;
        int chunkMaxZ = ((max.getZ() >> 4) << 4) + 15;
        int minY = player.getWorld().getBottomY();
        int maxY = player.getWorld().getTopY() - 1;

        BuildPaliCoreFabricMod.setPlayerPos1(playerId, new BlockPos3i(chunkMinX, minY, chunkMinZ));
        BuildPaliCoreFabricMod.setPlayerPos2(playerId, new BlockPos3i(chunkMaxX, maxY, chunkMaxZ));

        int chunkCount = ((chunkMaxX - chunkMinX) / 16 + 1) * ((chunkMaxZ - chunkMinZ) / 16 + 1);
        player.sendMessage(BuildPaliCoreFabricMod.msg("msg.sel.chunk_expand.done",
            "count", String.valueOf(chunkCount),
            "minX", String.valueOf(chunkMinX),
            "minZ", String.valueOf(chunkMinZ),
            "maxX", String.valueOf(chunkMaxX),
            "maxZ", String.valueOf(chunkMaxZ)), false);
        return 1;
    }

    public static int executeExpandVert(CommandContext<ServerCommandSource> ctx) {
        SelCommandExecutor.SelectionContext selection = SelCommandExecutor.requireSelection(ctx, true);
        if (selection == null) return 0;

        BlockPos3i p1 = selection.sel().getPos1();
        BlockPos3i p2 = selection.sel().getPos2();
        ServerWorld world = selection.player().getServerWorld();

        BlockPos3i[] newBounds = SelectionOperations.expandVert(world, p1, p2);
        BuildPaliCoreFabricMod.setPlayerPos1(selection.playerId(), newBounds[0]);
        BuildPaliCoreFabricMod.setPlayerPos2(selection.playerId(), newBounds[1]);

        selection.player().sendMessage(BuildPaliCoreFabricMod.msg("msg.sel.expand_vert.done",
            "minY", String.valueOf(newBounds[0].getY()),
            "maxY", String.valueOf(newBounds[1].getY())), false);
        return 1;
    }

    public static int executeExpand(CommandContext<ServerCommandSource> ctx, int amount, String direction) {
        SelCommandExecutor.SelectionContext selection = SelCommandExecutor.requireSelection(ctx, true);
        if (selection == null) return 0;

        BlockPos3i p1 = selection.sel().getPos1();
        BlockPos3i p2 = selection.sel().getPos2();

        BlockPos3i[] newBounds = SelectionOperations.expand(p1, p2, amount, direction, selection.player());
        if (newBounds == null) {
            selection.player().sendMessage(BuildPaliCoreFabricMod.msg("msg.invalid.direction", "direction", direction), false);
            return 0;
        }

        BuildPaliCoreFabricMod.setPlayerPos1(selection.playerId(), newBounds[0]);
        BuildPaliCoreFabricMod.setPlayerPos2(selection.playerId(), newBounds[1]);

        String resolvedDir = SelectionOperations.resolveDirection(direction, selection.player());
        selection.player().sendMessage(BuildPaliCoreFabricMod.msg("msg.selection.expanded",
            "amount", String.valueOf(amount), "direction", resolvedDir), false);
        return 1;
    }

    /** WorldEdit's /chunkinfo: the chunk you stand in, its blocks and its region file. */
    public static int executeChunkInfo(CommandContext<ServerCommandSource> ctx) {
        ServerPlayerEntity player = SelCommandExecutor.requirePlayer(ctx);
        if (player == null) return 0;
        net.minecraft.util.math.ChunkPos c = player.getChunkPos();
        player.sendMessage(BuildPaliCoreFabricMod.msg("msg.chunk.info",
            "x", String.valueOf(c.x), "z", String.valueOf(c.z),
            "x1", String.valueOf(c.getStartX()), "z1", String.valueOf(c.getStartZ()),
            "x2", String.valueOf(c.getEndX()), "z2", String.valueOf(c.getEndZ()),
            "file", "region/r." + c.getRegionX() + "." + c.getRegionZ() + ".mca"), false);
        return 1;
    }

    /** WorldEdit's /listchunks: the chunks the selection covers (the first 32 listed). */
    public static int executeListChunks(CommandContext<ServerCommandSource> ctx) {
        SelCommandExecutor.SelectionContext selection = SelCommandExecutor.requireSelection(ctx, false);
        if (selection == null) return 0;
        BlockPos3i min = selection.sel().getMin(), max = selection.sel().getMax();
        int cx0 = min.getX() >> 4, cz0 = min.getZ() >> 4, cx1 = max.getX() >> 4, cz1 = max.getZ() >> 4;
        long count = (long) (cx1 - cx0 + 1) * (cz1 - cz0 + 1);
        StringBuilder list = new StringBuilder();
        int shown = 0;
        for (int cx = cx0; cx <= cx1 && shown < 32; cx++) {
            for (int cz = cz0; cz <= cz1 && shown < 32; cz++) {
                if (shown++ > 0) list.append(", ");
                list.append(cx).append(' ').append(cz);
            }
        }
        if (count > shown) list.append(", …");
        selection.player().sendMessage(BuildPaliCoreFabricMod.msg("msg.chunk.list",
            "count", String.valueOf(count), "chunks", list.toString(),
            "regions", String.valueOf(((cx1 >> 5) - (cx0 >> 5) + 1) * ((cz1 >> 5) - (cz0 >> 5) + 1))), false);
        return 1;
    }

    /** Largest selection {@link #executeTrim} looks through. */
    public static final long TRIM_MAX_VOLUME = 8_000_000L;

    /**
     * WorldEdit's //trim: the selection becomes the smallest box around the selected blocks
     * matching {@code maskExpr} (default #existing — everything but air). Reads the world as the
     * player's next job, so an edit issued just before is already there. Nothing matching:
     * the selection stays as it was.
     */
    public static int executeTrim(CommandContext<ServerCommandSource> ctx, String maskExpr) {
        SelCommandExecutor.SelectionContext selection = SelCommandExecutor.requireSelection(ctx, true);
        if (selection == null) return 0;
        ServerPlayerEntity player = selection.player();
        String expr = maskExpr == null || maskExpr.isBlank() ? "#existing" : maskExpr.trim();
        dev.buildpali.core.logic.edit.mask.Mask mask;
        try {
            mask = dev.buildpali.core.logic.edit.mask.MaskParser.parse(expr);
        } catch (RuntimeException e) {
            player.sendMessage(BuildPaliCoreFabricMod.msg("msg.error", "message", "Invalid mask: " + e.getMessage()), false);
            return 0;
        }
        var sel = selection.sel();
        BlockPos3i min = sel.getMin(), max = sel.getMax();
        long volume = (long) (max.getX() - min.getX() + 1) * (max.getY() - min.getY() + 1) * (max.getZ() - min.getZ() + 1);
        if (volume > TRIM_MAX_VOLUME) {
            player.sendMessage(BuildPaliCoreFabricMod.msg("msg.error", "message",
                "Selection too big to trim (" + volume + " blocks, at most " + TRIM_MAX_VOLUME + ")"), false);
            return 0;
        }
        SessionEditRunner.inOrder(player, () -> {
            ServerWorld serverWorld = player.getServerWorld();
            var bound = dev.buildpali.core.logic.edit.mask.MaskBinding.bind(mask,
                new dev.buildpali.core.platform.fabric.v1_21_1.io.FabricWorldAccess(serverWorld, false), min, max, min,
                player.getUuidAsString());
            // block id strings, one per block type (the scan may cover millions of blocks)
            java.util.Map<net.minecraft.block.Block, String> ids = new java.util.IdentityHashMap<>();
            BlockPos.Mutable at = new BlockPos.Mutable();
            int x0 = Integer.MAX_VALUE, y0 = Integer.MAX_VALUE, z0 = Integer.MAX_VALUE;
            int x1 = Integer.MIN_VALUE, y1 = Integer.MIN_VALUE, z1 = Integer.MIN_VALUE;
            for (int x = min.getX(); x <= max.getX(); x++) {
                for (int y = min.getY(); y <= max.getY(); y++) {
                    for (int z = min.getZ(); z <= max.getZ(); z++) {
                        BlockPos3i p = BlockPos3i.of(x, y, z);
                        if (!sel.containsPos(p)) continue;
                        String id = ids.computeIfAbsent(serverWorld.getBlockState(at.set(x, y, z)).getBlock(),
                            b -> Registries.BLOCK.getId(b).toString());
                        if (!bound.test(p, id)) continue;
                        x0 = Math.min(x0, x); y0 = Math.min(y0, y); z0 = Math.min(z0, z);
                        x1 = Math.max(x1, x); y1 = Math.max(y1, y); z1 = Math.max(z1, z);
                    }
                }
            }
            if (x0 == Integer.MAX_VALUE) {
                player.sendMessage(BuildPaliCoreFabricMod.msg("msg.selection.trim_none", "mask", expr), false);
                return null;
            }
            BuildPaliCoreFabricMod.setPlayerPos1(selection.playerId(), BlockPos3i.of(x0, y0, z0));
            BuildPaliCoreFabricMod.setPlayerPos2(selection.playerId(), BlockPos3i.of(x1, y1, z1));
            player.sendMessage(BuildPaliCoreFabricMod.msg("msg.selection.trimmed",
                "size", (x1 - x0 + 1) + "×" + (y1 - y0 + 1) + "×" + (z1 - z0 + 1), "mask", expr), false);
            return null;
        });
        return 1;
    }

    public static int executeContract(CommandContext<ServerCommandSource> ctx, int amount, String direction) {
        SelCommandExecutor.SelectionContext selection = SelCommandExecutor.requireSelection(ctx, true);
        if (selection == null) return 0;

        BlockPos3i p1 = selection.sel().getPos1();
        BlockPos3i p2 = selection.sel().getPos2();

        BlockPos3i[] newBounds = SelectionOperations.contract(p1, p2, amount, direction, selection.player());
        if (newBounds == null) {
            selection.player().sendMessage(BuildPaliCoreFabricMod.msg("msg.invalid.direction", "direction", direction), false);
            return 0;
        }

        BuildPaliCoreFabricMod.setPlayerPos1(selection.playerId(), newBounds[0]);
        BuildPaliCoreFabricMod.setPlayerPos2(selection.playerId(), newBounds[1]);

        String resolvedDir = SelectionOperations.resolveDirection(direction, selection.player());
        selection.player().sendMessage(BuildPaliCoreFabricMod.msg("msg.selection.contracted",
            "amount", String.valueOf(amount), "direction", resolvedDir), false);
        return 1;
    }

    public static int executeShift(CommandContext<ServerCommandSource> ctx, int amount, String direction) {
        SelCommandExecutor.SelectionContext selection = SelCommandExecutor.requireSelection(ctx, true);
        if (selection == null) return 0;

        BlockPos3i p1 = selection.sel().getPos1();
        BlockPos3i p2 = selection.sel().getPos2();

        BlockPos3i[] newBounds = SelectionOperations.shift(p1, p2, amount, direction, selection.player());
        if (newBounds == null) {
            selection.player().sendMessage(BuildPaliCoreFabricMod.msg("msg.invalid.direction", "direction", direction), false);
            return 0;
        }

        BuildPaliCoreFabricMod.setPlayerPos1(selection.playerId(), newBounds[0]);
        BuildPaliCoreFabricMod.setPlayerPos2(selection.playerId(), newBounds[1]);

        String resolvedDir = SelectionOperations.resolveDirection(direction, selection.player());
        selection.player().sendMessage(BuildPaliCoreFabricMod.msg("msg.selection.shifted",
            "amount", String.valueOf(amount), "direction", resolvedDir), false);
        return 1;
    }

    public static int executeInset(CommandContext<ServerCommandSource> ctx, int amount) {
        SelCommandExecutor.SelectionContext selection = SelCommandExecutor.requireSelection(ctx, true);
        if (selection == null) return 0;

        BlockPos3i p1 = selection.sel().getPos1();
        BlockPos3i p2 = selection.sel().getPos2();

        BlockPos3i[] newBounds = SelectionOperations.inset(p1, p2, amount);

        BuildPaliCoreFabricMod.setPlayerPos1(selection.playerId(), newBounds[0]);
        BuildPaliCoreFabricMod.setPlayerPos2(selection.playerId(), newBounds[1]);

        selection.player().sendMessage(BuildPaliCoreFabricMod.msg("msg.selection.inset", "amount", String.valueOf(amount)), false);
        return 1;
    }

    public static int executeOutset(CommandContext<ServerCommandSource> ctx, int amount) {
        SelCommandExecutor.SelectionContext selection = SelCommandExecutor.requireSelection(ctx, true);
        if (selection == null) return 0;

        BlockPos3i p1 = selection.sel().getPos1();
        BlockPos3i p2 = selection.sel().getPos2();

        BlockPos3i[] newBounds = SelectionOperations.outset(p1, p2, amount);

        BuildPaliCoreFabricMod.setPlayerPos1(selection.playerId(), newBounds[0]);
        BuildPaliCoreFabricMod.setPlayerPos2(selection.playerId(), newBounds[1]);

        selection.player().sendMessage(BuildPaliCoreFabricMod.msg("msg.selection.outset", "amount", String.valueOf(amount)), false);
        return 1;
    }

    public static int executeSelGrow(CommandContext<ServerCommandSource> ctx, int amount) {
        ServerPlayerEntity player = SelCommandExecutor.requirePlayer(ctx);
        if (player == null) return 0;
        String playerId = player.getUuidAsString();

        SelectionService sel = BuildPaliCoreFabricMod.getPlayerSelection(playerId);
        if (sel == null || !sel.isComplete()) {
            player.sendMessage(BuildPaliCoreFabricMod.msg("error.no_selection"), false);
            return 0;
        }

        ServerWorld world = player.getServerWorld();
        BlockPos3i[] newBounds = SelectionOperations.growSelection(world, sel.getMin(), sel.getMax(), amount);

        SelCommandExecutor.recordSelectionHistory(playerId);
        BuildPaliCoreFabricMod.setPlayerPos1(playerId, newBounds[0]);
        BuildPaliCoreFabricMod.setPlayerPos2(playerId, newBounds[1]);

        player.sendMessage(BuildPaliCoreFabricMod.msg("msg.sel.grow.done", "amount", String.valueOf(amount)), false);
        return 1;
    }

    public static int executeSelFuzzy(CommandContext<ServerCommandSource> ctx, int maxBlocks) {
        ServerPlayerEntity player = SelCommandExecutor.requirePlayer(ctx);
        if (player == null) return 0;

        BlockPos3i target = BuildPaliCoreFabricMod.getHPosTarget(player);
        if (target == null) {
            player.sendMessage(BuildPaliCoreFabricMod.msg("msg.sel.fuzzy.no_target"), false);
            return 0;
        }
        return fuzzySelectAt(player, target, maxBlocks);
    }

    /**
     * Selects the blocks of the target's kind connected to it (Axiom's Magic Select, FAWE's
     * fuzzy selection): the selection is exactly those blocks, its box only their bounds.
     */
    /**
     * Filter Selection (Axiom's): the selection becomes just its blocks that match
     * {@code maskExpr} — a block set, its box shrunk around them. Keeps to a non-box selection.
     */
    public static int filterSelection(ServerPlayerEntity player, String maskExpr, int maxBlocks) {
        String playerId = player.getUuidAsString();
        var selection = BuildPaliCoreFabricMod.getPlayerSelection(playerId);
        if (selection == null || !selection.isComplete()) {
            player.sendMessage(BuildPaliCoreFabricMod.msg("msg.error", "message", "No selection! Set pos1/pos2 first."), false);
            return 0;
        }
        dev.buildpali.core.logic.edit.mask.Mask mask;
        try {
            mask = dev.buildpali.core.logic.edit.mask.MaskParser.parse(maskExpr == null ? "" : maskExpr.trim());
        } catch (RuntimeException e) {
            player.sendMessage(BuildPaliCoreFabricMod.msg("msg.error", "message", "Invalid mask: " + e.getMessage()), false);
            return 0;
        }
        BlockPos3i min = selection.getMin(), max = selection.getMax();
        // >stone, #surface, $plains... read the world
        dev.buildpali.core.logic.edit.mask.MaskBinding.bind(mask,
            new dev.buildpali.core.platform.fabric.v1_21_1.io.FabricWorldAccess((net.minecraft.server.world.ServerWorld) player.getWorld(), false),
            min, max, min, player.getUuidAsString());
        long volume = (long) (max.getX() - min.getX() + 1) * (max.getY() - min.getY() + 1) * (max.getZ() - min.getZ() + 1);
        if (volume > 8_000_000L) {
            player.sendMessage(BuildPaliCoreFabricMod.msg("msg.error", "message",
                "Selection too big to filter (" + volume + " blocks, at most 8000000)"), false);
            return 0;
        }
        ServerWorld world = player.getServerWorld();
        java.util.List<BlockPos3i> kept = new java.util.ArrayList<>();
        BlockPos.Mutable bp = new BlockPos.Mutable();
        for (int x = min.getX(); x <= max.getX(); x++) {
            for (int y = min.getY(); y <= max.getY(); y++) {
                for (int z = min.getZ(); z <= max.getZ(); z++) {
                    BlockPos3i pos = BlockPos3i.of(x, y, z);
                    if (!selection.containsPos(pos)) continue;
                    bp.set(x, y, z);
                    String id = Registries.BLOCK.getId(world.getBlockState(bp).getBlock()).toString();
                    if (!mask.test(pos, id)) continue;
                    kept.add(pos);
                    if (kept.size() > maxBlocks) {
                        player.sendMessage(BuildPaliCoreFabricMod.msg("msg.error", "message",
                            "Too many matching blocks (more than " + maxBlocks + ")"), false);
                        return 0;
                    }
                }
            }
        }
        if (kept.isEmpty()) {
            player.sendMessage(BuildPaliCoreFabricMod.msg("msg.error", "message", "No selected block matches " + maskExpr), false);
            return 0;
        }
        SelLassoHandler.selectRegion(player, new dev.buildpali.api.region.BlockSetRegion(kept));
        player.sendMessage(net.minecraft.text.Text.literal("§aSelection filtered: " + kept.size() + " blocks match " + maskExpr), true);
        return 1;
    }

    /** Most blocks a painted (freehand) selection may hold. */
    public static final int MAX_PAINTED = 500_000;

    /**
     * Freehand Select (Axiom's): one dab of the selection brush adds the non-air blocks in a
     * sphere around {@code center} to the painted selection; {@code fresh} (a stroke's first dab)
     * starts a new one instead of adding to the current.
     */
    public static void paintSelection(ServerPlayerEntity player, BlockPos3i center, int radius, boolean fresh) {
        String playerId = player.getUuidAsString();
        var selection = BuildPaliCoreFabricMod.getPlayerSelection(playerId);
        if (selection == null) return;
        java.util.Set<BlockPos3i> blocks = new java.util.HashSet<>();
        if (!fresh && selection.getActiveRegion() instanceof dev.buildpali.api.region.BlockSetRegion painted) {
            for (BlockPos3i p : painted.positions()) blocks.add(p);
        }
        ServerWorld world = player.getServerWorld();
        int r = Math.clamp(radius, 1, 16);
        BlockPos.Mutable bp = new BlockPos.Mutable();
        for (int x = -r; x <= r; x++) for (int y = -r; y <= r; y++) for (int z = -r; z <= r; z++) {
            if (x * x + y * y + z * z > r * r) continue;
            bp.set(center.getX() + x, center.getY() + y, center.getZ() + z);
            if (!world.getBlockState(bp).isAir()) blocks.add(BlockPos3i.of(bp.getX(), bp.getY(), bp.getZ()));
        }
        if (blocks.isEmpty()) return;
        if (blocks.size() > MAX_PAINTED) {
            player.sendMessage(Text.literal("§cPainted selection too big (at most " + MAX_PAINTED + " blocks)"), true);
            return;
        }
        if (fresh) SelCommandExecutor.recordSelectionHistory(playerId);   // one step per stroke
        var region = new dev.buildpali.api.region.BlockSetRegion(blocks);
        BuildPaliCoreFabricMod.setPlayerPos1(playerId, region.getMinimumPoint());
        BuildPaliCoreFabricMod.setPlayerPos2(playerId, region.getMaximumPoint());
        selection.setActiveRegion(region);
    }

    public static int fuzzySelectAt(ServerPlayerEntity player, BlockPos3i target, int maxBlocks) {
        String playerId = player.getUuidAsString();
        ServerWorld world = player.getServerWorld();

        Function<BlockPos3i, String> accessor = pos -> {
            BlockPos bp = new BlockPos(pos.getX(), pos.getY(), pos.getZ());
            BlockState state = world.getBlockState(bp);
            return Registries.BLOCK.getId(state.getBlock()).toString();
        };

        FuzzySelector.Result result = FuzzySelector.selectWithResult(target, accessor, maxBlocks);

        if (result.positions.isEmpty()) {
            player.sendMessage(BuildPaliCoreFabricMod.msg("msg.sel.fuzzy.empty"), false);
            return 0;
        }

        BlockPos3i[] bbox = FuzzySelector.boundingBox(result.positions);
        if (bbox == null) return 0;

        SelCommandExecutor.recordSelectionHistory(playerId);
        BuildPaliCoreFabricMod.setPlayerPos1(playerId, bbox[0]);
        BuildPaliCoreFabricMod.setPlayerPos2(playerId, bbox[1]);
        // the blocks themselves, not just their box (setting pos1/pos2 clears the shape, so after)
        var selection = BuildPaliCoreFabricMod.getPlayerSelection(playerId);
        if (selection != null) {
            selection.setActiveRegion(new dev.buildpali.api.region.BlockSetRegion(result.positions));
        }

        String limitMsg = result.limitHit ? dev.buildpali.core.platform.fabric.v1_21_1.service.LocalizationService.getLocalizedString("msg.sel.fuzzy.limit_hit") : "";
        player.sendMessage(BuildPaliCoreFabricMod.msg("msg.sel.fuzzy.done",
            "block", result.targetBlockId,
            "count", String.valueOf(result.positions.size()),
            "limit", limitMsg), false);
        return 1;
    }
}
