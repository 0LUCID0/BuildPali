package dev.buildpali.ai.platform.fabric.v1_21_1.command.support;

import dev.buildpali.core.platform.fabric.v1_21_1.service.system.LocalizationService;
import java.util.Locale;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;

/**
 * 결합도 0인 순수 유틸리티(시간/지면/진행 메시지).
 * <p>{@link dev.buildpali.ai.platform.fabric.v1_21_1.command.AiCommands}에서 점진적으로 이동될 첫 번째 그룹.
 */
public final class AiTextSupport {

    private static final long DAWN_START_TICK = 450;
    private static final long DAWN_END_TICK = 23_450;
    private static final long DAY_END_TICK = 11_000;
    private static final long DUSK_END_TICK = 13_000;

    private static final String TIME_DAWN = "dawn";
    private static final String TIME_DAY = "day";
    private static final String TIME_DUSK = "dusk";
    private static final String TIME_NIGHT = "night";

    private static final String ACTION_IN_PROGRESS = "ai.action.in_progress";
    private static final String ACTION_MAKING_FOUNDATION = "ai.action.making_foundation";
    private static final String ACTION_BUILDING_STRUCTURE = "ai.action.building_structure";
    private static final String ACTION_BUILDING_ROOF = "ai.action.building_roof";
    private static final String ACTION_BUILDING_DOME_ROOF = "ai.action.building_dome_roof";
    private static final String ACTION_BUILDING_STAIRS_STYLE = "ai.action.building_stairs_style";
    private static final String ACTION_ADDING_DECOR = "ai.action.adding_decor";
    private static final String ACTION_HOLLOWING = "ai.action.hollowing";
    private static final String ACTION_FILLING = "ai.action.filling";
    private static final String ACTION_APPLYING_FINISH = "ai.action.applying_finish";
    private static final String ACTION_GENERATING_MAZE = "ai.action.generating_maze";
    private static final String ACTION_GENERATING_TERRAIN = "ai.action.generating_terrain";

    private static final String TOKEN_SHAPE = "generate ";
    private static final String TOKEN_SPHERE = "sphere";
    private static final String TOKEN_CYLINDER = "cylinder";
    private static final String TOKEN_CONE = "cone";
    private static final String TOKEN_DOME = "dome";
    private static final String TOKEN_PYRAMID = "pyramid";
    private static final String TOKEN_EDIT = "edit";
    private static final String TOKEN_HOLLOW = "hollow";
    private static final String TOKEN_FILL = "fill";
    private static final String TOKEN_SET = "set";
    private static final String TOKEN_GEN = "gen";
    private static final String TOKEN_MAZE = "maze";

    private AiTextSupport() {}

    public static String getTimeOfDayDescription(long ticks) {
        if (ticks < DAWN_START_TICK || ticks >= DAWN_END_TICK) return TIME_DAWN;
        if (ticks < DAY_END_TICK) return TIME_DAY;
        if (ticks < DUSK_END_TICK) return TIME_DUSK;
        return TIME_NIGHT;
    }

    /** Returns a concise human-readable action label for a single command step. */
    /** The language key naming what {@code cmd} is doing, for the progress line. */
    public static String actionKey(String cmd) {
        String action = ACTION_IN_PROGRESS;
        String n = cmd == null ? "" : cmd.toLowerCase(Locale.ROOT);

        if (n.contains(TOKEN_SHAPE) && n.contains(TOKEN_SPHERE)) action = ACTION_MAKING_FOUNDATION;
        else if (n.contains(TOKEN_SHAPE) && n.contains(TOKEN_CYLINDER)) action = ACTION_BUILDING_STRUCTURE;
        else if (n.contains(TOKEN_SHAPE) && n.contains(TOKEN_CONE)) action = ACTION_BUILDING_ROOF;
        else if (n.contains(TOKEN_SHAPE) && n.contains(TOKEN_DOME)) action = ACTION_BUILDING_DOME_ROOF;
        else if (n.contains(TOKEN_SHAPE) && n.contains(TOKEN_PYRAMID)) action = ACTION_BUILDING_STAIRS_STYLE;
        else if (n.contains(TOKEN_SHAPE)) action = ACTION_ADDING_DECOR;
        else if (n.contains(TOKEN_EDIT) && n.contains(TOKEN_HOLLOW)) action = ACTION_HOLLOWING;
        else if (n.contains(TOKEN_EDIT) && n.contains(TOKEN_FILL)) action = ACTION_FILLING;
        else if (n.contains(TOKEN_EDIT) && n.contains(TOKEN_SET)) action = ACTION_APPLYING_FINISH;
        else if (n.contains(TOKEN_GEN) && n.contains(TOKEN_MAZE)) action = ACTION_GENERATING_MAZE;
        else if (n.contains(TOKEN_GEN)) action = ACTION_GENERATING_TERRAIN;
        return action;
    }

    /** 진행 단계 메시지: "[AI] (n/m) <설명>... /bp <cmd>". */
    public static String getProgressMessage(String cmd, int stepNum, int totalSteps) {
        String action = actionKey(cmd);
        String n = cmd == null ? "" : cmd.toLowerCase(Locale.ROOT);
        if (n.contains(TOKEN_SHAPE) && n.contains(TOKEN_SPHERE) && stepNum != 1) {
            action = ACTION_ADDING_DECOR;
        } else if (n.contains(TOKEN_SHAPE) && n.contains(TOKEN_CYLINDER) && stepNum > totalSteps / 2) {
            action = ACTION_ADDING_DECOR;
        }

        String displayCmd = cmd == null ? "" : cmd.trim();
        if (displayCmd.startsWith("/")) displayCmd = displayCmd.substring(1).trim();
        if (displayCmd.startsWith("bp ")) displayCmd = displayCmd.substring(3).trim();
        return String.format(Locale.ROOT, "[AI] (%d/%d) %s... /bp %s", stepNum, totalSteps, LocalizationService.translated(action).getString(), displayCmd);
    }

    public static int findGroundLevel(ServerWorld world, BlockPos pos) {
        BlockPos.Mutable checkPos = new BlockPos.Mutable(pos.getX(), pos.getY(), pos.getZ());
        for (int y = pos.getY(); y > world.getBottomY(); y--) {
            checkPos.setY(y);
            var state = world.getBlockState(checkPos);
            if (!state.isAir() && state.isSolidBlock(world, checkPos)) {
                return y;
            }
        }
        return world.getBottomY();
    }
}

