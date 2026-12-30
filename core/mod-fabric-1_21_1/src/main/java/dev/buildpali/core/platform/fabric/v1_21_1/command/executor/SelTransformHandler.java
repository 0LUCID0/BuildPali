package dev.buildpali.core.platform.fabric.v1_21_1.command.executor;

import com.mojang.brigadier.context.CommandContext;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.edit.ConnectedSelector;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.service.selection.SelectionOperations;
import dev.buildpali.core.platform.fabric.v1_21_1.service.selection.SelectionService;
import net.minecraft.block.BlockState;
import net.minecraft.registry.Registries;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;

import java.util.function.Function;
import dev.buildpali.api.region.BlockSetRegion;
import dev.buildpali.core.logic.edit.mask.Mask;
import dev.buildpali.core.logic.edit.mask.MaskBinding;
import dev.buildpali.core.logic.edit.mask.MaskParser;
import dev.buildpali.core.logic.selection.DirectionalOffset;
import dev.buildpali.core.platform.fabric.v1_21_1.io.FabricWorldAccess;
import dev.buildpali.core.platform.fabric.v1_21_1.service.system.LocalizationService;
import net.minecraft.block.Block;
import net.minecraft.util.math.ChunkPos;

/**
 * 선택 영역 변형(Expand, Contract, Shift, Inset, Outset, Grow, Fuzzy, Chunk) 전담 핸들러.
 */
public final class SelTransformHandler {

    private SelTransformHandler() {}

    /**
     * Set while one step of a viewport drag runs: dragging a selection face or the whole box is many one-block steps,
     * and the box moving is the feedback, so a chat line per step only floods the chat.
     */
    private static final ThreadLocal<Boolean> QUIET = ThreadLocal.withInitial(() -> false);

    /** Runs {@code r} (a selection expand, contract or shift) without its "done" chat line; refusals still print. */
    public static void runQuietly(Runnable r) {
        QUIET.set(true);
        try {
            r.run();
        } finally {
            QUIET.set(false);
        }
    }

    /**
     * The selection's shape (sphere, cylinder, polygon...) kept through a change of its box: the shape's own box
     * moved face by face as the selection's box did ({@code p1}/{@code p2} to {@code newBounds}), the shape fitted into
     * it ({@link dev.buildpali.api.region.FittedRegion}). New corners made it a
     * plain box: a viewport drag of a sphere's face or of the whole sphere left a box after its first step.
     */
    private static void keepShape(SelCommandExecutor.SelectionContext selection, dev.buildpali.api.region.Region shape,
                                  BlockPos3i p1, BlockPos3i p2, BlockPos3i[] newBounds) {
        if (shape == null) return;
        BlockPos3i sMin = shape.getMinimumPoint(), sMax = shape.getMaximumPoint();
        int[] oldLo = { Math.min(p1.getX(), p2.getX()), Math.min(p1.getY(), p2.getY()), Math.min(p1.getZ(), p2.getZ()) };
        int[] oldHi = { Math.max(p1.getX(), p2.getX()), Math.max(p1.getY(), p2.getY()), Math.max(p1.getZ(), p2.getZ()) };
        BlockPos3i a = newBounds[0], b = newBounds[1];
        int[] newLo = { Math.min(a.getX(), b.getX()), Math.min(a.getY(), b.getY()), Math.min(a.getZ(), b.getZ()) };
        int[] newHi = { Math.max(a.getX(), b.getX()), Math.max(a.getY(), b.getY()), Math.max(a.getZ(), b.getZ()) };
        BlockPos3i lo = BlockPos3i.of(sMin.getX() + newLo[0] - oldLo[0], sMin.getY() + newLo[1] - oldLo[1], sMin.getZ() + newLo[2] - oldLo[2]);
        BlockPos3i hi = BlockPos3i.of(sMax.getX() + newHi[0] - oldHi[0], sMax.getY() + newHi[1] - oldHi[1], sMax.getZ() + newHi[2] - oldHi[2]);
        if (hi.getX() < lo.getX() || hi.getY() < lo.getY() || hi.getZ() < lo.getZ()) return;   // squeezed out: a box
        selection.sel().setActiveRegion(dev.buildpali.api.region.FittedRegion.fit(shape, lo, hi));
    }

    private static void reportDone(ServerPlayerEntity player, Text msg) {
        if (!QUIET.get()) player.sendMessage(msg, false);
    }

    public static int executeChunk(CommandContext<ServerCommandSource> ctx) {
        return SelChunkOperationsHandler.executeChunk(ctx);
    }

    public static int executeChunkExpand(CommandContext<ServerCommandSource> ctx) {
        return SelChunkOperationsHandler.executeChunkExpand(ctx);
    }

    public static int executeExpandVert(CommandContext<ServerCommandSource> ctx) {
        return executeExpandMax(ctx, "vertical");
    }

