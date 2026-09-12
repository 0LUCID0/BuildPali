package dev.buildpali.core.logic.brush;

import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.shape.CurveGenerator;

import java.util.ArrayList;
import java.util.List;

/**
 * Where FastAsyncWorldEdit's sweep brush puts its copies: along a smooth curve through the
 * clicked points, each copy a place on the curve and the heading of the curve there.
 */
public final class SweepPath {

    private SweepPath() {}

    /**
     * Frames {x, y, z, heading} along the curve through {@code points}; heading is the curve's
     * direction in radians, atan2(dz, dx). {@code copies} > 0 spreads that many evenly from end
     * to end; otherwise one every {@code spacing} blocks, and one at the far end.
     */
    public static List<double[]> frames(List<BlockPos3i> points, int copies, double spacing) {
        List<double[]> out = new ArrayList<double[]>();
        if (points == null || points.size() < 2) return out;
        List<BlockPos3i> line = CurveGenerator.catmullRom(points, 0.5, 0);
        int n = line.size();
        if (n < 2) return out;
        double[] at = new double[n];   // length along the line to each vertex
        for (int i = 1; i < n; i++) at[i] = at[i - 1] + dist(line.get(i - 1), line.get(i));
        double total = at[n - 1];
        List<Double> stops = new ArrayList<Double>();
        if (copies > 0) {
            for (int i = 0; i < copies; i++) stops.add(copies == 1 ? 0 : total * i / (copies - 1));
        } else {
            double step = Math.max(0.25, spacing);
            for (double s = 0; s < total - 1e-9; s += step) stops.add(s);
            stops.add(total);
        }
        int seg = 0;
        for (double s : stops) {
            while (seg < n - 2 && at[seg + 1] < s) seg++;
            BlockPos3i a = line.get(seg), b = line.get(seg + 1);
            double len = at[seg + 1] - at[seg];
            double t = len <= 0 ? 0 : Math.max(0, Math.min(1, (s - at[seg]) / len));
            double x = a.getX() + (b.getX() - a.getX()) * t;
            double y = a.getY() + (b.getY() - a.getY()) * t;
            double z = a.getZ() + (b.getZ() - a.getZ()) * t;
            // the heading over a couple of blocks either side: one block step is only ever 8 ways
            BlockPos3i back = line.get(Math.max(0, seg - 1)), ahead = line.get(Math.min(n - 1, seg + 2));
            double heading = Math.atan2(ahead.getZ() - back.getZ(), ahead.getX() - back.getX());
            out.add(new double[]{x, y, z, heading});
        }
        return out;
    }

    private static double dist(BlockPos3i a, BlockPos3i b) {
        double dx = b.getX() - a.getX(), dy = b.getY() - a.getY(), dz = b.getZ() - a.getZ();
        return Math.sqrt(dx * dx + dy * dy + dz * dz);
    }
}
