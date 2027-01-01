package dev.buildpali.gui.platform.fabric.v1_21_1.client.input;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.tool.LastToolEdit;
import dev.buildpali.gui.integration.GuiEditorPackets;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.common.layout.ViewportBounds;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import dev.buildpali.gui.integration.ClipboardCommandHelper;
import net.minecraft.text.Text;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.GuiText;
import dev.buildpali.gui.integration.CommandContextHelper;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.render.MazePreview;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.tool.FeatureToolLogic;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.tool.GradientToolLogic;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.tool.SlopeToolLogic;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.tool.StructureToolLogic;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.tool.TextToolLogic;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.registry.Registries;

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
            case "magic_select": {
                BlockHitResult bhr = ViewportRaycastManager.getCurrentHit();
                if (bhr == null || bhr.getType() == HitResult.Type.MISS) return false;
                String mode = SelectionModeResolver.resolveForCurrentInput(state);
                state.activeStrokeSelMode = mode;
                GuiEditorPackets.magicSelect(bhr.getBlockPos(), state.magicWords(),
                    Math.clamp(state.magicLimitK, 1, 500) * 1000, mode);
                return true;
            }

            case "freehand_select": {
                // a new stroke starts a new painted selection; the drag adds to it
                BlockHitResult bhr = ViewportRaycastManager.getCurrentHit();
                if (bhr == null || bhr.getType() == HitResult.Type.MISS) return false;
                String mode = SelectionModeResolver.resolveForCurrentInput(state);
                state.activeStrokeSelMode = mode;
                GuiEditorPackets.selPaint(bhr.getBlockPos(), state.freehandRadius, true, mode);
                state.tryConsumeDragPaint(bhr.getBlockPos().asLong());
                state.freehandLast = bhr.getBlockPos();
                return true;
            }

            case "path": {
                // each click adds a point on the face you aim at; the shape panel builds the path
                BlockHitResult bhr = ViewportRaycastManager.getCurrentHit();
                if (bhr == null || bhr.getType() == HitResult.Type.MISS) return false;
                if (state.pathPoints.size() < 16) state.pathPoints.add(bhr.getBlockPos().offset(bhr.getSide()));
                state.showToast(Text.translatable("gui.tool_state.path_points",
                    state.pathPoints.size()).getString(), false);
                return true;
            }

            case "slope": {
                // the first click is one end, the second the other: the slope the preview shows is made
                BlockHitResult bhr = ViewportRaycastManager.getCurrentHit();
                if (bhr == null || bhr.getType() == HitResult.Type.MISS) return false;
                BlockPos at = SlopeToolLogic.point(client.world, bhr.getBlockPos());
                if (state.slopeStart == null) {
                    state.slopeStart = at;
                    state.showToast(Text.translatable("gui.tool_state.slope_end").getString(), false);
                } else {
                    BlockPos from = state.slopeStart;
                    LastToolEdit.run(() -> GuiEditorPackets.bpCommand(SlopeToolLogic.command(state, from, at)));
                    state.slopeStart = null;
                }
                return true;
            }

            case "lasso_select": {
                // the press starts a loop on the viewport; the drag draws it; letting go selects what is seen in it
                state.activeStrokeSelMode = SelectionModeResolver.resolveForCurrentInput(state);
                ScreenLasso.begin(mouseX, mouseY);
                return true;
            }

            case "object_scan": {
                // the scan round the block clicked, its reach from the tool's options
                BlockHitResult bhr = ViewportRaycastManager.getCurrentHit();
                if (bhr == null || bhr.getType() == HitResult.Type.MISS) return false;
                BlockPos at = bhr.getBlockPos();
                GuiEditorPackets.bpCommand("object scan " + Math.clamp(state.objectScanRadius, 5, 50)
                    + " at=" + at.getX() + "," + at.getY() + "," + at.getZ());
                return true;
            }

            case "ruler": {
                // first click one end, second the other; a third starts over
                BlockHitResult bhr = ViewportRaycastManager.getCurrentHit();
                if (bhr == null || bhr.getType() == HitResult.Type.MISS) return false;
                if (state.rulerA == null || state.rulerB != null) {
                    state.rulerA = bhr.getBlockPos();
                    state.rulerB = null;
                    state.showToast(Text.translatable("gui.tool_state.ruler_first").getString(), false);
                } else {
                    state.rulerB = bhr.getBlockPos();   // its numbers: on the line (no toast saying them again)
                }
                return true;
            }

            case "line": {
                BlockHitResult bhr = ViewportRaycastManager.getCurrentHit();
                if (bhr == null || bhr.getType() == HitResult.Type.MISS) return false;
                if (state.lineStart == null) {
                    state.lineStart = bhr.getBlockPos();
                    state.showToast(GuiText.tr("gui.toast.line_start", state.lineStart.getX(), state.lineStart.getY(), state.lineStart.getZ()).getString(), false);
                } else {
                    BlockPos end = bhr.getBlockPos();
                    String pat = state.linePattern == null || state.linePattern.isBlank() ? "stone" : state.linePattern.trim();
                    BlockPos start = state.lineStart;
                    LastToolEdit.run(() -> sendLine(state, start, end));
                    state.showToast(Text.translatable("gui.toast.line_done", pat).getString(), false);
                    state.lineStart = null;
                }
                return true;
            }

            case "maze": {
                // armed to pick a way in: the block clicked becomes one (the preview opens the wall there), no maze yet
                if (MazePreview.pickingWay) {
                    BlockHitResult bhr = ViewportRaycastManager.getCurrentHit();
                    if (bhr == null || bhr.getType() == HitResult.Type.MISS) return true;
                    MazePreview.pickWayAt(bhr.getBlockPos());
                    state.showToast(GuiText.tr("gui.toast.maze_way_picked", bhr.getBlockPos().getX(), bhr.getBlockPos().getZ()).getString(), false);
                    return true;
                }
                // the maze the preview shows: on the selection (a half or quarter faces the block clicked), or with
                // none, round the block clicked at the panel's size
                if (!MazePreview.generate()) {
                    state.showToast(Text.translatable("gui.toast.maze_needs_selection").getString(), true);
                }
                return true;
            }

            case "gradient": {
                // first click the start, second the end: the selection is painted between them; a third starts over
                BlockHitResult bhr = ViewportRaycastManager.getCurrentHit();
                if (bhr == null || bhr.getType() == HitResult.Type.MISS) return false;
                if (state.gradientA == null) {
                    state.gradientA = bhr.getBlockPos();
                    state.showToast(GuiText.tr("gui.toast.gradient_tool_start", state.gradientA.getX(), state.gradientA.getY(),
                        state.gradientA.getZ()).getString(), false);
                } else {
                    GradientToolLogic.apply(state, state.gradientA, bhr.getBlockPos());
                    state.gradientA = null;
                }
                return true;
            }

            case "catenary": {
                BlockHitResult bhr = ViewportRaycastManager.getCurrentHit();
                if (bhr == null || bhr.getType() == HitResult.Type.MISS) return false;
                if (state.catenaryStart == null) {
                    state.catenaryStart = bhr.getBlockPos();
                    // the rope's brush, holding this end: the pattern, the slack as the amount in hundredths (it went
                    // into the pattern's text, "chain 1.20", which is no pattern: no rope brush, the last brush painted)
                    sendRopeBrush(state);
                    GuiEditorPackets.applyBrush(state.catenaryStart, "");
                    state.showToast(GuiText.tr("gui.toast.catenary_start", state.catenaryStart.getX(), state.catenaryStart.getY(), state.catenaryStart.getZ()).getString(), false);
                } else {
                    // the other end, on its own click (both sent at the second click, the server's apply limit dropped one)
                    BlockPos start = state.catenaryStart, end = bhr.getBlockPos();
                    LastToolEdit.run(() -> GuiEditorPackets.applyBrush(end, ""), () -> {
                        sendRopeBrush(state);
                        GuiEditorPackets.applyBrush(start, "");
                        GuiEditorPackets.applyBrush(end, "");
                    });
                    state.showToast(GuiText.tr("gui.toast.catenary_done", state.catenarySlack).getString(), false);
                    state.catenaryStart = null;
                }
                return true;
            }

            case "paste_place": {
                // place the clipboard where its preview is (the face under the cursor)
                if (!state.clipboardPreviewActive) return false;
                ClipboardCommandHelper.sendPasteCommand();
                // Axiom's stamp: the next one at a random quarter turn (the paste above already
                // holds its clipboard; the preview shows the turned one)
                if (state.stampRandomRotate) {
                    GuiEditorPackets.op("rotate", 90 * (1 + ThreadLocalRandom.current().nextInt(3)));
                }
                if (state.stampRandomFlip && ThreadLocalRandom.current().nextBoolean()) {
                    ClipboardCommandHelper.sendFlipCommand(ThreadLocalRandom.current().nextBoolean() ? "x" : "z");
                }
                return true;
            }

            case "left_brush": {
                // AXIOM식: 바인딩된 GUI 브러시를 히트 지점에 트리거 (C2S 패킷, 명령어 아님)
                BlockHitResult bhr = ViewportRaycastManager.getCurrentHit();
                if (bhr == null || bhr.getType() == HitResult.Type.MISS) {
                    if (client.crosshairTarget instanceof BlockHitResult fb) bhr = fb;
                }
                if (bhr == null || bhr.getType() == HitResult.Type.MISS) return false;
                BlockPos p = bhr.getBlockPos(); // 히트 블록 = 브러시 중심 (WE 방식)
                // freehand draw puts blocks against the face it touches, not into the block
                if ("draw".equals(state.brushType)) p = p.offset(bhr.getSide());
                StrokeSurface.capture(p, brushReach(state));
                LastToolEdit.dab(p);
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
                StrokeSurface.capture(pos, shapeReach(state));
                LastToolEdit.dab(pos);
                // 스트로크 시작점을 드래그 스로틀에 등록 → 첫 드래그 프레임에서 중복 적용 방지
                state.tryConsumeDragPaint(pos.asLong());
                return true;
            }

            case "eyedropper": {
                // the block clicked becomes the material; the tool goes off (one pick)
                BlockHitResult bhr = ViewportRaycastManager.getCurrentHit();
                if (bhr == null || bhr.getType() == HitResult.Type.MISS) return false;
                String block = BlockEyedropper.pick(client, bhr.getBlockPos());
                state.showToast(Text.translatable("gui.click.eyedropper_picked", block).getString(), false);
                state.deactivateActiveTool();
                return true;
            }

            case "click_replace": {
                // every block of the clicked one's kind in the selection becomes the material
                BlockHitResult bhr = ViewportRaycastManager.getCurrentHit();
                if (bhr == null || bhr.getType() == HitResult.Type.MISS) return false;
                if (!state.hasSelection) {
                    state.showToast(Text.translatable("gui.grab.no_selection").getString(), true);
                    return true;
                }
                String from = Registries.BLOCK.getId(client.world.getBlockState(bhr.getBlockPos()).getBlock()).getPath();
                String to = state.brushBlock == null || state.brushBlock.isBlank() ? "stone" : state.brushBlock.replace("minecraft:", "");
                CommandContextHelper.sendCommand("edit replace " + from + " " + to);
                state.showToast(from + " → " + to, false);
                return true;
            }

            case "region_select": {
                // AXIOM식 박스 선택: 눌러서 pos1, 드래그로 pos2 (실시간)
                BlockHitResult bhr = ViewportRaycastManager.getCurrentHit();
                if (bhr == null || bhr.getType() == HitResult.Type.MISS) {
                    if (client.crosshairTarget instanceof BlockHitResult fb) bhr = fb;
                }
                if (bhr == null || bhr.getType() == HitResult.Type.MISS) return false;
                BlockPos p = bhr.getBlockPos();
                // add / sub / intersect: the server keeps the selection there is now, to combine with this one on
                // release (it needed a region stored by hand first, which nothing in the editor did)
                String mode = SelectionModeResolver.resolveForCurrentInput(state);
                state.activeStrokeSelMode = mode;
                if (!"new".equals(mode)) GuiEditorPackets.op("sel_base");
                dev.buildpali.gui.platform.fabric.v1_21_1.client.state.SelectionShapeStore.captureBase();   // for the preview
                state.updatePos1(p);
                state.updatePos2(p);
                GuiEditorPackets.selectPos(1, p);
                GuiEditorPackets.selectPos(2, p);
                state.tryConsumeDragPaint(p.asLong());
                state.boxDragging = true;
                return true;
            }

            case "biome_paint": {
                BlockHitResult bhr = ViewportRaycastManager.getCurrentHit();
                if (bhr == null || bhr.getType() == HitResult.Type.MISS) {
                    if (client.crosshairTarget instanceof BlockHitResult fb) bhr = fb;
                }
                if (bhr == null || bhr.getType() == HitResult.Type.MISS) return false;
                BlockPos p = bhr.getBlockPos();
                LastToolEdit.run(() -> GuiEditorPackets.applyBiome(state.biomeToolId, p, state.biomeToolRadius));
                state.tryConsumeDragPaint(p.asLong());
                return true;
            }

            case "clentaminator": {
                BlockHitResult bhr = ViewportRaycastManager.getCurrentHit();
                if (bhr == null || bhr.getType() == HitResult.Type.MISS) {
                    if (client.crosshairTarget instanceof BlockHitResult fb) bhr = fb;
                }
                if (bhr == null || bhr.getType() == HitResult.Type.MISS) return false;
                BlockPos p = bhr.getBlockPos();
                LastToolEdit.run(() -> GuiEditorPackets.clentaminate(state.clentMode, state.clentOption(), state.clentRadius, state.clentDensity, p));
                state.tryConsumeDragPaint(p.asLong());
                return true;
            }

            case "structure_place": {
                BlockHitResult bhr = ViewportRaycastManager.getCurrentHit();
                if (bhr == null || bhr.getType() == HitResult.Type.MISS) return false;
                BlockPos p = bhr.getBlockPos().offset(bhr.getSide());
                LastToolEdit.run(() -> GuiEditorPackets.bpCommand(StructureToolLogic.placeCommand(state.structureId, p)));
                return true;
            }

            case "text_place": {
                BlockHitResult bhr = ViewportRaycastManager.getCurrentHit();
                if (bhr == null || bhr.getType() == HitResult.Type.MISS) return false;
                BlockPos anchor = bhr.getBlockPos();
                String facing = TextToolLogic.facing();   // the reader's side as the text was placed, wherever they look later
                LastToolEdit.run(() -> TextToolLogic.place(anchor, facing));
                return true;
            }

            case "feature_place": {
                BlockHitResult bhr = ViewportRaycastManager.getCurrentHit();
                if (bhr == null || bhr.getType() == HitResult.Type.MISS) return false;
                BlockPos p = bhr.getBlockPos().offset(bhr.getSide());   // on the face clicked, as a tree is planted
                LastToolEdit.run(() -> GuiEditorPackets.bpCommand(FeatureToolLogic.placeCommand(state.featureId, p)));
                return true;
            }

            case "tree_plant": {
                BlockHitResult bhr = ViewportRaycastManager.getCurrentHit();
                if (bhr == null || bhr.getType() == HitResult.Type.MISS) {
                    if (client.crosshairTarget instanceof BlockHitResult fb) bhr = fb;
                }
                if (bhr == null || bhr.getType() == HitResult.Type.MISS) return false;
                BlockPos p = bhr.getBlockPos().offset(bhr.getSide()); // 지면 위에 심기
                LastToolEdit.run(() -> GuiEditorPackets.applyTree(state.treePlantType, p));
                state.tryConsumeDragPaint(p.asLong());
                return true;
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

        if ("lasso_select".equals(state.activeTool)) {   // the loop follows the mouse, whatever is under it
            ScreenLasso.add(mouseX, mouseY);
            return true;
        }

        // a stroke aims at the surface as it found it, not at the blocks its own dabs just placed (they pulled
        // each next dab towards the camera)
        BlockHitResult bhr = StrokeSurface.hit();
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
                    StrokeSurface.capture(adj, shapeReach(state));
                    LastToolEdit.dab(adj);
                }
                return true;
            }
            case "left_brush": {
                // 브러시 중심 = 히트 블록 (WE 방식); freehand draw 는 닿은 면 바깥 칸
                BlockPos at = "draw".equals(state.brushType) ? adj : hit;
                if (state.tryConsumeDragPaint(at.asLong())) {
                    StrokeSurface.capture(at, brushReach(state));
                    LastToolEdit.dab(at);
                }
                return true;
            }
            case "region_select": {
                // the box follows every move; only what the server is told is held back (with both held back, a move
                // sooner than that after the last was lost and the box stayed a block short of the cursor)
                state.updatePos2(hit);
                if (state.tryConsumeDragPaint(hit.asLong())) GuiEditorPackets.selectPos(2, hit);
                return true;
            }
            case "freehand_select": {
                // every block the stroke passes, however fast: dabs along the line from the last one, a radius apart
                // (one dab per 110 ms, a quick stroke selected where it began and little else)
                String mode = SelectionModeResolver.resolveForActiveStroke(state);
                BlockPos last = state.freehandLast;
                if (last == null || last.equals(hit)) {
                    if (last == null) GuiEditorPackets.selPaint(hit, state.freehandRadius, false, mode);
                    state.freehandLast = hit;
                    return true;
                }
                double d = Math.sqrt(last.getSquaredDistance(hit));
                int n = Math.max(1, (int) Math.ceil(d / Math.max(1, state.freehandRadius)));
                for (int i = 1; i <= n; i++) {
                    BlockPos p = BlockPos.ofFloored(last.getX() + (hit.getX() - last.getX()) * (double) i / n + 0.5,
                        last.getY() + (hit.getY() - last.getY()) * (double) i / n + 0.5,
                        last.getZ() + (hit.getZ() - last.getZ()) * (double) i / n + 0.5);
                    GuiEditorPackets.selPaint(p, state.freehandRadius, false, mode);
                }
                state.freehandLast = hit;
                return true;
            }
            case "biome_paint": {
                if (state.tryConsumeDragPaint(hit.asLong())) {
                    LastToolEdit.run(() -> GuiEditorPackets.applyBiome(state.biomeToolId, hit, state.biomeToolRadius));
                }
                return true;
            }
            case "clentaminator": {
                if (state.tryConsumeDragPaint(hit.asLong())) {
                    LastToolEdit.run(() -> GuiEditorPackets.clentaminate(state.clentMode, state.clentOption(), state.clentRadius, state.clentDensity, hit));
                }
                return true;
            }
            case "tree_plant": {
                if (state.tryConsumeDragPaint(adj.asLong())) {
                    LastToolEdit.run(() -> GuiEditorPackets.applyTree(state.treePlantType, adj));
                }
                return true;
            }
            default:
                return false;
        }
    }

    /** The line tool's two ends with its thickness and pattern: a thin one is the line between the selection's corners. */
    private static void sendLine(EditorState state, BlockPos start, BlockPos end) {
        String pat = state.linePattern == null || state.linePattern.isBlank() ? "stone" : state.linePattern.trim();
        if (state.pathThickness > 0) {
            GuiEditorPackets.path(java.util.List.of(start, end), pat, state.pathThickness, 0.0);
            return;
        }
        GuiEditorPackets.selectPos(1, start);
        GuiEditorPackets.selectPos(2, end);
        GuiEditorPackets.bpCommand("edit line " + pat);
    }

    private static void sendRopeBrush(EditorState state) {
        String pat = state.catenaryPattern == null || state.catenaryPattern.isBlank() ? "chain" : state.catenaryPattern.trim();
        GuiEditorPackets.configureBrush("catenary", pat, state.catenaryThickness, (int) Math.round(state.catenarySlack * 100), "");
    }

    /**
     * The button let go: what the drag still owes. The interval between applies left out a last move that came too soon,
     * and a move just before the release reaches no drag event at all.
     *
     * @param moved the cursor is not where the last press or drag event had it
     */
    public void finishDrag(double mouseX, double mouseY, ViewportBounds viewport, boolean moved) {
        EditorState state = EditorState.get();
        if ("region_select".equals(state.activeTool)) {
            handleActiveToolDrag(mouseX, mouseY, viewport);
            if (state.boxDragging && state.selectionPos2 != null) GuiEditorPackets.selectPos(2, state.selectionPos2);
            return;
        }
        // not trees: the one just planted stands under the cursor, and a click would plant a second against it
        if (!state.hasDragPaintPos || !(moved || state.dragPaintOwed) || "tree_plant".equals(state.activeTool)) return;
        state.dragPaintLastMs = 0L;
        handleActiveToolDrag(mouseX, mouseY, viewport);
    }

    /** How far from its centre a brush dab can change blocks (its radius and a margin: some brushes reach past it). */
    private static int brushReach(EditorState state) {
        return Math.max(3, state.brushRadius) + 2;
    }

    /** How far from where it's stamped a shape can reach (its radius or its height, whichever is more). */
    private static int shapeReach(EditorState state) {
        return Math.max(state.shapePreviewRadius, (int) Math.ceil(state.shapePreviewHeight)) + 2;
    }

    private boolean isInCenterArea(double mouseX, double mouseY, int centerX, int centerY,
                                   int centerWidth, int centerHeight) {
        return mouseX >= centerX && mouseX < centerX + centerWidth &&
               mouseY >= centerY && mouseY < centerY + centerHeight;
    }
}
