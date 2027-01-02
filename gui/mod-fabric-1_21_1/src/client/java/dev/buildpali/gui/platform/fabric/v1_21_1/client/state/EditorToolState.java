package dev.buildpali.gui.platform.fabric.v1_21_1.client.state;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.GuiText;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.render.MazePreview;

/**
 * 에디터 뷰포트 도구 및 브러시/도형/클립보드 상태.
 * 단일 책임 원칙(SRP)에 따라 뷰포트 상호작용 도구의 파라미터 및 활성화 상태를 전담 관리합니다.
 */
public class EditorToolState extends EditorToolInteractionState {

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

    // ── Terrain mesh deform settings (sculpt mode and the gen deform command read them) ──
    public String  meshDeformOp        = "raise";
    public int     meshDeformRadius    = 5;
    public double  meshDeformStrength  = 3.0;
    public String  meshDeformFalloff   = "cosine";
    public String  meshDeformMaterial  = "stone";

    // ── Biome 페인트 도구 ───────────────────────────────
    public boolean biomeToolActive = false;
    public String  biomeToolId     = "minecraft:plains";
    /** The script brush's expression of x, y, z (offset from the clicked block). */
    public String  brushScript   = "y <= 0 && x**2 + z**2 < 16";
    /** The text tool (the shape panel's Text section): '|' breaks lines. */
    public String  textToolText  = "BuildPali";
    public int     textToolScale = 1;
    public int     textToolDepth = 1;
    public boolean textToolFloor = false;
    /** Font for the text tool: "pixel" (5x7 ASCII), "suit" (bundled SUIT), or a filename in config/buildpali/fonts. */
    public String  textToolFont  = "pixel";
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
        showToast(Text.translatable("gui.tool_state.biome", this.biomeToolId.replace("minecraft:", ""), (fillMode ? " [Fill]" : " [Set]")).getString(), false);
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

    /** The feature tool, placing one {@code id} (a configured feature) where the viewport is clicked. */
    public void activateFeaturePlaceTool(String id) {
        this.featureId  = id;
        this.activeTool = "feature_place";
    }

    /** The structure tool, placing one {@code id} where the viewport is clicked. */
    public void activateStructurePlaceTool(String id) {
        this.structureId = id;
        this.activeTool = "structure_place";
    }

    /** The text tool: the text (textTool*) goes on the block clicked. */
    public void activateTextPlaceTool() {
        this.activeTool = "text_place";
    }

    public void deactivateTreePlantTool() {
        this.treePlantToolActive = false;
        if ("tree_plant".equals(this.activeTool)) this.activeTool = "";
    }

