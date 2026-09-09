package dev.buildpali.ai.platform.fabric.v1_21_1.command.handlers;
import java.util.EnumMap;
import net.minecraft.block.BlockState;
import net.minecraft.registry.Registries;


import dev.buildpali.ai.logic.analysis.MaterialClassifier;
import dev.buildpali.ai.logic.analysis.PatternRecognition;
import dev.buildpali.ai.logic.analysis.SymmetryAnalysis;
import dev.buildpali.ai.logic.analysis.evaluation.EvaluationDimension;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;

import java.util.HashMap;
import java.util.Map;

/**
 * 플레이어 선택 영역 내 블록 데이터를 분석하고 dynamic score를 채점하는 헬퍼 클래스.
 */
public final class AntiBiasBuildScorer {
    private AntiBiasBuildScorer() {
    }

    /**
     * Selection 정보를 포맷팅된 문자열로 반환
     */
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
            // Core 모듈 접근 불가 무시
        }

        return "none";
    }

    /**
     * Selection 내부의 블록 구성을 분석합니다.
     */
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
}
