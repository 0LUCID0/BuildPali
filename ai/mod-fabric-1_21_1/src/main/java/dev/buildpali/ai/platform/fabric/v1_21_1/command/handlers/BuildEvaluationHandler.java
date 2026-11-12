package dev.buildpali.ai.platform.fabric.v1_21_1.command.handlers;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.context.CommandContext;
import dev.buildpali.ai.logic.analysis.SymmetryAnalysis;
import dev.buildpali.ai.logic.analysis.aesthetics.AestheticEvaluator;
import dev.buildpali.ai.logic.analysis.aesthetics.AestheticReport;
import dev.buildpali.ai.logic.analysis.evaluation.AntiBiasBuildEvaluator;
import dev.buildpali.ai.logic.analysis.evaluation.BuildEvaluationRequest;
import dev.buildpali.ai.logic.analysis.evaluation.BuildEvaluationResult;
import dev.buildpali.ai.logic.analysis.evaluation.EvaluationDimension;
import dev.buildpali.ai.logic.analysis.evaluation.ResourcePackColorVarianceDetector;
import net.minecraft.registry.Registries;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * 건축물 평가(Build Evaluation) 및 리소스팩 색상 편차(Color Variance) 분석 핸들러.
 */
public final class BuildEvaluationHandler {

    private static final Pattern WHITESPACE_PATTERN = Pattern.compile("\\s+");

    private BuildEvaluationHandler() {}

    public static Map<EvaluationDimension, Integer> calculateDynamicScores(ServerPlayerEntity player) {
        if (player == null) {
            return null;
        }
        Map<EvaluationDimension, Integer> scores = null;

        try {
            Class<?> coreModClass = Class.forName("dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod");
            Object selService = coreModClass.getMethod("getPlayerSelection", String.class)
                    .invoke(null, player.getUuidAsString());
            if (selService != null) {
                boolean isComplete = (boolean) selService.getClass().getMethod("isComplete").invoke(selService);
                if (isComplete) {
                    Object min = selService.getClass().getMethod("getMin").invoke(selService);
                    Object max = selService.getClass().getMethod("getMax").invoke(selService);
                    if (min != null && max != null) {
                        scores = new EnumMap<>(EvaluationDimension.class);
                        scores.put(EvaluationDimension.CONTEXT_FIT, 80);
                        int minX = (int) min.getClass().getMethod("getX").invoke(min);
                        int minY = (int) min.getClass().getMethod("getY").invoke(min);
                        int minZ = (int) min.getClass().getMethod("getZ").invoke(min);
                        int maxX = (int) max.getClass().getMethod("getX").invoke(max);
                        int maxY = (int) max.getClass().getMethod("getY").invoke(max);
                        int maxZ = (int) max.getClass().getMethod("getZ").invoke(max);

                        long sizeX = (long) (maxX - minX) + 1;
                        long sizeY = (long) (maxY - minY) + 1;
                        long sizeZ = (long) (maxZ - minZ) + 1;
                        long totalBlocks = sizeX * sizeY * sizeZ;

                        int sampleRate = totalBlocks > 10000 ? 2 : 1;
                        Map<net.minecraft.block.Block, Integer> rawCounts = new HashMap<>();
                        Map<String, String> sampledVoxels = sampleRate == 1 ? new HashMap<>() : null;
                        long filledBlocks = 0;
                        BlockPos.Mutable blockPos = new BlockPos.Mutable();
                        ServerWorld pWorld = player.getServerWorld();

                        for (int x = minX; x <= maxX; x += sampleRate) {
                            for (int y = minY; y <= maxY; y += sampleRate) {
                                for (int z = minZ; z <= maxZ; z += sampleRate) {
                                    blockPos.set(x, y, z);
                                    var blockState = pWorld.getBlockState(blockPos);
                                    if (!blockState.isAir()) {
                                        net.minecraft.block.Block b = blockState.getBlock();
                                        rawCounts.put(b, rawCounts.getOrDefault(b, 0) + 1);
                                        if (sampledVoxels != null) {
                                            sampledVoxels.put(x + "," + y + "," + z, Registries.BLOCK.getId(b).toString());
                                        }
                                        filledBlocks++;
                                    }
                                }
                            }
                        }

                        Map<String, Integer> blockCounts = new HashMap<>(rawCounts.size());
                        for (Map.Entry<net.minecraft.block.Block, Integer> entry : rawCounts.entrySet()) {
                            String blockName = entry.getKey().getTranslationKey().replace("block.minecraft.", "");
                            blockCounts.put(blockName, entry.getValue());
                        }

                        int aesthetics;
                        if (sampledVoxels != null) {
                            AestheticReport aestheticReport = new AestheticEvaluator().evaluate(sampledVoxels);
                            if (aestheticReport.isEvaluated()) {
                                aesthetics = aestheticReport.overallScore();
                            } else {
                                aesthetics = 60 + Math.min(25, blockCounts.size() * 3);
                            }
                        } else {
                            int uniqueBlocks = blockCounts.size();
                            aesthetics = 60 + Math.min(25, uniqueBlocks * 3);
                            SymmetryAnalysis.Result symmetry = AiAnalysisHandler.analyzeSymmetry(player.getServerWorld(), minX, minY, minZ, maxX, maxY, maxZ);
                            if (symmetry.getSymmetryScore() > 0.5) {
                                aesthetics += 10;
                            }
                        }
                        scores.put(EvaluationDimension.AESTHETICS, Math.min(100, aesthetics));

                        int functionalCount = 0;
                        int lightCount = 0;
                        int supportingCount = 0;
                        for (Map.Entry<String, Integer> entry : blockCounts.entrySet()) {
                            String name = entry.getKey().toLowerCase(java.util.Locale.ROOT);
                            if (name.contains("chest") || name.contains("door") || name.contains("bed")
                                    || name.contains("furnace") || name.contains("table") || name.contains("hopper")
                                    || name.contains("lectern") || name.contains("anvil")) {
                                    functionalCount += entry.getValue();
                            }
                            if (name.contains("torch") || name.contains("lantern") || name.contains("glowstone")
                                    || name.contains("sea_lantern") || name.contains("lamp")) {
                                    lightCount += entry.getValue();
                            }
                            if (name.contains("stone") || name.contains("brick") || name.contains("log")
                                    || name.contains("wood") || name.contains("iron") || name.contains("obsidian")
                                    || name.contains("concrete")) {
                                    supportingCount += entry.getValue();
                            }
                        }
                        scores.put(EvaluationDimension.FUNCTIONALITY, 45 + Math.min(45, functionalCount * 5));

                        double supportingRatio = filledBlocks > 0 ? (double) supportingCount / filledBlocks : 0.0;
                        scores.put(EvaluationDimension.STRUCTURAL_QUALITY, 50 + (int) Math.round(supportingRatio * 45.0));

                        scores.put(EvaluationDimension.SURVIVAL_SAFETY, 50 + Math.min(45, lightCount * 10));

                        scores.put(EvaluationDimension.PERFORMANCE, Math.max(50, 95 - Math.min(40, (int)(totalBlocks / 2000))));
                    }
                }
            }
        } catch (Exception ignored) {}

        return scores;
    }

