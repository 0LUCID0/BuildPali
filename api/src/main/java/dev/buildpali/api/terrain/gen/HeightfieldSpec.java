package dev.buildpali.api.terrain.gen;

/**
 * 지형 높이장 생성에 필요한 수학적 파라미터 명세.
 *
 * <p>특정 테마 이름에 종속되지 않고, 순수 수치와 프랙탈 파라미터로
 * 지형의 고저차, 주파수, 계단화(Terracing), 도메인 왜곡(Domain Warping)을 정의합니다.</p>
 *
 * @author BuildPali
 * @since 0.2.0
 */
public final class HeightfieldSpec {

    private final double baseHeight;
    private final double amplitude;
    private final double scale;
    private final int octaves;
    private final double persistence;
    private final double lacunarity;
    private final double terraceStep;
    private final double warpStrength;
    private final long seed;

    public HeightfieldSpec(double baseHeight,
                           double amplitude,
                           double scale,
                           int octaves,
                           double persistence,
                           double lacunarity,
                           double terraceStep,
                           double warpStrength,
                           long seed) {
        this.baseHeight = baseHeight;
        this.amplitude = amplitude;
        this.scale = scale;
        this.octaves = octaves;
        this.persistence = persistence;
        this.lacunarity = lacunarity;
        this.terraceStep = terraceStep;
        this.warpStrength = warpStrength;
        this.seed = seed;
    }

    public static Builder builder() {
        return new Builder();
    }

    public double getBaseHeight() {
        return baseHeight;
    }

    public double getAmplitude() {
        return amplitude;
    }

    public double getScale() {
        return scale;
    }

    public int getOctaves() {
        return octaves;
    }

    public double getPersistence() {
        return persistence;
    }

    public double getLacunarity() {
        return lacunarity;
    }

    public double getTerraceStep() {
        return terraceStep;
    }

    public double getWarpStrength() {
        return warpStrength;
    }

    public long getSeed() {
        return seed;
    }

    public static final class Builder {
        private double baseHeight = 64.0;
        private double amplitude = 24.0;
        private double scale = 0.012;
        private int octaves = 4;
        private double persistence = 0.5;
        private double lacunarity = 2.0;
        private double terraceStep = 0.0;
        private double warpStrength = 0.0;
        private long seed = 42L;

        public Builder baseHeight(double baseHeight) {
            this.baseHeight = baseHeight;
            return this;
        }

        public Builder amplitude(double amplitude) {
            this.amplitude = amplitude;
            return this;
        }

        public Builder scale(double scale) {
            this.scale = scale;
            return this;
        }

        public Builder octaves(int octaves) {
            this.octaves = octaves;
            return this;
        }

        public Builder persistence(double persistence) {
            this.persistence = persistence;
            return this;
        }

        public Builder lacunarity(double lacunarity) {
            this.lacunarity = lacunarity;
            return this;
        }

        public Builder terraceStep(double terraceStep) {
            this.terraceStep = terraceStep;
            return this;
        }

        public Builder warpStrength(double warpStrength) {
            this.warpStrength = warpStrength;
            return this;
        }

        public Builder seed(long seed) {
            this.seed = seed;
            return this;
        }

        public HeightfieldSpec build() {
            return new HeightfieldSpec(
                    baseHeight, amplitude, scale, octaves,
                    persistence, lacunarity, terraceStep,
                    warpStrength, seed
            );
        }
    }
}
