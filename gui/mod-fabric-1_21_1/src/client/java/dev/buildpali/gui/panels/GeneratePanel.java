package dev.buildpali.gui.panels;

import dev.buildpali.gui.BasePanel;
import dev.buildpali.gui.integration.CommandBuilder;
import dev.buildpali.gui.widgets.ButtonWidget;
import dev.buildpali.gui.widgets.LabelWidget;
import dev.buildpali.gui.widgets.SliderWidget;
import dev.buildpali.gui.widgets.TextInputWidget;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.text.Text;
/**
 * Generate Panel — 나무, 광석, 노이즈, 높이맵(수식/파일), 동굴, 미로, 레이어
 */
public class GeneratePanel extends BasePanel {

    private static final String[] TREE_IDS    = {"oak","birch","spruce","jungle","acacia","dark_oak","bamboo","mushroom"};
    private static final String[] TREE_LABELS = {"참나무","자작","소나무","정글","아카시아","흑오크","대나무","버섯"};
    private static final String[] NOISE_IDS   = {"perlin","simplex","ridged","billow","voronoi"};
    private static final String[] NOISE_LABELS = {"펄린","심플렉스","리지드","빌로우","보로노이"};
    private static final String[] MAZE_ALGO_IDS    = {"dfs","prim","kruskal","bsp","grow","div","eller"};
    private static final String[] MAZE_ALGO_LABELS = {"DFS","프림","크루스칼","BSP","성장","분할","엘러"};

    private int treeIndex = 0, noiseIndex = 0, mazeAlgoIndex = 0;

    private TextInputWidget oreBlockInput;
    private SliderWidget oreSizeSlider;
    private SliderWidget oreCountSlider;
    private SliderWidget noiseScaleSlider;
    private TextInputWidget heightExprInput;
    private SliderWidget caveDensitySlider;

    // 미로
    private TextInputWidget mazeWallBlockInput;
    private SliderWidget mazeRoomSizeSlider;
    private SliderWidget mazeWallThickSlider;

    // 파일 기반 높이맵
    private TextInputWidget hmFileInput;
    private TextInputWidget hmPatternInput;
    private SliderWidget hmMaxHeightSlider;

    // 레이어
    private TextInputWidget layersInput;

    public GeneratePanel(int x, int y, int width, int height) {
        super(x, y, width, height);
    }

