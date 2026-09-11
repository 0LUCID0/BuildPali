package dev.buildpali.gui.platform.fabric.v1_21_1.client.render;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.ClipboardGhostStore;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;

import com.mojang.blaze3d.systems.RenderSystem;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.*;
import net.minecraft.client.render.block.BlockRenderManager;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.registry.Registries;
import net.minecraft.util.Identifier;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;

/**
 * : 반투명 고스트 블록 렌더러.
 *
 * <h3>두 단계 렌더링</h3>
 * <ol>
 *   <li>실제 MC 블록 텍스처 + {@link AlphaOverrideVertexConsumer} (가능한 경우)</li>
 *   <li>폴백: 색상 큐브 (항상 작동)</li>
 * </ol>
 */
public final class GhostBlockRenderer {

    private GhostBlockRenderer() {}

    public static void register() {
        WorldRenderEvents.LAST.register(GhostBlockRenderer::render);
    }

    /**
     * Where a paste lands: the empty cell on the face under the cursor. The ghost blocks,
     * the bounding box and the paste buttons all use this, so what the preview shows is
     * where the blocks go (the box used the crosshair's block, the buttons the player's feet).
     *
     * @return the anchor, or null when the cursor isn't over a block
     */
    public static BlockPos pasteAnchor() {
        BlockHitResult bhr = dev.buildpali.gui.platform.fabric.v1_21_1.client.input.ViewportRaycastManager.previewHit();
        return bhr == null ? null : bhr.getBlockPos().offset(bhr.getSide());
    }

    private static void render(WorldRenderContext context) {
        EditorState f = EditorState.get();

        // ── 도형 / 구·교체·패턴 브러시 반투명 고스트 미리보기 ──
        boolean brushSphere = "left_brush".equals(f.activeTool)
                && ("sphere".equals(f.brushType) || "replace".equals(f.brushType) || "pattern".equals(f.brushType));
        if (f.shapePreviewActive || brushSphere) {
            BlockPos[] positions = GhostPreviewRenderer.getCachedPositions();
            if (positions != null && positions.length > 0) {
                renderShapePreview(context, positions, f, brushSphere);
            }
        }

        // ── 클립보드 붙여넣기 미리보기 ──
        if (f.clipboardPreviewActive && f.clipboardW > 0 && f.clipboardH > 0 && f.clipboardD > 0) {
            // Try actual blocks first (from ClipboardGhostStore), then fall back to wireframe
            boolean rendered = false;
            try {
                var blocks = ClipboardGhostStore.getBlocks();
                if (!blocks.isEmpty()) {
                    rendered = renderActualClipboardBlocks(context, blocks, f);
                }
            } catch (Exception ignored) {}
            if (!rendered) {
                renderPastePreview(context, f);
            }
        }

        // ── Selection Pos 지정 미리보기 (AXIOM 스타일) ──
        // 크로스헤어가 향하는 블록 위에 단일 반투명 큐브를 그려 다음 좌클릭 시
        // 확정될 위치를 시각화한다. Pos1 = 빨강, Pos2 = 파랑.
        if (f.selectionPosToolActive) {
            renderSelectionPosPreview(context, f);
        }

        // ── Generate 트리 배치 미리보기 (AXIOM 스타일) ──
        // 크로스헤어 대상 블록 바로 위에 트리 종류별 실루엣 (기둥 갈색 + 캐노피 초록)
        // 을 반투명 큐브로 렌더한다. 좌클릭 시 gen tree 명령으로 확정.
        if (f.treePlantToolActive) {
            renderTreePreview(context, f);
        }

        // ── 빌더 Move/Clone 실블록 드래그 프리뷰 (AXIOM 스타일) ──
        // 와이어프레임 박스 대신, 선택 영역의 실제 블록 텍스처를 드래그 오프셋 위치에
        // 반투명하게 렌더한다. 서버가 그랩 시작 시 보내준 스냅샷(ClipboardGhostStore)을 사용.
        int[] builderOffset = dev.buildpali.gui.platform.fabric.v1_21_1.client.gizmo.SelectionGrabHandler.builderGhostOffset();
        if (builderOffset != null && f.selectionPos1 != null && f.selectionPos2 != null) {
            renderBuilderDragGhost(context, f, builderOffset);
        }
    }

