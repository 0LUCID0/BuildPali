package dev.buildpali.gui.platform.fabric.v1_21_1.client.state;

import java.util.Random;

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

    public boolean anyMirror() { return mirrorX || mirrorY || mirrorZ; }
    public String mirrorSummary() {
        StringBuilder sb = new StringBuilder();
        if (mirrorX) sb.append("X ");
        if (mirrorY) sb.append("Y ");
        if (mirrorZ) sb.append("Z ");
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
        showToast("§f도형 도구 활성 — §a월드 좌클릭으로 배치", false);
    }

    public void deactivateShapeTool() {
        this.shapePreviewActive = false;
        if ("shape".equals(this.activeTool)) this.activeTool = "";
        showToast("§7도형 도구 비활성화", false);
    }

    // ── Selection Pos 지정 도구 ──────────────────────────
    public boolean selectionPosToolActive = false;
    public int selectionPosToolIndex = 1;

    public void activateSelectionPosTool(int posIndex) {
        this.selectionPosToolActive = true;
        this.selectionPosToolIndex  = (posIndex == 2) ? 2 : 1;
        this.activeTool             = "sel_pos" + this.selectionPosToolIndex;
        showToast("§f선택 Pos" + this.selectionPosToolIndex
            + " 지정 활성 — §a월드 좌클릭으로 확정 §7(ESC 취소)", false);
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
        showToast("§fMesh Deform §a" + this.meshDeformOp
            + " r=" + this.meshDeformRadius + " §7— 월드 좌클릭으로 적용 §8(ESC 취소)", false);
    }

    public void deactivateMeshDeformTool() {
        this.meshDeformToolActive = false;
        if ("mesh_deform".equals(this.activeTool)) this.activeTool = "";
        this.brushActive = false;
    }

    // ── Biome 페인트 도구 ───────────────────────────────
    public boolean biomeToolActive = false;
    public String  biomeToolId     = "minecraft:plains";
    public boolean biomeToolFill   = false;

    public void activateBiomeTool(String biomeId, boolean fillMode) {
        this.biomeToolId       = biomeId == null ? "minecraft:plains" : biomeId;
        this.biomeToolFill     = fillMode;
        this.biomeToolActive   = true;
        this.brushActive       = true;
        this.brushRadius       = 4;
        this.brushType         = "biome";
        this.activeTool        = "biome_paint";
        showToast("§fBiome §a" + this.biomeToolId.replace("minecraft:", "")
            + (fillMode ? " §7[Fill]" : " §7[Set]")
            + " §8— 월드 좌클릭 (ESC 취소)", false);
    }

    public void deactivateBiomeTool() {
        this.biomeToolActive = false;
        if ("biome_paint".equals(this.activeTool)) this.activeTool = "";
        this.brushActive = false;
    }

    // ── Generate 트리 배치 도구 ─────────────────────────
    public boolean treePlantToolActive = false;
    public String  treePlantType       = "oak";
    public long    treePlantSalt       = 0L;

    public void activateTreePlantTool(String type) {
        this.treePlantType       = type == null ? "oak" : type;
        this.treePlantToolActive = true;
        this.activeTool          = "tree_plant";
        showToast("§fTree §a" + this.treePlantType
            + " §7— 월드 좌클릭으로 심기 §8(ESC 취소)", false);
    }

    public void deactivateTreePlantTool() {
        this.treePlantToolActive = false;
        if ("tree_plant".equals(this.activeTool)) this.activeTool = "";
    }

    public void rerollTreeSalt() {
        long s = System.nanoTime() ^ new Random().nextLong();
        this.treePlantSalt = (s == 0L) ? 1L : s;
        showToast("§f§a트리 재추첨 §7(새 형태로 프리뷰 갱신됨)", false);
    }

    // ── 브러시 상태 ─────────────────────────────────────
    public boolean brushActive   = false;
    public int     brushRadius   = 5;
    public String  brushType     = "sphere";

    // ── 활성 도구 ─────────────────────────────────────────
    public String  activeTool    = "";
    public String leftReplaceFrom = "";
    public String leftReplaceTo = "";
    public String leftPatternExpr = "";

    public void deactivateActiveTool() {
        if (selectionPosToolActive) deactivateSelectionPosTool();
        if (meshDeformToolActive) deactivateMeshDeformTool();
        if (biomeToolActive) deactivateBiomeTool();
        if (treePlantToolActive) deactivateTreePlantTool();
        if (shapePreviewActive || "shape".equals(activeTool)) deactivateShapeTool();
        if ("left_brush".equals(activeTool)) {
            brushActive = false;
            activeTool = "";
            return;
        }
        if ("left_replace".equals(activeTool) || "left_pattern".equals(activeTool)) {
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
