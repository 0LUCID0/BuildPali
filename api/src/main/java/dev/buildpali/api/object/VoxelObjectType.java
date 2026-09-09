package dev.buildpali.api.object;

/**
 * Defines the semantic category of an objectified voxel assembly.
 */
public enum VoxelObjectType {
    /** Architectural structures such as houses, towers, walls, castles */
    BUILDING("building", "Building / Architecture"),

    /** Natural foliage and flora such as trees, giant mushrooms, bushes */
    TREE("tree", "Tree / Vegetation"),

    /** Geological terrain features such as hills, boulders, cliffs, islands */
    TERRAIN_FEATURE("terrain_feature", "Terrain Feature"),

    /** Linear pathway networks such as roads, paths, bridges, rails */
    ROAD_PATH("road_path", "Road / Pathway"),

    /** Technical redstone circuitry and contraptions */
    REDSTONE_CIRCUIT("redstone_circuit", "Redstone Contraption"),

    /** Small decorative props such as street lamps, statues, furniture */
    DECORATION("decoration", "Prop / Decoration"),

    /** Unclassified or composite voxel cluster */
    UNKNOWN("unknown", "Unclassified Object");

    private final String id;
    private final String displayName;

    VoxelObjectType(String id, String displayName) {
        this.id = id;
        this.displayName = displayName;
    }

    public String getId() {
        return id;
    }

    public String id() {
        return id;
    }

    public String getDisplayName() {
        return displayName;
    }

    public String displayName() {
        return displayName;
    }
}
