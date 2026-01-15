package dev.buildpali.core.logic.shape.maze;

import dev.buildpali.api.maze.MazeConfig;

/**
 * Immutable implementation of MazeConfig.
 *
 * Supports various maze generation parameters:
 * - Cell dimensions (room size)
 * - Wall thickness (inner/outer)
 * - Corridor width
 * - Algorithm selection
 * - Wall height
 */
public class MazeConfigImpl implements MazeConfig {

    private final int cellWidth;
    private final int cellHeight;
    private final int outerWallThickness;
    private final int innerWallThickness;
    private final int corridorWidth;
    private final int wallHeight;
    private final String algorithmId;
    private final long seed;
    private final boolean autoFitToRegion;

    private MazeConfigImpl(Builder builder) {
        this.cellWidth = builder.cellWidth;
        this.cellHeight = builder.cellHeight;
        this.outerWallThickness = builder.outerWallThickness;
        this.innerWallThickness = builder.innerWallThickness;
        this.corridorWidth = builder.corridorWidth;
        this.wallHeight = builder.wallHeight;
        this.algorithmId = builder.algorithmId;
        this.seed = builder.seed;
        this.autoFitToRegion = builder.autoFitToRegion;
    }

    @Override
    public int getCellWidth() {
        return cellWidth;
    }

    @Override
    public int getCellHeight() {
        return cellHeight;
    }

    @Override
    public int getOuterWallThickness() {
        return outerWallThickness;
    }

    @Override
    public int getInnerWallThickness() {
        return innerWallThickness;
    }

    public int getCorridorWidth() {
        return corridorWidth;
    }

    public int getWallHeight() {
        return wallHeight;
    }

    @Override
    public String getAlgorithmId() {
        return algorithmId;
    }

    @Override
    public long getSeed() {
        return seed;
    }

    @Override
    public boolean isAutoFitToRegion() {
        return autoFitToRegion;
    }

    /**
     * Creates a new builder with default values.
     */
    public static Builder builder() {
        return new Builder();
    }

    /**
     * Builder for MazeConfigImpl.
     */
    public static class Builder {
        private int cellWidth = 3;           // Room width (X)
        private int cellHeight = 3;          // Room depth (Z)
        private int outerWallThickness = 1;  // Outer wall thickness
        private int innerWallThickness = 1;  // Inner wall thickness
        private int corridorWidth = 2;       // Corridor/passage width
        private int wallHeight = 3;          // Wall height (Y)
        private String algorithmId = "backtracker";
        private long seed = 0;
        private boolean autoFitToRegion = true;

        public Builder cellWidth(int width) {
            this.cellWidth = Math.max(1, width);
            return this;
        }

        public Builder cellHeight(int height) {
            this.cellHeight = Math.max(1, height);
            return this;
        }

        public Builder outerWallThickness(int thickness) {
            this.outerWallThickness = Math.max(1, thickness);
            return this;
        }

        public Builder innerWallThickness(int thickness) {
            this.innerWallThickness = Math.max(1, thickness);
            return this;
        }

        public Builder corridorWidth(int width) {
            this.corridorWidth = Math.max(1, width);
            return this;
        }

        public Builder wallHeight(int height) {
            this.wallHeight = Math.max(1, height);
            return this;
        }

        public Builder algorithm(String algorithm) {
            this.algorithmId = algorithm != null ? algorithm : "backtracker";
            return this;
        }

        public Builder seed(long seed) {
            this.seed = seed;
            return this;
        }

        public Builder autoFitToRegion(boolean autoFit) {
            this.autoFitToRegion = autoFit;
            return this;
        }

        public MazeConfigImpl build() {
            return new MazeConfigImpl(this);
        }
    }

    @Override
    public String toString() {
        return String.format("MazeConfig{algo=%s, room=%dx%d, wall=%d/%d, corridor=%d, height=%d}",
            algorithmId, cellWidth, cellHeight, innerWallThickness, outerWallThickness,
            corridorWidth, wallHeight);
    }
}

