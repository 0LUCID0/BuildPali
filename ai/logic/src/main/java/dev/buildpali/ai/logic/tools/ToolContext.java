package dev.buildpali.ai.logic.tools;

import dev.buildpali.api.world.BlockRegistryQuery;
import dev.buildpali.api.world.TexturePaletteQuery;
import dev.buildpali.api.world.WorldVoxelReader;
import dev.buildpali.api.terrain.gen.GenerativeHeightmap;
import dev.buildpali.api.terrain.gen.SurfacePainter;

import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 도구가 실행되는 런타임 환경 컨텍스트.
 *
 * <p>LLM이 조각한 지형 높이장, 표면 도색기, 앵커 위치, 라이브 월드 블록 질의기 및 세션 상태를 보관합니다.</p>
 */
public class ToolContext {

    private final int anchorX;
    private final int anchorY;
    private final int anchorZ;
    private final int groundLevel;
    private GenerativeHeightmap heightmap;
    private SurfacePainter surfacePainter;
    private BlockRegistryQuery registryQuery;
    private TexturePaletteQuery textureQuery;
    private WorldVoxelReader worldReader;
    private StructureBounds structureBounds;
    private final Map<String, Object> state = new HashMap<>();

    public static class StructureBounds {
        public final int minX, minY, minZ, maxX, maxY, maxZ;
        public StructureBounds(int minX, int minY, int minZ, int maxX, int maxY, int maxZ) {
            this.minX = minX; this.minY = minY; this.minZ = minZ;
            this.maxX = maxX; this.maxY = maxY; this.maxZ = maxZ;
        }
        public int width() { return maxX - minX + 1; }
        public int height() { return maxY - minY + 1; }
        public int length() { return maxZ - minZ + 1; }
        public int centerX() { return (minX + maxX) / 2; }
        public int centerZ() { return (minZ + maxZ) / 2; }
    }

    public void recordStructureBounds(int minX, int minY, int minZ, int maxX, int maxY, int maxZ) {
        if (this.structureBounds == null) {
            this.structureBounds = new StructureBounds(minX, minY, minZ, maxX, maxY, maxZ);
        } else {
            this.structureBounds = new StructureBounds(
                Math.min(this.structureBounds.minX, minX),
                Math.min(this.structureBounds.minY, minY),
                Math.min(this.structureBounds.minZ, minZ),
                Math.max(this.structureBounds.maxX, maxX),
                Math.max(this.structureBounds.maxY, maxY),
                Math.max(this.structureBounds.maxZ, maxZ)
            );
        }
    }

    public StructureBounds getStructureBounds() {
        return structureBounds;
    }

    public ToolContext(int anchorX, int anchorY, int anchorZ, int groundLevel) {
        this.anchorX = anchorX;
        this.anchorY = anchorY;
        this.anchorZ = anchorZ;
        this.groundLevel = groundLevel;
    }

    public int getAnchorX() { return anchorX; }
    public int getAnchorY() { return anchorY; }
    public int getAnchorZ() { return anchorZ; }
    public int getGroundLevel() { return groundLevel; }
    public int getGroundY() { return groundLevel; }

    public int getHeight(int x, int z) {
        return heightmap != null ? (int) Math.round(heightmap.getHeight(x, z)) : groundLevel;
    }

    public List<String> getCommands() {
        List<String> c = getProperty("commands");
        return c != null ? c : Collections.<String>emptyList();
    }

    public GenerativeHeightmap getHeightmap() { return heightmap; }
    public void setHeightmap(GenerativeHeightmap heightmap) { this.heightmap = heightmap; }

    public SurfacePainter getSurfacePainter() { return surfacePainter; }
    public void setSurfacePainter(SurfacePainter surfacePainter) { this.surfacePainter = surfacePainter; }

    public BlockRegistryQuery getRegistryQuery() { return registryQuery; }
    public void setRegistryQuery(BlockRegistryQuery registryQuery) { this.registryQuery = registryQuery; }

    public TexturePaletteQuery getTextureQuery() { return textureQuery; }
    public void setTextureQuery(TexturePaletteQuery textureQuery) { this.textureQuery = textureQuery; }

    public WorldVoxelReader getWorldReader() { return worldReader; }
    public void setWorldReader(WorldVoxelReader worldReader) { this.worldReader = worldReader; }

    /**
     * Get the block ID at the given absolute coordinate from the attached WorldVoxelReader,
     * or defaults to "minecraft:air" if not connected.
     */
    public String getBlockIdAt(int x, int y, int z) {
        return worldReader != null ? worldReader.getBlockId(x, y, z) : "minecraft:air";
    }

    /**
     * Check if the block at the given absolute coordinate is air.
     */
    public boolean isAirAt(int x, int y, int z) {
        return worldReader != null ? worldReader.isAir(x, y, z) : true;
    }

    public void setProperty(String key, Object value) {
        state.put(key, value);
    }

    @SuppressWarnings("unchecked")
    public <T> T getProperty(String key) {
        return (T) state.get(key);
    }

    public Map<String, Object> getState() {
        return Collections.unmodifiableMap(state);
    }
}
