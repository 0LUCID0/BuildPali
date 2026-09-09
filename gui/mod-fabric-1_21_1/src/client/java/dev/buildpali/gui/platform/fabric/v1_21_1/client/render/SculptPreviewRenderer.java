package dev.buildpali.gui.platform.fabric.v1_21_1.client.render;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.input.SculptModeHandler;

import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.shape.MeshDeformEngine;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.WorldRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.registry.Registries;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BiFunction;

/**
 * Real-time sculpt/mesh-deform preview renderer.
 * Green = block added, Red = block removed.
 *
 * @author BuildPali
 * @since 0.9.0
 */
public final class SculptPreviewRenderer {

    private SculptPreviewRenderer() {}

    private static final int PREVIEW_TICKS       = 4;
    private static final int MAX_PREVIEW_BLOCKS  = 500;

    private static boolean enabled = true;

    record PreviewBlock(BlockPos pos, boolean add) {}

    private static final AtomicReference<List<PreviewBlock>> PREVIEW =
        new AtomicReference<>(List.of());
    private static int previewCooldown = 0;

    public static void register() {
        WorldRenderEvents.AFTER_ENTITIES.register(SculptPreviewRenderer::render);
    }

    public static void setEnabled(boolean e) { enabled = e; }
    public static boolean isEnabled()        { return enabled; }

    // ── Tick ─────────────────────────────────────────────────────────────────

    public static void onClientTick(MinecraftClient mc) {
        if (!enabled || !SculptModeHandler.isActive()) { PREVIEW.set(List.of()); return; }
        if (mc.player == null || mc.world == null) return;

        boolean leftHeld  = mc.options.attackKey.isPressed();
        boolean rightHeld = mc.options.useKey.isPressed();
        if (!leftHeld && !rightHeld) { PREVIEW.set(List.of()); return; }

        if (--previewCooldown > 0) return;
        previewCooldown = PREVIEW_TICKS;

        BlockPos target = crosshairTarget(mc);
        if (target == null) { PREVIEW.set(List.of()); return; }

        EditorState f     = EditorState.get();
        int    radius     = Math.max(1, f.brushRadius);
        boolean remove    = rightHeld;
        String material   = SculptModeHandler.getSculptMaterial();

        computePreview(mc.world, target, radius, remove, material);
    }

    // ── Compute ───────────────────────────────────────────────────────────────

    private static void computePreview(ClientWorld world, BlockPos center,
                                       int radius, boolean remove, String material) {
        try {
            String mode = SculptModeHandler.getBrushMode();
            String op;
            if (remove) {
                op = switch (mode) {
                    case "inflate" -> "carve";
                    case "carve"   -> "inflate";
                    case "raise"   -> "lower";
                    case "lower"   -> "raise";
                    case "pinch"   -> "inflate";
                    default        -> mode;
                };
            } else {
                op = mode;
            }

            BlockPos3i centerBp =
                new BlockPos3i(center.getX(), center.getY(), center.getZ());

            BiFunction<Integer, Integer, Integer> surfaceFinder =
                (bx, bz) -> {
                    for (int y = world.getTopY() - 1; y >= world.getBottomY(); y--) {
                        if (!world.getBlockState(new BlockPos(bx, y, bz)).isAir()) return y;
                    }
                    return -1;
                };

            net.minecraft.util.math.BlockPos.Mutable mutablePos = new net.minecraft.util.math.BlockPos.Mutable();
            MeshDeformEngine.BlockAccessor3i accessor =
                (x, y, z) -> Registries.BLOCK
                    .getId(world.getBlockState(mutablePos.set(x, y, z)).getBlock()).toString();

            MeshDeformEngine.Op opEnum;
            try {
                opEnum = MeshDeformEngine.Op.valueOf(op.toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException e) {
                opEnum = MeshDeformEngine.Op.RAISE;
            }

            List<MeshDeformEngine.BlockChange> changes =
                MeshDeformEngine.compute(
                    surfaceFinder, accessor, centerBp,
                    radius, 3.0, opEnum,
                    MeshDeformEngine.Falloff.COSINE,
                    material, center.getY());

            List<PreviewBlock> preview = new ArrayList<>();
            for (MeshDeformEngine.BlockChange c : changes) {
                if (preview.size() >= MAX_PREVIEW_BLOCKS) break;
                BlockPos3i p = c.pos();
                preview.add(new PreviewBlock(
                    new BlockPos(p.getX(), p.getY(), p.getZ()), !c.isRemoval()));
            }
            PREVIEW.set(Collections.unmodifiableList(preview));
        } catch (Exception e) {
            PREVIEW.set(List.of());
        }
    }

    // ── Render ────────────────────────────────────────────────────────────────

    private static void render(WorldRenderContext context) {
        if (!enabled) return;
        List<PreviewBlock> preview = PREVIEW.get();
        if (preview.isEmpty()) return;

        Vec3d cam                     = context.camera().getPos();
        MatrixStack matrices          = context.matrixStack();
        VertexConsumerProvider consumers = context.consumers();
        if (matrices == null || consumers == null) return;

        VertexConsumer lines = consumers.getBuffer(RenderLayer.LINES);
        matrices.push();
        matrices.translate(-cam.x, -cam.y, -cam.z);

        for (PreviewBlock pb : preview) {
            BlockPos p = pb.pos();
            Box box    = new Box(p.getX(), p.getY(), p.getZ(),
                                 p.getX() + 1, p.getY() + 1, p.getZ() + 1);
            if (pb.add())
                WorldRenderer.drawBox(matrices, lines, box, 0.1f, 1.0f, 0.1f, 0.7f);
            else
                WorldRenderer.drawBox(matrices, lines, box, 1.0f, 0.1f, 0.1f, 0.7f);
        }

        matrices.pop();
    }

    // ── Helper ────────────────────────────────────────────────────────────────

    private static BlockPos crosshairTarget(MinecraftClient mc) {
        if (mc.crosshairTarget instanceof BlockHitResult bhr
                && bhr.getType() != HitResult.Type.MISS)
            return bhr.getBlockPos();
        return null;
    }
}