    public static int executeExpandMax(CommandContext<ServerCommandSource> ctx, String mode) {
        SelCommandExecutor.SelectionContext selection = SelCommandExecutor.requireSelection(ctx, true);
        if (selection == null) return 0;

        BlockPos3i p1 = selection.sel().getPos1();
        BlockPos3i p2 = selection.sel().getPos2();
        ServerWorld world = selection.player().getServerWorld();

        BlockPos3i[] newBounds = SelectionOperations.expandMax(world, p1, p2, mode);
        dev.buildpali.api.region.Region shapeBefore = selection.sel().getActiveRegion();   // new corners clear it
        BuildPaliCoreFabricMod.setPlayerPos1(selection.playerId(), newBounds[0]);
        BuildPaliCoreFabricMod.setPlayerPos2(selection.playerId(), newBounds[1]);
        keepShape(selection, shapeBefore, p1, p2, newBounds);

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

        dev.buildpali.api.region.Region shapeBefore = selection.sel().getActiveRegion();   // new corners clear it
        BuildPaliCoreFabricMod.setPlayerPos1(selection.playerId(), newBounds[0]);
        BuildPaliCoreFabricMod.setPlayerPos2(selection.playerId(), newBounds[1]);
        keepShape(selection, shapeBefore, p1, p2, newBounds);

        String resolvedDir = SelectionOperations.resolveDirection(direction, selection.player());
        reportDone(selection.player(), BuildPaliCoreFabricMod.msg("msg.selection.expanded",
            "amount", String.valueOf(amount), "direction", resolvedDir));
        return 1;
    }

    /** WorldEdit's /chunkinfo: the chunk you stand in, its blocks and its region file. */
    public static int executeChunkInfo(CommandContext<ServerCommandSource> ctx) {
        return SelChunkOperationsHandler.executeChunkInfo(ctx);
    }

    /** WorldEdit's /listchunks: the chunks the selection covers (the first 32 listed). */
    public static int executeListChunks(CommandContext<ServerCommandSource> ctx) {
        return SelChunkOperationsHandler.executeListChunks(ctx);
    }

    /** Largest selection {@link #executeTrim} looks through. */
    public static final long TRIM_MAX_VOLUME = SelMaskFilterHandler.TRIM_MAX_VOLUME;

    public static int executeTrim(CommandContext<ServerCommandSource> ctx, String maskExpr) {
        return SelMaskFilterHandler.executeTrim(ctx, maskExpr);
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

        dev.buildpali.api.region.Region shapeBefore = selection.sel().getActiveRegion();   // new corners clear it
        BuildPaliCoreFabricMod.setPlayerPos1(selection.playerId(), newBounds[0]);
        BuildPaliCoreFabricMod.setPlayerPos2(selection.playerId(), newBounds[1]);
        keepShape(selection, shapeBefore, p1, p2, newBounds);

        String resolvedDir = SelectionOperations.resolveDirection(direction, selection.player());
        reportDone(selection.player(), BuildPaliCoreFabricMod.msg("msg.selection.contracted",
            "amount", String.valueOf(amount), "direction", resolvedDir));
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

        dev.buildpali.api.region.Region shapeBefore = selection.sel().getActiveRegion();   // new corners clear it
        BuildPaliCoreFabricMod.setPlayerPos1(selection.playerId(), newBounds[0]);
        BuildPaliCoreFabricMod.setPlayerPos2(selection.playerId(), newBounds[1]);
        keepShape(selection, shapeBefore, p1, p2, newBounds);

        String resolvedDir = SelectionOperations.resolveDirection(direction, selection.player());
        reportDone(selection.player(), BuildPaliCoreFabricMod.msg("msg.selection.shifted",
            "amount", String.valueOf(amount), "direction", resolvedDir));
        return 1;
    }

    public static int executeInset(CommandContext<ServerCommandSource> ctx, int amount, String sides) {
        return applyDirectional(ctx, DirectionalOffset.forSides(amount, sides).negate(), "msg.selection.inset", amount);
    }

    public static int executeOutset(CommandContext<ServerCommandSource> ctx, int amount, String sides) {
        return applyDirectional(ctx, DirectionalOffset.forSides(amount, sides), "msg.selection.outset", amount);
    }

    public static int executeExpandNamed(CommandContext<ServerCommandSource> ctx, String raw) {
        DirectionalOffset.Spec spec;
        try {
            spec = DirectionalOffset.parseNamed(raw.trim().split("\\s+"));
        } catch (IllegalArgumentException e) {
            ctx.getSource().sendError(Text.literal(e.getMessage()));
            return 0;
        }
        return applyDirectional(ctx, spec, "msg.selection.expanded", 0);
    }

    public static int executeContractNamed(CommandContext<ServerCommandSource> ctx, String raw) {
        DirectionalOffset.Spec spec;
        try {
            spec = DirectionalOffset.parseNamed(raw.trim().split("\\s+")).negate();
        } catch (IllegalArgumentException e) {
            ctx.getSource().sendError(Text.literal(e.getMessage()));
            return 0;
        }
        return applyDirectional(ctx, spec, "msg.selection.contracted", 0);
    }

