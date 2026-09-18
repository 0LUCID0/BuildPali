package dev.buildpali.gui.platform.fabric.v1_21_1.client.state;

import java.util.Random;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.GuiText;

/**
 * 에디터 뷰포트 도구 및 브러시/도형/클립보드 상태.
 * 단일 책임 원칙(SRP)에 따라 뷰포트 상호작용 도구의 파라미터 및 활성화 상태를 전담 관리합니다.
 */
public class EditorToolState extends EditorSelectionState {

    // ── 미러 모드 ───────────────────────────────────────
    public boolean mirrorX = false;
    public boolean mirrorY = false;
    public boolean mirrorZ = false;
    public boolean previewEnabled = true;
    public boolean autoSave = true;
    public int speedTenths = 10;

    /** Rotational symmetry about the origin's vertical axis: 1 (off), 2 or 4 copies. */
    public int symmetryRotation = 1;

    public boolean anyMirror() { return mirrorX || mirrorY || mirrorZ || symmetryRotation > 1; }
    public String mirrorSummary() {
        StringBuilder sb = new StringBuilder();
        if (mirrorX) sb.append("X ");
        if (mirrorY) sb.append("Y ");
        if (mirrorZ) sb.append("Z ");
        if (symmetryRotation > 1) sb.append("R").append(symmetryRotation);
        return sb.toString().trim();
    }
    public void toggleMirrorX() { mirrorX = !mirrorX; }
    public void toggleMirrorY() { mirrorY = !mirrorY; }
    public void toggleMirrorZ() { mirrorZ = !mirrorZ; }

    // ── 스포이드 ────────────────────────────────────────
    public boolean eyedropperActive = false;
    public String  eyedropBlock     = "";
    public int     eyedropTargetSlot = 0;

    // ── 라디얼 메뉴 ─────────────────────────────────────
    public boolean radialOpen = false;

    // ── 토스트 알림 ─────────────────────────────────────
    public String  toastMessage   = "";
    public long    toastExpireMs  = 0;
    public boolean toastIsError   = false;

    public void showToast(String msg, boolean error) {
        toastMessage  = msg;
        toastExpireMs = System.currentTimeMillis() + 2500;
        toastIsError  = error;
    }

    public boolean toastActive() {
        return !toastMessage.isEmpty() && System.currentTimeMillis() < toastExpireMs;
    }

    // ── 도형 프리뷰 ─────────────────────────────────────
    public boolean shapePreviewActive    = false;
    public int     shapePreviewRadius    = 5;
    public double  shapePreviewHeight    = 10.0;
    public String  shapePreviewType      = "sphere";
    public String  shapePreviewMaterial  = "stone";

    public void activateShapeTool(String type, String material, double radius, double height) {
        this.shapePreviewType     = type;
        this.shapePreviewMaterial = material;
        this.shapePreviewRadius   = Math.max(1, (int) radius);
        this.shapePreviewHeight   = height;
        this.shapePreviewActive   = true;
        this.activeTool           = "shape";
        showToast(Text.translatable("gui.tool_state.shape_active").getString(), false);
    }

    public void deactivateShapeTool() {
        this.shapePreviewActive = false;
        if ("shape".equals(this.activeTool)) this.activeTool = "";
        showToast(Text.translatable("gui.tool_state.shape_inactive").getString(), false);
    }

    // ── Selection Pos 지정 도구 ──────────────────────────
    public boolean selectionPosToolActive = false;
    public int selectionPosToolIndex = 1;

    public void activateSelectionPosTool(int posIndex) {
        this.selectionPosToolActive = true;
        this.selectionPosToolIndex  = (posIndex == 2) ? 2 : 1;
        this.activeTool             = "sel_pos" + this.selectionPosToolIndex;
        showToast(GuiText.tr("gui.tool_state.pos_active", this.selectionPosToolIndex).getString(), false);
    }

    public void deactivateSelectionPosTool() {
        this.selectionPosToolActive = false;
        if (this.activeTool != null && this.activeTool.startsWith("sel_pos")) {
            this.activeTool = "";
        }
    }

