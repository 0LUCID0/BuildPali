package dev.buildpali.api.object.classify;

import dev.buildpali.api.world.Block;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * A box of blocks to classify: for every cell the number of its block state, and for every state its block and tags.
 *
 * <p>Cells are numbered {@code (y * depth + z) * width + x} from the box's lowest corner. State 0 is air, and also a
 * cell that could not be read. Not safe for use by several threads while it is being filled.
 */
public final class ObjectScene {

    /** A state number is a char, so a scene can hold this many different block states. */
    private static final int MAX_STATES = Character.MAX_VALUE;

    private final int minX, minY, minZ;
    private final int width, height, depth;
    private final char[] states;
    private final List<Block> blocks = new ArrayList<>();
    private final List<Set<String>> tags = new ArrayList<>();

    /** An empty box; {@code width}, {@code height} and {@code depth} are its sizes along x, y and z. */
    public ObjectScene(int minX, int minY, int minZ, int width, int height, int depth) {
        if (width <= 0 || height <= 0 || depth <= 0) throw new IllegalArgumentException("empty box");
        this.minX = minX;
        this.minY = minY;
        this.minZ = minZ;
        this.width = width;
        this.height = height;
        this.depth = depth;
        this.states = new char[Math.multiplyExact(Math.multiplyExact(width, height), depth)];
        blocks.add(null);
        tags.add(Collections.<String>emptySet());
    }

    /** A number for a state not seen before; {@code blockTags} are full ids such as {@code "minecraft:logs"}. */
    public int addState(Block block, Set<String> blockTags) {
        if (block == null || Block.isAirId(block.getId())) return 0;
        if (blocks.size() > MAX_STATES) throw new IllegalStateException("too many block states in one scene");
        blocks.add(block);
        tags.add(Collections.unmodifiableSet(new HashSet<>(blockTags)));
        return blocks.size() - 1;
    }

    public void set(int cell, int state) { states[cell] = (char) state; }

    public int state(int cell) { return states[cell]; }
    public boolean isAir(int cell) { return states[cell] == 0; }

    /** How many states there are, air included: states are 0 to one less than this. */
    public int stateCount() { return blocks.size(); }

    /** The block of a state; null for air. */
    public Block block(int state) { return blocks.get(state); }
    public Set<String> tags(int state) { return tags.get(state); }

    public int cellCount() { return states.length; }
    public int width() { return width; }
    public int height() { return height; }
    public int depth() { return depth; }
    public int minX() { return minX; }
    public int minY() { return minY; }
    public int minZ() { return minZ; }

    /** The cell at a world position, or -1 outside the box. */
    public int cellAt(int x, int y, int z) {
        int dx = x - minX, dy = y - minY, dz = z - minZ;
        if (dx < 0 || dy < 0 || dz < 0 || dx >= width || dy >= height || dz >= depth) return -1;
        return (dy * depth + dz) * width + dx;
    }

    /** World coordinates of a cell. */
    public int x(int cell) { return minX + cell % width; }
    public int y(int cell) { return minY + cell / (width * depth); }
    public int z(int cell) { return minZ + cell / width % depth; }

    /** The cell {@code dx, dy, dz} away (each -1, 0 or 1), or -1 when that is outside the box. */
    public int neighbour(int cell, int dx, int dy, int dz) {
        int x = cell % width + dx, rest = cell / width, z = rest % depth + dz, y = rest / depth + dy;
        if (x < 0 || y < 0 || z < 0 || x >= width || y >= height || z >= depth) return -1;
        return cell + (dy * depth + dz) * width + dx;
    }

    /** Whether a cell lies on the box's side or bottom, so what is there may go on outside. */
    public boolean onEdge(int cell) {
        int x = cell % width, rest = cell / width, z = rest % depth, y = rest / depth;
        return x == 0 || z == 0 || y == 0 || x == width - 1 || z == depth - 1;
    }
}
