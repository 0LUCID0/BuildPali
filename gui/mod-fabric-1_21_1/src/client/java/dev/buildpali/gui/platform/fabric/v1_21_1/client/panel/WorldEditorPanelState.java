package dev.buildpali.gui.platform.fabric.v1_21_1.client.panel;

import net.minecraft.text.Text;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * 월드 에디터 패널 상태 보관 클래스
 * SHAPE / SELECTION / CLIPBOARD / HISTORY / TERRAIN / IO / AI / SETTINGS
 * 각 DockablePanel 인스턴스가 소유하고, 사용자 인터랙션 상태를 지속시킨다.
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

    // ═══════════════════════════════════════════════════
    //  SHAPE 패널 상태
    // ═══════════════════════════════════════════════════
    public static String[] getShapeTypeLabels() {
        return new String[]{
            Text.translatable("gui.shape.type.sphere").getString(),
            Text.translatable("gui.shape.type.cylinder").getString(),
            Text.translatable("gui.shape.type.cone").getString(),
            Text.translatable("gui.shape.type.pyramid").getString(),
            Text.translatable("gui.shape.type.torus").getString(),
            Text.translatable("gui.shape.type.hemisphere").getString(),
            Text.translatable("gui.shape.type.dome").getString()
        };
    }
    public static final String[] SHAPE_TYPE_LABELS = getShapeTypeLabels();
    public static final String[] SHAPE_TYPE_IDS    = {"sphere", "cylinder", "cone", "pyramid", "torus", "hemisphere", "dome"};

    public static String[] getMaterialLabels() {
        return new String[]{
            Text.translatable("gui.material.stone").getString(),
            Text.translatable("gui.material.oak_log").getString(),
            Text.translatable("gui.material.oak_leaves").getString(),
            Text.translatable("gui.material.glass").getString(),
            Text.translatable("gui.material.bricks").getString(),
            Text.translatable("gui.material.sand").getString(),
            Text.translatable("gui.material.dirt").getString(),
            Text.translatable("gui.material.gold").getString(),
            Text.translatable("gui.material.diamond").getString(),
            Text.translatable("gui.material.quartz").getString()
        };
    }
    public static final String[] MATERIAL_LABELS   = getMaterialLabels();
    public static final String[] MATERIAL_IDS      = {"stone", "oak_log", "oak_leaves", "glass", "bricks", "sand", "dirt", "gold_block", "diamond_block", "quartz_block"};

    public int    shapeTypeIndex     = 0;
    public int    shapeMaterialIndex = 0;
    public double shapeRadius        = 10.0;
    public double shapeHeight        = 10.0;

    // ═══════════════════════════════════════════════════
    //  TERRAIN 패널 상태
    // ═══════════════════════════════════════════════════
    public static String[] getBrushLabels() {
        return new String[]{
            Text.translatable("gui.brush.mode.smooth").getString(),
            Text.translatable("gui.brush.mode.erode").getString(),
            Text.translatable("gui.brush.mode.raise").getString(),
            Text.translatable("gui.brush.mode.lower").getString()
        };
    }
    public static final String[] BRUSH_LABELS = getBrushLabels();
    public static final String[] BRUSH_IDS    = {"smooth",   "erode",  "raise",   "lower"};

    public int    terrainBrushIndex = 0;
    public double terrainSize       = 10.0;
    public double terrainStrength   = 1.0;

    // ═══════════════════════════════════════════════════
    //  IO 패널 상태
    // ═══════════════════════════════════════════════════
    public static final String[] FORMAT_LABELS = {".nbt", ".schematic"};

    public int          ioFormatIndex  = 0;
    public String       ioFileName     = "new_structure";
    public List<String> ioFileList     = new ArrayList<>();
    public int          ioSelectedFile = -1;
    public boolean      ioFileNameFocused = false;
    public int          ioCursorPos = ioFileName.length();
    public int          ioSelectionStart = -1;
    public int          ioSelectionEnd = -1;
    public boolean      ioMouseSelecting = false;

    // ═══════════════════════════════════════════════════
    //  AI 패널 상태
    // ═══════════════════════════════════════════════════
    public String aiPrompt     = "";
    public String aiStatus     = "Idle";
    public boolean aiPromptFocused = false;
    /** AI 프롬프트 텍스트 커서 위치 */
    public int    aiCursorPos  = 0;
    public int    aiSelectionStart = -1;
    public int    aiSelectionEnd = -1;

    // AI 채팅 히스토리
    public List<AiChatMessage> aiChatHistory = new ArrayList<>();
    public int aiChatScrollOffset = 0;

    public static class AiChatMessage {
        public String role; // "user" or "ai"
        public String text;
        public long timestamp;
        
        public AiChatMessage(String role, String text) {
            this.role = role;
            this.text = text;
            this.timestamp = System.currentTimeMillis();
        }
    }

    // ═══════════════════════════════════════════════════
    //  HISTORY 패널 상태
    // ═══════════════════════════════════════════════════
    public List<String> historyItems = new ArrayList<>();

    // ═══════════════════════════════════════════════════
    //  SETTINGS 패널 상태
    // ═══════════════════════════════════════════════════
    public boolean settingsPreviewEnabled = true;
    public boolean settingsAutoSave       = true;
    public double  settingsSpeed          = 1.0;

    // ── Fast mode / Limit (Settings 패널) ────────────────
    // (실제 상태는 EditorState에서, 여기서는 UI만)
    public boolean settingsFastMode = false;
    public String  settingsLimitStr = "";
    public boolean settingsLimitFocused = false;
    public int     settingsLimitCursor  = 0;

    // ── Verify (IO 패널) ─────────────────────────────────
    public String  ioVerifyFile        = "";
    public boolean ioVerifyFocused     = false;
    public int     ioVerifyCursor      = 0;

    // ── Snapshot (History 패널) ──────────────────────────
    public String  historySnapName     = "";
    public boolean historySnapFocused  = false;
    public int     historySnapCursor   = 0;

    // ── Sel Mode (Selection 패널) ────────────────────────
    public static String[] getSelModeLabels() {
        return new String[]{
            Text.translatable("gui.sel.mode.cuboid").getString(),
            Text.translatable("gui.sel.mode.sphere").getString(),
            Text.translatable("gui.sel.mode.cylinder").getString(),
            Text.translatable("gui.sel.mode.ellipsoid").getString()
        };
    }
    public static final String[] SEL_MODE_LABELS = getSelModeLabels();
    public static final String[] SEL_MODE_IDS    = {"cuboid", "sphere", "cylinder", "ellipsoid"};
    public int selModeIndex = 0;

    // ═══════════════════════════════════════════════════
    //  MESH DEFORM 패널 상태
    // ═══════════════════════════════════════════════════
    public static final String[] MESH_OP_IDS      = {"raise","lower","smooth","spike","flatten","inflate","pinch","carve","slope_paint","rock"};
    public static final String[] MESH_FALLOFF_IDS = {"cosine","gaussian","linear","sharp"};
    public static final String[] MESH_SHAPE_IDS   = {"sphere","cube","cylinder"};

    public int     meshDeformOpIndex      = 0;   // raise by default
    public int     meshDeformFalloffIndex = 0;   // cosine by default
    public int     meshDeformShapeIndex   = 0;   // sphere by default
    public double  meshDeformRadius       = 10.0;
    public double  meshDeformStrength     = 5.0;
    public String  meshDeformMaterial     = "grass_block";
    public boolean meshDeformMatFocused   = false;
    public int     meshDeformMatCursor    = 11;
    public String  meshDeformMask         = "";
    public boolean meshDeformMaskFocused  = false;
    public int     meshDeformMaskCursor   = 0;

    // ═══════════════════════════════════════════════════
    //  공통: 스크롤 오프셋
    // ═══════════════════════════════════════════════════
    public int scrollY = 0;

    // ═══════════════════════════════════════════════════
    //  OPERATIONS 패널 상태
    // ═══════════════════════════════════════════════════
    public static String[] getOpsDirectionLabels() {
        return new String[]{
            Text.translatable("gui.ops.dir.north").getString(),
            Text.translatable("gui.ops.dir.south").getString(),
            Text.translatable("gui.ops.dir.east").getString(),
            Text.translatable("gui.ops.dir.west").getString(),
            Text.translatable("gui.ops.dir.up").getString(),
            Text.translatable("gui.ops.dir.down").getString()
        };
    }
    public static final String[] OPS_DIRECTION_LABELS = getOpsDirectionLabels();
    public static final String[] OPS_DIRECTION_IDS    = {"north","south","east","west","up","down"};

    /** //fill, //replace, //overlay 등에 사용할 대상 블록 입력 */
    public String  opsFillBlock        = "stone";
    public boolean opsFillFocused      = false;
    public int     opsFillCursor       = 5;
    public String  opsReplaceFrom      = "stone";
    public boolean opsReplaceFocused   = false;
    public int     opsReplaceCursor    = 5;
    public String  opsReplaceTo        = "air";
    public boolean opsReplaceToFocused = false;
    public int     opsReplaceToCount   = 3;
    public double  opsHollowThickness  = 1.0;
    public int     opsStackCount       = 1;
    public int     opsStackDirIndex    = 4;   // 위(U)
    public int     opsMoveAmount       = 1;
    public int     opsMoveDirIndex     = 4;
    public int     opsSmoothIter       = 1;
    public String  opsDeformExpr       = "y+=sin(x*0.3)";
    public boolean opsDeformFocused    = false;
    public int     opsDeformCursor     = 0;

    // ═══════════════════════════════════════════════════
    //  BRUSH 패널 상태
    // ═══════════════════════════════════════════════════
    public static String[] getBrushTypeLabels() {
        return new String[]{
            Text.translatable("gui.brush.type.sphere").getString(),
            Text.translatable("gui.brush.type.cyl").getString(),
            Text.translatable("gui.brush.type.flatten").getString(),
            Text.translatable("gui.brush.type.smooth").getString(),
            Text.translatable("gui.brush.type.erode").getString(),
            Text.translatable("gui.brush.type.gravity").getString(),
            Text.translatable("gui.brush.type.heightmap").getString(),
            Text.translatable("gui.brush.type.snow").getString()
        };
    }
    public static final String[] BRUSH_TYPE_LABELS = getBrushTypeLabels();
    public static final String[] BRUSH_TYPE_IDS    = {"sphere","cyl","flatten","smooth","erode","gravity","heightmap","snow"};

    public int     brushTypeIndex    = 0;
    public int     brushRadius       = 5;
    public double  brushIntensity    = 1.0;
    public String  brushBlock        = "stone";
    public boolean brushBlockFocused = false;
    public int     brushBlockCursor  = 5;
    public boolean brushActive       = false;
    public double  brushFlattenH     = 64.0;

    // ═══════════════════════════════════════════════════
    //  GENERATE 패널 상태
    // ═══════════════════════════════════════════════════
    public static String[] getGenTreeLabels() {
        return new String[]{
            Text.translatable("gui.tree.oak").getString(),
            Text.translatable("gui.tree.birch").getString(),
            Text.translatable("gui.tree.spruce").getString(),
            Text.translatable("gui.tree.jungle").getString(),
            Text.translatable("gui.tree.acacia").getString(),
            Text.translatable("gui.tree.dark_oak").getString(),
            Text.translatable("gui.tree.bamboo").getString(),
            Text.translatable("gui.tree.mushroom").getString()
        };
    }
    public static final String[] GEN_TREE_LABELS  = getGenTreeLabels();
    public static final String[] GEN_TREE_IDS     = {"oak","birch","spruce","jungle","acacia","dark_oak","bamboo","mushroom"};

    public static String[] getGenNoiseLabels() {
        return new String[]{
            Text.translatable("gui.noise.perlin").getString(),
            Text.translatable("gui.noise.simplex").getString(),
            Text.translatable("gui.noise.ridged").getString(),
            Text.translatable("gui.noise.billow").getString(),
            Text.translatable("gui.noise.voronoi").getString()
        };
    }
    public static final String[] GEN_NOISE_LABELS = getGenNoiseLabels();
    public static final String[] GEN_NOISE_IDS    = {"perlin","simplex","ridged","billow","voronoi"};

    public int    genTreeIndex      = 0;
    public String genOreBlock       = "iron_ore";
    public double genOreSize        = 8.0;
    public double genOreCount       = 4.0;
    public int    genNoiseIndex     = 0;
    public double genNoiseScale     = 0.05;
    public String genHeightmapExpr  = "y<64?stone:air";
    public double genCaveDensity    = 0.5;
    public boolean genOreFocused    = false;
    public int     genOreCursor     = 8;
    public boolean genHeightFocused = false;
    public int     genHeightCursor  = 0;

    // ═══════════════════════════════════════════════════
    //  MASK 패널 상태
    // ═══════════════════════════════════════════════════
    public static String[] getMaskPresetLabels() {
        return new String[]{
            Text.translatable("gui.mask.preset.stone").getString(),
            Text.translatable("gui.mask.preset.dirt").getString(),
            Text.translatable("gui.mask.preset.air").getString(),
            Text.translatable("gui.mask.preset.water").getString(),
            Text.translatable("gui.mask.preset.wood").getString(),
            Text.translatable("gui.mask.preset.custom").getString()
        };
    }
    public static final String[] MASK_PRESET_LABELS = getMaskPresetLabels();
    public static final String[] MASK_PRESET_VALUES = {
        "#stone,cobblestone,smooth_stone,stone_bricks,mossy_stone_bricks",
        "#dirt,grass_block,coarse_dirt,podzol,rooted_dirt",
        "!#solid",
        "water,lava",
        "#logs,#leaves,#planks",
        ""
    };

    public int     maskPresetIndex    = 5;
    public String  maskCustomExpr     = "";
    public boolean maskCustomFocused  = false;
    public int     maskCustomCursor   = 0;
    public String  gmaskExpr          = "";
    public boolean gmaskFocused       = false;
    public int     gmaskCursor        = 0;
    public boolean maskEnabled        = false;
    public boolean gmaskEnabled       = false;

    // ═══════════════════════════════════════════════════
    //  PATTERN 패널 상태
    // ═══════════════════════════════════════════════════
    /** 최근 선택 블록 팔레트 (시각적 팔레트 슬롯) */
    public static final String[] PATTERN_COMMON_BLOCKS = {
        "stone","dirt","grass_block","sand","gravel","oak_planks","bricks",
        "stone_bricks","cobblestone","oak_log","oak_leaves","glass","white_wool",
        "terracotta","quartz_block","iron_block","gold_block","diamond_block",
        "obsidian","netherrack","end_stone","prismarine","purpur_block","hay_block"
    };

    /** 팔레트 슬롯별 블록 ID (최대 9개) */
    public String[] patternSlots    = new String[]{"stone","","","","","","","",""};
    /** 팔레트 슬롯별 가중치(%) */
    public double[] patternWeights  = new double[]{100, 0, 0, 0, 0, 0, 0, 0, 0};
    public int      patternSelected = 0;
    public boolean  patternFocused  = false;
    public int      patternCursor   = 0;

    /** 팔레트 표현식 생성 */
    public String buildPatternExpr() {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < 9; i++) {
            if (patternSlots[i] != null && !patternSlots[i].isEmpty() && patternWeights[i] > 0) {
                if (sb.length() > 0) sb.append(",");
                sb.append(String.format("%.0f%%%s", patternWeights[i], patternSlots[i]));
            }
        }
        return sb.length() > 0 ? sb.toString() : "stone";
    }

    // ═══════════════════════════════════════════════════
    //  BIOME 패널 상태
    // ═══════════════════════════════════════════════════
    public static String[] getBiomeLabels() {
        return new String[]{
            Text.translatable("gui.biome.plains").getString(),
            Text.translatable("gui.biome.desert").getString(),
            Text.translatable("gui.biome.forest").getString(),
            Text.translatable("gui.biome.taiga").getString(),
            Text.translatable("gui.biome.swamp").getString(),
            Text.translatable("gui.biome.jungle").getString(),
            Text.translatable("gui.biome.snowy_plains").getString(),
            Text.translatable("gui.biome.savanna").getString(),
            Text.translatable("gui.biome.badlands").getString(),
            Text.translatable("gui.biome.windswept_hills").getString(),
            Text.translatable("gui.biome.ocean").getString(),
            Text.translatable("gui.biome.river").getString(),
            Text.translatable("gui.biome.mushroom_fields").getString(),
            Text.translatable("gui.biome.nether_wastes").getString(),
            Text.translatable("gui.biome.soul_sand_valley").getString(),
            Text.translatable("gui.biome.crimson_forest").getString(),
            Text.translatable("gui.biome.warped_forest").getString(),
            Text.translatable("gui.biome.the_end").getString(),
            Text.translatable("gui.biome.cherry_grove").getString(),
            Text.translatable("gui.biome.mangrove_swamp").getString()
        };
    }
    public static final String[] BIOME_LABELS = getBiomeLabels();
    public static final String[] BIOME_IDS = {
        "minecraft:plains","minecraft:desert","minecraft:forest","minecraft:taiga",
        "minecraft:swamp","minecraft:jungle","minecraft:snowy_plains","minecraft:savanna",
        "minecraft:badlands","minecraft:windswept_hills","minecraft:ocean","minecraft:river",
        "minecraft:mushroom_fields","minecraft:nether_wastes","minecraft:soul_sand_valley",
        "minecraft:crimson_forest","minecraft:warped_forest","minecraft:the_end",
        "minecraft:cherry_grove","minecraft:mangrove_swamp"
    };

    public static String[] getDynamicBiomeIds() {
        String[] registered = dev.buildpali.gui.platform.fabric.v1_21_1.client.autocomplete.BiomeAutocomplete.getAllBiomes();
        if (registered != null && registered.length > 0) {
            return registered;
        }
        return BIOME_IDS;
    }

    public int     biomeSelectedIndex  = 0;
    public String  biomeSearchQuery    = "";
    public boolean biomeSearchFocused  = false;
    public int     biomeSearchCursor   = 0;
    public boolean biomeReplaceMode    = false; // false=set, true=fill

    /** 검색 필터링 결과 */
    public int[] filteredBiomeIndices() {
        String[] ids = getDynamicBiomeIds();
        if (biomeSearchQuery.isEmpty()) {
            int[] all = new int[ids.length];
            for (int i = 0; i < all.length; i++) all[i] = i;
            return all;
        }
        List<Integer> result = new ArrayList<Integer>();
        String q = biomeSearchQuery.toLowerCase();
        for (int i = 0; i < ids.length; i++) {
            String id = ids[i];
            String shortName = id.indexOf(':') >= 0 ? id.substring(id.indexOf(':') + 1) : id;
            if (shortName.toLowerCase().contains(q) || id.toLowerCase().contains(q)) {
                result.add(i);
            }
        }
        int[] arr = new int[result.size()];
        for (int i = 0; i < arr.length; i++) arr[i] = result.get(i);
        return arr;
    }

    // ═══════════════════════════════════════════════════
    //  GENERATE 패널 - 미로/파일높이맵/레이어 추가 상태
    // ═══════════════════════════════════════════════════
    public static String[] getGenMazeAlgoLabels() {
        return new String[]{
            "DFS",
            Text.translatable("gui.maze.prim").getString(),
            Text.translatable("gui.maze.kruskal").getString(),
            "BSP",
            Text.translatable("gui.maze.grow").getString(),
            Text.translatable("gui.maze.div").getString(),
            Text.translatable("gui.maze.eller").getString()
        };
    }
    public static final String[] GEN_MAZE_ALGO_LABELS = getGenMazeAlgoLabels();
    public static final String[] GEN_MAZE_ALGO_IDS    = {"dfs","prim","kruskal","bsp","grow","div","eller"};

    /** 미로 */
    public String  genMazeWallBlock      = "stone_bricks";
    public int     genMazeRoomSize       = 5;
    public int     genMazeWallThickness  = 1;
    public int     genMazeAlgoIndex      = 0;
    public boolean genMazeWallFocused    = false;
    public int     genMazeWallCursor     = 12;

    /** 파일 기반 높이맵 */
    public String  genHmFile             = "heightmap.png";
    public String  genHmPattern          = "stone";
    public int     genHmMaxHeight        = 128;
    public boolean genHmFileFocused      = false;
    public int     genHmFileCursor       = 14;
    public boolean genHmPatternFocused   = false;
    public int     genHmPatternCursor    = 5;

    /** 레이어 */
    public String  genLayersExpr         = "3*stone,2*dirt,1*grass_block";
    public boolean genLayersFocused      = false;
    public int     genLayersCursor       = 0;

    // ═══════════════════════════════════════════════════
    //  SELECTION 패널 추가 상태
    // ═══════════════════════════════════════════════════
    /** sel shift/inset/outset 공유 수량 */
    public int selShiftAmount = 1;
    public String regionInfoText     = Text.translatable("gui.panel.region.none").getString();
    public String regionDistrText    = Text.translatable("gui.panel.region.no_distr").getString();
    public String regionCountQuery   = "stone";
    public boolean regionCountFocused = false;
    public int     regionCountCursor  = 5;
    public List<String> regionDistrLines = new ArrayList<String>(Arrays.asList(
        "stone: 42%", "dirt: 18%", "gravel: 10%", "other: 30%"
    ));

    // ═══════════════════════════════════════════════════
    //  OBJECT 패널 상태
    // ═══════════════════════════════════════════════════
    public int objMoveStep = 1;
    public int objRepeatCount = 4;
    public String objReplaceFrom = "stone";
    public String objReplaceTo = "deepslate";
    public boolean objReplaceFromFocused = false;
    public boolean objReplaceToFocused = false;
}