    public void rerollTreeSalt() {
        long s = System.nanoTime() ^ ThreadLocalRandom.current().nextLong();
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
    /** Scatter brush: over every cell or on the ground, and how many blocks at the rim thin out. */
    public boolean scatterAllCells = false;
    public int     scatterEdge     = 0;
    /** Fluid ball: water, lava or drain. */
    public String  fluidKind       = "water";
    /** Feature brush: the vanilla configured feature it grows (a tree makes it WorldEdit's forest brush). */
    public String  featureId       = "minecraft:oak";
    /** Deform brush: WorldEdit's x/y/z assignments, in the brush's unit sphere. */
    public String  deformExpression = "y-=0.2";
    /** Heightmap brush: the image in buildpali/heightmaps, raise / erase / flatten, a random turn per dab. */
    public String  heightmapImage  = "";
    /** Image brush: how colours no block has are mixed (the word of a BlockPicture mixing). */
    public String  imageDither     = "none";
    /** Image brush: a mask naming the building blocks to paint with; blank for concrete, wool and terracotta. */
    public String  imagePalette    = "";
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

    /** 블록을 놓는 브러시(구/원기둥)인지 — 좌표 지정 명령이 가능한 종류. */
    public boolean isBlockBrush() {
        return "sphere".equals(brushType) || "cyl".equals(brushType) || "cylinder".equals(brushType);
    }

    /** 이 activeTool이 좌드래그 연속 적용을 지원하는지 (뷰포트 좌드래그를 도구가 소비). */
    public boolean isDragPaintTool() {
        return "shape".equals(activeTool) || "left_brush".equals(activeTool) || "region_select".equals(activeTool)
            || "biome_paint".equals(activeTool) || "tree_plant".equals(activeTool) || "freehand_select".equals(activeTool)
            || "clentaminator".equals(activeTool) || "lasso_select".equals(activeTool);
    }

    /** 실제 월드를 편집하는 드래그 도구인지 (undo 스트로크 그룹화 대상). */
    public boolean isPaintEditTool() {
        return "shape".equals(activeTool) || "left_brush".equals(activeTool);
    }

    /** 뷰포트 드래그로 선택 상자(pos1→pos2)를 잡는 도구 arm. */
    public void activateBoxSelectTool() {
        this.activeTool = "region_select";
        showToast(Text.translatable("gui.tool_state.region_select").getString(), false);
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

    /** Blueprint placement */
    public void armPastePlacement() {
        deactivateActiveTool();
        this.activeTool = "paste_place";
        showToast(Text.translatable("gui.tool_state.paste_place").getString(), false);
    }

    /** Lasso select: the clicked blocks, in order; "finish" makes their polygon the selection. */
    public final List<BlockPos> lassoPoints = new ArrayList<>();
    /** How many blocks up from the lowest clicked point the lasso selection reaches. */
    public int lassoHeight = 8;

    /** Path tool: its points in click order, how thick the path is, and how tight it curves. */
    public final List<BlockPos> pathPoints = new ArrayList<>();
    public int pathThickness = 0;
    public double pathTension = 0.5;
    /** A flat path: its widths at both ends, on the ground or at the points' height, and smoothed or not. */
    public boolean pathFlat = false;
    public int pathWidth = 3;
    public int pathEndWidth = 3;
    public boolean pathGround = true;
    public boolean pathSmooth = false;

    /** The flat path's options as {@code /bp generate path line} takes them; empty for a round one. */
    public String pathOptions() {
        if (!pathFlat) return "";
        return "width=" + (pathWidth == pathEndWidth ? pathWidth : pathWidth + ".." + pathEndWidth)
            + (pathGround ? " ground=true" : "") + (pathSmooth ? " smooth=true" : "");
    }

    public void activatePathTool() {
        deactivateActiveTool();
        pathPoints.clear();
        this.activeTool = "path";
        showToast(Text.translatable("gui.tool_state.path").getString(), false);
    }

    /** Slope tool: its first point (the ground block clicked), and the options of {@code /bp generate slope}. */
    public BlockPos slopeStart = null;
    public int slopeWidth = 5;
    public double slopeSides = 1;
    public boolean slopeFill = true, slopeCut = true, slopeSmooth = false;
    /** The surface in the material in hand; else the ground keeps its own. */
    public boolean slopeMaterial = false;

    public void activateSlopeTool() {
        deactivateActiveTool();
        slopeStart = null;
        this.activeTool = "slope";
        showToast(Text.translatable("gui.tool_state.slope").getString(), false);
    }

    /** Display entities (the block panel): what the next one is, and which one is picked. */
    /** The left dock shows the entity workspace: no block tool is in the hand and clicks pick entities. */
    public boolean entityWorkspace = false;
    /** In it, clicks place the chosen kind ({@link #displayKind}) instead. */
    public boolean entityPlacing = false;

    /** Into the entity workspace (the block tool is put down) or back to the block tools. */
    public void setEntityWorkspace(boolean on) {
        entityWorkspace = on;
        if (on) deactivateActiveTool();
        else entityPlacing = false;
    }

    public String displayKind = "block";
    public String displayContent = "stone";
    public int displayScaleTenths = 10;
    public int displayYaw = 0;
    /** The next text display's lines: left, center or right. */
    public String displayAlign = "center";

    /** Whether dragging the entity gizmo rests a little on each of its steps. */
    public boolean gizmoRests = true;
    /** Whether the single-entity gizmo's move and rotate handles follow world axes (false = entity local axes). */
    public boolean gizmoWorldSpace = false;
    /** Steps of the entity gizmo: blocks, degrees and times the size. */
    public double gizmoMoveStep = 0.0625, gizmoTurnStep = 15.0, gizmoSizeStep = 0.05;

    /** The inspector stays on its panel (and on {@link #inspectorBlock}) whatever is picked next. */
    public boolean inspectorPinned = false;
    /** The block the inspector is held on; null: the one looked at. */
    public BlockPos inspectorBlock = null;

    /** Freehand select: the selection brush's radius. */
    public int freehandRadius = 3;
    /** The freehand stroke's last dab (the next fills the line from it). */
    public BlockPos freehandLast;
    /** The selection tools' (magic, freehand, lasso) mode: "new", "union", "subtract" or "intersect". */
    public String selToolMode = "new";
    /** Effective selection combine mode latched when the current selection stroke began, or null between strokes. */
    public transient String activeStrokeSelMode = null;
    /** Magic select: join any non-air block (not only the clicked kind); join at edges and corners too; its limit. */
    public boolean magicAnyBlock = false, magicEdges = false;
    public int magicLimitK = 50;
    /** The magic select's compare when not "any": "block" (any state), "state" (the same state), "solid". */
    public String magicCompare = "block";
    /** How far a join reaches (1 touching; more jumps gaps), on the surface only, up / down only ("all", "up", "down"). */
    public int magicRange = 1;
    public boolean magicSurface = false;
    public String magicDir = "all";

    /** The magic select's options as the words the server and the preview both read (ConnectedSelector.parse). */
    public String magicWords() {
        var c = magicAnyBlock ? dev.buildpali.core.logic.edit.ConnectedSelector.Compare.ANY
            : "state".equals(magicCompare) ? dev.buildpali.core.logic.edit.ConnectedSelector.Compare.STATE
            : "solid".equals(magicCompare) ? dev.buildpali.core.logic.edit.ConnectedSelector.Compare.SOLID
            : dev.buildpali.core.logic.edit.ConnectedSelector.Compare.BLOCK;
        var d = "up".equals(magicDir) ? dev.buildpali.core.logic.edit.ConnectedSelector.Direction.UP
            : "down".equals(magicDir) ? dev.buildpali.core.logic.edit.ConnectedSelector.Direction.DOWN
            : dev.buildpali.core.logic.edit.ConnectedSelector.Direction.ALL;
        return dev.buildpali.core.logic.edit.ConnectedSelector.words(c, magicEdges ? dev.buildpali.core.logic.edit.ConnectedSelector.Connect.CORNER
            : dev.buildpali.core.logic.edit.ConnectedSelector.Connect.FACE, magicRange, magicSurface, d);
    }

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

    /** The object scan's reach each way from the block clicked (the server takes 5 to 50). */
    public int objectScanRadius = 16;

    /** The object scan: a click scans round the block clicked (it scanned round the player, from a button). */
    public void activateObjectScanTool() {
        deactivateActiveTool();
        this.activeTool = "object_scan";
        showToast(Text.translatable("gui.tool_state.object_scan").getString(), false);
    }

    // ── 3D 직선 (Line) & 현수선 (Catenary) 뷰포트 도구 ───
    public BlockPos lineStart = null;
    public String linePattern = "stone";

    public BlockPos catenaryStart = null;
    public double catenarySlack = 1.2;
    public int catenaryThickness = 0;
    public String catenaryPattern = "chain";

    // ── 그라데이션 그리기 도구 ───
    /** The gradient tool's start point (its first click), or null. */
    public BlockPos gradientA = null;
    public boolean gradientSphere = false;
    /** 0 even, 1 eased at both ends, 2 at the start, 3 at the end (#gradient's [smooth], [in], [out]). */
    public int gradientCurve = 0;
    public boolean gradientCut = false;
    public boolean gradientDither = false;
    /** Fill empty cells of the selection too (else only the blocks already there are repainted). */
    public boolean gradientFill = false;
    public String gradientFrom = "minecraft:stone";
    public String gradientTo = "minecraft:deepslate";
    public int gradientSteps = 5;
    public String gradientAxis = "y";
    public final String[] gradientMultiStops = {"deepslate_tiles", "deepslate", "tuff", "stone", "smooth_stone"};
    public boolean gradientMultiDither = true;
    /** The blocks the gradient runs through; null: a ladder from gradientFrom to gradientTo, picked at the second click. */
    public List<String> gradientStops = null;

    // ── 편집 작업(OperationsPanelView) SSOT 상태 (리사이즈/탭 전환 시 값 유지) ──
    public int editHollowThickness = 1;
    public String editReplaceFrom = "stone";
    public String editReplaceTo = "dirt";
    public int editReplaceRadius = 0;
    public int editFloraDensity = 50;
    public int editSmoothIterations = 2;
    public int editDistortStrength = 2;
    public int editDistortScale = 8;
    public int editShatterPieces = 12;
    public int editShatterCrack = 1;
    public String editAutoshadePalette = "deepslate,cobblestone,stone,andesite,diorite";
    public int editRemoveMobsRadius = 30;

    /** The maze tool: its options in the tool column, its preview on the selection, a click makes it. */
    public void activateMazeTool() {
        deactivateActiveTool();
        this.activeTool = "maze";
        MazePreview.fixSeed();
        showToast(Text.translatable("gui.toast.maze_tool_active").getString(), false);
    }

    public void activateGradientTool() {
        deactivateActiveTool();
        gradientA = null;
        this.activeTool = "gradient";
        showToast(Text.translatable("gui.toast.gradient_tool_active").getString(), false);
    }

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

    public void activateMagicSelectTool() {
        deactivateActiveTool();
        this.activeTool = "magic_select";
        showToast(Text.translatable("gui.tool_state.magic_select").getString(), false);
    }

    public void deactivateActiveTool() {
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
}