    public static int executeEvaluate(CommandContext<ServerCommandSource> ctx) {
        ServerCommandSource source = ctx.getSource();
        ServerPlayerEntity player = source.getPlayer();

        Map<EvaluationDimension, Integer> scores = player != null ? calculateDynamicScores(player) : null;
        if (scores == null) {
            source.sendError(Text.translatable("ai.analysis.eval.no_selection"));
            return 0;
        }

        BuildEvaluationRequest request = BuildEvaluationRequest.builder()
            .score(EvaluationDimension.AESTHETICS, scores.get(EvaluationDimension.AESTHETICS))
            .score(EvaluationDimension.FUNCTIONALITY, scores.get(EvaluationDimension.FUNCTIONALITY))
            .score(EvaluationDimension.STRUCTURAL_QUALITY, scores.get(EvaluationDimension.STRUCTURAL_QUALITY))
            .score(EvaluationDimension.CONTEXT_FIT, scores.get(EvaluationDimension.CONTEXT_FIT))
            .score(EvaluationDimension.SURVIVAL_SAFETY, scores.get(EvaluationDimension.SURVIVAL_SAFETY))
            .score(EvaluationDimension.PERFORMANCE, scores.get(EvaluationDimension.PERFORMANCE))
            .hiddenAuditScore(75)
            .humanReviewScore(80)
            .similarityToRecentBuilds(0.25)
            .build();

        return runAndDisplayEvaluation(source, request);
    }

