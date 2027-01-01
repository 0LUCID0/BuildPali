package dev.buildpali.core.logic.edit.terrain;

import dev.buildpali.api.world.Block;

/**
 * The block that ends one column of a sloping surface: a full block, a bottom slab or stairs, whichever lies closest to
 * the height wanted in the column's four quarters. The slope and the path tools lay their surfaces with it.
 */
public final class SmoothTop {

    /** What the top block is. */
    public enum Form { FULL, SLAB, STAIRS }

    /** From this steepness (blocks up per block along) stairs win over a slab or full block that fits equally well. */
    private static final double STEEP = 0.75;
    private static final double EVEN = 1e-9;

    /** The top block's y; everything below it is full. */
    public final int y;
    public final Form form;
    /** Stairs only: the side that is high, and their shape as the game names it. */
    public final String facing;
    public final String shape;

    private SmoothTop(int y, Form form, String facing, String shape) {
        this.y = y;
        this.form = form;
        this.facing = facing;
        this.shape = shape;
    }

    /** Full blocks only: the top at the whole height nearest {@code height} (the y of the surface itself, not of its block). */
    public static SmoothTop full(double height) {
        return new SmoothTop((int) Math.floor(height + 0.5) - 1, Form.FULL, null, null);
    }

    /**
     * The top that fits a surface best: {@code height} in the column's middle, {@code riseX} and {@code riseZ} blocks up
     * per block east and south. {@code slabs} and {@code stairs}: whether the material has them.
     */
    public static SmoothTop fit(double height, double riseX, double riseZ, boolean slabs, boolean stairs) {
        // north-west, north-east, south-west, south-east: a quarter of a block from the middle each way
        double[] want = {
            height - riseX / 4 - riseZ / 4, height + riseX / 4 - riseZ / 4,
            height - riseX / 4 + riseZ / 4, height + riseX / 4 + riseZ / 4};
        double step = slabs ? 0.5 : 1;
        double flat = Math.floor(height / step + 0.5) * step;
        double best = error(want, flat, flat, 0);
        int stairsAt = 0, stairsHigh = 0;
        if (stairs) {
            boolean steep = Math.max(Math.abs(riseX), Math.abs(riseZ)) >= STEEP - EVEN;
            int floor = (int) Math.floor(height);
            for (int base = floor - 1; base <= floor; base++) {
                int high = 0;
                for (int q = 0; q < 4; q++) if (want[q] > base + 0.75 + EVEN) high |= 1 << q;
                if (facing(high) == null) continue;
                double e = error(want, base + 0.5, base + 1, high);
                if (steep && stairsHigh == 0 ? e > best + EVEN : e >= best - EVEN) continue;
                best = e;
                stairsAt = base;
                stairsHigh = high;
            }
        }
        if (stairsHigh != 0) return new SmoothTop(stairsAt, Form.STAIRS, facing(stairsHigh), shape(stairsHigh));
        int whole = (int) Math.floor(flat);
        return flat > whole ? new SmoothTop(whole, Form.SLAB, null, null) : new SmoothTop(whole - 1, Form.FULL, null, null);
    }

    private static double error(double[] want, double low, double high, int highQuarters) {
        double e = 0;
        for (int q = 0; q < 4; q++) {
            double d = want[q] - ((highQuarters >> q & 1) != 0 ? high : low);
            e += d * d;
        }
        return e;
    }

    /** The stairs whose high quarters these are (bits north-west, north-east, south-west, south-east); null for none. */
    private static String facing(int high) {
        switch (high) {
            case 0b0011: case 0b0001: case 0b0111: return "north";   // the corner, or the gap opposite, is on the left
            case 0b1100: case 0b1000: case 0b1110: return "south";
            case 0b1010: case 0b0010: case 0b1011: return "east";
            case 0b0101: case 0b0100: case 0b1101: return "west";
            default: return null;
        }
    }

    private static String shape(int high) {
        int count = Integer.bitCount(high);
        return count == 2 ? "straight" : count == 1 ? "outer_left" : "inner_left";
    }

    /** {@code material} in this form, or {@code material} itself for a full block. */
    public Block of(Block material, BlockForms forms) {
        if (form == Form.SLAB) return forms.slab(material).withProperty("type", "bottom");
        if (form == Form.FULL) return material;
        return forms.stairs(material).withProperty("half", "bottom").withProperty("facing", facing).withProperty("shape", shape);
    }
}
