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
        try {
            String playerId = player.getUuidAsString();
            ServerWorld world = (ServerWorld) player.getWorld();
            WorldAccess worldAccess = new FabricWorldAccess(world,
                dev.buildpali.core.platform.fabric.v1_21_1.util.PlacementPhysics.isEnabled(playerId));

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
                    hasSel ? sel.getMin() : null, hasSel ? sel.getMax() : null);
            }

            final Mask m = mask;
            java.util.concurrent.atomic.AtomicInteger placed = new java.util.concurrent.atomic.AtomicInteger(0);
            // in the player's queue with every other edit (a dab after a big set lands after it)
            SessionEditRunner.inOrder(player, () -> {
                AsyncEditSession session = SessionEditRunner.newSession(player);
                SessionBrushContext ctx = new SessionBrushContext(
                    playerId, session, worldAccess, world, brush, target,
                    RayTraceResult.Direction.UP, player, m);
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
