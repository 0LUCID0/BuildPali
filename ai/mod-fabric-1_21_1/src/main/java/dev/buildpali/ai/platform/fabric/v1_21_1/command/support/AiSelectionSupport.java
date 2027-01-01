package dev.buildpali.ai.platform.fabric.v1_21_1.command.support;

import dev.buildpali.ai.logic.analysis.BuildingStyleAnalyzer;
import dev.buildpali.core.logic.analysis.MaterialClassifier;
import dev.buildpali.ai.logic.analysis.PatternRecognition;
import dev.buildpali.ai.logic.analysis.SymmetryAnalysis;
import dev.buildpali.core.logic.analysis.redstone.RedstoneCircuitAnalyzer;
import dev.buildpali.core.logic.analysis.redstone.RedstoneCircuitProfile;
import net.minecraft.block.BlockState;
import net.minecraft.registry.Registries;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.block.Block;

/**
 * AI 컨텍스트용 플레이어 Selection 블록 구성, 대칭/패턴 및 레드스톤 회로 분석 헬퍼.
 */
public final class AiSelectionSupport {

    private static final String SELECTION_NONE = "none";
    private static final String BLOCK_NAME_PREFIX = "block.minecraft.";
    private static final String MATERIAL_SUMMARY_EMPTY = "empty";
    private static final String SYMMETRY_ASYMMETRIC = "asymmetric";

    private static final long MAX_SAMPLE_POINTS = 4_096L;
    private static final int DEFAULT_SELECTION_SAMPLE_RATE = 1;
    private static final double SYMMETRY_INCLUDE_SCORE_THRESHOLD = 0.5;
    private static final double PATTERN_INCLUDE_CONFIDENCE_THRESHOLD = 0.6;

    private AiSelectionSupport() {}

    /**
     * Selection 정보를 포맷팅된 문자열로 반환.
     * 예: "cuboid 20x15x8 (2400 blocks) filled(65%) stone(45%) oak_log(30%)"
     */
    public static String getSelectionInfo(ServerPlayerEntity player) {
        int[] b = AiSpatialAnchorHelper.getSelectionBounds(player);
        if (b == null) return SELECTION_NONE;
        long sizeX = (long) (b[3] - b[0]) + 1;
        long sizeY = (long) (b[4] - b[1]) + 1;
        long sizeZ = (long) (b[5] - b[2]) + 1;
        return String.format("cuboid %dx%dx%d (%d blocks)", sizeX, sizeY, sizeZ, sizeX * sizeY * sizeZ)
            + " " + analyzeSelectionBlocks(player.getServerWorld(), b[0], b[1], b[2], b[3], b[4], b[5]);
    }

