package dev.buildpali.core.platform.fabric.v1_21_1.service;

import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.platform.fabric.v1_21_1.command.executor.NavCommandExecutor;
import dev.buildpali.core.platform.fabric.v1_21_1.util.RaycastHelper;
import net.minecraft.server.network.ServerPlayerEntity;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * C2S WandActionPayload 패킷 수신 시 완드 관련 액션(컴퍼스, hpos, pos1, pos2, jumpto, thru, confirm 등)을 라우팅하는 핸들러.
 */
public final class ServerWandActionHandler {

    private static final Logger LOGGER = LoggerFactory.getLogger("buildpali-wand-action");

    private ServerWandActionHandler() {}

    /**
     * 완드 액션 문자열을 해석하여 적절한 서비스 메서드를 실행합니다.
     */
    public static void handleWandAction(ServerPlayerEntity player, String action) {
        if (player == null || action == null) return;
        try {
            if (action.equalsIgnoreCase("compass")) {
                CompassService.toggleCompassForPlayer(player);
                return;
            }
            if (action.equalsIgnoreCase("confirm")) {
                ServerPreflightManager.confirmPendingAction(player);
                return;
            }
            if (action.startsWith("thru:")) {
                int[] p = parseCoords(action.substring("thru:".length()));
                if (p != null) {
                    NavCommandExecutor.executeThruDirect(player, p[0], p[1], p[2]);
                }
                return;
            }
            if (action.startsWith("jumpto:")) {
                int[] p = parseCoords(action.substring("jumpto:".length()));
                if (p != null) {
                    NavCommandExecutor.executeJumptoDirect(player, p[0], p[1], p[2]);
                }
                return;
            }
            if (action.equalsIgnoreCase("hpos1")) {
                RaycastHelper.performHPos1(player);
                return;
            }
            if (action.equalsIgnoreCase("hpos2")) {
                RaycastHelper.performHPos2(player);
                return;
            }
            if (action.startsWith("pos1:")) {
                int[] p = parseCoords(action.substring("pos1:".length()));
                if (p != null) {
                    if (ServerSelectionCoordinator.setPlayerPos1(player.getUuidAsString(), new BlockPos3i(p[0], p[1], p[2]))) {
                        CompassService.sendCompassMessage(player, "msg.pos1.set", "x", String.valueOf(p[0]), "y", String.valueOf(p[1]), "z", String.valueOf(p[2]));
                        ServerSelectionCoordinator.sendSelectionInfoIfComplete(player);
                    }
                }
                return;
            }
            if (action.startsWith("pos2:")) {
                int[] p = parseCoords(action.substring("pos2:".length()));
                if (p != null) {
                    if (ServerSelectionCoordinator.setPlayerPos2(player.getUuidAsString(), new BlockPos3i(p[0], p[1], p[2]))) {
                        CompassService.sendCompassMessage(player, "msg.pos2.set", "x", String.valueOf(p[0]), "y", String.valueOf(p[1]), "z", String.valueOf(p[2]));
                        ServerSelectionCoordinator.sendSelectionInfoIfComplete(player);
                    }
                }
                return;
            }
        } catch (Throwable t) {
            LOGGER.warn("Failed to handle wand action: {}", action, t);
        }
    }

    private static int[] parseCoords(String coords) {
        int c1 = coords.indexOf(',');
        if (c1 <= 0) return null;
        int c2 = coords.indexOf(',', c1 + 1);
        if (c2 <= c1) return null;
        try {
            int x = Integer.parseInt(coords.substring(0, c1));
            int y = Integer.parseInt(coords.substring(c1 + 1, c2));
            int z = Integer.parseInt(coords.substring(c2 + 1));
            return new int[]{x, y, z};
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
