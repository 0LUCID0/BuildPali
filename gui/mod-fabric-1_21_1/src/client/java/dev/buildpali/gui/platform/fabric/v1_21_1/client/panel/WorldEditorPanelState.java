package dev.buildpali.gui.platform.fabric.v1_21_1.client.panel;

import java.util.ArrayList;
import java.util.List;

/**
 * Root aggregator for world editor panel states.
 * Decomposes state into dedicated domain components (Shape, Terrain, IO, AI, Ops, Gen, Mask/Biome, MeshDeform).
 */
public class WorldEditorPanelState {

    private static WorldEditorPanelState INSTANCE;

    public static WorldEditorPanelState get() {
        if (INSTANCE == null) {
            INSTANCE = new WorldEditorPanelState();
        }
        return INSTANCE;
    }

    public WorldEditorPanelState() {
        INSTANCE = this;
    }

    // ── Dedicated Domain States ─────────────────────────
    public final ShapePanelState            shape            = ShapePanelState.get();
    public final TerrainPanelState          terrain          = TerrainPanelState.get();
    public final IoPanelState               io               = IoPanelState.get();
    public final AiPanelState               ai               = AiPanelState.get();
    public final OperationsPanelState       ops              = OperationsPanelState.get();
    public final GeneratePanelState         gen              = GeneratePanelState.get();
    public final MaskPatternBiomePanelState maskPatternBiome = MaskPatternBiomePanelState.get();
    public final BrushPanelState            brush            = BrushPanelState.get();
    public final SelectionPanelState        sel              = SelectionPanelState.get();
    public final MeshDeformPanelState       meshDeform       = MeshDeformPanelState.get();

    // ── Common Layout State ─────────────────────────────
    public int scrollY = 0;

    // ── Common History / Settings UI State ──────────────
    public List<String> historyItems          = new ArrayList<>();
    public String       historySnapName       = "";
    public boolean      historySnapFocused    = false;
    public int          historySnapCursor     = 0;

    public boolean settingsPreviewEnabled     = true;
    public boolean settingsAutoSave           = true;
    public double  settingsSpeed              = 1.0;
    public boolean settingsFastMode           = false;
    public String  settingsLimitStr           = "";
    public boolean settingsLimitFocused       = false;
    public int     settingsLimitCursor        = 0;

    // ── Re-exported Static Constants for Backward Compatibility ──
    public static final String[] SHAPE_TYPE_LABELS      = ShapePanelState.SHAPE_TYPE_LABELS;
    public static final String[] SHAPE_TYPE_IDS         = ShapePanelState.SHAPE_TYPE_IDS;
    public static final String[] MATERIAL_LABELS        = ShapePanelState.MATERIAL_LABELS;
    public static final String[] MATERIAL_IDS           = ShapePanelState.MATERIAL_IDS;

    public static final String[] BRUSH_LABELS           = TerrainPanelState.BRUSH_LABELS;
    public static final String[] BRUSH_IDS              = TerrainPanelState.BRUSH_IDS;

    public static final String[] FORMAT_LABELS          = IoPanelState.FORMAT_LABELS;

    public static final String[] SEL_MODE_LABELS        = SelectionPanelState.SEL_MODE_LABELS;
    public static final String[] SEL_MODE_IDS           = SelectionPanelState.SEL_MODE_IDS;

    public static final String[] MESH_OP_IDS            = MeshDeformPanelState.MESH_OP_IDS;
    public static final String[] MESH_FALLOFF_IDS       = MeshDeformPanelState.MESH_FALLOFF_IDS;
    public static final String[] MESH_SHAPE_IDS         = MeshDeformPanelState.MESH_SHAPE_IDS;

    public static final String[] OPS_DIRECTION_LABELS   = OperationsPanelState.OPS_DIRECTION_LABELS;
    public static final String[] OPS_DIRECTION_IDS      = OperationsPanelState.OPS_DIRECTION_IDS;

    public static final String[] BRUSH_TYPE_LABELS      = BrushPanelState.BRUSH_TYPE_LABELS;
    public static final String[] BRUSH_TYPE_IDS         = BrushPanelState.BRUSH_TYPE_IDS;

    public static final String[] GEN_TREE_LABELS        = GeneratePanelState.GEN_TREE_LABELS;
    public static final String[] GEN_TREE_IDS           = GeneratePanelState.GEN_TREE_IDS;
    public static final String[] GEN_NOISE_LABELS       = GeneratePanelState.GEN_NOISE_LABELS;
    public static final String[] GEN_NOISE_IDS          = GeneratePanelState.GEN_NOISE_IDS;
    public static final String[] GEN_MAZE_ALGO_LABELS   = GeneratePanelState.GEN_MAZE_ALGO_LABELS;
    public static final String[] GEN_MAZE_ALGO_IDS      = GeneratePanelState.GEN_MAZE_ALGO_IDS;

