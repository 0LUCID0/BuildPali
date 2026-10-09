package dev.buildpali.core.logic.shape.maze;

import java.util.ArrayList;
import java.util.List;

/**
 * Cells and which share a wall: what the carvers in {@link PolarMaze#carve} need, whatever the cells look like (rings,
 * or a grid cut to a selection's shape).
 */
public interface MazeGraph {

    /** How many cells; ids run 0 to size-1. */
    int size();

    /** Every cell sharing a wall with {@code id}. */
    List<Integer> neighbours(int id);

    /** Every wall between two cells once, as {@link PolarMaze#key} edge keys. */
    default List<Long> edges() {
        List<Long> out = new ArrayList<>();
        for (int c = 0; c < size(); c++) {
            for (int n : neighbours(c)) if (n > c) out.add(PolarMaze.key(c, n));
        }
        return out;
    }
}
