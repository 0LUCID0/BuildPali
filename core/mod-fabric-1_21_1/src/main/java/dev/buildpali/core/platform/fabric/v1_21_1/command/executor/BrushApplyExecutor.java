package dev.buildpali.core.platform.fabric.v1_21_1.command.executor;

import dev.buildpali.api.io.WorldAccess;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.brush.BrushTool;
import dev.buildpali.core.logic.brush.RayTraceResult;
import dev.buildpali.core.logic.edit.operation.AsyncEditSession;
import dev.buildpali.core.platform.fabric.v1_21_1.io.FabricWorldAccess;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;

import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Applies a {@link BrushTool} at an explicit world position, routing the edit
 * through {@link AsyncEditSession} so it is batched and undoable. Used by
 * {@code /bp brush apply <x> <y> <z>} — the GUI's drag-paint path — and by the
 * fixed {@code /bp brush apply} (looked-at block).
 */
public final class BrushApplyExecutor {

    private static final Logger LOGGER = Logger.getLogger(BrushApplyExecutor.class.getName());

    private BrushApplyExecutor() {}

    /**
     * @return number of block writes queued, or -1 on failure.
     */
    public static int applyAt(ServerPlayerEntity player, BrushTool brush, BlockPos3i target) {
        if (player == null || brush == null || target == null) return -1;
        try {
            String playerId = player.getUuidAsString();
            ServerWorld world = (ServerWorld) player.getWorld();
            WorldAccess worldAccess = new FabricWorldAccess(world);

            AsyncEditSession session = SessionEditRunner.newSession(player);
            SessionBrushContext ctx = new SessionBrushContext(
                playerId, session, worldAccess, world, brush, target,
                RayTraceResult.Direction.UP, player);

            brush.apply(ctx);
            session.commit();
            return ctx.getPlacedCount();
        } catch (Exception e) {
            LOGGER.log(Level.SEVERE, "brush apply failed", e);
            return -1;
        }
    }
}
