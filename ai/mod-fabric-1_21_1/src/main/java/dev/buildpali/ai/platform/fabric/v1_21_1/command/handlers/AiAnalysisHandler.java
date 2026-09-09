package dev.buildpali.ai.platform.fabric.v1_21_1.command.handlers;
import java.util.EnumMap;
import net.minecraft.block.BlockState;
import net.minecraft.registry.Registries;


import com.mojang.brigadier.Command;
import com.mojang.brigadier.context.CommandContext;
import dev.buildpali.ai.logic.analysis.MaterialClassifier;
import dev.buildpali.ai.logic.analysis.PatternRecognition;
import dev.buildpali.ai.logic.analysis.SymmetryAnalysis;
import dev.buildpali.ai.logic.analysis.TreeAnalyzer;
import dev.buildpali.ai.logic.analysis.evaluation.AntiBiasBuildEvaluator;
import dev.buildpali.ai.logic.analysis.evaluation.BuildEvaluationRequest;
import dev.buildpali.ai.logic.analysis.evaluation.BuildEvaluationResult;
import dev.buildpali.ai.logic.analysis.evaluation.EvaluationDimension;
import dev.buildpali.ai.logic.analysis.evaluation.ResourcePackColorVarianceDetector;
import dev.buildpali.ai.platform.fabric.v1_21_1.BuildPaliAiFabricMod;
import dev.buildpali.ai.platform.fabric.v1_21_1.ai.AiRuntime;
import dev.buildpali.ai.platform.fabric.v1_21_1.ai.AiSession;
import dev.buildpali.ai.platform.fabric.v1_21_1.analysis.FabricTreeAnalyzer;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;

import java.util.HashMap;
import java.util.Map;

/** 구조/나무 분석 명령 핸들러 (i18n). */
public final class AiAnalysisHandler {
    private static final java.util.regex.Pattern WHITESPACE_PATTERN = java.util.regex.Pattern.compile("\\s+");

    private AiAnalysisHandler() {}

    private static AiRuntime getRuntime() {
        return BuildPaliAiFabricMod.getRuntime();
    }

