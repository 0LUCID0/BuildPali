package dev.buildpali.api.terrain.gen;

/**
 * 선언적 수치 조건으로 복셀 블록을 결정하는 기본 {@link StrataRule} 구현체.
 *
 * @author BuildPali
 * @since 0.2.0
 */
public class SimpleStrataRule implements StrataRule {

    private final String blockId;
    private final double minSlope;
    private final double maxSlope;
    private final double minHeight;
    private final double maxHeight;
    private final int minDepth;
    private final int maxDepth;
    private final boolean underwaterOnly;
    private final boolean aboveWaterOnly;

    private SimpleStrataRule(Builder builder) {
        this.blockId = builder.blockId;
        this.minSlope = builder.minSlope;
        this.maxSlope = builder.maxSlope;
        this.minHeight = builder.minHeight;
        this.maxHeight = builder.maxHeight;
        this.minDepth = builder.minDepth;
        this.maxDepth = builder.maxDepth;
        this.underwaterOnly = builder.underwaterOnly;
        this.aboveWaterOnly = builder.aboveWaterOnly;
    }

    public static Builder builder(String blockId) {
        return new Builder(blockId);
    }

    @Override
    public boolean matches(double x, int y, double z, double surfaceY, int depthFromSurface, double slopeDegrees, double waterLevel) {
        if (slopeDegrees < minSlope || slopeDegrees > maxSlope) {
            return false;
        }
        if (y < minHeight || y > maxHeight) {
            return false;
        }
        if (depthFromSurface < minDepth || depthFromSurface > maxDepth) {
            return false;
        }
        boolean isUnderwater = surfaceY <= waterLevel;
        if (underwaterOnly && !isUnderwater) {
            return false;
        }
        if (aboveWaterOnly && isUnderwater) {
            return false;
        }
        return true;
    }

    @Override
    public String getBlockId() {
        return blockId;
    }

    public static final class Builder {
        private final String blockId;
        private double minSlope = 0.0;
        private double maxSlope = 90.0;
        private double minHeight = -Double.MAX_VALUE;
        private double maxHeight = Double.MAX_VALUE;
        private int minDepth = 0;
        private int maxDepth = Integer.MAX_VALUE;
        private boolean underwaterOnly = false;
        private boolean aboveWaterOnly = false;

        public Builder(String blockId) {
            this.blockId = blockId;
        }

        public Builder slopeRange(double min, double max) {
            this.minSlope = min;
            this.maxSlope = max;
            return this;
        }

        public Builder heightRange(double min, double max) {
            this.minHeight = min;
            this.maxHeight = max;
            return this;
        }

        public Builder depthRange(int min, int max) {
            this.minDepth = min;
            this.maxDepth = max;
            return this;
        }

        public Builder underwaterOnly() {
            this.underwaterOnly = true;
            this.aboveWaterOnly = false;
            return this;
        }

        public Builder aboveWaterOnly() {
            this.aboveWaterOnly = true;
            this.underwaterOnly = false;
            return this;
        }

        public SimpleStrataRule build() {
            return new SimpleStrataRule(this);
        }
    }
}
