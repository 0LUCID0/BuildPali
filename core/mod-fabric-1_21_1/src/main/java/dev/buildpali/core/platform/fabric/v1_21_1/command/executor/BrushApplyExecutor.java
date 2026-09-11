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
                } catch (Exception ignored) {
                    // invalid mask — treat as no filter
                }
            }

            AsyncEditSession session = SessionEditRunner.newSession(player);
            SessionBrushContext ctx = new SessionBrushContext(
                playerId, session, worldAccess, world, brush, target,
                RayTraceResult.Direction.UP, player, mask);

            brush.apply(ctx);
            session.commit();
            return ctx.getPlacedCount();
        } catch (Exception e) {
            LOGGER.log(Level.SEVERE, "brush apply failed", e);
            return -1;
        }
    }
}
