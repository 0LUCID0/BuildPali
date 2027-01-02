package dev.buildpali.core.platform.fabric.v1_21_1.service.selection;

import dev.buildpali.api.region.BlockSetRegion;
import dev.buildpali.api.region.Region;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.edit.mask.Mask;
import dev.buildpali.core.logic.edit.mask.MaskBinding;
import dev.buildpali.core.logic.edit.mask.MaskParser;
import dev.buildpali.core.logic.util.NewestOnly;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.command.executor.SelLassoHandler;
import dev.buildpali.core.platform.fabric.v1_21_1.io.LoadedGround;
import dev.buildpali.core.platform.fabric.v1_21_1.network.ClientPackets;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ForkJoinPool;
import java.util.function.BooleanSupplier;

/**
 * Turns a player's selection into just its blocks that match a mask, worked out beside the server: only their newest
 * question counts, and its answer only while the selection is still the one that was asked about.
 */
public final class SelectionFilter {

    private static final Logger LOGGER = LoggerFactory.getLogger("buildpali-selection");
    /** Cells of the selection's box that are looked at. */
    private static final int MAX_VOLUME = 8_000_000;
    /** Blocks a selection made of blocks may hold. */
    public static final int MAX_MATCHES = 500_000;

    /** The editor action that asks for it. */
    public static final String ACTION = "sel_filter";

    private static final NewestOnly<UUID> WORK = new NewestOnly<>(ForkJoinPool.commonPool(),
        e -> LOGGER.warn("A selection could not be filtered", e));

    /** The selection as it was asked about; {@code region} null for a box. */
    private record Asked(ServerWorld world, BlockPos3i pos1, BlockPos3i pos2, BlockPos3i min, BlockPos3i max, Region region) {

        static Asked of(ServerPlayerEntity player, SelectionService selection) {
            return new Asked(player.getServerWorld(), selection.getPos1(), selection.getPos2(), selection.getMin(),
                selection.getMax(), selection.getActiveRegion());
        }
    }

    private SelectionFilter() {}

    /** Starts filtering in place of what the player asked before; their next packets wait for the answer. */
    public static void ask(ServerPlayerEntity player, String maskExpr) {
        UUID id = player.getUuid();
        WORK.forget(id);
        ClientPackets.awaitAnswer(id);
        boolean started = false;
        try {
            started = start(player, id, maskExpr);
        } finally {
            if (!started) {
                // Let packets already sent with this request join its wait, as for an empty result.
                var server = player.getServerWorld().getServer();
                WORK.ask(id, outdated -> server.submit(() -> {
                    if (!outdated.getAsBoolean()) failed(player);
                }).join());
            }
        }
    }

    /** False when it is refused at once, which the player has been told. */
    private static boolean start(ServerPlayerEntity player, UUID id, String maskExpr) {
        SelectionService selection = BuildPaliCoreFabricMod.getPlayerSelection(player.getUuidAsString());
        if (selection == null || !selection.isComplete()) {
            refuse(player, "msg.engine.no_selection");
            return false;
        }
        String expr = maskExpr == null ? "" : maskExpr.trim();
        Mask mask;
        try {
            mask = MaskParser.parse(expr);
        } catch (RuntimeException e) {
            refuse(player, "msg.engine.bad_mask", "detail", e);
            return false;
        }
        Asked asked = Asked.of(player, selection);
        BlockPos3i min = asked.min, max = asked.max;
        long volume = (long) (max.getX() - min.getX() + 1) * (max.getY() - min.getY() + 1) * (max.getZ() - min.getZ() + 1);
        if (volume > MAX_VOLUME) {
            refuse(player, "msg.sel.filter.too_big_volume", "volume", volume, "max", MAX_VOLUME);
            return false;
        }
        WORK.ask(id, outdated -> {
            BooleanSupplier answer = () -> false;
            try {
                answer = filter(id, asked, mask, expr, outdated);
            } finally {
                BooleanSupplier give = answer;
                asked.world.getServer().submit(() -> {
                    if (outdated.getAsBoolean()) return;
                    boolean selected = false;
                    try {
                        selected = give.getAsBoolean();
                    } finally {
                        if (selected) ClientPackets.answered(id);
                        else failed(player);
                    }
                }).join();   // until then this is the one being worked on, which a newer question stops
            }
        });
        return true;
    }

