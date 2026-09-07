package dev.buildpali.core.platform.fabric.v1_21_1.service;

import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.command.categories.UtilCommands;
import dev.buildpali.core.platform.fabric.v1_21_1.config.BuildPaliConfig;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 대용량 블록 작업 사전 확인(Preflight) 및 제한 경고 전담 매니저.
 */
public final class ServerPreflightManager {

    private static final Map<String, PendingAction> PENDING_ACTIONS = new ConcurrentHashMap<>();

    private static final class PendingAction {
        final Runnable action;
        final String description;
        final long expiresAtMs;
        final int blocks;

        PendingAction(Runnable action, String description, int blocks, long ttlMs) {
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

    /**
     * 플레이어의 블록 제한을 현재 선택 영역 볼륨과 비교하여 초과 시 경고 메시지를 전송합니다.
     */
    public static void checkAndWarnLimit(ServerCommandSource source) {
        try {
            ServerPlayerEntity player = source.getPlayer();
            if (player == null) return;
            String id = player.getUuidAsString();
            int limit = UtilCommands.getPlayerLimit(id);
            if (limit < 0) return; // unlimited

            SelectionService sel = ServerSelectionCoordinator.getPlayerSelection(id);
            if (sel == null || !sel.isComplete()) return;
            BlockPos3i min = sel.getMin();
            BlockPos3i max = sel.getMax();
            if (min == null || max == null) return;
            long vol = (long) (Math.abs(max.getX() - min.getX()) + 1)
                     * (Math.abs(max.getY() - min.getY()) + 1)
                     * (Math.abs(max.getZ() - min.getZ()) + 1);
            if (vol > limit) {
                final long v = vol;
                final int l = limit;
                player.sendMessage(Text.literal(
                    "§e⚠ [BuildPali] §r선택 영역 §b" + v + "§r 블록 > 제한 §b" + l
                    + "§r 블록. §7/bp util limit unlimited§r 으로 해제 가능."), false);
            }
        } catch (Exception ignored) {}
    }

    /**
     * 작업량이 설정된 최대 볼륨을 초과하는 경우 확인 대기 큐에 등록합니다.
     * @return 큐에 등록되었으면 true (즉시 실행 중지), 등록 불필요 시 false (즉시 진행 가능)
     */
    public static boolean queuePreflightAction(ServerPlayerEntity player, String description, int blocks, Runnable action) {
        if (player == null) return false;
        try {
            BuildPaliConfig cfg = BuildPaliCoreFabricMod.getConfig();
            int max = cfg != null ? cfg.getMaxSelectionVolume() : 200_000;
            if (blocks <= max) {
                return false; // No preflight required
            }
            String pid = player.getUuidAsString();
            // TTL 60s for confirmation
            PENDING_ACTIONS.put(pid, new PendingAction(action, description, blocks, 60_000L));
            CompassService.sendCompassMessage(player, "msg.preflight.required", "desc", description, "blocks", String.valueOf(blocks), "max", String.valueOf(max));
            CompassService.sendCompassMessage(player, "msg.preflight.how_to_confirm", "cmd", "wand:confirm or /bp confirm");
            return true;
        } catch (Throwable ignored) {}
        return false;
    }

    /**
     * 대기 중인 프리플라이트 액션을 확인하고 실행합니다.
     */
    public static boolean confirmPendingAction(ServerPlayerEntity player) {
        if (player == null) return false;
        String pid = player.getUuidAsString();
        PendingAction pa = PENDING_ACTIONS.remove(pid);
        if (pa == null) {
            CompassService.sendCompassMessage(player, "msg.preflight.none");
            return false;
        }
        if (pa.isExpired()) {
            CompassService.sendCompassMessage(player, "msg.preflight.expired");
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
            CompassService.sendCompassMessage(player, "msg.preflight.executed", "desc", pa.description, "blocks", String.valueOf(pa.blocks));
            return true;
        } catch (Throwable ignored) {
            return false;
        }
    }
}
