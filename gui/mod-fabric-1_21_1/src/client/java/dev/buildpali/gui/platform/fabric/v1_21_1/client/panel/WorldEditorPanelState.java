package dev.buildpali.gui.platform.fabric.v1_21_1.client.panel;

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
    public static final String[] SHAPE_TYPE_LABELS = {"구", "원기둥", "원뿔", "피라미드", "토러스", "반구", "돔"};
    public static final String[] SHAPE_TYPE_IDS    = {"sphere", "cylinder", "cone", "pyramid", "torus", "hemisphere", "dome"};
    public static final String[] MATERIAL_LABELS   = {"돌", "원목", "나뭇잎", "유리", "벽돌", "모래", "흙", "금", "다이아", "쿼츠"};
    public static final String[] MATERIAL_IDS      = {"stone", "oak_log", "oak_leaves", "glass", "bricks", "sand", "dirt", "gold_block", "diamond_block", "quartz_block"};

    public int    shapeTypeIndex     = 0;
    public int    shapeMaterialIndex = 0;
    public double shapeRadius        = 10.0;
    public double shapeHeight        = 10.0;

    // ═══════════════════════════════════════════════════
    //  TERRAIN 패널 상태
    // ═══════════════════════════════════════════════════
    public static final String[] BRUSH_LABELS = {"부드럽게", "침식", "올리기", "내리기"};
    public static final String[] BRUSH_IDS    = {"smooth",   "erode",  "raise",   "lower"};

    public int    terrainBrushIndex = 0;
    public double terrainSize       = 10.0;
    public double terrainStrength   = 1.0;

    // ═══════════════════════════════════════════════════
    //  IO 패널 상태
    // ═══════════════════════════════════════════════════
    public static final String[] FORMAT_LABELS = {".nbt", ".schematic", "구조물(.nbt)"};

    public int          ioFormatIndex  = 0;
    public String       ioFileName     = "new_structure";
    public List<String> ioFileList     = new ArrayList<>(List.of(
            "structure_01.nbt", "castle_template.schematic", "bridge_design.nbt"));
    public int          ioSelectedFile = -1;
    public boolean      ioFileNameFocused = false;
    public int          ioCursorPos = ioFileName.length();
    public int          ioSelectionStart = -1;
    public int          ioSelectionEnd = -1;
    public boolean      ioMouseSelecting = false;

    // ═══════════════════════════════════════════════════
    //  AI 패널 상태
    // ═══════════════════════════════════════════════════
    public static final String[] STYLE_LABELS = {"현대식", "중세식", "동양식", "판타지", "미니멀", "산업식", "자연친화"};
    public static final String[] STYLE_IDS    = {"modern", "medieval", "asian", "fantasy", "minimalist", "industrial", "organic"};

    public int    aiStyleIndex = 0;
    public String aiPrompt     = "";
    public String aiStatus     = "대기 중";
    public boolean aiPromptFocused = false;
    /** AI 프롬프트 텍스트 커서 위치 */
    public int    aiCursorPos  = 0;
    public int    aiSelectionStart = -1;
    public int    aiSelectionEnd = -1;

    // AI 채팅 히스토리
    public List<AiChatMessage> aiChatHistory = new ArrayList<>(List.of(
        new AiChatMessage("ai", "안녕하세요! BuildPali AI 어시스턴트입니다. 무엇을 도와드릴까요?")
    ));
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
    public List<String> historyItems = new ArrayList<>(List.of(
            "도형 생성: 구 (radius=10)",
            "선택 영역 확대: 5칸",
            "복사 작업: 50개 블록",
            "붙여넣기",
            "회전: 90도"));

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
    public static final String[] SEL_MODE_LABELS = {"직육면체", "구형", "원통", "타원체"};
    public static final String[] SEL_MODE_IDS    = {"cuboid", "sphere", "cylinder", "ellipsoid"};
    public int selModeIndex = 0;

    // ═══════════════════════════════════════════════════
    //  MESH DEFORM 패널 상태
    // ═══════════════════════════════════════════════════
    public static final String[] MESH_OP_IDS      = {"raise","lower","smooth","spike","flatten"};
    public static final String[] MESH_FALLOFF_IDS = {"cosine","gaussian","linear","sharp"};

    public int     meshDeformOpIndex      = 0;   // raise by default
    public int     meshDeformFalloffIndex = 0;   // cosine by default
    public double  meshDeformRadius       = 10.0;
    public double  meshDeformStrength     = 5.0;
    public String  meshDeformMaterial     = "grass_block";
    public boolean meshDeformMatFocused   = false;
    public int     meshDeformMatCursor    = 11;

    // ═══════════════════════════════════════════════════
    //  공통: 스크롤 오프셋
    // ═══════════════════════════════════════════════════
    public int scrollY = 0;

    // ═══════════════════════════════════════════════════
    //  OPERATIONS 패널 상태
    // ═══════════════════════════════════════════════════
    public static final String[] OPS_DIRECTION_LABELS = {"북(N)", "남(S)", "동(E)", "서(W)", "위(U)", "아래(D)"};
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
    public static final String[] BRUSH_TYPE_LABELS = {"구형", "원통형", "평탄화", "부드럽게", "침식", "중력", "높이맵", "눈덮기"};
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
    public static final String[] GEN_TREE_LABELS  = {"참나무","자작나무","소나무","정글나무","아카시아","흑색오크","대나무","버섯"};
    public static final String[] GEN_TREE_IDS     = {"oak","birch","spruce","jungle","acacia","dark_oak","bamboo","mushroom"};
    public static final String[] GEN_NOISE_LABELS = {"펄린","심플렉스","리지드","빌로우","보로노이"};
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
    public static final String[] MASK_PRESET_LABELS = {"돌류", "흙류", "공기", "수분", "나무류", "사용자 정의"};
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
    public static final String[] BIOME_LABELS = {
        "평원","사막","삼림","타이가","늪지","정글","눈덮인평원","사바나",
        "배드랜드","산악","바다","강","버섯섬","네더황무지","소울샌드밸리",
        "크림슨숲","뒤틀린숲","엔드황무지","체리숲","맹그로브늪"
    };
    public static final String[] BIOME_IDS = {
        "minecraft:plains","minecraft:desert","minecraft:forest","minecraft:taiga",
        "minecraft:swamp","minecraft:jungle","minecraft:snowy_plains","minecraft:savanna",
        "minecraft:badlands","minecraft:windswept_hills","minecraft:ocean","minecraft:river",
        "minecraft:mushroom_fields","minecraft:nether_wastes","minecraft:soul_sand_valley",
        "minecraft:crimson_forest","minecraft:warped_forest","minecraft:the_end",
        "minecraft:cherry_grove","minecraft:mangrove_swamp"
    };

    public int     biomeSelectedIndex  = 0;
    public String  biomeSearchQuery    = "";
    public boolean biomeSearchFocused  = false;
    public int     biomeSearchCursor   = 0;
    public boolean biomeReplaceMode    = false; // false=set, true=fill

    /** 검색 필터링 결과 */
    public int[] filteredBiomeIndices() {
        if (biomeSearchQuery.isEmpty()) {
            int[] all = new int[BIOME_LABELS.length];
            for (int i = 0; i < all.length; i++) all[i] = i;
            return all;
        }
        List<Integer> result = new ArrayList<Integer>();
        String q = biomeSearchQuery.toLowerCase();
        for (int i = 0; i < BIOME_LABELS.length; i++) {
            if (BIOME_LABELS[i].contains(q) || BIOME_IDS[i].contains(q)) result.add(i);
        }
        int[] arr = new int[result.size()];
        for (int i = 0; i < arr.length; i++) arr[i] = result.get(i);
        return arr;
    }

    // ═══════════════════════════════════════════════════
    //  GENERATE 패널 - 미로/파일높이맵/레이어 추가 상태
    // ═══════════════════════════════════════════════════
    public static final String[] GEN_MAZE_ALGO_LABELS = {"DFS","프림","크루스칼","BSP","성장","분할","엘러"};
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
    public String regionInfoText     = "선택 영역 없음";
    public String regionDistrText    = "(분포 정보 없음)";
    public String regionCountQuery   = "stone";
    public boolean regionCountFocused = false;
    public int     regionCountCursor  = 5;
    public List<String> regionDistrLines = new ArrayList<String>(Arrays.asList(
        "stone: 42%", "dirt: 18%", "gravel: 10%", "other: 30%"
    ));
}

