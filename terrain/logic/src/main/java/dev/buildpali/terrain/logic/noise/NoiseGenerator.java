package dev.buildpali.terrain.logic.noise;

/**
 * 노이즈 생성기 인터페이스.
 *
 * <p>지형 생성에 사용되는 노이즈 함수를 정의한다.</p>
 *
 * @author BuildPali
 * @since 0.2.0
 */
public interface NoiseGenerator {

    /**
     * 2D 노이즈 값을 생성한다.
     *
     * @param x X 좌표
     * @param y Y 좌표
     * @return -1.0 ~ 1.0 범위의 노이즈 값
     */
    double noise2D(double x, double y);

    /**
     * 3D 노이즈 값을 생성한다.
     *
     * @param x X 좌표
     * @param y Y 좌표
     * @param z Z 좌표
     * @return -1.0 ~ 1.0 범위의 노이즈 값
     */
    double noise3D(double x, double y, double z);

    /**
     * 2D Fractal Brownian Motion (FBM) 노이즈를 생성한다.
     *
     * @param x X 좌표
     * @param y Y 좌표
     * @param octaves 옥타브 수 (레이어 수)
     * @param persistence 지속성 (각 옥타브의 진폭 감소율)
     * @param lacunarity 라쿠나리티 (각 옥타브의 주파수 증가율)
     * @return -1.0 ~ 1.0 범위의 노이즈 값
     */
    default double fbm2D(double x, double y, int octaves, double persistence, double lacunarity) {
        double total = 0;
        double amplitude = 1;
        double frequency = 1;
        double maxValue = 0;

        for (int i = 0; i < octaves; i++) {
            total += noise2D(x * frequency, y * frequency) * amplitude;
            maxValue += amplitude;
            amplitude *= persistence;
            frequency *= lacunarity;
        }

        return total / maxValue;
    }

    /**
     * 3D Fractal Brownian Motion (FBM) 노이즈를 생성한다.
     *
     * @param x X 좌표
     * @param y Y 좌표
     * @param z Z 좌표
     * @param octaves 옥타브 수
     * @param persistence 지속성
     * @param lacunarity 라쿠나리티
     * @return -1.0 ~ 1.0 범위의 노이즈 값
     */
    default double fbm3D(double x, double y, double z, int octaves, double persistence, double lacunarity) {
        double total = 0;
        double amplitude = 1;
        double frequency = 1;
        double maxValue = 0;

        for (int i = 0; i < octaves; i++) {
            total += noise3D(x * frequency, y * frequency, z * frequency) * amplitude;
            maxValue += amplitude;
            amplitude *= persistence;
            frequency *= lacunarity;
        }

        return total / maxValue;
    }

    /**
     * 시드를 설정한다.
     *
     * @param seed 시드 값
     */
    void setSeed(long seed);

    /**
     * 현재 시드를 반환한다.
     *
     * @return 시드 값
     */
    long getSeed();
}

