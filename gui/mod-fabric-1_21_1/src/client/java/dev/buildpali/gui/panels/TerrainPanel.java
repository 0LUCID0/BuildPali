package dev.buildpali.gui.panels;

import dev.buildpali.gui.BasePanel;
import dev.buildpali.gui.integration.CommandBuilder;
import dev.buildpali.gui.widgets.ButtonWidget;
import dev.buildpali.gui.widgets.LabelWidget;
import dev.buildpali.gui.widgets.SliderWidget;
import dev.buildpali.gui.widgets.DropdownWidget;

import net.minecraft.text.Text;

/**
 * Panel for terrain manipulation.
 * Provides UI for:
 * - Terrain brush selection
 * - Brush strength/size controls
 * - Terrain painting tools
 */
public class TerrainPanel extends BasePanel {

    private DropdownWidget brushTypeDropdown;
    private SliderWidget brushSizeSlider;
    private SliderWidget brushStrengthSlider;
    private ButtonWidget smoothButton;
    private ButtonWidget flattenButton;
    private ButtonWidget erodeButton;

    public TerrainPanel(int x, int y, int width, int height) {
        super(x, y, width, height);
    }

    @Override
    public void init() {
        if (initialized) return;
        initialized = true;

        int contentX = x + 15;
        int contentY = y + 15;
        int controlWidth = width - 30;

        // Title
        addWidget(new LabelWidget(
                contentX, contentY,
                "지형 편집 도구",
                0xFFFFFF
        ));

        contentY += 30;

        // Brush type selector
        addWidget(new LabelWidget(
                contentX, contentY,
                "브러시 종류:",
                0xFFFFFF
        ));

        brushTypeDropdown = new DropdownWidget(
                contentX, contentY + 15,
                controlWidth, 20,
                "브러시 선택",
                new String[] {
                    "smooth",
                    "erode",
                    "raise",
                    "lower"
                }
        );
        addWidget(brushTypeDropdown);

        contentY += 50;

        // Brush size slider
        addWidget(new LabelWidget(
                contentX, contentY,
                "브러시 크기:",
                0xFFFFFF
        ));

        brushSizeSlider = new SliderWidget(
                contentX, contentY + 15,
                controlWidth, 20,
                1.0, 50.0, 10.0
        );
        addWidget(brushSizeSlider);

        contentY += 50;

        // Brush strength slider
        addWidget(new LabelWidget(
                contentX, contentY,
                "브러시 강도:",
                0xFFFFFF
        ));

        brushStrengthSlider = new SliderWidget(
                contentX, contentY + 15,
                controlWidth, 20,
                0.1, 5.0, 1.0
        );
        addWidget(brushStrengthSlider);

        contentY += 50;

        // Terrain tools — 드롭다운 기반 적용 버튼
        int buttonWidth = (controlWidth - 20) / 3;

        smoothButton = new ButtonWidget(
                contentX, contentY,
                buttonWidth, 25,
                Text.literal("부드럽게"),
                button -> onSmooth()
        );
        addWidget(smoothButton);

        flattenButton = new ButtonWidget(
                contentX + buttonWidth + 10, contentY,
                buttonWidth, 25,
                Text.literal("평탄화"),
                button -> onFlatten()
        );
        addWidget(flattenButton);

        erodeButton = new ButtonWidget(
                contentX + (buttonWidth + 10) * 2, contentY,
                buttonWidth, 25,
                Text.literal("침식"),
                button -> onErode()
        );
        addWidget(erodeButton);

        contentY += 35;

        // 올리기 / 내리기 버튼 (raise/lower 전용)
        addWidget(new ButtonWidget(
                contentX, contentY,
                (controlWidth - 10) / 2, 25,
                Text.literal("⬆ 올리기 (raise)"),
                b -> {
                    CommandBuilder.sendBrushCommand("raise", (int) brushSizeSlider.getValue(), "");
                    CommandBuilder.sendBrushApplyCommand();
                }
        ));
        addWidget(new ButtonWidget(
                contentX + (controlWidth - 10) / 2 + 10, contentY,
                (controlWidth - 10) / 2, 25,
                Text.literal("⬇ 내리기 (lower)"),
                b -> {
                    CommandBuilder.sendBrushCommand("flatten", (int) brushSizeSlider.getValue(), "");
                    CommandBuilder.sendBrushApplyCommand();
                }
        ));

        contentY += 35;

        // 선택한 브러시 타입으로 적용 버튼
        addWidget(new ButtonWidget(
                contentX, contentY,
                controlWidth, 25,
                Text.literal("▶ 드롭다운 브러시 적용"),
                b -> onApplySelected()
        ));
    }

    private void onApplySelected() {
        String type = brushTypeDropdown.getSelectedValue();
        CommandBuilder.sendBrushCommand(type, (int) brushSizeSlider.getValue(), "stone");
        CommandBuilder.sendBrushApplyCommand();
    }

    private void onSmooth() {
        CommandBuilder.sendTerrainBrushCommand("smooth", (int) brushSizeSlider.getValue(), brushStrengthSlider.getValue());
        CommandBuilder.sendTerrainApplyCommand();
    }

    private void onFlatten() {
        CommandBuilder.sendTerrainGenerateCommand("flat", (int) brushSizeSlider.getValue());
    }

    private void onErode() {
        CommandBuilder.sendTerrainBrushCommand("erode", (int) brushSizeSlider.getValue(), brushStrengthSlider.getValue());
        CommandBuilder.sendTerrainApplyCommand();
    }
}

