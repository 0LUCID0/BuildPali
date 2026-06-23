package dev.buildpali.gui.panels;

import dev.buildpali.gui.BasePanel;
import dev.buildpali.gui.integration.CommandBuilder;
import dev.buildpali.gui.widgets.*;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.text.Text;

/**
 * Mask Panel — 마스크(현재 작업) + 전역 마스크(GMask) + 프리셋
 */
public class MaskPanel extends BasePanel {

    private static final String[] PRESET_LABELS = {"돌류","흙류","공기","수분","나무류","사용자 정의"};
    private static final String[] PRESET_VALUES = {
        "#stone,cobblestone,smooth_stone,stone_bricks,mossy_stone_bricks",
        "#dirt,grass_block,coarse_dirt,podzol,rooted_dirt",
        "!#solid",
        "water,lava",
        "#logs,#leaves,#planks",
        ""
    };

    private TextInputWidget maskExprInput;
    private TextInputWidget gmaskExprInput;
    private LabelWidget maskStatusLabel;
    private LabelWidget gmaskStatusLabel;
    private boolean maskActive = false;
    private boolean gmaskActive = false;

    public MaskPanel(int x, int y, int width, int height) {
        super(x, y, width, height);
    }

    @Override
    public void init() {
        if (initialized) return;
        initialized = true;

        int cx = x + 15, cw = width - 30, cy = y + 15;
        int half = (cw - 8) / 2;

        // 마스크 상태
        maskStatusLabel = new LabelWidget(cx, cy, "마스크: ○ 비활성", 0xFFFF4444);
        addWidget(maskStatusLabel);
        cy += 20;

        // 프리셋
        addWidget(new LabelWidget(cx, cy, "▶ 프리셋", 0xFFFFAA00));
        cy += 16;
        int cols = 3, bw = (cw - (cols-1)*4) / cols;
        for (int i = 0; i < PRESET_LABELS.length; i++) {
            final int fi = i;
            int col = i % cols, row = i / cols;
            int bx = cx + col * (bw + 4);
            int by = cy + row * 24;
            addWidget(new ButtonWidget(bx, by, bw, 20, Text.literal(PRESET_LABELS[i]),
                b -> {
                    if (maskExprInput != null) maskExprInput.setText(PRESET_VALUES[fi]);
                }));
        }
        int presetRows = (int) Math.ceil(PRESET_LABELS.length / (double) cols);
        cy += presetRows * 24 + 8;

        // 커스텀 표현식
        addWidget(new LabelWidget(cx, cy, "▶ 마스크 표현식", 0xFFFFAA00));
        cy += 16;
        maskExprInput = new TextInputWidget(cx, cy, cw, 20, Text.literal(""));
        addWidget(maskExprInput);
        cy += 28;

        addWidget(new ButtonWidget(cx, cy, half, 20, Text.literal("✔ 마스크 적용"),
            b -> {
                maskActive = true;
                maskStatusLabel.setText("마스크: ● 활성");
                CommandBuilder.sendMaskCommand(maskExprInput.getText());
            }));
        addWidget(new ButtonWidget(cx + half + 8, cy, half, 20, Text.literal("✖ 마스크 해제"),
            b -> {
                maskActive = false;
                maskStatusLabel.setText("마스크: ○ 비활성");
                CommandBuilder.sendMaskClearCommand();
            }));
        cy += 36;

        // 전역 마스크
        addWidget(new LabelWidget(cx, cy, "▶ 전역 마스크 (GMask)", 0xFFFFAA00));
        cy += 16;
        gmaskStatusLabel = new LabelWidget(cx, cy, "GMask: ○ 비활성", 0xFFFF4444);
        addWidget(gmaskStatusLabel);
        cy += 20;

        gmaskExprInput = new TextInputWidget(cx, cy, cw, 20, Text.literal(""));
        addWidget(gmaskExprInput);
        cy += 28;

        addWidget(new ButtonWidget(cx, cy, half, 20, Text.literal("✔ GMask 적용"),
            b -> {
                gmaskActive = true;
                gmaskStatusLabel.setText("GMask: ● 활성");
                CommandBuilder.sendGlobalMaskCommand(gmaskExprInput.getText());
            }));
        addWidget(new ButtonWidget(cx + half + 8, cy, half, 20, Text.literal("✖ GMask 해제"),
            b -> {
                gmaskActive = false;
                gmaskStatusLabel.setText("GMask: ○ 비활성");
                CommandBuilder.sendGlobalMaskCommand("");
            }));
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        super.render(context, mouseX, mouseY, delta);
    }
}

