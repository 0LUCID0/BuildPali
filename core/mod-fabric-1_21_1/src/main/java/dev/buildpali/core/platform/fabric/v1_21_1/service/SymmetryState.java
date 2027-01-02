package dev.buildpali.core.platform.fabric.v1_21_1.service;

import dev.buildpali.core.platform.fabric.v1_21_1.world.SliceTurn;
import java.util.Comparator;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.edit.RevolveMath;
import dev.buildpali.core.logic.clipboard.transform.ClipboardTransform.FlipAxis;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.UnaryOperator;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Per-player symmetry (Axiom's mirror planes): brush dabs and shape placements from the
 * editor are repeated mirrored across the enabled axes. The planes pass through the centre
 * of the origin block, so block {@code x} mirrors to {@code 2*ox - x}.
 */
public final class SymmetryState {

    /**
     * Which axes are mirrored, where the planes cross, and into how many slices the circle around the
     * origin's vertical axis is divided (1 = none, 2 = half turns, 4 = quarter turns).
     */
    public record Mirror(boolean x, boolean y, boolean z, int rot, BlockPos3i origin) {
        boolean any() { return x || y || z || rot > 1; }
    }

    /**
     * A placement centre, whether it is a mirror image across Y (upside down), and how blocks with a direction turn there.
     */
    public record Center(BlockPos3i pos, SliceTurn turn) {
        public boolean flippedY() { return turn.flipY(); }
    }

    /** The most slices: with three mirrors, one dab is repeated 512 times. */
    public static final int MAX_SLICES = 64;

    private static final Pattern AXES = Pattern.compile("x?y?z?(?:r(\\d{1,3}))?");

    private static final Map<UUID, Mirror> BY_PLAYER = new ConcurrentHashMap<>();

    private SymmetryState() {}

    /** The slices {@code axes} asks for (1 without any), or 0 when it is no symmetry. */
    public static int slices(String axes) {
        Matcher m = AXES.matcher(axes);
        if (axes.isEmpty() || !m.matches()) return 0;
        int n = m.group(1) == null ? 1 : Integer.parseInt(m.group(1));
        return m.group(1) != null && n < 2 || n > MAX_SLICES ? 0 : n;
    }

    /** {@code axes} is any of "x", "y", "z" run together, plus "r6" for six slices; none turns it off. */
    public static void set(UUID player, String axes, BlockPos3i origin) {
        String a = axes == null ? "" : axes;
        int rot = Math.max(1, slices(a));
        Mirror m = new Mirror(a.indexOf('x') >= 0, a.indexOf('y') >= 0, a.indexOf('z') >= 0, rot, origin);
        if (m.any() && origin != null) BY_PLAYER.put(player, m);
        else BY_PLAYER.remove(player);
    }

    public static Mirror get(UUID player) {
        return BY_PLAYER.get(player);
    }

    /** Restores a previously captured symmetry mirror snapshot (or disables symmetry when null). */
    public static void restore(UUID player, Mirror mirror) {
        if (mirror != null && mirror.any() && mirror.origin() != null) BY_PLAYER.put(player, mirror);
        else BY_PLAYER.remove(player);
    }

    /** {@link #centers(Mirror, BlockPos3i)} with the symmetry {@code player} has on. */
    public static List<Center> centers(UUID player, BlockPos3i pos) {
        return centers(BY_PLAYER.get(player), pos);
    }

    /** {@code pos} and its mirror images (up to eight, each once in every slice), {@code pos} first. */
    public static List<Center> centers(Mirror m, BlockPos3i pos) {
        List<Center> out = new ArrayList<>();
        out.add(new Center(pos, SliceTurn.NONE));
        if (m == null || !m.any()) return out;
        BlockPos3i o = m.origin();
        if (m.x()) mirror(out, c -> new Center(BlockPos3i.of(2 * o.getX() - c.pos().getX(), c.pos().getY(), c.pos().getZ()), c.turn().mirrored(FlipAxis.X)));
        if (m.y()) mirror(out, c -> new Center(BlockPos3i.of(c.pos().getX(), 2 * o.getY() - c.pos().getY(), c.pos().getZ()), c.turn().mirrored(FlipAxis.Y)));
        if (m.z()) mirror(out, c -> new Center(BlockPos3i.of(c.pos().getX(), c.pos().getY(), 2 * o.getZ() - c.pos().getZ()), c.turn().mirrored(FlipAxis.Z)));
        if (m.rot() > 1) {
            // the centres go round; the shape placed at them is not turned itself, only blocks with a direction
            List<Center> images = new ArrayList<>(out);
            List<Double> angles = RevolveMath.copyAnglesRadians(m.rot());
            // the turns blocks follow best first: near the middle two slices can fall on one cell, and there the first counts
            List<Integer> slices = new ArrayList<>();
            for (int slice = 1; slice < m.rot(); slice++) slices.add(slice);
            slices.sort(Comparator.comparingInt(slice -> slice * 4 % m.rot() == 0 ? 0 : slice * 8 % m.rot() == 0 ? 1 : 2));
            for (int slice : slices) {
                for (Center c : images) {
                    BlockPos3i to = RevolveMath.rotateOffset(c.pos().getX() - o.getX(), 0, c.pos().getZ() - o.getZ(), angles.get(slice - 1));
                    out.add(new Center(BlockPos3i.of(o.getX() + to.getX(), c.pos().getY(), o.getZ() + to.getZ()), c.turn().inSlice(slice, m.rot())));
                }
            }
        }
        // a centre on a plane mirrors onto itself: place it once
        Set<BlockPos3i> seen = new LinkedHashSet<>();
        out.removeIf(c -> !seen.add(c.pos()));
        return out;
    }

    private static void mirror(List<Center> list, UnaryOperator<Center> f) {
        int n = list.size();
        for (int i = 0; i < n; i++) list.add(f.apply(list.get(i)));
    }
}