    // ── Terrain Mesh Deform 도구 ────────────────────────
    public boolean meshDeformToolActive = false;
    public String  meshDeformOp        = "raise";
    public int     meshDeformRadius    = 5;
    public double  meshDeformStrength  = 3.0;
    public String  meshDeformFalloff   = "cosine";
    public String  meshDeformMaterial  = "stone";

    public void activateMeshDeformTool(String op, int radius, double strength,
                                       String falloff, String material) {
        this.meshDeformOp       = op == null ? "raise" : op;
        this.meshDeformRadius   = Math.max(1, radius);
        this.meshDeformStrength = strength;
        this.meshDeformFalloff  = falloff == null ? "cosine" : falloff;
        this.meshDeformMaterial = material == null ? "stone" : material;
        this.meshDeformToolActive = true;
        this.brushActive = true;
        this.brushRadius = this.meshDeformRadius;
        this.brushType   = this.meshDeformOp;
        this.activeTool  = "mesh_deform";
        showToast(GuiText.tr("gui.tool_state.mesh_deform", this.meshDeformOp, this.meshDeformRadius).getString(), false);
    }

    public void deactivateMeshDeformTool() {
        this.meshDeformToolActive = false;
        if ("mesh_deform".equals(this.activeTool)) this.activeTool = "";
        this.brushActive = false;
    }

    // ── Biome 페인트 도구 ───────────────────────────────
    public boolean biomeToolActive = false;
    public String  biomeToolId     = "minecraft:plains";
    /** The script brush's expression of x, y, z (offset from the clicked block). */
    public String  brushScript   = "y <= 0 && x^2 + z^2 < 16";
    /** The text tool (the shape panel's Text section): '|' breaks lines. */
    public String  textToolText  = "BuildPali";
    public int     textToolScale = 1;
    public int     textToolDepth = 1;
    public boolean textToolFloor = false;
    /** Half the side of the cube a biome click paints (the biome panel's slider). */
    public int     biomeToolRadius = 4;
    public boolean biomeToolFill   = false;

    public void activateBiomeTool(String biomeId, boolean fillMode) {
        this.biomeToolId       = biomeId == null ? "minecraft:plains" : biomeId;
        this.biomeToolFill     = fillMode;
        this.biomeToolActive   = true;
        this.brushActive       = true;
        this.brushRadius       = 4;
        this.brushType         = "biome";
        this.activeTool        = "biome_paint";
        showToast(Text.translatable("gui.tool_state.biome", this.biomeToolId.replace("minecraft:", ""), (fillMode ? " §7[Fill]" : " §7[Set]")).getString(), false);
    }

    public void deactivateBiomeTool() {
        this.biomeToolActive = false;
        if ("biome_paint".equals(this.activeTool)) this.activeTool = "";
        this.brushActive = false;
    }

    // ── Clentaminator (Axiom 의 지형 분무기) ─────────────
    public boolean clentToolActive = false;
    /** terrain, decorations, crops or clear. */
    public String  clentMode    = "decorations";
    public String  clentGround  = "grass_block";
    public String  clentCrop    = "wheat";
    public boolean clentGrown   = true;
    public boolean clentTall    = true;
    public int     clentRadius  = 4;
    public int     clentDensity = 60;

    public void activateClentaminator(String mode) {
        if (mode != null) this.clentMode = mode;
        this.clentToolActive = true;
        this.activeTool      = "clentaminator";
        showToast(Text.translatable("gui.tool_state.clent",
            Text.translatable("gui.panel.clent.mode." + this.clentMode).getString()).getString(), false);
    }

    public void deactivateClentaminator() {
        this.clentToolActive = false;
        if ("clentaminator".equals(this.activeTool)) this.activeTool = "";
    }

    /** What the server reads for the current mode: the ground, "tall"/"short", or the crop (":grown"). */
    public String clentOption() {
        return switch (clentMode) {
            case "terrain" -> clentGround;
            case "decorations" -> clentTall ? "tall" : "short";
            case "crops" -> clentGrown ? clentCrop + ":grown" : clentCrop;
            default -> "";
        };
    }

