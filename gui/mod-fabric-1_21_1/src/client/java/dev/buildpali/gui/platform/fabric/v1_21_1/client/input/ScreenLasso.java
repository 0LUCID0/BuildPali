package dev.buildpali.gui.platform.fabric.v1_21_1.client.input;

import dev.buildpali.gui.integration.GuiEditorPackets;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.camera.CameraOffsetHelper;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.SelectionShapeStore;
import java.util.Arrays;
import java.util.HashSet;
import net.minecraft.util.math.Direction;

/**
 * The lasso: a loop drawn on the viewport with the mouse; let go, the blocks seen inside it are selected (new, added
 * or taken out, as the tool's mode says). "Seen": a ray through each of many points inside the loop, the first block
 * it meets - the surfaces facing the camera, not what is behind them.
 */
public final class ScreenLasso {

    /** The loop's points so far, in GUI units. */
    private static final List<double[]> POINTS = new ArrayList<>();
    /** Rays cast at most for one loop (a viewport-sized loop samples every pixel or two). */
    private static final int MAX_SAMPLES = 40_000;

    private ScreenLasso() {}

    public static boolean active() {
        return !POINTS.isEmpty();
    }

    public static List<double[]> points() {
        return POINTS;
    }

    /** What the selection becomes if let go now (the loop so far, the tool's mode), its faces; null when none. */
    private static volatile List<SelectionShapeStore.Face> preview;
    private static long previewAt;
    /** Rays for a preview while drawing (fewer than the final selection's, it is redone as the loop grows). */
    private static final int PREVIEW_SAMPLES = 5_000;

    public static void begin(double x, double y) {
        POINTS.clear();
        POINTS.add(new double[]{x, y});
        preview = null;
        previewRegion = null;
    }

    public static void add(double x, double y) {
        if (POINTS.isEmpty()) return;
        double[] last = POINTS.get(POINTS.size() - 1);
        if (Math.hypot(x - last[0], y - last[1]) >= 2) POINTS.add(new double[]{x, y});
        long now = System.currentTimeMillis();
        if (POINTS.size() >= 3 && now - previewAt >= 100) {   // the selection shown as the loop is drawn
            previewAt = now;
            updatePreview();
        }
    }

    public static void cancel() {
        POINTS.clear();
        preview = null;
    }

    /** The preview's faces while a loop is drawn, else null. */
    public static List<SelectionShapeStore.Face> preview() {
        return POINTS.isEmpty() ? null : preview;
    }

    private static void updatePreview() {
        MinecraftClient mc = MinecraftClient.getInstance();
        Set<BlockPos> seen = visibleInside(new ArrayList<>(POINTS), mc.getWindow().getScaledWidth(), mc.getWindow().getScaledHeight(),
            PREVIEW_SAMPLES);
        // the selection this loop makes with the one there is, by the server's own rule (a shape stays a shape in it),
        // drawn as every selection is (SelectionBoxRenderer's skin)
        String mode = EditorState.get().selToolMode;
        java.util.List<dev.buildpali.api.world.BlockPos3i> made = new ArrayList<>(seen.size());
        for (BlockPos p : seen) made.add(dev.buildpali.api.world.BlockPos3i.of(p.getX(), p.getY(), p.getZ()));
        previewRegion = made.isEmpty() ? null
            : SelectionShapeStore.combined(new dev.buildpali.api.region.BlockSetRegion(made), mode);
        preview = java.util.List.of();
    }

    private static volatile dev.buildpali.api.region.Region previewRegion;

    /** What the selection becomes if let go now (the loop so far, the tool's mode); null while no loop is drawn. */
    public static dev.buildpali.api.region.Region previewRegion() {
        return POINTS.isEmpty() ? null : previewRegion;
    }

    /** Let go: the blocks seen inside the loop sent as the selection (a loop of under 3 points, or no area, nothing). */
    public static int finish(int screenW, int screenH) {
        List<double[]> poly = new ArrayList<>(POINTS);
        POINTS.clear();
        preview = null;
        if (poly.size() < 3 || screenW <= 0 || screenH <= 0) return 0;
        Set<BlockPos> seen = visibleInside(poly, screenW, screenH);
        if (seen.isEmpty()) return 0;
        GuiEditorPackets.selSet(seen, EditorState.get().selToolMode);
        return seen.size();
    }

    /** The first block each ray meets, through points spread over the loop's inside. */
    public static Set<BlockPos> visibleInside(List<double[]> poly, int screenW, int screenH) {
        return visibleInside(poly, screenW, screenH, MAX_SAMPLES);
    }

    /**
     * The first block each ray meets, through points spread over the loop's inside - inside by the even-odd rule: a
     * part the loop goes round once is in, twice out, three times in again (a stroke drawn twice round its middle
     * leaves the middle out).
     */
    public static Set<BlockPos> visibleInside(List<double[]> poly, int screenW, int screenH, int maxSamples) {
        Set<BlockPos> out = new LinkedHashSet<>();
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.world == null || mc.player == null || mc.gameRenderer == null) return out;
        double minX = Double.MAX_VALUE, minY = Double.MAX_VALUE, maxX = -Double.MAX_VALUE, maxY = -Double.MAX_VALUE;
        for (double[] p : poly) {
            minX = Math.min(minX, p[0]); maxX = Math.max(maxX, p[0]);
            minY = Math.min(minY, p[1]); maxY = Math.max(maxY, p[1]);
        }
        double area = Math.max(1, (maxX - minX) * (maxY - minY));
        double step = Math.min(1.5, Math.max(0.5, Math.sqrt(area / maxSamples)));
        var camera = mc.gameRenderer.getCamera();
        Vec3d eye = camera.getPos();
        double fov = CameraOffsetHelper.worldFov(mc.options.getFov().getValue());
        double tan = Math.tan(Math.toRadians(fov * 0.5)), aspect = (double) screenW / screenH;
        double reach = InteractionReach.reach();