    public static int executeAnalyzeTree(CommandContext<ServerCommandSource> ctx) {
        ServerCommandSource source = ctx.getSource();
        ServerPlayerEntity player = source.getPlayer();

        if (player == null) {
            source.sendError(Text.translatable("ai.analysis.player_only"));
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

    public static String getSelectionInfo(ServerPlayerEntity player) {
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
                        int minX = (int) min.getClass().getMethod("getX").invoke(min);
                        int minY = (int) min.getClass().getMethod("getY").invoke(min);
                        int minZ = (int) min.getClass().getMethod("getZ").invoke(min);
                        int maxX = (int) max.getClass().getMethod("getX").invoke(max);
                        int maxY = (int) max.getClass().getMethod("getY").invoke(max);
                        int maxZ = (int) max.getClass().getMethod("getZ").invoke(max);

                        long sizeX = (long) (maxX - minX) + 1;
                        long sizeY = (long) (maxY - minY) + 1;
                        long sizeZ = (long) (maxZ - minZ) + 1;
                        long volume = sizeX * sizeY * sizeZ;

                        String basicInfo = String.format("cuboid %dx%dx%d (%d blocks)",
                                sizeX, sizeY, sizeZ, volume);

                        String blockComposition = analyzeSelectionBlocks(
                                player.getServerWorld(),
                                minX, minY, minZ,
                                maxX, maxY, maxZ
                        );

                        return basicInfo + " " + blockComposition;
                    }
                }
            }
        } catch (Exception e) {
            // 접근 불가 무시
        }

        return "none";
    }

    private static String analyzeSelectionBlocks(
            ServerWorld world,
            int minX, int minY, int minZ,
            int maxX, int maxY, int maxZ
    ) {
        long sizeX = (long) (maxX - minX) + 1;
        long sizeY = (long) (maxY - minY) + 1;
        long sizeZ = (long) (maxZ - minZ) + 1;
        long totalBlocks = sizeX * sizeY * sizeZ;

        int sampleRate = totalBlocks > 10000 ? 2 : 1;

        Map<net.minecraft.block.Block, Integer> rawCounts = new HashMap<>();
        long filledBlocks = 0;
        BlockPos.Mutable blockPos = new BlockPos.Mutable();

        for (int x = minX; x <= maxX; x += sampleRate) {
            for (int y = minY; y <= maxY; y += sampleRate) {
                for (int z = minZ; z <= maxZ; z += sampleRate) {
                    blockPos.set(x, y, z);
                    var blockState = world.getBlockState(blockPos);

                    if (!blockState.isAir()) {
                        net.minecraft.block.Block b = blockState.getBlock();
                        rawCounts.put(b, rawCounts.getOrDefault(b, 0) + 1);
                        filledBlocks++;
                    }
                }
            }
        }

        int fillPercent = totalBlocks > 0 ? (int) ((filledBlocks * 100) / totalBlocks) : 0;
        StringBuilder sb = new StringBuilder();
        sb.append("filled(").append(fillPercent).append("%)");

        Map<String, Integer> fullBlockNames = new HashMap<>(rawCounts.size());
        for (Map.Entry<net.minecraft.block.Block, Integer> entry : rawCounts.entrySet()) {
            fullBlockNames.put(entry.getKey().getTranslationKey(), entry.getValue());
        }

        Map<MaterialClassifier.MaterialType, Integer> materialCounts =
                MaterialClassifier.analyzeMaterials(fullBlockNames);

        String materialSummary = MaterialClassifier.formatMaterialSummary(materialCounts);
        if (!materialSummary.isEmpty() && !materialSummary.equals("empty")) {
            sb.append(" ").append(materialSummary);
        }

        MaterialClassifier.BuildingStyle style = MaterialClassifier.estimateStyle(materialCounts);
        if (style != MaterialClassifier.BuildingStyle.MIXED) {
            sb.append(" style:").append(style.getId());
        }

        SymmetryAnalysis.Result symmetry = analyzeSymmetry(world, minX, minY, minZ, maxX, maxY, maxZ);
        String symmetrySummary = symmetry.getFormattedSummary();
        if (!symmetrySummary.equals("asymmetric") || symmetry.getSymmetryScore() > 0.5) {
            sb.append(" ").append(symmetrySummary);
        }

        PatternRecognition.Result pattern = analyzePattern(world, minX, minY, minZ, maxX, maxY, maxZ);
        if (pattern.getType() != PatternRecognition.PatternType.RANDOM && pattern.getConfidence() > 0.6) {
            sb.append(" ").append(pattern.getFormattedSummary());
        }

        return sb.toString();
    }

    private static SymmetryAnalysis.Result analyzeSymmetry(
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

    private static PatternRecognition.Result analyzePattern(
            ServerWorld world,
            int minX, int minY, int minZ,
            int maxX, int maxY, int maxZ
    ) {
        BlockPos.Mutable mut = new BlockPos.Mutable();
        class ReusableBlockInfo implements PatternRecognition.BlockInfo {
            BlockState state;
            @Override public String getBlockType() {
                return Registries.BLOCK.getId(state.getBlock()).toString();
            }
            @Override public boolean isAir() {
                return state.isAir();
            }
        }
        ReusableBlockInfo info = new ReusableBlockInfo();
        PatternRecognition.BlockAccessor accessor = (x, y, z) -> {
            mut.set(x, y, z);
            info.state = world.getBlockState(mut);
            return info;
        };

        return PatternRecognition.analyzePattern(accessor, minX, minY, minZ, maxX, maxY, maxZ);
    }

    public static Map<EvaluationDimension, Integer> calculateDynamicScores(ServerPlayerEntity player) {
        Map<EvaluationDimension, Integer> scores = new EnumMap<>(EvaluationDimension.class);
        scores.put(EvaluationDimension.AESTHETICS, 75);
        scores.put(EvaluationDimension.FUNCTIONALITY, 70);
        scores.put(EvaluationDimension.STRUCTURAL_QUALITY, 75);
        scores.put(EvaluationDimension.CONTEXT_FIT, 80);
        scores.put(EvaluationDimension.SURVIVAL_SAFETY, 85);
        scores.put(EvaluationDimension.PERFORMANCE, 80);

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

                        int uniqueBlocks = blockCounts.size();
                        int aesthetics = 60 + Math.min(25, uniqueBlocks * 3);
                        SymmetryAnalysis.Result symmetry = analyzeSymmetry(player.getServerWorld(), minX, minY, minZ, maxX, maxY, maxZ);
                        if (symmetry.getSymmetryScore() > 0.5) {
                            aesthetics += 10;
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

        Map<EvaluationDimension, Integer> scores;
        if (player != null) {
            scores = calculateDynamicScores(player);
        } else {
            scores = new EnumMap<>(EvaluationDimension.class);
            scores.put(EvaluationDimension.AESTHETICS, 75);
            scores.put(EvaluationDimension.FUNCTIONALITY, 70);
            scores.put(EvaluationDimension.STRUCTURAL_QUALITY, 75);
            scores.put(EvaluationDimension.CONTEXT_FIT, 80);
            scores.put(EvaluationDimension.SURVIVAL_SAFETY, 85);
            scores.put(EvaluationDimension.PERFORMANCE, 80);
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

    private static int runAndDisplayEvaluation(ServerCommandSource source, BuildEvaluationRequest request) {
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
        ResourcePackColorVarianceDetector detector = new ResourcePackColorVarianceDetector();

        Map<String, Map<String, Integer>> packColors = new HashMap<>();

        Map<String, Integer> vanilla = new HashMap<>();
        vanilla.put("minecraft:oak_planks", 0xAF8F55);
        vanilla.put("minecraft:stone", 0x7F7F7F);
        vanilla.put("minecraft:grass_block", 0x55AF55);
        packColors.put("vanilla", vanilla);

        Map<String, Integer> dark = new HashMap<>();
        dark.put("minecraft:oak_planks", 0x6C4C24);
        dark.put("minecraft:stone", 0x828282);
        dark.put("minecraft:grass_block", 0x337733);
        packColors.put("dark", dark);

        Map<String, Integer> cartoon = new HashMap<>();
        cartoon.put("minecraft:oak_planks", 0xFFCC66);
        cartoon.put("minecraft:stone", 0x7E7E7E);
        cartoon.put("minecraft:grass_block", 0x44D944);
        packColors.put("cartoon", cartoon);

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

