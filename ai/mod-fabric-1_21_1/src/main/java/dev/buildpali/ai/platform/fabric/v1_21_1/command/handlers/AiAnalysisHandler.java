package dev.buildpali.ai.platform.fabric.v1_21_1.command.handlers;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.context.CommandContext;
import dev.buildpali.ai.logic.analysis.MaterialClassifier;
import dev.buildpali.ai.logic.analysis.PatternRecognition;
import dev.buildpali.ai.logic.analysis.SymmetryAnalysis;
import dev.buildpali.ai.logic.analysis.TreeAnalyzer;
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

/**
 * 구조/나무 분석 명령 핸들러 (/bp ai analyzeTree)
 *
 * 책임:
 * - 플레이어가 바라보는 블록 분석 (나무/기둥 판별)
 * - 선택 영역 내 블록 구성 분석
 * - 대칭성 분석
 * - 패턴 인식
 * - 재료 분류
 */
public final class AiAnalysisHandler {
    private AiAnalysisHandler() {
    }

    private static AiRuntime getRuntime() {
        return BuildPaliAiFabricMod.getRuntime();
    }

    /**
     * /bp ai analyzeTree - 플레이어가 바라보는 블록과 근처 구조 분석
     */
    public static int executeAnalyzeTree(CommandContext<ServerCommandSource> ctx) {
        ServerCommandSource source = ctx.getSource();
        ServerPlayerEntity player = source.getPlayer();

        if (player == null) {
            source.sendError(Text.literal("[AI] 플레이어만 사용할 수 있습니다."));
            return 0;
        }

        // 플레이어가 바라보는 블록 찾기
        HitResult hitResult = player.raycast(20.0, 0.0f, false);

        if (hitResult.getType() != HitResult.Type.BLOCK) {
            source.sendError(Text.literal("[AI] 블록을 바라봐주세요 (최대 20블록 거리)."));
            return 0;
        }

        BlockHitResult blockHit = (BlockHitResult) hitResult;
        BlockPos pos = blockHit.getBlockPos();
        ServerWorld world = source.getWorld();

        // 나무 분석 실행
        TreeAnalyzer.AnalysisResult result = FabricTreeAnalyzer.analyze(world, pos);

        // 결과 출력
        displayAnalysisResult(source, pos, result);

        // AI 시스템에 컨텍스트 추가 (선택적)
        if (result.getType() != TreeAnalyzer.LogType.UNKNOWN) {
            addResultToAiSession(player, result);
        }

        return Command.SINGLE_SUCCESS;
    }

    /**
     * 분석 결과 표시
     */
    private static void displayAnalysisResult(
            ServerCommandSource source,
            BlockPos pos,
            TreeAnalyzer.AnalysisResult result) {
        source.sendFeedback(() -> Text.literal("§6━━━━━━━━━━━ 원목 분석 결과 ━━━━━━━━━━━"), false);
        source.sendFeedback(() -> Text.literal("§e위치: §7" + pos.getX() + ", " + pos.getY() + ", " + pos.getZ()), false);

        String typeColor;
        String typeText;
        switch (result.getType()) {
            case NATURAL_TREE:
                typeColor = "§a";
                typeText = "자연적인 나무";
                break;
            case STRUCTURAL_PILLAR:
                typeColor = "§c";
                typeText = "건축물 기둥";
                break;
            default:
                typeColor = "§7";
                typeText = "판단 불가";
                break;
        }

        source.sendFeedback(() -> Text.literal("§e분류: " + typeColor + typeText), false);
        source.sendFeedback(() -> Text.literal(String.format("§e신뢰도: §7%.1f%%", result.getConfidence() * 100)), false);
        source.sendFeedback(() -> Text.literal("§e분석: §7" + result.getReason()), false);
        source.sendFeedback(() -> Text.literal("§6━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━"), false);
    }

    /**
     * 분석 결과를 AI 세션에 추가
     */
    private static void addResultToAiSession(
            ServerPlayerEntity player,
            TreeAnalyzer.AnalysisResult result) {
        String typeText = result.getType() == TreeAnalyzer.LogType.NATURAL_TREE
                ? "자연적인 나무"
                : "건축물 기둥";
        AiSession session = getRuntime().getSession(player.getUuidAsString());
        session.addUserMessage(String.format("방금 분석한 원목은 %s입니다 (신뢰도: %.1f%%). %s",
                typeText, result.getConfidence() * 100, result.getReason()));
    }