    private static int applyDirectional(CommandContext<ServerCommandSource> ctx, DirectionalOffset.Spec spec,
                                        String msgKey, int amount) {
        SelCommandExecutor.SelectionContext selection = SelCommandExecutor.requireSelection(ctx, true);
        if (selection == null) return 0;

        BlockPos3i p1 = selection.sel().getPos1();
        BlockPos3i p2 = selection.sel().getPos2();
        int minX = Math.min(p1.getX(), p2.getX()) - spec.west;
        int maxX = Math.max(p1.getX(), p2.getX()) + spec.east;
        int minY = Math.min(p1.getY(), p2.getY()) - spec.down;
        int maxY = Math.max(p1.getY(), p2.getY()) + spec.up;
        int minZ = Math.min(p1.getZ(), p2.getZ()) - spec.north;
        int maxZ = Math.max(p1.getZ(), p2.getZ()) + spec.south;
        if (minX > maxX) { int m = (minX + maxX) / 2; minX = maxX = m; }
        if (minY > maxY) { int m = (minY + maxY) / 2; minY = maxY = m; }
        if (minZ > maxZ) { int m = (minZ + maxZ) / 2; minZ = maxZ = m; }
        BlockPos3i[] newBounds = {BlockPos3i.of(minX, minY, minZ), BlockPos3i.of(maxX, maxY, maxZ)};

        dev.buildpali.api.region.Region shapeBefore = selection.sel().getActiveRegion();
        BuildPaliCoreFabricMod.setPlayerPos1(selection.playerId(), newBounds[0]);
        BuildPaliCoreFabricMod.setPlayerPos2(selection.playerId(), newBounds[1]);
        keepShape(selection, shapeBefore, p1, p2, newBounds);

        reportDone(selection.player(), BuildPaliCoreFabricMod.msg(msgKey,
            "amount", String.valueOf(amount), "direction", "custom"));
        return 1;
    }

    public static int executeInset(CommandContext<ServerCommandSource> ctx, int amount) {
        SelCommandExecutor.SelectionContext selection = SelCommandExecutor.requireSelection(ctx, true);
        if (selection == null) return 0;

        BlockPos3i p1 = selection.sel().getPos1();
        BlockPos3i p2 = selection.sel().getPos2();

        BlockPos3i[] newBounds = SelectionOperations.inset(p1, p2, amount);

        dev.buildpali.api.region.Region shapeBefore = selection.sel().getActiveRegion();   // new corners clear it
        BuildPaliCoreFabricMod.setPlayerPos1(selection.playerId(), newBounds[0]);
        BuildPaliCoreFabricMod.setPlayerPos2(selection.playerId(), newBounds[1]);
        keepShape(selection, shapeBefore, p1, p2, newBounds);

        selection.player().sendMessage(BuildPaliCoreFabricMod.msg("msg.selection.inset", "amount", String.valueOf(amount)), false);
        return 1;
    }

    public static int executeOutset(CommandContext<ServerCommandSource> ctx, int amount) {
        SelCommandExecutor.SelectionContext selection = SelCommandExecutor.requireSelection(ctx, true);
        if (selection == null) return 0;

        BlockPos3i p1 = selection.sel().getPos1();
        BlockPos3i p2 = selection.sel().getPos2();

        BlockPos3i[] newBounds = SelectionOperations.outset(p1, p2, amount);

        dev.buildpali.api.region.Region shapeBefore = selection.sel().getActiveRegion();   // new corners clear it
        BuildPaliCoreFabricMod.setPlayerPos1(selection.playerId(), newBounds[0]);
        BuildPaliCoreFabricMod.setPlayerPos2(selection.playerId(), newBounds[1]);
        keepShape(selection, shapeBefore, p1, p2, newBounds);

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

    public static int executeSelConnected(CommandContext<ServerCommandSource> ctx, ConnectedSelector.Options options) {
        return SelConnectedHandler.executeSelConnected(ctx, options);
    }

    public static int connectedSelectAt(ServerPlayerEntity player, BlockPos3i target, ConnectedSelector.Options options) {
        return SelConnectedHandler.connectedSelectAt(player, target, options);
    }

    /**
     * Filter Selection (Axiom's): the selection becomes just its blocks that match
     * {@code maskExpr} — a block set, its box shrunk around them. Keeps to a non-box selection.
     */
    public static int filterSelection(ServerPlayerEntity player, String maskExpr, int maxBlocks) {
        return SelMaskFilterHandler.filterSelection(player, maskExpr, maxBlocks);
    }

    /** Most blocks a painted (freehand) selection may hold. */
    public static final int MAX_PAINTED = SelMaskFilterHandler.MAX_PAINTED;

    /**
     * Freehand Select (Axiom's): one dab of the selection brush adds the non-air blocks in a
     * sphere around {@code center} to the painted selection; {@code fresh} (a stroke's first dab)
     * starts a new one instead of adding to the current.
     */
    public static void paintSelection(ServerPlayerEntity player, BlockPos3i center, int radius, boolean fresh) {
        SelMaskFilterHandler.paintSelection(player, center, radius, fresh);
    }
}
