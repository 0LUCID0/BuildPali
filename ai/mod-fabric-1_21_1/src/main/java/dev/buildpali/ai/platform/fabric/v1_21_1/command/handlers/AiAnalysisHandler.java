package dev.buildpali.ai.platform.fabric.v1_21_1.command.handlers;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.context.CommandContext;
import dev.buildpali.ai.logic.analysis.MaterialClassifier;
import dev.buildpali.ai.logic.analysis.PatternRecognition;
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

import java.util.HashMap;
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

