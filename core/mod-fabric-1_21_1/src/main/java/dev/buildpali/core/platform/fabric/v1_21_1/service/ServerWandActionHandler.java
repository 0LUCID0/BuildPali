package dev.buildpali.core.platform.fabric.v1_21_1.service;

import dev.buildpali.core.platform.fabric.v1_21_1.service.system.PermissionService;
import dev.buildpali.core.platform.fabric.v1_21_1.service.selection.ServerSelectionCoordinator;

import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.platform.fabric.v1_21_1.command.executor.NavCommandExecutor;
import dev.buildpali.core.platform.fabric.v1_21_1.util.RaycastHelper;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * C2S WandActionPayload 패킷 수신 시 완드 관련 액션(컴퍼스, hpos, pos1, pos2, jumpto, thru 등)을 라우팅하는 핸들러.
 */
public final class ServerWandActionHandler {

    private static final Logger LOGGER = LoggerFactory.getLogger("buildpali-wand-action");

    private ServerWandActionHandler() {}

    /**
     * 완드 액션 문자열을 해석하여 적절한 서비스 메서드를 실행합니다.
     */
    public static void handleWandAction(ServerPlayerEntity player, String action) {
        if (player == null || action == null) return;
        String node = nodeFor(action);
        if (node == null || !PermissionService.mayUse(player, node)) return;
        try {
            if (action.equals("compass")) {
                CompassService.toggleCompassForPlayer(player);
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
            if (action.equals("hpos1")) {
                RaycastHelper.performHPos1(player);
                return;
            }
            if (action.equals("hpos2")) {
                RaycastHelper.performHPos2(player);
                return;
            }
            if (action.startsWith("pos1:")) {
                int[] p = parseCoords(action.substring("pos1:".length()));
                if (p != null) {
                    if (ServerSelectionCoordinator.setPlayerPos1(player.getUuidAsString(), new BlockPos3i(p[0], p[1], p[2]))) {
                        CompassService.sendPosSet(player, true, p[0], p[1], p[2], false);
                    }
                }
                return;
            }
            if (action.startsWith("pos2:")) {
                int[] p = parseCoords(action.substring("pos2:".length()));
                if (p != null) {
                    if (ServerSelectionCoordinator.setPlayerPos2(player.getUuidAsString(), new BlockPos3i(p[0], p[1], p[2]))) {
                        CompassService.sendPosSet(player, false, p[0], p[1], p[2], false);
                    }
                }
                return;
            }
        } catch (Throwable t) {
            LOGGER.warn("Failed to handle wand action: {}", action, t);
        }
    }

    /** The node {@code action} takes; null for one this server doesn't have. */
    static String nodeFor(String action) {
        int colon = action.indexOf(':');
        return switch (colon < 0 ? action : action.substring(0, colon)) {
            case "compass", "thru", "jumpto" -> PermissionService.NAVIGATE_NODE;
            case "pos1", "pos2", "hpos1", "hpos2" -> "buildpali.selection";
            default -> null;
        };
    }

    /** "x,y,z" inside the world's border of coordinates, else null. */
    static int[] parseCoords(String coords) {
        int c1 = coords.indexOf(',');
        if (c1 <= 0) return null;
        int c2 = coords.indexOf(',', c1 + 1);
        if (c2 <= c1) return null;
        try {
            int x = Integer.parseInt(coords.substring(0, c1));
            int y = Integer.parseInt(coords.substring(c1 + 1, c2));
            int z = Integer.parseInt(coords.substring(c2 + 1));
            return World.isValid(new BlockPos(x, y, z)) ? new int[]{x, y, z} : null;
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