    /** Stops what the player asked for: they left. */
    public static void forget(UUID player) {
        WORK.forget(player);
    }

    /** Works the answer out; what it returns gives it to the player, on the server thread. */
    private static BooleanSupplier filter(UUID id, Asked asked, Mask mask, String expr, BooleanSupplier outdated) {
        BlockPos3i min = asked.min, max = asked.max;
        LoadedGround ground = new LoadedGround(asked.world, min, max);
        Mask bound = MaskBinding.bind(mask, ground, min, max, min, id.toString());
        List<BlockPos3i> kept = new ArrayList<>();
        int notLoaded = 0;
        boolean tooMany = false;
        for (int cx = min.getX() >> 4; cx <= max.getX() >> 4 && !tooMany; cx++) {
            for (int cz = min.getZ() >> 4; cz <= max.getZ() >> 4 && !tooMany; cz++) {
                if (outdated.getAsBoolean()) return () -> false;
                if (ground.isLoaded(cx, cz)) tooMany = !keep(asked, ground, bound, cx, cz, kept);
                else notLoaded++;
            }
        }
        Region found = tooMany || kept.isEmpty() ? null : new BlockSetRegion(kept);
        boolean more = tooMany;
        int missing = notLoaded;
        return () -> {
            ServerPlayerEntity player = asked.world.getServer().getPlayerManager().getPlayer(id);
            if (player == null) return false;
            SelectionService now = BuildPaliCoreFabricMod.getPlayerSelection(player.getUuidAsString());
            if (now == null || !asked.equals(Asked.of(player, now))) return false;   // another selection since
            if (more) {
                refuse(player, "msg.sel.filter.too_many", "max", MAX_MATCHES);
                return false;
            }
            if (missing > 0) player.sendMessage(BuildPaliCoreFabricMod.msg("msg.sel.filter.not_loaded", "count", missing), false);
            if (found == null) {
                refuse(player, "msg.sel.filter.none", "mask", expr);
                return false;
            }
            SelLassoHandler.selectRegion(player, found);
            player.sendMessage(BuildPaliCoreFabricMod.msg("msg.sel.filter.done", "count", kept.size(), "mask", expr), true);
            return true;
        };
    }

    /** Adds the chunk's selected cells that match; false when they are more than a selection may hold. */
    private static boolean keep(Asked asked, LoadedGround ground, Mask mask, int cx, int cz, List<BlockPos3i> kept) {
        BlockPos3i min = asked.min, max = asked.max;
        int x0 = Math.max(min.getX(), cx << 4), x1 = Math.min(max.getX(), (cx << 4) + 15);
        int z0 = Math.max(min.getZ(), cz << 4), z1 = Math.min(max.getZ(), (cz << 4) + 15);
        for (int y = min.getY(); y <= max.getY(); y++) {
            for (int x = x0; x <= x1; x++) {
                for (int z = z0; z <= z1; z++) {
                    BlockPos3i pos = BlockPos3i.of(x, y, z);
                    if (asked.region != null && !asked.region.contains(pos)) continue;
                    if (!mask.test(pos, ground.getBlock(pos).getId())) continue;
                    if (kept.size() == MAX_MATCHES) return false;
                    kept.add(pos);
                }
            }
        }
        return true;
    }

    private static void failed(ServerPlayerEntity player) {
        if (ClientPackets.answerFailed(player.getUuid())) refuse(player, "msg.sel.filter.dropped");
    }

    private static void refuse(ServerPlayerEntity player, String why, Object... values) {
        player.sendMessage(BuildPaliCoreFabricMod.msg("msg.error", "message",
            BuildPaliCoreFabricMod.getLocalizedString(why, values)), false);
    }
}
