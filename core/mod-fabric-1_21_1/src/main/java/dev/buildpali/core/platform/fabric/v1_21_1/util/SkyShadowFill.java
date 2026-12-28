package dev.buildpali.core.platform.fabric.v1_21_1.util;

import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.longs.LongSet;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.ChunkSectionPos;
import net.minecraft.util.math.Direction;
import net.minecraft.world.chunk.ChunkNibbleArray;

import java.util.Arrays;
import java.util.function.LongConsumer;
import java.util.function.LongFunction;

/**
 * Spreads direct sky light sideways into the air of a zeroed shadow with plain arrays, because Vanilla's queue looks up
 * the light section and the block of every cell it enters.
 *
 * <p>Exactness: light falls by 1 for each air cell, so a wave from the lit neighbours gives each air cell the level
 * Vanilla's increases would give it. Where the wave meets anything but air of the shadow (leaves, water, a covered cell
 * outside it), an increase in that direction is queued and Vanilla goes on from there; light that Vanilla brings back
 * into the filled air only raises it. Left to Vanilla: sections next to a gap in the stored light, where it also copies a
 * level down the neighbour's columns, and light coming in through a cell that is not air.
 */
final class SkyShadowFill {

    static final byte AIR = 1;
    /** Takes no light. */
    static final byte OPAQUE = 2;
    static final byte OTHER = 3;

    /** A cell's state: 0 for unlit air of the shadow, 1-14 once lit, or one of these. */
    private static final byte CLOSED = 16, SKY = 17, VANILLA = 18;

    /** Receives a Vanilla increase: a cell, its level, and one bit per direction to spread it to. */
    @FunctionalInterface
    interface IncreaseSink {
        void queue(long blockPos, int level, int directions);
    }

    /** States of a section without stored light, or outside the world; never written to. */
    private static final byte[] MISSING = new byte[4096];

    static {
        Arrays.fill(MISSING, CLOSED);
    }

    private final int minCx, minCz, width, bottomSection, heightSections;
    private final int[] surface;
    private final boolean[] zone, known;
    private final LongSet roofed;
    private final LongFunction<ChunkNibbleArray> working, writable;
    private final LongFunction<byte[]> kinds;
    private final LongConsumer notify;
    /** States of each section's cells in the order of its light array; a section is read when the wave reaches it. */
    private final byte[][] states;
    /** Cells of one level: the section's place in {@link #states} from bit 12, the cell's place in it below. */
    private IntArrayList wave = new IntArrayList();

    /**
     * @param bottomSection the lowest section that can have stored light
     * @param kinds         a new array with the kind of each cell of a section, in the order of its light array
     */
    SkyShadowFill(int minCx, int minCz, int width, int depth, int bottomSection, int topSection,
                  int[] surface, boolean[] zone, boolean[] known, LongSet roofed,
                  LongFunction<ChunkNibbleArray> working, LongFunction<ChunkNibbleArray> writable,
                  LongFunction<byte[]> kinds, LongConsumer notify) {
        this.minCx = minCx;
        this.minCz = minCz;
        this.width = width;
        this.bottomSection = bottomSection;
        this.heightSections = topSection - bottomSection + 1;
        this.surface = surface;
        this.zone = zone;
        this.known = known;
        this.roofed = roofed;
        this.working = working;
        this.writable = writable;
        this.kinds = kinds;
        this.notify = notify;
        long count = (long) (width >> 4) * (depth >> 4) * heightSections;
        this.states = count < 1 << 19 ? new byte[(int) count][] : null;
    }

    /**
     * Takes over the light that zone cell {@code (gx, y, gz)} gets from its neighbour in direct sky on {@code side}.
     * False when that is left to Vanilla.
     */
    boolean takeSource(int gx, int y, int gz, Direction side) {
        if (states == null || side.getAxis() == Direction.Axis.Y) return false;
        int own = slot(gx, y, gz), cell = index(gx, y, gz);
        byte[] state = states(own);
        // 14: already taken from another side.
        if (state[cell] != 0 && state[cell] != 14) return false;
        int nx = gx + side.getOffsetX(), nz = gz + side.getOffsetZ();
        if (states(slot(nx, y, nz))[index(nx, y, nz)] != SKY) return false;
        ChunkNibbleArray lit = working.apply(sectionPos(slot(nx, y, nz)));
        if (lit == null || lit.get(nx & 15, y & 15, nz & 15) != 15) return false;
        if (state[cell] == 0) {
            state[cell] = 14;
            wave.add(own << 12 | cell);
        }
        return true;
    }

    /**
     * Runs the wave from the taken sources; the shadow must be zeroed by now. Stored light is written only once the
     * wave has ended. Returns the number of cells lit.
     */
    int spread(IncreaseSink sink) {
        IntArrayList left = new IntArrayList();
        IntArrayList now = new IntArrayList(wave), next = new IntArrayList();
        boolean[] lit = states == null ? null : new boolean[states.length];
        int filled = 0;
        for (int level = 14; level > 0 && !now.isEmpty(); level--) {
            int[] cells = now.elements();
            int size = now.size();
            for (int n = 0; n < size; n++) {
                lit[cells[n] >> 12] = true;
                if (level > 1) spreadFrom(cells[n], level, next, left);
            }
            filled += size;
            IntArrayList done = now;
            now = next;
            next = done;
            next.clear();
        }
        for (int slot = 0; lit != null && slot < lit.length; slot++) if (lit[slot]) store(slot);
        for (int n = 0; n < left.size(); n += 2) {
            int cell = left.getInt(n);
            sink.queue(blockPos(cell), states[cell >> 12][cell & 4095], left.getInt(n + 1));
        }
        return filled;
    }

