package dev.buildpali.gui.panels;

import dev.buildpali.gui.BasePanel;
import dev.buildpali.gui.integration.CommandBuilder;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.EditorState;
import dev.buildpali.gui.widgets.*;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;

/**
 * Shape Panel — 진짜 AXIOM 스타일.
 *
 * <p>파라미터를 설정하고 "도구 활성화"를 누르면 3D 월드에
 * 고스트 프리뷰가 표시된다. 이후 중앙 뷰포트를 좌클릭하면
 * 크로스헤어가 가리키는 블록 위치에 도형이 배치된다.</p>
 *
 * <ul>
 *   <li>GUI 패널 = 파라미터 설정만</li>
 *   <li>실제 배치 = 월드 좌클릭 (GuiInputDispatcher.handleActiveToolClick)</li>
 * </ul>
 */
public class ShapePanel extends BasePanel {

    private DropdownWidget shapeTypeDropdown;
    private DropdownWidget blockMaterialDropdown;
    private SliderWidget   radiusSlider;
    private SliderWidget   heightSlider;
    private TextInputWidget radiusInput;
    private TextInputWidget heightInput;
    private ToggleWidget   hollowToggle;
    private LabelWidget    statusLabel;

    public ShapePanel(int x, int y, int width, int height) {
        super(x, y, width, height);
    }

    @Override
    public void init() {
        if (initialized) return;
        initialized = true;

        int cx = x + 15;
        int cy = y + 15;
        int cw = width - 30;

        // 상태 라벨
        statusLabel = new LabelWidget(cx, cy, getStatusText(), 0xFFFFAA00);
        addWidget(statusLabel);
        cy += 18;

        // Shape Type
        addWidget(new LabelWidget(cx, cy, "도형 종류:", 0xFFFFFF));
        shapeTypeDropdown = new DropdownWidget(cx, cy + 15, cw, 20, "sphere",
            new String[]{"sphere", "cylinder", "cone", "pyramid", "torus", "dome", "ellipsoid"});
        addWidget(shapeTypeDropdown);
        cy += 50;

        // Block Material
        addWidget(new LabelWidget(cx, cy, "블록 재질:", 0xFFFFFF));
        blockMaterialDropdown = new DropdownWidget(cx, cy + 15, cw, 20, "stone",
            new String[]{"stone", "oak_log", "oak_leaves", "glass", "bricks", "sand", "dirt",
                         "gold_block", "diamond_block", "quartz_block", "obsidian", "netherrack"});
        addWidget(blockMaterialDropdown);
        cy += 50;

        // Radius / Size
        addWidget(new LabelWidget(cx, cy, "반경 / 크기:", 0xFFFFFF));
        radiusSlider = new SliderWidget(cx, cy + 15, cw - 50, 20, 1.0, 50.0, 10.0);
        addWidget(radiusSlider);
        radiusInput = new TextInputWidget(cx + cw - 45, cy + 15, 45, 20, Text.literal("10"));
        addWidget(radiusInput);
        cy += 50;

        // Height / Minor Radius
        addWidget(new LabelWidget(cx, cy, "높이 / 보조반경:", 0xFFFFFF));
        heightSlider = new SliderWidget(cx, cy + 15, cw - 50, 20, 1.0, 100.0, 10.0);
        addWidget(heightSlider);
        heightInput = new TextInputWidget(cx + cw - 45, cy + 15, 45, 20, Text.literal("10"));
        addWidget(heightInput);
        cy += 50;

        // Hollow toggle
        addWidget(new LabelWidget(cx, cy, "속 비우기 (Hollow):", 0xFFFFFF));
        hollowToggle = new ToggleWidget(cx + cw - 30, cy, 30, 20, false);
        addWidget(hollowToggle);
        cy += 35;

        // 도구 활성화 / 비활성화 버튼
        int bw = (cw - 10) / 2;
        addWidget(new ButtonWidget(cx, cy, bw, 25,
            Text.literal("🔨 도구 활성화"),
            b -> onActivateTool()));
        addWidget(new ButtonWidget(cx + bw + 10, cy, bw, 25,
            Text.literal("✖ 비활성화"),
            b -> EditorState.get().deactivateShapeTool()));
    }

    private String getStatusText() {
        EditorState state = EditorState.get();
        if (state.shapePreviewActive && "shape".equals(state.activeTool)) {
            BlockPos pos = CommandBuilder.getCrosshairTarget();
            if (pos != null) {
                return "§a● 활성 — §f" + pos.getX() + ", " + pos.getY() + ", " + pos.getZ() + " 좌클릭으로 배치";
            }
            return "§a● 활성 — §7허공 바라봄";
        }
        return "§7○ 비활성 — 파라미터 설정 후 활성화";
    }

    /** AXIOM 스타일: 도구를 활성화하고 고스트 프리뷰를 켠다. 실제 배치는 월드 좌클릭으로. */
    private void onActivateTool() {
        String shapeType = shapeTypeDropdown.getSelectedValue();
        String material  = blockMaterialDropdown.getSelectedValue();
        double radius    = radiusSlider.getValue();
        double height    = heightSlider.getValue();
        EditorState.get().activateShapeTool(shapeType, material, radius, height);
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        if (statusLabel != null) statusLabel.setText(getStatusText());
        super.render(context, mouseX, mouseY, delta);

        if (radiusInput != null && !radiusInput.isFocused()) {
            radiusInput.setText(String.format("%.1f", radiusSlider.getValue()));
        } else if (radiusInput != null && radiusInput.isFocused()) {
            try { radiusSlider.setValue(Double.parseDouble(radiusInput.getText())); } catch (NumberFormatException ignored) {}
        }
        if (heightInput != null && !heightInput.isFocused()) {
            heightInput.setText(String.format("%.1f", heightSlider.getValue()));
        } else if (heightInput != null && heightInput.isFocused()) {
            try { heightSlider.setValue(Double.parseDouble(heightInput.getText())); } catch (NumberFormatException ignored) {}
        }
    }
}