    /**
     * Selection 정보를 포맷팅된 문자열로 반환
     * 예: "cuboid 20x15x8 (2400 blocks) filled(65%) stone(45%) oak_log(30%)"
     */
    public static String getSelectionInfo(ServerPlayerEntity player) {
        try {
            // Core 모듈의 BuildPaliCoreFabricMod를 통해 Selection 접근
            Class<?> coreModClass = Class.forName("dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod");
            Object selService = coreModClass.getMethod("getPlayerSelection", String.class)
                    .invoke(null, player.getUuidAsString());

            if (selService != null) {
                // SelectionService의 메서드 호출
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

                        // Selection 내부 블록 분석 (큰 선택은 샘플링)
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
     * 샘플링을 사용하여 효율성을 유지합니다.
     * 예: "filled(65%) stone(45%) oak_log(30%)"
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

        // 큰 영역은 샘플링 사용 (성능 개선)
        int sampleRate = totalBlocks > 10000 ? 2 : 1;

        Map<String, Integer> blockCounts = new HashMap<>();
        long filledBlocks = 0;

        for (int x = minX; x <= maxX; x += sampleRate) {
            for (int y = minY; y <= maxY; y += sampleRate) {
                for (int z = minZ; z <= maxZ; z += sampleRate) {
                    var blockPos = new BlockPos(x, y, z);
                    var blockState = world.getBlockState(blockPos);

                    if (!blockState.isAir()) {
                        String blockName = blockState.getBlock().getName().getString()
                                .replace("block.minecraft.", "");
                        blockCounts.put(blockName, blockCounts.getOrDefault(blockName, 0) + 1);
                        filledBlocks++;
                    }
                }
            }
        }

        // 결과 포맷팅
        int fillPercent = totalBlocks > 0 ? (int) ((filledBlocks * 100) / totalBlocks) : 0;
        StringBuilder sb = new StringBuilder();
        sb.append("filled(").append(fillPercent).append("%)");

        // MaterialClassifier로 재료 분류
        Map<String, Integer> fullBlockNames = new HashMap<>();
        for (Map.Entry<String, Integer> entry : blockCounts.entrySet()) {
            String fullName = "block.minecraft." + entry.getKey();
            fullBlockNames.put(fullName, entry.getValue());
        }

        Map<MaterialClassifier.MaterialType, Integer> materialCounts =
                MaterialClassifier.analyzeMaterials(fullBlockNames);

        // 재료 타입별 요약
        String materialSummary = MaterialClassifier.formatMaterialSummary(materialCounts);
        if (!materialSummary.isEmpty() && !materialSummary.equals("empty")) {
            sb.append(" ").append(materialSummary);
        }

        // 건축 스타일 추정
        MaterialClassifier.BuildingStyle style = MaterialClassifier.estimateStyle(materialCounts);
        if (style != MaterialClassifier.BuildingStyle.MIXED) {
            sb.append(" style:").append(style.getId());
        }

        // 대칭성 분석
        SymmetryAnalysis.Result symmetry = analyzeSymmetry(world, minX, minY, minZ, maxX, maxY, maxZ);
        String symmetrySummary = symmetry.getFormattedSummary();
        if (!symmetrySummary.equals("asymmetric") || symmetry.getSymmetryScore() > 0.5) {
            sb.append(" ").append(symmetrySummary);
        }

        // 패턴 인식
        PatternRecognition.Result pattern = analyzePattern(world, minX, minY, minZ, maxX, maxY, maxZ);
        if (pattern.getType() != PatternRecognition.PatternType.RANDOM && pattern.getConfidence() > 0.6) {
            sb.append(" ").append(pattern.getFormattedSummary());
        }

        return sb.toString();
    }

    /**
     * 대칭성 분석을 위한 BlockAccessor 구현
     */
    private static SymmetryAnalysis.Result analyzeSymmetry(
            ServerWorld world,
            int minX, int minY, int minZ,
            int maxX, int maxY, int maxZ
    ) {
        SymmetryAnalysis.BlockAccessor accessor = (x, y, z) -> {
            var blockState = world.getBlockState(new BlockPos(x, y, z));
            return new SymmetryAnalysis.BlockInfo() {
                @Override
                public String getBlockType() {
                    return net.minecraft.registry.Registries.BLOCK.getId(blockState.getBlock()).toString();
                }

                @Override
                public boolean isAir() {
                    return blockState.isAir();
                }
            };
        };

        return SymmetryAnalysis.analyzeSymmetry(accessor, minX, minY, minZ, maxX, maxY, maxZ);
    }

    /**
     * 패턴 인식을 위한 BlockAccessor 구현
     */
    private static PatternRecognition.Result analyzePattern(
            ServerWorld world,
            int minX, int minY, int minZ,
            int maxX, int maxY, int maxZ
    ) {
        PatternRecognition.BlockAccessor accessor = (x, y, z) -> {
            var blockState = world.getBlockState(new BlockPos(x, y, z));
            return new PatternRecognition.BlockInfo() {
                @Override
                public String getBlockType() {
                    return net.minecraft.registry.Registries.BLOCK.getId(blockState.getBlock()).toString();
                }

                @Override
                public boolean isAir() {
                    return blockState.isAir();
                }
            };
        };

        return PatternRecognition.analyzePattern(accessor, minX, minY, minZ, maxX, maxY, maxZ);
    }
}

