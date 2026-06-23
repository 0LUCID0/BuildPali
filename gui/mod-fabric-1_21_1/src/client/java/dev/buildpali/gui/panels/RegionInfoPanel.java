package dev.buildpali.gui.panels;

import dev.buildpali.gui.BasePanel;
import dev.buildpali.gui.integration.CommandBuilder;
import dev.buildpali.gui.widgets.*;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.text.Text;

/**
 * Region Info Panel — 영역 크기, 블록 분포, 카운트, Pos1/Pos2
 */
public class RegionInfoPanel extends BasePanel {

    private LabelWidget infoLabel;
    private TextInputWidget countBlockInput;
    private LabelWidget distrLabel;

    public RegionInfoPanel(int x, int y, int width, int height) {
        super(x, y, width, height);
    }

    @Override
    public void init() {
        if (initialized) return;
        initialized = true;

        int cx = x + 15, cw = width - 30, cy = y + 15;
        int half = (cw - 8) / 2;

        // 영역 정보
        addWidget(new LabelWidget(cx, cy, "▶ 영역 정보", 0xFFFFAA00));
        cy += 16;
        infoLabel = new LabelWidget(cx, cy, "선택 영역 없음\n명령 실행 후 갱신됩니다.", 0xFFAAAAAA);
        addWidget(infoLabel);
        cy += 40;

        // 측정 도구
        addWidget(new LabelWidget(cx, cy, "▶ 측정 도구", 0xFFFFAA00));
        cy += 16;
        int w3 = (cw - 8) / 3;
        addWidget(new ButtonWidget(cx, cy, w3, 20, Text.literal("📐 크기"),
            b -> CommandBuilder.sendRegionSizeCommand()));
        addWidget(new ButtonWidget(cx + w3 + 4, cy, w3, 20, Text.literal("⊕ 중심"),
            b -> CommandBuilder.sendRegionCenterCommand()));
        addWidget(new ButtonWidget(cx + (w3+4)*2, cy, w3, 20, Text.literal("📊 분포"),
            b -> CommandBuilder.sendRegionDistrCommand()));
        cy += 28;

        addWidget(new ButtonWidget(cx, cy, half, 20, Text.literal("📍 Pos1 설정"),
            b -> CommandBuilder.sendRegionPos1Command()));
        addWidget(new ButtonWidget(cx + half + 8, cy, half, 20, Text.literal("📍 Pos2 설정"),
            b -> CommandBuilder.sendRegionPos2Command()));
        cy += 36;

        // 블록 카운트
        addWidget(new LabelWidget(cx, cy, "▶ 블록 카운트", 0xFFFFAA00));
        cy += 16;
        addWidget(new LabelWidget(cx, cy, "블록:", 0xFFFFFFFF));
        countBlockInput = new TextInputWidget(cx + 30, cy, cw - 30 - 55 - 8, 20, Text.literal("stone"));
        addWidget(countBlockInput);
        addWidget(new ButtonWidget(cx + cw - 55, cy, 55, 20, Text.literal("Count"),
            b -> CommandBuilder.sendRegionCountCommand(countBlockInput.getText())));
        cy += 36;

        // 분포 표시
        addWidget(new LabelWidget(cx, cy, "▶ 블록 분포 (%)", 0xFFFFAA00));
        cy += 16;
        distrLabel = new LabelWidget(cx, cy,
            "stone: 42%\ndirt: 18%\ngravel: 10%\nother: 30%\n(분포 분석 후 갱신)",
            0xFFAAAAAA);
        addWidget(distrLabel);
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        super.render(context, mouseX, mouseY, delta);
    }
}