    // ── Generate 트리 배치 도구 ─────────────────────────
    public boolean treePlantToolActive = false;
    public String  treePlantType       = "oak";
    public long    treePlantSalt       = 0L;

    public void activateTreePlantTool(String type) {
        this.treePlantType       = type == null ? "oak" : type;
        this.treePlantToolActive = true;
        this.activeTool          = "tree_plant";
        showToast(Text.translatable("gui.tool_state.tree_plant", this.treePlantType).getString(), false);
    }

    public void deactivateTreePlantTool() {
        this.treePlantToolActive = false;
        if ("tree_plant".equals(this.activeTool)) this.activeTool = "";
    }

    public void rerollTreeSalt() {
        long s = System.nanoTime() ^ java.util.concurrent.ThreadLocalRandom.current().nextLong();
        this.treePlantSalt = (s == 0L) ? 1L : s;
        showToast(Text.translatable("gui.tool_state.tree_reroll").getString(), false);
    }

    // ── 브러시 상태 ─────────────────────────────────────
    public boolean brushActive   = false;
    public int     brushRadius   = 5;
    public String  brushType     = "sphere";
    /** raise/lower 브러시의 층 수. */
    public int     brushAmount   = 2;
    /** 브러시 마스크 식 ("stone", "!air" …). 빈 값 = 전체 적용. */
    public String  brushMask     = "";
    /** Roughen brush: add (fill) or remove, the faces a block needs, the chance in percent. */
    public boolean roughenAdd      = false;
    public int     roughenMinFaces = 2;
    public int     roughenRatio    = 50;
    /** Fluid ball: water, lava or drain. */
    public String  fluidKind       = "water";
    /** Feature brush: the vanilla configured feature it grows (a tree makes it WorldEdit's forest brush). */
    public String  featureId       = "minecraft:oak";
    /** Deform brush: WorldEdit's x/y/z assignments, in the brush's unit sphere. */
    public String  deformExpression = "y-=0.2";
    /** Heightmap brush: the image in buildpali/heightmaps, raise / erase / flatten, a random turn per dab. */
    public String  heightmapImage  = "";
    /** Structure brush: the vanilla structure each dab places. */
    public String  structureId     = "minecraft:igloo";
    /** Modelling (Axiom's): the surface the path points make — smart, flat, bezier, catmull. */
    public String  surfaceType     = "smart";
    public String  heightmapMode   = "raise";
    public boolean heightmapRotate = false;

    // ── 활성 도구 ─────────────────────────────────────────
    public String  activeTool    = "";

    /** 기즈모 빌더 모드: "" | "move" | "stack". 선택 영역 축 핸들 드래그 동작을 결정. */
    public String  builderTool   = "";

    // ── 뷰포트 드래그 페인트 (AXIOM 스타일: 도구 arm 후 좌드래그로 연속 적용) ──
    /** 마지막으로 드래그 적용한 블록(BlockPos.asLong). 없으면 hasDragPaintPos=false. */
    public long    dragPaintLastPos  = 0L;
    public boolean hasDragPaintPos   = false;
    public long    dragPaintLastMs   = 0L;
    /** 연속 적용 최소 간격(ms) — 명령 스팸/서버 rate limit 방지. */
    public long    dragPaintMinIntervalMs = 110L;
    /** 드래그 스트로크 진행 중 (stroke_begin 패킷을 보냈고 stroke_end 는 아직 안 보냄). */
    public boolean strokePaintActive = false;

    /** 드래그 스트로크 시작/종료 시 호출 — 다음 적용이 즉시 일어나도록 상태 리셋. */
    public void resetDragPaint() {
        hasDragPaintPos = false;
        dragPaintLastMs = 0L;
    }

