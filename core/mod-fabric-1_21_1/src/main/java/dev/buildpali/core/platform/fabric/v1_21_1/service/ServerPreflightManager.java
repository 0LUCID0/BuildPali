package dev.buildpali.core.platform.fabric.v1_21_1.service;

import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.platform.fabric.v1_21_1.command.OwnedBuilder;
import dev.buildpali.core.platform.fabric.v1_21_1.service.selection.ServerSelectionCoordinator;

import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.command.ServerBuilder;
import dev.buildpali.core.platform.fabric.v1_21_1.command.categories.UtilCommands;
import dev.buildpali.core.platform.fabric.v1_21_1.config.BuildPaliConfig;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import dev.buildpali.core.platform.fabric.v1_21_1.command.BlockCountEstimator;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * 대용량 블록 작업 사전 확인(Preflight) 및 제한 경고 전담 매니저.
 */
public final class ServerPreflightManager {

    private static final Logger LOGGER = LoggerFactory.getLogger("buildpali-preflight");
    private static final Map<String, PendingAction> PENDING_ACTIONS = new ConcurrentHashMap<>();

    private static final class PendingAction {
        final Runnable action;
        final String description;
        final long expiresAtMs;
        final long blocks;

        PendingAction(Runnable action, String description, long blocks, long ttlMs) {
            this.action = action;
            this.description = description;
            this.blocks = blocks;
            this.expiresAtMs = System.currentTimeMillis() + ttlMs;
        }

        boolean isExpired() {
            return System.currentTimeMillis() > expiresAtMs;
        }
    }

    private ServerPreflightManager() {}

    /** Engine words that don't write blocks: no confirmation, however big the selection. */
    private static final Set<String> READ_ONLY = Set.of(
        "undo", "redo", "clearhistory", "mask", "unmask", "gmask", "count", "distr", "copy");

    /**
     * FastAsyncWorldEdit's /confirm for {@code /bp system limit}: an edit estimated at more blocks
     * than the player's limit waits for {@code /bp system job confirm} (60 s) instead of running; before,
     * it only warned and ran anyway.
     *
     * @return true when the edit is held (the caller must not run it)
     */
    public static boolean holdOverLimit(ServerCommandSource source, String command, Runnable action) {
        return holdOverLimit(source, command, null, action);
    }

    /**
     * Overload of {@link #holdOverLimit(ServerCommandSource, String, Runnable)} using an explicit
     * {@code boxOverride} ({@code [pos1, pos2]}) when estimating volume instead of the player's selection.
     */
    public static boolean holdOverLimit(ServerCommandSource source, String command, BlockPos3i[] boxOverride,
                                        Runnable action) {
        try {
            ServerPlayerEntity player = source.getPlayer();
            if (player == null || command == null) return false;
            String word = command.trim().split("\\s+", 2)[0];
            if (READ_ONLY.contains(word)) return false;
            String id = player.getUuidAsString();
            int limit = UtilCommands.getPlayerLimit(OwnedBuilder.answersFor(player));
            if (limit < 0) return false;   // unlimited
            long blocks = (boxOverride != null && boxOverride.length == 2)
                ? BlockCountEstimator.estimateLong(command, boxOverride[0], boxOverride[1])
                : BlockCountEstimator.estimateLong(command, ServerSelectionCoordinator.getPlayerSelection(id));
            if (blocks <= limit) return false;
            if (ServerBuilder.is(player) || player instanceof OwnedBuilder) {   // nobody there to confirm
                source.sendError(BuildPaliCoreFabricMod.msg("msg.preflight.refused",
                    "desc", command, "blocks", String.valueOf(blocks), "max", String.valueOf(limit)));
                return true;
            }
            PENDING_ACTIONS.put(id, new PendingAction(action, command, blocks, 60_000L));
            player.sendMessage(BuildPaliCoreFabricMod.msg("msg.preflight.required",
                "desc", command, "blocks", String.valueOf(blocks), "max", String.valueOf(limit)), false);
            player.sendMessage(BuildPaliCoreFabricMod.msg("msg.preflight.how_to_confirm", "cmd", "/bp system job confirm"), false);
            return true;
        } catch (RuntimeException e) {
            LOGGER.warn("Preflight limit check failed for command '{}'; refusing fail-closed", command, e);
            return true;
        }
    }

    /**
     * 작업량이 설정된 최대 볼륨을 초과하는 경우 확인 대기 큐에 등록합니다.
     * @return 큐에 등록되었으면 true (즉시 실행 중지), 등록 불필요 시 false (즉시 진행 가능)
     */
    public static boolean queuePreflightAction(ServerPlayerEntity player, String description, long blocks, Runnable action) {
        if (player == null) return false;
        try {
            long max = EditLimits.forPlayer(player).maxBlocksPerEdit();
            if (blocks <= max) {
                return false; // No preflight required
            }
            if (player instanceof OwnedBuilder) {   // it must not confirm for its owner
                player.sendMessage(BuildPaliCoreFabricMod.msg("msg.preflight.refused",
                    "desc", description, "blocks", String.valueOf(blocks), "max", String.valueOf(max)), false);
                return true;
            }
            String pid = player.getUuidAsString();
            // TTL 60s for confirmation
            PENDING_ACTIONS.put(pid, new PendingAction(action, description, blocks, 60_000L));
            CompassService.sendCompassMessage(player, "msg.preflight.required", "desc", description, "blocks", String.valueOf(blocks), "max", String.valueOf(max));
            CompassService.sendCompassMessage(player, "msg.preflight.how_to_confirm", "cmd", "/bp system job confirm");
            return true;
        } catch (Throwable t) {
            LOGGER.warn("Preflight action queueing failed for '{}'; refusing fail-closed", description, t);
            return true;
        }
    }

    /**
     * 대기 중인 프리플라이트 액션을 확인하고 실행합니다.
     */
    public static boolean confirmPendingAction(ServerPlayerEntity player) {
        if (player == null) return false;
        String pid = player.getUuidAsString();
        PendingAction pa = PENDING_ACTIONS.remove(pid);
        if (pa == null) {
            player.sendMessage(BuildPaliCoreFabricMod.msg("msg.preflight.none"), false);
            return false;
        }
        if (pa.isExpired()) {
            player.sendMessage(BuildPaliCoreFabricMod.msg("msg.preflight.expired"), false);
            return false;
        }
        try {
            MinecraftServer srv = BuildPaliCoreFabricMod.getServer();
            if (srv != null) {
                srv.execute(() -> {
                    try { pa.action.run(); } catch (Throwable ignored) {}
                });
            } else {
                pa.action.run();
            }
            player.sendMessage(BuildPaliCoreFabricMod.msg("msg.preflight.executed", "desc", pa.description, "blocks", String.valueOf(pa.blocks)), false);
            return true;
        } catch (Throwable ignored) {
            return false;
        }
    }
}