    /**
     * Selection 내부 블록 구성 분석 (큰 영역은 샘플링).
     * 예: "filled(65%) stone(45%) oak_log(30%) style:medieval"
     */
    public static String analyzeSelectionBlocks(ServerWorld world,
                                                int minX, int minY, int minZ,
                                                int maxX, int maxY, int maxZ) {
        long sizeX = (long) (maxX - minX) + 1;
        long sizeY = (long) (maxY - minY) + 1;
        long sizeZ = (long) (maxZ - minZ) + 1;
        long totalBlocks = sizeX * sizeY * sizeZ;

        int sampleRate = totalBlocks > MAX_SAMPLE_POINTS
                ? Math.max(2, (int) Math.ceil(Math.cbrt((double) totalBlocks / MAX_SAMPLE_POINTS)))
                : DEFAULT_SELECTION_SAMPLE_RATE;

        Map<Block, Integer> blockCounts = new HashMap<>();
        long filledBlocks = 0;
        long sampledBlocks = 0;
        BlockPos.Mutable blockPos = new BlockPos.Mutable();

        for (int x = minX; x <= maxX; x += sampleRate) {
            for (int z = minZ; z <= maxZ; z += sampleRate) {
                if (!world.isChunkLoaded(x >> 4, z >> 4)) continue;
                for (int y = minY; y <= maxY; y += sampleRate) {
                    sampledBlocks++;
                    blockPos.set(x, y, z);
                    var blockState = world.getBlockState(blockPos);

                    if (!blockState.isAir()) {
                        Block block = blockState.getBlock();
                        blockCounts.put(block, blockCounts.getOrDefault(block, 0) + 1);
                        filledBlocks++;
                    }
                }
            }
        }

        if (filledBlocks == 0) {
            return "empty";
        }

        double fillRatio = (double) filledBlocks / sampledBlocks;
        StringBuilder sb = new StringBuilder();
        sb.append(String.format("filled(%.0f%%)", fillRatio * 100));

        Map<String, Integer> fullBlockNames = new HashMap<>(blockCounts.size());
        for (Map.Entry<Block, Integer> entry : blockCounts.entrySet()) {
            String blockName = entry.getKey().getTranslationKey().replace(BLOCK_NAME_PREFIX, "");
            fullBlockNames.put(blockName, entry.getValue());
        }

        Map<MaterialClassifier.MaterialType, Integer> materialCounts =
                MaterialClassifier.analyzeMaterials(fullBlockNames);

        String materialSummary = BuildingStyleAnalyzer.formatMaterialSummary(materialCounts);
        if (!materialSummary.isEmpty() && !materialSummary.equals(MATERIAL_SUMMARY_EMPTY)) {
            sb.append(" ").append(materialSummary);
        }

        BuildingStyleAnalyzer.BuildingStyle style = BuildingStyleAnalyzer.estimateStyle(materialCounts);
        if (style != BuildingStyleAnalyzer.BuildingStyle.MIXED) {
            sb.append(" style:").append(style.getId());
        }

        SymmetryAnalysis.Result symmetry = analyzeSymmetry(world, minX, minY, minZ, maxX, maxY, maxZ);
        String symmetrySummary = symmetry.getFormattedSummary();
        if (!symmetrySummary.equals(SYMMETRY_ASYMMETRIC) || symmetry.getSymmetryScore() > SYMMETRY_INCLUDE_SCORE_THRESHOLD) {
            sb.append(" ").append(symmetrySummary);
        }

        PatternRecognition.Result pattern = analyzePattern(world, minX, minY, minZ, maxX, maxY, maxZ);
        if (pattern.getType() != PatternRecognition.PatternType.RANDOM && pattern.getConfidence() > PATTERN_INCLUDE_CONFIDENCE_THRESHOLD) {
            sb.append(" ").append(pattern.getFormattedSummary());
        }

        return sb.toString();
    }

    public static SymmetryAnalysis.Result analyzeSymmetry(ServerWorld world,
                                                          int minX, int minY, int minZ,
                                                          int maxX, int maxY, int maxZ) {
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

    public static PatternRecognition.Result analyzePattern(ServerWorld world,
                                                           int minX, int minY, int minZ,
                                                           int maxX, int maxY, int maxZ) {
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

    /** The redstone circuit inside the selection in one line, or null when there is none. */
    public static String getRedstoneAnalysis(ServerPlayerEntity player) {
        int[] b = AiSpatialAnchorHelper.getSelectionBounds(player);
        if (b == null) return null;

        List<String> blockIds = new ArrayList<>();
        ServerWorld world = player.getServerWorld();
        BlockPos.Mutable blockPos = new BlockPos.Mutable();
        Map<Block, String> idCache = new HashMap<>();
        for (int x = b[0]; x <= b[3]; x++) {
            for (int y = b[1]; y <= b[4]; y++) {
                for (int z = b[2]; z <= b[5]; z++) {
                    blockPos.set(x, y, z);
                    var state = world.getBlockState(blockPos);
                    if (!state.isAir()) {
                        blockIds.add(idCache.computeIfAbsent(state.getBlock(), k -> Registries.BLOCK.getId(k).toString()));
                    }
                }
            }
        }
        RedstoneCircuitProfile profile = RedstoneCircuitAnalyzer.analyze(
            blockIds, b[3] - b[0] + 1, b[4] - b[1] + 1, b[5] - b[2] + 1);
        return profile.redstoneRelatedBlocks() > 0 ? profile.summary() : null;
    }
}
