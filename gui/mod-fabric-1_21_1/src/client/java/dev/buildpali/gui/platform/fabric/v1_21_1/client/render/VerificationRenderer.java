package dev.buildpali.gui.platform.fabric.v1_21_1.client.render;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.VerificationStore;

import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.WorldRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * In-game schematic verification renderer.
 *
 * <p>Reads the expected block map from {@link VerificationStore} and
 * continuously compares it against the live {@link ClientWorld}.
 * Renders coloured wireframe boxes around each position:</p>
 *
 * <ul>
 *   <li>§c Red     — wrong block type (something placed but incorrect)</li>
 *   <li>§6 Orange  — missing block (air where a block should be)</li>
 *   <li>§a Green   — correct block (optional, toggleable)</li>
 *   <li>§9 Ghost   — translucent wireframe showing the expected block</li>
 * </ul>
 *
 * <h3>Performance</h3>
 * <ul>
 *   <li>Re-classifies blocks every {@value RECHECK_TICKS} client ticks.</li>
 *   <li>Only processes positions within {@value MAX_RANGE} blocks of the camera.</li>
 *   <li>Limits total highlights to {@value MAX_HIGHLIGHTS} boxes per frame.</li>
 * </ul>
 *
 * @author BuildPali
 * @since 0.7.0
 */
public final class VerificationRenderer {

    private VerificationRenderer() {}

    // ─────────────────────────────────────────────────────────────────────────
    // Configuration
    // ─────────────────────────────────────────────────────────────────────────

    private static final int RECHECK_TICKS   = 10;   // re-classify every N client ticks
    private static final int MAX_RANGE       = 64;   // blocks from camera to process
    private static final int MAX_HIGHLIGHTS  = 2000; // max boxes to draw per frame
    /** Show green boxes for correct blocks (can be noisy; false = only show errors). */
    private static boolean showCorrect = false;

    // ─────────────────────────────────────────────────────────────────────────
    // Cache
    // ─────────────────────────────────────────────────────────────────────────

    private static final List<BlockPos> wrongPositions   = new ArrayList<>();
    private static final List<BlockPos> missingPositions = new ArrayList<>();
    private static final List<BlockPos> correctPositions = new ArrayList<>();

    private static int    recheckCountdown = 0;
    private static final AtomicBoolean cacheInvalid = new AtomicBoolean(true);

    // ─────────────────────────────────────────────────────────────────────────
    // Registration
    // ─────────────────────────────────────────────────────────────────────────

    public static void register() {
        WorldRenderEvents.AFTER_ENTITIES.register(VerificationRenderer::render);
    }

    /** Called by {@link VerificationStore} when the data changes. */
    public static void invalidateCache() {
        cacheInvalid.set(true);
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Render
    // ─────────────────────────────────────────────────────────────────────────

    private static void render(WorldRenderContext context) {
        if (!VerificationStore.isActive()) return;

        MinecraftClient mc = MinecraftClient.getInstance();
        ClientWorld world = mc.world;
        if (world == null) return;

        Vec3d cam = context.camera().getPos();
        MatrixStack matrices = context.matrixStack();
        VertexConsumerProvider consumers = context.consumers();
        if (matrices == null || consumers == null) return;

        // Re-classify periodically or when cache was invalidated
        recheckCountdown--;
        if (recheckCountdown <= 0 || cacheInvalid.getAndSet(false)) {
            recheckCountdown = RECHECK_TICKS;
            reclassify(world, cam);
        }

        // Draw wireframes
        matrices.push();
        matrices.translate(-cam.x, -cam.y, -cam.z);
        VertexConsumer lines = consumers.getBuffer(RenderLayer.LINES);

        int drawn = 0;

        // Wrong blocks — RED
        for (BlockPos p : wrongPositions) {
            if (drawn++ >= MAX_HIGHLIGHTS) break;
            double px = p.getX(), py = p.getY(), pz = p.getZ();
            WorldRenderer.drawBox(matrices, lines,
                px, py, pz, px + 1.0, py + 1.0, pz + 1.0,
                1.0f, 0.15f, 0.15f, 0.95f);
        }

        // Missing blocks — ORANGE
        for (BlockPos p : missingPositions) {
            if (drawn++ >= MAX_HIGHLIGHTS) break;
            double px = p.getX(), py = p.getY(), pz = p.getZ();
            WorldRenderer.drawBox(matrices, lines,
                px, py, pz, px + 1.0, py + 1.0, pz + 1.0,
                1.0f, 0.60f, 0.10f, 0.85f);
        }

        // Correct blocks — GREEN (optional)
        if (showCorrect) {
            for (BlockPos p : correctPositions) {
                if (drawn++ >= MAX_HIGHLIGHTS) break;
                double px = p.getX(), py = p.getY(), pz = p.getZ();
                WorldRenderer.drawBox(matrices, lines,
                    px, py, pz, px + 1.0, py + 1.0, pz + 1.0,
                    0.20f, 0.90f, 0.20f, 0.50f);
            }
        }

        matrices.pop();
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Re-classification
    // ─────────────────────────────────────────────────────────────────────────

    private static void reclassify(ClientWorld world, Vec3d cam) {
        wrongPositions.clear();
        missingPositions.clear();
        correctPositions.clear();

        BlockPos anchor = VerificationStore.getAnchor();
        Map<BlockPos, Integer> expected = VerificationStore.getBlocks();
        if (anchor == null || expected.isEmpty()) return;

        double maxRangeSq = (double) MAX_RANGE * MAX_RANGE;

        for (Map.Entry<BlockPos, Integer> entry : expected.entrySet()) {
            BlockPos rel  = entry.getKey();
            int expectedId = entry.getValue();

            // World-space position
            BlockPos worldPos = anchor.add(rel);

            // Skip positions far from camera (performance)
            double dx = worldPos.getX() - cam.x;
            double dy = worldPos.getY() - cam.y;
            double dz = worldPos.getZ() - cam.z;
            if (dx*dx + dy*dy + dz*dz > maxRangeSq) continue;

            BlockState actualState = world.getBlockState(worldPos);
            VerificationStore.MatchResult result =
                VerificationStore.compare(expectedId, actualState);

            switch (result) {
                case WRONG   -> wrongPositions.add(worldPos);
                case MISSING -> missingPositions.add(worldPos);
                case CORRECT -> { if (showCorrect) correctPositions.add(worldPos); }
            }
        }
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Toggle helpers (callable from GUI)
    // ─────────────────────────────────────────────────────────────────────────

    /** Toggles display of correct (green) blocks. */
    public static void toggleShowCorrect() {
        showCorrect = !showCorrect;
        invalidateCache();
    }

    public static boolean isShowCorrect() { return showCorrect; }

    /** Returns a quick stats summary string for the HUD. */
    public static String getStatsSummary() {
        if (!VerificationStore.isActive()) return "";
        return "§c❌ " + wrongPositions.size()
             + "  §6○ " + missingPositions.size()
             + "  §a✔ " + correctPositions.size();
    }
}


