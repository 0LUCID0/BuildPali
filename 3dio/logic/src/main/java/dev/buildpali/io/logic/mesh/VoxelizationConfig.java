package dev.buildpali.io.logic.mesh;

import java.util.Objects;

/**
 * 3D 메쉬를 마인크래프트 양식으로 복셀화 및 재해석하기 위한 설정.
 */
public final class VoxelizationConfig {

    private final int targetWidth;
    private final int targetHeight;
    private final int targetLength;
    private final boolean smoothSlopesWithStairs;
    private final boolean solidInterior;
    private final String primaryBlock;
    private final String stairBlock;
    private final String slabBlock;
    private final String highlightBlock;
    private final String shadowBlock;

    public static class Builder {
        private int targetWidth = 20;
        private int targetHeight = 20;
        private int targetLength = 20;
        private boolean smoothSlopesWithStairs = true;
        private boolean solidInterior = false;
        private String primaryBlock = "minecraft:stone_bricks";
        private String stairBlock = "minecraft:stone_brick_stairs";
        private String slabBlock = "minecraft:stone_brick_slab";
        private String highlightBlock = "minecraft:smooth_stone";
        private String shadowBlock = "minecraft:deepslate_bricks";

        public Builder targetDimensions(int width, int height, int length) {
            this.targetWidth = Math.max(2, width);
            this.targetHeight = Math.max(2, height);
            this.targetLength = Math.max(2, length);
            return this;
        }

        public Builder smoothSlopes(boolean smooth) {
            this.smoothSlopesWithStairs = smooth;
            return this;
        }

        public Builder solidInterior(boolean solid) {
            this.solidInterior = solid;
            return this;
        }

        public Builder palette(String primary, String stairs, String slabs, String highlight, String shadow) {
            this.primaryBlock = Objects.requireNonNull(primary, "primaryBlock");
            this.stairBlock = stairs;
            this.slabBlock = slabs;
            this.highlightBlock = highlight;
            this.shadowBlock = shadow;
            return this;
        }

        public VoxelizationConfig build() {
            return new VoxelizationConfig(this);
        }
    }

    private VoxelizationConfig(Builder b) {
        this.targetWidth = b.targetWidth;
        this.targetHeight = b.targetHeight;
        this.targetLength = b.targetLength;
        this.smoothSlopesWithStairs = b.smoothSlopesWithStairs;
        this.solidInterior = b.solidInterior;
        this.primaryBlock = b.primaryBlock;
        this.stairBlock = b.stairBlock != null ? b.stairBlock : b.primaryBlock;
        this.slabBlock = b.slabBlock != null ? b.slabBlock : b.primaryBlock;
        this.highlightBlock = b.highlightBlock != null ? b.highlightBlock : b.primaryBlock;
        this.shadowBlock = b.shadowBlock != null ? b.shadowBlock : b.primaryBlock;
    }

    public static Builder builder() { return new Builder(); }

    public int targetWidth() { return targetWidth; }
    public int targetHeight() { return targetHeight; }
    public int targetLength() { return targetLength; }
    public boolean smoothSlopesWithStairs() { return smoothSlopesWithStairs; }
    public boolean solidInterior() { return solidInterior; }
    public String primaryBlock() { return primaryBlock; }
    public String stairBlock() { return stairBlock; }
    public String slabBlock() { return slabBlock; }
    public String highlightBlock() { return highlightBlock; }
    public String shadowBlock() { return shadowBlock; }
}
