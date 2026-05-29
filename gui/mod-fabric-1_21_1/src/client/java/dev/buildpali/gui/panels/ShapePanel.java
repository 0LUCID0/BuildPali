package dev.buildpali.gui.panels;

import dev.buildpali.gui.BasePanel;
import dev.buildpali.gui.widgets.SliderWidget;
import dev.buildpali.gui.widgets.DropdownWidget;
import dev.buildpali.gui.widgets.TextInputWidget;
import dev.buildpali.gui.widgets.ButtonWidget;
import dev.buildpali.gui.widgets.LabelWidget;
import dev.buildpali.gui.integration.CommandBuilder;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.text.Text;

/**
 * Panel for creating 3D shapes.
 * Provides UI controls for:
 * - Shape type selection (Sphere, Cylinder, Cone, Pyramid, Torus, etc.)
 * - Block material selection
 * - Dimension inputs (radius, height, etc.)
 * - Preview and apply
 */
public class ShapePanel extends BasePanel {

    private DropdownWidget shapeTypeDropdown;
    private DropdownWidget blockMaterialDropdown;
    private SliderWidget radiusSlider;
    private SliderWidget heightSlider;
    private TextInputWidget radiusInput;
    private TextInputWidget heightInput;
    private ButtonWidget previewButton;
    private ButtonWidget applyButton;

    public ShapePanel(int x, int y, int width, int height) {
        super(x, y, width, height);
    }

    @Override
    public void init() {
        if (initialized) return;
        initialized = true;

        int contentX = x + 15;
        int contentY = y + 15;
        int controlWidth = width - 30;

        // Shape Type Label and Dropdown
        addWidget(new LabelWidget(
                contentX, contentY,
                "도형 종류:",
                0xFFFFFF
        ));

        shapeTypeDropdown = new DropdownWidget(
                contentX, contentY + 15,
                controlWidth, 20,
                "구 선택",
                new String[] {
                    "구 (Sphere)",
                    "원기둥 (Cylinder)",
                    "원뿔 (Cone)",
                    "피라미드 (Pyramid)",
                    "토러스 (Torus)",
                    "반구 (Hemisphere)",
                    "돔 (Dome)"
                }
        );
        addWidget(shapeTypeDropdown);

        contentY += 50;

        // Block Material
        addWidget(new LabelWidget(
                contentX, contentY,
                "블록 재질:",
                0xFFFFFF
        ));

        blockMaterialDropdown = new DropdownWidget(
                contentX, contentY + 15,
                controlWidth, 20,
                "돌 선택",
                new String[] {
                    "돌 (Stone)",
                    "원목 (Log)",
                    "나뭇잎 (Leaves)",
                    "유리 (Glass)",
                    "벽돌 (Bricks)",
                    "모래 (Sand)",
                    "흙 (Dirt)",
                    "금 블록 (Gold Block)",
                    "다이아몬드 블록 (Diamond Block)",
                    "쿼츠 블록 (Quartz Block)"
                }
        );
        addWidget(blockMaterialDropdown);

        contentY += 50;

        // Radius Slider
        addWidget(new LabelWidget(
                contentX, contentY,
                "반경 (Radius): ",
                0xFFFFFF
        ));

        radiusSlider = new SliderWidget(
                contentX, contentY + 15,
                controlWidth - 50, 20,
                1.0, 50.0, 10.0
        );
        addWidget(radiusSlider);

        radiusInput = new TextInputWidget(
                contentX + controlWidth - 45, contentY + 15,
                45, 20,
                Text.literal("10")
        );
        addWidget(radiusInput);

        contentY += 50;

        // Height Slider
        addWidget(new LabelWidget(
                contentX, contentY,
                "높이 (Height): ",
                0xFFFFFF
        ));

        heightSlider = new SliderWidget(
                contentX, contentY + 15,
                controlWidth - 50, 20,
                1.0, 100.0, 10.0
        );
        addWidget(heightSlider);

        heightInput = new TextInputWidget(
                contentX + controlWidth - 45, contentY + 15,
                45, 20,
                Text.literal("10")
        );
        addWidget(heightInput);

        contentY += 50;

        // Preview and Apply Buttons
        int buttonWidth = (controlWidth - 15) / 2;

        previewButton = new ButtonWidget(
                contentX, contentY,
                buttonWidth, 25,
                Text.literal("미리보기"),
                button -> onPreviewShape()
        );
        addWidget(previewButton);

        applyButton = new ButtonWidget(
                contentX + buttonWidth + 15, contentY,
                buttonWidth, 25,
                Text.literal("적용"),
                button -> onApplyShape()
        );
        addWidget(applyButton);
    }

    private void onPreviewShape() {
        String shapeType = shapeTypeDropdown.getSelectedValue();
        String material = blockMaterialDropdown.getSelectedValue().toLowerCase().replace(" ", "_");
        double radius = radiusSlider.getValue();

        // For now, just apply. Preview is same as apply in server-side.
        CommandBuilder.sendShapeCommand(shapeType, material, radius, 0);
    }

    private void onApplyShape() {
        String shapeType = shapeTypeDropdown.getSelectedValue().toLowerCase();
        String material = blockMaterialDropdown.getSelectedValue().toLowerCase().replace(" ", "_");
        double radius = radiusSlider.getValue();
        double height = heightSlider.getValue();

        CommandBuilder.sendShapeCommand(shapeType, material, radius, height);
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        super.render(context, mouseX, mouseY, delta);

        // Sync slider and text input
        if (radiusInput.isFocused()) {
            try {
                double value = Double.parseDouble(radiusInput.getText());
                radiusSlider.setValue(value);
            } catch (NumberFormatException ignored) {}
        } else {
            radiusInput.setText(String.format("%.1f", radiusSlider.getValue()));
        }

        if (heightInput.isFocused()) {
            try {
                double value = Double.parseDouble(heightInput.getText());
                heightSlider.setValue(value);
            } catch (NumberFormatException ignored) {}
        } else {
            heightInput.setText(String.format("%.1f", heightSlider.getValue()));
        }
    }
}