        int maxCols = (int) Math.ceil((maxX - minX) / step) + 2;
        BlockHitResult[] prevColHits = new BlockHitResult[maxCols];
        BlockHitResult[] currColHits = new BlockHitResult[maxCols];

        for (double y = minY + step / 2; y < maxY; y += step) {
            BlockHitResult prevRowHit = null;
            int col = 0;
            for (double x = minX + step / 2; x < maxX; x += step, col++) {
                if (!inside(poly, x, y)) {
                    prevRowHit = null;
                    if (col < currColHits.length) currColHits[col] = null;
                    continue;
                }
                double ndcX = 2.0 * x / screenW - 1.0, ndcY = 1.0 - 2.0 * y / screenH;
                Vector3f d = new Vector3f((float) (ndcX * tan * aspect), (float) (ndcY * tan), -1f);
                camera.getRotation().transform(d);
                d.normalize();
                Vec3d end = eye.add(d.x * reach, d.y * reach, d.z * reach);
                BlockHitResult hit = mc.world.raycast(new RaycastContext(eye, end, RaycastContext.ShapeType.OUTLINE,
                    RaycastContext.FluidHandling.NONE, mc.player));
                if (hit != null && hit.getType() == HitResult.Type.BLOCK) {
                    BlockPos hp = hit.getBlockPos().toImmutable();
                    out.add(hp);
                    // Interpolate horizontal grazing-angle surface gaps
                    if (prevRowHit != null) {
                        interpolateSurfaceGap(mc, prevRowHit, hit, out);
                    }
                    // Interpolate vertical grazing-angle surface gaps
                    if (col < prevColHits.length && prevColHits[col] != null) {
                        interpolateSurfaceGap(mc, prevColHits[col], hit, out);
                    }
                    prevRowHit = hit;
                    if (col < currColHits.length) currColHits[col] = hit;
                } else {
                    prevRowHit = null;
                    if (col < currColHits.length) currColHits[col] = null;
                }
            }
            // Swap row buffers for next vertical scanline
            System.arraycopy(currColHits, 0, prevColHits, 0, Math.min(currColHits.length, prevColHits.length));
            Arrays.fill(currColHits, null);
        }
        return out;
    }

    /**
     * Interpolates missing surface voxels between two adjacent screen ray hits
     * if they lie on the same continuous surface (within distance threshold and matching normal).
     */
    private static void interpolateSurfaceGap(MinecraftClient mc, BlockHitResult a, BlockHitResult b, Set<BlockPos> out) {
        if (a == null || b == null) return;
        if (a.getSide() != b.getSide()) return; // Different normal -> corner/edge, do not bridge
        BlockPos p1 = a.getBlockPos();
        BlockPos p2 = b.getBlockPos();
        if (p1.equals(p2)) return;

        int dx = p2.getX() - p1.getX();
        int dy = p2.getY() - p1.getY();
        int dz = p2.getZ() - p1.getZ();
        int distSq = dx * dx + dy * dy + dz * dz;
        // Only bridge small grazing-angle gaps (up to ~4 blocks apart); avoid crossing cliffs or depth jumps
        if (distSq <= 1 || distSq > 25) return;

        int steps = Math.max(Math.abs(dx), Math.max(Math.abs(dy), Math.abs(dz)));
        if (steps <= 1) return;

        Direction side = a.getSide();
        for (int i = 1; i < steps; i++) {
            float t = (float) i / steps;
            int x = Math.round(p1.getX() + dx * t);
            int y = Math.round(p1.getY() + dy * t);
            int z = Math.round(p1.getZ() + dz * t);
            BlockPos interp = new BlockPos(x, y, z);
            if (!mc.world.getBlockState(interp).isAir()) {
                if (mc.world.getBlockState(interp.offset(side)).isAir()) {
                    out.add(interp);
                }
            } else {
                BlockPos below = interp.offset(side.getOpposite());
                if (!mc.world.getBlockState(below).isAir() && mc.world.getBlockState(below.offset(side)).isAir()) {
                    out.add(below);
                }
            }
        }
    }

    /** Point in polygon (even-odd). */
    static boolean inside(List<double[]> poly, double x, double y) {
        boolean in = false;
        for (int i = 0, j = poly.size() - 1; i < poly.size(); j = i++) {
            double[] a = poly.get(i), b = poly.get(j);
            if ((a[1] > y) != (b[1] > y) && x < (b[0] - a[0]) * (y - a[1]) / (b[1] - a[1]) + a[0]) in = !in;
        }
        return in;
    }

    /** The loop as it is being drawn, closed back to its start with a fainter line. */
    public static void render(DrawContext ctx) {
        if (POINTS.size() < 2) return;
        int col = 0xFF66E0FF, faint = 0x8866E0FF;
        for (int i = 1; i < POINTS.size(); i++) line(ctx, POINTS.get(i - 1), POINTS.get(i), col);
        line(ctx, POINTS.get(POINTS.size() - 1), POINTS.get(0), faint);
    }

    private static void line(DrawContext ctx, double[] a, double[] b, int col) {
        double len = Math.hypot(b[0] - a[0], b[1] - a[1]);
        int n = Math.max(1, (int) Math.ceil(len));
        for (int i = 0; i <= n; i++) {
            int x = (int) Math.round(a[0] + (b[0] - a[0]) * i / n), y = (int) Math.round(a[1] + (b[1] - a[1]) * i / n);
            ctx.fill(x, y, x + 1, y + 1, col);
        }
    }
}
