package dev.buildpali.gui.platform.fabric.v1_21_1.client.render;

import com.mojang.blaze3d.systems.RenderSystem;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.ClipboardGhostStore;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.block.BlockRenderManager;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;

import java.util.Map;

/**
 * Renders translucent ghost representations of actual clipboard block textures.
 */
public final class ClipboardGhostBlockRenderer {

    private ClipboardGhostBlockRenderer() {}

    public static void renderBuilderDragGhost(WorldRenderContext context, EditorState f, int[] offset) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc == null || mc.world == null) return;

        Map<BlockPos, Integer> blocks;
        try {
            blocks = ClipboardGhostStore.getDragBlocks();
        } catch (Exception e) {
            return;
        }
        if (blocks == null || blocks.isEmpty()) return;

        MatrixStack matrices = context.matrixStack();
        if (matrices == null) return;
        Vec3d cam = context.camera().getPos();

        BlockPos min = new BlockPos(
                Math.min(f.selectionPos1.getX(), f.selectionPos2.getX()),
                Math.min(f.selectionPos1.getY(), f.selectionPos2.getY()),
                Math.min(f.selectionPos1.getZ(), f.selectionPos2.getZ()));
        BlockPos dest = min.add(offset[0], offset[1], offset[2]);

        try {
            BlockRenderManager brm = mc.getBlockRenderManager();
            if (brm == null) return;

            VertexConsumerProvider.Immediate immediate = mc.getBufferBuilders().getEntityVertexConsumers();
            VertexConsumer rawVc = immediate.getBuffer(RenderLayer.getTranslucent());
            AlphaOverrideVertexConsumer ghostVc = new AlphaOverrideVertexConsumer(rawVc, 0.45f);

            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();

            matrices.push();
            matrices.translate(-cam.x, -cam.y, -cam.z);

            BlockPos.Mutable mutablePos = new BlockPos.Mutable();
            int dx = dest.getX(), dy = dest.getY(), dz = dest.getZ();
            for (Map.Entry<BlockPos, Integer> e : blocks.entrySet()) {
                BlockState state = ClipboardGhostStore.resolveState(e.getValue());
                if (state == null) continue;
                BlockPos rel = e.getKey();
                mutablePos.set(dx + rel.getX(), dy + rel.getY(), dz + rel.getZ());
                matrices.push();
                matrices.translate(mutablePos.getX(), mutablePos.getY(), mutablePos.getZ());
                try {
                    brm.renderBlock(state, mutablePos, mc.world, matrices, ghostVc, false, mc.world.getRandom());
                } catch (Exception ignored) { }
                matrices.pop();
            }

            matrices.pop();
            immediate.draw(RenderLayer.getTranslucent());
            RenderSystem.disableBlend();
        } catch (Exception ignored) { }
    }

    public static boolean renderActualClipboardBlocks(WorldRenderContext context, Map<BlockPos, Integer> blocks, BlockPos paste) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc == null || mc.world == null || paste == null) return false;

        MatrixStack matrices = context.matrixStack();
        if (matrices == null) return false;
        Vec3d cam = context.camera().getPos();

        try {
            BlockRenderManager brm = mc.getBlockRenderManager();
            if (brm == null) return false;

            VertexConsumerProvider.Immediate immediate = mc.getBufferBuilders().getEntityVertexConsumers();
            VertexConsumer rawVc = immediate.getBuffer(RenderLayer.getTranslucent());
            AlphaOverrideVertexConsumer ghostVc = new AlphaOverrideVertexConsumer(rawVc, 0.35f);

            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();

            matrices.push();
            matrices.translate(-cam.x, -cam.y, -cam.z);

            int rendered = 0;
            BlockPos.Mutable mutablePos = new BlockPos.Mutable();
            int px = paste.getX(), py = paste.getY(), pz = paste.getZ();
            for (Map.Entry<BlockPos, Integer> e : blocks.entrySet()) {
                BlockPos rel = e.getKey();
                BlockState state = ClipboardGhostStore.resolveState(e.getValue());
                if (state == null) continue;
                mutablePos.set(px + rel.getX(), py + rel.getY(), pz + rel.getZ());
                matrices.push();
                matrices.translate(mutablePos.getX(), mutablePos.getY(), mutablePos.getZ());
                try {
                    brm.renderBlock(state, mutablePos, mc.world, matrices, ghostVc, false, mc.world.getRandom());
                } catch (Exception ignored) {}
                matrices.pop();
                rendered++;
            }

            matrices.pop();
            immediate.draw(RenderLayer.getTranslucent());
            RenderSystem.disableBlend();
            return rendered > 0;

        } catch (Exception e) {
            return false;
        }
    }
}
