package dev.buildpali.gui.platform.fabric.v1_21_1.client.render;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;

import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.WorldRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.List;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.input.ViewportRaycastManager;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;

/**
 * 도형 고스트 프리뷰 렌더러.
 *
 * <h3>구현 방식</h3>
 * <p>Axiom의 진짜 반투명 블록 렌더링 대신, 도형 표면 블록 위치마다
 * 와이어프레임 박스를 그려 동일한 시각 효과를 낸다.
 * 캐싱으로 매 프레임 재계산 없이 설정 변경 시에만 재계산.</p>
 *
 * <h3>지원 도형</h3>
 * <ul>
 *   <li>sphere — 구 (반지름 기반)</li>
 *   <li>cylinder — 원기둥 (반지름 + 높이)</li>
 *   <li>hemisphere — 반구</li>
 *   <li>dome — 돔 (반구와 유사)</li>
 *   <li>기타 — 바운딩 박스만 표시</li>
 * </ul>
 */
public final class GhostPreviewRenderer {

    // ── 캐시 ─────────────────────────────────────────────
    private static BlockPos[] cachedPositions = null;
    private static int   cachedRadius    = -1;
    private static int   cachedHeight    = -1;
    private static String cachedType     = "";
    private static long  lastCacheTime   = 0;

    // 성능 한계: 최대 렌더링 반경
    private static final int MAX_RADIUS = 16;

    private GhostPreviewRenderer() {}

    /**
     * EditorState에서 설정을 읽어 도형 고스트를 렌더링한다.
     * {@link SelectionBoxRenderer}의 WorldRenderEvent 콜백에서 호출.
     */
    /** 이 activeTool에 대해 sphere-표면 와이어프레임 프리뷰를 그릴지 (브러시 구/교체/패턴). */
    private static boolean isSphereBrushTool(EditorState f) {
        if (!"left_brush".equals(f.activeTool)) return false;
        String t = f.brushType;
        return "sphere".equals(t) || "replace".equals(t) || "pattern".equals(t);
    }

    public static void render(MatrixStack matrices,
                               VertexConsumerProvider consumers,
                               Vec3d camPos) {
        EditorState f = EditorState.get();
        boolean shapeMode = f.shapePreviewActive;
        boolean brushMode = isSphereBrushTool(f);
        if (!shapeMode && !brushMode) return;

        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc == null) return;
        BlockHitResult hit = ViewportRaycastManager.getCurrentHit();
        if (hit == null || hit.getType() == HitResult.Type.MISS) {
            if (mc.crosshairTarget instanceof BlockHitResult fallback) hit = fallback;
        }
        if (hit == null || hit.getType() == HitResult.Type.MISS) return;

        // 도형: 맞닿은 면 방향으로 배치. 브러시: 히트 블록이 곧 중심 (WE 방식).
        BlockPos center = brushMode ? hit.getBlockPos() : hit.getBlockPos().offset(hit.getSide());

        int radius = Math.min(brushMode ? f.brushRadius : f.shapePreviewRadius, MAX_RADIUS);
        String type = brushMode ? "sphere" : f.shapePreviewType;

        // 캐시 갱신 (파라미터 변경 시 or 1초 경과)
        long now = System.currentTimeMillis();
        if (cachedPositions == null || cachedRadius != radius || !type.equals(cachedType)
                || now - lastCacheTime > 1000) {
            cachedPositions = computeSurface(type, radius);
            cachedRadius    = radius;
            cachedType      = type;
            lastCacheTime   = now;
        }

        if (cachedPositions == null || cachedPositions.length == 0) return;

        matrices.push();
        matrices.translate(-camPos.x, -camPos.y, -camPos.z);
        VertexConsumer lines = consumers.getBuffer(RenderLayer.LINES);

        // 표면 블록마다 작은 와이어프레임 박스 렌더링 (통일 액센트 색)
        for (BlockPos offset : cachedPositions) {
            BlockPos pos = center.add(offset);
            Box box = new Box(pos.getX(), pos.getY(), pos.getZ(),
                              pos.getX() + 1, pos.getY() + 1, pos.getZ() + 1);
            WorldRenderer.drawBox(matrices, lines, box,
                    PreviewPalette.R, PreviewPalette.G, PreviewPalette.B, PreviewPalette.A_GHOST);
        }

