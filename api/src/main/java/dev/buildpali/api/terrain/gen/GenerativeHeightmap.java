package dev.buildpali.api.terrain.gen;

import dev.buildpali.api.terrain.noise.NoiseGenerator;
import dev.buildpali.api.terrain.noise.SimplexNoise;

/**
 * 프랙탈 노이즈와 왜곡 연산을 결합한 연속 높이장(Continuous Heightfield) 계산기.
 *
 * <p>주어진 좌표 (x, z)에 대한 고도(Elevation)와 경사도(Slope)를 제공하며,
 * 특정 건축 테마에 종속되지 않는 범용 지형 수학 모델을 제공합니다.</p>
 *
 * @author BuildPali
 * @since 0.2.0
 */
public class GenerativeHeightmap {

    private final HeightfieldSpec spec;
    private final NoiseGenerator baseNoise;
    private final NoiseGenerator warpNoise;

    public GenerativeHeightmap(HeightfieldSpec spec) {
        this.spec = spec;
        this.baseNoise = new SimplexNoise(spec.getSeed());
        this.warpNoise = new SimplexNoise(spec.getSeed() + 9999L);
    }

    public GenerativeHeightmap(HeightfieldSpec spec, NoiseGenerator baseNoise, NoiseGenerator warpNoise) {
        this.spec = spec;
        this.baseNoise = baseNoise;
        this.warpNoise = warpNoise;
    }

    public HeightfieldSpec getSpec() {
        return spec;
    }

    /**
     * 좌표 (x, z)에서의 연속 고도 Y 값을 계산한다.
     *
     * @param x X 좌표
     * @param z Z 좌표
     * @return 계산된 고도 Y (double)
     */
    public double getHeight(double x, double z) {
        double evalX = x;
        double evalZ = z;

        // 도메인 왜곡 (Domain Warping)
        if (spec.getWarpStrength() > 0.0) {
            double warpFactor = spec.getWarpStrength();
            double warpFreq = spec.getScale() * 0.5;
            double dx = warpNoise.noise2D(x * warpFreq, z * warpFreq) * warpFactor;
            double dz = warpNoise.noise2D((x + 107.3) * warpFreq, (z - 53.7) * warpFreq) * warpFactor;
            evalX += dx;
            evalZ += dz;
        }

        // FBM (Fractal Brownian Motion)
        double fbm = baseNoise.fbm2D(
                evalX * spec.getScale(),
                evalZ * spec.getScale(),
                spec.getOctaves(),
                spec.getPersistence(),
                spec.getLacunarity()
        );

        // 기본 진폭 스케일링
        double elevation = spec.getBaseHeight() + (fbm * spec.getAmplitude());

        // 계단식 테라스화 (Terrace Steps)
        if (spec.getTerraceStep() > 0.0) {
            double step = spec.getTerraceStep();
            double rawStep = elevation / step;
            double floorStep = Math.floor(rawStep);
            double frac = rawStep - floorStep;
            // 부드러운 스플라인 보간
            double smoothFrac = frac * frac * (3.0 - 2.0 * frac);
            elevation = (floorStep + smoothFrac) * step;
        }

        return elevation;
    }

    /**
     * 좌표 (x, z)에서의 지형 경사도(Slope)를 계산한다.
     *
     * @param x X 좌표
     * @param z Z 좌표
     * @return 지형 경사각 (도 단위, 0.0 ~ 90.0도)
     */
    public double getSlopeDegrees(double x, double z) {
        double delta = 1.0;
        double hL = getHeight(x - delta, z);
        double hR = getHeight(x + delta, z);
        double hD = getHeight(x, z - delta);
        double hU = getHeight(x, z + delta);

        double dh_dx = (hR - hL) / (2.0 * delta);
        double dh_dz = (hU - hD) / (2.0 * delta);

        double gradient = Math.sqrt(dh_dx * dh_dx + dh_dz * dh_dz);
        return Math.toDegrees(Math.atan(gradient));
    }

    /**
     * 특정 반경 내에서의 지형 평탄도(Flatness) 점수를 평가한다.
     *
     * @param centerX 중심 X
     * @param centerZ 중심 Z
     * @param radius 평가 반경
     * @return 0.0 (가파른 절벽) ~ 1.0 (완전 평지)
     */
    public double evaluateFlatness(double centerX, double centerZ, int radius) {
        double minH = Double.MAX_VALUE;
        double maxH = -Double.MAX_VALUE;

        for (int dx = -radius; dx <= radius; dx += Math.max(1, radius / 4)) {
            for (int dz = -radius; dz <= radius; dz += Math.max(1, radius / 4)) {
                if (dx * dx + dz * dz <= radius * radius) {
                    double h = getHeight(centerX + dx, centerZ + dz);
                    if (h < minH) minH = h;
                    if (h > maxH) maxH = h;
                }
            }
        }

        double deltaH = maxH - minH;
        // 고도차가 0이면 1.0, 10블록 이상 차이나면 0에 수렴
        return 1.0 / (1.0 + (deltaH * 0.3));
    }
}
