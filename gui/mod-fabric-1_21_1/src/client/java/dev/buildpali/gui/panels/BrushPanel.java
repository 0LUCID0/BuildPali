package dev.buildpali.gui.panels;

import dev.buildpali.gui.BasePanel;
import dev.buildpali.gui.integration.CommandBuilder;
import dev.buildpali.gui.widgets.*;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.text.Text;

/**
 * Brush Panel — 구형, 원통형, 평탄화, 부드럽게, 침식, 중력, 높이맵, 눈덮기
 */
public class BrushPanel extends BasePanel {

    private static final String[] BRUSH_TYPES  = {"sphere","cyl","flatten","smooth","erode","gravity","heightmap","snow"};
    private static final String[] BRUSH_LABELS = {"구형","원통형","평탄화","부드럽게","침식","중력","높이맵","눈덮기"};

    private int selectedBrushIndex = 0;
    private boolean brushActive = false;

    private SliderWidget radiusSlider;
    private SliderWidget intensitySlider;
    private TextInputWidget blockInput;
    private TextInputWidget flattenHInput;
    private ButtonWidget activateBtn;
    private ButtonWidget clearBtn;
    private ButtonWidget applyBtn;

    public BrushPanel(int x, int y, int width, int height) {
        super(x, y, width, height);
    }

    @Override
    public void init() {
        if (initialized) return;
        initialized = true;

        int cx = x + 15, cw = width - 30, cy = y + 15;
        int half = (cw - 8) / 2;

        // 브러시 종류 선택 (2x4 그리드 버튼)
        addWidget(new LabelWidget(cx, cy, "▶ 브러시 종류", 0xFFFFAA00));
        cy += 16;
        int cols = 4, bw = (cw - (cols-1)*4) / cols;
        for (int i = 0; i < BRUSH_LABELS.length; i++) {
            final int idx = i;
            int col = i % cols, row = i / cols;
            int bx = cx + col * (bw + 4);
            int by = cy + row * 24;
            addWidget(new ButtonWidget(bx, by, bw, 20, Text.literal(BRUSH_LABELS[i]),
                b -> selectedBrushIndex = idx));
        }
        cy += 2 * 24 + 8;

        // 설정
        addWidget(new LabelWidget(cx, cy, "▶ 설정", 0xFFFFAA00));
        cy += 16;
        addWidget(new LabelWidget(cx, cy, "반경:", 0xFFFFFFFF));
        radiusSlider = new SliderWidget(cx + 30, cy, cw - 30, 20, 1, 50, 5);
        addWidget(radiusSlider);
        cy += 28;

        addWidget(new LabelWidget(cx, cy, "강도:", 0xFFFFFFFF));
        intensitySlider = new SliderWidget(cx + 30, cy, cw - 30, 20, 0.1, 5.0, 1.0);
        addWidget(intensitySlider);
        cy += 28;

        addWidget(new LabelWidget(cx, cy, "블록:", 0xFFFFFFFF));
        blockInput = new TextInputWidget(cx + 30, cy, cw - 30, 20, Text.literal("stone"));
        addWidget(blockInput);
        cy += 28;

        addWidget(new LabelWidget(cx, cy, "평탄H:", 0xFFFFFFFF));
        flattenHInput = new TextInputWidget(cx + 40, cy, cw - 40, 20, Text.literal("64"));
        addWidget(flattenHInput);
        cy += 36;

        // 제어 버튼
        addWidget(new LabelWidget(cx, cy, "▶ 제어", 0xFFFFAA00));
        cy += 16;
        activateBtn = new ButtonWidget(cx, cy, half, 20, Text.literal("활성화"),
            b -> {
                brushActive = !brushActive;
                activateBtn.setMessage(Text.literal(brushActive ? "🔴 비활성화" : "🟢 활성화"));
                if (brushActive) {
                    CommandBuilder.sendBrushCommand(
                        BRUSH_TYPES[selectedBrushIndex],
                        (int) radiusSlider.getValue(),
                        blockInput.getText());
                } else {
                    CommandBuilder.sendBrushClearCommand();
                }
            });
        clearBtn = new ButtonWidget(cx + half + 8, cy, half, 20, Text.literal("초기화"),
            b -> {
                brushActive = false;
                activateBtn.setMessage(Text.literal("🟢 활성화"));
                CommandBuilder.sendBrushClearCommand();
            });
        addWidget(activateBtn); addWidget(clearBtn);
        cy += 28;

        applyBtn = new ButtonWidget(cx, cy, cw, 20, Text.literal("▶ 현재 위치에 브러시 적용"),
            b -> CommandBuilder.sendBrushApplyCommand());
        addWidget(applyBtn);
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        super.render(context, mouseX, mouseY, delta);
    }
}

