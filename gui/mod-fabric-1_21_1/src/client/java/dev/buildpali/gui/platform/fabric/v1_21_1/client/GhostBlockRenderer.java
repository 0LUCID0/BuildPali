package dev.buildpali.gui.platform.fabric.v1_21_1.client;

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

    private static void render(WorldRenderContext context) {
        EditorState f = EditorState.get();

        // ── 도형 미리보기 ��─
        if (f.shapePreviewActive) {
            BlockPos[] positions = GhostPreviewRenderer.getCachedPositions();
            if (positions != null && positions.length > 0) {
                renderShapePreview(context, positions, f);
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
    }

    /** 기존 도형 미리보기 렌더링 (리팩토링). */
    private static void renderShapePreview(WorldRenderContext context, BlockPos[] positions, EditorState f) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc == null || mc.crosshairTarget == null) return;
        if (!(mc.crosshairTarget instanceof BlockHitResult blockHit)) return;
        BlockPos center = blockHit.getBlockPos();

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
        if (mc == null || mc.world == null || mc.crosshairTarget == null) return false;
        if (!(mc.crosshairTarget instanceof BlockHitResult bhr)) return false;
        BlockPos paste = bhr.getBlockPos().up();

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
        if (mc == null || mc.crosshairTarget == null) return;
        if (!(mc.crosshairTarget instanceof BlockHitResult blockHit)) return;
        BlockPos base = blockHit.getBlockPos().up(); // paste on top of targeted block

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
            float r = 0.2f, g = 0.8f, b = 1.0f, a = 0.9f;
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

        float r = 0.2f, g = 0.8f, b = 1.0f, a = 0.08f;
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
        if (mc == null || mc.crosshairTarget == null) return;
        if (!(mc.crosshairTarget instanceof BlockHitResult bhr)) return;
        if (bhr.getType() != net.minecraft.util.hit.HitResult.Type.BLOCK) return;
        BlockPos target = bhr.getBlockPos();

        MatrixStack matrices = context.matrixStack();
        if (matrices == null) return;
        Vec3d camPos = context.camera().getPos();

        // Pos1 = 빨강, Pos2 = 파랑
        float r, g, b;
        if (f.selectionPosToolIndex == 2) { r = 0.3f; g = 0.5f; b = 1.0f; }
        else                              { r = 1.0f; g = 0.3f; b = 0.3f; }
        float a = 0.45f;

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
     * 트리 종류별 대략적인 실루엣을 크로스헤어 대상 블록 바로 위에 렌더한다.
     * 각 종류는 {@code (trunkH, canopyR, canopyH)} 로 정의된 기둥+캐노피 형태.
     * 기둥은 갈색 반투명 큐브, 캐노피는 초록 반투명 구 근사 큐브들.
     */
    private static void renderTreePreview(WorldRenderContext context, EditorState f) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc == null || mc.crosshairTarget == null) return;
        if (!(mc.crosshairTarget instanceof BlockHitResult bhr)) return;
        if (bhr.getType() != net.minecraft.util.hit.HitResult.Type.BLOCK) return;

        // 트리 밑동 = 크로스헤어 블록 바로 위
        BlockPos base = bhr.getBlockPos().up();
        int[] shape = treeShape(f.treePlantType); // {trunkH, canopyR, canopyH}
        int trunkH  = shape[0];
        int canopyR = shape[1];
        int canopyH = shape[2];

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

            // 기둥 (갈색) — trunkH 만큼 세로로
            float tr = 0.45f, tg = 0.30f, tb = 0.15f, ta = 0.55f;
            for (int dy = 0; dy < trunkH; dy++) {
                renderBlock(bb, matrix,
                    base.getX(), base.getY() + dy, base.getZ(),
                    tr, tg, tb, ta);
            }

            // 캐노피 (초록) — canopyR 반경의 대략적인 구 근사, trunkH 상단 근처에 배치
            if (canopyR > 0 && canopyH > 0) {
                float lr = 0.20f, lg = 0.70f, lb = 0.20f, la = 0.40f;
                int centerY = base.getY() + trunkH - 1; // 캐노피 중심 = 기둥 최상단
                for (int dy = -canopyH / 2; dy <= canopyH; dy++) {
                    // 아래로 갈수록 살짝 넓어지도록 원뿔 근사도 지원 (spruce 등)
                    int layerR = (dy < 0) ? Math.max(1, canopyR - 1) : canopyR;
                    double lr2 = (double) layerR * layerR;
                    for (int dx = -layerR; dx <= layerR; dx++) {
                        for (int dz = -layerR; dz <= layerR; dz++) {
                            if ((double) dx * dx + (double) dz * dz > lr2) continue;
                            renderBlock(bb, matrix,
                                base.getX() + dx, centerY + dy, base.getZ() + dz,
                                lr, lg, lb, la);
                        }
                    }
                }
            }

            BuiltBuffer built = bb.end();
            BufferRenderer.drawWithGlobalProgram(built);
        } catch (Exception ignored) {}

        matrices.pop();
        RenderSystem.depthMask(true);
        RenderSystem.disableBlend();
    }

    /** 트리 종류 → {@code {trunkH, canopyR, canopyH}} 실루엣 상수. */
    private static int[] treeShape(String type) {
        if (type == null) type = "oak";
        return switch (type) {
            case "oak"      -> new int[]{5, 2, 3};
            case "birch"    -> new int[]{6, 2, 3};
            case "spruce"   -> new int[]{7, 2, 5}; // 원뿔형 (canopyH 큼)
            case "jungle"   -> new int[]{8, 3, 4};
            case "acacia"   -> new int[]{5, 3, 1}; // 넓적
            case "dark_oak" -> new int[]{6, 3, 3};
            case "bamboo"   -> new int[]{7, 0, 0}; // 얇음, 캐노피 없음
            case "mushroom" -> new int[]{3, 3, 1}; // 갓 형태
            default         -> new int[]{5, 2, 3};
        };
    }
}

