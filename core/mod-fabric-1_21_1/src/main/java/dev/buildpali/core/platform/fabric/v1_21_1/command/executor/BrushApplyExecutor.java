package dev.buildpali.core.platform.fabric.v1_21_1.command.executor;

import dev.buildpali.api.world.Block;
import java.util.function.BiConsumer;
import dev.buildpali.api.msg.InputException;
import dev.buildpali.api.clipboard.Clipboard;
import dev.buildpali.api.io.WorldAccess;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.brush.BrushTool;
import dev.buildpali.core.logic.brush.RayTraceResult;
import dev.buildpali.core.logic.edit.mask.Mask;
import dev.buildpali.core.logic.edit.mask.MaskParser;
import dev.buildpali.core.logic.edit.mask.ReadDistance;
import dev.buildpali.core.logic.edit.operation.AsyncEditSession;
import dev.buildpali.core.platform.fabric.v1_21_1.io.FabricWorldAccess;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import dev.buildpali.core.logic.brush.RemoveMobsBrush;
import dev.buildpali.core.logic.clipboard.transform.PasteStamp;
import dev.buildpali.core.logic.brush.ClipboardBrush;
import dev.buildpali.core.logic.edit.mask.MaskBinding;
import dev.buildpali.core.logic.expression.ExpressionBudget;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.service.brush.BrushExtras;
import dev.buildpali.core.platform.fabric.v1_21_1.service.UtilEditEngine;
import dev.buildpali.core.platform.fabric.v1_21_1.service.clipboard.ClipboardEngine;
import dev.buildpali.core.platform.fabric.v1_21_1.service.clipboard.ClipboardPool;
import dev.buildpali.core.platform.fabric.v1_21_1.service.Placement;
import dev.buildpali.core.platform.fabric.v1_21_1.service.EntityHistory;
import net.minecraft.entity.mob.HostileEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Applies a {@link BrushTool} at an explicit world position, routing the edit
 * through {@link AsyncEditSession} so it is batched and undoable. Used by the
 * GUI's {@code editor_action} packet path and by {@code /bp tool brush apply}.
 */
public final class BrushApplyExecutor {

    private static final Logger LOGGER = LoggerFactory.getLogger("buildpali-command");

    private BrushApplyExecutor() {}

    /** The removemobs brush: the hostile mobs within {@code radius} of the dab. */
    private static int removeMobs(ServerPlayerEntity player, BlockPos3i at, int radius) {
        ServerWorld world = (ServerWorld) player.getWorld();
        Vec3d c = new Vec3d(at.getX() + 0.5, at.getY() + 0.5, at.getZ() + 0.5);
        double r = Math.max(1, radius);
        var mobs = world.getEntitiesByClass(MobEntity.class, new Box(c, c).expand(r),
            e -> e instanceof HostileEntity && e.getPos().squaredDistanceTo(c) <= r * r);
        int gone = EntityHistory.remove(player, mobs, "Remove mobs brush");
        player.sendMessage(BuildPaliCoreFabricMod.msg("msg.removemobs.complete",
            "count", String.valueOf(gone)), true);
        return gone;
    }

    /** WorldEdit's clipboard brush: the clipboard pasted with its centre on the clicked block. */
    private static int pasteCentred(ServerPlayerEntity player, BlockPos3i at, PasteStamp stamp) {
        int[] placed = {0};
        // after /bp schematic loadall, one of the loaded clipboards at random
        ClipboardEngine.pasteInTurn(player, () -> ClipboardEngine.orient(player,
            ClipboardPool.forPaste(player.getUuidAsString(), stamp.seed()), stamp), cb -> cornerAround(cb, at), true, stamp,
            (cb, corner, blocks) -> {
                if (blocks == ClipboardEngine.REFUSED) return;
                if (blocks < 0) {
                    player.sendMessage(BuildPaliCoreFabricMod.msg(blocks == ClipboardEngine.ERR_TOO_LARGE
                        ? "msg.clipboard.too_large" : blocks == ClipboardEngine.ERR_NO_GROUND ? "msg.paste.no_ground" : "msg.clipboard.empty"), true);
                } else {
                    placed[0] = blocks;
                }
            });
        return placed[0];
    }

    /** Where {@code clipboard} is pasted for the middle of its blocks to land on {@code at}. */
    private static BlockPos3i cornerAround(Clipboard clipboard, BlockPos3i at) {
        int[] lo = {Integer.MAX_VALUE, Integer.MAX_VALUE, Integer.MAX_VALUE}, hi = {Integer.MIN_VALUE, Integer.MIN_VALUE, Integer.MIN_VALUE};
        clipboard.streamBlocks().forEach(e -> {
            BlockPos3i p = e.position();
            if (p == null) return;
            lo[0] = Math.min(lo[0], p.getX()); lo[1] = Math.min(lo[1], p.getY()); lo[2] = Math.min(lo[2], p.getZ());
            hi[0] = Math.max(hi[0], p.getX()); hi[1] = Math.max(hi[1], p.getY()); hi[2] = Math.max(hi[2], p.getZ());
        });
        if (lo[0] == Integer.MAX_VALUE) return at;
        return BlockPos3i.of(at.getX() - (lo[0] + hi[0]) / 2, at.getY() - (lo[1] + hi[1]) / 2, at.getZ() - (lo[2] + hi[2]) / 2);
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
        return applyAt(player, brush, target, maskExpr, null);
    }

