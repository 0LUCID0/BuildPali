package dev.buildpali.core.platform.fabric.v1_21_1.service;

import dev.buildpali.api.world.BlockPos3i;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Per-player symmetry (Axiom's mirror planes): brush dabs and shape placements from the
 * editor are repeated mirrored across the enabled axes. The planes pass through the centre
 * of the origin block, so block {@code x} mirrors to {@code 2*ox - x}.
 */
public final class SymmetryState {

    /** Which axes are mirrored, and where the planes cross. */
    public record Mirror(boolean x, boolean y, boolean z, BlockPos3i origin) {
        boolean any() { return x || y || z; }
    }

    /** A placement centre and whether it is a mirror image across Y (upside down). */
    public record Center(BlockPos3i pos, boolean flippedY) {}

    private static final Map<UUID, Mirror> BY_PLAYER = new ConcurrentHashMap<>();

    private SymmetryState() {}

    /** {@code axes} is any of "x", "y", "z" run together; none turns symmetry off. */
    public static void set(UUID player, String axes, BlockPos3i origin) {
        String a = axes == null ? "" : axes;
        Mirror m = new Mirror(a.indexOf('x') >= 0, a.indexOf('y') >= 0, a.indexOf('z') >= 0, origin);
        if (m.any() && origin != null) BY_PLAYER.put(player, m);
        else BY_PLAYER.remove(player);
    }

    public static Mirror get(UUID player) {
        return BY_PLAYER.get(player);
    }

    /** {@code pos} and its mirror images (up to eight), {@code pos} first. */
    public static List<Center> centers(UUID player, BlockPos3i pos) {
        Mirror m = BY_PLAYER.get(player);
        List<Center> out = new ArrayList<>();
        out.add(new Center(pos, false));
        if (m == null || !m.any()) return out;
        BlockPos3i o = m.origin();
        if (m.x()) mirror(out, c -> new Center(BlockPos3i.of(2 * o.getX() - c.pos().getX(), c.pos().getY(), c.pos().getZ()), c.flippedY()));
        if (m.y()) mirror(out, c -> new Center(BlockPos3i.of(c.pos().getX(), 2 * o.getY() - c.pos().getY(), c.pos().getZ()), !c.flippedY()));
        if (m.z()) mirror(out, c -> new Center(BlockPos3i.of(c.pos().getX(), c.pos().getY(), 2 * o.getZ() - c.pos().getZ()), c.flippedY()));
        // a centre on a plane mirrors onto itself: place it once
        Set<BlockPos3i> seen = new LinkedHashSet<>();
        out.removeIf(c -> !seen.add(c.pos()));
        return out;
    }

    private static void mirror(List<Center> list, java.util.function.UnaryOperator<Center> f) {
        int n = list.size();
        for (int i = 0; i < n; i++) list.add(f.apply(list.get(i)));
    }
}
