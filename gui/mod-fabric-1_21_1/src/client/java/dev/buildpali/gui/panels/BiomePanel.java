package dev.buildpali.gui.panels;

import dev.buildpali.gui.BasePanel;
import dev.buildpali.gui.integration.CommandBuilder;
import dev.buildpali.gui.widgets.*;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.text.Text;

/**
 * Biome Panel — 바이옴 검색, 선택, Set/Fill 적용
 */
public class BiomePanel extends BasePanel {

    private static final String[] BIOME_LABELS = {
        "평원","사막","삼림","타이가","늪지","정글","눈덮인평원","사바나",
        "배드랜드","산악","바다","강","버섯섬","네더황무지","소울샌드밸리",
        "크림슨숲","뒤틀린숲","엔드황무지","체리숲","맹그로브늪"
    };
    private static final String[] BIOME_IDS = {
        "minecraft:plains","minecraft:desert","minecraft:forest","minecraft:taiga",
        "minecraft:swamp","minecraft:jungle","minecraft:snowy_plains","minecraft:savanna",
        "minecraft:badlands","minecraft:windswept_hills","minecraft:ocean","minecraft:river",
        "minecraft:mushroom_fields","minecraft:nether_wastes","minecraft:soul_sand_valley",
        "minecraft:crimson_forest","minecraft:warped_forest","minecraft:the_end",
        "minecraft:cherry_grove","minecraft:mangrove_swamp"
    };

    private int selectedBiome = 0;
    private boolean fillMode = false;

    private TextInputWidget searchInput;
    private LabelWidget selectedLabel;

    public BiomePanel(int x, int y, int width, int height) {
        super(x, y, width, height);
    }

    @Override
    public void init() {
        if (initialized) return;
        initialized = true;

        int cx = x + 15, cw = width - 30, cy = y + 15;
        int half = (cw - 8) / 2;

        // 검색
        addWidget(new LabelWidget(cx, cy, "▶ 바이옴 검색", 0xFFFFAA00));
        cy += 16;
        searchInput = new TextInputWidget(cx, cy, cw, 20, Text.literal(""));
        addWidget(searchInput);
        cy += 32;

        // 바이옴 목록 (스크롤 없는 버튼 그리드)
        addWidget(new LabelWidget(cx, cy, "▶ 바이옴 선택", 0xFFFFAA00));
        cy += 16;
        int cols = 2, bw = (cw - 8) / 2;
        for (int i = 0; i < BIOME_LABELS.length; i++) {
            final int idx = i;
            int col = i % cols, row = i / cols;
            int bx = cx + col * (bw + 8);
            int by = cy + row * 22;
            addWidget(new ButtonWidget(bx, by, bw, 18, Text.literal(BIOME_LABELS[i]),
                b -> {
                    selectedBiome = idx;
                    if (selectedLabel != null)
                        selectedLabel.setText("선택: " + BIOME_LABELS[idx] + " (" + BIOME_IDS[idx].replace("minecraft:", "") + ")");
                }));
        }
        int rows = (int) Math.ceil(BIOME_LABELS.length / (double) cols);
        cy += rows * 22 + 8;

        // 선택 정보
        addWidget(new LabelWidget(cx, cy, "▶ 현재 선택", 0xFFFFAA00));
        cy += 16;
        selectedLabel = new LabelWidget(cx, cy, "선택: " + BIOME_LABELS[0] + " (plains)", 0xFFFFFFFF);
        addWidget(selectedLabel);
        cy += 24;

        // 모드 + 적용
        addWidget(new LabelWidget(cx, cy, "▶ 적용 모드", 0xFFFFAA00));
        cy += 16;
        addWidget(new ButtonWidget(cx, cy, half, 20, Text.literal("Set (포인트)"),
            b -> fillMode = false));
        addWidget(new ButtonWidget(cx + half + 8, cy, half, 20, Text.literal("Fill (영역)"),
            b -> fillMode = true));
        cy += 28;
        addWidget(new ButtonWidget(cx, cy, cw, 20, Text.literal("🌍 바이옴 적용"),
            b -> {
                String biomeId = BIOME_IDS[selectedBiome];
                if (fillMode) CommandBuilder.sendBiomeFillCommand(biomeId);
                else CommandBuilder.sendBiomeSetCommand(biomeId);
            }));
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        super.render(context, mouseX, mouseY, delta);
    }
}

