package dev.buildpali.core.platform.fabric.v1_21_1.command.executor;

import dev.buildpali.api.io.WorldAccess;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.brush.BrushTool;
import dev.buildpali.core.logic.brush.RayTraceResult;
import dev.buildpali.core.logic.edit.mask.Mask;
import dev.buildpali.core.logic.edit.mask.MaskParser;
import dev.buildpali.core.logic.edit.operation.AsyncEditSession;
import dev.buildpali.core.platform.fabric.v1_21_1.io.FabricWorldAccess;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;

import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Applies a {@link BrushTool} at an explicit world position, routing the edit
 * through {@link AsyncEditSession} so it is batched and undoable. Used by the
 * GUI's {@code editor_action} packet path and by {@code /bp brush apply}.
 */
public final class BrushApplyExecutor {

    private static final Logger LOGGER = Logger.getLogger(BrushApplyExecutor.class.getName());

    private BrushApplyExecutor() {}

    /** WorldEdit's butcher brush: the hostile mobs within {@code radius} of the dab. */
    private static int butcher(ServerPlayerEntity player, BlockPos3i at, int radius) {
        ServerWorld world = (ServerWorld) player.getWorld();
        net.minecraft.util.math.Vec3d c = new net.minecraft.util.math.Vec3d(at.getX() + 0.5, at.getY() + 0.5, at.getZ() + 0.5);
        double r = Math.max(1, radius);
        var mobs = world.getEntitiesByClass(net.minecraft.entity.mob.MobEntity.class, new net.minecraft.util.math.Box(c, c).expand(r),
            e -> e instanceof net.minecraft.entity.mob.HostileEntity && e.getPos().squaredDistanceTo(c) <= r * r);
        mobs.forEach(net.minecraft.entity.Entity::kill);
        player.sendMessage(dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod.msg("msg.butcher.complete",
            "count", String.valueOf(mobs.size())), true);
        return mobs.size();
    }

    /** WorldEdit's clipboard brush: the clipboard pasted with its centre on the clicked block. */
    private static int pasteCentred(ServerPlayerEntity player, BlockPos3i at) {
        // after /bp schem loadall, one of the loaded clipboards at random
        var clipboard = dev.buildpali.core.platform.fabric.v1_21_1.service.ClipboardPool.forPaste(player.getUuidAsString());
        if (clipboard == null || clipboard.getBlockCount() == 0) {
            player.sendMessage(dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod.msg("msg.clipboard.empty"), true);
            return 0;
        }
        int[] lo = {Integer.MAX_VALUE, Integer.MAX_VALUE, Integer.MAX_VALUE}, hi = {Integer.MIN_VALUE, Integer.MIN_VALUE, Integer.MIN_VALUE};
        clipboard.streamBlocks().forEach(e -> {
            BlockPos3i p = e.position();
            if (p == null) return;
            lo[0] = Math.min(lo[0], p.getX()); lo[1] = Math.min(lo[1], p.getY()); lo[2] = Math.min(lo[2], p.getZ());
            hi[0] = Math.max(hi[0], p.getX()); hi[1] = Math.max(hi[1], p.getY()); hi[2] = Math.max(hi[2], p.getZ());
        });
        if (lo[0] == Integer.MAX_VALUE) return 0;
        BlockPos3i corner = BlockPos3i.of(at.getX() - (lo[0] + hi[0]) / 2, at.getY() - (lo[1] + hi[1]) / 2, at.getZ() - (lo[2] + hi[2]) / 2);
        return dev.buildpali.core.platform.fabric.v1_21_1.service.ClipboardEngine.paste(player, clipboard, corner, true);
    }

    /** @return number of block writes queued, or -1 on failure. */
    public static int applyAt(ServerPlayerEntity player, BrushTool brush, BlockPos3i target) {
        return applyAt(player, brush, target, null);
    }

