package dev.buildpali.ai.logic.pipeline.artifacts;

import dev.buildpali.ai.logic.pipeline.ModuleArtifact;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 건물 모듈의 산출: 외곽 풋프린트 + 주재료/부재료/지붕재.
 */
public final class BuildingFootprint extends ModuleArtifact {

    public static final String KEY = "building.footprint";

    private final int x;
    private final int y;
    private final int z;
    private final int sizeX;
    private final int sizeY;
    private final int sizeZ;
    private final String wallMaterial;
    private final String roofMaterial;
    private final String foundationMaterial;
    private final int stories;

    public BuildingFootprint(int x, int y, int z,
                             int sizeX, int sizeY, int sizeZ,
                             int stories,
                             String wallMaterial,
                             String roofMaterial,
                             String foundationMaterial) {
        super(KEY, build(x, y, z, sizeX, sizeY, sizeZ, stories,
                wallMaterial, roofMaterial, foundationMaterial));
        this.x = x; this.y = y; this.z = z;
        this.sizeX = sizeX; this.sizeY = sizeY; this.sizeZ = sizeZ;
        this.stories = stories;
        this.wallMaterial = nz(wallMaterial);
        this.roofMaterial = nz(roofMaterial);
        this.foundationMaterial = nz(foundationMaterial);
    }

    private static String nz(String s) { return s == null ? "" : s; }

    private static Map<String, Object> build(int x, int y, int z,
                                             int sx, int sy, int sz,
                                             int stories,
                                             String wall, String roof, String foundation) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("x", x); m.put("y", y); m.put("z", z);
        m.put("sizeX", sx); m.put("sizeY", sy); m.put("sizeZ", sz);
        m.put("stories", stories);
        m.put("wall", nz0(wall));
        m.put("roof", nz0(roof));
        m.put("foundation", nz0(foundation));
        return m;
    }
    private static String nz0(String s) { return s == null ? "" : s; }

    public int x() { return x; }
    public int y() { return y; }
    public int z() { return z; }
    public int sizeX() { return sizeX; }
    public int sizeY() { return sizeY; }
    public int sizeZ() { return sizeZ; }
    public int stories() { return stories; }
    public String wallMaterial() { return wallMaterial; }
    public String roofMaterial() { return roofMaterial; }
    public String foundationMaterial() { return foundationMaterial; }
}