    /** Move/Clone 빌더 그랩 중 실제 블록 텍스처로 드래그 오프셋 위치를 미리보기. */
    private static void renderBuilderDragGhost(WorldRenderContext context, EditorState f, int[] offset) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc == null || mc.world == null) return;

        java.util.Map<BlockPos, Integer> blocks;
        try {
            blocks = dev.buildpali.gui.platform.fabric.v1_21_1.client.state.ClipboardGhostStore.getDragBlocks();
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

            for (java.util.Map.Entry<BlockPos, Integer> e : blocks.entrySet()) {
                BlockState state = dev.buildpali.gui.platform.fabric.v1_21_1.client.state.ClipboardGhostStore.resolveState(e.getValue());
                if (state == null) continue;
                BlockPos abs = dest.add(e.getKey());
                matrices.push();
                matrices.translate(abs.getX(), abs.getY(), abs.getZ());
                try {
                    brm.renderBlock(state, abs, mc.world, matrices, ghostVc, false, mc.world.getRandom());
                } catch (Exception ignored) { }
                matrices.pop();
            }

            matrices.pop();
            immediate.draw(RenderLayer.getTranslucent());
            RenderSystem.disableBlend();
        } catch (Exception ignored) { }
    }

    /** 도형/브러시 표면 반투명 고스트 렌더링. brushCentered=true면 히트 블록 자체가 중심. */
    private static void renderShapePreview(WorldRenderContext context, BlockPos[] positions, EditorState f, boolean brushCentered) {
        MinecraftClient mc = MinecraftClient.getInstance();
        BlockHitResult blockHit = dev.buildpali.gui.platform.fabric.v1_21_1.client.input.ViewportRaycastManager.previewHit();
        if (mc == null || blockHit == null) return;
        BlockPos center = brushCentered ? blockHit.getBlockPos() : blockHit.getBlockPos().offset(blockHit.getSide());

        MatrixStack matrices = context.matrixStack();
        if (matrices == null) return;
        Vec3d camPos = context.camera().getPos();

        boolean textureSuccess = tryRenderWithTexture(mc, matrices, camPos, center, positions, f);
        if (!textureSuccess) {
            renderColoredCubes(matrices, camPos, center, positions, f);
        }
    }

    /**
     * Renders actual clipboard blocks as translucent ghosts at the crosshair target position.
     * Uses raw block-state IDs from {@link dev.buildpali.core.platform.fabric.v1_21_1.client.ClipboardGhostStore}.
     *
     * @return true if rendering succeeded; false triggers wireframe fallback
     */
    private static boolean renderActualClipboardBlocks(WorldRenderContext context,
            java.util.Map<BlockPos, Integer> blocks, EditorState f) {
        MinecraftClient mc = MinecraftClient.getInstance();
        BlockPos paste = pasteAnchor();
        if (mc == null || mc.world == null || paste == null) return false;

        MatrixStack matrices = context.matrixStack();
        if (matrices == null) return false;
        Vec3d cam = context.camera().getPos();

        try {
            net.minecraft.client.render.block.BlockRenderManager brm = mc.getBlockRenderManager();
            if (brm == null) return false;

            VertexConsumerProvider.Immediate immediate = mc.getBufferBuilders().getEntityVertexConsumers();
            VertexConsumer rawVc = immediate.getBuffer(RenderLayer.getTranslucent());
            AlphaOverrideVertexConsumer ghostVc = new AlphaOverrideVertexConsumer(rawVc, 0.35f);

            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();

            matrices.push();
            matrices.translate(-cam.x, -cam.y, -cam.z);

            int rendered = 0;
            for (java.util.Map.Entry<BlockPos, Integer> e : blocks.entrySet()) {
                BlockPos rel = e.getKey();
                net.minecraft.block.BlockState state =
                        ClipboardGhostStore.resolveState(e.getValue());
                if (state == null) continue;
                BlockPos abs = paste.add(rel);
                matrices.push();
                matrices.translate(abs.getX(), abs.getY(), abs.getZ());
                try {
                    brm.renderBlock(state, abs, mc.world, matrices, ghostVc, false, mc.world.getRandom());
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

    // ── 클립보드 붙여넣기 미리보기 ────────────────────────

    /**
     * 크로스헤어가 향하는 블록 위에 클립보드 크기만큼의 반투명 상자를 렌더링한다.
     * 실제 블록 데이터 없이 치수(W×H×D)만으로 영역을 시각화한다.
     */
    private static void renderPastePreview(WorldRenderContext context, EditorState f) {
        MinecraftClient mc = MinecraftClient.getInstance();
        BlockPos base = pasteAnchor();
        if (mc == null || base == null) return;

        MatrixStack matrices = context.matrixStack();
        if (matrices == null) return;
        Vec3d camPos = context.camera().getPos();

        int w = f.clipboardW, h = f.clipboardH, d = f.clipboardD;

        // Render wireframe bounding box (cyan/light-blue)
        renderPasteBox(matrices, camPos, base, w, h, d);
        // Render semi-transparent fill (light blue, very transparent)
        renderPasteFill(matrices, camPos, base, w, h, d);
    }

    /** Wireframe outline of the paste region (cyan). */
    private static void renderPasteBox(MatrixStack matrices, Vec3d cam,
                                        BlockPos base, int w, int h, int d) {
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.depthMask(false);
        try {
            RenderSystem.setShader(GameRenderer::getPositionColorProgram);
        } catch (Exception e) { RenderSystem.disableBlend(); return; }

        float x1 = base.getX(), y1 = base.getY(), z1 = base.getZ();
        float x2 = x1 + w, y2 = y1 + h, z2 = z1 + d;

        matrices.push();
        matrices.translate(-cam.x, -cam.y, -cam.z);
        Matrix4f m = matrices.peek().getPositionMatrix();

        try {
            Tessellator tess = Tessellator.getInstance();
            BufferBuilder bb = tess.begin(VertexFormat.DrawMode.DEBUG_LINES, VertexFormats.POSITION_COLOR);
            float r = PreviewPalette.R, g = PreviewPalette.G, b = PreviewPalette.B, a = PreviewPalette.A_GHOST;
            // 12 edges of the box
            // Bottom square
            bb.vertex(m,x1,y1,z1).color(r,g,b,a); bb.vertex(m,x2,y1,z1).color(r,g,b,a);
            bb.vertex(m,x2,y1,z1).color(r,g,b,a); bb.vertex(m,x2,y1,z2).color(r,g,b,a);
            bb.vertex(m,x2,y1,z2).color(r,g,b,a); bb.vertex(m,x1,y1,z2).color(r,g,b,a);
            bb.vertex(m,x1,y1,z2).color(r,g,b,a); bb.vertex(m,x1,y1,z1).color(r,g,b,a);
            // Top square
            bb.vertex(m,x1,y2,z1).color(r,g,b,a); bb.vertex(m,x2,y2,z1).color(r,g,b,a);
            bb.vertex(m,x2,y2,z1).color(r,g,b,a); bb.vertex(m,x2,y2,z2).color(r,g,b,a);
            bb.vertex(m,x2,y2,z2).color(r,g,b,a); bb.vertex(m,x1,y2,z2).color(r,g,b,a);
            bb.vertex(m,x1,y2,z2).color(r,g,b,a); bb.vertex(m,x1,y2,z1).color(r,g,b,a);
            // Vertical edges
            bb.vertex(m,x1,y1,z1).color(r,g,b,a); bb.vertex(m,x1,y2,z1).color(r,g,b,a);
            bb.vertex(m,x2,y1,z1).color(r,g,b,a); bb.vertex(m,x2,y2,z1).color(r,g,b,a);
            bb.vertex(m,x2,y1,z2).color(r,g,b,a); bb.vertex(m,x2,y2,z2).color(r,g,b,a);
            bb.vertex(m,x1,y1,z2).color(r,g,b,a); bb.vertex(m,x1,y2,z2).color(r,g,b,a);
            BufferRenderer.drawWithGlobalProgram(bb.end());
        } catch (Exception ignored) {}
        matrices.pop();
        RenderSystem.depthMask(true);
        RenderSystem.disableBlend();
    }

    /** Semi-transparent fill of the paste region (very light blue). */
    private static void renderPasteFill(MatrixStack matrices, Vec3d cam,
                                         BlockPos base, int w, int h, int d) {
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.depthMask(false);
        try {
            RenderSystem.setShader(GameRenderer::getPositionColorProgram);
        } catch (Exception e) { RenderSystem.disableBlend(); return; }

        float x1 = base.getX(), y1 = base.getY(), z1 = base.getZ();
        float x2 = x1 + w, y2 = y1 + h, z2 = z1 + d;

        matrices.push();
        matrices.translate(-cam.x, -cam.y, -cam.z);
        Matrix4f m = matrices.peek().getPositionMatrix();

        float r = PreviewPalette.R, g = PreviewPalette.G, b = PreviewPalette.B, a = PreviewPalette.A_FILL;
        try {
            Tessellator tess = Tessellator.getInstance();
            BufferBuilder bb = tess.begin(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_COLOR);
            // 6 faces
            bb.vertex(m,x1,y1,z1).color(r,g,b,a); bb.vertex(m,x1,y1,z2).color(r,g,b,a);
            bb.vertex(m,x2,y1,z2).color(r,g,b,a); bb.vertex(m,x2,y1,z1).color(r,g,b,a); // bottom
            bb.vertex(m,x1,y2,z1).color(r,g,b,a); bb.vertex(m,x2,y2,z1).color(r,g,b,a);
            bb.vertex(m,x2,y2,z2).color(r,g,b,a); bb.vertex(m,x1,y2,z2).color(r,g,b,a); // top
            bb.vertex(m,x1,y1,z1).color(r,g,b,a); bb.vertex(m,x2,y1,z1).color(r,g,b,a);
            bb.vertex(m,x2,y2,z1).color(r,g,b,a); bb.vertex(m,x1,y2,z1).color(r,g,b,a); // north
            bb.vertex(m,x1,y1,z2).color(r,g,b,a); bb.vertex(m,x1,y2,z2).color(r,g,b,a);
            bb.vertex(m,x2,y2,z2).color(r,g,b,a); bb.vertex(m,x2,y1,z2).color(r,g,b,a); // south
            bb.vertex(m,x1,y1,z1).color(r,g,b,a); bb.vertex(m,x1,y2,z1).color(r,g,b,a);
            bb.vertex(m,x1,y2,z2).color(r,g,b,a); bb.vertex(m,x1,y1,z2).color(r,g,b,a); // west
            bb.vertex(m,x2,y1,z1).color(r,g,b,a); bb.vertex(m,x2,y1,z2).color(r,g,b,a);
            bb.vertex(m,x2,y2,z2).color(r,g,b,a); bb.vertex(m,x2,y2,z1).color(r,g,b,a); // east
            BufferRenderer.drawWithGlobalProgram(bb.end());
        } catch (Exception ignored) {}
        matrices.pop();
        RenderSystem.depthMask(true);
        RenderSystem.disableBlend();
    }

    // ── 실제 블록 텍스처 렌더링 ───────────────────────────

    private static boolean tryRenderWithTexture(MinecraftClient mc,
                                                  MatrixStack matrices,
                                                  Vec3d camPos,
                                                  BlockPos center,
                                                  BlockPos[] positions,
                                                  EditorState f) {
        try {
            BlockRenderManager brm = mc.getBlockRenderManager();
            if (brm == null || mc.world == null) return false;

            // 재질 블록 상태 가져오기
            String matId = f.shapePreviewMaterial;
            BlockState state = Registries.BLOCK
                    .get(Identifier.of(matId))
                    .getDefaultState();

            // TRANSLUCENT 레이어로 버텍스 컨슈머 생성
            VertexConsumerProvider.Immediate immediate =
                    mc.getBufferBuilders().getEntityVertexConsumers();
            VertexConsumer rawVc = immediate.getBuffer(RenderLayer.getTranslucent());
            AlphaOverrideVertexConsumer ghostVc = new AlphaOverrideVertexConsumer(rawVc, 0.35f);

            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();

            matrices.push();
            matrices.translate(-camPos.x, -camPos.y, -camPos.z);

            for (BlockPos offset : positions) {
                BlockPos pos = center.add(offset);
                matrices.push();
                matrices.translate(pos.getX(), pos.getY(), pos.getZ());
                try {
                    brm.renderBlock(state, pos, mc.world, matrices,
                            ghostVc, false, mc.world.getRandom());
                } catch (Exception ignored) { /* 개별 블록 실패 무시 */ }
                matrices.pop();
            }

            matrices.pop();
            immediate.draw(RenderLayer.getTranslucent());
            RenderSystem.disableBlend();
            return true;

        } catch (Exception e) {
            return false;
        }
    }

    // ── 폴백: 색상 큐브 렌더링 ──────────────────────────

    private static void renderColoredCubes(MatrixStack matrices,
                                            Vec3d camPos,
                                            BlockPos center,
                                            BlockPos[] positions,
                                            EditorState f) {
        int colorInt = BlockColorHelper.getColor(f.shapePreviewMaterial);
        float r = ((colorInt >> 16) & 0xFF) / 255f;
        float g = ((colorInt >>  8) & 0xFF) / 255f;
        float b = (colorInt         & 0xFF) / 255f;
        float a = 0.28f;

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.depthMask(false);

        try {
            RenderSystem.setShader(GameRenderer::getPositionColorProgram);
        } catch (Exception e) {
            RenderSystem.disableBlend();
            return;
        }

        matrices.push();
        matrices.translate(-camPos.x, -camPos.y, -camPos.z);
        Matrix4f matrix = matrices.peek().getPositionMatrix();

        try {
            Tessellator tessellator = Tessellator.getInstance();
            BufferBuilder builder = tessellator.begin(
                    VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_COLOR);

            for (BlockPos offset : positions) {
                BlockPos pos = center.add(offset);
                renderBlock(builder, matrix, pos.getX(), pos.getY(), pos.getZ(), r, g, b, a);
            }

            BuiltBuffer built = builder.end();
            BufferRenderer.drawWithGlobalProgram(built);
        } catch (Exception ignored) {}

        matrices.pop();
        RenderSystem.depthMask(true);
        RenderSystem.disableBlend();
    }

    private static void renderBlock(BufferBuilder bb, Matrix4f m,
                                     int bx, int by, int bz,
                                     float r, float g, float bl, float a) {
        float x1 = bx, y1 = by, z1 = bz;
        float x2 = bx+1f, y2 = by+1f, z2 = bz+1f;
        // Bottom
        bb.vertex(m,x1,y1,z1).color(r,g,bl,a); bb.vertex(m,x1,y1,z2).color(r,g,bl,a);
        bb.vertex(m,x2,y1,z2).color(r,g,bl,a); bb.vertex(m,x2,y1,z1).color(r,g,bl,a);
        // Top
        bb.vertex(m,x1,y2,z1).color(r,g,bl,a); bb.vertex(m,x2,y2,z1).color(r,g,bl,a);
        bb.vertex(m,x2,y2,z2).color(r,g,bl,a); bb.vertex(m,x1,y2,z2).color(r,g,bl,a);
        // North/South
        bb.vertex(m,x2,y1,z1).color(r,g,bl,a*.85f); bb.vertex(m,x1,y1,z1).color(r,g,bl,a*.85f);
        bb.vertex(m,x1,y2,z1).color(r,g,bl,a*.85f); bb.vertex(m,x2,y2,z1).color(r,g,bl,a*.85f);
        bb.vertex(m,x1,y1,z2).color(r,g,bl,a*.85f); bb.vertex(m,x2,y1,z2).color(r,g,bl,a*.85f);
        bb.vertex(m,x2,y2,z2).color(r,g,bl,a*.85f); bb.vertex(m,x1,y2,z2).color(r,g,bl,a*.85f);
        // West/East
        bb.vertex(m,x1,y1,z1).color(r,g,bl,a*.75f); bb.vertex(m,x1,y2,z1).color(r,g,bl,a*.75f);
        bb.vertex(m,x1,y2,z2).color(r,g,bl,a*.75f); bb.vertex(m,x1,y1,z2).color(r,g,bl,a*.75f);
        bb.vertex(m,x2,y1,z2).color(r,g,bl,a*.75f); bb.vertex(m,x2,y2,z2).color(r,g,bl,a*.75f);
        bb.vertex(m,x2,y2,z1).color(r,g,bl,a*.75f); bb.vertex(m,x2,y1,z1).color(r,g,bl,a*.75f);
    }

    // ── Selection Pos 지정 미리보기 렌더링 (AXIOM 스타일) ─────────────
    /**
     * 크로스헤어가 향하는 블록 위에 단일 반투명 큐브를 그린다.
     * Pos1 = 빨강, Pos2 = 파랑으로 색상 구분하여 어느 지점을 지정 중인지 시각화한다.
     */
    private static void renderSelectionPosPreview(WorldRenderContext context, EditorState f) {
        MinecraftClient mc = MinecraftClient.getInstance();
        BlockHitResult bhr = dev.buildpali.gui.platform.fabric.v1_21_1.client.input.ViewportRaycastManager.previewHit();
        if (mc == null || bhr == null) return;
        if (bhr.getType() != net.minecraft.util.hit.HitResult.Type.BLOCK) return;
        BlockPos target = bhr.getBlockPos();

        MatrixStack matrices = context.matrixStack();
        if (matrices == null) return;
        Vec3d camPos = context.camera().getPos();

        // Pos1 = 빨강, Pos2 = 파랑
        float r = PreviewPalette.R, g = PreviewPalette.G, b = PreviewPalette.B;
        float a = PreviewPalette.A_GHOST;

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.depthMask(false);

        try {
            RenderSystem.setShader(GameRenderer::getPositionColorProgram);
        } catch (Exception e) {
            RenderSystem.disableBlend();
            return;
        }

        matrices.push();
        matrices.translate(-camPos.x, -camPos.y, -camPos.z);
        Matrix4f matrix = matrices.peek().getPositionMatrix();

        try {
            Tessellator tess = Tessellator.getInstance();
            BufferBuilder bb = tess.begin(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_COLOR);
            renderBlock(bb, matrix, target.getX(), target.getY(), target.getZ(), r, g, b, a);
            BuiltBuffer built = bb.end();
            BufferRenderer.drawWithGlobalProgram(built);
        } catch (Exception ignored) {}

        matrices.pop();
        RenderSystem.depthMask(true);
        RenderSystem.disableBlend();
    }

    // ── Generate 트리 배치 미리보기 렌더링 (AXIOM 스타일) ─────────────
    /**
     * 트리 종류별 실루엣을 크로스헤어 대상 블록 바로 위에 렌더한다.
     * <p>
     * ⚠ 서버측 {@code WorldEditCommands.placeTree} 와 <b>완전히 동일한 코드</b>
     * ({@link dev.buildpali.core.logic.generator.tree.TreeShapeGenerator}) 를 호출한다.
     * 위치+타입 기반 결정적 시드로 같은 위치·같은 타입 → 항상 같은 나무이므로
     * 프리뷰가 실제 배치 결과와 <b>수학적으로 100% 일치</b>한다.
     * <p>
     * vanilla 트리 대비: 형태의 다양성은 낮지만 예측 가능한 프리뷰가 가능.
     * 캐노피=초록, 기둥=갈색 반투명 큐브.
     */
    private static void renderTreePreview(WorldRenderContext context, EditorState f) {
        MinecraftClient mc = MinecraftClient.getInstance();
        BlockHitResult bhr = dev.buildpali.gui.platform.fabric.v1_21_1.client.input.ViewportRaycastManager.previewHit();
        if (mc == null || bhr == null) return;
        if (bhr.getType() != net.minecraft.util.hit.HitResult.Type.BLOCK) return;

        // 트리 밑동 = 크로스헤어 블록 바로 위 (서버가 base 로 사용하는 좌표)
        BlockPos base = bhr.getBlockPos().up();
        // 서버와 동일한 공유 알고리즘 호출 → 결과 100% 일치 보장 (salt 포함)
        dev.buildpali.core.logic.generator.tree.TreeShapeGenerator.Type type =
                dev.buildpali.core.logic.generator.tree.TreeShapeGenerator.Type.from(f.treePlantType);
        dev.buildpali.core.logic.generator.tree.TreeShapeGenerator.Shape shape =
                dev.buildpali.core.logic.generator.tree.TreeShapeGenerator.generate(
                        type, base.getX(), base.getY(), base.getZ(), f.treePlantSalt);

        MatrixStack matrices = context.matrixStack();
        if (matrices == null) return;
        Vec3d camPos = context.camera().getPos();

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.depthMask(false);

        try {
            RenderSystem.setShader(GameRenderer::getPositionColorProgram);
        } catch (Exception e) {
            RenderSystem.disableBlend();
            return;
        }

        matrices.push();
        matrices.translate(-camPos.x, -camPos.y, -camPos.z);
        Matrix4f matrix = matrices.peek().getPositionMatrix();

        try {
            Tessellator tess = Tessellator.getInstance();
            BufferBuilder bb = tess.begin(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_COLOR);

            // 기둥 — 서버가 log 를 놓을 정확한 좌표 (통일 액센트)
            for (int[] p : shape.trunk) {
                renderBlock(bb, matrix, p[0], p[1], p[2],
                        PreviewPalette.R, PreviewPalette.G, PreviewPalette.B, PreviewPalette.A_GHOST);
            }
            // 캐노피 — 서버가 leaf 를 놓을 정확한 좌표
            for (int[] p : shape.leaves) {
                renderBlock(bb, matrix, p[0], p[1], p[2],
                        PreviewPalette.R, PreviewPalette.G, PreviewPalette.B, PreviewPalette.A_FILL + 0.10f);
            }

            BuiltBuffer built = bb.end();
            BufferRenderer.drawWithGlobalProgram(built);
        } catch (Exception ignored) {}

        matrices.pop();
        RenderSystem.depthMask(true);
        RenderSystem.disableBlend();
    }
}