    /** The same, telling {@code wrote} every block it writes. */
    public static int applyAt(ServerPlayerEntity player, BrushTool brush, BlockPos3i target, String maskExpr, BiConsumer<BlockPos3i, Block> wrote) {
        if (player == null || brush == null || target == null) return -1;
        // the two brushes whose work is the platform's: their apply() only said so, and a dab did nothing
        if (brush instanceof RemoveMobsBrush) return removeMobs(player, target, brush.getSize());
        if (brush instanceof ClipboardBrush clip) return pasteCentred(player, target, clip.nextStamp());
        try {
            String playerId = player.getUuidAsString();
            ServerWorld world = (ServerWorld) player.getWorld();
            WorldAccess worldAccess = FabricWorldAccess.forPlayer(world, player);

            // one seed for the dab's masks and patterns: the player's pinned /bp tool seed, else a fresh one
            final long seed = SessionEditRunner.seedFor(playerId);
            String expr = (maskExpr != null && !maskExpr.isBlank()) ? maskExpr.trim() : brush.getMask();
            Mask mask = null;
            try {
                mask = UtilEditEngine.resolvePlayerMask(player, worldAccess, target, expr, seed);
            } catch (Exception e) {
                // a bad mask used to mean "no filter" — the brush then painted everything
                player.sendMessage(BuildPaliCoreFabricMod.msg("msg.error", "message", BuildPaliCoreFabricMod.getLocalizedString("msg.engine.bad_mask", "detail", e)), true);
                return -1;
            }

            // FastAsyncWorldEdit's source mask and transform: the brush's own, or the player's global ones
            Mask source = null;
            String sourceExpr = BrushExtras.sourceMask(brush, playerId);
            if (sourceExpr != null) {
                try {
                    source = MaskParser.parse(sourceExpr);
                    var sel = BuildPaliCoreFabricMod.getPlayerSelection(playerId);
                    boolean hasSel = sel != null && sel.isComplete();
                    MaskBinding.bind(source, worldAccess,
                        hasSel ? sel.getMin() : null, hasSel ? sel.getMax() : null, target, playerId, seed);
                } catch (Exception e) {
                    player.sendMessage(BuildPaliCoreFabricMod.msg(
                        "msg.error", "message", BuildPaliCoreFabricMod.getLocalizedString("msg.engine.bad_mask", "detail", e)), true);
                    return -1;
                }
            }
            final Mask sm = source;
            final var transform = BrushExtras.transform(brush, playerId);

            final Mask m = mask;
            AtomicInteger placed = new AtomicInteger(0);
            // in the player's queue with every other edit (a dab after a big set lands after it)
            SessionEditRunner.click(() -> SessionEditRunner.inOrder(player, () -> {
                AsyncEditSession session = SessionEditRunner.newSession(player, seed);
                // masks, patterns and the brush read the world as it was before the dab, also past the hold limit
                WorldAccess reads = session.preEditView(worldAccess);
                var sel = BuildPaliCoreFabricMod.getPlayerSelection(playerId);
                boolean hasSel = sel != null && sel.isComplete();
                if (m != null) MaskBinding.bind(m, reads, hasSel ? sel.getMin() : null, hasSel ? sel.getMax() : null, target, playerId, seed);
                if (sm != null) MaskBinding.bind(sm, reads, hasSel ? sel.getMin() : null, hasSel ? sel.getMax() : null, target, playerId, seed);
                // a mask that reads neighbours (#surface, >stone) sees the world as it was before the dab
                session.declareReads(ReadDistance.of(m));
                session.declareReads(ReadDistance.of(sm));
                SessionBrushContext ctx = new SessionBrushContext(
                    playerId, session, reads, world, brush, target,
                    RayTraceResult.Direction.UP, player, m).withExtras(sm, transform).telling(wrote);
                // the script brush stops when it runs past the player's //timeout
                ExpressionBudget.begin(
                    Placement.timeout(playerId));
                try {
                    brush.apply(ctx);
                } catch (InputException e) {
                    player.sendMessage(BuildPaliCoreFabricMod.msg("msg.error", "message",
                        BuildPaliCoreFabricMod.getLocalizedString(e.getKey(), e.getArgs())), true);
                    return null;
                } catch (ExpressionBudget.TimeoutException e) {
                    player.sendMessage(BuildPaliCoreFabricMod.msg(
                        "msg.util.timeout.stopped", "ms", String.valueOf(e.millis)), true);
                    return session.cancel();
                } finally {
                    ExpressionBudget.end();
                }
                placed.set(ctx.getPlacedCount());
                return session.commit();
            }));
            return placed.get();   // 0 while it waits its turn
        } catch (Exception e) {
            LOGGER.error("brush apply failed", e);
            return -1;
        }
    }
}