    /** Hands the taken sources back, for when the wave could not run. */
    void giveBack(LongConsumer source) {
        for (int n = 0; n < wave.size(); n++) source.accept(blockPos(wave.getInt(n)));
    }

    private void spreadFrom(int from, int level, IntArrayList next, IntArrayList left) {
        int slot = from >> 12, cell = from & 4095;
        byte[] own = states[slot];
        int x = cell & 15, z = cell >> 4 & 15, y = cell >> 8;
        int directions = 0;
        for (int d = 0; d < 6; d++) {
            int toSlot = slot, to;
            byte[] state = own;
            // In the order of Direction: down, up, north, south, west, east.
            boolean inside = switch (d) {
                case 0 -> y > 0;
                case 1 -> y < 15;
                case 2 -> z > 0;
                case 3 -> z < 15;
                case 4 -> x > 0;
                default -> x < 15;
            };
            int step = d < 2 ? 256 : d < 4 ? 16 : 1;
            boolean up = (d & 1) != 0;
            if (inside) {
                to = up ? cell + step : cell - step;
            } else {
                to = up ? cell - 15 * step : cell + 15 * step;
                toSlot = neighbour(slot, d);
                state = toSlot < 0 ? MISSING : states(toSlot);
            }
            byte there = state[to];
            if (there == 0) {
                state[to] = (byte) (level - 1);
                next.add(toSlot << 12 | to);
            } else if (there == VANILLA) {
                directions |= 1 << d;
            }
        }
        if (directions != 0) {
            left.add(from);
            left.add(directions);
        }
    }

    /** The section next to {@code slot}; -1 above or below the world. The zone has a chunk of margin on each side. */
    private int neighbour(int slot, int direction) {
        int up = slot % heightSections;
        return switch (direction) {
            case 0 -> up > 0 ? slot - 1 : -1;
            case 1 -> up < heightSections - 1 ? slot + 1 : -1;
            case 2 -> slot - (width >> 4) * heightSections;
            case 3 -> slot + (width >> 4) * heightSections;
            case 4 -> slot - heightSections;
            default -> slot + heightSections;
        };
    }

    /** Adds the levels of the wave to a section's stored light, where its cells are 0. */
    private void store(int slot) {
        long sec = sectionPos(slot);
        byte[] state = states[slot];
        byte[] light = writable.apply(sec).asByteArray();
        for (int i = 0; i < 2048; i++) {
            int low = state[2 * i], high = state[2 * i + 1];
            light[i] |= (byte) ((low < 15 ? low : 0) | (high < 15 ? high : 0) << 4);
        }
        notify.accept(sec);
    }

    private int slot(int gx, int y, int gz) {
        return ((gz >> 4) * (width >> 4) + (gx >> 4)) * heightSections + (y >> 4) - bottomSection;
    }

    private static int index(int gx, int y, int gz) {
        return (y & 15) << 8 | (gz & 15) << 4 | gx & 15;
    }

    private long sectionPos(int slot) {
        int chunk = slot / heightSections, chunksX = width >> 4;
        return ChunkSectionPos.asLong(minCx + chunk % chunksX, slot % heightSections + bottomSection, minCz + chunk / chunksX);
    }

    private long blockPos(int cell) {
        long sec = sectionPos(cell >> 12);
        return BlockPos.asLong((ChunkSectionPos.unpackX(sec) << 4) + (cell & 15),
            (ChunkSectionPos.unpackY(sec) << 4) + (cell >> 8 & 15), (ChunkSectionPos.unpackZ(sec) << 4) + (cell >> 4 & 15));
    }

    private byte[] states(int slot) {
        byte[] state = states[slot];
        if (state == null) {
            state = read(sectionPos(slot));
            states[slot] = state;
        }
        return state;
    }

    private byte[] read(long sec) {
        int cx = ChunkSectionPos.unpackX(sec), sy = ChunkSectionPos.unpackY(sec), cz = ChunkSectionPos.unpackZ(sec);
        if (!hasLight(cx, sy, cz)) return MISSING;
        boolean fillable = roofed.contains(ChunkPos.toLong(cx, cz)) && hasLight(cx, sy - 1, cz)
            && noGapBelow(cx - 1, sy, cz) && noGapBelow(cx + 1, sy, cz)
            && noGapBelow(cx, sy, cz - 1) && noGapBelow(cx, sy, cz + 1);
        byte[] state = kinds.apply(sec);
        for (int c = 0; c < 256; c++) {
            int j = (((cz - minCz) << 4) + (c >> 4)) * width + ((cx - minCx) << 4) + (c & 15);
            byte shaded = fillable && zone[j] ? 0 : VANILLA;
            // Lowest cell of the column in direct sky.
            int open = known[j] ? Math.max(0, surface[j] - (sy << 4)) : 16;
            for (int y = 0; y < 16; y++) {
                int i = y << 8 | c;
                byte kind = state[i];
                state[i] = y >= open ? (kind == AIR ? SKY : CLOSED)
                    : kind == OPAQUE ? CLOSED : kind == AIR ? shaded : VANILLA;
            }
        }
        return state;
    }

    private boolean noGapBelow(int cx, int sy, int cz) {
        return !hasLight(cx, sy, cz) || hasLight(cx, sy - 1, cz);
    }

    private boolean hasLight(int cx, int sy, int cz) {
        return working.apply(ChunkSectionPos.asLong(cx, sy, cz)) != null;
    }
}