    public static int executeEvaluateWithArgs(CommandContext<ServerCommandSource> ctx, String args) {
        ServerCommandSource source = ctx.getSource();
        String[] split = WHITESPACE_PATTERN.split(args.trim());

        int aesthetics = 75;
        int functionality = 70;
        int structuralQuality = 75;
        int contextFit = 80;
        int survivalSafety = 85;
        int performance = 80;
        int hiddenScore = 75;
        int humanScore = 80;
        double similarity = 0.25;

        try {
            if (split.length > 0) aesthetics = Integer.parseInt(split[0]);
            if (split.length > 1) functionality = Integer.parseInt(split[1]);
            if (split.length > 2) structuralQuality = Integer.parseInt(split[2]);
            if (split.length > 3) contextFit = Integer.parseInt(split[3]);
            if (split.length > 4) survivalSafety = Integer.parseInt(split[4]);
            if (split.length > 5) performance = Integer.parseInt(split[5]);
            if (split.length > 6) hiddenScore = Integer.parseInt(split[6]);
            if (split.length > 7) humanScore = Integer.parseInt(split[7]);
            if (split.length > 8) similarity = Double.parseDouble(split[8]);
        } catch (NumberFormatException ignored) {}

        BuildEvaluationRequest request = BuildEvaluationRequest.builder()
            .score(EvaluationDimension.AESTHETICS, aesthetics)
            .score(EvaluationDimension.FUNCTIONALITY, functionality)
            .score(EvaluationDimension.STRUCTURAL_QUALITY, structuralQuality)
            .score(EvaluationDimension.CONTEXT_FIT, contextFit)
            .score(EvaluationDimension.SURVIVAL_SAFETY, survivalSafety)
            .score(EvaluationDimension.PERFORMANCE, performance)
            .hiddenAuditScore(hiddenScore)
            .humanReviewScore(humanScore)
            .similarityToRecentBuilds(similarity)
            .build();

        return runAndDisplayEvaluation(source, request);
    }

    public static int runAndDisplayEvaluation(ServerCommandSource source, BuildEvaluationRequest request) {
        AntiBiasBuildEvaluator evaluator = new AntiBiasBuildEvaluator();
        BuildEvaluationResult result = evaluator.evaluate(request);

        source.sendFeedback(() -> Text.translatable("ai.analysis.audit.header"), false);
        source.sendFeedback(() -> Text.translatable("ai.analysis.audit.visible", result.getVisibleScore()), false);
        source.sendFeedback(() -> Text.translatable("ai.analysis.audit.adjusted", result.getAntiBiasAdjustedScore()), false);
        source.sendFeedback(() -> Text.translatable("ai.analysis.audit.final", result.getFinalScore()), false);
        source.sendFeedback(() -> Text.translatable("ai.analysis.audit.passed",
                Text.translatable(result.isPassed() ? "ai.analysis.audit.pass" : "ai.analysis.audit.fail")), false);
        source.sendFeedback(() -> Text.translatable("ai.analysis.audit.notes"), false);
        for (String note : result.getNotes()) {
            source.sendFeedback(() -> Text.translatable("ai.analysis.audit.note_entry", note), false);
        }
        source.sendFeedback(() -> Text.translatable("ai.analysis.divider"), false);

        return Command.SINGLE_SUCCESS;
    }

    public static int executeColorVariance(CommandContext<ServerCommandSource> ctx) {
        ServerCommandSource source = ctx.getSource();
        source.sendError(Text.translatable("ai.analysis.color.client_rgb_required"));
        return 0;
    }

    public static int analyzeAndDisplayColorVariance(
            ServerCommandSource source,
            Map<String, Map<String, Integer>> packColors
    ) {
        if (packColors == null || packColors.size() < 2) {
            source.sendError(Text.translatable("ai.analysis.color.need_two_packs"));
            return 0;
        }
        ResourcePackColorVarianceDetector detector = new ResourcePackColorVarianceDetector();
        Map<String, ResourcePackColorVarianceDetector.ColorVariance> variance = detector.detectVariance(packColors);

        source.sendFeedback(() -> Text.translatable("ai.analysis.color.header"), false);
        for (Map.Entry<String, ResourcePackColorVarianceDetector.ColorVariance> entry : variance.entrySet()) {
            ResourcePackColorVarianceDetector.ColorVariance cv = entry.getValue();
            String color = cv.isHighVariance() ? "§c" : "§a";
            source.sendFeedback(() -> Text.translatable("ai.analysis.color.entry",
                    entry.getKey(), color, String.format("%.1f", cv.getAverageDistance()), cv.isHighVariance()), false);
        }
        source.sendFeedback(() -> Text.translatable("ai.analysis.divider"), false);

        return Command.SINGLE_SUCCESS;
    }
}
