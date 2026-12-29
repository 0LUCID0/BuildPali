package dev.buildpali.api.object.classify;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** What a classifier found in a scene: its objects, largest first, and how many cells it set aside as ground. */
public final class ObjectScan {
    private final List<ClassifiedObject> objects;
    private final int groundCells;

    public ObjectScan(List<ClassifiedObject> objects, int groundCells) {
        List<ClassifiedObject> sorted = new ArrayList<>(objects);
        sorted.sort((a, b) -> a.cellCount() != b.cellCount() ? Integer.compare(b.cellCount(), a.cellCount())
            : Integer.compare(a.firstCell(), b.firstCell()));
        this.objects = Collections.unmodifiableList(sorted);
        this.groundCells = groundCells;
    }

    public List<ClassifiedObject> objects() { return objects; }

    /** Cells of natural ground (and what grows flat on it); no object has them. */
    public int groundCells() { return groundCells; }
}
