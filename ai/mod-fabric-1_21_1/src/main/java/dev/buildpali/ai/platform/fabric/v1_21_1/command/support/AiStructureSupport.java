package dev.buildpali.ai.platform.fabric.v1_21_1.command.support;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.block.BlockState;
import net.minecraft.registry.Registries;


import dev.buildpali.ai.logic.analysis.MaterialClassifier;
import dev.buildpali.ai.logic.analysis.PatternRecognition;
import dev.buildpali.ai.logic.analysis.SymmetryAnalysis;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;

import java.util.Comparator;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * AI 컨텍스트용 구조물/Selection 분석 헬퍼.
 *
 * <p>{@code AiCommands}에서 분리된 항목:
 * <ul>
 *   <li>{@link StructureInfo} (구조물 메타데이터 컨테이너) + {@link #analyzeStructure}</li>
 *   <li>{@link #isNaturalBlock} / {@link #estimateWallThickness} / {@link #determineBuildingType}</li>
 *   <li>{@link #getSelectionInfo} (Core 모듈 reflection) + {@link #analyzeSelectionBlocks}</li>
 *   <li>{@link #analyzeSymmetry} / {@link #analyzePattern} (logic 모듈 분석기 어댑터)</li>
 * </ul>
 */
public final class AiStructureSupport {

    private static final int STRUCTURE_SCAN_RADIUS = 20;
    private static final int STRUCTURE_SCAN_Y_MIN_OFFSET = -10;
    private static final int STRUCTURE_SCAN_Y_MAX_OFFSET = 15;
    private static final int STRUCTURE_SCAN_STEP = 2;
    private static final int ROOF_Y_THRESHOLD = 5;
    private static final int FLOOR_Y_THRESHOLD = -2;
    private static final int MIN_SOLID_BLOCKS_FOR_STRUCTURE = 50;
    private static final int MIN_WALL_BLOCK_TYPES_FOR_VERTICAL_STRUCTURE = 20;
    private static final int MIN_STRUCTURE_HEIGHT = 3;
    private static final double MAX_FLOOR_ONLY_RATIO = 0.8;
    private static final int TOP_MATERIALS_LIMIT = 5;
    private static final int STORY_HEIGHT_THRESHOLD = 4;
    private static final int MIN_WALL_BLOCK_TYPES_FOR_THICKNESS_ESTIMATION = 10;
    private static final int WALL_THICKNESS_PROBE_MAX_DISTANCE = 5;

    private static final int SMALL_STRUCTURE_MAX_VOLUME = 100;
    private static final int MEDIUM_STRUCTURE_MAX_VOLUME = 500;
    private static final int LARGE_STRUCTURE_MAX_VOLUME = 2000;
    private static final int MULTI_STORY_MIN_STORIES = 2;
    private static final int CASTLE_MIN_STORIES = 3;

    private static final long LARGE_SELECTION_SAMPLE_THRESHOLD = 10_000L;
    private static final int LARGE_SELECTION_SAMPLE_RATE = 2;
    private static final int DEFAULT_SELECTION_SAMPLE_RATE = 1;
    private static final double SYMMETRY_INCLUDE_SCORE_THRESHOLD = 0.5;
    private static final double PATTERN_INCLUDE_CONFIDENCE_THRESHOLD = 0.6;

    private static final String BUILDING_TYPE_UNKNOWN = "unknown";
    private static final String SELECTION_NONE = "none";
    private static final String STRING_EMPTY = "";
    private static final String BLOCK_NAME_PREFIX = "block.minecraft.";
    private static final String MATERIAL_SUMMARY_EMPTY = "empty";
    private static final String SYMMETRY_ASYMMETRIC = "asymmetric";

    private static final String BUILDING_SMALL_STRUCTURE = "Small structure (shed/hut)";
    private static final String BUILDING_WOODEN_HOUSE = "Wooden house";
    private static final String BUILDING_STONE_COTTAGE = "Stone cottage";
    private static final String BUILDING_MEDIUM = "Medium building";
    private static final String BUILDING_MULTI_STORY = "Multi-story building";
    private static final String BUILDING_BRICK_MANOR = "Brick manor";
    private static final String BUILDING_STONE_HALL = "Stone hall";
    private static final String BUILDING_LARGE = "Large building";
    private static final String BUILDING_CASTLE = "Castle/fortress";
    private static final String BUILDING_LARGE_STONE = "Large stone structure";
    private static final String BUILDING_MASSIVE = "Massive structure";

    private AiStructureSupport() {}

    // ------------------------------------------------------------------
    // Structure analysis container

    /** 플레이어 주변 구조물 메타데이터 컨테이너. */
    public static final class StructureInfo {
        public boolean hasStructure = false;
        public String buildingType = BUILDING_TYPE_UNKNOWN;
        public int width = 0;
        public int height = 0;
        public int depth = 0;
        public Map<String, Integer> materials = new LinkedHashMap<>();
        public boolean hasRoof = false;
        public String roofMaterial = STRING_EMPTY;
        public boolean hasFloor = false;
        public String floorMaterial = STRING_EMPTY;
        public int wallThickness = 0;
        public int stories = 1;
    }

    // ------------------------------------------------------------------
    // Structure analysis

    public static StructureInfo analyzeStructure(ServerWorld world, BlockPos playerPos) {
        StructureInfo info = new StructureInfo();
        try {
            Map<String, Integer> blockCounts = new HashMap<>();
            List<BlockPos> solidBlocks = new ArrayList<>();

            Map<String, Integer> roofBlocks = new HashMap<>();
            Map<String, Integer> wallBlocks = new HashMap<>();
            Map<String, Integer> floorBlocks = new HashMap<>();

            int minX = Integer.MAX_VALUE, maxX = Integer.MIN_VALUE;
            int minY = Integer.MAX_VALUE, maxY = Integer.MIN_VALUE;
            int minZ = Integer.MAX_VALUE, maxZ = Integer.MIN_VALUE;

            int playerY = playerPos.getY();

            for (int x = -STRUCTURE_SCAN_RADIUS; x <= STRUCTURE_SCAN_RADIUS; x += STRUCTURE_SCAN_STEP) {
                for (int y = STRUCTURE_SCAN_Y_MIN_OFFSET; y <= STRUCTURE_SCAN_Y_MAX_OFFSET; y += STRUCTURE_SCAN_STEP) {
                    for (int z = -STRUCTURE_SCAN_RADIUS; z <= STRUCTURE_SCAN_RADIUS; z += STRUCTURE_SCAN_STEP) {
                        BlockPos checkPos = playerPos.add(x, y, z);
                        if (checkPos.getY() < world.getBottomY() || checkPos.getY() >= world.getTopY()) {
                            continue;
                        }

                        var state = world.getBlockState(checkPos);
                        if (state.isAir()) continue;

                        String blockName = state.getBlock().getName().getString();
                        if (isNaturalBlock(blockName)) continue;

                        blockCounts.put(blockName, blockCounts.getOrDefault(blockName, 0) + 1);
                        solidBlocks.add(checkPos);

                        minX = Math.min(minX, checkPos.getX());
                        maxX = Math.max(maxX, checkPos.getX());
                        minY = Math.min(minY, checkPos.getY());
                        maxY = Math.max(maxY, checkPos.getY());
                        minZ = Math.min(minZ, checkPos.getZ());
                        maxZ = Math.max(maxZ, checkPos.getZ());

                        int relY = checkPos.getY() - playerY;
                        if (relY > ROOF_Y_THRESHOLD) {
                            roofBlocks.put(blockName, roofBlocks.getOrDefault(blockName, 0) + 1);
                        } else if (relY < FLOOR_Y_THRESHOLD) {
                            floorBlocks.put(blockName, floorBlocks.getOrDefault(blockName, 0) + 1);
                        } else {
                            wallBlocks.put(blockName, wallBlocks.getOrDefault(blockName, 0) + 1);
                        }
                    }
                }
            }

            if (solidBlocks.size() > MIN_SOLID_BLOCKS_FOR_STRUCTURE && !blockCounts.isEmpty()) {
                info.width = maxX - minX + 1;
                info.height = maxY - minY + 1;
                info.depth = maxZ - minZ + 1;

                boolean hasVerticalStructure = !roofBlocks.isEmpty() || wallBlocks.size() > MIN_WALL_BLOCK_TYPES_FOR_VERTICAL_STRUCTURE;
                boolean hasReasonableAspectRatio = info.height >= MIN_STRUCTURE_HEIGHT;
                boolean notJustFloor = floorBlocks.size() < (solidBlocks.size() * MAX_FLOOR_ONLY_RATIO);

                if (!hasVerticalStructure || !hasReasonableAspectRatio || !notJustFloor) {
                    return info;
                }

                info.hasStructure = true;

                blockCounts.entrySet().stream()
                        .sorted(Comparator.comparing(Map.Entry<String, Integer>::getValue).reversed())
                        .limit(TOP_MATERIALS_LIMIT)
                        .forEach(entry -> info.materials.put(entry.getKey(), entry.getValue()));

                if (!roofBlocks.isEmpty()) {
                    info.hasRoof = true;
                    info.roofMaterial = roofBlocks.entrySet().stream()
                            .max(Comparator.comparing(Map.Entry<String, Integer>::getValue))
                            .map(Map.Entry::getKey)
                            .orElse(BUILDING_TYPE_UNKNOWN);
                }

                if (!floorBlocks.isEmpty()) {
                    info.hasFloor = true;
                    info.floorMaterial = floorBlocks.entrySet().stream()
                            .max(Comparator.comparing(Map.Entry<String, Integer>::getValue))
                            .map(Map.Entry::getKey)
                            .orElse(BUILDING_TYPE_UNKNOWN);
                }

                if (info.height > STORY_HEIGHT_THRESHOLD) {
                    info.stories = Math.max(1, info.height / STORY_HEIGHT_THRESHOLD);
                }

                if (wallBlocks.size() > MIN_WALL_BLOCK_TYPES_FOR_THICKNESS_ESTIMATION) {
                    info.wallThickness = estimateWallThickness(world, playerPos);
                }

                info.buildingType = determineBuildingType(info);
            }
        } catch (Exception e) {
            // Return empty structure info on error
        }
        return info;
    }

    public static boolean isNaturalBlock(String blockName) {
        String lower = blockName.toLowerCase(java.util.Locale.ROOT);

        if (lower.contains("dirt") || lower.contains("grass") || lower.contains("podzol") || lower.contains("mycelium")) {
            return true;
        }

        if (lower.contains("log") && !lower.contains("stripped")) return true;
        if (lower.contains("leaves") || lower.contains("sapling")) return true;

        if (lower.contains("stone") && !lower.contains("brick") && !lower.contains("polished") &&
                !lower.contains("carved") && !lower.contains("smooth") && !lower.contains("cut") &&
                !lower.contains("chiseled") && !lower.contains("cobble")) {
            return true;
        }

        if (lower.contains("gravel") || lower.contains("sand") && !lower.contains("sandstone")) {
            return true;
        }

        if (lower.contains("ore") || lower.contains("raw_")) return true;

        if (lower.contains("deepslate") && !lower.contains("brick") && !lower.contains("tiles") &&
                !lower.contains("polished") && !lower.contains("carved")) {
            return true;
        }

        if (lower.contains("netherrack") || lower.contains("endstone") || lower.contains("end_stone")) {
            return true;
        }

        if ((lower.contains("clay") && !lower.contains("terracotta")) ||
                (lower.contains("tuff") && !lower.contains("brick") && !lower.contains("polished")) ||
                (lower.contains("andesite") && !lower.contains("polished")) ||
                (lower.contains("diorite") && !lower.contains("polished")) ||
                (lower.contains("granite") && !lower.contains("polished"))) {
            return true;
        }

        if (lower.contains("calcite") || lower.contains("dripstone")) return true;
        if (lower.contains("water") || lower.contains("lava")) return true;

        if ((lower.contains("snow") && !lower.contains("block")) ||
                (lower.contains("ice") && !lower.contains("packed") && !lower.contains("blue"))) {
            return true;
        }

        if (lower.contains("vine") || lower.contains("moss") || lower.contains("mushroom") ||
                lower.contains("fern") || lower.contains("flower") || lower.contains("tall_grass") ||
                lower.contains("seagrass") || lower.contains("kelp")) {
            return true;
        }

        return false;
    }

    public static int estimateWallThickness(ServerWorld world, BlockPos pos) {
        int thickness = 0;
        for (int i = 1; i <= WALL_THICKNESS_PROBE_MAX_DISTANCE; i++) {
            BlockPos checkPos = pos.add(i, 0, 0);
            if (checkPos.getY() >= world.getBottomY() && checkPos.getY() < world.getTopY()) {
                var state = world.getBlockState(checkPos);
                if (!state.isAir() && !isNaturalBlock(state.getBlock().getName().getString())) {
                    thickness++;
                } else {
                    break;
                }
            }
        }
        return thickness;
    }

    public static String determineBuildingType(StructureInfo info) {
        Iterator<String> it = info.materials.keySet().iterator();
        String primaryMaterial = it.hasNext()
                ? it.next().toLowerCase(java.util.Locale.ROOT)
                : STRING_EMPTY;

        int volume = info.width * info.height * info.depth;

        if (volume < SMALL_STRUCTURE_MAX_VOLUME) {
            return BUILDING_SMALL_STRUCTURE;
        } else if (volume < MEDIUM_STRUCTURE_MAX_VOLUME) {
            if (primaryMaterial.contains("wood")) return BUILDING_WOODEN_HOUSE;
            if (primaryMaterial.contains("stone") || primaryMaterial.contains("brick")) return BUILDING_STONE_COTTAGE;
            return BUILDING_MEDIUM;
        } else if (volume < LARGE_STRUCTURE_MAX_VOLUME) {
            if (info.stories >= MULTI_STORY_MIN_STORIES) return BUILDING_MULTI_STORY;
            if (primaryMaterial.contains("brick")) return BUILDING_BRICK_MANOR;
            if (primaryMaterial.contains("stone")) return BUILDING_STONE_HALL;
            return BUILDING_LARGE;
        } else {
            if (primaryMaterial.contains("stone") || primaryMaterial.contains("brick")) {
                if (info.stories >= CASTLE_MIN_STORIES) return BUILDING_CASTLE;
                return BUILDING_LARGE_STONE;
            }
            return BUILDING_MASSIVE;
        }
    }

    // ------------------------------------------------------------------
    // Selection analysis

    /**
     * Selection 정보를 포맷팅된 문자열로 반환.
     * 예: "cuboid 20x15x8 (2400 blocks) filled(65%) stone(45%) oak_log(30%)"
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

                        String basicInfo = String.format("cuboid %dx%dx%d (%d blocks)", sizeX, sizeY, sizeZ, volume);
                        String blockComposition = analyzeSelectionBlocks(
                                player.getServerWorld(),
                                minX, minY, minZ, maxX, maxY, maxZ
                        );

                        return basicInfo + " " + blockComposition;
                    }
                }
            }
        } catch (Exception ignored) {
            // Core 모듈 접근 불가 무시
        }
        return SELECTION_NONE;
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

        int sampleRate = totalBlocks > LARGE_SELECTION_SAMPLE_THRESHOLD
                ? LARGE_SELECTION_SAMPLE_RATE
                : DEFAULT_SELECTION_SAMPLE_RATE;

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
        if (!materialSummary.isEmpty() && !materialSummary.equals(MATERIAL_SUMMARY_EMPTY)) {
            sb.append(" ").append(materialSummary);
        }

        MaterialClassifier.BuildingStyle style = MaterialClassifier.estimateStyle(materialCounts);
        if (style != MaterialClassifier.BuildingStyle.MIXED) {
            sb.append(" style:").append(style.getId());
        }

        SymmetryAnalysis.Result symmetry = analyzeSymmetry(world, minX, minY, minZ, maxX, maxY, maxZ);
        String symmetrySummary = symmetry.getFormattedSummary();
        if (!symmetrySummary.equals(SYMMETRY_ASYMMETRIC) || symmetry.getSymmetryScore() > SYMMETRY_INCLUDE_SCORE_THRESHOLD) {
            sb.append(" ").append(symmetrySummary);
        }

        PatternRecognition.Result pattern = analyzePattern(world, minX, minY, minZ, maxX, maxY, maxZ);
        if (pattern.getType() != PatternRecognition.PatternType.RANDOM
                && pattern.getConfidence() > PATTERN_INCLUDE_CONFIDENCE_THRESHOLD) {
            sb.append(" ").append(pattern.getFormattedSummary());
        }

        return sb.toString();
    }

    // ------------------------------------------------------------------
    // Adapters for logic-module analyzers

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

    public static String getRedstoneAnalysis(ServerPlayerEntity player) {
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

                        int width = maxX - minX + 1;
                        int height = maxY - minY + 1;
                        int length = maxZ - minZ + 1;

                        List<String> blockIds = new ArrayList<>();
                        ServerWorld world = player.getServerWorld();
                        BlockPos.Mutable blockPos = new BlockPos.Mutable();
                        Map<net.minecraft.block.Block, String> idCache = new HashMap<>();

                        for (int x = minX; x <= maxX; x++) {
                            for (int y = minY; y <= maxY; y++) {
                                for (int z = minZ; z <= maxZ; z++) {
                                    blockPos.set(x, y, z);
                                    var state = world.getBlockState(blockPos);
                                    if (!state.isAir()) {
                                        net.minecraft.block.Block b = state.getBlock();
                                        String blockId = idCache.computeIfAbsent(b, k -> Registries.BLOCK.getId(k).toString());
                                        blockIds.add(blockId);
                                    }
                                }
                            }
                        }

                        dev.buildpali.ai.logic.analysis.redstone.RedstoneCircuitProfile profile =
                                dev.buildpali.ai.logic.analysis.redstone.RedstoneCircuitAnalyzer.analyze(blockIds, width, height, length);

                        if (profile.redstoneRelatedBlocks() > 0) {
                            return profile.summary();
                        }
                    }
                }
            }
        } catch (Exception ignored) {
        }
        return null;
    }
}

