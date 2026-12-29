package dev.buildpali.ai.platform.fabric.v1_21_1.command.handlers;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.context.CommandContext;
import dev.buildpali.ai.logic.analysis.SymmetryAnalysis;
import dev.buildpali.ai.logic.analysis.TreeAnalyzer;
import dev.buildpali.ai.logic.analysis.evaluation.EvaluationDimension;
import dev.buildpali.ai.platform.fabric.v1_21_1.BuildPaliAiFabricMod;
import dev.buildpali.ai.platform.fabric.v1_21_1.ai.AiRuntime;
import dev.buildpali.ai.platform.fabric.v1_21_1.ai.AiSession;
import dev.buildpali.ai.platform.fabric.v1_21_1.analysis.FabricTreeAnalyzer;
import net.minecraft.block.BlockState;
import net.minecraft.registry.Registries;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;

import java.util.Map;

/** 구조/나무 분석 명령 핸들러 (i18n). */
public final class AiAnalysisHandler {

    private AiAnalysisHandler() {}

    private static AiRuntime getRuntime() {
        return BuildPaliAiFabricMod.getRuntime();
    }

    public static int executeAnalyzeTree(CommandContext<ServerCommandSource> ctx) {
        ServerCommandSource source = ctx.getSource();
        ServerPlayerEntity player = source.getPlayer();

        if (player == null) {
            source.sendError(Text.translatable("ai.common.players_only"));
            return 0;
        }

        HitResult hitResult = player.raycast(20.0, 0.0f, false);

        if (hitResult.getType() != HitResult.Type.BLOCK) {
            source.sendError(Text.translatable("ai.analysis.look_at_block"));
            return 0;
        }

        BlockHitResult blockHit = (BlockHitResult) hitResult;
        BlockPos pos = blockHit.getBlockPos();
        ServerWorld world = source.getWorld();

        TreeAnalyzer.AnalysisResult result = FabricTreeAnalyzer.analyze(world, pos);

        displayAnalysisResult(source, pos, result);

        if (result.getType() != TreeAnalyzer.LogType.UNKNOWN) {
            addResultToAiSession(player, result);
        }

        return Command.SINGLE_SUCCESS;
    }

    private static void displayAnalysisResult(
            ServerCommandSource source,
            BlockPos pos,
            TreeAnalyzer.AnalysisResult result) {
        source.sendFeedback(() -> Text.translatable("ai.analysis.tree.header"), false);
        source.sendFeedback(() -> Text.translatable("ai.analysis.tree.pos", pos.getX(), pos.getY(), pos.getZ()), false);

        String typeColor;
        String typeKey;
        switch (result.getType()) {
            case NATURAL_TREE:
                typeColor = "§a";
                typeKey = "ai.analysis.tree.natural";
                break;
            case STRUCTURAL_PILLAR:
                typeColor = "§c";
                typeKey = "ai.analysis.tree.pillar";
                break;
            default:
                typeColor = "§7";
                typeKey = "ai.analysis.tree.unknown";
                break;
        }

        source.sendFeedback(() -> Text.translatable("ai.analysis.tree.type", typeColor, Text.translatable(typeKey)), false);
        source.sendFeedback(() -> Text.translatable("ai.analysis.tree.confidence",
                String.format("%.1f", result.getConfidence() * 100)), false);
        source.sendFeedback(() -> Text.translatable("ai.analysis.tree.reason", result.getReason()), false);
        source.sendFeedback(() -> Text.translatable("ai.analysis.divider"), false);
    }

    private static void addResultToAiSession(
            ServerPlayerEntity player,
            TreeAnalyzer.AnalysisResult result) {
        String typeText = result.getType() == TreeAnalyzer.LogType.NATURAL_TREE
                ? "natural tree"
                : "structural pillar";
        AiSession session = getRuntime().getSession(player.getUuidAsString());
        session.addUserMessage(String.format("The analyzed log is a %s (confidence: %.1f%%). %s",
                typeText, result.getConfidence() * 100, result.getReason()));
    }

    static SymmetryAnalysis.Result analyzeSymmetry(
            ServerWorld world,
            int minX, int minY, int minZ,
            int maxX, int maxY, int maxZ
    ) {
        BlockPos.Mutable mut = new BlockPos.Mutable();
        class ReusableBlockInfo implements SymmetryAnalysis.BlockInfo {
            BlockState state;
            @Override public String getBlockType() {
                return Registries.BLOCK.getId(state.getBlock()).toString();
            }
            @Override public boolean isAir() {
                return state.isAir();
            }
        }
        ReusableBlockInfo info = new ReusableBlockInfo();
        SymmetryAnalysis.BlockAccessor accessor = (x, y, z) -> {
            mut.set(x, y, z);
            info.state = world.getBlockState(mut);
            return info;
        };

        return SymmetryAnalysis.analyzeSymmetry(accessor, minX, minY, minZ, maxX, maxY, maxZ);
    }

    public static Map<EvaluationDimension, Integer> calculateDynamicScores(ServerPlayerEntity player) {
        return BuildEvaluationHandler.calculateDynamicScores(player);
    }

    public static int executeEvaluate(CommandContext<ServerCommandSource> ctx) {
        return BuildEvaluationHandler.executeEvaluate(ctx);
    }

    public static int executeEvaluateWithArgs(CommandContext<ServerCommandSource> ctx, String args) {
        return BuildEvaluationHandler.executeEvaluateWithArgs(ctx, args);
    }

    public static int executeColorVariance(CommandContext<ServerCommandSource> ctx) {
        return BuildEvaluationHandler.executeColorVariance(ctx);
    }
}