    /**
     * 이 틱에 드래그 페인트를 적용해도 되는지 판정 후, 허용되면 내부 상태를 갱신한다.
     * 타겟 블록이 바뀌었고(또는 첫 적용) 최소 간격이 지났을 때만 true.
     */
    public boolean tryConsumeDragPaint(long packedPos) {
        long now = System.currentTimeMillis();
        boolean posChanged = !hasDragPaintPos || packedPos != dragPaintLastPos;
        boolean intervalOk = (now - dragPaintLastMs) >= dragPaintMinIntervalMs;
        if (!posChanged || !intervalOk) return false;
        dragPaintLastPos = packedPos;
        hasDragPaintPos  = true;
        dragPaintLastMs  = now;
        return true;
    }

    /** 블록을 놓는 브러시(구/원기둥)인지 — 좌표 지정 명령이 가능한 종류. */
    public boolean isBlockBrush() {
        return "sphere".equals(brushType) || "cyl".equals(brushType) || "cylinder".equals(brushType);
    }

    /** 이 activeTool이 좌드래그 연속 적용을 지원하는지 (뷰포트 좌드래그를 도구가 소비). */
    public boolean isDragPaintTool() {
        return "shape".equals(activeTool) || "left_brush".equals(activeTool) || "box_select".equals(activeTool)
            || "biome_paint".equals(activeTool) || "tree_plant".equals(activeTool) || "freehand_select".equals(activeTool)
            || "clentaminator".equals(activeTool);
    }

    /** 실제 월드를 편집하는 드래그 도구인지 (undo 스트로크 그룹화 대상). */
    public boolean isPaintEditTool() {
        return "shape".equals(activeTool) || "left_brush".equals(activeTool);
    }

    /** 뷰포트 드래그로 선택 상자(pos1→pos2)를 잡는 도구 arm. */
    public void activateBoxSelectTool() {
        this.activeTool = "box_select";
        showToast(Text.translatable("gui.tool_state.box_select").getString(), false);
    }

    /** 뷰포트 드래그 페인트용 브러시 arm — 실제 바인딩(editor_action configure 패킷)은 뷰 레이어에서. */
    public void activateBrushPaintTool(String type, String block, int radius) {
        this.brushType   = (type == null || type.isBlank()) ? "sphere" : type;
        this.brushBlock  = (block == null || block.isBlank()) ? "stone" : block.trim();
        this.brushRadius = Math.max(1, radius);
        this.brushActive = true;
        this.activeTool  = "left_brush";
        showToast(GuiText.tr("gui.tool_state.brush_paint", this.brushType, this.brushRadius).getString(), false);
    }

    /**
     * Blueprint placement: the paste preview follows the cursor and each left-click in
     * the viewport places a copy there (R rotates, Esc stops) — like holding an Axiom
     * blueprint. The browser arms it when a blueprint is picked.
     */
    public void armPastePlacement() {
        deactivateActiveTool();   // one tool at a time (clears the flag-based tools too)
        this.activeTool = "paste_place";
        showToast(Text.translatable("gui.tool_state.paste_place").getString(), false);
    }

    /** Magic Select: each click in the viewport selects the clicked block and the same blocks touching it. */
    /** Lasso select: the clicked blocks, in order; "finish" makes their polygon the selection. */
    public final java.util.List<BlockPos> lassoPoints = new java.util.ArrayList<>();
    /** How many blocks up from the lowest clicked point the lasso selection reaches. */
    public int lassoHeight = 8;
    /** Ruler: its two ends (B null while the second click is awaited). */
    public BlockPos rulerA, rulerB;

    /** Stamping blueprints: turn the clipboard a random quarter after each placement. */
    public boolean stampRandomRotate = false;
    /** Path tool: its points in click order, how thick the path is, and how tight it curves. */
    public final java.util.List<BlockPos> pathPoints = new java.util.ArrayList<>();
    public int pathThickness = 0;
    public double pathTension = 0.5;

    public void activatePathTool() {
        deactivateActiveTool();
        pathPoints.clear();
        this.activeTool = "path";
        showToast(Text.translatable("gui.tool_state.path").getString(), false);
    }

    /** Display entities (the block panel): what the next one is, and which one is picked. */
    public String displayKind = "block";
    public String displayContent = "stone";
    public int displayScaleTenths = 10;
    public int displayYaw = 0;
    public java.util.UUID displaySelected = null;

    /** Freehand select: the selection brush's radius. */
    public int freehandRadius = 3;

