package dev.buildpali.gui.platform.fabric.v1_21_1.client.input;

import dev.buildpali.gui.integration.CommandBuilder;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.layout.ViewportBounds;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;

/**
 * AXIOM 스타일 활성 도구 실행 핸들러 (ActiveToolExecutionHandler)
 * 책임: 패널 외부 중앙 뷰포트 좌클릭 시 활성 도구(Replace, Pattern, Brush, Shape 등) 실행 및 커맨드 발송
 */
public final class ActiveToolExecutionHandler {

    private final MinecraftClient client;

    public ActiveToolExecutionHandler(MinecraftClient client) {
        this.client = client;
    }

    public boolean handleActiveToolClick(double mouseX, double mouseY, ViewportBounds viewport) {
        EditorState state = EditorState.get();

        if (state.activeTool == null || state.activeTool.isBlank()) return false;
        if (client == null || client.currentScreen == null) return false;

        // 중앙 뷰포트 영역인지 확인 (패널이 없는 중간 영역)
        if (!isInCenterArea(mouseX, mouseY, viewport.x, viewport.y, viewport.width, viewport.height)) return false;

        switch (state.activeTool) {
            case "left_replace":
                if (state.leftReplaceFrom == null || state.leftReplaceFrom.isBlank()
                    || state.leftReplaceTo == null || state.leftReplaceTo.isBlank()) {
                    return false;
                }
                CommandBuilder.sendReplaceCommand(state.leftReplaceFrom, state.leftReplaceTo);
                return true;

            case "left_pattern":
                if (state.leftPatternExpr == null || state.leftPatternExpr.isBlank()) return false;
                CommandBuilder.sendPatternSetCommand(state.leftPatternExpr);
                return true;

            case "left_brush": {
                // WorldEdit 브러시 시스템으로 라우팅: 바인딩된 GUI 브러시를 히트 지점에 트리거.
                // (GUI arm 시 /bp brush gui ... 로 바인딩됨)
                BlockHitResult bhr = ViewportRaycastManager.getCurrentHit();
                if (bhr == null || bhr.getType() == HitResult.Type.MISS) {
                    if (client.crosshairTarget instanceof BlockHitResult fb) bhr = fb;
                }
                if (bhr == null || bhr.getType() == HitResult.Type.MISS) return false;
                BlockPos p = bhr.getBlockPos(); // 히트 블록 = 브러시 중심 (WE 방식)
                CommandBuilder.sendCommand("brush apply " + p.getX() + " " + p.getY() + " " + p.getZ());
                state.tryConsumeDragPaint(p.asLong());
                return true;
            }

            case "shape": {
                if (!state.shapePreviewActive) return false;
                BlockHitResult bhr = ViewportRaycastManager.getCurrentHit();
                if (bhr == null || bhr.getType() == HitResult.Type.MISS) {
                    if (client.crosshairTarget instanceof BlockHitResult fallback) bhr = fallback;
                }
                if (bhr == null || bhr.getType() == HitResult.Type.MISS) return false;

                BlockPos pos = bhr.getBlockPos().offset(bhr.getSide());
                CommandBuilder.placeShapeAtPos(
                    state.shapePreviewType,
                    state.shapePreviewMaterial,
                    state.shapePreviewRadius,
                    state.shapePreviewHeight,
                    pos.getX(), pos.getY(), pos.getZ()
                );
                // 스트로크 시작점을 드래그 스로틀에 등록 → 첫 드래그 프레임에서 중복 적용 방지
                state.tryConsumeDragPaint(pos.asLong());
                return true;
            }

            case "sel_pos1": {
                BlockHitResult bhr = ViewportRaycastManager.getCurrentHit();
                if (bhr != null && bhr.getType() != HitResult.Type.MISS) {
                    state.updatePos1(bhr.getBlockPos());
                    state.deactivateSelectionPosTool();
                    return true;
                }
                return false;
            }

            case "sel_pos2": {
                BlockHitResult bhr = ViewportRaycastManager.getCurrentHit();
                if (bhr != null && bhr.getType() != HitResult.Type.MISS) {
                    state.updatePos2(bhr.getBlockPos());
                    state.deactivateSelectionPosTool();
                    return true;
                }
                return false;
            }

            default:
                return false;
        }
    }

    /**
     * AXIOM 스타일 좌드래그 연속 적용. 도구가 arm 되어 있고 커서가 뷰포트 위이며
     * 타겟 블록이 바뀌었을 때(+ 최소 간격) 명령을 재발송한다.
     *
     * @return true 이면 드래그 이벤트를 소비 (카메라 회전으로 넘기지 않음)
     */
    public boolean handleActiveToolDrag(double mouseX, double mouseY, ViewportBounds viewport) {
        EditorState state = EditorState.get();
        if (!state.isDragPaintTool()) return false;
        if (client == null || client.currentScreen == null) return false;
        if (!isInCenterArea(mouseX, mouseY, viewport.x, viewport.y, viewport.width, viewport.height)) return false;

        BlockHitResult bhr = ViewportRaycastManager.getCurrentHit();
        if (bhr == null || bhr.getType() == HitResult.Type.MISS) {
            if (client.crosshairTarget instanceof BlockHitResult fallback) bhr = fallback;
        }
        if (bhr == null || bhr.getType() == HitResult.Type.MISS) {
            // 히트가 없어도 드래그는 도구가 소비 (허공을 긁어도 카메라가 돌지 않도록)
            return true;
        }

        BlockPos hit = bhr.getBlockPos();
        BlockPos adj = hit.offset(bhr.getSide());
        switch (state.activeTool) {
            case "shape": {
                if (!state.shapePreviewActive) return true;
                if (state.tryConsumeDragPaint(adj.asLong())) {
                    CommandBuilder.placeShapeAtPos(
                        state.shapePreviewType,
                        state.shapePreviewMaterial,
                        state.shapePreviewRadius,
                        state.shapePreviewHeight,
                        adj.getX(), adj.getY(), adj.getZ()
                    );
                }
                return true;
            }
            case "left_brush": {
                // WE 브러시 시스템으로 라우팅 — 히트 블록을 브러시 중심으로.
                if (state.tryConsumeDragPaint(hit.asLong())) {
                    CommandBuilder.sendCommand("brush apply " + hit.getX() + " " + hit.getY() + " " + hit.getZ());
                }
                return true;
            }
            default:
                return false;
        }
    }

    private boolean isInCenterArea(double mouseX, double mouseY, int centerX, int centerY,
                                   int centerWidth, int centerHeight) {
        return mouseX >= centerX && mouseX < centerX + centerWidth &&
               mouseY >= centerY && mouseY < centerY + centerHeight;
    }
}
