package dev.buildpali.ai.logic.pipeline.artifacts;

import dev.buildpali.ai.logic.pipeline.ModuleArtifact;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 지형 정지 모듈이 산출하는 평탄화된 부지 프로파일.
 */
public final class TerrainProfile extends ModuleArtifact {

    public static final String KEY = "terrain.profile";

    private final int originX;
    private final int originY;
    private final int originZ;
    private final int sizeX;
    private final int sizeZ;
    private final String surfaceMaterial;

    public TerrainProfile(int originX, int originY, int originZ,
                          int sizeX, int sizeZ, String surfaceMaterial) {
        super(KEY, build(originX, originY, originZ, sizeX, sizeZ, surfaceMaterial));
        this.originX = originX;
        this.originY = originY;
        this.originZ = originZ;
        this.sizeX = sizeX;
        this.sizeZ = sizeZ;
        this.surfaceMaterial = surfaceMaterial == null ? "" : surfaceMaterial;
    }

    private static Map<String, Object> build(int x, int y, int z, int sx, int sz, String mat) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("originX", x); m.put("originY", y); m.put("originZ", z);
        m.put("sizeX", sx);  m.put("sizeZ", sz);
        m.put("surface", mat == null ? "" : mat);
        return m;
    }

    public int originX() { return originX; }
    public int originY() { return originY; }
    public int originZ() { return originZ; }
    public int sizeX() { return sizeX; }
    public int sizeZ() { return sizeZ; }
    public String surfaceMaterial() { return surfaceMaterial; }
}

