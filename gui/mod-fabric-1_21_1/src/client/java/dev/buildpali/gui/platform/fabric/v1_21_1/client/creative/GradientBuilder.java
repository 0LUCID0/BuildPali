package dev.buildpali.gui.platform.fabric.v1_21_1.client.creative;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.creative.ColorFilterSystem.BlockColorData;
import dev.buildpali.core.logic.edit.Oklab;
import dev.buildpali.core.logic.texture.FaceFeatures;
import dev.buildpali.core.logic.texture.GradientLadder;
import dev.buildpali.core.logic.texture.SideKinds;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.render.BlockColorUpload;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.render.BlockFaceTable;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.render.BlockTextureColors;
import net.minecraft.block.Block;
import net.minecraft.registry.Registries;
import net.minecraft.util.math.Direction;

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
 * - 두 블록 사이를 자연스럽게 이어주는 중간 블록 자동 계산 (텍스처 특징의 사다리)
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

    /** 그라데이션이 놓일 면: 바닥이면 윗면이, 벽·기둥이면 옆면이 보입니다. */
    public enum Surface { FLOOR, WALL }

    /** 바닥용 그라데이션 ({@link #buildGradient(Block, Block, int, ColorFilterSystem.MaterialType, Surface)}). */
    public static GradientResult buildGradient(Block startBlock, Block endBlock, int steps,
                                                ColorFilterSystem.MaterialType filterMaterial) {
        return buildGradient(startBlock, endBlock, steps, filterMaterial, Surface.FLOOR);
    }

    /**
     * 두 블록 사이의 그라데이션 생성. 건축 블록 가운데서 단계마다 가장 작은 차이로 이어지는 사다리를 고릅니다
     * ({@link GradientLadder}): 색뿐 아니라 거칠기와 맞닿는 가장자리가 얼마나 드러나는지도 봅니다.
     * 바닥은 윗면으로, 벽은 네 옆면을 대표하는 면으로 잽니다({@link SideKinds}). 후보는 {@link CandidateFilter}의 플래그로
     * 거르고, 벽에는 앞면이 따로 있거나 옆면이 제각각인 블록을 늘 넣지 않습니다. 시작·끝 블록은 그대로 씁니다.
     *
     * @param startBlock 시작 블록
     * @param endBlock 끝 블록
     * @param steps 단계 수 (중간 블록 개수 + 2)
     * @param filterMaterial 재질 필터 (null이면 모든 재질 허용)
     * @param surface 바닥/벽
     * @return 그라데이션 블록 리스트. weights 는 사다리를 따라 누적한 비용의 비율(0.0 ~ 1.0)
     */
    public static GradientResult buildGradient(Block startBlock, Block endBlock, int steps,
                                                ColorFilterSystem.MaterialType filterMaterial, Surface surface) {
        return buildGradient(startBlock, endBlock, steps, filterMaterial, surface, GradientLadder.Params.DEFAULT);
    }

    /** {@link #buildGradient(Block, Block, int, ColorFilterSystem.MaterialType, Surface)}, 사다리 설정을 직접 줍니다. */
    public static GradientResult buildGradient(Block startBlock, Block endBlock, int steps,
                                                ColorFilterSystem.MaterialType filterMaterial, Surface surface,
                                                GradientLadder.Params params) {
        if (startBlock == null || endBlock == null) {
            return new GradientResult(Collections.emptyList(), Collections.emptyList());
        }

        if (steps < 2) steps = 2;
        if (steps > 20) steps = 20; // 최대 20단계

        // the player's candidate flags; a wall always leaves out blocks with a front apart or mixed sides
        java.util.EnumSet<CandidateFilter.Flag> flags = java.util.EnumSet.copyOf(CandidateFilter.EXCLUDED);
        if (surface == Surface.WALL) flags.add(CandidateFilter.Flag.FRONT);
        List<Block> blocks = new ArrayList<>();
        blocks.add(startBlock);
        blocks.add(endBlock);
        for (Block b : BlockTextureColors.buildingBlocks()) {
            if (b == startBlock || b == endBlock) continue;
            if (filterMaterial != null && ColorFilterSystem.getBlockColor(b).material != filterMaterial) continue;
            if (CandidateFilter.excluded(b, flags)) continue;
            blocks.add(b);
        }
        List<FaceFeatures> faces = new ArrayList<>(blocks.size());
        for (Block b : blocks) faces.add(face(b, surface));
        if (startBlock == endBlock || faces.get(0) == null || faces.get(1) == null) {
            return new GradientResult(List.of(startBlock, endBlock), List.of(0.0, 1.0));
        }

        GradientLadder.Result ladder = GradientLadder.ladder(faces, 0, 1, steps, params);
        double total = 0;
        for (double c : ladder.stepCosts) total += c;
        List<Block> gradientBlocks = new ArrayList<>();
        List<Double> weights = new ArrayList<>();
        double run = 0;
        for (int k = 0; k < ladder.rungs.length; k++) {
            if (k > 0) run += ladder.stepCosts[k - 1];
            gradientBlocks.add(blocks.get(ladder.rungs[k]));
            weights.add(total > 0 ? run / total : (double) k / Math.max(1, ladder.rungs.length - 1));
        }
        return new GradientResult(gradientBlocks, weights);
    }

    /** 그 면에서 보이는 블록의 얼굴: 바닥이면 윗면, 벽이면 네 옆면을 대표하는 면. */
    public static FaceFeatures face(Block b, Surface surface) {
        if (surface != Surface.WALL) return BlockFaceTable.face(b.getDefaultState(), Direction.UP);
        FaceFeatures[] sides = BlockColorUpload.sides(b.getDefaultState());
        return sides[SideKinds.classify(sides).representative];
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
                // 밝기 (Oklab 명도)
                return Oklab.lightness(color.rgb());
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

