package dev.buildpali.gui.editor;

/**
 * 에디터 도구 모드 — 베드락 에디터처럼 각 도구가 독립된 모드.
 */
public enum EditorTool {
    SELECT   ("선택",    "minecraft:wooden_sword",   "영역 선택, 확대/축소"),
    DRAW     ("블록",    "minecraft:grass_block",    "블록 그리기"),
    FILL     ("채우기",  "minecraft:water_bucket",   "영역 채우기"),
    SHAPE    ("도형",    "minecraft:compass",        "구, 원기둥 등 도형 생성"),
    TERRAIN  ("지형",    "minecraft:grass",          "지형 브러시"),
    CLIPBOARD("클립보드","minecraft:book",           "복사, 붙여넣기"),
    AI       ("AI",     "minecraft:nether_star",    "AI 건축 어시스턴트"),
    IO       ("파일",    "minecraft:paper",          "스키매틱 저장/불러오기");

    public final String label;
    public final String iconItem;
    public final String tooltip;

    EditorTool(String label, String iconItem, String tooltip) {
        this.label = label;
        this.iconItem = iconItem;
        this.tooltip = tooltip;
    }
}

