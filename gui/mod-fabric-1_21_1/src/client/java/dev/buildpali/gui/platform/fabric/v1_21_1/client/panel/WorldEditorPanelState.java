package dev.buildpali.gui.platform.fabric.v1_21_1.client.panel;

import java.util.ArrayList;
import java.util.List;

/**
 * 월드 에디터 패널 상태 보관 클래스
 * SHAPE / SELECTION / CLIPBOARD / HISTORY / TERRAIN / IO / AI / SETTINGS
 * 각 DockablePanel 인스턴스가 소유하고, 사용자 인터랙션 상태를 지속시킨다.
 */
public class WorldEditorPanelState {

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

    // ═══════════════════════════════════════════════════
    //  공통: 스크롤 오프셋
    // ═══════════════════════════════════════════════════
    public int scrollY = 0;
}

