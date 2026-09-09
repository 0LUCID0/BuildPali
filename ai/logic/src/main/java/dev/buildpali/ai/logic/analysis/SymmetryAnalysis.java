package dev.buildpali.ai.logic.analysis;

import java.util.*;

/**
 * Selection 영역의 대칭성을 분석합니다.
 * AI가 건축물의 패턴과 구조적 특성을 이해하기 위한 분석 도구.
 *
 * @author BuildPali Team
 * @since 0.3.0
 */
public class SymmetryAnalysis {

    /**
     * 대칭 축 타입
     */
    public enum SymmetryAxis {
        X_AXIS("x-axis", "X-axis Symmetry"),
        Z_AXIS("z-axis", "Z-axis Symmetry"),
        BOTH("both", "Biaxial Symmetry (Radial)"),
        NONE("none", "Asymmetric");

        private final String id;
        private final String displayName;

        SymmetryAxis(String id, String displayName) {
            this.id = id;
            this.displayName = displayName;
        }

        public String getId() { return id; }
        public String getDisplayName() { return displayName; }
    }

    /**
     * 대칭성 분석 결과
     */
    public static class Result {
        private final SymmetryAxis axis;
        private final double symmetryScore;  // 0.0 ~ 1.0
        private final String description;

        public Result(SymmetryAxis axis, double symmetryScore, String description) {
            this.axis = axis;
            this.symmetryScore = symmetryScore;
            this.description = description;
        }

        public SymmetryAxis getAxis() { return axis; }
        public double getSymmetryScore() { return symmetryScore; }
        public String getDescription() { return description; }

        public boolean isHighlySymmetric() {
            return symmetryScore >= 0.85;
        }

        public boolean isModeratelySymmetric() {
            return symmetryScore >= 0.60 && symmetryScore < 0.85;
        }

        /**
         * AI가 이해할 수 있는 형식으로 포맷
         * 예: "symmetric:x-axis(92%)" 또는 "asymmetric"
         */
        public String getFormattedSummary() {
            if (axis == SymmetryAxis.NONE) {
                return "asymmetric";
            }
            int percent = (int)(symmetryScore * 100);
            return "symmetric:" + axis.getId() + "(" + percent + "%)";
        }
    }

    /**
     * 블록 정보 인터페이스
     */
    public interface BlockInfo {
        String getBlockType();
        boolean isAir();
    }

    /**
     * 블록 접근 인터페이스
     */
    public interface BlockAccessor {
        BlockInfo getBlock(int x, int y, int z);
    }

    /**
     * Selection 영역의 대칭성을 분석합니다.
     *
     * @param accessor 블록 접근 인터페이스
     * @param minX Selection 최소 X
     * @param minY Selection 최소 Y
     * @param minZ Selection 최소 Z
     * @param maxX Selection 최대 X
     * @param maxY Selection 최대 Y
     * @param maxZ Selection 최대 Z
     * @return 대칭성 분석 결과
     */
    public static Result analyzeSymmetry(
        BlockAccessor accessor,
        int minX, int minY, int minZ,
        int maxX, int maxY, int maxZ
    ) {
        int sizeX = maxX - minX + 1;
        int sizeZ = maxZ - minZ + 1;
        int sizeY = maxY - minY + 1;

        // 너무 큰 영역은 샘플링
        int sampleRate = (sizeX * sizeY * sizeZ > 10000) ? 2 : 1;

        // X축 대칭성 검사
        double xSymmetry = checkAxisSymmetry(
            accessor, minX, minY, minZ, maxX, maxY, maxZ,
            true, sampleRate
        );

        // Z축 대칭성 검사
        double zSymmetry = checkAxisSymmetry(
            accessor, minX, minY, minZ, maxX, maxY, maxZ,
            false, sampleRate
        );

        // 결과 판정
        if (xSymmetry >= 0.85 && zSymmetry >= 0.85) {
            return new Result(
                SymmetryAxis.BOTH,
                (xSymmetry + zSymmetry) / 2,
                "Highly symmetric in both X and Z axes (radial symmetry)"
            );
        } else if (xSymmetry >= 0.60 && xSymmetry > zSymmetry) {
            return new Result(
                SymmetryAxis.X_AXIS,
                xSymmetry,
                "Symmetric along X-axis"
            );
        } else if (zSymmetry >= 0.60 && zSymmetry > xSymmetry) {
            return new Result(
                SymmetryAxis.Z_AXIS,
                zSymmetry,
                "Symmetric along Z-axis"
            );
        } else if (xSymmetry >= 0.60 || zSymmetry >= 0.60) {
            double max = Math.max(xSymmetry, zSymmetry);
            return new Result(
                xSymmetry > zSymmetry ? SymmetryAxis.X_AXIS : SymmetryAxis.Z_AXIS,
                max,
                "Moderately symmetric"
            );
        } else {
            return new Result(
                SymmetryAxis.NONE,
                Math.max(xSymmetry, zSymmetry),
                "Asymmetric or irregular pattern"
            );
        }
    }

