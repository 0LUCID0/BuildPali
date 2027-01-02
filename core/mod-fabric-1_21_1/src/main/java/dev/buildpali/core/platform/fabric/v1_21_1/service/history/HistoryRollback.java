package dev.buildpali.core.platform.fabric.v1_21_1.service.history;

import dev.buildpali.api.history.ChangeSet;
import dev.buildpali.api.msg.InputException;
import dev.buildpali.api.shape.BlockSampling;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.command.worldedit.CommandResult;
import dev.buildpali.core.logic.history.ChangeSetImpl;
import dev.buildpali.core.logic.history.CompoundChangeSet;
import dev.buildpali.core.logic.history.DiskBackedChangeSet;
import dev.buildpali.core.logic.history.HistoryServiceImpl;
import dev.buildpali.core.logic.history.RollbackPlan;
import dev.buildpali.core.platform.fabric.v1_21_1.command.CommandServices;
import dev.buildpali.core.platform.fabric.v1_21_1.command.executor.ShapeCommandExecutor;
import java.util.ArrayDeque;
import java.util.Map;
import java.util.concurrent.CancellationException;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiConsumer;
import java.util.function.BooleanSupplier;
import java.util.function.Predicate;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;

/**
 * FastAsyncWorldEdit's //history rollback: another player's recent edits, taken back. Each of
 * their history entries from the last {@code minutes} — with a radius, only its blocks that
 * near you — has its blocks put back as they were before it, newest first, so a block several
 * of them changed ends as it was before the oldest. The rollback is yours: it goes through your
 * session, so you can undo it, and their own history is left as it was.
 */
public final class HistoryRollback {

    private HistoryRollback() {}

    /** Every block change {@code cs} made in {@code world}, a compound's children included. */
    public static void forEachChange(ServerWorld world, ChangeSet cs, BiConsumer<BlockPos3i, ChangeSetImpl.BlockChange> out) {
        ArrayDeque<ChangeSet> todo = new ArrayDeque<>();
        todo.add(cs);
        while (!todo.isEmpty()) {
            ChangeSet c = todo.poll();
            if (c instanceof DiskBackedChangeSet disk) c = disk.materialize();
            if (c instanceof CompoundChangeSet compound) todo.addAll(compound.getChildren());
            if (!(c instanceof ChangeSetImpl impl) || !impl.isIn(world.getRegistryKey().getValue().toString())) continue;
            impl.getBlockChangesInternal().forEach(out);
        }
    }

    /** Whether {@code p} is within {@code radius} of {@code at}; a negative radius is everywhere. */
    public static boolean near(BlockPos3i p, BlockPos3i at, int radius) {
        if (radius < 0) return true;
        long dx = p.getX() - at.getX(), dy = p.getY() - at.getY(), dz = p.getZ() - at.getZ();
        return dx * dx + dy * dy + dz * dz <= BlockSampling.reachSquared(radius);
    }

    /** When each caller last rolled back each player ("caller:target" -> ms): a rerun stops there. */
    private static final Map<String, Long> LAST_ROLLBACK = new ConcurrentHashMap<>();

    /**
     * Rollback ({@code rerun} false): {@code targetId}'s entries of the last {@code minutes}, their
     * blocks that {@code where} takes put back as they were before them (the oldest entry's
     * "before" wins). Rerun (FastAsyncWorldEdit's //history rerun): the same blocks as those edits
     * left them (the newest "after" wins) - the undoing of a rollback, place by place.
     *
     * <p>It is the caller's next job and holds every other edit back until it is written, so nothing it goes by changes
     * between working it out and writing it.
     */
    public static int apply(ServerPlayerEntity caller, String targetId, String targetName, int minutes,
                            Predicate<BlockPos3i> where, boolean rerun) {
        String kind = rerun ? "rerun" : "rollback";
        return start(caller, kind, (history, world, cancelled) -> {
            long now = System.currentTimeMillis();
            String key = caller.getUuidAsString() + ":" + targetId;
            long until = rerun ? LAST_ROLLBACK.getOrDefault(key, Long.MAX_VALUE) : Long.MAX_VALUE;
            RollbackPlan plan = history.rollbackPlan(world, targetId, now - minutes * 60_000L, until, rerun, where, cancelled);
            if (plan.entries() == 0) {
                return new Made(null, CommandResult.refused("msg.history." + kind + ".none",
                    "player", targetName, "minutes", String.valueOf(minutes)));
            }
            CommandResult done = CommandResult.noted(kind, "msg.history." + kind + ".done",
                "player", targetName, "entries", plan.entries(), "blocks", plan.cells());
            CommandResult kept = plan.kept() == 0 ? null
                : CommandResult.noted(kind, "msg.history.rollback.kept_others", "player", targetName, "count", plan.kept());
            return new Made(plan, plan.cells() == 0 ? kept : done.and(kept), () -> {
                if (!rerun) LAST_ROLLBACK.put(key, now);
            });
        });
    }

