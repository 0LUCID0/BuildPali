package dev.buildpali.ai.logic.pipeline.artifacts;

import dev.buildpali.ai.logic.pipeline.ModuleArtifact;
import dev.buildpali.api.terrain.gen.GenerativeHeightmap;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 지형 생성/정지 모듈이 산출하는 지형 프로파일.
 *
 * <p>평탄화된 직사각형 영역뿐만 아니라, {@link GenerativeHeightmap}을 포함하여
 * 후속 모듈(도로, 부지, 건축)이 임의의 (x, z) 위치에서 정확한 3D 고도와 경사도를 질의할 수 있습니다.</p>
 */
public final class TerrainProfile extends ModuleArtifact {

    public static final String KEY = "terrain.profile";

    private final int originX;
    private final int originY;
    private final int originZ;
    private final int sizeX;
    private final int sizeZ;
    private final String surfaceMaterial;
    private final GenerativeHeightmap heightmap;

    public TerrainProfile(int originX, int originY, int originZ,
                          int sizeX, int sizeZ, String surfaceMaterial) {
        this(originX, originY, originZ, sizeX, sizeZ, surfaceMaterial, null);
    }

    public TerrainProfile(int originX, int originY, int originZ,
                          int sizeX, int sizeZ, String surfaceMaterial,
                          GenerativeHeightmap heightmap) {
        super(KEY, build(originX, originY, originZ, sizeX, sizeZ, surfaceMaterial, heightmap));
        this.originX = originX;
        this.originY = originY;
        this.originZ = originZ;
        this.sizeX = sizeX;
        this.sizeZ = sizeZ;
        this.surfaceMaterial = surfaceMaterial == null ? "" : surfaceMaterial;
        this.heightmap = heightmap;
    }

    private static Map<String, Object> build(int x, int y, int z, int sx, int sz, String mat, GenerativeHeightmap hm) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("originX", x); m.put("originY", y); m.put("originZ", z);
        m.put("sizeX", sx);  m.put("sizeZ", sz);
        m.put("surface", mat == null ? "" : mat);
        m.put("hasGenerativeHeightmap", hm != null);
        return m;
    }

    public int originX() { return originX; }
    public int originY() { return originY; }
    public int originZ() { return originZ; }
    public int sizeX() { return sizeX; }
    public int sizeZ() { return sizeZ; }
    public String surfaceMaterial() { return surfaceMaterial; }
    public GenerativeHeightmap heightmap() { return heightmap; }

    /**
     * 좌표 (x, z)에서의 지형 고도를 반환한다.
     * 높이장이 없으면 기본 originY를 반환한다.
     */
    public int getHeight(int x, int z) {
        if (heightmap != null) {
            return (int) Math.round(heightmap.getHeight(x, z));
        }
        return originY;
    }

    /**
     * 좌표 (x, z)에서의 지형 경사도를 반환한다. (0.0 ~ 90.0도)
     */
    public double getSlopeDegrees(int x, int z) {
        if (heightmap != null) {
            return heightmap.getSlopeDegrees(x, z);
        }
        return 0.0;
    }

    /**
     * 특정 지점 주변의 평탄도 점수를 반환한다. (0.0 ~ 1.0)
     */
    public double evaluateFlatness(int x, int z, int radius) {
        if (heightmap != null) {
            return heightmap.evaluateFlatness(x, z, radius);
        }
        return 1.0;
    }
}
