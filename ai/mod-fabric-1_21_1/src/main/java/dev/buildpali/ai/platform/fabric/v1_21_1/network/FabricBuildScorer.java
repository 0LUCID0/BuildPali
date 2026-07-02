package dev.buildpali.ai.platform.fabric.v1_21_1.network;

import dev.buildpali.ai.logic.analysis.evaluation.EvaluationDimension;
import dev.buildpali.ai.logic.analysis.evaluation.PlatformBuildScorer;
import dev.buildpali.ai.platform.fabric.v1_21_1.command.handlers.AiAnalysisHandler;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import java.util.Map;
import java.util.List;

/**
 * Fabric 환경에서 플레이어 데이터 및 블록 데이터를 수집하여 점수를 계산하는
 * PlatformBuildScorer의 Fabric 전용 구현체.
 */
public final class FabricBuildScorer implements PlatformBuildScorer {
    @Override
    public Map<EvaluationDimension, Integer> calculateScores(String playerId) {
        MinecraftServer server = null;
        try {
            Class<?> coreModClass = Class.forName("dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod");
            server = (MinecraftServer) coreModClass.getMethod("getServer").invoke(null);
        } catch (Exception ignored) {}

        if (server != null) {
            List<ServerPlayerEntity> players = server.getPlayerManager().getPlayerList();
            if (!players.isEmpty()) {
                return AiAnalysisHandler.calculateDynamicScores(players.get(0));
            }
        }
        return null;
    }
}