    /**
     * @param maskExpr explicit mask expression; when null, falls back to the
     *                 brush's own {@link BrushTool#getMask()}.
     * @return number of block writes queued, or -1 on failure.
     */
    public static int applyAt(ServerPlayerEntity player, BrushTool brush, BlockPos3i target, String maskExpr) {
        if (player == null || brush == null || target == null) return -1;
        // the two brushes whose work is the platform's: their apply() only said so, and a dab did nothing
        if (brush instanceof dev.buildpali.core.logic.brush.ButcherBrush) return butcher(player, target, brush.getSize());
        if (brush instanceof dev.buildpali.core.logic.brush.ClipboardBrush) return pasteCentred(player, target);
        try {
            String playerId = player.getUuidAsString();
            ServerWorld world = (ServerWorld) player.getWorld();
            WorldAccess worldAccess = new FabricWorldAccess(world,
                dev.buildpali.core.platform.fabric.v1_21_1.util.SideEffects.of(playerId));

            String expr = (maskExpr != null && !maskExpr.isBlank()) ? maskExpr.trim() : brush.getMask();
            Mask mask = null;
            if (expr != null && !expr.isBlank()) {
                try {
                    mask = MaskParser.parse(expr);
                } catch (Exception e) {
                    // a bad mask used to mean "no filter" — the brush then painted everything
                    player.sendMessage(dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod.msg(
                        "msg.error", "message", "Invalid brush mask: " + e.getMessage()), true);
                    return -1;
                }
                var sel = dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod.getPlayerSelection(playerId);
                boolean hasSel = sel != null && sel.isComplete();
                dev.buildpali.core.logic.edit.mask.MaskBinding.bind(mask, worldAccess,
                    hasSel ? sel.getMin() : null, hasSel ? sel.getMax() : null, target, playerId);   // #xaxis: through the click
            }

            // FastAsyncWorldEdit's source mask and transform: the brush's own, or the player's global ones
            Mask source = null;
            String sourceExpr = dev.buildpali.core.platform.fabric.v1_21_1.service.BrushExtras.sourceMask(brush, playerId);
            if (sourceExpr != null) {
                try {
                    source = MaskParser.parse(sourceExpr);
                } catch (Exception e) {
                    player.sendMessage(dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod.msg(
                        "msg.error", "message", "Invalid source mask: " + e.getMessage()), true);
                    return -1;
                }
                var sel = dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod.getPlayerSelection(playerId);
                boolean hasSel = sel != null && sel.isComplete();
                dev.buildpali.core.logic.edit.mask.MaskBinding.bind(source, worldAccess,
                    hasSel ? sel.getMin() : null, hasSel ? sel.getMax() : null, target, playerId);
            }
            final Mask sm = source;
            final var transform = dev.buildpali.core.platform.fabric.v1_21_1.service.BrushExtras.transform(brush, playerId);

            final Mask m = mask;
            java.util.concurrent.atomic.AtomicInteger placed = new java.util.concurrent.atomic.AtomicInteger(0);
            // in the player's queue with every other edit (a dab after a big set lands after it)
            SessionEditRunner.inOrder(player, () -> {
                AsyncEditSession session = SessionEditRunner.newSession(player);
                SessionBrushContext ctx = new SessionBrushContext(
                    playerId, session, worldAccess, world, brush, target,
                    RayTraceResult.Direction.UP, player, m).withExtras(sm, transform);
                // the script brush stops when it runs past the player's //timeout
                dev.buildpali.core.logic.expression.ExpressionBudget.begin(
                    dev.buildpali.core.platform.fabric.v1_21_1.service.Placement.timeout(playerId));
                try {
                    brush.apply(ctx);
                } catch (dev.buildpali.core.logic.expression.ExpressionBudget.TimeoutException e) {
                    session.cancel();
                    player.sendMessage(dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod.msg(
                        "msg.util.timeout.stopped", "ms", String.valueOf(e.millis)), true);
                    return null;
                } finally {
                    dev.buildpali.core.logic.expression.ExpressionBudget.end();
                }
                placed.set(ctx.getPlacedCount());
                return session.commit();
            });
            return placed.get();   // 0 while it waits its turn
        } catch (Exception e) {
            LOGGER.log(Level.SEVERE, "brush apply failed", e);
            return -1;
        }
    }
}
