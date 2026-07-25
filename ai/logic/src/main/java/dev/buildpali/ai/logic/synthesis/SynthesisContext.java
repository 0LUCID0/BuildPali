package dev.buildpali.ai.logic.synthesis;

public final class SynthesisContext {
    private final int anchorX;
    private final int anchorY;
    private final int anchorZ;
    private final int groundLevel;
    private final String biome;
    private final BridgeLayer bridgeLayer;

    public SynthesisContext(int anchorX, int anchorY, int anchorZ, int groundLevel, String biome, BridgeLayer bridgeLayer) {
        this.anchorX = anchorX;
        this.anchorY = anchorY;
        this.anchorZ = anchorZ;
        this.groundLevel = groundLevel;
        this.biome = biome != null ? biome : "plains";
        this.bridgeLayer = bridgeLayer != null ? bridgeLayer : new BridgeLayer();
    }

    public int getAnchorX() { return anchorX; }
    public int getAnchorY() { return anchorY; }
    public int getAnchorZ() { return anchorZ; }
    public int getGroundLevel() { return groundLevel; }
    public String getBiome() { return biome; }
    public BridgeLayer getBridgeLayer() { return bridgeLayer; }
}