    /**
     * 특정 축에 대한 대칭성을 검사합니다.
     */
    private static double checkAxisSymmetry(
        BlockAccessor accessor,
        int minX, int minY, int minZ,
        int maxX, int maxY, int maxZ,
        boolean checkXAxis,  // true: X축, false: Z축
        int sampleRate
    ) {
        int sizeX = maxX - minX + 1;
        int sizeZ = maxZ - minZ + 1;

        // 중심 계산
        int centerX = (minX + maxX) / 2;
        int centerZ = (minZ + maxZ) / 2;

        int matchCount = 0;
        int totalPairs = 0;

        if (checkXAxis) {
            // X축 대칭 (Z축을 기준으로 좌우 반전)
            int maxDz = Math.min(sizeZ / 2, Math.min(maxZ - centerZ, centerZ - minZ) + 1);
            int outerSteps = ((maxX - minX) / sampleRate + 1) * ((maxY - minY) / sampleRate + 1);
            matchCount += outerSteps; // dz == 0 always matches
            totalPairs += outerSteps;

            for (int x = minX; x <= maxX; x += sampleRate) {
                for (int y = minY; y <= maxY; y += sampleRate) {
                    for (int dz = sampleRate; dz < maxDz; dz += sampleRate) {
                        BlockInfo block1 = accessor.getBlock(x, y, centerZ + dz);
                        BlockInfo block2 = accessor.getBlock(x, y, centerZ - dz);

                        if (blocksMatch(block1, block2)) {
                            matchCount++;
                        }
                        totalPairs++;
                    }
                }
            }
        } else {
            // Z축 대칭 (X축을 기준으로 좌우 반전)
            int maxDx = Math.min(sizeX / 2, Math.min(maxX - centerX, centerX - minX) + 1);
            int outerSteps = ((maxZ - minZ) / sampleRate + 1) * ((maxY - minY) / sampleRate + 1);
            matchCount += outerSteps; // dx == 0 always matches
            totalPairs += outerSteps;

            for (int z = minZ; z <= maxZ; z += sampleRate) {
                for (int y = minY; y <= maxY; y += sampleRate) {
                    for (int dx = sampleRate; dx < maxDx; dx += sampleRate) {
                        BlockInfo block1 = accessor.getBlock(centerX + dx, y, z);
                        BlockInfo block2 = accessor.getBlock(centerX - dx, y, z);

                        if (blocksMatch(block1, block2)) {
                            matchCount++;
                        }
                        totalPairs++;
                    }
                }
            }
        }

        return totalPairs > 0 ? (double) matchCount / totalPairs : 0.0;
    }

    /**
     * 두 블록이 대칭적으로 일치하는지 확인
     */
    private static boolean blocksMatch(BlockInfo block1, BlockInfo block2) {
        if (block1 == block2) return true;
        if (block1 == null || block2 == null) return false;

        boolean air1 = block1.isAir();
        boolean air2 = block2.isAir();
        if (air1 && air2) return true;
        if (air1 != air2) return false;

        String t1 = block1.getBlockType();
        String t2 = block2.getBlockType();
        return t1 == t2 || (t1 != null && t1.equals(t2));
    }
}
