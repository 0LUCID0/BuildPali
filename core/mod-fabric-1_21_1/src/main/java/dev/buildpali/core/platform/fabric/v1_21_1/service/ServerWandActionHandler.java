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
                String coords = action.substring("thru:".length());
                String[] parts = coords.split(",");
                if (parts.length == 3) {
                    int x = Integer.parseInt(parts[0]);
                    int y = Integer.parseInt(parts[1]);
                    int z = Integer.parseInt(parts[2]);
                    NavCommandExecutor.executeThruDirect(player, x, y, z);
                }
                return;
            }
            if (action.startsWith("jumpto:")) {
                String coords = action.substring("jumpto:".length());
                String[] parts = coords.split(",");
                if (parts.length == 3) {
                    int x = Integer.parseInt(parts[0]);
                    int y = Integer.parseInt(parts[1]);
                    int z = Integer.parseInt(parts[2]);
                    NavCommandExecutor.executeJumptoDirect(player, x, y, z);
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
                String coords = action.substring("pos1:".length());
                String[] parts = coords.split(",");
                if (parts.length == 3) {
                    int x = Integer.parseInt(parts[0]);
                    int y = Integer.parseInt(parts[1]);
                    int z = Integer.parseInt(parts[2]);
                    if (ServerSelectionCoordinator.setPlayerPos1(player.getUuidAsString(), new BlockPos3i(x, y, z))) {
                        CompassService.sendCompassMessage(player, "msg.pos1.set", "x", String.valueOf(x), "y", String.valueOf(y), "z", String.valueOf(z));
                        ServerSelectionCoordinator.sendSelectionInfoIfComplete(player);
                    }
                }
                return;
            }
            if (action.startsWith("pos2:")) {
                String coords = action.substring("pos2:".length());
                String[] parts = coords.split(",");
                if (parts.length == 3) {
                    int x = Integer.parseInt(parts[0]);
                    int y = Integer.parseInt(parts[1]);
                    int z = Integer.parseInt(parts[2]);
                    if (ServerSelectionCoordinator.setPlayerPos2(player.getUuidAsString(), new BlockPos3i(x, y, z))) {
                        CompassService.sendCompassMessage(player, "msg.pos2.set", "x", String.valueOf(x), "y", String.valueOf(y), "z", String.valueOf(z));
                        ServerSelectionCoordinator.sendSelectionInfoIfComplete(player);
                    }
                }
            }
        } catch (Throwable t) {
            LOGGER.warn("handleWandAction error: {}", t.getMessage());
        }
    }
}