    /**
     * Takes back one job (such as an AI build) of the caller's own without the edits made after it: cells changed since
     * stay as they are.
     *
     * @param tag in the job's description; null or "latest" for the latest AI job
     */
    public static int rollbackJob(ServerPlayerEntity caller, String tag) {
        boolean latest = tag == null || tag.isBlank() || "latest".equalsIgnoreCase(tag);
        return start(caller, "rollback", (history, world, cancelled) -> {
            String id = caller.getUuidAsString();
            if (history.undoList(id, 1).isEmpty()) return new Made(null, CommandResult.refused("msg.history.rollback.job.none"));
            RollbackPlan plan = history.rollbackPlanOfOne(world, id, cs -> {
                String made = cs.getDescription();
                return made != null && (latest ? isAi(made) : made.contains(tag));
            }, cancelled);
            if (plan == null) {
                return new Made(null, CommandResult.refused("msg.history.rollback.job.not_found", "tag", latest ? "AI" : tag));
            }
            if (plan.cells() == 0) {
                return new Made(null, CommandResult.refused("msg.history.rollback.job.overwritten", "preserved", plan.kept()));
            }
            return new Made(plan, CommandResult.noted("rollback", "msg.history.rollback.job.done",
                "blocks", plan.cells(), "preserved", plan.kept()));
        });
    }

    private static boolean isAi(String made) {
        return made.startsWith("AI") || made.contains("ai_job:") || made.contains("AI Build") || made.contains("AI Plan")
            || made.contains("job_");
    }

    /** A plan, and what the player is told and {@code written} does once it is written; without a plan, why there is none. */
    private record Made(RollbackPlan plan, CommandResult told, Runnable written) {
        Made(RollbackPlan plan, CommandResult told) {
            this(plan, told, () -> { });
        }
    }

    private interface Planner {
        Made plan(HistoryServiceImpl history, String world, BooleanSupplier cancelled);
    }

    private static int start(ServerPlayerEntity caller, String name, Planner planner) {
        if (!(CommandServices.getHistoryService() instanceof HistoryServiceImpl history)) return 0;
        String worldName = caller.getServerWorld().getRegistryKey().getValue().toString();
        return ShapeCommandExecutor.takeBack(caller.getCommandSource(), name, (session, world, cancelled, total) -> {
            try {
                Made made = planner.plan(history, worldName, cancelled);
                RollbackPlan plan = made.plan();
                if (plan == null) return CompletableFuture.completedFuture(made.told());
                int changed = plan.leaveChangedSince(world::getBlock);
                CommandResult since = changed == 0 ? null : CommandResult.noted(name, "msg.history.changed_since", "count", changed);
                if (plan.cells() == 0) {
                    return CompletableFuture.completedFuture(since != null ? since : made.told());
                }
                total.accept(plan.cells());
                plan.write(session);
                return session.commit().thenApply(done -> {   // not after a cancel: a rerun stops at the last rollback that was written
                    made.written().run();
                    return made.told().and(since);
                });
            } catch (CancellationException cancelledMeanwhile) {   // what was handed over already went with the job
                return CompletableFuture.completedFuture(new CommandResult(true, "cancelled"));
            } catch (InputException refused) {
                return CompletableFuture.completedFuture(CommandResult.refused(refused.getKey(), refused.getArgs()));
            }
        });
    }
}
