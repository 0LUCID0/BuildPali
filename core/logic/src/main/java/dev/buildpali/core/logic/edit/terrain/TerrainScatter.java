package dev.buildpali.core.logic.edit.terrain;

import dev.buildpali.api.world.BlockPos3i;
import java.util.Random;

/**
 * Scatters a material at random: on the ground (the free cell above each column's top block) or over every cell, each
 * with chance {@code density} times its strength. The scatter brush, {@code near scatter} and {@code edit scatter} run this.
 */
public final class TerrainScatter {

    /** What gets the material, as the option {@code cells=} names it. */
    public enum Cells {
        GROUND, ALL;

        /** The words {@code cells=} takes, the default first. */
        public static String[] words() {
            return new String[]{GROUND.word(), ALL.word()};
        }

        public String word() {
            return name().toLowerCase(java.util.Locale.ROOT);
        }

        /** The value {@code word} names, or null. */
        public static Cells of(String word) {
            for (Cells c : values()) if (c.word().equals(word)) return c;
            return null;
        }
    }

    /** The density where none is given. */
    public static final double DENSITY = 0.3;

    private TerrainScatter() {}

    /** @return the blocks placed; {@code which} ALL needs an area of cells (a sphere or a box), GROUND one of columns. */
    public static int apply(TerrainArea area, TerrainCells cells, TerrainPaint paint, Cells which, double density, Random random) {
        return which == Cells.ALL ? all(area, cells, paint, density, random) : ground(area, cells, paint, density, random);
    }

    private static int ground(TerrainArea area, TerrainCells cells, TerrainPaint paint, double density, Random random) {
        int[] placed = {0};
        area.forEachColumn((x, z, weight) -> {
            if (random.nextDouble() >= density * weight) return;
            for (int y = area.topY(); y >= area.bottomY(); y--) {
                if (TerrainFaces.isAir(cells.get(BlockPos3i.of(x, y, z)))) continue;
                BlockPos3i above = BlockPos3i.of(x, y + 1, z);
                if (cells.inBounds(above) && TerrainFaces.isAir(cells.get(above))) {
                    paint.put(above);
                    placed[0]++;
                }
                return;
            }
        });
        return placed[0];
    }

    private static int all(TerrainArea area, TerrainCells cells, TerrainPaint paint, double density, Random random) {
        int[] placed = {0};
        area.forEachCell((x, y, z, weight) -> {
            BlockPos3i p = BlockPos3i.of(x, y, z);
            if (!cells.inBounds(p) || random.nextDouble() >= density * weight) return;
            paint.put(p);
            placed[0]++;
        });
        return placed[0];
    }
}
