package dev.buildpali.core.logic.shape.maze;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Cells and which share a wall: what the carvers in {@link PolarMaze#carve} need, whatever the cells look like (rings,
 * or a grid cut to a selection's shape).
 */
public interface MazeGraph {

    /** How many cells; ids run 0 to size-1. */
    int size();

    /** Every cell sharing a wall with {@code id}. */
    List<Integer> neighbours(int id);

    /** Whether cell {@code id} is part of the maze (a round maze cut by a mask leaves some out). */
    default boolean has(int id) {
        return true;
    }

    /** A random cell of the maze to start carving from. */
    default int start(Random random) {
        return random.nextInt(size());
    }

    /** Every wall between two cells once, as {@link PolarMaze#key} edge keys. */
    default List<Long> edges() {
        List<Long> out = new ArrayList<>();
        for (int c = 0; c < size(); c++) {
            for (int n : neighbours(c)) if (n > c) out.add(PolarMaze.key(c, n));
        }
        return out;
    }
}
