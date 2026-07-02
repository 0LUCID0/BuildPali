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
     * 트리 종류별 실루엣을 크로스헤어 대상 블록 바로 위에 렌더한다.
     * <p>
     * ⚠ 서버측 {@code WorldEditCommands.placeTree}(oak/birch/spruce/jungle/acacia/
     * dark_oak/cherry/bamboo) 알고리즘과 <b>블록 단위로 완전히 일치</b>한다.
     * 캐노피=초록, 기둥=갈색 반투명 큐브. 서버는 확률 요소가 없으므로 프리뷰가
     * 실제 결과와 100% 동일하다 (bamboo 만 높이가 8-14 랜덤 → 프리뷰는 평균 11 표시).
     * <p>
     * 서버가 지원하지 않는 타입(mangrove/azalea/big_oak/mega_spruce/mega_jungle 등)은
     * 서버의 default 브랜치를 따라 oak 실루엣으로 폴백한다.
     */
    private static void renderTreePreview(WorldRenderContext context, EditorState f) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc == null || mc.crosshairTarget == null) return;
        if (!(mc.crosshairTarget instanceof BlockHitResult bhr)) return;
        if (bhr.getType() != net.minecraft.util.hit.HitResult.Type.BLOCK) return;

        // 트리 밑동 = 크로스헤어 블록 바로 위 (서버가 base 로 사용하는 좌표)
        BlockPos base = bhr.getBlockPos().up();
        java.util.List<int[]> trunkPositions = new java.util.ArrayList<>();
        java.util.List<int[]> leafPositions  = new java.util.ArrayList<>();
        buildTreeSilhouette(f.treePlantType, base.getX(), base.getY(), base.getZ(),
                trunkPositions, leafPositions);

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

            // 기둥 (갈색 반투명)
            float tr = 0.45f, tg = 0.30f, tb = 0.15f, ta = 0.55f;
            for (int[] p : trunkPositions) {
                renderBlock(bb, matrix, p[0], p[1], p[2], tr, tg, tb, ta);
            }

            // 캐노피 (초록 반투명) — 서버의 정확한 leaf 좌표 그대로
            float lr = 0.20f, lg = 0.70f, lb = 0.20f, la = 0.40f;
            for (int[] p : leafPositions) {
                renderBlock(bb, matrix, p[0], p[1], p[2], lr, lg, lb, la);
            }

            BuiltBuffer built = bb.end();
            BufferRenderer.drawWithGlobalProgram(built);
        } catch (Exception ignored) {}

        matrices.pop();
        RenderSystem.depthMask(true);
        RenderSystem.disableBlend();
    }

    /**
     * 서버측 {@code WorldEditCommands.placeTree} 와 동일한 알고리즘으로 실루엣 좌표를 채운다.
     * 서버 코드가 바뀌면 이 메서드도 동기화해야 한다.
     */
    private static void buildTreeSilhouette(String type, int bx, int by, int bz,
            java.util.List<int[]> trunk, java.util.List<int[]> leaf) {
        if (type == null) type = "oak";
        // 서버 executeTree() 의 타입별 높이 (WorldEditCommands.java:1372-1392)
        switch (type.toLowerCase()) {
            case "birch":    buildThinTreeSilhouette(trunk, leaf, bx, by, bz, /*h*/6, /*canopyR*/2); break;
            case "spruce":   buildSpruceSilhouette (trunk, leaf, bx, by, bz, /*h*/9);                break;
            case "jungle":   buildJungleSilhouette (trunk, leaf, bx, by, bz, /*h*/12);               break;
            case "acacia":   buildAcaciaSilhouette (trunk, leaf, bx, by, bz, /*h*/5);                break;
            case "dark_oak": buildDarkOakSilhouette(trunk, leaf, bx, by, bz, /*h*/6);                break;
            case "cherry":   buildOakSilhouette    (trunk, leaf, bx, by, bz, /*h*/5); break; // 서버: cherry 는 oak 형태
            case "bamboo":   buildBambooSilhouette (trunk,        bx, by, bz, /*avg*/11); break; // 서버: 8-14 랜덤 → 평균
            // 서버 default: oak 형태 (mangrove/azalea/big_oak/mega_* 등 폴백)
            default:         buildOakSilhouette    (trunk, leaf, bx, by, bz, /*h*/5);                break;
        }
    }

    /** Oak: rounded canopy — WorldEditCommands.placeOakTree 1:1. */
    private static void buildOakSilhouette(java.util.List<int[]> trunk, java.util.List<int[]> leaf,
            int bx, int by, int bz, int h) {
        for (int y = 0; y < h; y++) trunk.add(new int[]{bx, by + y, bz});
        int top = by + h;
        int[][] layers = {{2,0},{2,1},{1,2},{0,2}};
        for (int[] ld : layers) {
            int r = ld[0], dy = ld[1];
            for (int dx = -r; dx <= r; dx++)
                for (int dz = -r; dz <= r; dz++)
                    if (dx*dx + dz*dz <= r*r + 1)
                        leaf.add(new int[]{bx + dx, top + dy - 1, bz + dz});
        }
    }

    /** Birch / thin: narrow canopy — WorldEditCommands.placeThinTree 1:1. */
    private static void buildThinTreeSilhouette(java.util.List<int[]> trunk, java.util.List<int[]> leaf,
            int bx, int by, int bz, int h, int canopyR) {
        for (int y = 0; y < h; y++) trunk.add(new int[]{bx, by + y, bz});
        int top = by + h;
        for (int dy = -1; dy <= 1; dy++) {
            int r = (dy == 0) ? canopyR : canopyR - 1;
            for (int dx = -r; dx <= r; dx++)
                for (int dz = -r; dz <= r; dz++)
                    if (dx*dx + dz*dz <= r*r + 1)
                        leaf.add(new int[]{bx + dx, top + dy, bz + dz});
        }
    }

    /** Spruce: conical layered canopy — WorldEditCommands.placeSpruceTree 1:1. */
    private static void buildSpruceSilhouette(java.util.List<int[]> trunk, java.util.List<int[]> leaf,
            int bx, int by, int bz, int h) {
        for (int y = 0; y < h; y++) trunk.add(new int[]{bx, by + y, bz});
        int top = by + h;
        int[] radii = {0, 1, 2, 2, 1, 2, 3};
        for (int i = 0; i < radii.length && i <= h; i++) {
            int r = radii[i];
            int ly = top - i;
            for (int dx = -r; dx <= r; dx++)
                for (int dz = -r; dz <= r; dz++)
                    if (dx*dx + dz*dz <= r*r + 1)
                        leaf.add(new int[]{bx + dx, ly, bz + dz});
        }
    }

    /** Jungle: 2×2 trunk, ellipsoid canopy — WorldEditCommands.placeJungleTree 1:1. */
    private static void buildJungleSilhouette(java.util.List<int[]> trunk, java.util.List<int[]> leaf,
            int bx, int by, int bz, int h) {
        for (int y = 0; y < h; y++) {
            trunk.add(new int[]{bx,     by + y, bz});
            trunk.add(new int[]{bx + 1, by + y, bz});
            trunk.add(new int[]{bx,     by + y, bz + 1});
            trunk.add(new int[]{bx + 1, by + y, bz + 1});
        }
        int top = by + h;
        int r = 4;
        for (int dx = -r; dx <= r; dx++)
            for (int dy = -2; dy <= 2; dy++)
                for (int dz = -r; dz <= r; dz++)
                    if (dx*dx + (dy*2)*(dy*2) + dz*dz <= r*r*2)
                        leaf.add(new int[]{bx + dx, top + dy, bz + dz});
    }

    /** Acacia: forked trunk, flat canopy — WorldEditCommands.placeAcaciaTree 1:1. */
    private static void buildAcaciaSilhouette(java.util.List<int[]> trunk, java.util.List<int[]> leaf,
            int bx, int by, int bz, int h) {
        for (int y = 0; y < h - 1; y++) trunk.add(new int[]{bx, by + y, bz});
        int fy = by + h - 1;
        int[][] forks = {{1,0},{-1,0},{0,1},{0,-1}};
        for (int[] fArr : forks) {
            trunk.add(new int[]{bx + fArr[0], fy,     bz + fArr[1]});
            trunk.add(new int[]{bx + fArr[0], fy + 1, bz + fArr[1]});
            int cx2 = bx + fArr[0] * 2, cz2 = bz + fArr[1] * 2;
            for (int dx = -1; dx <= 1; dx++)
                for (int dz = -1; dz <= 1; dz++)
                    leaf.add(new int[]{cx2 + dx, fy + 2, cz2 + dz});
        }
    }

    /** Dark oak: 2×2 trunk, diamond flat canopy — WorldEditCommands.placeDarkOakTree 1:1. */
    private static void buildDarkOakSilhouette(java.util.List<int[]> trunk, java.util.List<int[]> leaf,
            int bx, int by, int bz, int h) {
        for (int y = 0; y < h; y++) {
            trunk.add(new int[]{bx,     by + y, bz});
            trunk.add(new int[]{bx + 1, by + y, bz});
            trunk.add(new int[]{bx,     by + y, bz + 1});
            trunk.add(new int[]{bx + 1, by + y, bz + 1});
        }
        int top = by + h;
        for (int dx = -3; dx <= 4; dx++)
            for (int dz = -3; dz <= 4; dz++)
                for (int dy = 0; dy <= 1; dy++)
                    if (Math.abs(dx) + Math.abs(dz) <= 5)
                        leaf.add(new int[]{bx + dx, top + dy, bz + dz});
    }

    /** Bamboo: single vertical column — WorldEditCommands.executeBamboo 1:1 (평균 높이). */
    private static void buildBambooSilhouette(java.util.List<int[]> trunk,
            int bx, int by, int bz, int h) {
        for (int y = 0; y < h; y++) trunk.add(new int[]{bx, by + y, bz});
    }
}

