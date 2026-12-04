package dev.buildpali.ai.logic.synthesis.schema;

import java.util.ArrayList;
import java.util.List;

/** Spatial part of a synthesized system: base size and material at an anchor, plus named elements at relative positions. */
public final class SpatialSchema {
    private final int width;
    private final int height;
    private final int length;
    private final int anchorX;
    private final int anchorY;
    private final int anchorZ;
    private final String voxelType;
    private final List<Element> elements;

    public SpatialSchema(int width, int height, int length, int anchorX, int anchorY, int anchorZ, String voxelType, List<Element> elements) {
        this.width = width;
        this.height = height;
        this.length = length;
        this.anchorX = anchorX;
        this.anchorY = anchorY;
        this.anchorZ = anchorZ;
        this.voxelType = voxelType != null ? voxelType : "stone";
        this.elements = elements != null ? elements : new ArrayList<Element>();
    }

    public int getWidth() { return width; }
    public int getHeight() { return height; }
    public int getLength() { return length; }
    public int getAnchorX() { return anchorX; }
    public int getAnchorY() { return anchorY; }
    public int getAnchorZ() { return anchorZ; }
    public String getVoxelType() { return voxelType; }
    public List<Element> getElements() { return elements; }

    public static final class Element {
        private final String name;
        private final String type; // e.g. "wall", "chest", "npc_stand"
        private final int relX;
        private final int relY;
        private final int relZ;
        private final String blockType;

        public Element(String name, String type, int relX, int relY, int relZ, String blockType) {
            this.name = name;
            this.type = type;
            this.relX = relX;
            this.relY = relY;
            this.relZ = relZ;
            this.blockType = blockType;
        }

        public String getName() { return name; }
        public String getType() { return type; }
        public int getRelX() { return relX; }
        public int getRelY() { return relY; }
        public int getRelZ() { return relZ; }
        public String getBlockType() { return blockType; }
    }
}