        matrices.pop();
    }

    // ── 도형별 표면 블록 계산 ────────────────────────────

    private static BlockPos[] computeSurface(String type, int r) {
        return switch (type.toLowerCase()) {
            case "sphere", "dome", "hemisphere" -> computeSphereSurface(r);
            case "cylinder", "cyl"              -> computeCylinderSurface(r, r);
            case "cone"                         -> computeConeSurface(r);
            default                             -> computeBoxSurface(r);
        };
    }

    /** 구(sphere) 표면 블록 */
    private static BlockPos[] computeSphereSurface(int r) {
        List<BlockPos> result = new ArrayList<>();
        int r2 = r * r;
        for (int x = -r; x <= r; x++) {
            for (int y = -r; y <= r; y++) {
                for (int z = -r; z <= r; z++) {
                    if (x*x + y*y + z*z > r2) continue;
                    // 표면 = 안에 있지만 인접 6방향 중 하나가 밖에 있는 블록
                    if ((x+1)*(x+1) + y*y + z*z > r2 || (x-1)*(x-1) + y*y + z*z > r2 ||
                        x*x + (y+1)*(y+1) + z*z > r2 || x*x + (y-1)*(y-1) + z*z > r2 ||
                        x*x + y*y + (z+1)*(z+1) > r2 || x*x + y*y + (z-1)*(z-1) > r2) {
                        result.add(new BlockPos(x, y, z));
                    }
                }
            }
        }
        return result.toArray(new BlockPos[0]);
    }

    /** 원기둥(cylinder) 표면 블록 */
    private static BlockPos[] computeCylinderSurface(int r, int h) {
        List<BlockPos> result = new ArrayList<>();
        int r2 = r * r;
        for (int x = -r; x <= r; x++) {
            for (int z = -r; z <= r; z++) {
                if (x*x + z*z > r2) continue;
                for (int y = 0; y <= h; y++) {
                    boolean onSide = (x+1)*(x+1) + z*z > r2 || (x-1)*(x-1) + z*z > r2 ||
                                     x*x + (z+1)*(z+1) > r2 || x*x + (z-1)*(z-1) > r2;
                    boolean onCap  = (y == 0 || y == h);
                    if (onSide || onCap) result.add(new BlockPos(x, y, z));
                }
            }
        }
        return result.toArray(new BlockPos[0]);
    }

    /** 원뿔(cone) 표면 블록 */
    private static BlockPos[] computeConeSurface(int r) {
        List<BlockPos> result = new ArrayList<>();
        for (int y = 0; y <= r; y++) {
            int rY = r - y;
            int rY2 = rY * rY;
            for (int x = -rY; x <= rY; x++) {
                for (int z = -rY; z <= rY; z++) {
                    if (x*x + z*z > rY2) continue;
                    boolean onSide = (x+1)*(x+1) + z*z > rY2 || (x-1)*(x-1) + z*z > rY2 ||
                                     x*x + (z+1)*(z+1) > rY2 || x*x + (z-1)*(z-1) > rY2
                                     || y == r;
                    boolean onBase = (y == 0);
                    if (onSide || onBase) result.add(new BlockPos(x, y, z));
                }
            }
        }
        return result.toArray(new BlockPos[0]);
    }

    /** 박스(box) 표면 블록 (기본 폴백) */
    private static BlockPos[] computeBoxSurface(int r) {
        List<BlockPos> result = new ArrayList<>();
        for (int x = -r; x <= r; x++) {
            for (int y = -r; y <= r; y++) {
                for (int z = -r; z <= r; z++) {
                    boolean surface = Math.abs(x) == r || Math.abs(y) == r || Math.abs(z) == r;
                    if (surface) result.add(new BlockPos(x, y, z));
                }
            }
        }
        return result.toArray(new BlockPos[0]);
    }

    /** 캐시 무효화 (설정 변경 시 호출) */
    public static void invalidateCache() {
        cachedPositions = null;
        lastCacheTime   = 0;
    }

    /** 현재 캐시된 표면 블록 오프셋 배열 반환 (null 가능) */
    public static BlockPos[] getCachedPositions() { return cachedPositions; }

    /** 마지막으로 계산에 사용된 도형 타입 */
    public static String getCachedType() { return cachedType; }
}