    public void activateFreehandSelectTool() {
        deactivateActiveTool();
        this.activeTool = "freehand_select";
        showToast(Text.translatable("gui.tool_state.freehand").getString(), false);
    }

    public void activateLassoTool() {
        deactivateActiveTool();
        lassoPoints.clear();
        this.activeTool = "lasso_select";
        showToast(Text.translatable("gui.tool_state.lasso").getString(), false);
    }

    public void activateRulerTool() {
        deactivateActiveTool();
        rulerA = null;
        rulerB = null;
        this.activeTool = "ruler";
        showToast(Text.translatable("gui.tool_state.ruler").getString(), false);
    }

    // ── 3D 직선 (Line) & 현수선 (Catenary) 뷰포트 도구 ───
    public BlockPos lineStart = null;
    public String linePattern = "stone";

    public BlockPos catenaryStart = null;
    public double catenarySlack = 1.2;
    public int catenaryThickness = 0;
    public String catenaryPattern = "chain";

    public void activateLineTool() {
        deactivateActiveTool();
        lineStart = null;
        this.activeTool = "line";
        showToast(Text.translatable("gui.toast.line_active").getString(), false);
    }

    public void activateCatenaryTool() {
        deactivateActiveTool();
        catenaryStart = null;
        this.activeTool = "catenary";
        showToast(Text.translatable("gui.toast.catenary_active").getString(), false);
    }

    /** "dx 3  dy 0  dz 4  = 5.0 blocks" for the ruler's two ends (inclusive block counts too). */
    public String rulerReadout() {
        if (rulerA == null || rulerB == null) return "";
        int dx = Math.abs(rulerB.getX() - rulerA.getX()), dy = Math.abs(rulerB.getY() - rulerA.getY()), dz = Math.abs(rulerB.getZ() - rulerA.getZ());
        double len = Math.sqrt((double) dx * dx + (double) dy * dy + (double) dz * dz);
        return Text.translatable("gui.tool_state.ruler_readout", dx, dy, dz,
            String.format(java.util.Locale.ROOT, "%.1f", len), dx + 1, dy + 1, dz + 1).getString();
    }

    public void activateMagicSelectTool() {
        deactivateActiveTool();
        this.activeTool = "magic_select";
        showToast(Text.translatable("gui.tool_state.magic_select").getString(), false);
    }

    public void deactivateActiveTool() {
        if (selectionPosToolActive) deactivateSelectionPosTool();
        if (meshDeformToolActive) deactivateMeshDeformTool();
        if (biomeToolActive) deactivateBiomeTool();
        if (treePlantToolActive) deactivateTreePlantTool();
        if (clentToolActive) deactivateClentaminator();
        if (shapePreviewActive || "shape".equals(activeTool)) deactivateShapeTool();
        if ("left_brush".equals(activeTool)) {
            brushActive = false;
            activeTool = "";
            return;
        }
        if (activeTool != null && !activeTool.isBlank()) {
            activeTool = "";
        }
    }

    // ── 스키매틱 검증 ─────────────────────────────────────
    public boolean verifyActive   = false;
    public String  verifyFileName = "";

    // ── 클릭 교체 모드 ────────────────────────────────────
    public boolean clickReplaceActive = false;
    public String  clickReplaceMaterial = "stone";

    // ── 브러시 재료 ─────────────────────────────────────
    public String  brushBlock = "stone";

    // ── 클립보드 붙여넣기 프리뷰 ──────────────────────────
    public boolean clipboardPreviewActive = false;
    /** Mirrors the server's per-player physics setting (default off, Axiom-style). */
    public boolean physicsEnabled = false;
    public int clipboardW = 0, clipboardH = 0, clipboardD = 0;

    public void setClipboard(int w, int h, int d) {
        clipboardW = w; clipboardH = h; clipboardD = d;
        clipboardPreviewActive = (w > 0 && h > 0 && d > 0);
    }

    public void clearClipboard() {
        clipboardPreviewActive = false;
        clipboardW = clipboardH = clipboardD = 0;
    }
}