    @Override
    public void init() {
        if (initialized) return;
        initialized = true;

        int cx = x + 15, cw = width - 30, cy = y + 15;

        // ─ 나무 ─
        addWidget(new LabelWidget(cx, cy, "▶ 나무 생성", 0xFFFFAA00));
        cy += 16;
        int cols = 4, bw = (cw - (cols-1)*4) / cols;
        for (int i = 0; i < TREE_LABELS.length; i++) {
            final int idx = i;
            int col = i % cols, row = i / cols;
            int bx = cx + col * (bw + 4);
            int by = cy + row * 24;
            addWidget(new ButtonWidget(bx, by, bw, 20, Text.literal(TREE_LABELS[i]),
                b -> treeIndex = idx));
        }
        cy += 2 * 24 + 4;
        addWidget(new ButtonWidget(cx, cy, cw, 20, Text.literal("🌲 선택 영역에 나무 생성"),
            b -> CommandBuilder.sendGenTreeCommand(TREE_IDS[treeIndex])));
        cy += 32;

        // ─ 광석 ─
        addWidget(new LabelWidget(cx, cy, "▶ 광석 생성", 0xFFFFAA00));
        cy += 16;
        addWidget(new LabelWidget(cx, cy, "블록:", 0xFFFFFFFF));
        oreBlockInput = new TextInputWidget(cx + 30, cy, cw - 30, 20, Text.literal("iron_ore"));
        addWidget(oreBlockInput);
        cy += 28;
        addWidget(new LabelWidget(cx, cy, "크기:", 0xFFFFFFFF));
        oreSizeSlider = new SliderWidget(cx + 30, cy, cw - 30, 20, 1, 64, 8);
        addWidget(oreSizeSlider);
        cy += 28;
        addWidget(new LabelWidget(cx, cy, "시도:", 0xFFFFFFFF));
        oreCountSlider = new SliderWidget(cx + 30, cy, cw - 30, 20, 1, 32, 4);
        addWidget(oreCountSlider);
        cy += 28;
        addWidget(new ButtonWidget(cx, cy, cw, 20, Text.literal("⛏ 광석 생성"),
            b -> CommandBuilder.sendGenOreCommand(oreBlockInput.getText(),
                (int) oreSizeSlider.getValue(), (int) oreCountSlider.getValue())));
        cy += 32;

        // ─ 노이즈 ─
        addWidget(new LabelWidget(cx, cy, "▶ 노이즈 지형", 0xFFFFAA00));
        cy += 16;
        int nw = (cw - (NOISE_LABELS.length-1)*4) / NOISE_LABELS.length;
        for (int i = 0; i < NOISE_LABELS.length; i++) {
            final int idx = i;
            addWidget(new ButtonWidget(cx + i*(nw+4), cy, nw, 20, Text.literal(NOISE_LABELS[i]),
                b -> noiseIndex = idx));
        }
        cy += 28;
        addWidget(new LabelWidget(cx, cy, "스케일:", 0xFFFFFFFF));
        noiseScaleSlider = new SliderWidget(cx + 40, cy, cw - 40, 20, 0.01, 1.0, 0.05);
        addWidget(noiseScaleSlider);
        cy += 28;
        addWidget(new ButtonWidget(cx, cy, cw, 20, Text.literal("🌊 노이즈 적용"),
            b -> CommandBuilder.sendGenNoiseCommand(NOISE_IDS[noiseIndex], noiseScaleSlider.getValue())));
        cy += 32;

        // ─ 높이맵 / 동굴 ─
        addWidget(new LabelWidget(cx, cy, "▶ 높이맵 식 / 동굴", 0xFFFFAA00));
        cy += 16;
        addWidget(new LabelWidget(cx, cy, "식:", 0xFFFFFFFF));
        heightExprInput = new TextInputWidget(cx + 20, cy, cw - 20, 20, Text.literal("y<64?stone:air"));
        addWidget(heightExprInput);
        cy += 28;
        addWidget(new ButtonWidget(cx, cy, (cw-8)/2, 20, Text.literal("높이맵 적용"),
            b -> CommandBuilder.sendGenHeightmapCommand(heightExprInput.getText())));

        addWidget(new LabelWidget(cx, cy + 28, "밀도:", 0xFFFFFFFF));
        caveDensitySlider = new SliderWidget(cx + 30, cy + 28, (cw-8)/2 - 30, 20, 0.1, 1.0, 0.5);
        addWidget(caveDensitySlider);
        addWidget(new ButtonWidget(cx + (cw-8)/2 + 8, cy + 28, (cw-8)/2, 20, Text.literal("🕳 동굴 생성"),
            b -> CommandBuilder.sendGenCavesCommand(caveDensitySlider.getValue())));
        cy += 56;

        // ─ 파일 기반 높이맵 ─
        addWidget(new LabelWidget(cx, cy, "▶ 파일 높이맵 (PNG→지형)", 0xFFFFAA00));
        cy += 16;
        addWidget(new LabelWidget(cx, cy, "파일:", 0xFFFFFFFF));
        hmFileInput = new TextInputWidget(cx + 30, cy, cw - 30, 20, Text.literal("heightmap.png"));
        addWidget(hmFileInput);
        cy += 28;
        addWidget(new LabelWidget(cx, cy, "블록:", 0xFFFFFFFF));
        hmPatternInput = new TextInputWidget(cx + 30, cy, cw - 30, 20, Text.literal("stone"));
        addWidget(hmPatternInput);
        cy += 28;
        addWidget(new LabelWidget(cx, cy, "최고:", 0xFFFFFFFF));
        hmMaxHeightSlider = new SliderWidget(cx + 30, cy, cw - 30, 20, 1, 256, 128);
        addWidget(hmMaxHeightSlider);
        cy += 28;
        addWidget(new ButtonWidget(cx, cy, cw, 20, Text.literal("🗺 파일 높이맵 적용"),
            b -> CommandBuilder.sendGenHeightmapFileCommand(
                hmFileInput.getText(), hmPatternInput.getText(), (int) hmMaxHeightSlider.getValue())));
        cy += 32;

        // ─ 미로 생성 ─
        addWidget(new LabelWidget(cx, cy, "▶ 미로 생성", 0xFFFFAA00));
        cy += 16;
        addWidget(new LabelWidget(cx, cy, "벽 블록:", 0xFFFFFFFF));
        mazeWallBlockInput = new TextInputWidget(cx + 40, cy, cw - 40, 20, Text.literal("stone_bricks"));
        addWidget(mazeWallBlockInput);
        cy += 28;
        addWidget(new LabelWidget(cx, cy, "방 크기:", 0xFFFFFFFF));
        mazeRoomSizeSlider = new SliderWidget(cx + 40, cy, cw - 40, 20, 1, 20, 5);
        addWidget(mazeRoomSizeSlider);
        cy += 28;
        addWidget(new LabelWidget(cx, cy, "벽 두께:", 0xFFFFFFFF));
        mazeWallThickSlider = new SliderWidget(cx + 40, cy, cw - 40, 20, 1, 5, 1);
        addWidget(mazeWallThickSlider);
        cy += 28;

        // 알고리즘 선택 버튼들
        addWidget(new LabelWidget(cx, cy, "알고리즘:", 0xFFFFFFFF));
        cy += 14;
        int mw = (cw - (MAZE_ALGO_LABELS.length - 1) * 3) / MAZE_ALGO_LABELS.length;
        for (int i = 0; i < MAZE_ALGO_LABELS.length; i++) {
            final int idx = i;
            addWidget(new ButtonWidget(cx + i * (mw + 3), cy, mw, 18, Text.literal(MAZE_ALGO_LABELS[i]),
                b -> mazeAlgoIndex = idx));
        }
        cy += 26;
        addWidget(new ButtonWidget(cx, cy, cw, 20, Text.literal("🏰 미로 생성"),
            b -> CommandBuilder.sendGenMazeCommand(
                mazeWallBlockInput.getText(),
                (int) mazeRoomSizeSlider.getValue(),
                (int) mazeWallThickSlider.getValue(),
                MAZE_ALGO_IDS[mazeAlgoIndex])));
        cy += 32;

        // ─ 레이어 생성 ─
        addWidget(new LabelWidget(cx, cy, "▶ 레이어 생성", 0xFFFFAA00));
        cy += 16;
        addWidget(new LabelWidget(cx, cy, "형식: 3*stone,2*dirt,1*grass_block", 0xFFAAAAAA));
        cy += 14;
        layersInput = new TextInputWidget(cx, cy, cw, 20, Text.literal("3*stone,2*dirt,1*grass_block"));
        addWidget(layersInput);
        cy += 28;
        addWidget(new ButtonWidget(cx, cy, cw, 20, Text.literal("📐 레이어 적용"),
            b -> CommandBuilder.sendGenLayersCommand(layersInput.getText())));
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        super.render(context, mouseX, mouseY, delta);
    }
}

