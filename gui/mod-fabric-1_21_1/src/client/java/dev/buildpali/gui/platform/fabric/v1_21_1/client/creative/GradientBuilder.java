package dev.buildpali.gui.platform.fabric.v1_21_1.client.creative;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.creative.ColorFilterSystem.BlockColorData;
import net.minecraft.block.Block;
import net.minecraft.registry.Registries;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 블록 그라데이션 자동 생성
 *
 * 기능 4: Gradient Builder
 * - 시작 블록과 끝 블록 지정
 * - 두 색상 사이를 자연스럽게 이어주는 중간 블록 자동 계산
 */
public class GradientBuilder {

    /**
     * 그라데이션 생성 결과
     */
    public static class GradientResult {
        public final List<Block> blocks;
        public final List<Double> weights; // 각 블록의 가중치 (0.0 ~ 1.0)

        public GradientResult(List<Block> blocks, List<Double> weights) {
            this.blocks = blocks;
            this.weights = weights;
        }
    }

    /**
     * 두 블록 사이의 그라데이션 생성
     *
     * @param startBlock 시작 블록
     * @param endBlock 끝 블록
     * @param steps 단계 수 (중간 블록 개수 + 2)
     * @param filterMaterial 재질 필터 (null이면 모든 재질 허용)
     * @return 그라데이션 블록 리스트
     */
    public static GradientResult buildGradient(Block startBlock, Block endBlock, int steps,
                                                ColorFilterSystem.MaterialType filterMaterial) {
        if (startBlock == null || endBlock == null) {
            return new GradientResult(Collections.emptyList(), Collections.emptyList());
        }

        if (steps < 2) steps = 2;
        if (steps > 20) steps = 20; // 최대 20단계

        BlockColorData startColor = ColorFilterSystem.getBlockColor(startBlock);
        BlockColorData endColor = ColorFilterSystem.getBlockColor(endBlock);

        List<Block> gradientBlocks = new ArrayList<>();
        List<Double> weights = new ArrayList<>();

        gradientBlocks.add(startBlock);
        weights.add(0.0);

        // 중간 단계 계산
        for (int i = 1; i < steps - 1; i++) {
            double t = (double) i / (steps - 1);

            // 보간된 색상 계산
            int r = (int) (startColor.red * (1 - t) + endColor.red * t);
            int g = (int) (startColor.green * (1 - t) + endColor.green * t);
            int b = (int) (startColor.blue * (1 - t) + endColor.blue * t);

            // 가장 유사한 블록 찾기
            Block closestBlock = findClosestBlock(r, g, b, filterMaterial);
            if (closestBlock != null && !gradientBlocks.contains(closestBlock)) {
                gradientBlocks.add(closestBlock);
                weights.add(t);
            }
        }

        gradientBlocks.add(endBlock);
        weights.add(1.0);

        return new GradientResult(gradientBlocks, weights);
    }

    /**
     * 특정 색상에 가장 가까운 블록 찾기
     */
    private static Block findClosestBlock(int r, int g, int b, ColorFilterSystem.MaterialType filterMaterial) {
        BlockColorData targetColor = new BlockColorData(r, g, b, filterMaterial);

        return dev.buildpali.gui.platform.fabric.v1_21_1.client.render.BlockTextureColors.buildingBlocks().stream()
            .filter(block -> {
                String id = Registries.BLOCK.getId(block).getPath();
                if (id.equals("air") || id.equals("cave_air") || id.equals("void_air")) return false;

                if (filterMaterial != null) {
                    BlockColorData data = ColorFilterSystem.getBlockColor(block);
                    if (data.material != filterMaterial) return false;
                }

                return true;
            })
            .max(Comparator.comparingDouble(block -> {
                BlockColorData blockColor = ColorFilterSystem.getBlockColor(block);
                return targetColor.getSimilarity(blockColor);
            }))
            .orElse(null);
    }

    /**
     * 다중 색상 그라데이션 (3개 이상의 블록)
     */
    public static GradientResult buildMultiGradient(List<Block> keyBlocks, int totalSteps,
                                                     ColorFilterSystem.MaterialType filterMaterial) {
        if (keyBlocks == null || keyBlocks.size() < 2) {
            return new GradientResult(Collections.emptyList(), Collections.emptyList());
        }

        List<Block> result = new ArrayList<>();
        List<Double> weights = new ArrayList<>();

        int segmentCount = keyBlocks.size() - 1;
        int stepsPerSegment = totalSteps / segmentCount;

        for (int i = 0; i < segmentCount; i++) {
            Block start = keyBlocks.get(i);
            Block end = keyBlocks.get(i + 1);

            GradientResult segment = buildGradient(start, end, stepsPerSegment, filterMaterial);

            // 마지막 세그먼트가 아니면 끝 블록 제외 (중복 방지)
            int limit = (i == segmentCount - 1) ? segment.blocks.size() : segment.blocks.size() - 1;

            for (int j = 0; j < limit; j++) {
                result.add(segment.blocks.get(j));

                // 전체 가중치 재계산
                double globalWeight = (i + segment.weights.get(j)) / segmentCount;
                weights.add(globalWeight);
            }
        }

        return new GradientResult(result, weights);
    }

    /**
     * 원형 그라데이션 (색상환 기반)
     */
    public static GradientResult buildCircularGradient(int steps, ColorFilterSystem.MaterialType filterMaterial) {
        // 무지개 색상 순서
        int[][] rainbowColors = {
            {255, 0, 0},     // Red
            {255, 127, 0},   // Orange
            {255, 255, 0},   // Yellow
            {0, 255, 0},     // Green
            {0, 0, 255},     // Blue
            {75, 0, 130},    // Indigo
            {148, 0, 211}    // Violet
        };

        List<Block> result = new ArrayList<>();
        List<Double> weights = new ArrayList<>();

        for (int i = 0; i < steps; i++) {
            double t = (double) i / steps;
            int colorIndex = (int) (t * rainbowColors.length);
            if (colorIndex >= rainbowColors.length) colorIndex = rainbowColors.length - 1;

            int[] color = rainbowColors[colorIndex];
            Block block = findClosestBlock(color[0], color[1], color[2], filterMaterial);

            if (block != null && !result.contains(block)) {
                result.add(block);
                weights.add(t);
            }
        }

        return new GradientResult(result, weights);
    }

    /**
     * 밝기 기반 그라데이션 (어두움 -> 밝음)
     */
    public static GradientResult buildBrightnessGradient(ColorFilterSystem.MaterialType material, int steps) {
        List<Block> allBlocks = dev.buildpali.gui.platform.fabric.v1_21_1.client.render.BlockTextureColors.buildingBlocks().stream()
            .filter(block -> {
                String id = Registries.BLOCK.getId(block).getPath();
                if (id.equals("air") || id.equals("cave_air") || id.equals("void_air")) return false;

                if (material != null) {
                    BlockColorData data = ColorFilterSystem.getBlockColor(block);
                    if (data.material != material) return false;
                }

                return true;
            })
            .sorted(Comparator.comparingDouble(block -> {
                BlockColorData color = ColorFilterSystem.getBlockColor(block);
                // 밝기 계산 (RGB 평균)
                return (color.red + color.green + color.blue) / 3.0;
            }))
            .collect(Collectors.toList());

        List<Block> result = new ArrayList<>();
        List<Double> weights = new ArrayList<>();

        int stride = Math.max(1, allBlocks.size() / steps);
        for (int i = 0; i < allBlocks.size() && result.size() < steps; i += stride) {
            result.add(allBlocks.get(i));
            weights.add((double) i / allBlocks.size());
        }

        return new GradientResult(result, weights);
    }
}