    public static final String[] MASK_PRESET_LABELS     = MaskPatternBiomePanelState.MASK_PRESET_LABELS;
    public static final String[] MASK_PRESET_VALUES     = MaskPatternBiomePanelState.MASK_PRESET_VALUES;
    public static final String[] PATTERN_COMMON_BLOCKS  = MaskPatternBiomePanelState.PATTERN_COMMON_BLOCKS;
    public static final String[] BIOME_LABELS           = MaskPatternBiomePanelState.BIOME_LABELS;
    public static final String[] BIOME_IDS              = MaskPatternBiomePanelState.BIOME_IDS;

    public static String[] getDynamicBiomeIds() {
        return MaskPatternBiomePanelState.getDynamicBiomeIds();
    }

    public static class AiChatMessage extends AiPanelState.AiChatMessage {
        public AiChatMessage(String role, String text) {
            super(role, text);
        }
    }

    // ── Direct Field Delegations / Aliases ──────────────
    public int    shapeTypeIndex     = shape.shapeTypeIndex;
    public int    shapeMaterialIndex = shape.shapeMaterialIndex;
    public double shapeRadius        = shape.shapeRadius;
    public double shapeHeight        = shape.shapeHeight;

    public int    terrainBrushIndex  = terrain.terrainBrushIndex;
    public double terrainSize        = terrain.terrainSize;
    public double terrainStrength    = terrain.terrainStrength;

    public int          ioFormatIndex     = io.ioFormatIndex;
    public String       ioFileName        = io.ioFileName;
    public List<String> ioFileList        = io.ioFileList;
    public int          ioSelectedFile    = io.ioSelectedFile;
    public boolean      ioFileNameFocused = io.ioFileNameFocused;
    public int          ioCursorPos       = io.ioCursorPos;
    public int          ioSelectionStart  = io.ioSelectionStart;
    public int          ioSelectionEnd    = io.ioSelectionEnd;
    public boolean      ioMouseSelecting  = io.ioMouseSelecting;
    public String       ioVerifyFile      = io.ioVerifyFile;
    public boolean      ioVerifyFocused   = io.ioVerifyFocused;
    public int          ioVerifyCursor    = io.ioVerifyCursor;

    public String  opsFillBlock        = ops.opsFillBlock;
    public boolean opsFillFocused      = ops.opsFillFocused;
    public int     opsFillCursor       = ops.opsFillCursor;
    public String  opsReplaceFrom      = ops.opsReplaceFrom;
    public boolean opsReplaceFocused   = ops.opsReplaceFocused;
    public int     opsReplaceCursor    = ops.opsReplaceCursor;
    public String  opsReplaceTo        = ops.opsReplaceTo;
    public boolean opsReplaceToFocused = ops.opsReplaceToFocused;
    public int     opsReplaceToCount   = ops.opsReplaceToCount;
    public double  opsHollowThickness  = ops.opsHollowThickness;
    public int     opsStackCount       = ops.opsStackCount;
    public int     opsStackDirIndex    = ops.opsStackDirIndex;
    public int     opsMoveAmount       = ops.opsMoveAmount;
    public int     opsMoveDirIndex     = ops.opsMoveDirIndex;
    public int     opsSmoothIter       = ops.opsSmoothIter;
    public String  opsDeformExpr       = ops.opsDeformExpr;
    public boolean opsDeformFocused    = ops.opsDeformFocused;
    public int     opsDeformCursor     = ops.opsDeformCursor;
    public int     objMoveStep         = ops.objMoveStep;
    public int     objRepeatCount      = ops.objRepeatCount;
    public String  objReplaceFrom      = ops.objReplaceFrom;
    public String  objReplaceTo        = ops.objReplaceTo;
    public boolean objReplaceFromFocused = ops.objReplaceFromFocused;
    public boolean objReplaceToFocused   = ops.objReplaceToFocused;

    public int selShiftAmount = sel.selShiftAmount;
    public String regionInfoText     = sel.regionInfoText;
    public String regionDistrText    = sel.regionDistrText;
    public String regionCountQuery   = sel.regionCountQuery;
    public boolean regionCountFocused = sel.regionCountFocused;
    public int     regionCountCursor  = sel.regionCountCursor;
    public List<String> regionDistrLines = sel.regionDistrLines;

    public String[] patternSlots    = maskPatternBiome.patternSlots;
    public double[] patternWeights  = maskPatternBiome.patternWeights;
    public int      patternSelected = maskPatternBiome.patternSelected;
    public boolean  patternFocused  = maskPatternBiome.patternFocused;
    public int      patternCursor   = maskPatternBiome.patternCursor;

    public String buildPatternExpr() {
        return maskPatternBiome.buildPatternExpr();
    }

    public int     biomeSelectedIndex  = maskPatternBiome.biomeSelectedIndex;
    public String  biomeSearchQuery    = maskPatternBiome.biomeSearchQuery;
    public boolean biomeSearchFocused  = maskPatternBiome.biomeSearchFocused;
    public int     biomeSearchCursor   = maskPatternBiome.biomeSearchCursor;
    public boolean biomeReplaceMode    = maskPatternBiome.biomeReplaceMode;

    public int[] filteredBiomeIndices() {
        return maskPatternBiome.filteredBiomeIndices();
    }
}
