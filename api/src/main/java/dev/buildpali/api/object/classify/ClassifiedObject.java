package dev.buildpali.api.object.classify;

import dev.buildpali.api.object.VoxelObjectType;

import java.util.Collections;
import java.util.List;
import java.util.Objects;

/** One object a classifier found: its cells in the scene, what it is, and how sure the classifier is. */
public final class ClassifiedObject {

    /** Whether the game grew it or somebody placed it. */
    public enum Origin { NATURAL, BUILT, UNKNOWN }

    private final VoxelObjectType type;
    private final Origin origin;
    private final String kind;
    private final double confidence;
    private final int[] cells;
    private final List<ClassifiedObject> parts;

    /**
     * @param kind       what kind within the type, as an id part ({@code "oak"} for a tree); empty when nothing is known
     * @param confidence 0 (a guess) to 1 (certain)
     * @param cells      scene cell indices; kept, not copied, and sorted here
     */
    public ClassifiedObject(VoxelObjectType type, Origin origin, String kind, double confidence, int[] cells,
                            List<ClassifiedObject> parts) {
        this.type = Objects.requireNonNull(type, "type");
        this.origin = Objects.requireNonNull(origin, "origin");
        this.kind = kind != null ? kind : "";
        this.confidence = Math.max(0, Math.min(1, confidence));
        if (cells.length == 0) throw new IllegalArgumentException("an object has at least one cell");
        java.util.Arrays.sort(cells);
        this.cells = cells;
        this.parts = parts != null ? Collections.unmodifiableList(parts) : Collections.<ClassifiedObject>emptyList();
    }

    public VoxelObjectType type() { return type; }
    public Origin origin() { return origin; }
    public String kind() { return kind; }
    public double confidence() { return confidence; }

    /** The scene cells it is made of, ascending. The array itself: do not change it. */
    public int[] cells() { return cells; }

    public int cellCount() { return cells.length; }
    public int firstCell() { return cells[0]; }

    /** Objects within this one (a building's roof and walls); empty when it was not divided. */
    public List<ClassifiedObject> parts() { return parts; }
}
