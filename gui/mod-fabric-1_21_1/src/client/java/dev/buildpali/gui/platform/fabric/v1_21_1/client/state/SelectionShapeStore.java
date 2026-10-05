package dev.buildpali.gui.platform.fabric.v1_21_1.client.state;

import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * The blocks of the current selection when it is not a plain box (magic select, a union of
 * boxes, a sphere...), from the server's selection_shape payload, so the viewport can show
 * exactly what is selected rather than its bounding box. Empty for a plain box.
 */
public final class SelectionShapeStore {

    /** A face of a selected block that borders an unselected one: what the overlay draws. */
    public record Face(int x, int y, int z, Direction dir) {}

    private static volatile Set<Long> blocks = Collections.emptySet();
    private static volatile List<Face> faces = Collections.emptyList();

    private SelectionShapeStore() {}

    /** From the network receiver; the exposed faces are worked out once here, not per frame. */
    public static void set(long[] packed) {
        if (packed == null || packed.length == 0) {
            clear();
            return;
        }
        Set<Long> set = new HashSet<>(packed.length * 2);
        for (long p : packed) set.add(p);
        blocks = Collections.unmodifiableSet(set);
        faces = Collections.unmodifiableList(facesOf(set));
    }

    /** The faces of {@code set}'s blocks that border a block not in it (what the overlay draws). */
    public static List<Face> facesOf(Set<Long> set) {
        List<Face> out = new ArrayList<>();
        BlockPos.Mutable n = new BlockPos.Mutable();
        for (long p : set) {
            int x = BlockPos.unpackLongX(p), y = BlockPos.unpackLongY(p), z = BlockPos.unpackLongZ(p);
            for (Direction d : Direction.values()) {
                n.set(x + d.getOffsetX(), y + d.getOffsetY(), z + d.getOffsetZ());
                if (!set.contains(n.asLong())) out.add(new Face(x, y, z, d));
            }
        }
        return out;
    }

    /** The selected blocks (packed), for a preview combining them with what a tool is about to select. */
    public static Set<Long> blocks() {
        return blocks;
    }

    public static void clear() {
        blocks = Collections.emptySet();
        faces = Collections.emptyList();
    }

    public static List<Face> faces() {
        return faces;
    }

    public static boolean contains(BlockPos pos) {
        return blocks.contains(pos.asLong());
    }

    public static int size() {
        return blocks.size();
    }
}
